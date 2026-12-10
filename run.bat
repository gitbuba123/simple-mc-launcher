@echo off
setlocal EnableDelayedExpansion
chcp 65001 >nul 2>&1

if exist "%~dp0MinecraftLauncher.jar.new" (
    move /Y "%~dp0MinecraftLauncher.jar.new" "%~dp0MinecraftLauncher.jar" >nul 2>&1
)

if not exist "%~dp0MinecraftLauncher.jar" (
    echo [ERROR] MinecraftLauncher.jar not found near this script!
    pause
    exit /b 1
)

set "JAVA_CMD="
set "PORTABLE_JRE=%APPDATA%\.minecraft\runtime\jre-8"

if exist "%PORTABLE_JRE%\bin\javaw.exe" (
    set "JAVA_CMD=%PORTABLE_JRE%\bin\javaw.exe"
)

if not defined JAVA_CMD (
    where javaw >nul 2>&1
    if !ERRORLEVEL!==0 set "JAVA_CMD=javaw"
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
    echo ====================================================================
    echo  Java not found. Downloading portable Java 8 ^(Adoptium Temurin^)...
    echo  Java не найдена. Автоматическая загрузка Java 8 ^(1 раз, ~40 MB^)...
    echo ====================================================================
    echo.

    set "JRE_ARCH=x32"
    if /i "%PROCESSOR_ARCHITECTURE%"=="AMD64" set "JRE_ARCH=x64"
    if /i "%PROCESSOR_ARCHITEW6432%"=="AMD64" set "JRE_ARCH=x64"

    set "JRE_URL=https://api.adoptium.net/v3/binary/latest/8/ga/windows/!JRE_ARCH!/jre/hotspot/normal/eclipse"
    set "RUNTIME_DIR=%APPDATA%\.minecraft\runtime"
    set "JRE_ZIP=!RUNTIME_DIR!\temurin8_boot.zip"
    set "JRE_TMP=!RUNTIME_DIR!\_jre_tmp"

    if not exist "!RUNTIME_DIR!" mkdir "!RUNTIME_DIR!"
    if exist "!JRE_ZIP!" del /f /q "!JRE_ZIP!" >nul 2>&1
    if exist "!JRE_TMP!" rmdir /s /q "!JRE_TMP!" >nul 2>&1

    where curl.exe >nul 2>&1
    if !ERRORLEVEL!==0 (
        curl.exe -fL --progress-bar "!JRE_URL!" -o "!JRE_ZIP!"
    ) else (
        powershell -NoProfile -ExecutionPolicy Bypass -Command "[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12; Invoke-WebRequest -Uri '!JRE_URL!' -OutFile '!JRE_ZIP!' -UseBasicParsing"
    )

    if not exist "!JRE_ZIP!" (
        echo.
        echo [ERROR] Failed to download Java 8. Check your internet connection or install from https://adoptium.net/
        echo [ОШИБКА] Не удалось скачать Java 8. Проверьте интернет или установите с https://adoptium.net/
        pause
        exit /b 1
    )

    echo.
    echo Extracting Java 8... / Распаковка Java 8...
    powershell -NoProfile -ExecutionPolicy Bypass -Command "Expand-Archive -Path '!JRE_ZIP!' -DestinationPath '!JRE_TMP!' -Force"

    if exist "%PORTABLE_JRE%" rmdir /s /q "%PORTABLE_JRE%" >nul 2>&1
    for /d %%I in ("!JRE_TMP!\*") do (
        move /Y "%%I" "%PORTABLE_JRE%" >nul 2>&1
    )

    if exist "!JRE_ZIP!" del /f /q "!JRE_ZIP!" >nul 2>&1
    if exist "!JRE_TMP!" rmdir /s /q "!JRE_TMP!" >nul 2>&1

    if exist "%PORTABLE_JRE%\bin\javaw.exe" (
        set "JAVA_CMD=%PORTABLE_JRE%\bin\javaw.exe"
        echo Java 8 installed successfully! Launching...
    ) else (
        echo [ERROR] Failed to extract Java 8. Please install Java from https://adoptium.net/
        pause
        exit /b 1
    )
)

start "" "%JAVA_CMD%" -jar "%~dp0MinecraftLauncher.jar"
