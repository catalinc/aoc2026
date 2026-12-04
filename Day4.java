import java.util.List;

/**
 * Day 4: Perilous Pier.
 * Run from this directory with: java Day4.java [optional/input/path]
 */
public class Day4 {
    public static void main(String[] args) {
        List<String> barcodes = Aoc.lines(4, args);

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(barcodes), t);

        t = System.nanoTime();
        Aoc.answer("Part 2", part2(barcodes), t);
    }

    /** Sum over all barcodes of the fewest printer instructions that reproduce it. */
    static long part1(List<String> barcodes) {
        return barcodes.stream().mapToLong(Day4::shortestPeriod).sum();
    }

    /** The lines are really one barcode: join them and find its fewest instructions. */
    static long part2(List<String> barcodes) {
        return shortestPeriod(String.join("", barcodes));
    }

    /**
     * Smallest p such that repeating some p colors matches every known color:
     * all known colors at positions with the same index mod p must agree. '?' matches anything.
     */
    static int shortestPeriod(String code) {
        for (int p = 1; p < code.length(); p++) {
            if (fitsPeriod(code, p)) return p;
        }
        return Math.max(code.length(), 1); // the barcode itself always works
    }

    static boolean fitsPeriod(String code, int p) {
        for (int start = 0; start < p; start++) {
            char seen = '?';
            for (int i = start; i < code.length(); i += p) {
                char c = code.charAt(i);
                if (c == '?') continue;
                if (seen == '?') seen = c;
                else if (seen != c) return false;
            }
        }
        return true;
    }
}
