# Pass Two Documentation

## Purpose

`PassTwo` is the second pass of the assembler. It reads the intermediate file
created by [`PassOne`](./PassOne.java), resolves labels and literals, converts
assembly statements into object code, and builds:

1. Header, definition, and reference records for each control section
2. Text records containing object code
3. Modification records for relocatable addresses and external references
4. An end record for each control section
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
record and groups statements by `CSECT`. For each control section it rebuilds:

- A section-local symbol table from non-empty labels
- A literal table from records whose label is `*`
- The `EXTDEF` and `EXTREF` names
- `EQU` expressions, to distinguish absolute symbols from relocatable ones

Malformed records are reported through `PassTwo.flags` and are skipped.
Unreadable files throw an `UncheckedIOException`.

## Main processing flow

`run()` performs the following steps:

1. Read the intermediate file and rebuild symbols and literals.
2. Verify that the file is not empty.
3. Read the `START` statement, if present, to determine the program name and
   starting address.
4. Require the final intermediate statement to be `END`.
5. For each control section, emit its header, definition, and reference
   records.
6. Process that section's statements, using its own symbols, literals, base
   register state, and external-reference numbers.
7. Flush text records, append modification records, and emit the section's
   end record. The `END` operand supplies the execution address for the first
   control section when one is provided.

Statements that do not directly produce object code, such as `RESW`, `RESB`,
`BASE`, and `NOBASE`, still affect output generation or address resolution.

## Object-code records

The generated records use caret (`^`) separators.

### Header, definition, and reference records

```text
H^section^start^length
D^name^address[...]
R^number^name[...]
```

Each control section has a header record. Section and external names are
padded or truncated to six characters; addresses and lengths are six-digit
hexadecimal values. `D` records list `EXTDEF` symbols. `R` records list
`EXTREF` symbols, numbered from `02`; the current section uses reference
number `01` in modification records.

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
M^address^half-byte-count^sign-and-reference
```

Format 4 relocatable operands use five half-bytes; a local relocation uses
reference `01`, while an external operand uses its `R`-record number. `WORD`
expressions can produce six-half-byte modifications for each relocatable local
or external term, with the term's sign.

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

Operands are resolved against the current control section in this order:

1. A literal such as `=C'EOF'`
2. A decimal numeric constant
3. A section-local symbol
4. An `EXTREF` name

For format 3 symbol operands, pass two chooses:

1. PC-relative addressing when the displacement is between `-2048` and
   `2047`
2. Base-relative addressing when `BASE` is active and the displacement is
   between `0` and `4095`
3. An error if neither addressing mode can reach the operand

Format 4 uses the full 20-bit target field. Relocatable local symbols and
literals receive local modification records; external operands receive
modification records referring to their `EXTREF` number. External operands
require format 4.

## Data directives and assembler directives

- `BYTE`: Converts `X'...'` or `C'...'` constants to hexadecimal bytes.
- `WORD`: Encodes a `+`/`-` expression of decimal numbers, `*`, local symbols,
  and `EXTREF` names as six hexadecimal digits, with modification records for
  relocatable terms.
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
- Undefined symbols, external definitions, or literals
- Invalid `EXTREF` declarations or external operands used without format 4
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

- `PassTwo.flags` is static. `run()` clears it before starting an assembly.
- Symbol tables and literal addresses are maintained per control section.
- Pass two depends on pass one having assigned correct locations and inserted
  literal-pool records. It does not recalculate statement sizes.
- Modification records are collected and appended after the text records of
  their control section.