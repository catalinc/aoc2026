import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Day 7: Lava Flows.
 * Run from this directory with: java Day7.java [optional/input/path]
 */
public class Day7 {
    record Point(BigDecimal x, BigDecimal y) {
        Point plus(Point o) { return new Point(x.add(o.x), y.add(o.y)); }
        Point times(BigDecimal k) { return new Point(x.multiply(k), y.multiply(k)); }
        Point over(BigDecimal k) { return new Point(x.divide(k), y.divide(k)); } // k is 1 or 2: always exact
        @Override public String toString() { return fmt(x) + "," + fmt(y); }
    }

    static final Point ORIGIN = new Point(BigDecimal.ZERO, BigDecimal.ZERO);

    /**
     * One instruction as a linear equation:  sum(coef * location) = constant, applied to x and y alike.
     *   "A is at p"           ->  A = p
     *   "B is d from A"       ->  B - A = d
     *   "C is between A and B" ->  2C - A - B = 0
     */
    record Equation(Map<String, BigDecimal> terms, Point constant) {}

    static final Pattern AT = Pattern.compile("([A-Z]+) is at (-?\\d+),(-?\\d+)");
    static final Pattern OFFSET = Pattern.compile("([A-Z]+) is ([+-]\\d+),([+-]\\d+) from ([A-Z]+)");
    static final Pattern BETWEEN = Pattern.compile("([A-Z]+) is between ([A-Z]+) and ([A-Z]+)");
    static final BigDecimal ONE = BigDecimal.ONE, TWO = BigDecimal.TWO, MINUS_ONE = ONE.negate();

    public static void main(String[] args) {
        List<Equation> equations = parse(Aoc.lines(7, args));

        long t = System.nanoTime();
        Map<String, Point> known = solve(equations);
        Aoc.answer("Part 1", lookup(known, "SHOVEL"), t);
        if (equations.stream().anyMatch(e -> e.terms().containsKey("X"))) { // the part 1 example has no X
            Aoc.answer("Part 2", lookup(known, "X"), t);
        }
    }

    static Point lookup(Map<String, Point> known, String name) {
        Point p = known.get(name);
        if (p == null) throw new IllegalStateException("Instructions don't determine " + name);
        return p;
    }

    /**
     * Every location the instructions pin down. A quick pass (propagate) handles equations with one
     * unknown; exact elimination over the rest finds locations that only follow from combining several
     * equations, such as X when it is only ever mentioned alongside other unknowns.
     */
    static Map<String, Point> solve(List<Equation> equations) {
        Map<String, Point> known = new HashMap<>();
        propagate(equations, known);
        eliminate(equations, known);
        return known;
    }

    /**
     * Repeatedly solves every equation that has exactly one unknown location left, until nothing changes.
     * This works backwards too: knowing a midpoint and one end gives the other end. Equations whose
     * locations are all known are checked, so contradictory instructions are reported rather than ignored.
     */
    static void propagate(List<Equation> equations, Map<String, Point> known) {
        boolean progress = true;
        while (progress) {
            progress = false;
            for (Equation eq : equations) {
                String unknown = null;
                int unknowns = 0;
                Point rest = eq.constant(); // constant minus the known terms
                for (var term : eq.terms().entrySet()) {
                    Point p = known.get(term.getKey());
                    if (p == null) { unknown = term.getKey(); unknowns++; }
                    else rest = rest.plus(p.times(term.getValue().negate()));
                }
                if (unknowns == 1) {
                    known.put(unknown, rest.over(eq.terms().get(unknown)));
                    progress = true;
                } else if (unknowns == 0 && (rest.x().signum() != 0 || rest.y().signum() != 0)) {
                    throw new IllegalStateException("Contradictory instruction: " + eq);
                }
            }
        }
    }

    /** Exact fraction p/q with q > 0, kept in lowest terms. */
    record Frac(BigInteger p, BigInteger q) {
        static final Frac ZERO = new Frac(BigInteger.ZERO, BigInteger.ONE);
        static Frac of(BigDecimal d) {
            BigInteger q = BigInteger.TEN.pow(Math.max(d.scale(), 0));
            return make(d.multiply(new BigDecimal(q)).toBigIntegerExact(), q);
        }
        static Frac make(BigInteger p, BigInteger q) {
            if (q.signum() < 0) { p = p.negate(); q = q.negate(); }
            BigInteger g = p.gcd(q);
            return g.signum() == 0 || g.equals(BigInteger.ONE) ? new Frac(p, q) : new Frac(p.divide(g), q.divide(g));
        }
        Frac sub(Frac o) { return make(p.multiply(o.q).subtract(o.p.multiply(q)), q.multiply(o.q)); }
        Frac mul(Frac o) { return make(p.multiply(o.p), q.multiply(o.q)); }
        Frac div(Frac o) { return make(p.multiply(o.q), q.multiply(o.p)); }
        boolean isZero() { return p.signum() == 0; }
        BigDecimal toDecimal() { return new BigDecimal(p).divide(new BigDecimal(q)); } // throws if not a finite decimal
    }

    /** A row of the elimination: sum(coef * location) = (cx, cy). */
    record Row(Map<String, Frac> coef, Frac[] c) {
        /** this -= k * other */
        void subtract(Frac k, Row other) {
            for (var e : other.coef.entrySet()) {
                Frac v = coef.getOrDefault(e.getKey(), Frac.ZERO).sub(k.mul(e.getValue()));
                if (v.isZero()) coef.remove(e.getKey()); else coef.put(e.getKey(), v);
            }
            for (int i = 0; i < 2; i++) c[i] = c[i].sub(k.mul(other.c[i]));
        }
    }

    /**
     * Gauss-Jordan elimination on the equations that still have unknowns, keeping every pivot row free of
     * all other pivots. A location is determined exactly when its pivot row has no other terms left
     * (if any combination of equations fixes it, the fully reduced form shows that).
     */
    static void eliminate(List<Equation> equations, Map<String, Point> known) {
        Map<String, Row> pivots = new LinkedHashMap<>();
        for (Equation eq : equations) {
            Row row = new Row(new HashMap<>(), new Frac[] {Frac.of(eq.constant().x()), Frac.of(eq.constant().y())});
            for (var t : eq.terms().entrySet()) {
                Frac k = Frac.of(t.getValue());
                Point p = known.get(t.getKey());
                if (p == null) row.coef().put(t.getKey(), k);
                else { row.c()[0] = row.c()[0].sub(k.mul(Frac.of(p.x()))); row.c()[1] = row.c()[1].sub(k.mul(Frac.of(p.y()))); }
            }
            if (row.coef().isEmpty()) continue; // already checked by propagate
            for (String v : List.copyOf(row.coef().keySet())) {
                Row p = pivots.get(v);
                Frac k = row.coef().get(v);
                if (p != null && k != null) row.subtract(k, p);
            }
            if (row.coef().isEmpty()) {
                if (!row.c()[0].isZero() || !row.c()[1].isZero()) throw new IllegalStateException("Contradictory instruction: " + eq);
                continue;
            }
            String pv = row.coef().keySet().iterator().next();
            Frac lead = row.coef().get(pv);
            row.coef().replaceAll((k, v) -> v.div(lead));
            for (int i = 0; i < 2; i++) row.c()[i] = row.c()[i].div(lead);
            for (Row other : pivots.values()) {
                Frac k = other.coef().get(pv);
                if (k != null) other.subtract(k, row);
            }
            pivots.put(pv, row);
        }
        for (var e : pivots.entrySet()) {
            Row r = e.getValue();
            if (r.coef().keySet().equals(Set.of(e.getKey()))) {
                known.put(e.getKey(), new Point(r.c()[0].toDecimal(), r.c()[1].toDecimal()));
            }
        }
    }

    static List<Equation> parse(List<String> lines) {
        List<Equation> equations = new ArrayList<>();
        for (String line : lines) {
            Matcher m;
            Map<String, BigDecimal> terms = new LinkedHashMap<>();
            Point constant = ORIGIN;
            if ((m = AT.matcher(line)).matches()) {
                terms.put(m.group(1), ONE);
                constant = new Point(new BigDecimal(m.group(2)), new BigDecimal(m.group(3)));
            } else if ((m = OFFSET.matcher(line)).matches()) {
                terms.put(m.group(1), ONE);
                terms.merge(m.group(4), MINUS_ONE, BigDecimal::add);
                constant = new Point(new BigDecimal(m.group(2)), new BigDecimal(m.group(3)));
            } else if ((m = BETWEEN.matcher(line)).matches()) {
                terms.put(m.group(1), TWO);
                terms.merge(m.group(2), MINUS_ONE, BigDecimal::add);
                terms.merge(m.group(3), MINUS_ONE, BigDecimal::add);
            } else {
                throw new IllegalArgumentException("Unrecognised instruction: " + line);
            }
            terms.values().removeIf(c -> c.signum() == 0); // e.g. "A is between A and A"
            equations.add(new Equation(terms, constant));
        }
        return equations;
    }

    /** Whole numbers print without a decimal point. */
    static String fmt(BigDecimal v) {
        BigDecimal s = v.stripTrailingZeros();
        return s.scale() <= 0 ? s.toBigIntegerExact().toString() : s.toPlainString();
    }
}
