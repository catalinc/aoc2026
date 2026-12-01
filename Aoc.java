import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Small helper library for reading Advent of Code inputs from input/dayN.txt. */
public final class Aoc {
    private Aoc() {}

    /** Path of the input for the given day (1-based): input/dayN.txt. */
    public static Path inputPath(int day) {
        return Path.of("input", "day" + day + ".txt");
    }

    /** Raw input text. If args has a first element, it is used as the input path instead (handy for examples). */
    public static String text(int day, String... args) {
        Path p = args.length > 0 ? Path.of(args[0]) : inputPath(day);
        try {
            return Files.readString(p);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read input " + p.toAbsolutePath(), e);
        }
    }

    /** Non-blank, trimmed lines of the input. */
    public static List<String> lines(int day, String... args) {
        return text(day, args).lines().map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    /** All integers found in the input (separated by anything that is not a digit or minus sign). */
    public static long[] longs(int day, String... args) {
        return Arrays.stream(text(day, args).split("[^0-9-]+"))
                .filter(s -> !s.isEmpty() && !s.equals("-"))
                .mapToLong(Long::parseLong)
                .toArray();
    }

    /** Prints a labelled answer and the time since start. */
    public static void answer(String part, Object value, long startNanos) {
        System.out.printf("%s: %s  (%.1f ms)%n", part, value, (System.nanoTime() - startNanos) / 1e6);
    }
}
