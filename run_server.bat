@echo off
setlocal
chcp 65001 >nul
title Minecraft Server Launcher

if exist "%~dp0MinecraftServerLauncher.jar.new" (
    move /Y "%~dp0MinecraftServerLauncher.jar.new" "%~dp0MinecraftServerLauncher.jar" >nul 2>&1
)

set "JAVA_CMD=java"
if exist "%APPDATA%\.minecraft\runtime\jre-8\bin\javaw.exe" (
    set "JAVA_CMD=%APPDATA%\.minecraft\runtime\jre-8\bin\javaw.exe"
) else if exist "C:\Program Files\Java\jdk-21.0.12.1\bin\javaw.exe" (
    set "JAVA_CMD=C:\Program Files\Java\jdk-21.0.12.1\bin\javaw.exe"
)

start "" "%JAVA_CMD%" -jar "%~dp0MinecraftServerLauncher.jar"
