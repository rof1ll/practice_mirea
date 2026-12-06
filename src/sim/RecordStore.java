package sim;

interface RecordStore {
    double time(Course course);
    boolean remember(Course course, double seconds);
    String label();

    static boolean valid(double seconds) {
        return Double.isFinite(seconds) && seconds > 0 && seconds <= DrivingModel.MAX_SECONDS;
    }
}