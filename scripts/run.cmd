@echo off
chcp 65001 >nul
setlocal
REM Dev run: JavaFX SDK under .tools must be loaded via --module-path
set "ROOT=%~dp0.."
cd /d "%ROOT%"

if not defined JAVA_HOME (
  echo [ERROR] JDK not found. Set JAVA_HOME to your JDK directory.
  exit /b 1
)
set "JDK=%JAVA_HOME%"
if not exist "%JDK%\bin\java.exe" (
  echo [ERROR] JDK not found. Set JAVA_HOME to your JDK directory.
  exit /b 1
)

set "JFX_HOME="
for /d %%D in ("%ROOT%\.tools\javafx-sdk\*") do (
  if exist "%%D\lib\javafx.controls.jar" set "JFX_HOME=%%D"
)
if not defined JFX_HOME (
  echo [ERROR] JavaFX SDK not found in %ROOT%\.tools\javafx-sdk
  exit /b 1
)

if not exist "%ROOT%\build\classes\com\byconity\assistant\Main.class" (
  call "%ROOT%\scripts\build.cmd"
  if errorlevel 1 exit /b 1
)

"%JDK%\bin\java.exe" ^
  --module-path "%JFX_HOME%\lib" ^
  --add-modules javafx.controls ^
  -cp "%ROOT%\build\classes;%ROOT%\build\resource" ^
  com.byconity.assistant.Main %*
endlocal
