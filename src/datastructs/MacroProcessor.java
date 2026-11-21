import java.util.ArrayList;

public class MacroProcessor {

    private NAMTAB macro_label;

    public MacroProcessor(String label, ArrayList<String> macro_instructions) {
        this.macro_label = new NAMTAB(label, macro_instructions);
    }

    static final class ARGTAB {

        String params;
        String[] table;
    
        ARGTAB(String params) {
            this.params = params;
            this.table = init_tab();
        }

        public String[] init_tab() {
            String[] split_params = this.params.split(",");
            return new String[split_params.length];
        }
    }

    static final class NAMTAB {
        String label;
        String macro_start;

        public NAMTAB(String label, ArrayList<String> instructions) {
            this.label = label;
            this.macro_start = instructions.isEmpty() ? null : instructions.get(0);
        }
    }

    public static void main(String[] args) {
    }
}