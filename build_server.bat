@echo off
setlocal
chcp 65001 >nul
set "JAVA_HOME=C:\Program Files\Java\jdk-21.0.12.1"
set "JAVAC=%JAVA_HOME%\bin\javac.exe"
set "JAR=%JAVA_HOME%\bin\jar.exe"

echo [1/3] Compiling Java classes with Java 8 bytecode compatibility (--release 8)...
if not exist bin mkdir bin
dir /s /b src\*.java > sources.txt
"%JAVAC%" --release 8 -encoding UTF-8 -d bin @sources.txt
if %ERRORLEVEL% neq 0 (
    echo Javac compilation failed!
    del sources.txt
    exit /b %ERRORLEVEL%
)
del sources.txt

echo [2/3] Copying resources...
if not exist bin\resources mkdir bin\resources
xcopy /E /I /Y src\resources bin\resources >nul

echo [3/3] Packaging MinecraftServerLauncher.jar...
echo Main-Class: serverlauncher.ServerLauncherMain> server_manifest.txt
"%JAR%" cfm MinecraftServerLauncher.jar server_manifest.txt -C bin .
if %ERRORLEVEL% neq 0 (
    echo Jar packaging failed!
    del server_manifest.txt
    exit /b %ERRORLEVEL%
)
del server_manifest.txt

echo Build completed successfully: MinecraftServerLauncher.jar
dir MinecraftServerLauncher.jar | findstr /i "MinecraftServerLauncher.jar"
