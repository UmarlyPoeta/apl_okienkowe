import javax.swing.*;
import java.awt.*;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Laptop Store Manager");
            frame.setSize(800, 500);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

            JPanel panel = new JPanel();
            panel.setLayout(new FlowLayout());

            JLabel title = new JLabel();
            JButton button = new JButton();

            frame.add(title);
            frame.add(button);

            frame.add(panel);

            frame.setLocationRelativeTo(null);
            frame.setVisible(true);

        });
    }
}
