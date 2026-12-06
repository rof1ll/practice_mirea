package sim;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.nio.file.Path;
import java.util.concurrent.Executors;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public final class Simulator {
    public static void main(String[] args) {

        RecordStore records = openRecords();
        var storage = Executors.newSingleThreadExecutor();
        SwingUtilities.invokeLater(() -> {
            var panel = new SimulatorPanel(records, storage);
            var frame = new JFrame("Симулятор вождения");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent event) {
                    panel.stopAnimation();
                    storage.shutdown();
                }
            });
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

    static RecordStore openRecords() {
        String url = System.getenv("SIM_DB_URL");
        if (url != null && !url.isBlank()) {
            String user = System.getenv().getOrDefault("SIM_DB_USER", "simulator_app");
            String password = System.getenv().getOrDefault("SIM_DB_PASSWORD", "");
            return new PostgresBestTimes(url, user, password);
        }
        Path data = Path.of(System.getProperty("user.home"),
            ".driving-simulator", "best.properties");
        return new BestTimes(data);
    }
}