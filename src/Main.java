package src;

import java.io.File;
import java.io.FileNotFoundException;
import java.util.Scanner;

public class Main {
    
    public static void main(String[] args){

        if (args.length < 1){
            System.out.println("Please provide file.");
        } 

        String filePath = args[0];
        File srcFile = new File(filePath);
        
        try(Scanner fRead = new Scanner(srcFile)){
            while (fRead.hasNextLine()){
                String line = fRead.nextLine();
                System.out.println(line);
            }
        }catch (FileNotFoundException e){
            System.out.println("Error: " + srcFile + "not found!");
        }
        
        
    }
}
