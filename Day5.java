import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Day 5: Rhythmic Factory.
 * Run from this directory with: java Day5.java [optional/input/path]
 */
public class Day5 {
    public static void main(String[] args) {
        List<UnaryOperator<BigInteger>> buttons = parse(Aoc.text(5, args));

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(buttons), t);

        t = System.nanoTime();
        Aoc.answer("Part 2", part2(buttons), t);
    }

    /** Sum of the distinct values reachable from 0 with at most three presses. */
    static BigInteger part1(List<UnaryOperator<BigInteger>> buttons) {
        return reachable(buttons, 3, null).stream().reduce(BigInteger.ZERO, BigInteger::add);
    }

    /**
     * Sum of the distinct values reachable with any number of presses on a four-digit screen:
     * a press that would go past 9999 does nothing. Only 10,000 values exist, so the search ends.
     */
    static BigInteger part2(List<UnaryOperator<BigInteger>> buttons) {
        return reachable(buttons, Integer.MAX_VALUE, BigInteger.valueOf(9999)).stream()
                .reduce(BigInteger.ZERO, BigInteger::add);
    }

    /**
     * All values reachable from 0 with at most the given number of presses (breadth-first by press count).
     * If max is not null, a press whose result would exceed max leaves the value unchanged.
     */
    static Set<BigInteger> reachable(List<UnaryOperator<BigInteger>> buttons, int presses, BigInteger max) {
        Set<BigInteger> seen = new HashSet<>(Set.of(BigInteger.ZERO));
        Set<BigInteger> frontier = Set.of(BigInteger.ZERO);
        for (int i = 0; i < presses && !frontier.isEmpty(); i++) {
            Set<BigInteger> next = new HashSet<>();
            for (BigInteger v : frontier) {
                for (UnaryOperator<BigInteger> b : buttons) {
                    BigInteger w = b.apply(v);
                    if (max != null && w.compareTo(max) > 0) continue; // the press does nothing
                    if (seen.add(w)) next.add(w);
                }
            }
            frontier = next;
        }
        return seen;
    }

    /** Parses every [label] in the input into the function that button applies to the display. */
    static List<UnaryOperator<BigInteger>> parse(String text) {
        List<UnaryOperator<BigInteger>> buttons = new ArrayList<>();
        Matcher m = Pattern.compile("\\[([^\\]]+)]").matcher(text);
        while (m.find()) buttons.add(button(m.group(1).strip()));
        return buttons;
    }

    static UnaryOperator<BigInteger> button(String label) {
        if (label.equals("oct")) return v -> new BigInteger(v.toString(8));
        if (label.equals("bksp")) return v -> v.compareTo(BigInteger.TEN) < 0 ? BigInteger.ZERO : v.divide(BigInteger.TEN);
        if (label.startsWith("*")) {
            BigInteger a = new BigInteger(label.substring(1));
            return v -> v.multiply(a);
        }
        if (label.startsWith("/")) {
            BigInteger a = new BigInteger(label.substring(1));
            return v -> v.divide(a); // values are never negative, so this rounds down
        }
        int arrow = label.indexOf("->");
        if (arrow >= 0) {
            String from = label.substring(0, arrow), to = label.substring(arrow + 2);
            return v -> new BigInteger(v.toString().replace(from, to));
        }
        if (label.chars().allMatch(Character::isDigit)) {
            return v -> new BigInteger(v.signum() == 0 ? label : v + label);
        }
        throw new IllegalArgumentException("Unknown button: [" + label + "]");
    }
}
