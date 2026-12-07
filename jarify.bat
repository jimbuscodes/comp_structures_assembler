@echo off
setlocal
cd /d "%~dp0"

if not exist out mkdir out

javac -d out Main.java src\*.java src\datastructs\*.java
if errorlevel 1 (
    echo Compile failed.
    exit /b 1
)
echo Compile OK.

rem Package into an executable jar (Main is the entry point)
jar cfe app.jar Main -C out .
if errorlevel 1 (
    echo Jar creation failed.
    exit /b 1
)
echo Built app.jar

rem Optional: pass an assembly file to run right after building, e.g. build.bat test.asm
if not "%~1"=="" java -jar app.jar %*

endlocal