@echo off
cd /d "%~dp0"
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0tools\Build.ps1" -Target android
if errorlevel 1 echo ERROR: revisa el mensaje anterior.
pause
