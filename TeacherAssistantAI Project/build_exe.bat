@echo off
setlocal EnableExtensions EnableDelayedExpansion
title Build Teacher Assistant AI

rem ============================================================
rem  Teacher Assistant AI - build script
rem  Result:  dist\TeacherAssistantAI\TeacherAssistantAI.exe   (portable, has its own Java)
rem           installer\TeacherAssistantAI_Setup_<version>.exe  (installer, needs Inno Setup 6)
rem  Put this file, TeacherAssistantAI.iss, app.ico and pom.xml in the project folder.
rem ============================================================

rem ===== Settings (change only if your paths are different) =====
set "APP=TeacherAssistantAI"
set "MAINCLASS=com.teacherassistant.Main"
set "NB_JDK=C:\Program Files\Apache NetBeans\jdk"
set "NB_MVN=C:\Program Files\Apache NetBeans\java\maven\bin\mvn.cmd"
rem ==============================================================

cd /d "%~dp0"

rem ---------- find a JDK that has jpackage ----------
set "JDK="
if defined JAVA_HOME if exist "%JAVA_HOME%\bin\jpackage.exe" set "JDK=%JAVA_HOME%"
if not defined JDK if exist "%NB_JDK%\bin\jpackage.exe" set "JDK=%NB_JDK%"
if not defined JDK for /d %%d in ("%ProgramFiles%\Java\jdk*" "%ProgramFiles%\Eclipse Adoptium\jdk*" "%ProgramFiles%\Microsoft\jdk*" "%ProgramFiles%\Amazon Corretto\jdk*" "%ProgramFiles%\Zulu\zulu*") do if exist "%%~d\bin\jpackage.exe" set "JDK=%%~d"
if not defined JDK goto nojdk
echo Using JDK : %JDK%

rem ---------- find Maven ----------
set "MVN="
if exist "%NB_MVN%" set "MVN=%NB_MVN%"
if not defined MVN for %%m in (mvn.cmd) do if not "%%~$PATH:m"=="" set "MVN=%%~$PATH:m"
if not defined MVN goto nomaven
echo Using Maven: %MVN%

rem ---------- read version from pom.xml ----------
if not exist pom.xml goto nopom
set "VER="
for /f "usebackq delims=" %%v in (`powershell -NoProfile -Command "$p=[xml](Get-Content -LiteralPath 'pom.xml'); if($p.project.version){$p.project.version}else{$p.project.parent.version}"`) do set "VER=%%v"
if "%VER%"=="" set "VER=1.0.0"
set "VER=%VER:-SNAPSHOT=%"
echo Version   : %VER%

rem ---------- icon (optional) ----------
set "ICON="
if exist app.ico set "ICON=--icon app.ico"
if not exist app.ico echo NOTE: app.ico not found - the app will use the default icon.

set "JAVA_HOME=%JDK%"

echo.
echo [1/3] Building the JAR with Maven...
call "%MVN%" clean package -q -DskipTests
if errorlevel 1 goto fail

rem pick the shaded JAR (not the original-*.jar, not *-sources)
set "JARFILE="
for %%f in (target\*.jar) do (
  set "N=%%~nxf"
  if /i not "!N:~0,9!"=="original-" if /i not "!N:~-12!"=="-sources.jar" if /i not "!N:~-11!"=="-javadoc.jar" set "JARFILE=%%~nxf"
)
if not defined JARFILE goto nojar
echo JAR       : target\%JARFILE%

echo.
echo [2/3] Creating the app folder with its own Java...
if exist input rmdir /s /q input
if exist dist rmdir /s /q dist
mkdir input
copy "target\%JARFILE%" input\ >nul
"%JDK%\bin\jpackage.exe" --type app-image --name %APP% --input input --main-jar "%JARFILE%" --main-class %MAINCLASS% --dest dist --app-version %VER% %ICON% --vendor "Teacher Assistant AI" --description "AI-based teacher assistant" --add-modules java.base,java.desktop,java.sql,java.logging,java.net.http,java.naming,java.xml,java.management,java.prefs,jdk.unsupported,jdk.crypto.ec --java-options "--enable-native-access=ALL-UNNAMED" --java-options "-Dfile.encoding=UTF-8" --java-options "-Xmx1g"
if errorlevel 1 goto fail
if not exist "dist\%APP%\%APP%.exe" goto fail

echo.
echo [3/3] Creating the installer (Setup.exe)...
set "ISCC="
if exist "%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe" set "ISCC=%ProgramFiles(x86)%\Inno Setup 6\ISCC.exe"
if not defined ISCC if exist "%ProgramFiles%\Inno Setup 6\ISCC.exe" set "ISCC=%ProgramFiles%\Inno Setup 6\ISCC.exe"
if not defined ISCC if exist "%LocalAppData%\Programs\Inno Setup 6\ISCC.exe" set "ISCC=%LocalAppData%\Programs\Inno Setup 6\ISCC.exe"
if not defined ISCC goto noiscc
if not exist TeacherAssistantAI.iss goto noiss

"%ISCC%" /Q /DMyAppVersion=%VER% TeacherAssistantAI.iss
if errorlevel 1 goto fail

echo.
echo ============================================================
echo  DONE
echo    Installer : installer\%APP%_Setup_%VER%.exe   (give this to other computers)
echo    Portable  : dist\%APP%\%APP%.exe
echo ============================================================
if exist installer explorer "installer"
pause
exit /b 0

:noiscc
echo.
echo Inno Setup 6 was not found, so only the portable folder was made:
echo   dist\%APP%\%APP%.exe   (zip the whole "%APP%" folder to share it)
echo For a Setup.exe installer, install the free "Inno Setup 6" (jrsoftware.org) and run this file again.
if exist dist explorer "dist\%APP%"
pause
exit /b 0

:noiss
echo TeacherAssistantAI.iss is missing from this folder.
goto fail

:nojdk
echo No JDK with jpackage.exe was found.
echo Install JDK 17 or newer, or edit NB_JDK at the top of this file.
goto fail

:nomaven
echo Maven was not found.
echo Edit NB_MVN at the top of this file, or add mvn to your PATH.
goto fail

:nopom
echo pom.xml was not found. Run this file from the project folder.
goto fail

:nojar
echo No JAR was found in the target folder.
echo Check that the maven-shade-plugin is in pom.xml (it must make one JAR with all libraries inside).
goto fail

:fail
echo.
echo BUILD FAILED - read the messages above.
pause
exit /b 1
