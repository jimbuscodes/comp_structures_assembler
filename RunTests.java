public class RunTests {
    
    public static void main() {
        String[] files = {"basic", "control_section", "functions", "literals", "macros", "prog_blocks"};
        String ext = ".txt";
        String directory = "tests/";

        for (String file : files) {
            PassOne pass = new PassOne(directory + file + ext);
            boolean result = pass.run();

            IO.println(String.format("File Passed: %s == Result: %s", file, result ? "--Success--" : "-- Fail--"));

            if (!result) {
                for (String err : PassOne.flags) {
                    IO.println("- " + err);
                }
            }
            IO.println("\n");
        }
    }
}