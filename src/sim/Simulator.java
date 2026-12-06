package sim;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public final class Simulator {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Path data = Path.of(System.getProperty("user.home"),
                ".driving-simulator", "best.properties");
            var panel = new SimulatorPanel(new BestTimes(data));
            var frame = new JFrame("Симулятор вождения");
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setContentPane(panel);
            frame.addWindowFocusListener(new WindowAdapter() {
                @Override
                public void windowLostFocus(WindowEvent event) {
                    panel.pauseOnFocusLoss();
                }
            });
            frame.pack();
            frame.setMinimumSize(new java.awt.Dimension(660, 480));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            panel.startAnimation();
        });
    }
}