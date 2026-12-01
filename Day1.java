import java.util.Comparator;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Day 1: Dusty Shed.
 * Run from this directory with: java Day1.java [optional/input/path]
 */
public class Day1 {
    public static void main(String[] args) {
        long[] ids = Aoc.longs(1, args);

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(ids), t);

        t = System.nanoTime();
        Aoc.answer("Part 2", part2(ids), t);
    }

    /** Product of the three most frequent IDs. */
    static long part1(long[] ids) {
        return productOfTop3(ids, Comparator.reverseOrder());
    }

    /** Product of the three least frequent IDs. */
    static long part2(long[] ids) {
        return productOfTop3(ids, Comparator.naturalOrder());
    }

    /** Product of the first three IDs when ordered by their occurrence count using the given order. */
    static long productOfTop3(long[] ids, Comparator<Long> countOrder) {
        Map<Long, Long> counts = java.util.Arrays.stream(ids).boxed()
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        return counts.entrySet().stream()
                .sorted(Map.Entry.comparingByValue(countOrder))
                .limit(3)
                .mapToLong(Map.Entry::getKey)
                .reduce(1, (a, b) -> a * b);
    }
}
