package net.thevpc.ntexup.extension.rf.math;

import java.util.ArrayList;
import java.util.List;

/**
 * Transmission-line and lumped matching solvers. Every solver returns all
 * solutions together with the intermediate points needed by the animation
 * scenarios.
 */
public final class MatchingSolvers {

    public enum StubPosition {
        SHUNT, SERIES
    }

    private MatchingSolvers() {
    }

    // ================================================================ single stub

    /**
     * Single-stub matching. {@code load} is the normalized admittance for a shunt
     * stub ({@code position=SHUNT}) or the normalized impedance for a series stub
     * ({@code position=SERIES}). Both cases are the same analytic problem: rotate
     * the complex value toward the generator until its real part is 1, then add
     * the opposite imaginary part.
     *
     * @return all distinct solutions, sorted by increasing distance {@code d}
     */
    public static List<SingleStubSolution> singleStub(Complex load, StubPosition position, StubMath.StubType stubType) {
        List<SingleStubSolution> out = new ArrayList<>();
        if (load == null || !load.isFinite()) {
            return out;
        }
        double g = load.re();
        double b = load.im();
        double matchedEps = 1e-12;
        if (Math.abs(g - 1.0) < matchedEps && Math.abs(b) < matchedEps) {
            // Already matched: any d works. Return the trivial d=0 solution.
            out.add(solution(1, 0.0, load, 0.0, position, stubType, load));
            return out;
        }
        if (Math.abs(g) < 1e-300) {
            // Re=0 for every d: a shunt stub cannot match y=0, a series stub cannot
            // match z=0. (The dual cases z=∞ / y=∞ are handled by the caller's
            // normalization; the analytic limit has no finite solution.)
            return out;
        }

        // Re[(load + j t)/(1 + j load t)] = 1  =>  A t^2 + B t + C = 0
        double A = g - (b * b + g * g);
        double B = 2.0 * b;
        double C = g - 1.0;

        List<Double> ts = new ArrayList<>();
        if (Math.abs(A) < 1e-14) {
            if (Math.abs(B) < 1e-14) {
                return out;
            }
            ts.add(-C / B);
        } else {
            double disc = B * B - 4.0 * A * C;
            if (disc < -1e-12) {
                return out;
            }
            if (disc < 0) {
                disc = 0;
            }
            double sq = Math.sqrt(disc);
            ts.add((-B + sq) / (2.0 * A));
            ts.add((-B - sq) / (2.0 * A));
        }
        // The root t = ∞ (d = λ/4) is lost when the quadratic degenerates on t².
        if (Math.abs(A) < 1e-14 && Math.abs(B) < 1e-14) {
            ts.add(Double.POSITIVE_INFINITY);
        }

        List<Double> ds = new ArrayList<>();
        for (Double t : ts) {
            double d;
            if (Double.isInfinite(t)) {
                d = 0.25;
            } else if (Double.isNaN(t)) {
                continue;
            } else {
                d = Math.atan(t) / (2.0 * Math.PI);
                d = d % 0.5;
                if (d < 0) {
                    d += 0.5;
                }
            }
            boolean close = false;
            for (double e : ds) {
                if (Math.abs(e - d) < 1e-9) {
                    close = true;
                    break;
                }
            }
            if (!close) {
                ds.add(d);
            }
        }
        java.util.Collections.sort(ds);
        int index = 1;
        for (double d : ds) {
            Complex atD = TransmissionLine.zIn(load, d);
            if (Math.abs(atD.re() - 1.0) > 1e-6) {
                continue;
            }
            double add = -atD.im();
            out.add(solution(index++, d, atD, add, position, stubType, atD.add(new Complex(0, add))));
        }
        return out;
    }

    private static SingleStubSolution solution(int index, double d, Complex atD, double add,
                                               StubPosition position, StubMath.StubType stubType,
                                               Complex finalValue) {
        double length = position == StubPosition.SHUNT
                ? StubMath.lengthForSusceptance(stubType, add)
                : StubMath.lengthForReactance(stubType, add);
        return new SingleStubSolution(index, d, atD, add, length, stubType, position, finalValue);
    }

    // ================================================================ double stub

    public static DoubleStubResult doubleStub(Complex load, double d1, double s,
                                              StubPosition position, StubMath.StubType stubType) {
        List<DoubleStubSolution> solutions = new ArrayList<>();
        double g = load == null ? Double.NaN : load.re();
        double sin = Math.sin(2.0 * Math.PI * s);
        double gMax = Math.abs(sin) < 1e-12 ? Double.POSITIVE_INFINITY : 1.0 / (sin * sin);

        double auxAngle = 4.0 * Math.PI * s;
        double c0 = position == StubPosition.SHUNT ? -0.5 : 0.5;
        Complex auxCenter = new Complex(c0 * Math.cos(auxAngle), c0 * Math.sin(auxAngle));
        double auxRadius = 0.5;

        if (load == null || !load.isFinite()) {
            return new DoubleStubResult(true, solutions, g, gMax, auxCenter, auxRadius, d1, s, position,
                    "invalid load", suggestedD1(load, d1, s, position));
        }

        Complex atStub1 = TransmissionLine.zIn(load, d1);
        double g1 = atStub1.re();

        if (Math.abs(sin) < 1e-12) {
            // s = 0 or λ/2: the auxiliary circle is the Re=1 circle itself.
            if (Math.abs(g1 - 1.0) < 1e-9) {
                double add1 = -atStub1.im();
                Complex after1 = atStub1.add(new Complex(0, add1));
                solutions.add(doubleSolution(1, d1, s, atStub1, add1, after1, after1, 0.0,
                        position, stubType, after1));
            } else {
                return new DoubleStubResult(true, solutions, g1, gMax, auxCenter, auxRadius, d1, s, position,
                        "stub spacing 0 or λ/2 requires Re(value)=1 at the first stub plane", d1);
            }
            return new DoubleStubResult(false, solutions, g1, gMax, auxCenter, auxRadius, d1, s, position,
                    null, d1);
        }

        double t = Math.tan(2.0 * Math.PI * s);
        double D = g1 + g1 * (1.0 - g1) * t * t;
        if (g1 <= 0 || D < -1e-12) {
            String msg = String.format(java.util.Locale.ROOT,
                    "forbidden region: g1=%.6f > gMax=%.6f (no solution for s=%.6f λ)",
                    g1, gMax, s);
            return new DoubleStubResult(true, solutions, g1, gMax, auxCenter, auxRadius, d1, s, position,
                    msg, suggestedD1(load, d1, s, position));
        }
        if (D < 0) {
            D = 0;
        }
        double sq = Math.sqrt(D);
        double[] totals = {(1.0 - sq) / t, (1.0 + sq) / t};

        int index = 1;
        for (double totalB : totals) {
            double add1 = totalB - atStub1.im();
            Complex after1 = atStub1.add(new Complex(0, add1));
            Complex atStub2 = TransmissionLine.zIn(after1, s);
            if (Math.abs(atStub2.re() - 1.0) > 1e-6) {
                continue;
            }
            double add2 = -atStub2.im();
            Complex finalValue = atStub2.add(new Complex(0, add2));
            solutions.add(doubleSolution(index++, d1, s, atStub1, add1, after1, atStub2, add2,
                    position, stubType, finalValue));
        }
        return new DoubleStubResult(false, solutions, g1, gMax, auxCenter, auxRadius, d1, s, position,
                solutions.isEmpty() ? "no numerical solution" : null, d1);
    }

    private static DoubleStubSolution doubleSolution(int index, double d1, double s,
                                                     Complex atStub1, double add1,
                                                     Complex afterStub1, Complex atStub2, double add2,
                                                     StubPosition position, StubMath.StubType stubType,
                                                     Complex finalValue) {
        double l1 = position == StubPosition.SHUNT
                ? StubMath.lengthForSusceptance(stubType, add1)
                : StubMath.lengthForReactance(stubType, add1);
        double l2 = position == StubPosition.SHUNT
                ? StubMath.lengthForSusceptance(stubType, add2)
                : StubMath.lengthForReactance(stubType, add2);
        return new DoubleStubSolution(index, d1, s, atStub1, add1, afterStub1, atStub2, add2,
                l1, l2, stubType, position, finalValue);
    }

    private static Double suggestedD1(Complex load, double d1, double s, StubPosition position) {
        if (load == null) {
            return d1;
        }
        double sin = Math.sin(2.0 * Math.PI * s);
        if (Math.abs(sin) < 1e-12) {
            return d1;
        }
        double gMax = 1.0 / (sin * sin);
        for (int k = 1; k <= 200; k++) {
            for (int sign : new int[]{1, -1}) {
                double nd = d1 + sign * k * 0.0025;
                Complex at = TransmissionLine.zIn(load, nd);
                if (at.re() > 0 && at.re() <= gMax * 0.98) {
                    return nd;
                }
            }
        }
        return d1;
    }

    // ================================================================ quarter wave

    public static List<QuarterWaveSolution> quarterWave(Complex zLoad, double z0) {
        List<QuarterWaveSolution> out = new ArrayList<>();
        if (zLoad == null || !zLoad.isFinite() || !(z0 > 0)) {
            return out;
        }
        double r = zLoad.re();
        double x = zLoad.im();
        List<Double> ds = new ArrayList<>();
        if (Math.abs(x) < 1e-12) {
            ds.add(0.0);
            ds.add(0.25);
        } else {
            double A = x;
            double B = x * x + r * r - 1.0;
            double C = -x;
            double disc = B * B - 4.0 * A * C;
            if (disc < 0) {
                return out;
            }
            double sq = Math.sqrt(disc);
            double[] ts = {(-B + sq) / (2.0 * A), (-B - sq) / (2.0 * A)};
            for (double t : ts) {
                double d = Math.atan(t) / (2.0 * Math.PI);
                d = d % 0.5;
                if (d < 0) {
                    d += 0.5;
                }
                ds.add(d);
            }
        }
        ds.sort(Double::compare);
        int index = 1;
        for (double d : ds) {
            Complex zAt = TransmissionLine.zIn(zLoad, d);
            double rAt = zAt.re();
            if (Math.abs(zAt.im()) > 1e-7 || rAt <= 0) {
                continue;
            }
            double ztNorm = Math.sqrt(rAt);
            double ztAbs = z0 * ztNorm;
            out.add(new QuarterWaveSolution(index++, d, zAt, rAt, ztNorm, ztAbs, z0));
        }
        return out;
    }

    // ================================================================ L network

    /**
     * All feasible two-element L networks. Both element orders are tried and, for
     * each, the two sign solutions; each solution is labelled with the actual
     * element types (L/C) implied by the signs of the reactance/susceptance.
     */
    public static List<LNetworkSolution> lNetwork(Complex zLoad, double z0, double frequencyHz) {
        List<LNetworkSolution> out = new ArrayList<>();
        if (zLoad == null || !zLoad.isFinite() || !(z0 > 0) || !(frequencyHz > 0)) {
            return out;
        }
        Complex z = zLoad.div(z0);
        Complex y = z.inv();
        double r = z.re();
        double x = z.im();
        double g = y.re();
        double b = y.im();
        double omega = 2.0 * Math.PI * frequencyHz;

        // series first: r in (0, 1]
        if (r > 0 && r <= 1.0 + 1e-12) {
            double rad = r * (1.0 - r);
            if (rad < 0) {
                rad = 0;
            }
            double x1Abs = Math.sqrt(rad);
            double[] xs = {x1Abs, -x1Abs};
            for (double x1 : xs) {
                double xsStub = x1 - x;
                double bp = x1 / r;
                Node first = new Node(ElementPosition.SERIES, xsStub, z0, omega);
                Node second = new Node(ElementPosition.SHUNT, bp, z0, omega);
                Complex z1 = new Complex(r, x1);
                Complex gamma1 = SmithConversions.gammaFromZ(z1);
                out.add(new LNetworkSolution(ElementOrder.SERIES_FIRST, first.toElement(), second.toElement(),
                        gamma1, Complex.ZERO, zLoad, z0, frequencyHz));
            }
        }

        // shunt first: g in (0, 1]
        if (g > 0 && g <= 1.0 + 1e-12) {
            double rad = g * (1.0 - g);
            if (rad < 0) {
                rad = 0;
            }
            double b1Abs = Math.sqrt(rad);
            double[] bs = {b1Abs, -b1Abs};
            for (double b1 : bs) {
                double bp = b1 - b;
                double xsStub = b1 / g;
                Node first = new Node(ElementPosition.SHUNT, bp, z0, omega);
                Node second = new Node(ElementPosition.SERIES, xsStub, z0, omega);
                Complex y1 = new Complex(g, b1);
                Complex gamma1 = SmithConversions.gammaFromY(y1);
                out.add(new LNetworkSolution(ElementOrder.SHUNT_FIRST, first.toElement(), second.toElement(),
                        gamma1, Complex.ZERO, zLoad, z0, frequencyHz));
            }
        }
        return out;
    }

    /** Filter L-network solutions by a topology label such as {@code series-L+shunt-C}. */
    public static List<LNetworkSolution> filterTopology(List<LNetworkSolution> all, String topology) {
        if (topology == null || topology.trim().isEmpty() || "all".equalsIgnoreCase(topology.trim())) {
            return all;
        }
        String wanted = normalizeTopology(topology);
        List<LNetworkSolution> out = new ArrayList<>();
        for (LNetworkSolution s : all) {
            if (normalizeTopology(s.label()).equals(wanted)) {
                out.add(s);
            }
        }
        return out;
    }

    private static String normalizeTopology(String s) {
        return s == null ? "" : s.toLowerCase(java.util.Locale.ROOT)
                .replace(" ", "").replace("_", "").replace("-", "").replace("+", "")
                .replace("serial", "series");
    }

    public enum ElementOrder {
        SERIES_FIRST, SHUNT_FIRST
    }

    public enum ElementPosition {
        SERIES, SHUNT
    }

    public enum ElementType {
        INDUCTOR, CAPACITOR
    }

    /** One lumped element of an L network. */
    public static final class Element {
        private final ElementPosition position;
        private final ElementType type;
        private final double normalizedValue; // x (Ω/Ω) or b (S·Ω)
        private final double siValue;         // L in H or C in F

        public Element(ElementPosition position, ElementType type, double normalizedValue, double siValue) {
            this.position = position;
            this.type = type;
            this.normalizedValue = normalizedValue;
            this.siValue = siValue;
        }

        public ElementPosition position() {
            return position;
        }

        public ElementType type() {
            return type;
        }

        public double normalizedValue() {
            return normalizedValue;
        }

        /** Inductance in henry or capacitance in farad, depending on {@link #type()}. */
        public double siValue() {
            return siValue;
        }

        public String unit() {
            return type == ElementType.INDUCTOR ? "H" : "F";
        }

        public String shortLabel() {
            return (position == ElementPosition.SERIES ? "series " : "shunt ")
                    + (type == ElementType.INDUCTOR ? "L" : "C");
        }

        public String valueLabel() {
            if (type == ElementType.INDUCTOR) {
                return fmtSi(siValue) + " H";
            }
            return fmtSi(siValue) + " F";
        }
    }

    private static final class Node {
        final ElementPosition position;
        final double normalizedValue;
        final double siValue;

        Node(ElementPosition position, double normalizedValue, double z0, double omega) {
            this.position = position;
            this.normalizedValue = normalizedValue;
            if (position == ElementPosition.SERIES) {
                // X = x·Z0 ;  L = X/ω ;  C = -1/(ω X)
                double X = normalizedValue * z0;
                if (Math.abs(X) < 1e-18) {
                    this.siValue = 0;
                } else if (X > 0) {
                    this.siValue = X / omega;
                    this.type = ElementType.INDUCTOR;
                } else {
                    this.siValue = -1.0 / (omega * X);
                    this.type = ElementType.CAPACITOR;
                }
            } else {
                // B = b/Z0 ;  C = B/ω ;  L = -1/(ω B)
                double B = normalizedValue / z0;
                if (Math.abs(B) < 1e-18) {
                    this.siValue = 0;
                } else if (B > 0) {
                    this.siValue = B / omega;
                    this.type = ElementType.CAPACITOR;
                } else {
                    this.siValue = -1.0 / (omega * B);
                    this.type = ElementType.INDUCTOR;
                }
            }
            if (Math.abs(normalizedValue) < 1e-18) {
                this.type = ElementType.INDUCTOR;
            }
        }

        ElementType type;

        Element toElement() {
            return new Element(position, type, normalizedValue, siValue);
        }
    }

    private static String fmtSi(double v) {
        if (Math.abs(v) >= 1e-3 && Math.abs(v) < 1e3) {
            return String.format(java.util.Locale.ROOT, "%.4g", v);
        }
        return String.format(java.util.Locale.ROOT, "%.4g", v);
    }
}
