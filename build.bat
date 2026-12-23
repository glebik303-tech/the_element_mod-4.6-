@echo off
cd /d "%~dp0"
for /d %%D in ("%ProgramFiles%\Eclipse Adoptium\jdk-8*") do set "JAVA_HOME=%%D"
if not exist "%JAVA_HOME%\bin\javac.exe" (
  echo JDK 8 not found. Install Temurin JDK 8 and run this file again.
  pause
  exit /b 1
)
if not exist mdk.zip curl -fL -o mdk.zip https://maven.minecraftforge.net/net/minecraftforge/forge/1.16.5-36.2.34/forge-1.16.5-36.2.34-mdk.zip
if errorlevel 1 goto fail
if exist mdk rmdir /s /q mdk
mkdir mdk
tar -xf mdk.zip -C mdk
if errorlevel 1 goto fail
rmdir /s /q mdk\src
xcopy /e /i /q src mdk\src >nul
echo.>> mdk\build.gradle
echo tasks.withType(JavaCompile) { options.encoding = 'UTF-8' }>> mdk\build.gradle
cd mdk
call gradlew.bat build --no-daemon > ..\log.txt 2>&1
if errorlevel 1 (cd .. & goto fail)
cd ..
copy /y mdk\build\libs\*.jar elements-mod.jar >nul
echo DONE: elements-mod.jar
pause
exit /b 0
:fail
echo BUILD FAILED. Send me the file log.txt
pause
exit /b 1
