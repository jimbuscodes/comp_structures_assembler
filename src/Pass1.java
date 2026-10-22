import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;

import static datastructs.OpTab.OPTAB;


public class Pass1 {

    String filename;
    Pass1(String filename) {this.filename = filename;}


    public record Instruction(Integer loc, String label, String instruction, String params, String comment) {}

    private static Instruction toInstruction(String[] row) {
        return switch (row.length) {
            case 1 -> new Instruction(null, "", row[0], "", "");
            case 2 -> new Instruction(null, "", row[0], row[1], "");
            case 3 -> new Instruction(null, row[0], row[1], row[2], "");
            case 4 -> new Instruction(null, row[0], row[1], row[2], row[3]);
            default -> throw new IllegalArgumentException("Malformed line: " + String.join(" ", row));
        };
    }

    public ArrayList<Instruction> LOCCTR(ArrayList<Instruction> structs) {
        Instruction first_line = structs.get(0);
        int loc = 0x0; 

        if (first_line.instruction().equals("START")) {
            loc = Integer.parseInt(first_line.params(), 16);
        }

        int i = 1;
        do {
            Instruction line = structs.get(i);
            //do things :p

        } while (!structs.get(i).instruction().equals("END")); 

        return structs;
    }
    private ArrayList<Instruction> instructions() {
        ArrayList<Instruction> structs = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new FileReader(this.filename))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) {
                    continue;
                }
                structs.add(toInstruction(line.split("\\s+", 4)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Unable to read source file: " + this.filename, e);
        }
        return structs;
    }

    public static void main(String[] args) {

        Pass1 pass = new Pass1("test.txt"); 

        for (Instruction instruction : pass.instructions()) {
            System.out.printf("%-8s %-8s %-10s %s%n",
                    instruction.loc(), instruction.label(), instruction.instruction(),
                    instruction.params(), instruction.comment());
        }
    }
}
