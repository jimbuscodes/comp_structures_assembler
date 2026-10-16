
package src.datastructs;

import java.util.HashMap;
public final class TableConsts {
    public static final HashMap<String, OpInfo> OPTAB = buildOpTable();

    public record OpInfo(int format, int op_code) {} /** OPCode: (int format, long op_code) **/

    final static HashMap<String, OpInfo> buildOpTable() {
        /** Instruction: OpInfo(int format, long op_code) **/
        HashMap<String, OpInfo> table = new HashMap<>();
        HashMap<String, OpInfo> table = new HashMap<>();
        table.put("ADD",    new OpInfo(3, 0x18, true));
        table.put("ADDF",   new OpInfo(3, 0x58, true));
        table.put("ADDR",   new OpInfo(2, 0x90, true));
        table.put("AND",    new OpInfo(3, 0x40, true));
        table.put("CLEAR",  new OpInfo(2, 0xB4, true));
        table.put("COMP",   new OpInfo(3, 0x28, true));
        table.put("COMPF",  new OpInfo(3, 0x88, true));
        table.put("COMPR",  new OpInfo(2, 0xA0, true));
        table.put("DIV",    new OpInfo(3, 0x24, true));
        table.put("DIVF",   new OpInfo(3, 0x64, true));
        table.put("DIVR",   new OpInfo(2, 0x9C, true));
        table.put("FIX",    new OpInfo(1, 0xC4, true));
        table.put("FLOAT",  new OpInfo(1, 0xC0, true));
        table.put("J",      new OpInfo(3, 0x3C, true));
        table.put("JEQ",    new OpInfo(3, 0x30, true));
        table.put("JGT",    new OpInfo(3, 0x34, true));
        table.put("JLT",    new OpInfo(3, 0x38, true));
        table.put("JSUB",   new OpInfo(3, 0x48, true));
        table.put("LDA",    new OpInfo(3, 0x00, true));
        table.put("LDB",    new OpInfo(3, 0x68, true));
        table.put("LDCH",   new OpInfo(3, 0x50, true));
        table.put("LDF",    new OpInfo(3, 0x70, true));
        table.put("LDL",    new OpInfo(3, 0x08, true));
        table.put("LDS",    new OpInfo(3, 0x6C, true));
        table.put("LDT",    new OpInfo(3, 0x74, true));
        table.put("LDX",    new OpInfo(3, 0x04, true));
        table.put("LPS",    new OpInfo(3, 0xD0, true));
        table.put("MUL",    new OpInfo(3, 0x20, true));
        table.put("MULF",   new OpInfo(3, 0x60, true));
        table.put("MULR",   new OpInfo(2, 0x98, true));
        table.put("NORM",   new OpInfo(1, 0xC8, true));
        table.put("OR",     new OpInfo(3, 0x44, true));
        table.put("RD",     new OpInfo(3, 0xD8, true));
        table.put("RMO",    new OpInfo(2, 0xAC, true));
        table.put("RSUB",   new OpInfo(3, 0x4C, false));
        table.put("SHIFTL", new OpInfo(2, 0xA4, true));
        table.put("SHIFTR", new OpInfo(2, 0xA8, true));
        table.put("SIO",    new OpInfo(1, 0xF0, false));
        table.put("SSK",    new OpInfo(3, 0xEC, true));
        table.put("STA",    new OpInfo(3, 0x0C, true));
        table.put("STB",    new OpInfo(3, 0x78, true));
        table.put("STCH",   new OpInfo(3, 0x54, true));
        table.put("STF",    new OpInfo(3, 0x80, true));
        table.put("STI",    new OpInfo(3, 0xD4, true));
        table.put("STL",    new OpInfo(3, 0x14, true));
        table.put("STS",    new OpInfo(3, 0x7C, true));
        table.put("STSW",   new OpInfo(3, 0xE8, true));
        table.put("STT",    new OpInfo(3, 0x84, true));
        table.put("STX",    new OpInfo(3, 0x10, true));
        table.put("SUB",    new OpInfo(3, 0x1C, true));
        table.put("SUBF",   new OpInfo(3, 0x5C, true));
        table.put("SUBR",   new OpInfo(2, 0x94, true));
        table.put("SVC",    new OpInfo(2, 0xB0, true));
        table.put("TD",     new OpInfo(3, 0xE0, true));
        table.put("TIO",    new OpInfo(1, 0xF8, false));
        table.put("TIX",    new OpInfo(3, 0x2C, true));
        table.put("TIXR",   new OpInfo(2, 0xB8, true));
        table.put("WD",     new OpInfo(3, 0xDC, true));
        return table;
    }
}
