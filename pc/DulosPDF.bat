@echo off
setlocal
title Dulos PDF - PC
cd /d "%~dp0"

set "APP_HTML=%~dp0DulosPDF-PC.html"
if not exist "%APP_HTML%" (
    echo [Error] No se encontro DulosPDF-PC.html en la misma carpeta que este archivo .bat.
    echo Asegurate de tener DulosPDF.bat y DulosPDF-PC.html juntos en D:\Dulos PDF\
    pause
    exit /b 1
)

set "APP_URL=file:///%APP_HTML:\=/%"

:: Preferir Microsoft Edge o Google Chrome en modo aplicacion de escritorio
set "EDGE1=%ProgramFiles(x86)%\Microsoft\Edge\Application\msedge.exe"
set "EDGE2=%ProgramFiles%\Microsoft\Edge\Application\msedge.exe"
set "CHROME1=%ProgramFiles%\Google\Chrome\Application\chrome.exe"
set "CHROME2=%ProgramFiles(x86)%\Google\Chrome\Application\chrome.exe"
set "CHROME3=%LocalAppData%\Google\Chrome\Application\chrome.exe"

if exist "%EDGE1%" (
    start "" "%EDGE1%" --app="%APP_URL%" --window-size=1280,820
    exit /b 0
)
if exist "%EDGE2%" (
    start "" "%EDGE2%" --app="%APP_URL%" --window-size=1280,820
    exit /b 0
)
if exist "%CHROME1%" (
    start "" "%CHROME1%" --app="%APP_URL%" --window-size=1280,820
    exit /b 0
)
if exist "%CHROME2%" (
    start "" "%CHROME2%" --app="%APP_URL%" --window-size=1280,820
    exit /b 0
)
if exist "%CHROME3%" (
    start "" "%CHROME3%" --app="%APP_URL%" --window-size=1280,820
    exit /b 0
)

:: Respaldo: abrir en el navegador predeterminado de Windows
start "" "%APP_HTML%"
exit /b 0
