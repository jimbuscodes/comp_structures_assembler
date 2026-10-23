import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;

import datastructs.SymbolTable;

import static datastructs.OpTab.OPTAB; //builds optab on call

public class Pass1 {

	SymbolTable symbolTable = new SymbolTable();
	String filename;

	Pass1(String filename) {
		this.filename = filename;
	}


	public record Instruction(Integer loc, String label, String instruction, String params, String comment) {}

	private static Instruction toInstruction(Integer loc, String[] row) {
		return switch (row.length) {
		case 1 -> new Instruction(loc, "", row[0], "", "");
		case 2 -> new Instruction(loc, "", row[0], row[1], "");
		case 3 -> new Instruction(loc, row[0], row[1], row[2], "");
		case 4 -> new Instruction(loc, row[0], row[1], row[2], row[3]);
			default -> throw new IllegalArgumentException("Malformed line: " + String.join(" ", row));
		};
	}

	public ArrayList<Instruction> init_pass(ArrayList<Instruction> structs) {
		Instruction first_line = structs.get(0);
		int i = 1;
		int LOCCTR;

		if (first_line.instruction().equals("START")) {
			LOCCTR = Integer.parseInt(first_line.params(), 16);
			i = 1; //skips start instruction
		} else {
			LOCCTR = 0x0000;
			i = 0; //does not skip start instruction
		}

		ArrayList<Instruction> flags = null; //initialze when the error is caught

		while ( i < structs.size() &&
		        !structs.get(i).instruction().equals("END")) {

			Instruction line = structs.get(i);

			if (!line.label().equals("")) {
				try {
					symbolTable.addSymbol(line.label(), LOCCTR);
				} catch (IllegalArgumentException e) {
					System.out.println(e);

					flags = new ArrayList<>();
					flags.add(line);
				}
			}
			
			String instruction = line.instruction();

			if (OPTAB.get(instruction) != null) {
				structs.set(i, new Instruction(LOCCTR, line.label(),
				                               line.instruction(), line.params(), line.comment()));
				LOCCTR += 0x0003;

			} else if (instruction.equals("WORD")) {
				structs.set(i, new Instruction(LOCCTR, line.label(),
				                               line.instruction(), line.params(), line.comment()));
                LOCCTR += 0x0003;

			} else if (instruction.equals("RESW")) {
				try {
					structs.set(i, new Instruction(LOCCTR, line.label(),
					                               line.instruction(), line.params(), line.comment()));
                    LOCCTR += (3 * Integer.parseInt(line.params(), 16));

				} catch (NumberFormatException e) {
					throw new IllegalArgumentException("Invalid value passed through RESW");
				}
			} else if (instruction.equals("RESB")) {
				try {
					structs.set(i, new Instruction(LOCCTR, line.label(),
					                               line.instruction(), line.params(), line.comment()));
                    LOCCTR += Integer.parseInt(line.params(), 16);
				} catch (NumberFormatException e) {
					throw new IllegalArgumentException("Invalid value passed through RESB");
				}
                
			// } else if (instruction.equals("BYTE")) {
            //     LOCCTR += Integer.parseInt(line.params(), 16);
                
			// 	structs.set(i, new Instruction(LOCCTR, line.label(),
			// 	                               line.instruction(), line.params(), line.comment()));
		
            } else {
				throw new IllegalArgumentException("Invalid operation found");
			}
			i++;
		}
		if (i == structs.size()) {
			throw new IllegalArgumentException("Missing END instruction");
		}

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
				structs.add(toInstruction(null, line.split("\\s+", 4)));
			}
		} catch (IOException e) {
			throw new UncheckedIOException("Unable to read source file: " + this.filename, e);
		}
		return structs;
	}

	public static void main(String[] args) {

		Pass1 pass = new Pass1("test.txt");
		ArrayList<Instruction> instructions = pass.instructions();
		pass.init_pass(instructions);

		for (Instruction instruction : instructions) {
			String location = instruction.loc() == null
			                  ? ""
			                  : String.format("%04X", instruction.loc());
			System.out.printf("%-8s %-8s %-10s %s%n",
			                  location, instruction.label(), instruction.instruction(),
			                  instruction.params(), instruction.comment());
		}
	}
}
