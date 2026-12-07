package net.thevpc.ntexup.extension.rf.math;

/**
 * Short/open stub formulas. Lengths are in wavelengths.
 *
 * <pre>
 *   short-circuited stub: b = -cot(2πl)
 *   open-circuited stub : b =  tan(2πl)
 * </pre>
 *
 * A shunt stub adds {@code jb} to the normalized admittance; a series stub adds
 * {@code jx} to the normalized impedance.
 */
public final class StubMath {

    /** Stub kind. */
    public enum StubType {
        SHORT, OPEN
    }

    private StubMath() {
    }

    public static double normalizedSusceptance(StubType type, double lengthWavelengths) {
        double a = 2.0 * Math.PI * lengthWavelengths;
        if (type == StubType.SHORT) {
            double s = Math.sin(a);
            if (Math.abs(s) < 1e-15) {
                return Double.POSITIVE_INFINITY;
            }
            return -Math.cos(a) / s;
        }
        double c = Math.cos(a);
        if (Math.abs(c) < 1e-15) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.sin(a) / c;
    }

    /**
     * Shortest non-negative stub length in {@code [0, 0.5)} giving the requested
     * normalized susceptance. If the requested susceptance is infinite the limit
     * length is returned ({@code 0} for a short, {@code 0.25} for an open stub).
     */
    public static double lengthForSusceptance(StubType type, double b) {
        if (Double.isInfinite(b) || Double.isNaN(b)) {
            return type == StubType.SHORT ? 0.0 : 0.25;
        }
        double theta;
        if (type == StubType.SHORT) {
            // -cot(theta) = b  =>  tan(theta) = -1/b
            if (Math.abs(b) < 1e-300) {
                theta = Math.PI / 2.0;
            } else {
                theta = Math.atan(-1.0 / b);
            }
        } else {
            // tan(theta) = b
            if (Math.abs(b) < 1e-300) {
                return 0.0;
            }
            theta = Math.atan(b);
        }
        double l = theta / (2.0 * Math.PI);
        l = l % 0.5;
        if (l < 0) {
            l += 0.5;
        }
        return l;
    }

    public static double lengthForSusceptance(StubType type, Complex b) {
        return lengthForSusceptance(type, b.im());
    }

    /** Series stub reactance, same formulas as the shunt susceptance. */
    public static double normalizedReactance(StubType type, double lengthWavelengths) {
        return normalizedSusceptance(type, lengthWavelengths);
    }

    public static double lengthForReactance(StubType type, double x) {
        return lengthForSusceptance(type, x);
    }
}
