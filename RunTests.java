import java.util.Set;

public class RunTests {
    
    public static void main(String[] args) {
        String[] files = {"basic", "comprehensive", "control_section", "functions", "literals", "macros", "prog_blocks"};
        Set<String> passTwoFiles = Set.of("basic", "comprehensive", "control_section", "functions", "literals", "prog_blocks");
        String ext = ".txt";
        String directory = "tests/";

        for (String file : files) {
            PassOne pass = new PassOne(directory + file + ext); //pass pme
            boolean passOneResult = pass.run();

            IO.println(String.format("%s Pass One: %s", file,
                                     passOneResult ? "--Success--" : "--Fail--"));

            if (!passOneResult) {
                for (String err : PassOne.flags) {
                    IO.println("- " + err);
                }
                continue;
            }

            if (!passTwoFiles.contains(file)) {
                IO.println(String.format("%s Pass Two: --Skipped (no Pass Two fixture)", file));
                IO.println("\n");
                continue;
            }

            PassTwo passTwo = new PassTwo("temp-file-loc/intmed.txt");
            passTwo.run();
            boolean passTwoResult = PassTwo.flags.isEmpty();
            IO.println(String.format("%s Pass Two: %s", file,
                                     passTwoResult ? "--Success--" : "--Fail--"));

            if (!passTwoResult) {
                for (String err : PassTwo.flags) {
                    IO.println("- " + err);
                }
            }
            IO.println("\n");
        }
    }
}