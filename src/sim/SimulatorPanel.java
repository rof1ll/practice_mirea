package sim;

import static java.awt.event.KeyEvent.*;
import static sim.DrivingModel.Status.*;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Executor;
import javax.swing.*;

final class SimulatorPanel extends JPanel {
    private static final Color BACKGROUND = new Color(0xe8eeed);
    private final DrivingModel model = new DrivingModel();
    private final RecordStore best;
    private final Executor storage;
    private final Set<Integer> pressed = new HashSet<>();
    private final JComboBox<Course> scenario = new JComboBox<>(Course.values());
    private final JButton start = new JButton("Начать заново");
    private final JButton pause = new JButton("Пауза");
    private final JLabel speed = new JLabel();
    private final JLabel time = new JLabel();
    private final JLabel gates = new JLabel();
    private final JLabel record = new JLabel();
    private final JLabel message = new JLabel();
    private final JLabel storageStatus = new JLabel();
    private final TrackPanel track = new TrackPanel(model);
    private final Timer timer = new Timer(16, event -> onFrame());
    private long previousNanos;
    private double accumulator;
    private boolean saveFailed;
    private boolean saving;
    private long attempt;

    SimulatorPanel(RecordStore best) { this(best, Runnable::run); }

    SimulatorPanel(RecordStore best, Executor storage) {
        super(new BorderLayout(0, 10));
        this.best = best;
        this.storage = storage;
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
        setBackground(BACKGROUND);

        var header = new JPanel(new GridLayout(0, 1, 0, 6));
        header.setOpaque(false);
        var title = new JLabel("Симулятор вождения");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 25f));
        header.add(title);
        var controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 0));
        controls.setOpaque(false);
        controls.add(new JLabel("Упражнение"));
        controls.add(scenario);
        controls.add(start);
        controls.add(pause);
        controls.add(storageStatus);
        header.add(controls);
        var metrics = new JPanel(new GridLayout(1, 4, 12, 0));
        metrics.setOpaque(false);
        for (JLabel label : new JLabel[] {speed, time, gates, record}) metrics.add(label);
        header.add(metrics);
        add(header, BorderLayout.NORTH);
        track.setFocusable(true);
        add(track, BorderLayout.CENTER);

        var footer = new JPanel(new GridLayout(0, 1, 0, 3));
        footer.setOpaque(false);
        message.setFont(message.getFont().deriveFont(Font.BOLD));
        footer.add(message);
        footer.add(new JLabel("W / ↑ — газ, S / ↓ — тормоз, A / ← и D / → — руль."));
        footer.add(new JLabel("P — пауза, R — новый заезд."));
        add(footer, BorderLayout.SOUTH);
        setPreferredSize(new Dimension(965, 640));

        scenario.addActionListener(event -> {
            model.select((Course) scenario.getSelectedItem());
            newAttempt();
            resetClock();
            refresh();
        });
        start.addActionListener(event -> begin());
        pause.addActionListener(event -> togglePause());
        for (int key : new int[]{VK_W, VK_A, VK_S, VK_D, VK_UP, VK_LEFT, VK_DOWN, VK_RIGHT}) {
            bind(key, false, "press:" + key, () -> {
                if (model.state().status() == RUNNING) pressed.add(key);
            });
            bind(key, true, "release:" + key, () -> pressed.remove(key));
        }
        bind(VK_P, true, "pause", this::togglePause);
        bind(VK_R, true, "restart", this::begin);
        refresh();
    }

    private void bind(int key, boolean released, String action, Runnable command) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(key, 0, released), action);
        getActionMap().put(action, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent event) { command.run(); }
        });
    }

    void selectCourse(Course course) { scenario.setSelectedItem(course); }
    DrivingModel.State state() { return model.state(); }

    void startAnimation() {
        previousNanos = System.nanoTime();
        timer.start();
    }

    void stopAnimation() { timer.stop(); }

    void pauseOnFocusLoss() {
        if (model.state().status() == RUNNING) togglePause();
    }

    private void begin() {
        model.start();
        newAttempt();
        resetClock();
        refresh();
        track.requestFocusInWindow();
    }

    private void togglePause() {
        model.togglePause();
        resetClock();
        refresh();
        if (model.state().status() == RUNNING) track.requestFocusInWindow();
    }

    private void newAttempt() {
        attempt++;
        saving = false;
        saveFailed = false;
    }

    private void resetClock() {
        pressed.clear();
        accumulator = 0;
        previousNanos = System.nanoTime();
    }

    private void onFrame() {
        long now = System.nanoTime();
        advanceTime((now - previousNanos) / 1e9);
        previousNanos = now;
    }

    void advanceTime(double elapsed) {
        if (model.state().status() != RUNNING) return;
        accumulator += Math.clamp(elapsed, 0, 0.1);
        DrivingModel.Input input = new DrivingModel.Input(
            held(VK_W, VK_UP), held(VK_S, VK_DOWN),
            (held(VK_D, VK_RIGHT) ? 1 : 0) - (held(VK_A, VK_LEFT) ? 1 : 0));
        while (accumulator + 1e-10 >= DrivingModel.STEP && model.state().status() == RUNNING) {
            model.tick(input);
            accumulator -= DrivingModel.STEP;
        }
        if (model.state().status() == DONE) {
            saveResult(model.course(), model.state().seconds(), attempt);
        }
        refresh();
    }

    private void saveResult(Course course, double seconds, long finished) {
        saving = true;
        storage.execute(() -> {
            boolean stored = best.remember(course, seconds);
            Runnable update = () -> {
                if (attempt == finished) {
                    saving = false;
                    saveFailed = !stored;
                }
                refresh();
            };
            if (SwingUtilities.isEventDispatchThread()) update.run();
            else SwingUtilities.invokeLater(update);
        });
    }

    private boolean held(int a, int b) { return pressed.contains(a) || pressed.contains(b); }

    private void refresh() {
        DrivingModel.State s = model.state();
        int total = model.course().gates.size();
        double quickest = best.time(model.course());
        speed.setText(String.format(Locale.ROOT, "Скорость %.1f км/ч", s.speed() * 3.6));
        time.setText(String.format(Locale.ROOT, "Время %.1f с", s.seconds()));
        gates.setText("Ворота " + s.gate() + "/" + total);
        record.setText(Double.isFinite(quickest)
            ? String.format(Locale.ROOT, "Лучшее время %.1f с", quickest) : "Лучшее время —");
        String status = s.status() == RUNNING && s.gate() < total
            ? "Пройдите контрольные ворота по порядку." : s.status().message;
        if (s.status() == DONE && saving) status += " Сохранение результата…";
        if (s.status() == DONE && saveFailed) status += " Результат доступен в памяти.";
        message.setText(status);
        storageStatus.setText(best.label());
        scenario.setEnabled(s.status() != RUNNING && s.status() != PAUSED);
        pause.setEnabled(s.status() == RUNNING || s.status() == PAUSED);
        pause.setText(s.status() == PAUSED ? "Продолжить" : "Пауза");
        track.repaint();
    }
}