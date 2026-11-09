#!/usr/bin/env bash
set -e
cd "$(dirname "$0")"
 
mkdir -p out
 
javac -d out Main.java src/*.java src/datastructs/*.java
echo "Compile OK."
 
# Optional: pass an assembly file to run right after compiling, e.g. ./build.sh test.asm
if [ $# -gt 0 ]; then
    java -cp out Main "$@"
fi