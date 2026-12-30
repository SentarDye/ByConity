@echo off
chcp 65001 >nul
setlocal
set "ROOT=%~dp0.."
cd /d "%ROOT%"
set "MODE=%~1"
if not defined MODE set "MODE=all"

if not defined JAVA_HOME (
  echo [ERROR] JDK not found. Set JAVA_HOME to your JDK directory.
  exit /b 1
)
set "JDK=%JAVA_HOME%"
if not exist "%JDK%\bin\jpackage.exe" (
  echo [ERROR] JDK not found. Set JAVA_HOME to your JDK directory.
  exit /b 1
)

set "JFX_HOME="
for /d %%D in ("%ROOT%\.tools\javafx-sdk\*") do (
  if exist "%%D\lib\javafx.controls.jar" set "JFX_HOME=%%D"
)
if not defined JFX_HOME (
  echo [ERROR] JavaFX SDK not found
  exit /b 1
)

if not exist "%ROOT%\build\ByConityAssistant.jar" call "%ROOT%\scripts\build.cmd"
if errorlevel 1 exit /b 1

echo [1/3] Create JavaFX jmods from SDK (jmods not bundled in Windows SDK)...
set "JMODS=%ROOT%\build\jfx-jmods"
set "JFX_LIBS=%ROOT%\build\jfx-libs"
if exist "%JMODS%" rmdir /s /q "%JMODS%"
if exist "%JFX_LIBS%" rmdir /s /q "%JFX_LIBS%"
mkdir "%JMODS%" "%JFX_LIBS%"
for %%F in ("%JFX_HOME%\bin\*.dll") do (
  set "N=%%~nxF"
  setlocal EnableDelayedExpansion
  if not "!N:~0,10!"=="api-ms-win-" if /i not "!N!"=="ucrtbase.dll" if /i not "!N:~0,13!"=="vcruntime140" if /i not "!N:~0,9!"=="msvcp140" copy /y "%%F" "%JFX_LIBS%\" >nul
  endlocal
)
"%JDK%\bin\jmod.exe" create --class-path "%JFX_HOME%\lib\javafx.base.jar" --compress zip-6 "%JMODS%\javafx.base.jmod"
"%JDK%\bin\jmod.exe" create --class-path "%JFX_HOME%\lib\javafx.graphics.jar" --libs "%JFX_LIBS%" --compress zip-6 "%JMODS%\javafx.graphics.jmod"
"%JDK%\bin\jmod.exe" create --class-path "%JFX_HOME%\lib\javafx.controls.jar" --compress zip-6 "%JMODS%\javafx.controls.jmod"

set "RUNTIME=%ROOT%\build\runtime"
if exist "%RUNTIME%" rmdir /s /q "%RUNTIME%"
"%JDK%\bin\jlink.exe" --module-path "%JMODS%" --add-modules java.base,java.desktop,java.logging,java.prefs,java.net.http,jdk.crypto.ec,jdk.crypto.mscapi,javafx.base,javafx.graphics,javafx.controls --output "%RUNTIME%" --strip-debug --compress zip-6 --no-header-files --no-man-pages
if errorlevel 1 exit /b 1

if /i "%MODE%"=="runtime" exit /b 0

if exist "%ROOT%\build\appinput" rmdir /s /q "%ROOT%\build\appinput"
mkdir "%ROOT%\build\appinput"
copy /y "%ROOT%\build\ByConityAssistant.jar" "%ROOT%\build\appinput\" >nul

if exist "%ROOT%\.tools\wix\candle.exe" set "PATH=%ROOT%\.tools\wix;%PATH%"
set "ICON=%ROOT%\src\main\resources\icons\byconity.ico"
set "COMMON=--name ByConity辅助 --app-version 1.0.0 --vendor ByConityStudy --description ByConity_SQL_离线学习辅助工具 --input "%ROOT%\build\appinput" --main-jar ByConityAssistant.jar --main-class com.byconity.assistant.Main --icon "%ICON%" --runtime-image "%RUNTIME%""

if /i "%MODE%"=="all" goto :do_both
if /i "%MODE%"=="app-image" goto :do_portable
if /i "%MODE%"=="exe" goto :do_installer
echo [ERROR] Unknown MODE: %MODE% (use all ^| app-image ^| exe)
exit /b 1

:do_both
call :build_portable
if errorlevel 1 exit /b 1
call :build_installer
if errorlevel 1 exit /b 1
goto :done

:do_portable
call :build_portable
if errorlevel 1 exit /b 1
goto :done

:do_installer
call :build_installer
if errorlevel 1 exit /b 1
goto :done

:build_portable
echo [2/3] Build portable app at release\ByConity辅助.exe (no --win-console)...
if exist "%ROOT%\build\portable-stage" rmdir /s /q "%ROOT%\build\portable-stage"
"%JDK%\bin\jpackage.exe" --type app-image %COMMON% --dest "%ROOT%\build\portable-stage"
if errorlevel 1 exit /b 1
if exist "%ROOT%\release\app" rmdir /s /q "%ROOT%\release\app"
if exist "%ROOT%\release\runtime" rmdir /s /q "%ROOT%\release\runtime"
if exist "%ROOT%\release\ByConity辅助.exe" del /q "%ROOT%\release\ByConity辅助.exe"
move /y "%ROOT%\build\portable-stage\ByConity辅助\ByConity辅助.exe" "%ROOT%\release\" >nul
move /y "%ROOT%\build\portable-stage\ByConity辅助\app" "%ROOT%\release\" >nul
move /y "%ROOT%\build\portable-stage\ByConity辅助\runtime" "%ROOT%\release\" >nul
rmdir /s /q "%ROOT%\build\portable-stage" >nul 2>&1
exit /b 0

:build_installer
echo [2/3] Build installer at release\installer\ByConity辅助-安装器.exe (no --win-console)...
if not exist "%ROOT%\release\installer" mkdir "%ROOT%\release\installer"
"%JDK%\bin\jpackage.exe" --type exe %COMMON% --dest "%ROOT%\release\installer" --win-menu --win-shortcut --win-dir-chooser --win-per-user-install
if errorlevel 1 exit /b 1
if exist "%ROOT%\release\installer\ByConity辅助-1.0.0.exe" move /y "%ROOT%\release\installer\ByConity辅助-1.0.0.exe" "%ROOT%\release\installer\ByConity辅助-安装器.exe" >nul
if exist "%ROOT%\release\installer\ByConity辅助.exe" move /y "%ROOT%\release\installer\ByConity辅助.exe" "%ROOT%\release\installer\ByConity辅助-安装器.exe" >nul
exit /b 0

:done
echo [3/3] Done: %ROOT%\release
endlocal
