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
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.table.DefaultTableModel;
import javax.swing.JFileChooser;
import javax.swing.ImageIcon;
import javax.swing.JTable;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JComponent;
import javax.swing.JTextArea;
import javax.swing.JButton;
import javax.swing.filechooser.FileNameExtensionFilter;

public class Main extends JFrame {
    String inFile;
    PassOne passOne;
    private JTable intermediateTable;
    
    Main(String inFile) {
        this.inFile = inFile;

        passOne = new PassOne(inFile);

        boolean isSuccess = passOne.run();
        
        //frame params
        JTextArea machine_code = new JTextArea();
        machine_code.setEditable(false);

        JButton export = new JButton("Export Object Code");
        export.addActionListener(e -> exportObjectCode(machine_code.getText()));
        JButton exportIntermediate = new JButton("Export Intermediate File");
        exportIntermediate.addActionListener(e -> exportIntermediateFile());

        PassTwo passTwo = null;
        //run pass two if pass one is successful
        if (isSuccess) {
            PassTwo.flags.clear();
            passTwo = new PassTwo("temp-file-loc/intmed.txt");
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
        
        JPanel intermediate_pane = makeIntermediate(file_size, passTwo);

        JPanel errors_pane = makeErrorPane();

        JPanel object_code = new JPanel(new BorderLayout());
        object_code.add(makeSquare(machine_code, new Dimension(375 * 2, 200), "Object Code"), BorderLayout.CENTER);
        JPanel export_panel = new JPanel(new FlowLayout(FlowLayout.CENTER));
        export_panel.add(export);
        export_panel.add(exportIntermediate);
        object_code.add(export_panel, BorderLayout.SOUTH);

        JPanel file_wrapper = new JPanel(new GridLayout(1,2));
        file_wrapper.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

        file_wrapper.add(file_pane);
        file_wrapper.add(intermediate_pane);

        JPanel main_panel = new JPanel(new GridLayout(2, 1));
        main_panel.add(file_wrapper);
        main_panel.add(object_code);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(main_panel, BorderLayout.CENTER);
        if (!isSuccess) {
            wrapper.add(errors_pane, BorderLayout.EAST);
        }

        ImageIcon ico = new ImageIcon("assets/penguin.png");
        setIconImage(ico.getImage());
        
        add(wrapper); 
        setTitle("Object Code Generation Simulator");
        setResizable(true);
        pack(); 
        setLocationRelativeTo(null);
        setVisible(true); 
        setDefaultCloseOperation(EXIT_ON_CLOSE);
    }

    //app_helpers
    private JPanel initial_file_pane(Dimension size) {

        JPanel file_pane = new JPanel(new BorderLayout());

        try (BufferedReader reader = new BufferedReader(new FileReader(this.inFile))) {
            String line;
            JTextArea intitial_file = new JTextArea();
            intitial_file.setEditable(false);
            
            while ((line = reader.readLine()) != null) {
                intitial_file.append(line + "\n");
            }

            file_pane.add(makeSquare(intitial_file, size, "In File"), BorderLayout.CENTER);
            return file_pane;

        } catch (IOException e) {
            setVisible(false);
            JOptionPane.showMessageDialog(this, String.format("Error: '%s' cannot be found", this.inFile, JOptionPane.ERROR_MESSAGE));
            return null;
        }
    }

    private JPanel makeIntermediate(Dimension size, PassTwo passTwo) {
        JPanel pane = new JPanel(new BorderLayout());
        DefaultTableModel model = new DefaultTableModel(
            new Object[] {"Location", "Label", "Instruction", "Operand", "Comment", "Object Code"}, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        if (passTwo != null && !passTwo.listingEntries.isEmpty()) {
            for (PassTwo.ListingEntry entry : passTwo.listingEntries) {
                model.addRow(new Object[] {
                    entry.location(), entry.label(), entry.instruction(),
                    entry.operand(), entry.comment(), entry.objectCode()
                });
            }
        } else {
            try (BufferedReader reader = new BufferedReader(new FileReader("temp-file-loc/intmed.txt"))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] fields = line.split("\t", -1);
                    model.addRow(new Object[] {
                        fieldAt(fields, 0), fieldAt(fields, 1), fieldAt(fields, 2),
                        fieldAt(fields, 3), fieldAt(fields, 4), ""
                    });
                }
            } catch (IOException e) {
                JOptionPane.showMessageDialog(
                    this,
                    "Unable to read intermediate file: " + e.getMessage(),
                    "Intermediate File Error",
                    JOptionPane.ERROR_MESSAGE
                );
            }
        }

        intermediateTable = new JTable(model);
        intermediateTable.setFillsViewportHeight(true);
        pane.add(makeSquare(intermediateTable, size, "Intermediate File"), BorderLayout.CENTER);
        return pane;
    }

    private String fieldAt(String[] fields, int index) {
        return index < fields.length ? fields[index] : "";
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

    private void exportIntermediateFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Save Intermediate File");
        fileChooser.setSelectedFile(new File("intermediate_file.txt"));
        fileChooser.setFileFilter(new FileNameExtensionFilter("Text files (*.txt)", "txt"));

        if (fileChooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File selectedFile = fileChooser.getSelectedFile();
        if (!selectedFile.getName().toLowerCase(Locale.ROOT).endsWith(".txt")) {
            selectedFile = new File(selectedFile.getParentFile(), selectedFile.getName() + ".txt");
        }

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(selectedFile))) {
            var model = intermediateTable.getModel();
            for (int column = 0; column < model.getColumnCount(); column++) {
                if (column > 0) writer.write('\t');
                writer.write(model.getColumnName(column));
            }
            writer.newLine();

            for (int row = 0; row < model.getRowCount(); row++) {
                for (int column = 0; column < model.getColumnCount(); column++) {
                    if (column > 0) writer.write('\t');
                    Object value = model.getValueAt(row, column);
                    if (value != null) writer.write(value.toString());
                }
                writer.newLine();
            }
        } catch (IOException e) {
            JOptionPane.showMessageDialog(
                this,
                "Unable to save intermediate file: " + e.getMessage(),
                "Export Error",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    //jswing helpers
    private JScrollPane makeSquare(JComponent content, Dimension size, String name) {
        JScrollPane scroll = new JScrollPane(content);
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
