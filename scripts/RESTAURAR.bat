@echo off
cd /d "%~dp0.."
powershell -NoProfile -File "%~dp0RESTAURAR-H2.ps1"
if errorlevel 1 echo Restauracion no realizada o fallida.
pause
