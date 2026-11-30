package pe.juans.pos.controller;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import pe.juans.pos.service.BackupService;
import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/sistema")
@PreAuthorize("hasRole('ADMIN')")
public class SistemaController {
    private final MeterRegistry meters; private final HealthEndpoint health; private final BackupService backups;
    @Value("${juans.alertas.cron:0 0 8 * * *}") private String alertasCron;
    public SistemaController(MeterRegistry meters,HealthEndpoint health,BackupService backups){this.meters=meters;this.health=health;this.backups=backups;}
    @GetMapping("/monitoreo") public Map<String,Object> monitoreo(){
        var heap=ManagementFactory.getMemoryMXBean().getHeapMemoryUsage();
        long total=0, errores=0, cliente=0;double tiempo=0;
        for(Timer timer:meters.find("http.server.requests").timers()){
            total+=timer.count();tiempo+=timer.totalTime(TimeUnit.MILLISECONDS);
            String status=timer.getId().getTag("status");
            if(status!=null&&status.startsWith("5"))errores+=timer.count();
            if(status!=null&&status.startsWith("4"))cliente+=timer.count();
        }
        String db="UNKNOWN";var componente=health.healthForPath("db");if(componente!=null)db=componente.getStatus().getCode();
        var out=new LinkedHashMap<String,Object>();
        out.put("salud",health.health().getStatus().getCode());out.put("baseDatos",db);
        out.put("memoriaMb",heap.getUsed()/1048576);out.put("memoriaMaxMb",heap.getMax()>0?heap.getMax()/1048576:0);
        out.put("peticiones",total);out.put("errores5xx",errores);out.put("errores4xx",cliente);
        out.put("promedioMs",total==0?0:Math.round(tiempo/total*100.0)/100.0);
        out.put("uptimeSeg",ManagementFactory.getRuntimeMXBean().getUptime()/1000);
        var venta=meters.find("http.server.requests").tags("uri","/api/ventas","method","POST","status","200").timer();
        out.put("ventasMedidas",venta==null?0:venta.count());
        out.put("ventaPromedioMs",venta==null?0:Math.round(venta.mean(TimeUnit.MILLISECONDS)*100.0)/100.0);
        double p95=0;if(venta!=null)for(var q:venta.takeSnapshot().percentileValues())if(Math.abs(q.percentile()-0.95)<0.0001)p95=q.value(TimeUnit.MILLISECONDS);
        out.put("ventaP95Ms",Double.isFinite(p95)?Math.round(p95*100.0)/100.0:0);
        out.put("hilos",ManagementFactory.getThreadMXBean().getThreadCount());out.put("fecha",Instant.now());return out;
    }
    @GetMapping("/mantenimiento") public Map<String,Object> mantenimiento(){return Map.of("disponible",backups.disponible(),"cron",backups.cron(),"alertasCron",alertasCron,"retencion",backups.retencion(),"resultado",backups.resultado(),"respaldos",backups.listar());}
    @PostMapping("/backup") public BackupService.Respaldo backup(){return backups.generar();}
}
