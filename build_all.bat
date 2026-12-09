@echo off
setlocal

set "JAVAC="
set "JAR="

if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" if exist "%JAVA_HOME%\bin\jar.exe" (
    set "JAVAC=%JAVA_HOME%\bin\javac.exe"
    set "JAR=%JAVA_HOME%\bin\jar.exe"
)

if not defined JAVAC (
    where javac >nul 2>&1 && where jar >nul 2>&1 && (
        set "JAVAC=javac"
        set "JAR=jar"
    )
)

if not defined JAVAC (
    for /d %%D in ("%ProgramFiles%\Java\jdk*") do (
        if exist "%%D\bin\javac.exe" if exist "%%D\bin\jar.exe" (
            set "JAVAC=%%D\bin\javac.exe"
            set "JAR=%%D\bin\jar.exe"
        )
    )
)

if not defined JAVAC (
    for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk*") do (
        if exist "%%D\bin\javac.exe" if exist "%%D\bin\jar.exe" (
            set "JAVAC=%%D\bin\javac.exe"
            set "JAR=%%D\bin\jar.exe"
        )
    )
)

if not defined JAVAC (
    echo [ERROR] JDK javac and jar not found. Please install JDK 8+ and set JAVA_HOME.
    exit /b 1
)

echo Using JDK compiler: %JAVAC%

set "LW_JAR=%APPDATA%\.minecraft\libraries\net\minecraft\launchwrapper\1.6\launchwrapper-1.6.jar"
set "ASM_JAR=%APPDATA%\.minecraft\libraries\org\ow2\asm\asm-all\4.1\asm-all-4.1.jar"
if exist "%LW_JAR%" if exist "%ASM_JAR%" (
    echo [0/4] Building retrofix-1.0.jar...
    if exist build_retrofix rmdir /s /q build_retrofix
    mkdir build_retrofix
    dir /s /b retrofix_src\*.java > retrofix_sources.txt
    "%JAVAC%" --release 8 -encoding UTF-8 -cp "%LW_JAR%;%ASM_JAR%" -d build_retrofix @retrofix_sources.txt
    if errorlevel 1 (
        del retrofix_sources.txt
        exit /b 1
    )
    del retrofix_sources.txt
    "%JAR%" cf src\resources\retrofix-1.0.jar -C build_retrofix .
    rmdir /s /q build_retrofix
)

if exist lan_agent_src\lanagent\LanOfflineAgent.java (
    echo [0.5/4] Building lan-offline-agent.jar...
    if exist build_lan_agent rmdir /s /q build_lan_agent
    mkdir build_lan_agent
    "%JAVAC%" --release 8 -encoding UTF-8 -d build_lan_agent lan_agent_src\lanagent\LanOfflineAgent.java
    if errorlevel 1 exit /b 1
    echo Premain-Class: lanagent.LanOfflineAgent> lan_agent_manifest.txt
    echo Can-Redefine-Classes: false>> lan_agent_manifest.txt
    "%JAR%" cfm src\resources\lan-offline-agent.jar lan_agent_manifest.txt -C build_lan_agent .
    del lan_agent_manifest.txt
    rmdir /s /q build_lan_agent
)

echo [1/4] Compiling Java classes with Java 8 bytecode compatibility...
if not exist bin mkdir bin
dir /s /b src\*.java > sources.txt
"%JAVAC%" --release 8 -encoding UTF-8 -d bin @sources.txt
if errorlevel 1 (
    echo Javac compilation failed!
    del sources.txt
    exit /b 1
)
del sources.txt

echo [2/4] Copying resources...
if not exist bin\resources mkdir bin\resources
xcopy /E /I /Y src\resources bin\resources >nul

set "BUILD_ERR=0"

echo [3/4] Packaging MinecraftServerLauncher.jar...
echo Main-Class: serverlauncher.ServerLauncherMain> server_manifest.txt
"%JAR%" cfm MinecraftServerLauncher.jar server_manifest.txt -C bin .
if errorlevel 1 (
    echo WARNING: MinecraftServerLauncher.jar is currently open or locked!
    set "BUILD_ERR=1"
)
del server_manifest.txt

echo [4/4] Packaging MinecraftLauncher.jar...
echo Main-Class: launcher.Main> client_manifest.txt
"%JAR%" cfm MinecraftLauncher.jar client_manifest.txt -C bin .
if errorlevel 1 (
    echo WARNING: MinecraftLauncher.jar is locked. Writing MinecraftLauncher.jar.new instead...
    "%JAR%" cfm MinecraftLauncher.jar.new client_manifest.txt -C bin .
)
del client_manifest.txt

if "%BUILD_ERR%"=="1" exit /b 1
echo Build completed successfully!