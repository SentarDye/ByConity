@echo off
chcp 65001 >nul
setlocal
set "ROOT=%~dp0.."
cd /d "%ROOT%"

if not defined JAVA_HOME (
  echo [ERROR] JDK not found. Set JAVA_HOME to your JDK directory.
  exit /b 1
)
set "JDK=%JAVA_HOME%"
if not exist "%JDK%\bin\javac.exe" (
  echo [ERROR] JDK not found. Set JAVA_HOME to your JDK directory.
  exit /b 1
)
echo [1/4] JDK: %JDK%

set "JFX_HOME="
for /d %%D in ("%ROOT%\.tools\javafx-sdk\*") do (
  if exist "%%D\lib\javafx.controls.jar" set "JFX_HOME=%%D"
)
if not defined JFX_HOME (
  echo [ERROR] JavaFX SDK not found in %ROOT%\.tools\javafx-sdk
  exit /b 1
)
echo [2/4] JavaFX: %JFX_HOME%

if exist "%ROOT%\build\classes" rmdir /s /q "%ROOT%\build\classes"
if exist "%ROOT%\build\resource" rmdir /s /q "%ROOT%\build\resource"
mkdir "%ROOT%\build\classes" "%ROOT%\build\resource"

echo [3/4] Compiling...
dir /s /b "%ROOT%\src\main\java\*.java" > "%ROOT%\build\sources.txt"
"%JDK%\bin\javac.exe" --release 26 -encoding UTF-8 -cp "%JFX_HOME%\lib\*" -d "%ROOT%\build\classes" @"%ROOT%\build\sources.txt"
if errorlevel 1 exit /b 1

xcopy /e /y /q "%ROOT%\src\main\resources\*" "%ROOT%\build\resource\" >nul
"%JDK%\bin\jar.exe" --create --file "%ROOT%\build\ByConityAssistant.jar" -C "%ROOT%\build\classes" . -C "%ROOT%\build\resource" .
echo [4/4] Built: %ROOT%\build\ByConityAssistant.jar
endlocal
