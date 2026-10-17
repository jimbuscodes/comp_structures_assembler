
import java.util.HashMap;

public class SymbolTable {

    private HashMap<String, Integer> symbols = new HashMap<>();

    // adds a label and its address
    public void addSymbol(String label, int address) {
        if (symbols.containsKey(label)) {
            throw new IllegalArgumentException("Duplicate symbol: " + label);
        } else {
            symbols.put(label, address);
        }
    }

    // finds address of a label
    public Integer getAddress(String label) {
        return symbols.get(label);
    }

    // checks if label already exists
    public boolean containsSymbol(String label) {
        return symbols.containsKey(label);
    }

    /*
    // Testing the code - uncomment this part to test the symbol table
    public static void main(String[] args) {
        SymbolTable table = new SymbolTable();

        table.addSymbol("ALPHA", 0x1006);
        table.addSymbol("BETA", 0x1009);

        System.out.printf("%04X%n", table.getAddress("ALPHA"));
        System.out.println(table.containsSymbol("BETA"));
        System.out.println(table.containsSymbol("GAMMA"));

        // Uncomment the next line to test duplicate detection
        // table.addSymbol("ALPHA", 0x1012);
    }
    */
}
