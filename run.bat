@echo off
setlocal

if exist "%~dp0MinecraftLauncher.jar.new" (
    move /Y "%~dp0MinecraftLauncher.jar.new" "%~dp0MinecraftLauncher.jar" >nul 2>&1
)

if not exist "%~dp0MinecraftLauncher.jar" (
    echo [ERROR] MinecraftLauncher.jar not found near this script!
    pause
    exit /b 1
)

set "JAVA_CMD="

where javaw >nul 2>&1
if %ERRORLEVEL%==0 set "JAVA_CMD=javaw"

if not defined JAVA_CMD if exist "%APPDATA%\.minecraft\runtime\jre-8\bin\javaw.exe" (
    set "JAVA_CMD=%APPDATA%\.minecraft\runtime\jre-8\bin\javaw.exe"
)

if not defined JAVA_CMD if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javaw.exe" (
    set "JAVA_CMD=%JAVA_HOME%\bin\javaw.exe"
)

if not defined JAVA_CMD (
    for /d %%D in ("%ProgramFiles%\Java\*") do (
        if exist "%%D\bin\javaw.exe" set "JAVA_CMD=%%D\bin\javaw.exe"
    )
)

if not defined JAVA_CMD (
    for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\*") do (
        if exist "%%D\bin\javaw.exe" set "JAVA_CMD=%%D\bin\javaw.exe"
    )
)

if not defined JAVA_CMD (
    for /d %%D in ("%ProgramFiles(x86)%\Java\*") do (
        if exist "%%D\bin\javaw.exe" set "JAVA_CMD=%%D\bin\javaw.exe"
    )
)

if not defined JAVA_CMD (
    echo [ERROR] Java 8+ was not found on this PC.
    echo Please install Java from https://adoptium.net/ and try again.
    pause
    exit /b 1
)

start "" "%JAVA_CMD%" -jar "%~dp0MinecraftLauncher.jar"
