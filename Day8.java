import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Day 8: Word Pass.
 * Run from this directory with: java Day8.java [optional/input/path]
 */
public class Day8 {
    record Input(String seed, long start, int length) {}

    public static void main(String[] args) {
        Input in = parse(Aoc.text(8, args));

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(in), t);

        t = System.nanoTime();
        Aoc.answer("Part 2", part2(in), t);
    }

    /** Extends the seed step by step until it covers the password, then reads it (start is 1-based). */
    static String part1(Input in) {
        StringBuilder s = new StringBuilder(in.seed());
        long end = in.start() - 1 + in.length(); // exclusive, 0-based
        for (int n = 1; s.length() < end; n++) {
            // Step n copies the n letters starting at the nth letter (0-based n-1 .. 2n-2), reversed.
            if (2 * n - 1 > s.length()) throw new IllegalStateException("Seed too short to run step " + n);
            s.append(new StringBuilder(s.substring(n - 1, 2 * n - 1)).reverse());
        }
        int from = (int) (in.start() - 1);
        return s.substring(from, from + in.length());
    }

    /** The password from 100000000000000 letters further on, found without building the string. */
    static String part2(Input in) {
        long from = in.start() - 1 + 100_000_000_000_000L; // 0-based
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < in.length(); i++) password.append(letterAt(in.seed(), from + i));
        return password.toString();
    }

    /**
     * Letter at 0-based position p of the fully extended string, found by tracing back to the seed.
     * Step n appends its n letters at positions B(n) .. B(n)+n-1, where B(n) = L0 + n(n-1)/2.
     * Offset k into that block is a copy of position (2n-2) - k (the block is reversed).
     * Each trace-back jumps from about n^2/2 to about 2n, so only a handful of jumps are needed.
     */
    static char letterAt(String seed, long p) {
        long l0 = seed.length();
        while (p >= l0) {
            long n = stepContaining(l0, p);
            long k = p - blockStart(l0, n);
            p = (2 * n - 2) - k;
        }
        return seed.charAt((int) p);
    }

    /** Largest n >= 1 with blockStart(n) <= p, i.e. the step whose appended block contains p. */
    static long stepContaining(long l0, long p) {
        long n = Math.max(1, (long) Math.sqrt(2.0 * (p - l0))); // estimate, then fix floating-point error
        while (blockStart(l0, n) > p) n--;
        while (blockStart(l0, n + 1) <= p) n++;
        return n;
    }

    /** 0-based position where step n's block begins. */
    static long blockStart(long l0, long n) {
        return l0 + n * (n - 1) / 2;
    }

    static Input parse(String text) {
        Matcher seed = Pattern.compile("Seed:\\s*([a-z]+)").matcher(text);
        Matcher start = Pattern.compile("Password start:\\s*(\\d+)").matcher(text);
        Matcher len = Pattern.compile("Password length:\\s*(\\d+)").matcher(text);
        if (!seed.find() || !start.find() || !len.find()) throw new IllegalArgumentException("Bad input:\n" + text);
        return new Input(seed.group(1), Long.parseLong(start.group(1)), Integer.parseInt(len.group(1)));
    }
}
