@echo off
chcp 65001 >nul
if not defined JAVA_HOME (
  echo [ERROR] JDK not found. Set JAVA_HOME to your JDK directory.
  exit /b 1
)
if not exist "%JAVA_HOME%\bin\javac.exe" (
  echo [ERROR] JDK not found. Set JAVA_HOME to your JDK directory.
  exit /b 1
)
echo === JAVA_HOME ===
echo %JAVA_HOME%
echo === java -version ===
"%JAVA_HOME%\bin\java.exe" -version 2>&1
echo === javac -version ===
"%JAVA_HOME%\bin\javac.exe" -version 2>&1
echo === jpackage --version ===
"%JAVA_HOME%\bin\jpackage.exe" --version 2>&1
echo === JavaFX SDK ===
dir /b "%~dp0..\.tools\javafx-sdk"
echo === WiX ===
where candle.exe 2>nul
where light.exe 2>nul
dir /b "%~dp0..\.tools\wix\candle.exe" 2>nul
echo === Git ===
git --version
