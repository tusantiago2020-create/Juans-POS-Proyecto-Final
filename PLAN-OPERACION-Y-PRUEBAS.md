# Plan de monitoreo, mantenimiento, pruebas y despliegue

## 1. Monitoreo

Responsable: administrador del minimarket; equipo técnico ante incidentes. Frecuencia: revisión al iniciar jornada, ante una incidencia y al cierre. Panel actualizado cada 15 s mientras esté abierto. Los contadores son del proceso actual, no históricos de múltiples reinicios.

| Indicador | Fuente | Umbral de revisión | Acción |
|---|---|---|---|
| Salud global y base de datos | Actuator health | Distinto de UP | Revisar logs, almacenamiento y conexión; no reiniciar sin diagnóstico. |
| Latencia HTTP media | Micrometer http.server.requests | > 500 ms | Analizar rutas, consultas y recursos JVM. |
| Latencia p95 de POST /api/ventas exitosos | Micrometer, percentil local | > 2000 ms | Revisar transacción, inventario y ejecutar prueba de carga controlada. |
| Memoria heap JVM | MemoryMXBean | >= 80 % | Revisar GC, crecimiento y consumo antes de ajustar memoria. |
| Errores HTTP 5xx | Micrometer | >= 5 % | Correlacionar requestId, identificar causa y repetir operación sin duplicarla. |
| Errores 4xx, peticiones, hilos y tiempo activo | Micrometer/JVM | Tendencia anormal | Revisar validaciones, permisos y estabilidad. |

El p95 es estimado por Micrometer en su ventana estadística. Una muestra pequeña no demuestra el RNF de rendimiento con 10 usuarios concurrentes. No hay histórico externo ni alerta remota en esta entrega. Los datos son mediciones reales del proceso; los umbrales son metas operativas propuestas.

Logs estructurados JSON: nivel INFO (operación normal), WARN (rechazo 4xx o advertencia), ERROR (fallo 5xx o respaldo), usuario, requestId, operación y ruta sin parámetros. Evitar tokens, contraseñas y documentos en registros. Revisar `logs/juans-pos.log` o `scripts/VER-LOGS-MDC.bat`. No publicar logs. Ante incidente: registrar fecha, indicador, requestId, impacto, acción aplicada y resultado; verificar recuperación.

## 2. Mantenimiento y continuidad

- Cron Spring: `0 0 8 * * *` revisión de inventario; `0 0 23 * * *` backup H2 y retención, zona America/Lima. Requiere servidor activo. Si el equipo se apaga antes del horario, generar manualmente antes del cierre. `JUANS_ALERTAS_CRON` y `JUANS_BACKUP_CRON` permiten cambiar horarios.
- Respaldo manual: ADMIN > Mantenimiento > Generar copia de seguridad. Revisar historial y archivo ZIP local. La copia usa una operación de respaldo en línea de H2, no una copia directa de su archivo abierto. Retención 30 días; la limpieza ocurre después de un respaldo exitoso.
- Verificación de automatización: detener servidor; ejecutar `scripts/PROBAR-CRON.bat`, que configura ambos cron cada minuto y guarda las copias en `backups/validacion-cron`. Esperar al siguiente minuto, verificar archivo y log de revisión. Detener con Ctrl+C y reiniciar normalmente. La configuración normal no se modifica.
- Restauración: hacer la prueba preferiblemente en una copia aislada del proyecto. Detener todos los procesos que usan la BD; ejecutar `scripts/RESTAURAR.bat` (Windows PowerShell). Elegir copia y confirmar. El script conserva el archivo anterior en `datos/juans-antes-...mv.db`. Verificar productos, ventas y Kardex al reiniciar. Si falla, no seguir usando la instalación hasta recuperar la copia anterior. La prueba JUnit `BackupServiceTest` restaura una base temporal y comprueba una fila; no toca la base de producción.
- Revisar semanalmente espacio libre, fechas de respaldo y logs; probar recuperación mensualmente sobre copia aislada. Proteger copias con permisos del sistema operativo y guardar una copia externa cifrada. Objetivo propuesto RPO 24 h si se ejecuta el respaldo diario; RTO objetivo 60 min, no medido.
- El perfil MySQL no ejecuta el respaldo H2; requiere su propio procedimiento de backup, retención y restauración. La interfaz informa cuando el respaldo no aplica.

## 3. Pruebas y evidencias

Ejecutar desde la raíz `mvn clean verify` y conservar los resultados en `target/surefire-reports`. Las pruebas de seguridad usan MockMvc, Spring Security, una BD H2 en memoria y cron deshabilitados. La prueba de respaldo usa un directorio temporal. Las pruebas no necesitan token ni hacen consultas reales de DNI. No afirmar aprobación hasta obtener el resultado real.

| Caso | Evidencia / resultado esperado |
|---|---|
| Reglas de stock, crédito, abonos y subtotal | JUnit y `pruebas/PruebaReglas.java`: rechazo de operaciones inválidas y cálculo correcto. |
| Sesión anónima | Redirección a login al acceder a API protegida. |
| Vendedor intenta crear producto o usar monitoreo, Actuator y backup | HTTP 403. |
| ADMIN envía POST backup sin CSRF | HTTP 403. |
| ADMIN consulta Actuator y monitoreo | HTTP 200, estado UP con BD sana. |
| DNI inválido o sin autorización | HTTP 400 sin consultar proveedor. |
| BCrypt | Hash distinto de clave y validación de coincidencia. |
| Contexto MDC | Identificador y contexto durante petición, limpieza tras excepción. |
| Backup H2 y retención | ZIP generado, archivo antiguo eliminado y recuperación de dato de prueba. |
| Flujo comercial | Registrar producto, reponer, vender y comprobar saldo Kardex; exportar CSV. |
| Consulta documental | Con consentimiento y token privado, comprobar autocompletado DNI/RUC. |
| Cron en ejecución | Archivo y log con horario real; no confundir con respaldo manual. |

Para reporte de seguridad: consignar fecha, caso, entorno, herramienta, resultado esperado y obtenido, observación, acción correctiva y evidencia. No se ha realizado un pentest exhaustivo, auditoría de dependencias ni prueba de carga en esta entrega de código. Los porcentajes de avance del taller son evidencia académica histórica que debe aportar el equipo.

## 4. Despliegue y entrega

1. `java -version` y `mvn -version`.
2. `mvn clean verify` con BUILD SUCCESS y resumen de pruebas.
3. `java -jar target/juans-pos-1.0.0.jar`; comprobar login, operaciones y salud del servidor.
4. Capturar Monitoreo, Actuator, log JSON, Mantenimiento, backup manual y prueba cron, carpeta de respaldos sin datos personales y resultados de pruebas. Documentar restauración aislada.
5. Actualizar GitHub con los archivos fuente y documentos. No compartir datos, logs, respaldos, token o contraseñas.

## 5. Referencias técnicas

- Spring Boot Actuator: https://docs.spring.io/spring-boot/3.5/reference/actuator/metrics.html
- Logs estructurados: https://docs.spring.io/spring-boot/3.5/reference/features/logging.html
- H2, respaldo y restauración: https://www.h2database.com/html/tutorial.html
