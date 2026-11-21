package datastructs;

import java.util.HashMap;

public class SymbolTable extends HashMap<String, Integer> {
    // adds a label and its address
    public void addSymbol(String label, int address) {
        if (containsKey(label)) {
            throw new IllegalArgumentException("Duplicate symbol: " + label);
        }
        put(label, address);
    }

    // finds address of a label
    public Integer getAddress(String label) {
        return get(label);
    }

    // checks if label already exists
    public boolean containsSymbol(String label) {
        return containsKey(label);
    }
}
