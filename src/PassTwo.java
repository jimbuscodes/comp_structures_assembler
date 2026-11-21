import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;

// datastructs
import datastructs.LitTab;
import datastructs.OpTab.OpInfo;
import datastructs.SymbolTable;
import static datastructs.OpTab.OPTAB;

public class PassTwo {

    static final String INTERMEDIATE = ""; // intermediate file location
	static final String OBJECT_FILE  = "out/object.txt"; // object file location (need to add)
	static final String LISTING_FILE = ""; // listing file location (need to add)
    static final int MAX_TEXT_BYTES = 30;  // 60 hex char per text record

    // register name to number mapping
    static final Map<String, Integer> REGS = Map.of("A", 0, "X", 1, "L", 2, "B", 3, "S", 4, "T", 5, "F", 6, "PC", 8, "SW", 9);

    public static ArrayList<String> flags = new ArrayList<>();
 
	final SymbolTable symbolTable = new SymbolTable();
	final String intermediateFile;
 
	final ArrayList<String> objectLines = new ArrayList<>();
	final ArrayList<String> modRecords = new ArrayList<>();
	final ArrayList<String> listing = new ArrayList<>();

    // current Text record
	int textStart = 0;
	final StringBuilder textBuf = new StringBuilder();
 
	Integer base = null; // set by BASE, cleared by NOBASE
 
	PassTwo(String intermediateFile) {
		this.intermediateFile = intermediateFile;
	}

    // Read the intermediate file and build the symbol table and literal table.
    private ArrayList<PassOne.Instruction> readIntermediate() {
		ArrayList<PassOne.Instruction> lines = new ArrayList<>();
 
		try (BufferedReader reader = new BufferedReader(new FileReader(intermediateFile))) {
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.isBlank()) continue;
 
				String[] f = line.split("\t", -1); // keep empty fields
				if (f.length < 5) {
					flags.add("<Malformed Intermediate Line> " + line);
					continue;
				}
 
				int loc = Integer.parseInt(f[0], 16);
				var ins = new PassOne.Instruction(loc, f[1], f[2], f[3], f[4]);
				lines.add(ins);
 
				if (f[1].equals("*")) {
					LitTab.Literal lit = LitTab.parse(f[2]);
					if (lit != null) {
						lit.address = loc;
						LitTab.LITTAB.put(lit.name, lit);
					}
				} else if (!f[1].isEmpty()) {
                    try {
						symbolTable.addSymbol(f[1], loc);
					} catch (IllegalArgumentException e) {
						// duplicates were already flagged in pass 1
					}
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException("Unable to read intermediate file: " + intermediateFile, e);
		}
		return lines;
	}

    // main pass 2 logic
    public void run() {
		SymbolTable.SYMTAB.clear();
		LitTab.LITTAB.clear();
		ArrayList<PassOne.Instruction> lines = readIntermediate();
		if (lines.isEmpty()) {
			flags.add("<Empty Intermediate File>");
			return;
		}
 
		int idx = 0;
		int start = 0;
		String progName = "";
 
		PassOne.Instruction first = lines.get(0);
		if (first.instruction().equalsIgnoreCase("START")) {
			progName = first.label();
			start = first.loc();
			addListing(first, "");
			idx = 1;
		}
 
		PassOne.Instruction last = lines.get(lines.size() - 1);
		if (!last.instruction().equalsIgnoreCase("END")) {
			flags.add("<Missing END>");
			return;
		}
		int length = last.loc() - start;
        objectLines.add(String.format("H^%-6.6s^%06X^%06X", progName, start, length));
 
		for (; idx < lines.size(); idx++) {
			PassOne.Instruction ins = lines.get(idx);
			String op = ins.instruction().toUpperCase();
 
			if (op.equals("END")) {
				addListing(ins, "");
				break;
			}
 
			String obj = "";
			boolean extended = op.startsWith("+");
			String mnemonic = extended ? op.substring(1) : op;
			OpInfo info = OPTAB.get(mnemonic);

            if (ins.label().equals("*")) {                       // literal pool entry
				LitTab.Literal lit = LitTab.parse(ins.instruction());
				obj = lit == null ? "" : lit.hex;
			} else if (info != null) {
				obj = assembleInstruction(ins, mnemonic, info, extended);
			} else if (op.equals("BYTE")) {
				LitTab.Literal c = LitTab.parse("=" + ins.params()); // same X'..' / C'..' syntax
				if (c == null) flag("Invalid Constant", ins);
				else obj = c.hex;
			} else if (op.equals("WORD")) {
				obj = wordHex(ins);
			} else if (op.equals("RESW") || op.equals("RESB")) {
				flushText();                                      // gap in memory: start a new Text record next
			} else if (op.equals("BASE")) {
				Integer addr = symbolTable.getAddress(ins.params());
				if (addr == null) flag("Undefined Symbol " + ins.params(), ins);
				else base = addr;
			} else if (op.equals("NOBASE")) {
				base = null;
			}

            if (!obj.isEmpty()) addToText(ins.loc(), obj);
			addListing(ins, obj);
		}

        flushText();
		objectLines.addAll(modRecords);
 
		// End record: address of first executable instruction
		int first_exec = start;
		if (!last.params().isEmpty()) {
			Integer addr = symbolTable.getAddress(last.params());
			if (addr == null) flag("Undefined Symbol " + last.params(), last);
			else first_exec = addr;
		}
		objectLines.add(String.format("E^%06X", first_exec));
	}

    // assemble an instruction, resolving symbols and literals
    private String assembleInstruction(PassOne.Instruction ins, String mnemonic, OpInfo info, boolean extended) {
		int opcode = info.op_code();
		int format = info.format();
 
		if (extended && format != 3) {
			flag("Invalid Extended Instruction", ins);
			return "";
		}
 
		if (format == 1) {
			return String.format("%02X", opcode);
		}
		if (format == 2) {
			return assembleFormat2(ins, mnemonic, opcode);
		}
		return assembleFormat34(ins, info, extended);
	}

    // assemble format 2 instruction, resolving registers and constants
    private String assembleFormat2(PassOne.Instruction ins, String mnemonic, int opcode) {
		String[] r = ins.params().split(",");
		int r1 = 0, r2 = 0;
		try {
			if (mnemonic.equals("SVC")) {
				r1 = Integer.parseInt(r[0].trim());
			} else if (mnemonic.equals("SHIFTL") || mnemonic.equals("SHIFTR")) {
				r1 = register(r[0]);
				r2 = Integer.parseInt(r[1].trim()) - 1; // shift count is stored as n-1
			} else {
				r1 = register(r[0]);
				if (r.length > 1) r2 = register(r[1]);
			}
		} catch (RuntimeException e) { // bad number / missing operand
			flag("Invalid Operand", ins);
			return "";
		}
		if (r1 < 0 || r2 < 0 || r1 > 15 || r2 > 15) {
			flag("Invalid Register", ins);
			return "";
		}
		return String.format("%02X%X%X", opcode, r1, r2);
	}

    // convert register name to number, or -1 if invalid
    private int register(String name) {
		Integer n = REGS.get(name.trim().toUpperCase());
		return n == null ? -1 : n;
	}

    // assemble format 3 or 4 instruction, resolving symbols and literals
    private String assembleFormat34(PassOne.Instruction ins, OpInfo info, boolean extended) {
		int n = 1, i = 1, x = 0, b = 0, p = 0, e = extended ? 1 : 0;
 
		String operand = info.needs_param() ? ins.params().trim() : ""; // RSUB: ignore anything in the operand field
 
		if (operand.startsWith("#")) {          // immediate
			n = 0; i = 1;
			operand = operand.substring(1);
		} else if (operand.startsWith("@")) {   // indirect
			n = 1; i = 0;
			operand = operand.substring(1);
		}
 
		if (operand.toUpperCase().endsWith(",X")) { // indexed
			x = 1;
			operand = operand.substring(0, operand.length() - 2);
		}

        // resolve the operand to a number
		int target = 0;
		boolean isConstant = false;
 
		if (operand.isEmpty()) {
			isConstant = true;
		} else if (operand.startsWith("=")) {
			LitTab.Literal lit = LitTab.parse(operand);
			Integer addr = lit == null ? null : LitTab.getAddress(lit.name);
			if (addr == null) { flag("Undefined Literal " + operand, ins); isConstant = true; }
			else target = addr;
		} else if (operand.matches("-?\\d+")) {
			target = Integer.parseInt(operand);
			isConstant = true;
		} else {
			Integer addr = symbolTable.getAddress(operand);
			if (addr == null) { flag("Undefined Symbol " + operand, ins); isConstant = true; }
			else target = addr;
		}

        int disp;
		if (extended) {
			disp = target & 0xFFFFF;
			if (!isConstant) { // address changes if the program is relocated
				modRecords.add(String.format("M^%06X^05", ins.loc() + 1));
			}
		} else if (isConstant) {
			if (target < 0 || target > 4095) flag("Constant Out Of Range", ins);
			disp = target & 0xFFF;
		} else {
			int pc = ins.loc() + 3;
			int rel = target - pc;
			if (rel >= -2048 && rel <= 2047) {
				p = 1;
				disp = rel & 0xFFF;
			} else if (base != null && target - base >= 0 && target - base <= 4095) {
				b = 1;
				disp = target - base;
			} else {
				flag("Operand Not Addressable (use + or BASE)", ins);
				disp = 0;
			}
		}

        int opni = (info.op_code() & 0xFC) | (n << 1) | i; // set n/i bits
		int xbpe = (x << 3) | (b << 2) | (p << 1) | e; // set x/b/p/e bits
 
		if (extended) return String.format("%02X%X%05X", opni, xbpe, disp); // 20-bit disp
		return String.format("%02X%X%03X", opni, xbpe, disp); // 12-bit disp
	}
 
    // convert a WORD instruction to hex, resolving symbols if necessary
	private String wordHex(PassOne.Instruction ins) {
		String params = ins.params();
		try {
			return String.format("%06X", Integer.parseInt(params) & 0xFFFFFF); // 24-bit word
		} catch (NumberFormatException ex) {
			Integer addr = symbolTable.getAddress(params);
			if (addr == null) {
				flag("Invalid WORD Operand", ins); // undefined symbol
				return "";
			}
			return String.format("%06X", addr & 0xFFFFFF); // 24-bit word
		}
	}

    // text records and output
    private void addToText(int loc, String obj) {
		int curLen = textBuf.length() / 2;
		if (curLen > 0 && (curLen + obj.length() / 2 > MAX_TEXT_BYTES || loc != textStart + curLen)) {
			flushText();
			curLen = 0;
		}
		if (curLen == 0) textStart = loc;
		textBuf.append(obj);
	}
 
	private void flushText() {
		if (textBuf.length() == 0) return;
		objectLines.add(String.format("T^%06X^%02X^%s", textStart, textBuf.length() / 2, textBuf)); // length in bytes
		textBuf.setLength(0);
	}
 
	private void addListing(PassOne.Instruction ins, String obj) {
		listing.add(String.format("%04X  %-8s %-8s %-18s %s",
			ins.loc(), ins.label(), ins.instruction(), ins.params(), obj)); // loc, label, instruction, params, object code
	}
 
	private void flag(String message, PassOne.Instruction ins) {
		flags.add(String.format("<%s> at loc %04X", message, ins.loc())); // add to error flags
	}

    // main entry point
    public static void main(String[] args) throws IOException {
		PassTwo pass = new PassTwo(args.length > 0 ? args[0] : INTERMEDIATE);
		pass.run();
 
		Files.createDirectories(Path.of(LISTING_FILE).getParent());
		Files.write(Path.of(LISTING_FILE), pass.listing);
 
		if (flags.isEmpty()) {
			Files.write(Path.of(OBJECT_FILE), pass.objectLines);
			System.out.println("---<Success>---");
		} else {
			System.out.println("---<ERROR>---");
			flags.forEach(System.out::println);
		}
	}
}
