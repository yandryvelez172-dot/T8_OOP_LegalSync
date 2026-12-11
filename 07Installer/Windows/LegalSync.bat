@echo off
setlocal EnableDelayedExpansion
cd /d "%~dp0"

if not exist "%~dp0LegalSync.jar" (
    echo [ERROR] No se encontro LegalSync.jar en "%~dp0".
    pause
    exit /b 1
)

if exist "%~dp0LegalSync.vbs" (
    start "" "%SystemRoot%\System32\wscript.exe" "%~dp0LegalSync.vbs"
    exit /b 0
)

where javaw >nul 2>&1
if errorlevel 1 (
    echo [ERROR] No se detecto Java ^(JDK 24 o superior^) en el sistema.
    echo Por favor, instale JDK 24 o superior para ejecutar LegalSync.
    pause
    exit /b 1
)

start "" javaw -Dfile.encoding=UTF-8 -jar "%~dp0LegalSync.jar"
exit /b 0
