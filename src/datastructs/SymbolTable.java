package datastructs;

import java.util.HashMap;

public class SymbolTable {

    public static HashMap<String, Integer> SYMTAB = new HashMap<>();

    // adds a label and its address
    public void addSymbol(String label, int address) {
        if (SYMTAB.containsKey(label)) {
            throw new IllegalArgumentException("Duplicate symbol: " + label);
        } else {
            SYMTAB.put(label, address);
        }
    }

    // finds address of a label
    public Integer getAddress(String label) {
        return SYMTAB.get(label);
    }

    // checks if label already exists
    public boolean containsSymbol(String label) {
        return SYMTAB.containsKey(label);
    }
}
