@echo off
cd /d "%~dp0.."
if not exist "target\juans-pos-1.0.0.jar" (echo Ejecuta COMPILAR-PROYECTO.bat primero. & pause & exit /b 1)
if not defined SUNAT_API_TOKEN echo AVISO: consulta documental sin token.
echo Abre http://localhost:8080 cuando el servidor este listo.
java -jar "target\juans-pos-1.0.0.jar"
pause
