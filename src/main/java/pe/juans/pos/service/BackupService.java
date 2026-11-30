package pe.juans.pos.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import javax.sql.DataSource;
import java.nio.file.*;
import java.sql.Connection;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.ZipFile;

/** Copia consistente de H2 en ejecución, sin copiar directamente el archivo abierto. */
@Service
public class BackupService {
    private static final Logger log = LoggerFactory.getLogger(BackupService.class);
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private final DataSource dataSource;
    private final Path dir;
    private final int retention;
    private final boolean h2;
    private final String cron;
    private volatile String ultimoResultado = "Sin ejecución en esta sesión";
    public record Respaldo(String archivo, long bytes, Instant fecha) {}

    public BackupService(DataSource ds, @Value("${spring.datasource.url}") String url,
            @Value("${juans.backup.dir:backups}") String dir,
            @Value("${juans.backup.retention-days:30}") int retention,
            @Value("${juans.backup.cron:0 0 23 * * *}") String cron) {
        this.dataSource=ds; this.dir=Path.of(dir).toAbsolutePath().normalize();
        this.retention=Math.max(1,retention); this.h2=url.startsWith("jdbc:h2:file:"); this.cron=cron;
    }
    public boolean disponible(){return h2;}
    public String cron(){return cron;}
    public int retencion(){return retention;}
    public String resultado(){return ultimoResultado;}
    private static boolean esBackup(Path p){return Files.isRegularFile(p,LinkOption.NOFOLLOW_LINKS)&&p.getFileName().toString().matches("juans-backup-[0-9T-]+-[a-f0-9]{8}\\.zip");}
    public synchronized List<Respaldo> listar(){
        if(!Files.exists(dir))return List.of();
        try(var stream=Files.list(dir)){
            var resultado=new ArrayList<Respaldo>();
            for(Path p:stream.filter(BackupService::esBackup).toList())resultado.add(new Respaldo(p.getFileName().toString(),Files.size(p),Files.getLastModifiedTime(p).toInstant()));
            resultado.sort(Comparator.comparing(Respaldo::fecha).reversed());return resultado;
        }catch(Exception e){log.error("No se pudo listar respaldos tipo={}",e.getClass().getSimpleName());throw new IllegalStateException("No se pudo leer el historial de respaldos");}
    }
    public synchronized Respaldo generar(){
        if(!h2)throw new IllegalStateException("El respaldo integrado requiere H2 persistente. Para MySQL usa su procedimiento de respaldo.");
        Path tmp=null;
        try{
            Files.createDirectories(dir);
            String nombre="juans-backup-"+LocalDateTime.now(LIMA).format(DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))+"-"+UUID.randomUUID().toString().substring(0,8)+".zip";
            Path destino=dir.resolve(nombre);tmp=dir.resolve(nombre+".part");
            try(Connection c=dataSource.getConnection(); var stmt=c.createStatement()){
                stmt.execute("BACKUP TO '"+tmp.toString().replace('\\','/').replace("'","''")+"'");
            }
            try(ZipFile zip=new ZipFile(tmp.toFile())){
                var entries=zip.stream().filter(e->!e.isDirectory()&&e.getName().endsWith(".mv.db")).toList();
                if(entries.size()!=1||entries.get(0).getSize()<=0)throw new IllegalStateException("Archivo H2 inválido");
                // Lee el contenido completo para detectar errores de lectura y verificar CRC.
                var entry=entries.get(0);var crc=new java.util.zip.CRC32();
                try(var in=zip.getInputStream(entry)){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1)crc.update(buffer,0,n);}
                if(crc.getValue()!=entry.getCrc())throw new IllegalStateException("CRC de respaldo inválido");
            }
            Files.move(tmp,destino);ultimoResultado="Correcto: "+nombre;
            log.info("Respaldo H2 generado archivo={} bytes={}",nombre,Files.size(destino));
            try{limpiar();}catch(Exception e){log.warn("Respaldo generado; limpieza pendiente tipo={}",e.getClass().getSimpleName());}
            return new Respaldo(nombre,Files.size(destino),Files.getLastModifiedTime(destino).toInstant());
        }catch(Exception e){ultimoResultado="Error al generar respaldo";log.error("Error de respaldo tipo={}",e.getClass().getSimpleName());throw new IllegalStateException("No se pudo generar el respaldo. Revisa los logs y el espacio disponible.");}
        finally{if(tmp!=null)try{Files.deleteIfExists(tmp);}catch(Exception e){log.warn("No se pudo limpiar archivo temporal de respaldo");}}
    }
    private void limpiar() throws java.io.IOException {
        Instant limite=Instant.now().minus(Duration.ofDays(retention));
        try(var stream=Files.list(dir)){for(Path p:stream.filter(BackupService::esBackup).toList())if(Files.getLastModifiedTime(p).toInstant().isBefore(limite)){Files.delete(p);log.info("Respaldo fuera de retención eliminado archivo={}",p.getFileName());}}
    }
    @Scheduled(cron="${juans.backup.cron:0 0 23 * * *}",zone="America/Lima")
    public void programado(){if(!h2){log.warn("Respaldo automático H2 no aplicable al perfil activo");return;}try{generar();}catch(IllegalStateException e){/* El fallo ya se registró; la próxima ejecución sigue programada. */}}
}
