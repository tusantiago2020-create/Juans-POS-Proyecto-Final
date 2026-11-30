@echo off
cd /d "%~dp0.."
echo Estado de carpetas locales (no borra datos):
if exist logs dir /-c logs
if exist backups dir /-c backups\*.zip
if not exist backups echo Aun no hay copias. Genera una desde Mantenimiento.
echo Para una copia en linea: inicia sesion ADMIN y usa Generar copia de seguridad.
echo Para restaurar: detiene el servidor y ejecuta RESTAURAR.bat.
pause
