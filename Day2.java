/**
 * Day 2: Fulminating Farmland.
 * Run from this directory with: java Day2.java [optional/input/path]
 */
public class Day2 {
    static final String COLORS = "roygbv";

    public static void main(String[] args) {
        String program = Aoc.text(2, args).replaceAll("\\s+", "");

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(program), t);

        t = System.nanoTime();
        Aoc.answer("Part 2", part2(program), t);
    }

    /** Total distance travelled on the repeating roygbv track, starting at red. */
    static long part1(String program) {
        int pos = 0; // index into COLORS of the current waypoint
        long total = 0;
        for (char c : program.toCharArray()) {
            int target = COLORS.indexOf(c);
            if (target < 0) throw new IllegalArgumentException("Unknown color: " + c);
            int dist = Math.floorMod(target - pos - 1, COLORS.length()) + 1; // 1..6, never 0
            total += dist;
            pos = target;
        }
        return total;
    }

    /**
     * Greedy rearrangement: before each move, use the remaining instruction that travels furthest.
     * The furthest is the current color itself (6), then the color just behind it (5), and so on.
     */
    static long part2(String program) {
        int n = COLORS.length();
        int[] left = new int[n];
        for (char c : program.toCharArray()) {
            int i = COLORS.indexOf(c);
            if (i < 0) throw new IllegalArgumentException("Unknown color: " + c);
            left[i]++;
        }
        int pos = 0;
        long total = 0;
        for (int step = 0; step < program.length(); step++) {
            for (int dist = n; dist >= 1; dist--) {
                int target = (pos + dist) % n;
                if (left[target] > 0) {
                    left[target]--;
                    total += dist;
                    pos = target;
                    break;
                }
            }
        }
        return total;
    }
}
