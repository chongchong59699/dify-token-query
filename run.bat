@echo off
setlocal
cd /d "%~dp0"

set "JAR_FILE="
if exist "dify-token-query-tool.jar" set "JAR_FILE=dify-token-query-tool.jar"
if "%JAR_FILE%"=="" if exist "target\dify-token-query-tool.jar" set "JAR_FILE=target\dify-token-query-tool.jar"

if "%JAR_FILE%"=="" (
  echo [ERROR] dify-token-query-tool.jar not found.
  echo Please run: mvn clean package
  pause
  exit /b 1
)

set "JAVA_CMD=java"
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\java.exe" (
  set "JAVA_CMD=%JAVA_HOME%\bin\java.exe"
)

where "%JAVA_CMD%" >nul 2>nul
if errorlevel 1 (
  if not exist "%JAVA_CMD%" (
    echo [ERROR] Java runtime not found. Please install JDK/JRE 8 or newer and ensure java is in PATH.
    pause
    exit /b 1
  )
)

start "" /b "%JAVA_CMD%" -Dfile.encoding=UTF-8 -Dawt.useSystemAAFontSettings=lcd -Dswing.aatext=true -Dsun.java2d.d3d=false -jar "%JAR_FILE%"
endlocal
