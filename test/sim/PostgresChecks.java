package sim;

import static java.awt.event.KeyEvent.VK_DOWN;
import static java.awt.event.KeyEvent.VK_UP;

import java.net.ServerSocket;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.concurrent.Executors;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

public final class PostgresChecks {
    public static void main(String[] args) throws Exception {
        if (System.getenv("SIM_DB_URL") == null || args.length == 0) {
            throw new IllegalArgumentException("Expected SIM_DB_URL and an isolated test database");
        }
        var records = Simulator.openRecords();
        if (args[0].equals("after-restart")) {
            check("P08", records.time(Course.STOP) == 5 && records.time(Course.SLALOM) == 15,
                "Records survive removal and recreation of the database container");
            return;
        }
        if (!args[0].equals("initial")) throw new IllegalArgumentException("Unknown test mode");

        check("P01", records.label().equals("PostgreSQL")
            && !Double.isFinite(records.time(Course.STOP))
            && !Double.isFinite(records.time(Course.SLALOM)), "Connected to the empty test database");

        SwingUtilities.invokeAndWait(() -> {
            var panel = new SimulatorPanel(records);
            Checks.action(panel, "restart");
            Checks.action(panel, "press:" + VK_UP);
            for (int i = 0; i < 288; i++) panel.advanceTime(1.0 / 60);
            Checks.action(panel, "release:" + VK_UP);
            Checks.action(panel, "press:" + VK_DOWN);
            for (int i = 0; i < 140; i++) panel.advanceTime(1.0 / 60);
            double result = panel.state().seconds();
            check("P02", panel.state().status() == DrivingModel.Status.DONE
                && records.time(Course.STOP) == result, "The Swing finish saves a record in PostgreSQL");
        });

        double saved = records.time(Course.STOP);
        var another = Simulator.openRecords();
        check("P03", another.remember(Course.STOP, 12) && another.time(Course.STOP) == saved,
            "A slower attempt does not replace the record");

        try (var workers = Executors.newFixedThreadPool(2)) {
            var first = workers.submit(() -> records.remember(Course.STOP, 5));
            var second = workers.submit(() -> another.remember(Course.STOP, 6));
            check("P04", first.get() && second.get()
                && Simulator.openRecords().time(Course.STOP) == 5,
                "Concurrent writes retain the fastest time");
        }
        check("P05", records.remember(Course.SLALOM, 15)
            && Simulator.openRecords().time(Course.SLALOM) == 15,
            "The two courses have distinct records");

        check("P06", !records.remember(Course.STOP, -1) && sqlRejected(
                "INSERT INTO public.best_times VALUES ('INVALID', 1)", "23514"),
            "Application validation and database constraints reject invalid input");
        check("P07", sqlRejected("DELETE FROM public.best_times WHERE FALSE", "42501"),
            "Application user cannot delete database records");

        try (var reserved = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            var offline = new PostgresBestTimes(
                "jdbc:postgresql://127.0.0.1:" + reserved.getLocalPort() + "/simulator",
                "simulator_app", "");
            check("P09", !offline.remember(Course.STOP, 8)
                && offline.time(Course.STOP) == 8 && offline.label().contains("недоступен"),
                "If PostgreSQL is unavailable, the current result stays in memory");
        }

        if (args.length > 1) {
            SwingUtilities.invokeAndWait(() -> {
                var panel = new SimulatorPanel(records);
                panel.selectCourse(Course.SLALOM);
                Checks.action(panel, "restart");
                try {
                    ImageIO.write(Checks.render(panel), "png", Path.of(args[1]).toFile());
                } catch (java.io.IOException ex) {
                    throw new java.io.UncheckedIOException(ex);
                }
            });
        }
    }

    private static boolean sqlRejected(String sql, String expected) throws SQLException {
        String url = System.getenv("SIM_DB_URL");
        String user = System.getenv().getOrDefault("SIM_DB_USER", "simulator_app");
        String password = System.getenv("SIM_DB_PASSWORD");
        try (var connection = DriverManager.getConnection(url, user, password);
             var statement = connection.createStatement()) {
            statement.executeUpdate(sql);
            return false;
        } catch (SQLException ex) {
            if (expected.equals(ex.getSQLState())) return true;
            throw ex;
        }
    }

    private static void check(String id, boolean success, String detail) {
        if (!success) throw new AssertionError(id + " " + detail);
        System.out.println(id + " " + detail);
    }
}