package net.thevpc.ntexup.extension.rf.math;

/**
 * Microwave amplifier design math used by the Smith-chart layer components:
 * stability circles, unilateral gain circles and constant-noise circles.
 *
 * <p>Gain circles use the standard unilateral approximation (S12 = 0); the
 * component docs state this explicitly. Stability/noise formulas are the
 * textbook ones.</p>
 */
public final class AmplifierMath {

    public static final class Circle {
        public final double cx;
        public final double cy;
        public final double r;

        public Circle(double cx, double cy, double r) {
            this.cx = cx;
            this.cy = cy;
            this.r = Math.abs(r);
        }
    }

    private static final double EPS = 1e-15;

    private AmplifierMath() {
    }

    public static Complex delta(Complex s11, Complex s12, Complex s21, Complex s22) {
        return s11.mul(s22).sub(s12.mul(s21));
    }

    /** Rollett stability factor. */
    public static double k(Complex s11, Complex s12, Complex s21, Complex s22) {
        Complex d = delta(s11, s12, s21, s22);
        double den = 2.0 * s12.mul(s21).abs();
        if (den < EPS) {
            return Double.POSITIVE_INFINITY;
        }
        return (1.0 - s11.abs2() - s22.abs2() + d.abs2()) / den;
    }

    /** μ stability measure (mu > 1 means unconditionally stable). */
    public static double mu(Complex s11, Complex s12, Complex s21, Complex s22) {
        Complex d = delta(s11, s12, s21, s22);
        double den = s22.sub(d.mul(s11.conj())).abs() + s12.mul(s21).abs();
        return den < EPS ? Double.POSITIVE_INFINITY : (1.0 - s11.abs2()) / den;
    }

    public static Circle loadStabilityCircle(Complex s11, Complex s12, Complex s21, Complex s22) {
        Complex d = delta(s11, s12, s21, s22);
        double den = s22.abs2() - d.abs2();
        if (Math.abs(den) < EPS) {
            return new Circle(0, 0, 1e9);
        }
        Complex c = s22.sub(d.mul(s11.conj())).conj().div(den);
        double r = s12.mul(s21).abs() / Math.abs(den);
        return new Circle(c.re(), c.im(), r);
    }

    public static Circle sourceStabilityCircle(Complex s11, Complex s12, Complex s21, Complex s22) {
        Complex d = delta(s11, s12, s21, s22);
        double den = s11.abs2() - d.abs2();
        if (Math.abs(den) < EPS) {
            return new Circle(0, 0, 1e9);
        }
        Complex c = s11.sub(d.mul(s22.conj())).conj().div(den);
        double r = s12.mul(s21).abs() / Math.abs(den);
        return new Circle(c.re(), c.im(), r);
    }

    /** Maximum unilateral transducer gain |S21|² / ((1-|S11|²)(1-|S22|²)). */
    public static double maxUnilateralGain(Complex s11, Complex s21, Complex s22) {
        double den = (1.0 - s11.abs2()) * (1.0 - s22.abs2());
        return den <= EPS ? Double.POSITIVE_INFINITY : s21.abs2() / den;
    }

    public static double maxUnilateralGainDb(Complex s11, Complex s21, Complex s22) {
        double g = maxUnilateralGain(s11, s21, s22);
        return Double.isInfinite(g) ? Double.POSITIVE_INFINITY : 10.0 * Math.log10(g);
    }

    /**
     * Constant operating-gain circle for the source (Γ_S) or load (Γ_L).
     * Uses the unilateral approximation.
     *
     * @param gainDb desired gain in dB
     * @param load   true for a load circle, false for a source circle
     */
    public static Circle gainCircle(Complex s11, Complex s21, Complex s22, double gainDb, boolean load) {
        double g = Math.pow(10.0, gainDb / 10.0) / Math.max(EPS, s21.abs2());
        Complex s = load ? s22 : s11;
        double s2 = s.abs2();
        double den = 1.0 - (1.0 - g) * s2;
        if (Math.abs(den) < EPS || g > 1.0) {
            return new Circle(0, 0, 0);
        }
        Complex c = s.conj().mul(g).div(den);
        double r = Math.sqrt(Math.max(0, 1.0 - g)) * (1.0 - s2) / Math.abs(den);
        return new Circle(c.re(), c.im(), r);
    }

    /**
     * Constant noise-figure circle for the source reflection coefficient.
     *
     * @param fMin     minimum noise factor (linear, not dB)
     * @param rn       equivalent noise resistance normalized to Z0
     * @param gammaOpt optimum source reflection coefficient
     * @param f        desired noise factor (linear)
     */
    public static Circle noiseCircle(double fMin, double rn, Complex gammaOpt, double f) {
        double n = (f - fMin) * Complex.ONE.add(gammaOpt).abs2() / Math.max(EPS, 4.0 * rn);
        if (n <= 0) {
            return new Circle(gammaOpt.re(), gammaOpt.im(), 0);
        }
        double den = 1.0 + n;
        Complex c = gammaOpt.div(den);
        double r = Math.sqrt(n * n + n * (1.0 - gammaOpt.abs2())) / den;
        return new Circle(c.re(), c.im(), r);
    }

    public static double noiseFigureDb(double fMinDb, double rn, Complex gammaOpt, Complex gammaS) {
        double fMin = Math.pow(10.0, fMinDb / 10.0);
        double f = fMin + 4.0 * rn * gammaS.sub(gammaOpt).abs2()
                / Math.max(EPS, (1.0 - gammaS.abs2()) * Complex.ONE.add(gammaOpt).abs2());
        return 10.0 * Math.log10(Math.max(EPS, f));
    }
}
