if [ $# -eq 0 ]; then
    echo "<Error> Please pass a file to run the assembler"
    exit 1
fi

if [ $# -gt 0 ]; then
    java -jar app.jar "$@"
    exit 0
fi