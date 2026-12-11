import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Day 11: Sprawling Warehouse.
 * Run from this directory with: java Day11.java [optional/input/path]
 */
public class Day11 {
    /**
     * One instruction. add: acc = acc + x; otherwise acc = x - acc.
     * cond is '<', '>' or ' ' (unconditional), compared against y.
     */
    record Instr(boolean add, long x, char cond, long y) {
        long apply(long acc) {
            boolean run = cond == ' ' || (cond == '<' ? acc < y : acc > y);
            if (!run) return acc;
            return add ? acc + x : x - acc;
        }
    }

    static final Pattern LINE = Pattern.compile(
            "acc = (?:acc \\+ (-?\\d+)|(-?\\d+) - acc)(?: if acc ([<>]) (-?\\d+))?");

    public static void main(String[] args) {
        List<Instr> program = parse(Aoc.lines(11, args));

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(program), t);

        t = System.nanoTime();
        Aoc.answer("Part 2", part2(program), t);
    }

    /** Location ID for item 2026: run every instruction once, top to bottom. */
    static long part1(List<Instr> program) {
        return run(program, 2026);
    }

    /**
     * How many integer inputs produce 2026. Works backwards from the set {2026}, undoing one instruction at a
     * time. Before an instruction, a value v leads into the set T if either the condition fails and v is in T,
     * or the condition holds and the instruction maps v into T. Both instructions are one-to-one (a shift or a
     * reflection), so undoing them maps ranges to ranges, and the set never more than doubles per step.
     */
    static long part2(List<Instr> program) {
        List<long[]> set = List.of(new long[] {2026, 2026});
        for (int i = program.size() - 1; i >= 0; i--) set = undo(program.get(i), set);
        long count = 0;
        for (long[] r : set) count += r[1] - r[0] + 1;
        return count;
    }

    /** The accumulator values before `in` that land in `after` (sorted, disjoint inclusive ranges). */
    static List<long[]> undo(Instr in, List<long[]> after) {
        // Values where the instruction runs: acc < y means (-inf, y-1]; acc > y means [y+1, inf).
        long runLo = in.cond() == '>' ? in.y() + 1 : Long.MIN_VALUE;
        long runHi = in.cond() == '<' ? in.y() - 1 : Long.MAX_VALUE;
        List<long[]> before = new ArrayList<>();
        for (long[] r : after) {
            // Condition fails: value passes through unchanged.
            if (in.cond() != ' ') {
                if (r[0] < runLo) before.add(new long[] {r[0], Math.min(r[1], runLo - 1)});
                if (r[1] > runHi) before.add(new long[] {Math.max(r[0], runHi + 1), r[1]});
            }
            // Condition holds: undo the map, then keep only values where it actually runs.
            long lo = in.add() ? r[0] - in.x() : in.x() - r[1];
            long hi = in.add() ? r[1] - in.x() : in.x() - r[0];
            lo = Math.max(lo, runLo);
            hi = Math.min(hi, runHi);
            if (lo <= hi) before.add(new long[] {lo, hi});
        }
        return normalise(before);
    }

    /** Sorts ranges and merges any that overlap or touch. */
    static List<long[]> normalise(List<long[]> ranges) {
        List<long[]> sorted = new ArrayList<>(ranges);
        sorted.sort(Comparator.comparingLong(r -> r[0]));
        List<long[]> out = new ArrayList<>();
        for (long[] r : sorted) {
            long[] last = out.isEmpty() ? null : out.get(out.size() - 1);
            if (last != null && r[0] <= last[1] + 1) last[1] = Math.max(last[1], r[1]);
            else out.add(r.clone());
        }
        return out;
    }

    static long run(List<Instr> program, long acc) {
        for (Instr in : program) acc = in.apply(acc);
        return acc;
    }

    static List<Instr> parse(List<String> lines) {
        return lines.stream().map(line -> {
            Matcher m = LINE.matcher(line);
            if (!m.matches()) throw new IllegalArgumentException("Unrecognised instruction: " + line);
            boolean add = m.group(1) != null;
            long x = Long.parseLong(add ? m.group(1) : m.group(2));
            char cond = m.group(3) == null ? ' ' : m.group(3).charAt(0);
            long y = m.group(4) == null ? 0 : Long.parseLong(m.group(4));
            return new Instr(add, x, cond, y);
        }).toList();
    }
}
