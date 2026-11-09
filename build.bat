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

rem Optional: pass an assembly file to run right after compiling, e.g. build.bat test.asm
if not "%~1"=="" java -cp out Main %*

endlocal