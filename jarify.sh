#!/usr/bin/env sh
set -e
cd "$(dirname "$0")"

mkdir -p out

if ! javac -d out Main.java src/*.java src/datastructs/*.java; then
    echo "Compile failed." >&2
    exit 1
fi
echo "Compile OK."

# Package into an executable jar (Main is the entry point)
if ! jar cfe app.jar Main -C out .; then
    echo "Jar creation failed." >&2
    exit 1
fi
echo "Built app.jar"

# Optional: pass an assembly file to run right after building, e.g. ./build.sh test.asm
if [ $# -gt 0 ]; then
    java -jar app.jar "$@"
fi