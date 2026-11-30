@echo off
cd /d "%~dp0.."
call mvn clean verify
if errorlevel 1 (echo ERROR: compilacion o pruebas fallidas. & pause & exit /b 1)
echo JAR generado: target\juans-pos-1.0.0.jar
pause
