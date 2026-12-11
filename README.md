# comp_structures_assembler

A SIC/XE two-pass assembler with a Swing desktop interface. It reads an assembly source file, performs pass-one address and symbol processing, performs pass-two object-code generation, and displays the source, intermediate listing, object code, and assembly errors in a window.

## Requirements

- Java Development Kit (JDK) 11 or newer
- The `javac` and `jar` commands available on `PATH`
- A graphical desktop session for the Swing interface

Check that Java is installed:

```powershell
java -version
javac -version
```

Run commands from the repository root so relative input and output paths are resolved correctly.

## Running from the terminal

### Windows

Compile and launch with one source file:

```powershell
.\build.bat tests\basic.asm
```

To compile only:

```powershell
.\build.bat
```

To run a previously built JAR:

```powershell
java -jar app.jar tests\basic.asm
```

### Linux/macOS or Git Bash

Compile and launch with one source file:

```bash
./build.sh tests/basic.asm
```

To compile only:

```bash
./build.sh
```

To build a JAR and launch it:

```bash
./jarify.sh tests/basic.asm
```

To run an existing JAR:

```bash
java -jar app.jar tests/basic.asm
```

### Compile and run without the helper scripts

```powershell
javac -d out Main.java src\*.java src\datastructs\*.java
java -cp out Main tests\basic.asm
```

On Linux/macOS, use `src/*.java src/datastructs/*.java` instead of the backslash paths.

## Expected input

Pass the assembly source file as the first command-line argument. The file may use either `.asm` or `.txt`, or another plain-text extension. Sample inputs are in [tests/](tests).

Source lines use the usual tab-or-space-separated assembly fields:

```text
[label]    [instruction/directive]    [operand]    [comment]
```

Examples:

```asm
COPY    START    0
FIRST   STL      RETADR
        LDA      #5
LOOP    J        LOOP
RETADR  RESW     1
        END      FIRST
```

Important input conventions:

- A label is recognized when the line begins in the first column. A labeled instruction should start with a label followed by whitespace.
- Lines beginning with `.` are comments.
- Text after an instruction is treated as a comment when separated by whitespace; the example files use a dot for readability.
- Labels and instructions are generally case-insensitive.
- Numeric constants may be decimal or hexadecimal where specified by an addressing or data directive.
- End the source with `END`; an operand may identify the execution start address.
- Use C-style literals such as `=C'EOF'` and X-style literals such as `=X'05'`.

The assembler supports:

- SIC/XE instruction formats 1, 2, 3, and 4
- Immediate (`#value`), indirect (`@value`), indexed (`value,X`), and extended (`+instruction`) addressing
- `BYTE`, `WORD`, `RESB`, and `RESW`
- `START`, `END`, `EQU`, `BASE`, `NOBASE`, `LTORG`, `USE`, `CSECT`, `EXTDEF`, and `EXTREF`
- Macro definitions and expansion using `MACRO` and `MEND`
- Multiple program blocks and control sections

See [tests/basic.asm](tests/basic.asm) for a small program and [tests/comprehensive.asm](tests/comprehensive.asm) for a broad feature example.

## What the application does

### Pass one

Pass one:

1. Reads and validates the source file.
2. Expands macros and processes repeated or parametrized instruction sequences.
3. Assigns addresses and calculates instruction sizes.
4. Builds the symbol table and literal table.
5. Processes program blocks, control sections, EQU expressions, and external symbols.
6. Writes the tab-separated intermediate file to `temp-file-loc/intmed.txt`.

### Pass two

Pass two:

1. Reads the pass-one intermediate file.
2. Resolves labels, literals, constants, base-relative addresses, PC-relative addresses, and external references.
3. Generates SIC/XE object-code instructions.
4. Builds header, definition, reference, text, modification, and end records.
5. Creates the human-readable intermediate listing shown in the window.

### Desktop interface

The GUI shows:

- **In File:** the original assembly source
- **Intermediate File:** locations, labels, instructions, operands, and generated object code
- **Object Code:** the assembled object-code records
- **Errors:** pass-one and pass-two diagnostics when assembly fails

Use **Export Intermediate File** to save the listing as a tab-separated text file. Use **Export Object Code** to save the object records as an `.obj` file.

## Generated files

- `temp-file-loc/intmed.txt`: intermediate file produced by pass one
- `out/object.txt`: object-code output created by pass-two standalone processing
- `out/`: compiled Java class files
- `app.jar`: executable JAR created by `jarify.sh` or `jarify.bat`

## Tests

The repository includes assembly fixtures in [tests/](tests). To run the test harness, compile the project and then launch `RunTests`:

```powershell
javac -d out Main.java src\*.java src\datastructs\*.java RunTests.java
java -cp out RunTests
```

