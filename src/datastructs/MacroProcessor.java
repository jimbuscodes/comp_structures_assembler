package datastructs;

import java.io.BufferedWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    private void expand(List<String> deftab, String macroInvocation, BufferedWriter expandedFile) throws IOException {
        String prototype = deftab.get(0);
        String argumentText = macroInvocation.substring(macroInvocation.indexOf(' ') + 1).trim();

        String[] arguments = argumentText.isEmpty() ? new String[0] : argumentText.split("\\s*, \\s*");
        Map<String, String> argTab = new HashMap<>();
        String[] parameters = prototype.substring(prototype.indexOf(' ') + 1).trim().split("\\s*,\\s*");

        for (int i = 0; i < parameters.length && i < arguments.length; i++) {
            argTab.put(parameters[i].trim(), arguments[i].trim());
        }

        expandedFile.write(". " + macroInvocation);
        expandedFile.newLine();

        for (int i = 1; i < deftab.size(); i++) {
            String expandedLine = getLine(deftab.get(i), argTab);
            expandedFile.write(expandedLine);
            expandedFile.newLine();
        }
    }

    private String getLine(
        String line,
        Map<String, String> argTab) {

        String processedLine = line;

        for (Map.Entry<String, String> argument : argTab.entrySet()) {
            processedLine = processedLine.replace(
                    argument.getKey(),
                    argument.getValue()
            );
        }

        return processedLine;
    }

    public static void main(String[] args) {
    }
}