import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Day 10: Icy Expanse.
 * Run from this directory with: java Day10.java [optional/input/path]
 */
public class Day10 {
    static final int[] DR = {-1, 1, 0, 0}, DC = {0, 0, -1, 1};
    static final int UNREACHABLE = Integer.MAX_VALUE / 4;

    public static void main(String[] args) {
        List<char[][]> regions = parse(Aoc.text(10, args));

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(regions), t);

        t = System.nanoTime();
        Aoc.answer("Part 2", part2(regions), t);
    }

    /** Product over regions of the fewest moves that put every robot in its own shelter. */
    static long part1(List<char[][]> regions) {
        long product = 1;
        for (char[][] region : regions) product = Math.multiplyExact(product, fewestMoves(region));
        return product;
    }

    /**
     * Shortest path from every robot to every shelter, then the cheapest way to give each robot its own
     * shelter (an assignment problem, solved exactly with the Hungarian algorithm).
     */
    static long fewestMoves(char[][] grid) {
        List<int[]> robots = new ArrayList<>(), shelters = new ArrayList<>();
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < grid[r].length; c++) {
                if (grid[r][c] == '@') robots.add(new int[] {r, c});
                else if (grid[r][c] == 'S') shelters.add(new int[] {r, c});
            }
        }
        if (robots.size() > shelters.size()) throw new IllegalStateException("More robots than shelters");
        int[][] cost = new int[robots.size()][shelters.size()];
        for (int i = 0; i < robots.size(); i++) {
            int[][] dist = bfs(grid, robots.get(i));
            for (int j = 0; j < shelters.size(); j++) cost[i][j] = dist[shelters.get(j)[0]][shelters.get(j)[1]];
        }
        long best = hungarian(cost);
        if (best >= UNREACHABLE) throw new IllegalStateException("Some robot can't reach a free shelter");
        return best;
    }

    /** Product over regions of the fewest broadcast instructions that get every robot into a shelter at once. */
    static long part2(List<char[][]> regions) {
        long product = 1;
        for (char[][] region : regions) product = Math.multiplyExact(product, fewestBroadcasts(region));
        return product;
    }

    /** One robot's maze as an automaton: next[tile][dir] (a blocked move stays put), shelters, start tile 0. */
    record Maze(int[][] next, boolean[] shelter) {
        int size() { return next.length; }
        @Override public boolean equals(Object o) {
            return o instanceof Maze m && Arrays.deepEquals(next, m.next) && Arrays.equals(shelter, m.shelter);
        }
        @Override public int hashCode() { return Arrays.deepHashCode(next) * 31 + Arrays.hashCode(shelter); }
    }

    /** Largest exact sub-problem table built for the A* lower bound. */
    static final long MAX_TABLE = 5_000_000;

    /**
     * Fewest broadcast instructions putting every robot in a shelter at once.
     * Robots must each be in their own walled-off area (checked), so they never block each other and the
     * region is a product of independent mazes. Robots in identical mazes always share a position, so
     * duplicates are dropped. Then:
     *  - for every group of g robots (g as large as fits MAX_TABLE, at most 3) a reverse breadth-first search
     *    from "all in shelters" gives the exact instructions that group needs from every position;
     *  - if one group is the whole region, that is the answer; otherwise A* searches the full product,
     *    using the largest group requirement as its (admissible, consistent) lower bound.
     */
    static long fewestBroadcasts(char[][] grid) {
        List<Maze> mazes = new ArrayList<>(new java.util.LinkedHashSet<>(mazes(grid)));
        int k = mazes.size();
        int g = Math.min(k, 3);
        while (g > 1 && groupTableSize(mazes, g) > MAX_TABLE) g--;
        List<int[]> groups = combinations(k, g);
        List<int[]> tables = new ArrayList<>();
        for (int[] group : groups) tables.add(groupDistances(mazes, group));
        if (g == k) {
            int d = tables.get(0)[0]; // start state: every robot on tile 0
            if (d < 0) throw new IllegalStateException("The robots can never all be in shelters at once");
            return d;
        }
        return aStar(mazes, groups, tables);
    }

    /** Builds each robot's maze, numbering tiles in breadth-first order from the robot (so equal mazes compare equal). */
    static List<Maze> mazes(char[][] grid) {
        int rows = grid.length, cols = Arrays.stream(grid).mapToInt(r -> r.length).max().orElse(0);
        boolean[][] claimed = new boolean[rows][cols];
        List<Maze> mazes = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < grid[r].length; c++) {
                if (grid[r][c] != '@') continue;
                if (claimed[r][c]) throw new IllegalStateException("Two robots share an area; collisions aren't handled");
                List<int[]> tiles = new ArrayList<>();
                int[][] local = new int[rows][cols];
                ArrayDeque<int[]> queue = new ArrayDeque<>(List.of(new int[] {r, c}));
                claimed[r][c] = true;
                tiles.add(new int[] {r, c});
                while (!queue.isEmpty()) {
                    int[] p = queue.poll();
                    for (int d = 0; d < 4; d++) {
                        int nr = p[0] + DR[d], nc = p[1] + DC[d];
                        if (!open(grid, nr, nc) || claimed[nr][nc]) continue;
                        if (grid[nr][nc] == '@') throw new IllegalStateException("Two robots share an area; collisions aren't handled");
                        claimed[nr][nc] = true;
                        local[nr][nc] = tiles.size();
                        tiles.add(new int[] {nr, nc});
                        queue.add(new int[] {nr, nc});
                    }
                }
                int[][] next = new int[tiles.size()][4];
                boolean[] shelter = new boolean[tiles.size()];
                for (int i = 0; i < tiles.size(); i++) {
                    int[] p = tiles.get(i);
                    shelter[i] = grid[p[0]][p[1]] == 'S';
                    for (int d = 0; d < 4; d++) {
                        int nr = p[0] + DR[d], nc = p[1] + DC[d];
                        next[i][d] = open(grid, nr, nc) ? local[nr][nc] : i;
                    }
                }
                mazes.add(new Maze(next, shelter));
            }
        }
        return mazes;
    }

    static long groupTableSize(List<Maze> mazes, int g) {
        List<Integer> sizes = mazes.stream().map(Maze::size).sorted(java.util.Comparator.reverseOrder()).toList();
        long size = 1;
        for (int i = 0; i < g; i++) size *= sizes.get(i);
        return size;
    }

    /** All g-element subsets of 0..k-1, in increasing order. */
    static List<int[]> combinations(int k, int g) {
        List<int[]> out = new ArrayList<>();
        int[] cur = new int[g];
        for (int i = 0; i < g; i++) cur[i] = i;
        while (true) {
            out.add(cur.clone());
            int i = g - 1;
            while (i >= 0 && cur[i] == k - g + i) i--;
            if (i < 0) return out;
            cur[i]++;
            for (int j = i + 1; j < g; j++) cur[j] = cur[j - 1] + 1;
        }
    }

    /**
     * Exact fewest instructions for the robots in `group` to all be in shelters, from every combination of
     * their positions (-1 if impossible). Index = mixed radix over the group's tiles, first robot least significant.
     * Computed by breadth-first search backwards from the goal positions.
     */
    static int[] groupDistances(List<Maze> mazes, int[] group) {
        int g = group.length;
        int[] radix = new int[g];
        int size = 1;
        for (int i = 0; i < g; i++) { radix[i] = size; size *= mazes.get(group[i]).size(); }
        // prev[i][d][tile] = tiles that move onto `tile` under direction d, for the i-th robot of the group
        int[][][][] prev = new int[g][4][][];
        for (int i = 0; i < g; i++) {
            Maze m = mazes.get(group[i]);
            for (int d = 0; d < 4; d++) {
                List<List<Integer>> lists = new ArrayList<>();
                for (int t = 0; t < m.size(); t++) lists.add(new ArrayList<>());
                for (int t = 0; t < m.size(); t++) lists.get(m.next()[t][d]).add(t);
                prev[i][d] = lists.stream().map(l -> l.stream().mapToInt(Integer::intValue).toArray()).toArray(int[][]::new);
            }
        }
        int[] dist = new int[size];
        Arrays.fill(dist, -1);
        int[] queue = new int[size];
        int head = 0, tail = 0;
        for (int s = 0; s < size; s++) {
            boolean goal = true;
            for (int i = 0; i < g && goal; i++) goal = mazes.get(group[i]).shelter()[s / radix[i] % mazes.get(group[i]).size()];
            if (goal) { dist[s] = 0; queue[tail++] = s; }
        }
        int[] tile = new int[g], pick = new int[g];
        while (head < tail) {
            int s = queue[head++];
            for (int i = 0; i < g; i++) tile[i] = s / radix[i] % mazes.get(group[i]).size();
            for (int d = 0; d < 4; d++) {
                // every combination of predecessors, one per robot (odometer over pick[])
                boolean empty = false;
                for (int i = 0; i < g; i++) { pick[i] = 0; if (prev[i][d][tile[i]].length == 0) empty = true; }
                while (!empty) {
                    int p = 0;
                    for (int i = 0; i < g; i++) p += prev[i][d][tile[i]][pick[i]] * radix[i];
                    if (dist[p] < 0) { dist[p] = dist[s] + 1; queue[tail++] = p; }
                    int i = 0;
                    while (i < g && ++pick[i] == prev[i][d][tile[i]].length) { pick[i] = 0; i++; }
                    if (i == g) break;
                }
            }
        }
        return dist;
    }

    /**
     * A* over the full product of mazes. A state is one long: robot i's tile in mixed radix. The heuristic is
     * the largest exact requirement among the precomputed groups; each is consistent, so the maximum is too,
     * and a state's first expansion is at its true distance. Unit costs let a bucket queue (by f) replace a heap.
     */
    static long aStar(List<Maze> mazes, List<int[]> groups, List<int[]> tables) {
        int k = mazes.size();
        long[] radix = new long[k];
        long size = 1;
        for (int i = 0; i < k; i++) { radix[i] = size; size = Math.multiplyExact(size, (long) mazes.get(i).size()); }
        int[][] groupRadix = new int[groups.size()][];
        for (int j = 0; j < groups.size(); j++) {
            int[] group = groups.get(j);
            groupRadix[j] = new int[group.length];
            int r = 1;
            for (int i = 0; i < group.length; i++) { groupRadix[j][i] = r; r *= mazes.get(group[i]).size(); }
        }
        int[] tile = new int[k];
        java.util.function.LongToIntFunction h = state -> {
            for (int i = 0; i < k; i++) tile[i] = (int) (state / radix[i] % mazes.get(i).size());
            int best = 0;
            for (int j = 0; j < groups.size(); j++) {
                int idx = 0;
                for (int i = 0; i < groups.get(j).length; i++) idx += tile[groups.get(j)[i]] * groupRadix[j][i];
                int d = tables.get(j)[idx];
                if (d < 0) return -1; // this group can never finish from here: dead end
                best = Math.max(best, d);
            }
            return best;
        };

        LongSet closed = new LongSet();
        List<LongList> buckets = new ArrayList<>(); // buckets.get(f) holds (state, g) pairs
        int h0 = h.applyAsInt(0L);
        if (h0 < 0) throw new IllegalStateException("The robots can never all be in shelters at once");
        push(buckets, h0, 0L, 0);
        for (int f = h0; f < buckets.size(); f++) {
            LongList bucket = buckets.get(f);
            for (int n = 0; n < bucket.size; n += 2) { // the bucket may grow while we scan it
                long state = bucket.data[n];
                int gCost = (int) bucket.data[n + 1];
                if (!closed.add(state)) continue;
                if (h.applyAsInt(state) == 0) return gCost; // h is exact (0) only when every robot is sheltered
                for (int i = 0; i < k; i++) tile[i] = (int) (state / radix[i] % mazes.get(i).size());
                int[] from = tile.clone();
                for (int d = 0; d < 4; d++) {
                    long to = 0;
                    for (int i = 0; i < k; i++) to += mazes.get(i).next()[from[i]][d] * radix[i];
                    if (closed.contains(to)) continue;
                    int hTo = h.applyAsInt(to);
                    if (hTo >= 0) push(buckets, gCost + 1 + hTo, to, gCost + 1);
                }
            }
            buckets.set(f, null); // free memory
        }
        throw new IllegalStateException("The robots can never all be in shelters at once");
    }

    static void push(List<LongList> buckets, int f, long state, int g) {
        while (buckets.size() <= f) buckets.add(new LongList());
        LongList b = buckets.get(f);
        b.add(state);
        b.add(g);
    }

    /** Growable long array. */
    static final class LongList {
        long[] data = new long[16];
        int size;
        void add(long v) {
            if (size == data.length) data = Arrays.copyOf(data, size * 2);
            data[size++] = v;
        }
    }

    /** Open-addressing hash set of non-negative longs (far lighter than HashSet<Long>). */
    static final class LongSet {
        long[] table = new long[1 << 16];
        int size;
        LongSet() { Arrays.fill(table, -1); }
        boolean contains(long v) {
            int mask = table.length - 1;
            for (int i = mix(v) & mask; table[i] != -1; i = (i + 1) & mask) if (table[i] == v) return true;
            return false;
        }
        boolean add(long v) {
            if (size * 2 >= table.length) grow();
            int mask = table.length - 1;
            int i = mix(v) & mask;
            for (; table[i] != -1; i = (i + 1) & mask) if (table[i] == v) return false;
            table[i] = v;
            size++;
            return true;
        }
        void grow() {
            long[] old = table;
            table = new long[old.length * 2];
            Arrays.fill(table, -1);
            size = 0;
            for (long v : old) if (v != -1) add(v);
        }
        static int mix(long v) {
            v *= 0x9E3779B97F4A7C15L;
            return (int) (v ^ (v >>> 32));
        }
    }

    static boolean open(char[][] grid, int r, int c) {
        return r >= 0 && r < grid.length && c >= 0 && c < grid[r].length && grid[r][c] != '#';
    }

    /** Steps from start to every tile that isn't a crystal. */
    static int[][] bfs(char[][] grid, int[] start) {
        int[][] dist = new int[grid.length][];
        for (int r = 0; r < grid.length; r++) { dist[r] = new int[grid[r].length]; Arrays.fill(dist[r], UNREACHABLE); }
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        dist[start[0]][start[1]] = 0;
        queue.add(start);
        while (!queue.isEmpty()) {
            int[] p = queue.poll();
            for (int d = 0; d < 4; d++) {
                int r = p[0] + DR[d], c = p[1] + DC[d];
                if (r < 0 || r >= grid.length || c < 0 || c >= grid[r].length || grid[r][c] == '#') continue;
                if (dist[r][c] != UNREACHABLE) continue;
                dist[r][c] = dist[p[0]][p[1]] + 1;
                queue.add(new int[] {r, c});
            }
        }
        return dist;
    }

    /**
     * Minimum total cost of giving each row (robot) a different column (shelter); rows <= columns.
     * Standard O(n^2 m) Hungarian algorithm with potentials.
     */
    static long hungarian(int[][] cost) {
        int n = cost.length, m = n == 0 ? 0 : cost[0].length;
        long[] u = new long[n + 1], v = new long[m + 1];
        int[] match = new int[m + 1], way = new int[m + 1]; // match[j] = row (1-based) using column j
        for (int i = 1; i <= n; i++) {
            match[0] = i;
            int j0 = 0;
            long[] minv = new long[m + 1];
            Arrays.fill(minv, Long.MAX_VALUE);
            boolean[] used = new boolean[m + 1];
            do {
                used[j0] = true;
                int i0 = match[j0], j1 = 0;
                long delta = Long.MAX_VALUE;
                for (int j = 1; j <= m; j++) {
                    if (used[j]) continue;
                    long cur = cost[i0 - 1][j - 1] - u[i0] - v[j];
                    if (cur < minv[j]) { minv[j] = cur; way[j] = j0; }
                    if (minv[j] < delta) { delta = minv[j]; j1 = j; }
                }
                for (int j = 0; j <= m; j++) {
                    if (used[j]) { u[match[j]] += delta; v[j] -= delta; } else minv[j] -= delta;
                }
                j0 = j1;
            } while (match[j0] != 0);
            do { int j1 = way[j0]; match[j0] = match[j1]; j0 = j1; } while (j0 != 0);
        }
        long total = 0;
        for (int j = 1; j <= m; j++) if (match[j] != 0) total += cost[match[j] - 1][j - 1];
        return total;
    }

    /** Regions are separated by blank lines. */
    static List<char[][]> parse(String text) {
        List<char[][]> regions = new ArrayList<>();
        for (String block : text.strip().split("\\R\\s*\\R")) {
            regions.add(block.strip().lines().map(String::toCharArray).toArray(char[][]::new));
        }
        return regions;
    }
}
