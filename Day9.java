import java.util.ArrayDeque;
import java.util.List;

/**
 * Day 9: Peaceful Parlor.
 * Run from this directory with: java Day9.java [optional/input/path]
 */
public class Day9 {
    // Directions as bits: which sides a trace connects to.
    static final int N = 1, E = 2, S = 4, W = 8;
    static final int[] DIRS = {N, E, S, W};
    static final int[] DR = {-1, 0, 1, 0}, DC = {0, 1, 0, -1};

    static final String SHAPES = "|-F7LJ";
    static final int[] SIDES = {N | S, E | W, S | E, S | W, N | E, N | W};
    static final int[] BASE_TIME = {2, 3, 5, 7, 11, 13};
    static final int ALL = (1 << SHAPES.length()) - 1;

    public static void main(String[] args) {
        List<String> board = Aoc.lines(9, args);

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(board), t);

        t = System.nanoTime();
        Aoc.answer("Part 2", part2(board), t);
    }

    /** Total print time of every trace whose shape is known or can be deduced. */
    static long part1(List<String> board) {
        int[][] options = deduce(board);
        long total = 0;
        for (int r = 0; r < options.length; r++) {
            for (int c = 0; c < options[r].length; c++) {
                if (Integer.bitCount(options[r][c]) == 1) {
                    int shape = Integer.numberOfTrailingZeros(options[r][c]);
                    total += (long) BASE_TIME[shape] * (1 + r + 1000L * c);
                }
            }
        }
        return total;
    }

    /**
     * For each tile, the set of shapes it could still be (a bitmask over SHAPES; 0 for obstructions).
     * Two neighbouring tiles must agree on the wire between them: one connects towards the other exactly
     * when the other connects back. Board edges and obstructions never connect. A shape is dropped when
     * the neighbour on some side has no remaining shape that agrees with it; this repeats until nothing changes.
     */
    static int[][] deduce(List<String> board) {
        int rows = board.size();
        int[][] options = new int[rows][];
        for (int r = 0; r < rows; r++) {
            String line = board.get(r);
            options[r] = new int[line.length()];
            for (int c = 0; c < line.length(); c++) {
                char ch = line.charAt(c);
                int i = SHAPES.indexOf(ch);
                if (ch == '.') options[r][c] = ALL;
                else if (i >= 0) options[r][c] = 1 << i;
                else if (ch != '#') throw new IllegalArgumentException("Unknown tile '" + ch + "' at " + r + "," + c);
            }
        }
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < options[r].length; c++) {
                    int before = options[r][c];
                    if (before == 0) continue;
                    int keep = 0;
                    for (int s = 0; s < SHAPES.length(); s++) {
                        if ((before & (1 << s)) != 0 && fits(options, r, c, SIDES[s])) keep |= 1 << s;
                    }
                    if (keep == 0) throw new IllegalStateException("No shape fits at " + r + "," + c);
                    if (keep != before) { options[r][c] = keep; changed = true; }
                }
            }
        }
        return options;
    }

    /** Whether a tile at (r, c) connecting on `sides` agrees with what each neighbour could still be. */
    static boolean fits(int[][] options, int r, int c, int sides) {
        for (int d = 0; d < 4; d++) {
            boolean wantsLink = (sides & DIRS[d]) != 0;
            int nr = r + DR[d], nc = c + DC[d];
            int back = DIRS[(d + 2) % 4];
            int nOptions = nr >= 0 && nr < options.length && nc >= 0 && nc < options[nr].length ? options[nr][nc] : 0;
            boolean agrees = nOptions == 0 ? !wantsLink : false; // edge or obstruction: only "no link" works
            for (int s = 0; s < SHAPES.length() && !agrees; s++) {
                if ((nOptions & (1 << s)) != 0 && ((SIDES[s] & back) != 0) == wantsLink) agrees = true;
            }
            if (!agrees) return false;
        }
        return true;
    }

    /** Print time of the board once every damaged trace is repaired into one loop through all non-# tiles. */
    static long part2(List<String> board) {
        Loop solved = new Loop(board).solve();
        if (solved == null) throw new IllegalStateException("No single loop fits this board");
        long total = 0;
        for (int r = 0; r < solved.rows; r++) {
            for (int c = 0; c < solved.cols; c++) {
                int id = r * solved.cols + c;
                if (!solved.cell[id]) continue;
                int sides = 0;
                for (int d = 0; d < 4; d++) if (solved.edge(id, d) == Loop.ON) sides |= DIRS[d];
                int shape = -1;
                for (int s = 0; s < SIDES.length; s++) if (SIDES[s] == sides) shape = s;
                total += (long) BASE_TIME[shape] * (1 + r + 1000L * c);
            }
        }
        return total;
    }

    /**
     * The board as wires between neighbouring tiles, each UNKNOWN, ON or OFF. Rules:
     *  - every tile has exactly two ON wires;
     *  - no ON wire may close a loop until that loop takes in every tile.
     * Connected ON wires form paths; `other[x]` gives the far end of the path ending at x, so closing a
     * loop early is spotted in constant time. Deduction runs first; when it stalls, solve() guesses a
     * wire and backtracks on a copy of the state if the guess leads to a contradiction.
     */
    static final class Loop {
        static final byte UNKNOWN = 0, ON = 1, OFF = 2;
        final int rows, cols, tiles;
        final boolean[] cell;     // true for tiles the loop must visit (not '#')
        final byte[] right, down; // wire from tile id to its right / lower neighbour
        final int[] other;        // for a path end: the tile at its other end
        int onCount;
        final ArrayDeque<Integer> queue = new ArrayDeque<>();

        Loop(List<String> board) {
            rows = board.size();
            cols = board.get(0).length();
            cell = new boolean[rows * cols];
            right = new byte[rows * cols];
            down = new byte[rows * cols];
            other = new int[rows * cols];
            int count = 0;
            for (int r = 0; r < rows; r++) {
                if (board.get(r).length() != cols) throw new IllegalArgumentException("Board is not rectangular");
                for (int c = 0; c < cols; c++) {
                    if (board.get(r).charAt(c) != '#') { cell[r * cols + c] = true; count++; }
                    other[r * cols + c] = r * cols + c;
                }
            }
            tiles = count;
            for (int id = 0; id < rows * cols; id++) {
                int r = id / cols, c = id % cols;
                right[id] = c + 1 < cols && cell[id] && cell[id + 1] ? UNKNOWN : OFF;
                down[id] = r + 1 < rows && cell[id] && cell[id + cols] ? UNKNOWN : OFF;
            }
            for (int id = 0; id < rows * cols; id++) { // fix the wires of the undamaged traces
                int s = SHAPES.indexOf(board.get(id / cols).charAt(id % cols));
                if (s < 0) continue;
                for (int d = 0; d < 4; d++) {
                    if (!set(id, d, (SIDES[s] & DIRS[d]) != 0 ? ON : OFF)) {
                        throw new IllegalStateException("Trace at " + id / cols + "," + id % cols + " can't be part of the loop");
                    }
                }
            }
        }

        Loop(Loop o) {
            rows = o.rows; cols = o.cols; tiles = o.tiles; cell = o.cell;
            right = o.right.clone(); down = o.down.clone(); other = o.other.clone(); onCount = o.onCount;
        }

        int neighbour(int id, int d) { return id + DR[d] * cols + DC[d]; }

        byte edge(int id, int d) {
            int r = id / cols, c = id % cols;
            return switch (d) {
                case 0 -> r > 0 ? down[id - cols] : OFF;
                case 1 -> right[id];
                case 2 -> down[id];
                default -> c > 0 ? right[id - 1] : OFF;
            };
        }

        /** Sets the wire on side d of tile id. Returns false on a contradiction. */
        boolean set(int id, int d, byte value) {
            byte cur = edge(id, d);
            if (cur == value) return true;
            if (cur != UNKNOWN) return false;
            int nb = neighbour(id, d);
            if (value == ON) {
                if (degree(id) >= 2 || degree(nb) >= 2) return false;
                int endA = other[id], endB = other[nb];
                if (endA == nb && onCount != tiles - 1) return false; // would close a loop that misses tiles
                other[endA] = endB;
                other[endB] = endA;
                onCount++;
                queue.add(endA);
                queue.add(endB);
            }
            switch (d) {
                case 0 -> down[nb] = value;
                case 1 -> right[id] = value;
                case 2 -> down[id] = value;
                default -> right[nb] = value;
            }
            queue.add(id);
            queue.add(nb);
            return true;
        }

        int degree(int id) {
            int n = 0;
            for (int d = 0; d < 4; d++) if (edge(id, d) == ON) n++;
            return n;
        }

        /** Applies the forced moves around queued tiles until none are left. Returns false on a contradiction. */
        boolean propagate() {
            while (!queue.isEmpty()) {
                int id = queue.poll();
                if (!cell[id]) continue;
                int on = 0, unknown = 0;
                for (int d = 0; d < 4; d++) {
                    byte e = edge(id, d);
                    if (e == ON) on++;
                    else if (e == UNKNOWN) unknown++;
                }
                if (on > 2 || on + unknown < 2) return false;
                for (int d = 0; d < 4; d++) {
                    if (edge(id, d) != UNKNOWN) continue;
                    byte forced = 0;
                    if (on == 2) forced = OFF;                         // already has its two wires
                    else if (on + unknown == 2) forced = ON;           // needs every wire it has left
                    else if (on <= 1 && other[id] == neighbour(id, d) && onCount != tiles - 1) forced = OFF; // early loop
                    if (forced != 0 && !set(id, d, forced)) return false;
                }
            }
            return true;
        }

        /** A solved copy of this board, or null if there is no single loop. */
        Loop solve() {
            if (!propagate()) return null;
            if (onCount == tiles) return this;
            // Guess on a wire at a path end with the fewest open choices.
            int bestId = -1, bestDir = -1, bestOpen = 5;
            for (int id = 0; id < rows * cols && bestOpen > 2; id++) {
                if (!cell[id] || degree(id) != 1) continue;
                int open = 0, dir = -1;
                for (int d = 0; d < 4; d++) if (edge(id, d) == UNKNOWN) { open++; dir = d; }
                if (open > 0 && open < bestOpen) { bestOpen = open; bestId = id; bestDir = dir; }
            }
            if (bestId < 0) { // no path ends: guess any open wire
                for (int id = 0; id < rows * cols && bestId < 0; id++) {
                    for (int d = 0; d < 4; d++) if (cell[id] && edge(id, d) == UNKNOWN) { bestId = id; bestDir = d; break; }
                }
                if (bestId < 0) return null;
            }
            for (byte guess : new byte[] {ON, OFF}) {
                Loop copy = new Loop(this);
                if (copy.set(bestId, bestDir, guess)) {
                    Loop solved = copy.solve();
                    if (solved != null) return solved;
                }
            }
            return null;
        }
    }
}
