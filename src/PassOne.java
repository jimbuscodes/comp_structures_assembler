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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List; 
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PassOne {

	SymbolTable symbolTable = new SymbolTable();
	String filename;
	public static String file_length;
	public static ArrayList<String> flags = new ArrayList<>();

	ArrayList<SymbolTable> tabs = new ArrayList<>();

	private record MacroDef(String[] params, List<Instruction> body) {}
	private final HashMap<String, MacroDef> macros = new HashMap<>();
	private static final Pattern MACRO_PARAM = Pattern.compile("&\\w+");
	private static final int MAX_MACRO_DEPTH = 50;

	public PassOne(String filename) {
		this.filename = filename;
	}

	public record Instruction(Integer loc, String label, String instruction, String params, String comment) {}

	private ArrayList<Instruction> expandMacros(ArrayList<Instruction> source) {
		ArrayList<Instruction> out = new ArrayList<>();
		int i = 0;

		while (i < source.size()) {
			Instruction line = source.get(i);

			if (line.instruction().equalsIgnoreCase("MACRO")) {
				// expected format: NAME MACRO &A,&B
				String name = line.label();
				String[] params = line.params().isEmpty() ? new String[0] : line.params().split(",");
				List<Instruction> body = new ArrayList<>();
				int j = i + 1;
				boolean ended = false;

				while (j < source.size()) {
					Instruction next = source.get(j);
					String op = next.instruction().toUpperCase();
					if (op.equals("MEND")) {
						ended = true;
						break;
					}
					if (op.equals("MACRO")) {
						break; // nested definitions are not supported
					}
					body.add(next);
					j++;
				}

				if (!ended || name.isEmpty()) {
					flags.add(String.format("%s at line %s", "<Invalid Macro Definition>", Integer.toString(i + 1)));
					i = Math.max(j, i + 1);
					continue;
				}
				if (macros.containsKey(name)) {
					flags.add(String.format("%s at line %s", "<Duplicate Macro Detected>", Integer.toString(i + 1)));
				} else {
					macros.put(name, new MacroDef(params, body));
				}
				i = j + 1; // skip past MEND, the definition produces no output
				continue;
			}

			if (macros.containsKey(line.instruction())) {
				out.addAll(expandCall(line, i + 1, 0));
			} else {
				out.add(line);
			}
			i++;
		}
		return out;
	}

	private List<Instruction> expandCall(Instruction call, int lineNumber, int depth) {
		List<Instruction> result = new ArrayList<>();
		if (depth > MAX_MACRO_DEPTH) {
			flags.add(String.format("%s at line %s", "<Recursive Macro Expansion>", Integer.toString(lineNumber)));
			return result;
		}

		MacroDef def = macros.get(call.instruction());
		String[] args = call.params().isEmpty() ? new String[0] : call.params().split(",", -1);

		Map<String, String> argTab = new HashMap<>();
		for (int k = 0; k < def.params().length; k++) {
			argTab.put(def.params()[k].trim(), k < args.length ? args[k].trim() : "");
		}

		for (int k = 0; k < def.body().size(); k++) {
			Instruction b = def.body().get(k);
			String label = substitute(b.label(), argTab);

			if (k == 0 && !call.label().isEmpty()) {
				// a label on the invocation goes on the first expanded line
				if (label.isEmpty()) {
					label = call.label();
				} else {
					flags.add(String.format("%s at line %s", "<Macro Label Conflict>", Integer.toString(lineNumber)));
				}
			}

			Instruction line = new Instruction(null, label,
			                                   substitute(b.instruction(), argTab),
			                                   substitute(b.params(), argTab),
			                                   substitute(b.comment(), argTab));

			String expandedOp = line.instruction();
			String expandedParams = line.params().trim();
			if (!expandedOp.startsWith("+") && expandedParams.startsWith("=")) {
				String mnemonic = expandedOp.toUpperCase();
				var opInfo = OPTAB.get(mnemonic);
				if (opInfo != null && opInfo.format() == 3) {
					line = new Instruction(null, line.label(),
					                       "+" + expandedOp,
					                       line.params(),
					                       line.comment());
				}
			}

			if (macros.containsKey(line.instruction())) {
				result.addAll(expandCall(line, lineNumber, depth + 1));
			} else {
				result.add(line);
			}
		}

		if (def.body().isEmpty() && !call.label().isEmpty()) {
			flags.add(String.format("%s at line %s", "<Macro Label Conflict>", Integer.toString(lineNumber)));
		}
		return result;
	}

	// single pass: each &PARAM is replaced once and replacements are never re-scanned
	private String substitute(String text, Map<String, String> argTab) {
		Matcher m = MACRO_PARAM.matcher(text);
		StringBuilder out = new StringBuilder();
		while (m.find()) {
			m.appendReplacement(out, Matcher.quoteReplacement(argTab.getOrDefault(m.group(), m.group())));
		}
		m.appendTail(out);
		return out.toString();
	}

	// -------------------------------------------------------------- literals

	private List<LitTab.Literal> flushLiterals(
	    ArrayList<Instruction> structs,
	    ArrayList<ProgramBlock> instructionBlocks,
	    int at,
	    int locctr,
	    ProgramBlock block) {
		List<LitTab.Literal> pool = new ArrayList<>();
		for (LitTab.Literal lit : block.literals.values()) {
			if (lit.address == null) {
				lit.address = locctr;
				locctr += lit.length;
				pool.add(lit);
			}
		}

		for (LitTab.Literal lit : pool) {
			structs.add(at, new Instruction(lit.address, "*", lit.name, "", ""));
			instructionBlocks.add(at, block);
			at++;
		}

		return pool;
	}

	private int flushAllLiterals(
	    ArrayList<Instruction> structs,
	    ArrayList<ProgramBlock> instructionBlocks,
	    int at,
	    LinkedHashMap<String, ProgramBlock> blocks) {
		int inserted = 0;
		for (ProgramBlock block : blocks.values()) {
			List<LitTab.Literal> pool = flushLiterals(
			    structs, instructionBlocks, at + inserted, block.LOCCTR, block);
			for (LitTab.Literal literal : pool) {
				block.LOCCTR += literal.length;
			}
			inserted += pool.size();
		}
		return inserted;
	}

	private record SymbolLocation(ProgramBlock block, int offset) {}

	private static final class EquDefinition {
		final String expression;
		final ProgramBlock block;
		final int offset;
		final int lineNumber;
		final int sectionOrigin;

		EquDefinition(String expression, ProgramBlock block, int offset, int lineNumber, int sectionOrigin) {
			this.expression = expression;
			this.block = block;
			this.offset = offset;
			this.lineNumber = lineNumber;
			this.sectionOrigin = sectionOrigin;
		}
	}

	private int finalizeSection(
	    ArrayList<Instruction> structs,
	    ArrayList<ProgramBlock> instructionBlocks,
	    LinkedHashMap<String, ProgramBlock> blocks,
	    LinkedHashMap<String, SymbolLocation> symbols,
	    LinkedHashMap<String, EquDefinition> equDefinitions,
	    int sectionOrigin) {
		int sectionLength = 0;
		for (ProgramBlock block : blocks.values()) {
			block.startOffset = sectionLength;
			sectionLength += block.LOCCTR;
		}

		for (var entry : symbols.entrySet()) {
			SymbolLocation location = entry.getValue();
			symbolTable.put(entry.getKey(),
			                sectionOrigin + location.block().startOffset + location.offset());
		}

		Set<String> equErrors = new HashSet<>();
		for (String label : equDefinitions.keySet()) {
			resolveEqu(label, equDefinitions, new HashSet<>(), equErrors);
		}

		for (int i = 0; i < instructionBlocks.size(); i++) {
			ProgramBlock block = instructionBlocks.get(i);
			if (block == null || blocks.get(block.name) != block) {
				continue;
			}

			Instruction line = structs.get(i);
			if (line.loc() != null) {
				int address = sectionOrigin + block.startOffset + line.loc();
				if (line.instruction().equalsIgnoreCase("EQU")
				        && equDefinitions.containsKey(line.label())) {
					Integer equValue = symbolTable.getAddress(line.label());
					if (equValue != null) {
						address = equValue;
					}
				}
				structs.set(i, new Instruction(address, line.label(), line.instruction(), line.params(), line.comment()));
			}
			instructionBlocks.set(i, null);
		}

		return sectionLength;
	}

	private Integer resolveEqu(
	    String label,
	    LinkedHashMap<String, EquDefinition> equDefinitions,
	    Set<String> resolving,
	    Set<String> errors) {
		if (symbolTable.containsSymbol(label)) {
			return symbolTable.getAddress(label);
		}

		EquDefinition definition = equDefinitions.get(label);
		if (definition == null) {
			return null;
		}
		if (!resolving.add(label)) {
			reportEquError(label, definition, "<Circular EQU Definition>", errors);
			return null;
		}

		Integer value = evaluateEqu(definition, equDefinitions, resolving, errors);
		resolving.remove(label);
		if (value == null) {
			reportEquError(label, definition, "<Invalid EQU Expression>", errors);
			return null;
		}

		symbolTable.put(label, value);
		return value;
	}

	private Integer evaluateEqu(
	    EquDefinition definition,
	    LinkedHashMap<String, EquDefinition> equDefinitions,
	    Set<String> resolving,
	    Set<String> errors) {
		String expression = definition.expression.trim();
		if (expression.isEmpty()) {
			return null;
		}

		int total = 0;
		int sign = 1;
		int index = 0;
		boolean foundTerm = false;
		boolean expectingTerm = true;

		while (index < expression.length()) {
			while (index < expression.length() && Character.isWhitespace(expression.charAt(index))) {
				index++;
			}
			if (index == expression.length()) {
				break;
			}

			char next = expression.charAt(index);
			if (!expectingTerm) {
				if (next != '+' && next != '-') {
					return null;
				}
				sign = next == '+' ? 1 : -1;
				index++;
				expectingTerm = true;
				continue;
			}
			if ((next == '+' || next == '-') && foundTerm) {
				return null;
			}
			if (next == '+' || next == '-') {
				sign = next == '+' ? 1 : -1;
				index++;
				continue;
			}

			int start = index;
			while (index < expression.length()
			        && expression.charAt(index) != '+'
			        && expression.charAt(index) != '-') {
				index++;
			}
			String term = expression.substring(start, index).trim();
			if (term.isEmpty()) {
				return null;
			}

			Integer termValue;
			if (term.equals("*")) {
				termValue = definition.sectionOrigin
				            + definition.block.startOffset
				            + definition.offset;
			} else if (term.matches("\\d+")) {
				try {
					termValue = Integer.parseInt(term);
				} catch (NumberFormatException e) {
					return null;
				}
			} else if (term.matches("[A-Za-z_][A-Za-z0-9_]*")) {
				termValue = resolveEqu(term, equDefinitions, resolving, errors);
			} else {
				return null;
			}

			if (termValue == null) {
				return null;
			}
			try {
				total = Math.addExact(total, Math.multiplyExact(sign, termValue));
			} catch (ArithmeticException e) {
				return null;
			}
			sign = 1;
			foundTerm = true;
			expectingTerm = false;
		}

		return foundTerm && !expectingTerm ? total : null;
	}

	private void reportEquError(
	    String label,
	    EquDefinition definition,
	    String message,
	    Set<String> errors) {
		if (errors.add(label)) {
			flags.add(String.format("%s at line %s", message, Integer.toString(definition.lineNumber)));
		}
	}

	private ArrayList<Instruction> init_pass(ArrayList<Instruction> structs) {
		Instruction first_line = structs.get(0);
		LinkedHashMap<String, ProgramBlock> activeBlocks = new LinkedHashMap<>();
		ProgramBlock currentBlock = new ProgramBlock("");
		activeBlocks.put("", currentBlock);
		LinkedHashMap<String, SymbolLocation> symbolLocations = new LinkedHashMap<>();
		LinkedHashMap<String, EquDefinition> equDefinitions = new LinkedHashMap<>();
		ArrayList<ProgramBlock> instructionBlocks = new ArrayList<>();
		for (int line = 0; line < structs.size(); line++) {
			instructionBlocks.add(null);
		}

		//initialized LOCCTR and starting address, will be determined when first instruction is read
		int i = 1; //index set after the first line after starting address is determined
		int LOCCTR;
		int sectionOrigin;

		if (first_line.instruction().equalsIgnoreCase("START")) {
			LOCCTR = 0;
			sectionOrigin = Integer.parseInt(first_line.params(), 16);
			structs.set(0, new Instruction(0, first_line.label(),
			                               first_line.instruction(), first_line.params(), first_line.comment()));
			instructionBlocks.set(0, currentBlock);
			if (!first_line.label().isEmpty()) {
				symbolTable.addSymbol(first_line.label(), LOCCTR);
				symbolLocations.put(first_line.label(), new SymbolLocation(currentBlock, LOCCTR));
			}
			i = 1; //skips start instruction
		} else {
			LOCCTR = 0x0000;
			sectionOrigin = 0x0000;
			structs.set(0, new Instruction(LOCCTR, first_line.label(),
			                               first_line.instruction(), first_line.params(), first_line.comment()));
			i = 0; //does not skip start instruction
		}

		while (i < structs.size()
		        && !structs.get(i).instruction().equalsIgnoreCase("END")) {

			Instruction line = structs.get(i);

			if (!line.label().isEmpty()
			        && !line.instruction().equalsIgnoreCase("CSECT")
			        && !line.instruction().equalsIgnoreCase("EQU")) {
				if (equDefinitions.containsKey(line.label())) {
					flags.add(String.format("%s at line %s", "<Duplicate Symbol Detected>", Integer.toString(i + 1)));
				} else {
					try {
						symbolTable.addSymbol(line.label(), LOCCTR);
						symbolLocations.put(line.label(), new SymbolLocation(currentBlock, LOCCTR));
					} catch (IllegalArgumentException e) {
						flags.add(String.format("%s at line %s", "<Duplicate Symbol Detected>", Integer.toString(i + 1)));
					}
				}
			}

			String instruction = line.instruction().toUpperCase();
			if (!instruction.equals("CSECT")) {
				instructionBlocks.set(i, currentBlock);
			}
			String operand = line.params();
			if (operand.startsWith("=")) {
				String literal = operand;
				int comma = literal.indexOf(',');
				if (comma >= 0) literal = literal.substring(0, comma);
				LitTab.Literal parsedLiteral = LitTab.parse(literal);
				if (parsedLiteral != null) {
					currentBlock.literals.putIfAbsent(parsedLiteral.name, parsedLiteral);
				}
			}

			boolean isExtended = instruction.startsWith("+");
			String mnemonic = isExtended ? instruction.substring(1) : instruction;
			var op_code = OPTAB.get(mnemonic);

			if (op_code != null) {
				structs.set(i, new Instruction(LOCCTR, line.label(),
				                               line.instruction(), line.params(), line.comment()));
				LOCCTR += isExtended ? 4 : op_code.format();
			} else {
				switch (instruction) {
				case "WORD": {
					structs.set(i, new Instruction(LOCCTR, line.label(),
					                               line.instruction(), line.params(), line.comment()));
					LOCCTR += 0x0003;
					break;
				}

				case "USE": {
					structs.set(i, new Instruction(LOCCTR, line.label(),
												line.instruction(), line.params(), line.comment()));

					currentBlock.LOCCTR = LOCCTR;
					String blockName = line.params().trim();
					currentBlock = activeBlocks.computeIfAbsent(blockName, ProgramBlock::new);
					LOCCTR = currentBlock.LOCCTR;
					break;
				}

				case "RESW": {
					try {
						structs.set(i, new Instruction(LOCCTR, line.label(),
						                               line.instruction(), line.params(), line.comment()));
						LOCCTR += 3 * Integer.parseInt(line.params());
					} catch (NumberFormatException e) {
						flags.add(String.format("%s at line %s", "<Invalid Operand Detected>", Integer.toString(i + 1)));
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
						flags.add(String.format("%s at line %s", "<Invalid Operand Detected>", Integer.toString(i + 1)));
						i++;
						continue;
					}
					break;
				}
				case "BYTE": {
					String params = line.params();
					String body = parseByte(params);
					if (body.isEmpty()) {
						flags.add(String.format("%s at line %s", "<Invalid Constant Detected>", Integer.toString(i + 1)));
						i++;
						continue;
					}

					structs.set(i, new Instruction(LOCCTR, line.label(),
					                               line.instruction(), line.params(), line.comment()));
					LOCCTR += Character.toUpperCase(params.charAt(0)) == 'X'
					          ? body.length() / 2
					          : body.length();
					break;
				}
				case "BASE", "NOBASE", "EXTDEF", "EXTREF": {
					structs.set(i, new Instruction(LOCCTR, line.label(),
					                               line.instruction(), line.params(), line.comment()));
					break;
				}
				case "EQU": {
					structs.set(i, new Instruction(LOCCTR, line.label(),
					                               line.instruction(), line.params(), line.comment()));
					if (!line.label().isEmpty()) {
						if (symbolTable.containsSymbol(line.label()) || equDefinitions.containsKey(line.label())) {
							flags.add(String.format("%s at line %s", "<Duplicate Symbol Detected>", Integer.toString(i + 1)));
						} else {
							equDefinitions.put(line.label(),
							                   new EquDefinition(line.params(), currentBlock, LOCCTR, i + 1, sectionOrigin));
						}
					}
					break;
				}
				case "LTORG": {
					structs.set(i, new Instruction(LOCCTR, line.label(),
					                               line.instruction(), line.params(), line.comment()));
					List<LitTab.Literal> pool = flushLiterals(
					    structs, instructionBlocks, i + 1, LOCCTR, currentBlock);
					for (LitTab.Literal lit : pool) {
						LOCCTR += lit.length;
					}
					i += pool.size();
					break;
				}
				case "CSECT": {
					currentBlock.LOCCTR = LOCCTR;
					i += flushAllLiterals(structs, instructionBlocks, i, activeBlocks);

					structs.set(i, new Instruction(LOCCTR, line.label(),
					                               line.instruction(), line.params(), line.comment()));
					instructionBlocks.set(i, null);
					int sectionLength = finalizeSection(
					    structs, instructionBlocks, activeBlocks, symbolLocations,
					    equDefinitions, sectionOrigin);
					structs.set(i, new Instruction(sectionOrigin + sectionLength, line.label(),
					                               line.instruction(), line.params(), line.comment()));
					if (tabs.isEmpty()) {
						file_length = String.format("%04x", sectionLength).toUpperCase();
					}
					tabs.add(symbolTable);
					symbolTable = new SymbolTable();
					LOCCTR = 0;
					sectionOrigin = 0;
					symbolLocations = new LinkedHashMap<>();
					equDefinitions = new LinkedHashMap<>();
					activeBlocks = new LinkedHashMap<>();
					currentBlock = new ProgramBlock("");
					activeBlocks.put("", currentBlock);
					if (!line.label().isEmpty()) {
						symbolTable.addSymbol(line.label(), LOCCTR);
						symbolLocations.put(line.label(), new SymbolLocation(currentBlock, LOCCTR));
					}
					LitTab.LITTAB.clear();
					break;
				}
				default: {
					flags.add(String.format("%s at line %s", "<OP Value Not Detected>", Integer.toString(i + 1)));
					i++;
					continue;
				}
				}
			}

			currentBlock.LOCCTR = LOCCTR;
			i++;
		}

		if (i >= structs.size()) {
			flushAllLiterals(structs, instructionBlocks, structs.size(), activeBlocks);
			int sectionLength = finalizeSection(
			    structs, instructionBlocks, activeBlocks, symbolLocations,
			    equDefinitions, sectionOrigin);
			tabs.add(symbolTable);
			if (tabs.size() == 1) {
				file_length = String.format("%04x", sectionLength).toUpperCase();
			}
			return structs;
		}

		Instruction last_line = structs.get(i);
		structs.set(i, new Instruction(LOCCTR, last_line.label(),
		                               last_line.instruction(), last_line.params(), last_line.comment()));

		currentBlock.LOCCTR = LOCCTR;
		i += flushAllLiterals(structs, instructionBlocks, i, activeBlocks);
		instructionBlocks.set(i, null);
		int sectionLength = finalizeSection(
		    structs, instructionBlocks, activeBlocks, symbolLocations,
		    equDefinitions, sectionOrigin);
		structs.set(i, new Instruction(sectionOrigin + sectionLength, last_line.label(),
		                               last_line.instruction(), last_line.params(), last_line.comment()));
		tabs.add(symbolTable);
		if (tabs.size() == 1) {
			file_length = String.format("%04x", sectionLength).toUpperCase();
		}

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
		tabs.clear();
		macros.clear();
		symbolTable.clear();

		LitTab.LITTAB.clear();

		ArrayList<Instruction> instructions = expandMacros(instructions());
		if (!flags.isEmpty() || instructions.isEmpty()) {
			return false; //display errors in Main
		}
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

	private static final class ProgramBlock {
		final String name;
		int LOCCTR = 0;
		int startOffset;
		final LinkedHashMap<String, LitTab.Literal> literals = new LinkedHashMap<>();

		ProgramBlock(String name) {
			this.name = name;
		}
	}
}