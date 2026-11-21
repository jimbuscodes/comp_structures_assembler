package datastructs;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MacroProcessor {

    private static final Pattern PARAM = Pattern.compile("&\\w+");

    // Reads inputFile, strips macro definitions, expands invocations, writes outputFile
    public void process(String inputFile, String outputFile) throws IOException {
        Map<String, List<String>> macros = new HashMap<>(); // NAMTAB + DEFTAB

        try (BufferedReader reader = new BufferedReader(new FileReader(inputFile));
             BufferedWriter writer = new BufferedWriter(new FileWriter(outputFile))) {

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    writer.write(line);
                    writer.newLine();
                    continue;
                }

                String[] t = line.trim().split("\\s+");

                boolean isDefinition = t[0].equalsIgnoreCase("MACRO")
                        || (t.length > 1 && t[1].equalsIgnoreCase("MACRO"));

                if (isDefinition) {
                    // "NAME MACRO &A,&B" on one line, or "MACRO" then the prototype line
                    String prototype = t[0].equalsIgnoreCase("MACRO") ? reader.readLine() : line;
                    if (prototype == null || prototype.isBlank()) {
                        throw new IllegalArgumentException("Macro definition has no prototype");
                    }
                    String name = prototype.trim().split("\\s+")[0];

                    List<String> definition = new ArrayList<>();
                    definition.add(prototype);

                    boolean ended = false;
                    while ((line = reader.readLine()) != null) {
                        if (!line.isBlank() && line.trim().split("\\s+")[0].equalsIgnoreCase("MEND")) {
                            ended = true;
                            break;
                        }
                        definition.add(line);
                    }
                    if (!ended) {
                        throw new IllegalArgumentException("Missing MEND for macro " + name);
                    }
                    macros.put(name, definition);
                    continue;
                }

                // invocation: "NAME args" (indented) or "LABEL NAME args"
                boolean hasLabel = !Character.isWhitespace(line.charAt(0));
                int nameIdx = hasLabel ? 1 : 0;

                if (nameIdx < t.length && macros.containsKey(t[nameIdx])) {
                    String label = hasLabel ? t[0] : "";
                    String operands = nameIdx + 1 < t.length ? t[nameIdx + 1] : "";
                    expand(macros.get(t[nameIdx]), label, operands, line, writer);
                } else {
                    writer.write(line);
                    writer.newLine();
                }
            }
        }
    }

    // deftab.get(0) is the prototype line, the rest is the body.
    // A label on the invocation is attached to the first body line.
    public void expand(List<String> deftab, String label, String operands,
                       String invocation, BufferedWriter expandedFile) throws IOException {
        String[] parameters = splitList(prototypeOperands(deftab.get(0)));
        String[] arguments = splitList(operands);

        Map<String, String> argTab = new HashMap<>();
        for (int i = 0; i < parameters.length; i++) {
            argTab.put(parameters[i], i < arguments.length ? arguments[i] : "");
        }

        if (!label.isEmpty() && deftab.size() < 2) {
            throw new IllegalArgumentException("Label on invocation of an empty macro: " + label);
        }

        expandedFile.write(". " + invocation.trim());
        expandedFile.newLine();

        for (int i = 1; i < deftab.size(); i++) {
            String expanded = getLine(deftab.get(i), argTab);

            if (i == 1 && !label.isEmpty()) {
                if (expanded.isBlank() || !Character.isWhitespace(expanded.charAt(0))) {
                    throw new IllegalArgumentException(
                            "Label conflict: " + label + " on invocation, body line already has a label");
                }
                expanded = label + "\t" + expanded.trim();
            }

            expandedFile.write(expanded);
            expandedFile.newLine();
        }
    }

    // "SWAP MACRO &A,&B" or "MACRO &A,&B" or "SWAP &A,&B" -> "&A,&B"; "SWAP MACRO" -> ""
    private String prototypeOperands(String prototype) {
        String[] tokens = prototype.trim().split("\\s+");
        for (int i = 0; i < tokens.length; i++) {
            if (tokens[i].equalsIgnoreCase("MACRO")) {
                return i + 1 < tokens.length ? tokens[i + 1] : "";
            }
        }
        // no MACRO keyword, treat as "NAME &A,&B"
        return tokens.length > 1 ? tokens[1] : "";
    }

    private String[] splitList(String text) {
        return text.isEmpty() ? new String[0] : text.trim().split("\\s*,\\s*");
    }

    // single pass: each &PARAM is replaced once, and replacements are never re-scanned
    private String getLine(String line, Map<String, String> argTab) {
        Matcher m = PARAM.matcher(line);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            String value = argTab.getOrDefault(m.group(), m.group());
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString();
    }
}