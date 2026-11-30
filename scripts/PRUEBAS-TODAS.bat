@echo off
cd /d "%~dp0.."
call mvn test
if errorlevel 1 (echo Pruebas fallidas. & pause & exit /b 1)
echo Revisa target\surefire-reports para obtener los resultados reales.
pause
