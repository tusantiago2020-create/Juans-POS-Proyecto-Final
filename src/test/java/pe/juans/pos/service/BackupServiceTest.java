package pe.juans.pos.service;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.zip.ZipFile;
import static org.junit.jupiter.api.Assertions.*;

class BackupServiceTest {
 @TempDir Path tmp;
 @Test void respaldoRealYRestauracionAislada() throws Exception {
  String url="jdbc:h2:file:"+tmp.resolve("origen/juans").toString().replace('\\','/');
  Files.createDirectories(tmp.resolve("origen"));
  JdbcDataSource ds=new JdbcDataSource();ds.setURL(url);ds.setUser("sa");
  try(var c=ds.getConnection();var s=c.createStatement()){
   s.execute("CREATE TABLE prueba(id INT PRIMARY KEY)");s.execute("INSERT INTO prueba VALUES(42)");
   var service=new BackupService(ds,url,tmp.resolve("backups").toString(),30,"-");
   var first=service.generar();assertTrue(first.bytes()>0);assertEquals(1,service.listar().size());
   Files.setLastModifiedTime(tmp.resolve("backups").resolve(first.archivo()),FileTime.from(Instant.now().minus(31,ChronoUnit.DAYS)));
   var second=service.generar();assertEquals(1,service.listar().size());assertFalse(Files.exists(tmp.resolve("backups").resolve(first.archivo())));
   Path restored=tmp.resolve("recuperada/juans.mv.db");Files.createDirectories(restored.getParent());
   try(ZipFile zip=new ZipFile(tmp.resolve("backups").resolve(second.archivo()).toFile())){var entry=zip.stream().filter(e->e.getName().endsWith(".mv.db")).findFirst().orElseThrow();try(var in=zip.getInputStream(entry)){Files.copy(in,restored);}}
   JdbcDataSource recovered=new JdbcDataSource();recovered.setURL("jdbc:h2:file:"+tmp.resolve("recuperada/juans").toString().replace('\\','/'));recovered.setUser("sa");
   try(var rc=recovered.getConnection();var rs=rc.createStatement();var rows=rs.executeQuery("SELECT id FROM prueba")){assertTrue(rows.next());assertEquals(42,rows.getInt(1));}
  }
 }
}
