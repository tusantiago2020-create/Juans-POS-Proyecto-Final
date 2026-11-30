@echo off
cd /d "%~dp0.."
call mvn -Dtest=SeguridadIntegracionTest,MdcRequestFilterTest,MejorasControllerDniTest test
if errorlevel 1 (echo Pruebas fallidas. Revisa target\surefire-reports. & pause & exit /b 1)
echo Pruebas completadas. Evidencias en target\surefire-reports.
pause
