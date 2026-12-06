package sim;

final class DrivingModel {
    static final int STEPS_PER_SECOND = 120;
    static final double STEP = 1.0 / STEPS_PER_SECOND;
    static final int MAX_SECONDS = 90;
    static final int CAR_RADIUS = 13;
    static final int CONE_RADIUS = 8;
    static final int GATE_RADIUS = 22;
    static final double MAX_SPEED = 8;
    static final double SCALE = 10;

    enum Status {
        READY("Выберите упражнение и начните заезд."),
        RUNNING("Остановитесь в зелёной зоне на одну секунду."),
        PAUSED("Заезд приостановлен."),
        COLLISION("Задет конус. Начните новый заезд."),
        OUTSIDE("Выезд за границу. Начните новый заезд."),
        TIMEOUT("Время вышло. Начните новый заезд."),
        DONE("Упражнение выполнено.");

        final String message;
        Status(String message) { this.message = message; }
    }

    record Input(boolean gas, boolean brake, double turn) {}
    record State(double x, double y, double heading, double speed,
                 int steps, int gate, int stopped, Status status) {
        double seconds() { return steps * STEP; }
    }

    private Course course = Course.STOP;
    private State state = initial(Status.READY);

    Course course() { return course; }
    State state() { return state; }

    private static State initial(Status status) {
        return new State(450, 397, 0, 0, 0, 0, 0, status);
    }

    void select(Course course) {
        this.course = course;
        state = initial(Status.READY);
    }

    void start() { state = initial(Status.RUNNING); }

    void togglePause() {
        if (state.status() == Status.RUNNING) updateStatus(Status.PAUSED);
        else if (state.status() == Status.PAUSED) updateStatus(Status.RUNNING);
    }

    private void updateStatus(Status status) {
        State s = state;
        state = new State(s.x(), s.y(), s.heading(), s.speed(),
            s.steps(), s.gate(), s.stopped(), status);
    }

    void tick(Input input) { state = step(state, input, course); }

    static State step(State s, Input input, Course course) {
        if (s.status() != Status.RUNNING) return s;
        int steps = s.steps() + 1;
        double acceleration = input.brake() ? -7 : input.gas() ? 3 : -1;
        double speed = Math.clamp(s.speed() + acceleration * STEP, 0, MAX_SPEED);
        double heading = s.heading() + input.turn() * speed * STEP / 3;
        double x = s.x() + Math.sin(heading) * speed * SCALE * STEP;
        double y = s.y() - Math.cos(heading) * speed * SCALE * STEP;

        Status collision = positionStatus(x, y, course);
        if (collision != Status.RUNNING) {
            return new State(s.x(), s.y(), s.heading(), 0, steps,
                s.gate(), 0, collision);
        }

        int gate = passedGates(course, s.gate(), x, y);
        boolean inFinish = gate == course.gates.size()
            && Course.FINISH.contains(x, y, CAR_RADIUS) && speed <= 0.3;
        int stopped = inFinish ? s.stopped() + 1 : 0;
        Status result = Status.RUNNING;
        if (stopped >= STEPS_PER_SECOND) result = Status.DONE;
        else if (steps >= MAX_SECONDS * STEPS_PER_SECOND) result = Status.TIMEOUT;
        return new State(x, y, heading, result == Status.RUNNING ? speed : 0,
            steps, gate, stopped, result);
    }

    private static Status positionStatus(double x, double y, Course course) {
        if (!Course.ROAD.contains(x, y, CAR_RADIUS)) return Status.OUTSIDE;
        for (Course.Point cone : course.cones) {
            if (Math.hypot(x - cone.x(), y - cone.y()) <= CAR_RADIUS + CONE_RADIUS) {
                return Status.COLLISION;
            }
        }
        return Status.RUNNING;
    }

    private static int passedGates(Course course, int gate, double x, double y) {
        if (gate < course.gates.size()) {
            Course.Point target = course.gates.get(gate);
            if (Math.hypot(x - target.x(), y - target.y()) <= GATE_RADIUS) {
                return gate + 1;
            }
        }
        return gate;
    }
}