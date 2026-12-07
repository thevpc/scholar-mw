package net.thevpc.ntexup.extension.rf.math;

/**
 * Standard Smith-chart conversions.
 *
 * <p>All methods work with normalized values unless the method name says
 * otherwise. The physical reflection coefficient plane is used everywhere:</p>
 *
 * <pre>
 *   Γ_z = (z - 1) / (z + 1)
 *   z   = (1 + Γ) / (1 - Γ)
 *   Γ_y = (y - 1) / (y + 1)
 *   y   = (1 - Γ_y) / (1 + Γ_y)
 *   Γ_y = -Γ_z(1/y)          (admittance is the 180° rotated grid)
 * </pre>
 */
public final class SmithConversions {

    private SmithConversions() {
    }

    public static Complex gammaFromZ(Complex z) {
        if (z.isInfinite() && !z.isNaN()) {
            return Complex.ONE;
        }
        return z.sub(Complex.ONE).div(z.add(Complex.ONE));
    }

    public static Complex zFromGamma(Complex gamma) {
        Complex den = Complex.ONE.sub(gamma);
        if (den.abs() < 1e-300) {
            return Complex.INF;
        }
        return Complex.ONE.add(gamma).div(den);
    }

    /**
     * Physical reflection coefficient of an admittance: {@code (1-y)/(1+y)}.
     * This is the negative of the admittance-plane Γ.
     */
    public static Complex gammaFromY(Complex y) {
        if (y.isInfinite() && !y.isNaN()) {
            return new Complex(-1, 0);
        }
        return Complex.ONE.sub(y).div(Complex.ONE.add(y));
    }

    public static Complex yFromGamma(Complex gamma) {
        Complex den = Complex.ONE.add(gamma);
        if (den.abs() < 1e-300) {
            return Complex.INF;
        }
        return Complex.ONE.sub(gamma).div(den);
    }

    /** Alias for {@link #yFromGamma(Complex)}. */
    public static Complex yFromPosition(Complex gamma) {
        return yFromGamma(gamma);
    }

    /** Alias for {@link #zFromGamma(Complex)}; the chart position is the physical Γ. */
    public static Complex zFromPosition(Complex gamma) {
        return zFromGamma(gamma);
    }

    public static Complex zFromY(Complex y) {
        return y.inv();
    }

    public static Complex yFromZ(Complex z) {
        return z.inv();
    }

    // ---------------------------------------------------------------- normalization

    public static Complex normalizeZ(Complex zAbsolute, double z0) {
        requirePositive(z0);
        return zAbsolute.div(z0);
    }

    public static Complex denormalizeZ(Complex zNormalized, double z0) {
        requirePositive(z0);
        return zNormalized.mul(z0);
    }

    public static Complex normalizeY(Complex yAbsolute, double z0) {
        requirePositive(z0);
        return yAbsolute.mul(z0);
    }

    public static Complex denormalizeY(Complex yNormalized, double z0) {
        requirePositive(z0);
        return yNormalized.div(z0);
    }

    // ---------------------------------------------------------------- scalar metrics

    /** VSWR from a reflection coefficient. */
    public static double vswr(Complex gamma) {
        return vswr(gamma.abs());
    }

    public static double vswr(double gammaAbs) {
        double a = Math.min(1.0, Math.max(0.0, Math.abs(gammaAbs)));
        if (a >= 1.0) {
            return Double.POSITIVE_INFINITY;
        }
        return (1.0 + a) / (1.0 - a);
    }

    /** Reflection coefficient magnitude for a given VSWR. */
    public static double gammaAbsFromVswr(double vswr) {
        if (!(vswr >= 1.0) || Double.isInfinite(vswr)) {
            return 1.0;
        }
        return (vswr - 1.0) / (vswr + 1.0);
    }

    /** Return loss in dB (positive number, +∞ for a perfect match). */
    public static double returnLossDb(double gammaAbs) {
        double a = Math.abs(gammaAbs);
        if (a <= 0) {
            return Double.POSITIVE_INFINITY;
        }
        return -20.0 * Math.log10(a);
    }

    public static double returnLossDb(Complex gamma) {
        return returnLossDb(gamma.abs());
    }

    /** Mismatch loss in dB (0 for a perfect match). */
    public static double mismatchLossDb(double gammaAbs) {
        double a2 = Math.min(1.0, Math.abs(gammaAbs) * Math.abs(gammaAbs));
        return -10.0 * Math.log10(Math.max(1e-300, 1.0 - a2));
    }

    public static double mismatchLossDb(Complex gamma) {
        return mismatchLossDb(gamma.abs());
    }

    public static double reflectionPhaseDeg(Complex gamma) {
        return Math.toDegrees(gamma.arg());
    }

    /** Normalized load resistance seen at the voltage maximum of a VSWR circle. */
    public static double rMaxFromVswr(double vswr) {
        return vswr;
    }

    /** Normalized load resistance seen at the voltage minimum of a VSWR circle. */
    public static double rMinFromVswr(double vswr) {
        if (Double.isInfinite(vswr) || vswr <= 1.0) {
            return 0.0;
        }
        return 1.0 / vswr;
    }

    private static void requirePositive(double z0) {
        if (!(z0 > 0) || !Double.isFinite(z0)) {
            throw new IllegalArgumentException("z0 must be a positive finite number: " + z0);
        }
    }
}
