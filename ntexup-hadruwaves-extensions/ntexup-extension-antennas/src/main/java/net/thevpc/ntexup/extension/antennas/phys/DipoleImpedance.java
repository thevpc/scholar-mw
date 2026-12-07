package net.thevpc.ntexup.extension.antennas.phys;

/**
 * Thin-wire center-fed dipole input impedance, used by the Smith-chart
 * integration of the antennas extension.
 *
 * <p>The model is the classical induced-EMF sinusoidal-current result. It is
 * accurate enough for the course demonstration in the 0.3λ–1.2λ range; below
 * 0.3λ a short-dipole approximation is used so the locus does not become
 * non-physical. The model is deliberately independent from the drawing code and
 * can be replaced by a MoM/measured sweep later.</p>
 */
public final class DipoleImpedance {

    private static final double ETA = 376.730313668;
    private static final double EULER = 0.5772156649015329;

    private DipoleImpedance() {
    }

    /**
     * @param lengthWavelengths total dipole length in wavelengths
     * @param wireRadiusWavelengths wire radius in wavelengths (short-dipole branch)
     * @return absolute input impedance in ohms
     */
    public static Complex2 inputImpedance(double lengthWavelengths, double wireRadiusWavelengths) {
        double L = Math.max(1e-4, lengthWavelengths);
        if (L < 0.3) {
            double a = Math.max(1e-6, wireRadiusWavelengths);
            double R = 20.0 * Math.PI * Math.PI * L * L;
            double X = -120.0 * (Math.log(2.0 * L / a) - 1.0);
            return new Complex2(R, X);
        }
        double kh = 2.0 * Math.PI * L;
        double R = ETA / (2.0 * Math.PI) * (
                EULER + Math.log(kh) - Ci(kh)
                        + 0.5 * Math.sin(kh) * (Si(2.0 * kh) - 2.0 * Si(kh))
                        + 0.5 * Math.cos(kh) * (EULER + Math.log(kh / 2.0) + Ci(2.0 * kh) - 2.0 * Ci(kh))
        );
        double X = ETA / (4.0 * Math.PI) * (
                2.0 * Si(kh)
                        + Math.cos(kh) * (2.0 * Si(kh) - Si(2.0 * kh))
                        - Math.sin(kh) * (2.0 * Ci(kh) - Ci(2.0 * kh))
        );
        if (R < 0.01) {
            R = 0.01;
        }
        return new Complex2(R, X);
    }

    public static Complex2 inputImpedance(double lengthWavelengths) {
        return inputImpedance(lengthWavelengths, 0.002);
    }

    /** Sine integral Si(x). */
    static double Si(double x) {
        if (Math.abs(x) < 1e-12) {
            return 0;
        }
        if (Math.abs(x) < 8) {
            double sum = 0;
            double term = x;
            int n = 0;
            while (Math.abs(term) > 1e-14) {
                sum += term;
                n++;
                term *= -x * x / ((2.0 * n) * (2.0 * n + 1.0));
            }
            return sum;
        }
        double f = 1.0 - 2.0 / (x * x) + 24.0 / Math.pow(x, 4) - 720.0 / Math.pow(x, 6);
        double g = 1.0 / x - 6.0 / Math.pow(x, 3) + 120.0 / Math.pow(x, 5) - 5040.0 / Math.pow(x, 7);
        return Math.PI / 2.0 - Math.cos(x) * g - Math.sin(x) * f;
    }

    /** Cosine integral Ci(x), x > 0. */
    static double Ci(double x) {
        double ax = Math.abs(x);
        if (ax < 1e-12) {
            return -Double.MAX_VALUE;
        }
        if (ax < 8) {
            double sum = EULER + Math.log(ax);
            double term = 1.0;
            for (int n = 1; n < 100; n++) {
                term *= -x * x / ((2.0 * n - 1.0) * (2.0 * n));
                double add = term / (2.0 * n);
                sum += add;
                if (Math.abs(add) < 1e-14) {
                    break;
                }
            }
            return sum;
        }
        double f = 1.0 - 2.0 / (x * x) + 24.0 / Math.pow(x, 4) - 720.0 / Math.pow(x, 6);
        double g = 1.0 / x - 6.0 / Math.pow(x, 3) + 120.0 / Math.pow(x, 5) - 5040.0 / Math.pow(x, 7);
        return Math.sin(x) * g - Math.cos(x) * f;
    }
}
