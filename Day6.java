import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Day 6: Obscured Airfield.
 * Run from this directory with: java Day6.java [optional/input/path]
 */
public class Day6 {
    public static void main(String[] args) {
        Map<String, Set<String>> graph = parse(Aoc.lines(6, args));

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(graph), t);

        // Example placement from the puzzle text when running the example file, otherwise the real one.
        boolean example = args.length > 0 && args[0].contains("example");
        double[][] anchors = example
                ? new double[][] {{11, 20}, {10, 22}, {12, 20}}
                : new double[][] {{47, 30}, {29, 59}, {56, 35}};
        String target = example ? "7" : "2026";

        t = System.nanoTime();
        Aoc.answer("Part 2", part2(graph, anchors, target), t);
    }

    /**
     * ID of the light in the middle of the square grid.
     * The corners are the only lights with two wires. Distance to the nearest corner is
     * min(r, n-1-r) + min(c, n-1-c), which is largest only at the centre, so a breadth-first
     * search from all four corners at once ends on the middle light.
     */
    static String part1(Map<String, Set<String>> graph) {
        Map<String, Integer> dist = new HashMap<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        for (var e : graph.entrySet()) {
            if (e.getValue().size() <= 2) { // corners (a 1x1 grid has a lone light with none)
                dist.put(e.getKey(), 0);
                queue.add(e.getKey());
            }
        }
        String last = null;
        while (!queue.isEmpty()) {
            last = queue.poll();
            for (String next : graph.get(last)) {
                if (dist.putIfAbsent(next, dist.get(last) + 1) == null) queue.add(next);
            }
        }
        return last;
    }

    /**
     * Coordinates of the target light once lights 1, 2 and 3 sit at the given anchors.
     * Each light gets grid indices (i, j). Placing the grid is a similarity transform; with points as
     * complex numbers it is  pos = T + (i + s*j*I) * u, where u is the (possibly rotated, scaled) step
     * along i and s = +1 or -1 chooses between the two mirror images. Lights 1 and 2 fix u; light 3
     * decides which s is right.
     */
    static String part2(Map<String, Set<String>> graph, double[][] anchors, String target) {
        Map<String, int[]> idx = gridIndices(graph);
        int[] p1 = idx.get("1"), p2 = idx.get("2"), p3 = idx.get("3"), pt = idx.get(target);
        for (int s : new int[] {1, -1}) {
            double[] u = div(sub(anchors[1], anchors[0]), lattice(sub(p2, p1), s));
            double[] q3 = add(anchors[0], mul(lattice(sub(p3, p1), s), u));
            if (Math.hypot(q3[0] - anchors[2][0], q3[1] - anchors[2][1]) > 1e-9) continue;
            double[] q = add(anchors[0], mul(lattice(sub(pt, p1), s), u));
            return fmt(q[0]) + "," + fmt(q[1]);
        }
        throw new IllegalStateException("No rotation/flip places lights 1, 2 and 3 at the given coordinates");
    }

    /**
     * Grid indices (i, j) of every light, with corner A at (0, 0) and corner B at (0, n-1).
     * Graph distances are Manhattan distances: dA = i + j and dB = i + (n-1-j), which solve for i and j.
     */
    static Map<String, int[]> gridIndices(Map<String, Set<String>> graph) {
        int n = (int) Math.round(Math.sqrt(graph.size()));
        String a = graph.keySet().stream().filter(k -> graph.get(k).size() == 2).findFirst().orElseThrow();
        Map<String, Integer> distA = bfs(graph, a);
        int side = n - 1;
        String b = distA.entrySet().stream()
                .filter(e -> e.getValue() == side && graph.get(e.getKey()).size() == 2)
                .findFirst().orElseThrow().getKey();
        Map<String, Integer> distB = bfs(graph, b);
        Map<String, int[]> idx = new HashMap<>();
        for (String id : graph.keySet()) {
            int dA = distA.get(id), dB = distB.get(id);
            int j = (dA - dB + side) / 2;
            idx.put(id, new int[] {dA - j, j});
        }
        return idx;
    }

    static Map<String, Integer> bfs(Map<String, Set<String>> graph, String start) {
        Map<String, Integer> dist = new HashMap<>(Map.of(start, 0));
        ArrayDeque<String> queue = new ArrayDeque<>(List.of(start));
        while (!queue.isEmpty()) {
            String cur = queue.poll();
            for (String next : graph.get(cur)) {
                if (dist.putIfAbsent(next, dist.get(cur) + 1) == null) queue.add(next);
            }
        }
        return dist;
    }

    // Complex-number helpers on {re, im} pairs.
    static double[] lattice(int[] d, int s) { return new double[] {d[0], s * d[1]}; }
    static int[] sub(int[] a, int[] b) { return new int[] {a[0] - b[0], a[1] - b[1]}; }
    static double[] sub(double[] a, double[] b) { return new double[] {a[0] - b[0], a[1] - b[1]}; }
    static double[] add(double[] a, double[] b) { return new double[] {a[0] + b[0], a[1] + b[1]}; }
    static double[] mul(double[] a, double[] b) { return new double[] {a[0] * b[0] - a[1] * b[1], a[0] * b[1] + a[1] * b[0]}; }
    static double[] div(double[] a, double[] b) {
        double d = b[0] * b[0] + b[1] * b[1];
        return new double[] {(a[0] * b[0] + a[1] * b[1]) / d, (a[1] * b[0] - a[0] * b[1]) / d};
    }

    /** Whole numbers print without a decimal point. */
    static String fmt(double x) {
        long r = Math.round(x);
        return Math.abs(x - r) < 1e-9 ? Long.toString(r) : Double.toString(x);
    }

    /** Undirected adjacency from lines like "5-7,6,2". */
    static Map<String, Set<String>> parse(List<String> lines) {
        Map<String, Set<String>> graph = new HashMap<>();
        for (String line : lines) {
            String[] parts = line.split("-", 2);
            String a = parts[0].strip();
            graph.computeIfAbsent(a, k -> new LinkedHashSet<>());
            for (String b : parts[1].split(",")) {
                b = b.strip();
                if (b.isEmpty()) continue;
                graph.get(a).add(b);
                graph.computeIfAbsent(b, k -> new LinkedHashSet<>()).add(a);
            }
        }
        return graph;
    }
}
