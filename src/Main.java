package src;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;

public class Main
{
	public static String[] insert(String val, String[] arr) {
        int incr = 1;
		String[] content = new String[arr.length + incr]; //LOC and comment if array contains comment

        if (arr.length > 4) {
            content = new String[arr.length + incr++];
        }


		content[0] = val;
        System.arraycopy(arr, 0, content, 1, arr.length);

		return content;
	}

	public static ArrayList<String[]> instructions(String filename) {
		/*
		NOTE: Each row array length is not the same.
		row length < 3 == ERROR
		row length 3 == Instruction and value
		row length 4 == Instruction with label and value'
        row length 5 == Instruction with label, value, and comment

		Array layout [LOC, LABEL, INSTRUCTION, VALUE, COMMENT]
		               0    1          2        3       4 

		@evolve to handle comments in future versions of this parser
		*/

		int LOC = 0;
		boolean started = false;
		ArrayList<String[]> structs = new ArrayList<>();

		try (BufferedReader reader = new BufferedReader(new FileReader(filename))) {
			String line;

			while ((line = reader.readLine()) != null) {
				String[] row = line.split("\\s+", 4); //splits indices 0-4 (non-inclusive) thus user may now create comment

				if (!started && row.length == 4 && row[1].equals("START")) {
					LOC = Integer.parseInt(row[2], 16);  // parse operand as hex starting address
					structs.add(insert(String.format("%04x", LOC), row)); // add START line as-is, no LOC prepended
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