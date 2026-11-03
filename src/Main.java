import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.io.BufferedReader;

import java.io.FileReader;
import java.io.IOException;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

public class Main extends JFrame {
    String inFile;

    Main(String inFile) {
        this.inFile = inFile;

        //frame params
        JTextArea intermediate = new JTextArea();
        intermediate.setEditable(false);

        JTextArea machine_code = new JTextArea();
        machine_code.setEditable(false);

        JTextArea errors = new JTextArea();
        errors.setEditable(false);

        Dimension file_size = new Dimension(375,200); 

        JPanel file_pane = initial_file_pane(file_size);
        
        JPanel intermediate_pane = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        intermediate_pane.add(makeSquare(intermediate, file_size, "Intermediate File"));

        JPanel object_code = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        object_code.add(makeSquare(machine_code, new Dimension(375 * 2, 200), "Object Code"));

        JPanel errors_pane = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        errors_pane.add(makeSquare(errors, new Dimension(175, 400), "Errors"));
        

        JPanel file_wrapper = new JPanel(new GridLayout(1,2));
        file_wrapper.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));

        file_wrapper.add(file_pane);
        file_wrapper.add(intermediate_pane);

        JPanel main_panel = new JPanel(new BorderLayout()); 
        main_panel.add(file_wrapper, BorderLayout.WEST);
        main_panel.add(object_code, BorderLayout.SOUTH);
        main_panel.add(errors_pane, BorderLayout.EAST);
        
        JPanel error_panel = new JPanel(); 
        error_panel.add(errors_pane);

        JPanel wrapper = new JPanel(); 
        wrapper.add(main_panel);
        wrapper.add(error_panel, BorderLayout.EAST); 
        error_panel.setVisible(false);

        add(wrapper); 
        setTitle("Object Code Generation");
        setResizable(false);
        pack(); 
        setLocationRelativeTo(null);
        setVisible(true); 
    }

    //app_helpers
    public JPanel initial_file_pane(Dimension size) {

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
        try{
            new Main(args[0]); 
        } catch (IndexOutOfBoundsException e){
            System.out.println("ERROR: file not passed through");
        }
    }
}
