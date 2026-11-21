import datastructs.LitTab;
import static datastructs.OpTab.OPTAB; //static reference; initializes upon call
import datastructs.SymbolTable;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List; 

public class PassOne {

	SymbolTable symbolTable = new SymbolTable();
	String filename;
	public static String file_length;
	public static ArrayList<String> flags = new ArrayList<>();

	ArrayList<SymbolTable> tabs = new ArrayList<>();

	public PassOne(String filename) {
		this.filename = filename;
	}

	public record Instruction(Integer loc, String label, String instruction, String params, String comment) {}

	private List<LitTab.Literal> flushLiterals(ArrayList<Instruction> structs, int at, int locctr) {
		List<LitTab.Literal> pool = LitTab.assignAddress(locctr);

		for (LitTab.Literal lit : pool) {
			structs.add(at++, new Instruction(lit.address, "*", lit.name, "", ""));
		}

		return pool;
	}

	private ArrayList<Instruction> init_pass(ArrayList<Instruction> structs) {
		Instruction first_line = structs.get(0);

		//initialized LOCCTR and starting address, will be determined when first instruction is read
		int i = 1; //index set after the first line after starting address is determined
		int LOCCTR;
		int starting_address;

		if (first_line.instruction().equalsIgnoreCase("START")) {
			LOCCTR = Integer.parseInt(first_line.params(), 16); //parses its hex (base 16). True for wherever else this is used
			starting_address = Integer.parseInt(first_line.params(), 16);
			structs.set(0, new Instruction(LOCCTR, first_line.label(),
			                               first_line.instruction(), first_line.params(), first_line.comment()));
			i = 1; //skips start instruction
		} else {
			LOCCTR = 0x0000;
			starting_address = 0x0000;
			structs.set(0, new Instruction(LOCCTR, first_line.label(),
			                               first_line.instruction(), first_line.params(), first_line.comment()));
			i = 0; //does not skip start instruction
		}

		while ( i < structs.size() &&
		        !structs.get(i).instruction().equalsIgnoreCase("END")) {

			Instruction line = structs.get(i);

			if (!line.label().equals("")) {
				try {
					symbolTable.addSymbol(line.label(), LOCCTR);
				} catch (IllegalArgumentException e) {
					flags.add(String.format("%s at line %s", "<Duplicate Symbol Detected>", Integer.toString(i+1)));
				}
			}

			String instruction = line.instruction().toUpperCase();
			String operand = line.params();
			if (operand.startsWith("=")) {
				String literal = operand;
				int comma = literal.indexOf(',');
				if (comma >= 0) literal = literal.substring(0, comma);
				LitTab.add(literal);
			}

			boolean isExtended = instruction.startsWith("+");
			String mnemonic = isExtended ? instruction.substring(1) : instruction; //checks for SIC/XE extended format -- else: returns mnemonic instruction as is
			var op_code = OPTAB.get(mnemonic);

			if (op_code != null) {
				structs.set(i, new Instruction(LOCCTR, line.label(),
				                               line.instruction(), line.params(), line.comment()));

				LOCCTR += isExtended ? 4 : op_code.format(); //if extended the counter gets incremented by 4; otherwise increment by format

			} else {

				switch (instruction) {

				case "WORD", "USE": {
					structs.set(i, new Instruction(LOCCTR, line.label(),
					                               line.instruction(), line.params(), line.comment()));

					LOCCTR += 0x0003; //word is three bytes
					break;
				}
				case "RESW": {
					try {
						structs.set(i, new Instruction(LOCCTR, line.label(),
						                               line.instruction(), line.params(), line.comment()));

						LOCCTR += (3 * Integer.parseInt(line.params())); //3 bytes per word * integer input

					} catch (NumberFormatException e) {
						flags.add(String.format("%s at line %s", "<Invalid Operand Detected>", Integer.toString(i+1)));
						i++;
						continue;
					}

					break;
				}
				case "RESB": {
					try {
						structs.set(i, new Instruction(LOCCTR, line.label(),
						                               line.instruction(), line.params(), line.comment()));

						LOCCTR += Integer.parseInt(line.params());

					} catch (NumberFormatException e) {
						flags.add(String.format("%s at line %s", "<Invalid Operand Detected>", Integer.toString(i+1)));
						i++;
						continue;
					}
					break;
				}
				case "BYTE": {
					String params = line.params();
					String body = parseByte(params);

					if (body.isEmpty()) {
						flags.add(String.format("%s at line %s", "<Invalid Constant Detected>", Integer.toString(i+1)));
						i++;
						continue;
					}

					structs.set(i, new Instruction(
					                LOCCTR,
					                line.label(),
					                line.instruction(),
					                line.params(),
					                line.comment()
					            )
					           );

					if (Character.toUpperCase(params.charAt(0)) == 'X') {
						LOCCTR += body.length() / 2;   // 2 hex digits per byte
					} else {
						LOCCTR += body.length();       // 1 byte per character
					}
					break;
				}
				case "BASE", "EXTDEF", "EXTREF", "EQU": {
					structs.set(i, new Instruction(
					                LOCCTR,
					                line.label(),
					                line.instruction(),
					                line.params(),
					                line.comment()
					            )
					           );
					break;
				}
				case "LTORG": {
					structs.set(i, new Instruction(LOCCTR, 
					line.label(), line.instruction(), 
					line.params(), 
					line.comment()));

					// dump pending literals after the LTORG line
					List<LitTab.Literal> pool = flushLiterals(structs, i + 1, LOCCTR);

					for (LitTab.Literal lit : pool) {
						LOCCTR += lit.length;
					}

					i += pool.size(); // skips over the inserted pool lines
					break;
				}

				case "CSECT" : {
					structs.set(i, new Instruction(LOCCTR, 
					line.label(), line.instruction(), 
					line.params(), 
					line.comment()));

					tabs.add(symbolTable);
					symbolTable = new SymbolTable(); 

					LOCCTR = 0; 
					break;
				}
				
				default: {
					flags.add(String.format("%s at line %s", "<OP Value Not Detected>", Integer.toString(i+1)));
					i++;
					continue;
				}

				}
			}

			i++;		
		}

		//loop exited by running off the end of the file without seeing END
		if (i >= structs.size()) {
			return structs;
		}

		Instruction last_line = structs.get(i);

		structs.set(i, new Instruction(LOCCTR, last_line.label(),
		                               last_line.instruction(), last_line.params(), last_line.comment()));

		//literals pending at END are placed immediately before the END line
		List<LitTab.Literal> pool = flushLiterals(structs, i, LOCCTR);

		for (LitTab.Literal lit : pool) {
			LOCCTR += lit.length;
		}

		file_length = String.format("%04x", LOCCTR - starting_address).toUpperCase();

		return structs;

	}

	private String parseByte(String params) {

		if (params.length() < 3 || params.charAt(1) != '\'') return "";
		char type = Character.toUpperCase(params.charAt(0));

		if (type != 'X' && type != 'C') return "";

		int end = params.lastIndexOf('\'');

		if (end != params.length() - 1 || end < 3) return "";

		String body = params.substring(2,end);

		if (type == 'X') {
			if (!body.matches("(?i)([0-9A-F]{2})+")) return "";
			return body.toUpperCase();
		}

		if (body.contains("'")) return "";
		return body;
	}

	private static Instruction toInstruction(Integer loc, String line, int line_num) {
		boolean hasLabel = !Character.isWhitespace(line.charAt(0));
		String[] row = line.trim().split("\\s+", hasLabel ? 4 : 3);

		if (hasLabel) {
			if (row.length < 2) {
				throw new IllegalArgumentException("Missing operation: " + line_num);
			}

			return new Instruction(
			           loc,
			           row[0],
			           row[1],
			           row.length > 2 ? row[2] : "",
			           row.length > 3 ? row[3] : ""
			       );
		}

		return new Instruction(
		           loc,
		           "",
		           row[0],
		           row.length > 1 ? row[1] : "",
		           row.length > 2 ? row[2] : ""
		       );
	}

	private ArrayList<Instruction> instructions() {
		ArrayList<Instruction> structs = new ArrayList<>();

		int i = 0; //source line number, incremented at the top of each read
		try (BufferedReader reader = new BufferedReader(new FileReader(this.filename))) {
			String line;
			while ((line = reader.readLine()) != null) {
				i++;

				if (line.isBlank()) {
					continue;
				}

				if (line.stripLeading().startsWith(".")) { //full comment lines
					continue;
				}

				structs.add(toInstruction(null, line, i));
			}
		} catch (IOException e) {
			throw new UncheckedIOException("Unable to read source file: " + this.filename, e);
		}
		return structs;
	}

	public boolean run() {
		flags.clear();
		SymbolTable.SYMTAB.clear();
		LitTab.LITTAB.clear();

		ArrayList<Instruction> instructions = instructions();
		init_pass(instructions);

		if (flags.isEmpty()) {
			try {
				Files.createDirectories(Path.of("temp-file-loc"));
			} catch (IOException e) {
				System.out.println("Error: Unable to create intermediate-file directory");
				return false;
			}

			try (BufferedWriter writer = new BufferedWriter(new FileWriter("temp-file-loc/intmed.txt"))) {
				for (Instruction struct : instructions) {
					writer.write(String.format("%04x", struct.loc()).toUpperCase() +
					             "\t" + struct.label() +
					             "\t" + struct.instruction() +
					             "\t" + struct.params() +
					             "\t" + struct.comment());
					writer.newLine();
				}
				System.out.println("---<Success>---");
				return true; //exit gracefully

			} catch (IOException e) {
				System.out.print("Error: Unable to locate: " + this.filename); return false;
			}

		} else {
			return false; //display errors in Main
		}
	}
}

/** 
 * 
 * CSEC
 * 
*/