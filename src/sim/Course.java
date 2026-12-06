package sim;

import java.util.List;

enum Course {
    STOP("Остановка в зоне", List.of(), List.of()),
    SLALOM("Маневрирование",
        List.of(new Point(450, 334), new Point(450, 234), new Point(450, 134)),
        List.of(new Point(392, 334), new Point(508, 234), new Point(392, 134)));

    static final int WIDTH = 900;
    static final int HEIGHT = 460;
    static final Bounds ROAD = new Bounds(220, 24, 680, 436);
    static final Bounds FINISH = new Bounds(409, 44, 491, 106);

    final String label;
    final List<Point> cones;
    final List<Point> gates;

    Course(String label, List<Point> cones, List<Point> gates) {
        this.label = label;
        this.cones = cones;
        this.gates = gates;
    }

    @Override
    public String toString() { return label; }

    record Point(int x, int y) {}

    record Bounds(int left, int top, int right, int bottom) {
        int width() { return right - left; }
        int height() { return bottom - top; }

        boolean contains(double x, double y, double margin) {
            return x >= left + margin && x <= right - margin
                && y >= top + margin && y <= bottom - margin;
        }
    }
}