# Pass Two Documentation

## Purpose

`PassTwo` is the second pass of the assembler. It reads the intermediate file
created by [`PassOne`](./PassOne.java), resolves labels and literals, converts
assembly statements into object code, and builds:

1. A header record
2. Text records containing object code
3. Modification records for relocatable format 4 addresses
4. An end record
5. A human-readable listing

The class is written for the SIC/XE instruction set and supports instruction
formats 1, 2, 3, and 4.

## Input: intermediate file

Pass two expects one tab-separated record per source statement:

```text
location<TAB>label<TAB>instruction<TAB>operands<TAB>comment
```

The location is hexadecimal. For example:

```text
1000<TAB>TEST<TAB>START<TAB>1000<TAB>
1000<TAB><TAB>LDA<TAB>#5<TAB>load a constant
1003<TAB><TAB>END<TAB>TEST<TAB>
```

`readIntermediate()` converts each record into the `PassOne.Instruction`
record. While reading, it reconstructs:

- The symbol table from non-empty labels
- The literal table from records whose label is `*`

Malformed records are reported through `PassTwo.flags` and are skipped.
Unreadable files throw an `UncheckedIOException`.

## Main processing flow

`run()` performs the following steps:

1. Read the intermediate file and rebuild symbols and literals.
2. Verify that the file is not empty.
3. Read the `START` statement, if present, to determine the program name and
   starting address.
4. Require the final intermediate statement to be `END`.
5. Emit the header record.
6. Process each statement until `END`.
7. Flush the final text record.
8. Append modification records.
9. Emit the end record, using the operand of `END` as the execution address
   when one is supplied.

Statements that do not directly produce object code, such as `RESW`, `RESB`,
`BASE`, and `NOBASE`, still affect output generation or address resolution.

## Object-code records

The generated records use caret (`^`) separators.

### Header record

```text
H^program^start^length
```

The program name is padded or truncated to six characters. Start address and
program length are six-digit hexadecimal values.

### Text record

```text
T^start^byte-count^object-code
```

Text records are flushed when:

- Adding another object-code fragment would exceed 30 bytes
- The next instruction is not contiguous with the current record
- A reservation directive (`RESW` or `RESB`) creates a memory gap

`MAX_TEXT_BYTES` is currently `30`, which corresponds to the standard
60-hex-character text-record payload limit.

### Modification record

```text
M^address^05
```

A modification record is created for a format 4 instruction whose operand is a
symbol or literal address rather than a constant. The five-hex-digit field
identifies the address portion that must be relocated.

### End record

```text
E^execution-address
```

The execution address defaults to the program start address. If `END` has an
operand, pass two resolves that operand and uses its address instead.

## Instruction assembly

The opcode table supplies each mnemonic's format, opcode, and whether it
expects an operand.

### Format 1

Format 1 instructions produce only the one-byte opcode:

```text
opcode
```

### Format 2

Format 2 instructions produce:

```text
opcode register-1 register-2
```

Supported register names are:

| Register | Number |
|---|---:|
| A | 0 |
| X | 1 |
| L | 2 |
| B | 3 |
| S | 4 |
| T | 5 |
| F | 6 |
| PC | 8 |
| SW | 9 |

`SVC` takes a numeric service code. `SHIFTL` and `SHIFTR` encode the shift
count as `count - 1`, as required by SIC/XE.

### Formats 3 and 4

For format 3 and format 4 instructions, pass two builds the `n`, `i`, `x`,
`b`, `p`, and `e` flags:

- `#operand`: immediate addressing (`n=0`, `i=1`)
- `@operand`: indirect addressing (`n=1`, `i=0`)
- `operand,X`: indexed addressing (`x=1`)
- Format 3: `e=0`, 12-bit displacement
- Format 4: `e=1`, 20-bit address field

Operands are resolved in this order:

1. A literal such as `=C'EOF'`
2. A decimal numeric constant
3. A symbol-table address

For format 3 symbol operands, pass two chooses:

1. PC-relative addressing when the displacement is between `-2048` and
   `2047`
2. Base-relative addressing when `BASE` is active and the displacement is
   between `0` and `4095`
3. An error if neither addressing mode can reach the operand

Format 4 uses the full 20-bit target field. Symbol and literal addresses in
format 4 instructions also receive modification records.

## Data directives and assembler directives

- `BYTE`: Converts `X'...'` or `C'...'` constants to hexadecimal bytes.
- `WORD`: Encodes a decimal number or a resolved symbol address as six
  hexadecimal digits.
- `RESW` and `RESB`: Produce no object bytes and force the current text record
  to be flushed.
- `BASE`: Resolves its operand and enables base-relative addressing.
- `NOBASE`: Disables base-relative addressing.
- `LTORG` and literal-pool entries: Literal pool entries are emitted by pass
  one and copied as their literal hexadecimal values.
- `END`: Stops instruction processing and determines the execution address.

## Listing output

Each processed statement is added to `listing` using this layout:

```text
location  label    instruction  operands            object-code
```

The listing is generated even when assembly errors are found. Object-file
writing, however, only occurs when `flags` is empty.

## Error handling

Errors are accumulated in the public static `PassTwo.flags` list. Examples
include:

- Empty or malformed intermediate input
- Missing `END`
- Undefined symbols or literals
- Invalid registers or format 2 operands
- Invalid extended instructions
- Constants outside the format 3 range
- Format 3 operands that cannot be addressed with PC-relative or base-relative
  addressing
- Invalid `BYTE` or `WORD` operands

An error generally prevents object-file output, but the listing and diagnostic
messages remain available.

## Running pass two

The entry point accepts the intermediate-file path as its first argument:

```bash
java PassTwo path/to/intmed.txt
```

If no argument is supplied, `PassTwo` uses the `INTERMEDIATE` constant.
The current object-file path is the relative path `out/object.txt`.
`LISTING_FILE` and the default `INTERMEDIATE` path are still configurable
constants in [`PassTwo.java`](./PassTwo.java). The standalone `main` method
creates the listing path's parent directory and writes the object file only
after a successful assembly.

## GUI integration

The GUI in [`Main.java`](../Main.java) runs pass two automatically after pass
one succeeds:

1. Pass one reads the selected source file.
2. Pass one creates `temp-file-loc` when necessary and writes
   `temp-file-loc/intmed.txt`.
3. Pass two reads that intermediate file.
4. The generated object records are displayed in the **Object Code** text
   area.

Pass-two errors are added to the GUI error panel, and object code is displayed
only when pass two completes without errors. The GUI uses the relative paths
`temp-file-loc/intmed.txt` and `out/object.txt`, so it should be launched with
the project root as the working directory.

## Important implementation notes

- `PassTwo.flags` is static. A caller that runs multiple assemblies in the
  same JVM should clear it before starting a new assembly.
- `SymbolTable.SYMTAB` and `LitTab.LITTAB` are also static. They should be
  cleared between independent assembly jobs to prevent symbols or literals
  from leaking between runs.
- Pass two depends on pass one having assigned correct locations and inserted
  literal-pool records. It does not recalculate statement sizes.
- Modification records are collected separately and appended after all text
  records.