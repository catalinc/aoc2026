import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Day 12: Unfathomable Workshop.
 * Run from this directory with: java Day12.java [optional/input/path]
 */
public class Day12 {
    /** A room type: its recursive template (grid of room names) and its mundane layout (grid of # and .). */
    record Room(char[][] template, char[][] mundane) {}

    // Doors / sides: 0 = north, 1 = east, 2 = south, 3 = west.
    static final int N = 0, E = 1, S = 2, W = 3;
    static final long INF = Long.MAX_VALUE / 4;

    public static void main(String[] args) {
        Map<Character, Room> rooms = parse(Aoc.text(12, args));

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(rooms), t);
    }

    /** Fewest steps from the west edge to the east edge of room T after eight recursive expansions. */
    static long part1(Map<Character, Room> rooms) {
        return crossing(rooms, 'T', 8);
    }

    /**
     * Steps from the west door to the east door of `top` deployed recursively with `expansions` expansions.
     *
     * Every room, at every size, is reduced to a 4x4 table of distances between the middle opening of each
     * side. Mundane rooms (level 0) get theirs by breadth-first search over their cells. A level-k room is a
     * grid of level-(k-1) rooms; its table comes from Dijkstra over (sub-room, door) nodes, with each
     * sub-room's table inside it and 1 step between facing doors of neighbouring sub-rooms.
     *
     * This is only valid if, at every level, an opening that is not the middle of its side connects to no
     * other opening on the room's edge: then such openings are dead ends, and the edges of the final map
     * can only be crossed through middles. levelUp() checks that and fails loudly if it does not hold.
     * The top room after e expansions is level e+1 (the T template deployed directly is already level 1).
     */
    static long crossing(Map<Character, Room> rooms, char top, int expansions) {
        Set<Character> used = reachable(rooms, top);
        Map<Character, long[][]> level = new HashMap<>();
        for (char c : used) level.put(c, mundaneDoors(c, rooms.get(c).mundane()));
        for (int k = 1; k <= expansions + 1; k++) {
            Map<Character, long[][]> next = new HashMap<>();
            for (char c : used) next.put(c, levelUp(c, rooms.get(c).template(), level, k));
            level = next;
        }
        long d = level.get(top)[W][E];
        if (d >= INF) throw new IllegalStateException("The east edge can't be reached");
        return d;
    }

    /** Room types that appear anywhere under `top`'s template, including top itself. */
    static Set<Character> reachable(Map<Character, Room> rooms, char top) {
        Set<Character> seen = new LinkedHashSet<>(List.of(top));
        ArrayDeque<Character> queue = new ArrayDeque<>(List.of(top));
        while (!queue.isEmpty()) {
            Room r = rooms.get(queue.poll());
            for (char[] row : r.template()) {
                for (char c : row) {
                    if (!rooms.containsKey(c)) throw new IllegalArgumentException("Unknown room type '" + c + "'");
                    if (seen.add(c)) queue.add(c);
                }
            }
        }
        return seen;
    }

    /** Door-to-door distances in a mundane room, checking it has exactly one opening per side, in the middle. */
    static long[][] mundaneDoors(char name, char[][] g) {
        int s = g.length, m = (s - 1) / 2;
        int[][] doors = {{0, m}, {m, s - 1}, {s - 1, m}, {m, 0}};
        for (int i = 0; i < s; i++) {
            boolean[] open = {g[0][i] == '.', g[i][s - 1] == '.', g[s - 1][i] == '.', g[i][0] == '.'};
            for (int side = 0; side < 4; side++) {
                if (open[side] != (i == m)) {
                    throw new IllegalArgumentException("Room " + name + ": expected one opening per side, in the middle");
                }
            }
        }
        long[][] d = new long[4][4];
        for (int a = 0; a < 4; a++) {
            int[][] dist = new int[s][s];
            for (int[] row : dist) Arrays.fill(row, -1);
            ArrayDeque<int[]> queue = new ArrayDeque<>();
            dist[doors[a][0]][doors[a][1]] = 0;
            queue.add(doors[a]);
            while (!queue.isEmpty()) {
                int[] p = queue.poll();
                int[][] steps = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
                for (int[] st : steps) {
                    int r = p[0] + st[0], c = p[1] + st[1];
                    if (r < 0 || r >= s || c < 0 || c >= s || g[r][c] != '.' || dist[r][c] >= 0) continue;
                    dist[r][c] = dist[p[0]][p[1]] + 1;
                    queue.add(new int[] {r, c});
                }
            }
            for (int b = 0; b < 4; b++) {
                int v = dist[doors[b][0]][doors[b][1]];
                d[a][b] = v < 0 ? INF : v;
            }
        }
        return d;
    }

    /**
     * Door table of a level-k room built from its template of level-(k-1) rooms (see crossing()).
     * Node id = (r * n + c) * 4 + door. Also checks that non-middle edge openings are dead ends.
     */
    static long[][] levelUp(char name, char[][] template, Map<Character, long[][]> sub, int k) {
        int n = template.length, m = (n - 1) / 2;
        // Openings on this room's edge: side -> node of the edge sub-room's door on that side, by position.
        int[][] edge = new int[4][n];
        for (int i = 0; i < n; i++) {
            edge[N][i] = (0 * n + i) * 4 + N;
            edge[E][i] = (i * n + n - 1) * 4 + E;
            edge[S][i] = ((n - 1) * n + i) * 4 + S;
            edge[W][i] = (i * n + 0) * 4 + W;
        }
        long[][] result = new long[4][4];
        for (int side = 0; side < 4; side++) {
            for (int i = 0; i < n; i++) {
                long[] dist = dijkstra(template, sub, edge[side][i]);
                for (int side2 = 0; side2 < 4; side2++) {
                    for (int j = 0; j < n; j++) {
                        if (side2 == side && j == i) continue;
                        boolean middles = i == m && j == m;
                        if (!middles && dist[edge[side2][j]] < INF) {
                            throw new IllegalStateException("Room " + name + " at level " + k + ": edge opening "
                                    + side + "/" + i + " connects to " + side2 + "/" + j
                                    + "; the middle-openings-only reduction doesn't apply");
                        }
                    }
                    if (i == m) result[side][side2] = dist[edge[side2][m]];
                }
            }
        }
        return result;
    }

    /** Shortest distances from `source` to every (sub-room, door) node of a template. */
    static long[] dijkstra(char[][] template, Map<Character, long[][]> sub, int source) {
        int n = template.length;
        long[] dist = new long[n * n * 4];
        Arrays.fill(dist, INF);
        dist[source] = 0;
        PriorityQueue<long[]> pq = new PriorityQueue<>((x, y) -> Long.compare(x[0], y[0]));
        pq.add(new long[] {0, source});
        while (!pq.isEmpty()) {
            long[] top = pq.poll();
            int node = (int) top[1];
            if (top[0] > dist[node]) continue;
            int room = node / 4, door = node % 4, r = room / n, c = room % n;
            long[][] inside = sub.get(template[r][c]);
            for (int other = 0; other < 4; other++) {
                if (other != door && inside[door][other] < INF) relax(dist, pq, room * 4 + other, top[0] + inside[door][other]);
            }
            int nr = r + (door == S ? 1 : door == N ? -1 : 0), nc = c + (door == E ? 1 : door == W ? -1 : 0);
            if (nr >= 0 && nr < n && nc >= 0 && nc < n) relax(dist, pq, (nr * n + nc) * 4 + (door + 2) % 4, top[0] + 1);
        }
        return dist;
    }

    static void relax(long[] dist, PriorityQueue<long[]> pq, int node, long d) {
        if (d < dist[node]) { dist[node] = d; pq.add(new long[] {d, node}); }
    }

    static Map<Character, Room> parse(String text) {
        Map<Character, Room> rooms = new HashMap<>();
        Matcher m = Pattern.compile("Room \"(.)\":\\s*\\R((?:[^\\s]+\\R)+)\\s*\\R((?:[#.]+(?:\\R|$))+)").matcher(text);
        while (m.find()) {
            char[][] template = m.group(2).strip().lines().map(String::toCharArray).toArray(char[][]::new);
            char[][] mundane = m.group(3).strip().lines().map(String::toCharArray).toArray(char[][]::new);
            rooms.put(m.group(1).charAt(0), new Room(template, mundane));
        }
        return rooms;
    }
}
