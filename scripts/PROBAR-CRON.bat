@echo off
setlocal
cd /d "%~dp0.."
echo Solo usar con el servidor anterior detenido. Ejecuta tareas cada minuto para verificar.
echo Deten con Ctrl+C al ver los resultados. La programacion normal no cambia.
set "JUANS_BACKUP_CRON=0 * * * * *"
set "JUANS_ALERTAS_CRON=0 * * * * *"
set "JUANS_BACKUP_DIR=backups/validacion-cron"
call mvn spring-boot:run
endlocal
