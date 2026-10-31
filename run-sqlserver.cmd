@echo off
setlocal
cd /d "%~dp0"
set "UEHVIVU_JAVA=C:\Program Files\Java\jdk-21\bin\java.exe"
if not exist "%UEHVIVU_JAVA%" (
  echo Java 21 not found. Install JDK 21 or edit UEHVIVU_JAVA in this file.
  exit /b 1
)
"%UEHVIVU_JAVA%" "scripts\SqlServerLauncher.java" %*
exit /b %errorlevel%
