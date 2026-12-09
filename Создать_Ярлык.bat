@echo off
setlocal
set "DIR=%~dp0"
if "%DIR:~-1%"=="\" set "DIR=%DIR:~0,-1%"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$ws = New-Object -ComObject WScript.Shell; $d = [Environment]::GetFolderPath('Desktop'); foreach ($dest in @((Join-Path $d 'Minecraft Launcher.lnk'), (Join-Path '%DIR%' 'Minecraft Launcher.lnk'))) { $s = $ws.CreateShortcut($dest); $s.TargetPath = Join-Path '%DIR%' 'run.bat'; $s.WorkingDirectory = '%DIR%'; $s.IconLocation = (Join-Path '%DIR%' 'launcher_icon.ico') + ',0'; $s.WindowStyle = 7; $s.Save() }"
echo Shortcut "Minecraft Launcher" created on Desktop and in launcher folder!
pause