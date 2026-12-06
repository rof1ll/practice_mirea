package sim;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.EnumMap;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

final class BestTimes implements RecordStore {
    private final Path file;
    private final ConcurrentHashMap<Course, Double> times;

    BestTimes(Path file) {
        this.file = file.toAbsolutePath();
        times = new ConcurrentHashMap<>(read(this.file));
    }

    @Override
    public double time(Course course) {
        return times.getOrDefault(course, Double.POSITIVE_INFINITY);
    }

    @Override
    public String label() { return "Локальный файл"; }

    @Override
    public synchronized boolean remember(Course course, double seconds) {
        if (!RecordStore.valid(seconds)) return false;
        times.merge(course, seconds, Math::min);
        try {
            Files.createDirectories(file.getParent());
            Path lock = file.resolveSibling(file.getFileName() + ".lock");
            try (var channel = FileChannel.open(lock, StandardOpenOption.CREATE,
                     StandardOpenOption.WRITE);
                 var held = channel.lock()) {
                var latest = read(file);
                times.forEach((key, value) -> latest.merge(key, value, Math::min));
                write(latest);
                times.putAll(latest);
            }
            return true;
        } catch (IOException | SecurityException | java.nio.channels.OverlappingFileLockException ex) {
            return false;
        }
    }

    private static EnumMap<Course, Double> read(Path file) {
        var parsed = new EnumMap<Course, Double>(Course.class);
        var properties = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            properties.load(reader);
        } catch (IOException | IllegalArgumentException | SecurityException ex) {
            return parsed;
        }
        for (Course course : Course.values()) {
            try {
                double value = Double.parseDouble(properties.getProperty(course.name(), "NaN"));
                if (RecordStore.valid(value)) parsed.put(course, value);
            } catch (NumberFormatException ignored) {
                // A malformed value in one exercise does not hide other results.
            }
        }
        return parsed;
    }

    private void write(EnumMap<Course, Double> latest) throws IOException {
        var properties = new Properties();
        latest.forEach((key, value) -> properties.setProperty(key.name(), value.toString()));
        Path temporary = Files.createTempFile(file.getParent(), "best-", ".tmp");
        try {
            try (var writer = Files.newBufferedWriter(temporary)) {
                properties.store(writer, "Driving simulator best times, seconds");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

}