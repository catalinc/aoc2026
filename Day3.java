import java.util.List;

/**
 * Day 3: Foggy Forest.
 * Run from this directory with: java Day3.java [optional/input/path]
 */
public class Day3 {
    public static void main(String[] args) {
        List<String> lines = Aoc.lines(3, args);
        boolean[][] tree = new boolean[lines.size()][];
        for (int r = 0; r < tree.length; r++) {
            String line = lines.get(r);
            tree[r] = new boolean[line.length()];
            for (int c = 0; c < line.length(); c++) tree[r][c] = line.charAt(c) == '#';
        }

        long t = System.nanoTime();
        Aoc.answer("Part 1", part1(tree), t);

        t = System.nanoTime();
        Aoc.answer("Part 2", part2(tree), t);
    }

    /** Number of grid-aligned squares (any size) whose four corners are all trees. */
    static long part1(boolean[][] tree) {
        long count = 0;
        for (int r = 0; r < tree.length; r++) {
            for (int c = 0; c < tree[r].length; c++) {
                if (!tree[r][c]) continue;
                // (r, c) is the top-left corner; try every side length d.
                for (int d = 1; r + d < tree.length && c + d < tree[r].length; d++) {
                    if (tree[r][c + d] && c + d < tree[r + d].length && tree[r + d][c] && tree[r + d][c + d]) count++;
                }
            }
        }
        return count;
    }

    /**
     * Number of squares at any rotation whose four corners are all trees.
     * A square is walked from corner p along edge v, then along w = v rotated 90 degrees:
     * p, p+v, p+v+w, p+w. Its four edges are the four rotations of v, and exactly one of them
     * has dr >= 0 and dc > 0, so restricting v to that quarter counts each square once.
     */
    static long part2(boolean[][] tree) {
        int maxCols = 0;
        for (boolean[] row : tree) maxCols = Math.max(maxCols, row.length);
        long count = 0;
        for (int r = 0; r < tree.length; r++) {
            for (int c = 0; c < tree[r].length; c++) {
                if (!tree[r][c]) continue;
                for (int dr = 0; dr < tree.length; dr++) {
                    for (int dc = 1; dc < maxCols; dc++) {
                        // w = (dc, -dr): v rotated 90 degrees
                        if (isTree(tree, r + dr, c + dc)
                                && isTree(tree, r + dr + dc, c + dc - dr)
                                && isTree(tree, r + dc, c - dr)) count++;
                    }
                }
            }
        }
        return count;
    }

    static boolean isTree(boolean[][] tree, int r, int c) {
        return r >= 0 && r < tree.length && c >= 0 && c < tree[r].length && tree[r][c];
    }
}
