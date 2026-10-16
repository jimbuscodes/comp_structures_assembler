package src.datastructs; 

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;

public class Parser {

    private record Instruction(int loc, String label, String instruction, String params, String comment) {}

    private static Instruction toInstruction(int loc, String[] row) {
        return switch (row.length) {
            case 1 -> new Instruction(loc, "", row[0], "", ""); 
            case 2 -> new Instruction(loc, "", row[0], row[1], "");
            case 3 -> new Instruction(loc, row[0], row[1], row[2], "");
            case 4 -> new Instruction(loc, row[0], row[1], row[2], row[3]);
            default -> throw new IllegalArgumentException("Malformed line: " + String.join(" ", row));
        };
    }

    public static ArrayList<Instruction> instructions(String filename) {
        int loc = 0;
        boolean started = false;
        ArrayList<Instruction> structs = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(filename))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] row = line.split("\\s+", 4);
                if (!started && row.length >= 3 && row[1].equals("START")) {
                    loc = Integer.parseInt(row[2], 16);
                    structs.add(toInstruction(loc, row));
                    started = true;
                    continue;
                }
                structs.add(toInstruction(loc, row));
                loc += 3;
            }
        } catch (IOException e) {
            System.out.println(e);
        }
        return structs;
    }

    public static void main(String[] args) {
        for (Instruction i : instructions(args[0])) {
            System.out.printf("%04X  %-8s %-8s %-10s %s%n",
                    i.loc(), i.label(), i.instruction(), i.params(), i.comment());
        }
    }
}