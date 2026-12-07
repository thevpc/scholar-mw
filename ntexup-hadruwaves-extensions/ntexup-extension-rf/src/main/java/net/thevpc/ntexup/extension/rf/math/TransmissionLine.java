package net.thevpc.ntexup.extension.rf.math;

/**
 * Lossless (and optionally lossy) transmission-line transforms.
 *
 * <p>{@code d} is always an electrical length in wavelengths. Moving toward the
 * generator rotates the reflection coefficient clockwise:</p>
 *
 * <pre>
 *   Γ(d) = Γ_L · e^{-j4πd}
 *   z_in = (z_L + j·tan(2πd)) / (1 + j·z_L·tan(2πd))
 * </pre>
 */
public final class TransmissionLine {

    private TransmissionLine() {
    }

    public static Complex rotateTowardGenerator(Complex gamma, double dWavelengths) {
        return gamma.mul(Complex.expJ(-4.0 * Math.PI * dWavelengths));
    }

    public static Complex rotateTowardLoad(Complex gamma, double dWavelengths) {
        return gamma.mul(Complex.expJ(4.0 * Math.PI * dWavelengths));
    }

    /**
     * Optional lossy line: adds an exponential decay. {@code attenuationNepersPerWavelength}
     * is the field attenuation per wavelength (0 = lossless).
     */
    public static Complex rotateTowardGenerator(Complex gamma, double dWavelengths,
                                                double attenuationNepersPerWavelength) {
        double a = Math.max(0, attenuationNepersPerWavelength);
        return gamma.mul(Math.exp(-4.0 * Math.PI * a * dWavelengths))
                .mul(Complex.expJ(-4.0 * Math.PI * dWavelengths));
    }

    /** Normalized input impedance at distance d toward the generator. */
    public static Complex zIn(Complex zL, double dWavelengths) {
        double angle = 2.0 * Math.PI * dWavelengths;
        double c = Math.cos(angle);
        if (Math.abs(c) < 1e-14) {
            // tan(2πd) is infinite at d = λ/4 + kλ/2: z_in = 1/z_L
            return zL.inv();
        }
        double t = Math.sin(angle) / c;
        // z_in = (z_L + j t) / (1 + j z_L t)
        Complex numerator = zL.add(new Complex(0, t));
        Complex denominator = new Complex(1.0 - zL.im() * t, zL.re() * t);
        return numerator.div(denominator);
    }

    /** Normalized input admittance at distance d toward the generator. */
    public static Complex yIn(Complex yL, double dWavelengths) {
        return zIn(yL, dWavelengths);
    }

    /** Convenience: reflection coefficient at the input of a line of length d. */
    public static Complex gammaIn(Complex zL, double dWavelengths) {
        return rotateTowardGenerator(SmithConversions.gammaFromZ(zL), dWavelengths);
    }

    /** Impedance form of the rotation, identical to {@link #zIn(Complex,double)}. */
    public static Complex zInFromGamma(Complex gammaL, double dWavelengths) {
        return SmithConversions.zFromGamma(rotateTowardGenerator(gammaL, dWavelengths));
    }

    /**
     * Distance in wavelengths toward the generator needed to rotate {@code from}
     * to {@code to} on the same VSWR circle. The result is in {@code [0, 0.5)}.
     */
    public static double distanceTowardGenerator(Complex from, Complex to) {
        double dPhi = normalizeAngle(from.arg() - to.arg());
        double d = dPhi / (4.0 * Math.PI);
        d = d % 0.5;
        if (d < 0) {
            d += 0.5;
        }
        return d;
    }

    /** Distance in wavelengths toward the load, in {@code [0, 0.5)}. */
    public static double distanceTowardLoad(Complex from, Complex to) {
        double dPhi = normalizeAngle(to.arg() - from.arg());
        double d = dPhi / (4.0 * Math.PI);
        d = d % 0.5;
        if (d < 0) {
            d += 0.5;
        }
        return d;
    }

    public static double normalizeAngle(double a) {
        double t = a % (2.0 * Math.PI);
        if (t > Math.PI) {
            t -= 2.0 * Math.PI;
        }
        if (t <= -Math.PI) {
            t += 2.0 * Math.PI;
        }
        return t;
    }

    /** Wavelengths toward generator -> degrees of Γ rotation (clockwise). */
    public static double toRotationDegrees(double dWavelengths) {
        return -720.0 * dWavelengths;
    }
}
