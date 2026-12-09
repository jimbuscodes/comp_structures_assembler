import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
 
	private static final class ControlSection {
		final String name;
		final int start;
		final ArrayList<PassOne.Instruction> lines = new ArrayList<>();
		final SymbolTable symbols = new SymbolTable();
		final LinkedHashMap<String, List<Integer>> literals = new LinkedHashMap<>();
		final ArrayList<String> externalDefinitions = new ArrayList<>();
		final ArrayList<String> externalReferences = new ArrayList<>();
		final LinkedHashMap<String, String> equExpressions = new LinkedHashMap<>();
		final Set<String> absoluteEqus = new HashSet<>();
		int length;

		ControlSection(String name, int start) {
			this.name = name;
			this.start = start;
		}
	}

	private record ExpressionTerm(String name, int sign) {}

	record ListingEntry(String location, String label, String instruction, String operand,
	                    String comment, String objectCode) {}

	SymbolTable symbolTable = new SymbolTable();
	final String intermediateFile;
	private ControlSection currentSection;
	private Map<String, Integer> externalReferenceNumbers = Map.of();
 
	final ArrayList<String> objectLines = new ArrayList<>();
	final ArrayList<String> modRecords = new ArrayList<>();
	final ArrayList<String> listing = new ArrayList<>();
	final ArrayList<ListingEntry> listingEntries = new ArrayList<>();

    // current Text record
	int textStart = 0;
	final StringBuilder textBuf = new StringBuilder();
 
	Integer base = null; // set by BASE, cleared by NOBASE
 
	PassTwo(String intermediateFile) {
		this.intermediateFile = intermediateFile;
	}

	private ArrayList<ControlSection> readIntermediate() {
		ArrayList<PassOne.Instruction> lines = new ArrayList<>();

		try (BufferedReader reader = new BufferedReader(new FileReader(intermediateFile))) {
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.isBlank()) continue;

				String[] fields = line.split("\t", -1);
				if (fields.length < 5) {
					flags.add("<Malformed Intermediate Line> " + line);
					continue;
				}

				try {
					int loc = Integer.parseInt(fields[0], 16);
					lines.add(new PassOne.Instruction(loc, fields[1], fields[2], fields[3], fields[4]));
				} catch (NumberFormatException e) {
					flags.add("<Malformed Intermediate Location> " + line);
				}
			}
		} catch (IOException e) {
			throw new UncheckedIOException("Unable to read intermediate file: " + intermediateFile, e);
		}

		ArrayList<ControlSection> sections = new ArrayList<>();
		ControlSection current = null;
		for (PassOne.Instruction ins : lines) {
			String op = ins.instruction().toUpperCase();
			if (current == null) {
				current = new ControlSection(ins.label(), ins.loc());
				sections.add(current);
			}

			if (op.equals("CSECT")) {
				current.lines.add(ins);
				current.length = ins.loc() - current.start;
				current = new ControlSection(ins.label(), 0);
				sections.add(current);
				if (!ins.label().isEmpty()) {
					current.symbols.addSymbol(ins.label(), 0);
				}
				continue;
			}

			current.lines.add(ins);
			if (ins.label().equals("*")) {
				LitTab.Literal literal = LitTab.parse(ins.instruction());
				if (literal != null) {
					current.literals.computeIfAbsent(literal.name, name -> new ArrayList<>()).add(ins.loc());
				}
			} else if (!ins.label().isEmpty() && !op.equals("END")) {
				try {
					current.symbols.addSymbol(ins.label(), ins.loc());
				} catch (IllegalArgumentException e) {
					flags.add(String.format("<Duplicate Symbol Detected> %s", ins.label()));
				}
			}

			if (op.equals("EQU") && !ins.label().isEmpty()) {
				current.equExpressions.put(ins.label(), ins.params());
			} else if (op.equals("EXTDEF")) {
				addNames(current.externalDefinitions, ins.params());
			} else if (op.equals("EXTREF")) {
				addNames(current.externalReferences, ins.params());
			} else if (op.equals("END")) {
				current.length = ins.loc() - current.start;
			}
		}

		for (ControlSection section : sections) {
			classifyAbsoluteEqus(section);
		}
		return sections;
	}

	private void addNames(ArrayList<String> names, String operands) {
		for (String name : operands.split(",")) {
			String trimmed = name.trim();
			if (!trimmed.isEmpty() && !names.contains(trimmed)) {
				names.add(trimmed);
			}
		}
	}

	public void run() {
		flags.clear();
		objectLines.clear();
		modRecords.clear();
		listing.clear();
		listingEntries.clear();
		textBuf.setLength(0);
		LitTab.LITTAB.clear();

		ArrayList<ControlSection> sections = readIntermediate();
		if (sections.isEmpty()) {
			flags.add("<Empty Intermediate File>");
			return;
		}

		ControlSection lastSection = sections.get(sections.size() - 1);
		PassOne.Instruction endLine = lastSection.lines.isEmpty()
		                              ? null
		                              : lastSection.lines.get(lastSection.lines.size() - 1);
		if (endLine == null || !endLine.instruction().equalsIgnoreCase("END")) {
			flags.add("<Missing END>");
			return;
		}

		int firstExec = sections.get(0).start;
		if (!endLine.params().isEmpty()) {
			Integer entry = resolveEntry(sections, endLine.params());
			if (entry == null) {
				flag("Undefined Symbol " + endLine.params(), endLine);
			} else {
				firstExec = entry;
			}
		}

		for (int sectionIndex = 0; sectionIndex < sections.size(); sectionIndex++) {
			ControlSection section = sections.get(sectionIndex);
			currentSection = section;
			symbolTable = section.symbols;
			base = null;
			textBuf.setLength(0);
			modRecords.clear();
			externalReferenceNumbers = assignExternalReferenceNumbers(section);

			objectLines.add(String.format("H^%-6.6s^%06X^%06X",
			                              section.name, section.start, section.length));
			writeDefinitionRecord(section);
			writeReferenceRecord(section);

			for (PassOne.Instruction ins : section.lines) {
				String op = ins.instruction().toUpperCase();
				if (op.equals("START") || op.equals("CSECT") || op.equals("END")) {
					addListing(ins, "");
					continue;
				}

				String obj = "";
				boolean extended = op.startsWith("+");
				String mnemonic = extended ? op.substring(1) : op;
				OpInfo info = OPTAB.get(mnemonic);

				if (ins.label().equals("*")) {
					LitTab.Literal literal = LitTab.parse(ins.instruction());
					obj = literal == null ? "" : literal.hex;
				} else if (info != null) {
					obj = assembleInstruction(ins, mnemonic, info, extended);
				} else if (op.equals("BYTE")) {
					LitTab.Literal constant = LitTab.parse("=" + ins.params());
					if (constant == null) flag("Invalid Constant", ins);
					else obj = constant.hex;
				} else if (op.equals("WORD")) {
					obj = wordHex(ins);
				} else if (op.equals("RESW") || op.equals("RESB")) {
					flushText();
				} else if (op.equals("BASE")) {
					Integer address = symbolTable.getAddress(ins.params());
					if (address == null) flag("Undefined Symbol " + ins.params(), ins);
					else base = address;
				} else if (op.equals("NOBASE")) {
					base = null;
				}

				if (!obj.isEmpty()) addToText(ins.loc(), obj);
				addListing(ins, obj);
			}

			flushText();
			objectLines.addAll(modRecords);
			objectLines.add(sectionIndex == 0
			                ? String.format("E^%06X", firstExec)
			                : "E");
		}
	}

	private LinkedHashMap<String, Integer> assignExternalReferenceNumbers(ControlSection section) {
		LinkedHashMap<String, Integer> references = new LinkedHashMap<>();
		int number = 2;
		for (String name : section.externalReferences) {
			if (section.symbols.containsSymbol(name)) {
				flags.add("<EXTREF conflicts with local symbol> " + name);
			} else {
				references.put(name, number++);
			}
		}
		return references;
	}

	private void writeDefinitionRecord(ControlSection section) {
		if (section.externalDefinitions.isEmpty()) return;

		StringBuilder record = new StringBuilder("D");
		for (String name : section.externalDefinitions) {
			Integer address = section.symbols.getAddress(name);
			if (address == null) {
				flags.add("<Undefined EXTDEF> " + name);
				continue;
			}
			record.append('^').append(String.format("%-6.6s", name))
			    .append('^').append(String.format("%06X", address));
		}
		if (record.length() > 1) objectLines.add(record.toString());
	}

	private void writeReferenceRecord(ControlSection section) {
		if (externalReferenceNumbers.isEmpty()) return;

		StringBuilder record = new StringBuilder("R");
		for (Map.Entry<String, Integer> reference : externalReferenceNumbers.entrySet()) {
			record.append('^').append(String.format("%02X", reference.getValue()))
			    .append('^').append(String.format("%-6.6s", reference.getKey()));
		}
		objectLines.add(record.toString());
	}

	private Integer resolveEntry(List<ControlSection> sections, String operand) {
		try {
			return Integer.parseInt(operand);
		} catch (NumberFormatException e) {
			for (ControlSection section : sections) {
				Integer address = section.symbols.getAddress(operand);
				if (address != null) return address;
			}
			return null;
		}
	}

	private void classifyAbsoluteEqus(ControlSection section) {
		for (String name : section.equExpressions.keySet()) {
			Integer coefficient = equRelocationCoefficient(section, name, new HashSet<>());
			if (coefficient != null && coefficient == 0) {
				section.absoluteEqus.add(name);
			}
		}
	}

	private Integer equRelocationCoefficient(ControlSection section, String name, Set<String> resolving) {
		String expression = section.equExpressions.get(name);
		if (expression == null || !resolving.add(name)) return null;

		List<ExpressionTerm> terms = parseExpression(expression);
		if (terms == null) {
			resolving.remove(name);
			return null;
		}

		int coefficient = 0;
		for (ExpressionTerm term : terms) {
			int termCoefficient;
			if (term.name().equals("*")) {
				termCoefficient = 1;
			} else if (term.name().matches("\\d+")) {
				termCoefficient = 0;
			} else if (section.equExpressions.containsKey(term.name())) {
				Integer nested = equRelocationCoefficient(section, term.name(), resolving);
				if (nested == null) {
					resolving.remove(name);
					return null;
				}
				termCoefficient = nested;
			} else {
				termCoefficient = 1;
			}
			coefficient += term.sign() * termCoefficient;
		}

		resolving.remove(name);
		return coefficient;
	}

	private List<ExpressionTerm> parseExpression(String expression) {
		if (expression == null || expression.isBlank()) return null;

		ArrayList<ExpressionTerm> terms = new ArrayList<>();
		int index = 0;
		int sign = 1;
		boolean expectingTerm = true;

		while (index < expression.length()) {
			while (index < expression.length() && Character.isWhitespace(expression.charAt(index))) {
				index++;
			}
			if (index == expression.length()) break;

			char next = expression.charAt(index);
			if (!expectingTerm) {
				if (next != '+' && next != '-') return null;
				sign = next == '+' ? 1 : -1;
				expectingTerm = true;
				index++;
				continue;
			}
			if (terms.isEmpty() && (next == '+' || next == '-')) {
				sign = next == '+' ? 1 : -1;
				index++;
				continue;
			}
			if (next == '+' || next == '-') return null;

			int start = index;
			while (index < expression.length()
			        && expression.charAt(index) != '+'
			        && expression.charAt(index) != '-') {
				index++;
			}
			String term = expression.substring(start, index).trim();
			if (!term.matches("\\*|[A-Za-z_][A-Za-z0-9_]*|\\d+")) return null;
			terms.add(new ExpressionTerm(term, sign));
			sign = 1;
			expectingTerm = false;
		}

		return terms.isEmpty() || expectingTerm ? null : terms;
	}

	private Integer resolveLiteral(String name, int instructionLocation) {
		List<Integer> addresses = currentSection.literals.get(name);
		if (addresses == null || addresses.isEmpty()) return null;

		Integer nearest = null;
		long nearestDistance = Long.MAX_VALUE;
		for (Integer address : addresses) {
			long distance = Math.abs((long) address - instructionLocation);
			if (distance < nearestDistance) {
				nearest = address;
				nearestDistance = distance;
			}
		}
		return nearest;
	}

	private String modificationRecord(int address, int halfBytes, int sign, int referenceNumber) {
		return String.format("M^%06X^%02X^%c%02X",
		                     address, halfBytes, sign >= 0 ? '+' : '-', referenceNumber);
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
		boolean isExternal = false;
		int externalReference = 0;
 
		if (operand.isEmpty()) {
			isConstant = true;
		} else if (operand.startsWith("=")) {
			LitTab.Literal lit = LitTab.parse(operand);
			Integer addr = lit == null ? null : resolveLiteral(lit.name, ins.loc());
			if (addr == null) { flag("Undefined Literal " + operand, ins); isConstant = true; }
			else target = addr;
		} else if (operand.matches("-?\\d+")) {
			try {
				target = Integer.parseInt(operand);
				isConstant = true;
			} catch (NumberFormatException exception) {
				flag("Invalid Operand " + operand, ins);
				isConstant = true;
			}
		} else if (operand.contains("*") || operand.contains("+") || operand.contains("-")) {
			List<ExpressionTerm> terms = parseExpression(operand);
			if (terms == null) {
				flag("Undefined Symbol " + operand, ins);
				isConstant = true;
			} else {
				isConstant = true;
				for (ExpressionTerm term : terms) {
					if (term.name().equals("*")) {
						target += term.sign() * ins.loc();
						isConstant = false;
					} else if (term.name().matches("-?\\d+")) {
						target += term.sign() * Integer.parseInt(term.name());
					} else {
						Integer address = symbolTable.getAddress(term.name());
						if (address == null) {
							flag("Undefined Symbol " + term.name(), ins);
							target = 0;
							isConstant = true;
							break;
						}
						target += term.sign() * address;
						if (!currentSection.absoluteEqus.contains(term.name())) {
							isConstant = false;
						}
					}
				}
			}
		} else {
			Integer addr = symbolTable.getAddress(operand);
			if (addr != null) {
				target = addr;
				isConstant = currentSection.absoluteEqus.contains(operand);
			} else {
				Integer reference = externalReferenceNumbers.get(operand);
				if (reference != null) {
					isExternal = true;
					externalReference = reference;
				} else {
					flag("Undefined Symbol " + operand, ins);
					isConstant = true;
				}
			}
		}

        int disp;
		if (extended) {
			if (isExternal) {
				disp = 0;
				modRecords.add(modificationRecord(ins.loc() + 1, 5, 1, externalReference));
			} else {
				disp = target & 0xFFFFF;
				if (!isConstant) {
					modRecords.add(modificationRecord(ins.loc() + 1, 5, 1, 1));
				}
			}
		} else if (isExternal) {
			flag("External Symbol Requires Format 4", ins);
			disp = 0;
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
 
	private String wordHex(PassOne.Instruction ins) {
		List<ExpressionTerm> terms = parseExpression(ins.params());
		if (terms == null) {
			flag("Invalid WORD Operand", ins);
			return "";
		}

		long value = 0;
		ArrayList<String> modifications = new ArrayList<>();
		for (ExpressionTerm term : terms) {
			if (term.name().matches("\\d+")) {
				try {
					value += (long) term.sign() * Integer.parseInt(term.name());
				} catch (NumberFormatException e) {
					flag("Invalid WORD Operand", ins);
					return "";
				}
				continue;
			}

			if (term.name().equals("*")) {
				value += (long) term.sign() * ins.loc();
				modifications.add(modificationRecord(ins.loc(), 6, term.sign(), 1));
				continue;
			}

			Integer address = symbolTable.getAddress(term.name());
			if (address != null) {
				value += (long) term.sign() * address;
				if (!currentSection.absoluteEqus.contains(term.name())) {
					modifications.add(modificationRecord(ins.loc(), 6, term.sign(), 1));
				}
				continue;
			}

			Integer reference = externalReferenceNumbers.get(term.name());
			if (reference != null) {
				modifications.add(modificationRecord(ins.loc(), 6, term.sign(), reference));
				continue;
			}

			flag("Invalid WORD Operand", ins);
			return "";
		}

		modRecords.addAll(modifications);
		return String.format("%06X", value & 0xFFFFFF);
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
		listingEntries.add(new ListingEntry(
			String.format("%04X", ins.loc()), ins.label(), ins.instruction(),
			ins.params(), ins.comment(), obj));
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