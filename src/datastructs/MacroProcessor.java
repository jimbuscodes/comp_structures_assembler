package datastructs;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MacroProcessor {

    private void expand(List<String> deftab, String macroInvocation, BufferedWriter expandedFile) throws IOException{
        String prototype = deftab.get(0);
        String argumentText = macroInvocation.substring(macroInvocation.indexOf(' ') + 1).trim();

        String[] arguments = argumentText.isEmpty() ? new String[0] : argumentText.split("\\s*, \\s*");
        Map<String, String> argTab = new HashMap<>();
        String[] parameters = prototype.substring(prototype.indexOf(' ') + 1).trim().split("\\s*,\\s*");
        
    }
    public static void main(String[] args) {
        
    }
}