package sim;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JComponent;

final class TrackPanel extends JComponent {
    private final DrivingModel model;

    TrackPanel(DrivingModel model) {
        this.model = model;
        getAccessibleContext().setAccessibleName("Учебный полигон с видом сверху");
    }

    @Override
    public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) accessibleContext = new AccessibleJComponent() {};
        return accessibleContext;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(0x294843));
            g.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
            double scale = Math.min(getWidth() / (double) Course.WIDTH,
                getHeight() / (double) Course.HEIGHT);
            g.translate((getWidth() - Course.WIDTH * scale) / 2,
                (getHeight() - Course.HEIGHT * scale) / 2);
            g.scale(scale, scale);
            drawCourse(g);
            drawCar(g);
        } finally {
            g.dispose();
        }
    }

    private void drawCourse(Graphics2D g) {
        Course course = model.course();
        DrivingModel.State state = model.state();
        box(g, Course.ROAD, 0x354148, 0xc9d6d2);
        box(g, Course.FINISH, 0x39715d, 0xb7eccf);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        g.setColor(new Color(0xeffff3));
        centered(g, "СТОП", (Course.FINISH.left() + Course.FINISH.right()) / 2,
            (Course.FINISH.top() + Course.FINISH.bottom()) / 2 - 3);
        for (Course.Point cone : course.cones) {
            circle(g, cone, DrivingModel.CONE_RADIUS, 0xf59a4c, 0x572d14);
        }
        for (int i = 0; i < course.gates.size(); i++) {
            Course.Point gate = course.gates.get(i);
            int color = i < state.gate() ? 0x6fe9ad : i == state.gate() ? 0xc8eefe : 0x879fa9;
            circle(g, gate, DrivingModel.GATE_RADIUS, 0x354148, color);
            centered(g, Integer.toString(i + 1), gate.x(), gate.y() + 5);
        }
    }

    private void drawCar(Graphics2D g) {
        DrivingModel.State s = model.state();
        g.translate(s.x(), s.y());
        g.rotate(s.heading());
        g.setColor(new Color(0x87d7f0));
        g.fillRoundRect(-8, -10, 16, 20, 3, 3);
        g.setColor(new Color(0x153641));
        g.fillRect(-6, -7, 12, 4);
    }

    private static void box(Graphics2D g, Course.Bounds box, int fill, int edge) {
        g.setColor(new Color(fill));
        g.fillRect(box.left(), box.top(), box.width(), box.height());
        g.setColor(new Color(edge));
        g.drawRect(box.left(), box.top(), box.width(), box.height());
    }

    private static void circle(Graphics2D g, Course.Point p, int radius, int fill, int edge) {
        g.setColor(new Color(fill));
        g.fillOval(p.x() - radius, p.y() - radius, radius * 2, radius * 2);
        g.setColor(new Color(edge));
        g.drawOval(p.x() - radius, p.y() - radius, radius * 2, radius * 2);
    }

    private static void centered(Graphics2D g, String text, int x, int y) {
        g.drawString(text, x - g.getFontMetrics().stringWidth(text) / 2, y);
    }
}