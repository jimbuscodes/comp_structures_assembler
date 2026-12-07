//swing imports
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.BufferedWriter;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileWriter;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import javax.swing.BorderFactory;
<<<<<<< HEAD
import javax.swing.ImageIcon;
=======
import javax.swing.JFileChooser;
>>>>>>> 836fb34c53b740f226400a0b6f26a0262af32055
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JButton;
import javax.swing.filechooser.FileNameExtensionFilter;

public class Main extends JFrame {
    String inFile;
    PassOne passOne;
    
    Main(String inFile) {
        this.inFile = inFile;

        passOne = new PassOne(inFile);

        boolean isSuccess = passOne.run();
        
        //frame params
        JTextArea intermediate = new JTextArea();
        intermediate.setEditable(false);

        JTextArea machine_code = new JTextArea();
        machine_code.setEditable(false);

        JButton export = new JButton("Export Object Code");
        export.addActionListener(e -> exportObjectCode(machine_code.getText()));

        //run pass two if pass one is successful
        if (isSuccess) {
            PassTwo.flags.clear();
            PassTwo passTwo = new PassTwo("temp-file-loc/intmed.txt");
            passTwo.run();

            if (PassTwo.flags.isEmpty()) {
                machine_code.setText(String.join(System.lineSeparator(), passTwo.objectLines));
            } else {
                PassOne.flags.addAll(PassTwo.flags);
                isSuccess = false;
            }
        }

        JTextArea errors = new JTextArea();
        errors.setEditable(false);

        Dimension file_size = new Dimension(375,200); 

        JPanel file_pane = initial_file_pane(file_size);
        
        JPanel intermediate_pane = makeIntermediate(file_size); 

        JPanel errors_pane = makeErrorPane();

        JPanel object_code = new JPanel(new BorderLayout());
        object_code.add(makeSquare(machine_code, new Dimension(375 * 2, 200), "Object Code"), BorderLayout.CENTER);
        JPanel export_panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        export_panel.add(export);
        object_code.add(export_panel, BorderLayout.SOUTH);

        JPanel file_wrapper = new JPanel(new GridLayout(1,2));
        file_wrapper.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

        file_wrapper.add(file_pane);
        file_wrapper.add(intermediate_pane);

        JPanel main_panel = new JPanel(new BorderLayout());
        main_panel.add(file_wrapper, BorderLayout.NORTH);
        main_panel.add(object_code, BorderLayout.CENTER);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(main_panel, BorderLayout.CENTER);
        if (!isSuccess) {
            wrapper.add(errors_pane, BorderLayout.EAST);
        }

        ImageIcon ico = new ImageIcon("assets/penguin.png");
        setIconImage(ico.getImage());
        
        add(wrapper); 
        setTitle("Object Code Generation Simulator");
        setResizable(false);
        pack(); 
        setLocationRelativeTo(null);
        setVisible(true); 
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    //app_helpers
    private JPanel initial_file_pane(Dimension size) {

        JPanel file_pane = new JPanel();

        try (BufferedReader reader = new BufferedReader(new FileReader(this.inFile))) {
            String line;
            JTextArea intitial_file = new JTextArea();
            intitial_file.setEditable(false);
            
            while ((line = reader.readLine()) != null) {
                intitial_file.append(line + "\n");
            }

            file_pane.add(makeSquare(intitial_file, size, "In File"));
            return file_pane;

        } catch (IOException e) {
            setVisible(false);
            JOptionPane.showMessageDialog(this, String.format("Error: '%s' cannot be found", this.inFile, JOptionPane.ERROR_MESSAGE));
            return null;
        }
    }

    private JPanel makeIntermediate(Dimension size) {
        JPanel pane = new JPanel();
        try (BufferedReader reader = new BufferedReader(new FileReader("temp-file-loc/intmed.txt"))) {
            String line;

            JTextArea intermediate_file = new JTextArea();
            intermediate_file.setEditable(false);
            
            while ((line = reader.readLine()) != null) {
                intermediate_file.append(line + "\n");
            }

            pane.add(makeSquare(intermediate_file, size, "Intermediate File"));
            
            return pane; 

        } catch (IOException e) {
            JTextArea intermediate_file = new JTextArea();
            intermediate_file.setEditable(false);
            pane.add(makeSquare(intermediate_file, size, "Intermediate File"));
            return pane;
        }
    }

    private JPanel makeErrorPane(){
        Dimension dim = new Dimension(275, 400);
        ArrayList<String> flags = PassOne.flags;

        JPanel error_pane = new JPanel();

        JTextArea errors = new JTextArea();
        errors.setEditable(false);

        for (String str: flags){
            errors.append(str + "\n");
        }

        error_pane.add(makeSquare(errors, dim, "Errors"));
        return error_pane; 
    }

    private void exportObjectCode(String objectCode) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Save Object Code");
        fileChooser.setSelectedFile(new File("object_code.obj"));
        fileChooser.setFileFilter(new FileNameExtensionFilter("Object files (*.obj)", "obj"));

        if (fileChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File selectedFile = fileChooser.getSelectedFile();
        if (!selectedFile.getName().toLowerCase().endsWith(".obj")) {
            selectedFile = new File(selectedFile.getParentFile(), selectedFile.getName() + ".obj");
        }

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(selectedFile))) {
            writer.write(objectCode.replace("^", ""));
        } catch (IOException e) {
            JOptionPane.showMessageDialog(
                this,
                "Unable to save object code: " + e.getMessage(),
                "Export Error",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    //jswing helpers
    private JScrollPane makeSquare(JTextArea space, Dimension size, String name) {
        JScrollPane scroll = new JScrollPane(space);
        scroll.setPreferredSize(size);
        scroll.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createTitledBorder(name),
            BorderFactory.createEmptyBorder(5,5,5,5))
        );
        return scroll;
    }

    public static void main(String[] args) {
        try {
            new Main(args[0]);
        } catch (IndexOutOfBoundsException e) {
            System.out.println("ERROR: file not passed through");
        }
    }
}
