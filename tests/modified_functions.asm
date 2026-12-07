COPY    START   0       .Copy records from INPUT to OUTPUT
FIRST   STL     RETADR  .Save return address
        LDB     #LENGTH .Set the base register
        BASE    LENGTH
MAINLP  +JSUB   RDREC   .Read an input record
        LDA     LENGTH  .Check record length
        COMP    #0
        JEQ     ENDFIL  .Finish at end of file
        +JSUB   WRREC   .Write the record
        J       MAINLP  .Read the next record
ENDFIL  LDA     EOF     .Load the end-of-file marker
        STA     BUFFER
        LDA     #3      .Set the marker length
        STA     LENGTH
        +JSUB   WRREC   .Write the end-of-file marker
        J       @RETADR .Return to caller
EOF     BYTE    C'EOF'
RETADR  RESW    1
LENGTH  RESW    1       .Record length
BUFFER  RESB    4096    .Record buffer
        .
        . Read one record into BUFFER
        .
RDREC   CLEAR   X       .Reset buffer index
        CLEAR   A       .Clear accumulator
        CLEAR   S       .Clear end-of-record comparison register
        +LDT    #4096   .Set maximum record size
READLP  TD      INPUT   .Check input device
        JEQ     READLP  .Wait until device is ready
        RD      INPUT   .Read one character
        COMPR   A,S     .Check for end-of-record
        JEQ     RDEND   .Stop at end-of-record
        STCH    BUFFER,X .Store character in buffer
        TIXR    T       .Advance index and check limit
        JLT     READLP
RDEND   STX     LENGTH  .Save record length
        RSUB            .Return to caller
INPUT   BYTE    X'F1'   .Input device code
        .
        . Write LENGTH bytes from BUFFER
        .
WRREC   CLEAR   X       .Reset buffer index
        LDT     LENGTH  .Load number of bytes to write
WRITELP TD      OUTPUT  .Check output device
        JEQ     WRITELP .Wait until device is ready
        LDCH    BUFFER,X .Load next character
        WD      OUTPUT  .Write character
        TIXR    T       .Advance index and check length
        JLT     WRITELP
        RSUB            .Return to caller
OUTPUT  BYTE    X'05'   .Output device code
        END     FIRST