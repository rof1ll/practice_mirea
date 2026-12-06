package sim;

import static java.awt.event.KeyEvent.*;
import static sim.DrivingModel.*;
import static sim.DrivingModel.Status.*;

import java.awt.Container;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

public final class Checks {
    private static final Input IDLE = new Input(false, false, 0);
    private static final Input GAS = new Input(true, false, 0);
    private static int passed;

    public static void main(String[] args) throws Exception {
        Path data = Files.createTempDirectory("driving-sim-checks-");
        physics();
        SwingUtilities.invokeAndWait(() -> {
            try {
                desktop(data, args.length > 0 ? Path.of(args[0]) : null);
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        });
        System.out.printf("PASS: %d checks (%s, Java %s)%n", passed,
            System.getProperty("os.name"), Runtime.version());
    }

    private static void physics() {
        var start = run(450, 397, 0, 0, 0, 0, 0);
        State s = repeat(start, GAS, Course.STOP, 240);
        check("T01", near(s.speed(), 6), "Two seconds of acceleration: 6 m/s");
        s = repeat(run(450, 397, 0, 6, 0, 0, 0),
            new Input(true, true, 0), Course.STOP, 120);
        check("T02", s.speed() == 0, "Brake has priority: 0 m/s");
        s = step(run(450, 397, 0, 3, 0, 0, 0),
            new Input(false, false, 1), Course.STOP);
        check("T03", s.x() > 450 && s.heading() > 0, "Right steering changes heading and x");
        s = step(run(666.9, 397, Math.PI / 2, 8, 0, 0, 0), IDLE, Course.STOP);
        check("T04", s.status() == OUTSIDE && s.x() == 666.9, "Boundary preserves last position");
        s = step(run(450, 355.1, 0, 8, 0, 0, 0), IDLE, Course.SLALOM);
        check("T05", s.status() == COLLISION && s.y() == 355.1, "Cone contact ends the attempt");
        s = step(run(508, 234, 0, 0, 0, 0, 0), IDLE, Course.SLALOM);
        int skipped = s.gate();
        for (var target : Course.SLALOM.gates) {
            s = step(run(target.x(), target.y(), 0, 0, s.steps(), s.gate(), 0),
                IDLE, Course.SLALOM);
        }
        check("T06", skipped == 0 && s.gate() == 3, "The gates only count in sequence");
        s = repeat(run(450, 75, 0, 0, 0, 0, 0), IDLE, Course.STOP, 119);
        check("T07", s.status() == RUNNING && step(s, IDLE, Course.STOP).status() == DONE,
            "The 120th stopped step completes the exercise");
        s = step(run(450, 397, 0, 0, 10799, 0, 0), IDLE, Course.STOP);
        check("T08", s.status() == TIMEOUT && near(s.seconds(), 90), "90 seconds limit");
        s = repeat(run(450, 75, 0, 0, 0, 0, 0), IDLE, Course.SLALOM, 120);
        check("T09", s.stopped() == 0 && s.status() == RUNNING, "Missing gates prevent finish");

        s = slalom(start);
        check("T10", s.status() == DONE && s.gate() == 3,
            String.format(java.util.Locale.ROOT, "Slalom finishes with 3/3 in %.3f s", s.seconds()));
    }

    private static void desktop(Path data, Path screenshot) throws Exception {
        var panel = new SimulatorPanel(new BestTimes(data.resolve("desktop.properties")));
        State at30 = simulateFrames(panel, 30);
        State at60 = simulateFrames(panel, 60);
        check("T11", at30.equals(at60), "Identical state at 30 and 60 update calls per second");
        int before = panel.state().steps();
        panel.pauseOnFocusLoss();
        panel.advanceTime(0.1);
        boolean preserved = panel.state().status() == PAUSED && panel.state().steps() == before;
        action(panel, "pause");
        panel.advanceTime(0.1);
        check("T12", preserved && panel.state().steps() > before
            && panel.state().speed() < at60.speed(), "Focus loss pauses; input is reset on resume");

        action(panel, "restart");
        action(panel, "press:" + VK_UP);
        for (int i = 0; i < 288; i++) panel.advanceTime(1.0 / 60);
        action(panel, "release:" + VK_UP);
        action(panel, "press:" + VK_DOWN);
        for (int i = 0; i < 140; i++) panel.advanceTime(1.0 / 60);
        action(panel, "release:" + VK_DOWN);
        double result = panel.state().seconds();
        check("T13", panel.state().status() == DONE && panel.state().y() < 93,
            String.format(java.util.Locale.ROOT, "Stop via Swing actions in %.3f s", result));
        check("T14", near(new BestTimes(data.resolve("desktop.properties")).time(Course.STOP), result),
            "The successful time is restored after reopening the file");

        Path shared = data.resolve("shared.properties");
        var first = new BestTimes(shared);
        var second = new BestTimes(shared);
        boolean saved = first.remember(Course.STOP, 7) && second.remember(Course.SLALOM, 15)
            && second.remember(Course.STOP, 8);
        var reopened = new BestTimes(shared);
        check("T15", saved && reopened.time(Course.STOP) == 7 && reopened.time(Course.SLALOM) == 15,
            "Independent sessions preserve the fastest time per course");
        Files.writeString(shared, "STOP=NaN\nSLALOM=15\n");
        reopened = new BestTimes(shared);
        check("T16", !Double.isFinite(reopened.time(Course.STOP)) && reopened.time(Course.SLALOM) == 15,
            "Invalid record is ignored without discarding the other record");
        var unavailable = new BestTimes(shared.resolve("new.properties"));
        check("T17", !unavailable.remember(Course.STOP, 6) && unavailable.time(Course.STOP) == 6,
            "Failed file write keeps record in memory");

        panel.selectCourse(Course.SLALOM);
        action(panel, "restart");
        var image = render(panel);
        int markers = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) & 0xFFFFFF) == 0xf59a4c) markers++;
            }
        }
        check("T18", panel.state().status() == RUNNING && markers > 100,
            "Swing renders the course and slalom cones into an image");
        if (screenshot != null) ImageIO.write(image, "png", screenshot.toFile());
    }

    private static State simulateFrames(SimulatorPanel panel, int frames) {
        action(panel, "restart");
        action(panel, "press:" + VK_W);
        for (int i = 0; i < frames; i++) panel.advanceTime(1.0 / frames);
        return panel.state();
    }

    static void action(SimulatorPanel panel, String command) {
        panel.getActionMap().get(command).actionPerformed(
            new ActionEvent(panel, ActionEvent.ACTION_PERFORMED, command));
    }


    static BufferedImage render(SimulatorPanel panel) {
        panel.setSize(panel.getPreferredSize());
        layout(panel);
        var image = new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        panel.printAll(g);
        g.dispose();
        return image;
    }

    private static void layout(Container tree) {
        tree.doLayout();
        for (var child : tree.getComponents()) if (child instanceof Container c) layout(c);
    }

    private static State run(double x, double y, double heading, double speed,
                             int steps, int gate, int stopped) {
        return new State(x, y, heading, speed, steps, gate, stopped, RUNNING);
    }

    private static State repeat(State s, Input input, Course course, int count) {
        for (int i = 0; i < count; i++) s = step(s, input, course);
        return s;
    }

    private static State slalom(State state) {
        var waypoints = new java.util.ArrayList<>(Course.SLALOM.gates);
        waypoints.add(new Course.Point(450, 76));
        int next = 0;
        while (state.status() == RUNNING) {
            var goal = waypoints.get(next);
            double distance = Math.hypot(goal.x() - state.x(), goal.y() - state.y());
            boolean finish = next == waypoints.size() - 1;
            if (!finish && distance <= 15) next++;
            double desired = Math.atan2(goal.x() - state.x(), state.y() - goal.y());
            double error = desired - state.heading();
            error = Math.atan2(Math.sin(error), Math.cos(error));
            double targetSpeed = finish && distance < 10 ? 0 : finish && distance < 40 ? 2 : 4;
            double turn = finish && distance < 10 ? 0 : Math.clamp(error * 8, -1, 1);
            state = step(state, new Input(state.speed() < targetSpeed,
                state.speed() > targetSpeed + 0.1, turn), Course.SLALOM);
        }
        return state;
    }

    private static boolean near(double a, double b) { return Math.abs(a - b) < 1e-8; }

    private static void check(String id, boolean success, String detail) {
        if (!success) throw new AssertionError(id + " " + detail);
        System.out.println(id + " " + detail);
        passed++;
    }
}