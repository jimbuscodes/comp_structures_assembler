import java.util.ArrayList;
import java.io.FileReader;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Arrays;

public class Main
{
	public static String[] insert(String val, String[] arr) {
		String[] content = new String[arr.length + 1];
		content[0] = val;
		for (int i = 0; i<arr.length; i++) {
			content[i + 1] = arr[i];
		}

		return content;
	}
	public static ArrayList<String[]> instructions(String filename) {
		/*
		NOTE: Each row array length is not the same.
		row length 1 == ERROR
		row length 2 == Instruction and value
		row length 3 == Instruction with label and value'

		Array layout [LOC, LABEL, INSTRUCTION, VALUE]
		               0    1          2        3

		@evolve to handle comments in future versions of this parser
		*/

		int LOC = 0;
		boolean started = false;
		ArrayList<String[]> structs = new ArrayList<>();

		try (BufferedReader reader = new BufferedReader(new FileReader(filename))) {
			String line;

			while ((line = reader.readLine()) != null) {
				String[] row = line.split("\\s+");

				if (!started && row.length == 3 && row[1].equals("START")) {
					LOC = Integer.parseInt(row[2], 16);  // parse operand as hex starting address
					structs.add(insert(String.format("%04x", LOC), row));                     // add START line as-is, no LOC prepended
					started = true;
					continue;
				}

				structs.add(insert(String.format("%04x", LOC), row));
				LOC += 3;
			}
		} catch (IOException e) {
			System.out.println(e);
		}

		return structs;
	}

	public static void main(String[] args) {

        if (args.length == 0) {
            return; 
        }
        
		String file = args[0];

		ArrayList<String[]> code = instructions(file);
		for (String[] row: code) {
			System.out.println(Arrays.toString(row));

		}
	}
}