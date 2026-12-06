package sim;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

final class PostgresBestTimes implements RecordStore {
    private static final String SELECT = "SELECT exercise, best_seconds FROM public.best_times";
    private static final String UPSERT = """
        INSERT INTO public.best_times AS previous (exercise, best_seconds)
        VALUES (?, ?)
        ON CONFLICT (exercise) DO UPDATE SET best_seconds =
            LEAST(previous.best_seconds, EXCLUDED.best_seconds)
        RETURNING best_seconds
        """;

    private final String url;
    private final Properties config;
    private final ConcurrentHashMap<Course, Double> times = new ConcurrentHashMap<>();
    private final EnumMap<Course, Double> pending = new EnumMap<>(Course.class);
    private volatile boolean available;

    PostgresBestTimes(String url, String user, String password) {
        this.url = url;
        config = new Properties();
        config.setProperty("user", user);
        config.setProperty("password", password);
        config.setProperty("connectTimeout", "3");
        config.setProperty("socketTimeout", "5");
        load();
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(url, config);
    }

    private void load() {
        var loaded = new EnumMap<Course, Double>(Course.class);
        try (var connection = connect(); var statement = connection.prepareStatement(SELECT)) {
            statement.setQueryTimeout(3);
            try (var rows = statement.executeQuery()) {
                while (rows.next()) {
                    loaded.put(Course.valueOf(rows.getString(1)), rows.getDouble(2));
                }
            }
            times.putAll(loaded);
            available = true;
        } catch (SQLException ex) {
            available = false;
        }
    }

    @Override
    public double time(Course course) {
        return times.getOrDefault(course, Double.POSITIVE_INFINITY);
    }

    @Override
    public String label() {
        return available ? "PostgreSQL" : "PostgreSQL недоступен";
    }

    @Override
    public synchronized boolean remember(Course course, double seconds) {
        if (!RecordStore.valid(seconds)) return false;
        times.merge(course, seconds, Math::min);
        pending.merge(course, seconds, Math::min);

        var stored = new EnumMap<Course, Double>(Course.class);
        try (var connection = connect()) {
            connection.setAutoCommit(false);
            try (var statement = connection.prepareStatement(UPSERT)) {
                statement.setQueryTimeout(3);
                for (var entry : pending.entrySet()) {
                    stored.put(entry.getKey(), upsert(statement, entry.getKey(), entry.getValue()));
                }
            }
            connection.commit();
            times.putAll(stored);
            pending.clear();
            available = true;
            return true;
        } catch (SQLException ex) {
            // Closing the connection rolls back an unfinished transaction.
            available = false;
            return false;
        }
    }

    private static double upsert(PreparedStatement statement, Course course, double seconds)
            throws SQLException {
        statement.setString(1, course.name());
        statement.setDouble(2, seconds);
        try (var row = statement.executeQuery()) {
            if (!row.next()) throw new SQLException("No record returned by upsert");
            return row.getDouble(1);
        }
    }
}