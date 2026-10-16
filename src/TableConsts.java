
package src.datastructs;

import java.util.HashMap;
public final class TableConsts {
    public static final HashMap<String, OpInfo> OPTAB = buildOpTable();

    public record OpInfo(int format, int op_code) {} /** OPCode: (int format, long op_code) **/

    final static HashMap<String, OpInfo> buildOpTable() {
        /** Instruction: OpInfo(int format, long op_code) **/
        HashMap<String, OpInfo> table = new HashMap<>();
        table.put("ADD",    new OpInfo(3, 0x18));
        table.put("ADDF",   new OpInfo(3, 0x58));
        table.put("ADDR",   new OpInfo(2, 0x90));
        table.put("AND",    new OpInfo(3, 0x40));
        table.put("CLEAR",  new OpInfo(2, 0xB4));
        table.put("COMP",   new OpInfo(3, 0x28));
        table.put("COMPF",  new OpInfo(3, 0x88));
        table.put("COMPR",  new OpInfo(2, 0xA0));
        table.put("DIV",    new OpInfo(3, 0x24));
        table.put("DIVF",   new OpInfo(3, 0x64));
        table.put("DIVR",   new OpInfo(2, 0x9C));
        table.put("FIX",    new OpInfo(1, 0xC4));
        table.put("FLOAT",  new OpInfo(1, 0xC0));
        table.put("J",      new OpInfo(3, 0x3C));
        table.put("JEQ",    new OpInfo(3, 0x30));
        table.put("JGT",    new OpInfo(3, 0x34));
        table.put("JLT",    new OpInfo(3, 0x38));
        table.put("JSUB",   new OpInfo(3, 0x48));
        table.put("LDA",    new OpInfo(3, 0x00));
        table.put("LDB",    new OpInfo(3, 0x68));
        table.put("LDCH",   new OpInfo(3, 0x50));
        table.put("LDF",    new OpInfo(3, 0x70));
        table.put("LDL",    new OpInfo(3, 0x08));
        table.put("LDS",    new OpInfo(3, 0x6C));
        table.put("LDT",    new OpInfo(3, 0x74));
        table.put("LDX",    new OpInfo(3, 0x04));
        table.put("LPS",    new OpInfo(3, 0xD0));
        table.put("MUL",    new OpInfo(3, 0x20));
        table.put("MULF",   new OpInfo(3, 0x60));
        table.put("MULR",   new OpInfo(2, 0x98));
        table.put("NORM",   new OpInfo(1, 0xC8));
        table.put("OR",     new OpInfo(3, 0x44));
        table.put("RD",     new OpInfo(3, 0xD8));
        table.put("RMO",    new OpInfo(2, 0xAC));
        table.put("RSUB",   new OpInfo(3, 0x4C));
        table.put("SHIFTL", new OpInfo(2, 0xA4));
        table.put("SHIFTR", new OpInfo(2, 0xA8));
        table.put("SIO",    new OpInfo(1, 0xF0));
        table.put("SSK",    new OpInfo(3, 0xEC));
        table.put("STA",    new OpInfo(3, 0x0C));
        table.put("STB",    new OpInfo(3, 0x78));
        table.put("STCH",   new OpInfo(3, 0x54));
        table.put("STF",    new OpInfo(3, 0x80));
        table.put("STI",    new OpInfo(3, 0xD4));
        table.put("STL",    new OpInfo(3, 0x14));
        table.put("STS",    new OpInfo(3, 0x7C));
        table.put("STSW",   new OpInfo(3, 0xE8));
        table.put("STT",    new OpInfo(3, 0x84));
        table.put("STX",    new OpInfo(3, 0x10));
        table.put("SUB",    new OpInfo(3, 0x1C));
        table.put("SUBF",   new OpInfo(3, 0x5C));
        table.put("SUBR",   new OpInfo(2, 0x94));
        table.put("SVC",    new OpInfo(2, 0xB0));
        table.put("TD",     new OpInfo(3, 0xE0));
        table.put("TIO",    new OpInfo(1, 0xF8));
        table.put("TIX",    new OpInfo(3, 0x2C));
        table.put("TIXR",   new OpInfo(2, 0xB8));
        table.put("WD",     new OpInfo(3, 0xDC));
        return table;
    }
}