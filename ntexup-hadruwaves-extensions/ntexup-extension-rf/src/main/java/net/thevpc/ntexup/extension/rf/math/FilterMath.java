package net.thevpc.ntexup.extension.rf.math;

/**
 * Butterworth / Chebyshev filter attenuation used by the filter components.
 */
public final class FilterMath {

    private FilterMath() {
    }

    public static double attenuationDb(String type, String response, int order, double f0, double bw,
                                       double rippleDb, double f) {
        if (!(f > 0) || !(f0 > 0)) {
            return 120;
        }
        double omega = omega(type, f0, bw, f);
        double power;
        if ("chebyshev".equalsIgnoreCase(response)) {
            double eps2 = Math.pow(10, rippleDb / 10.0) - 1.0;
            double t = chebyshev(order, omega);
            power = 1.0 / (1.0 + eps2 * t * t);
        } else {
            power = 1.0 / (1.0 + Math.pow(Math.abs(omega), 2.0 * order));
        }
        return Math.max(0, -10.0 * Math.log10(Math.max(1e-30, power)));
    }

    public static double omega(String type, double f0, double bw, double f) {
        String t = type == null ? "lowpass" : type.toLowerCase(java.util.Locale.ROOT);
        return switch (t) {
            case "highpass", "high" -> f0 / f;
            case "bandpass", "band" -> (f * f - f0 * f0) / (f * Math.max(1e-9, bw));
            case "bandstop", "notch" -> (f * Math.max(1e-9, bw)) / Math.max(1e-12, f * f - f0 * f0);
            default -> f / f0;
        };
    }

    public static double chebyshev(int n, double x) {
        double ax = Math.abs(x);
        if (ax <= 1.0) {
            return Math.cos(n * Math.acos(x));
        }
        double ch = Math.cosh(n * Math.log(ax + Math.sqrt(ax * ax - 1.0)));
        return x < 0 && (n % 2 == 1) ? -ch : ch;
    }

    /** -3 dB (or ripple) cutoff angular position for reference. */
    public static double cutoff(String type, double f0, double bw) {
        return f0;
    }
}
