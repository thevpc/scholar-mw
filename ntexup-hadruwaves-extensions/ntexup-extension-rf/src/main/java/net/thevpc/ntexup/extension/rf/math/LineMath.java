package net.thevpc.ntexup.extension.rf.math;

/**
 * Closed-form transmission-line cross-section formulas used by the
 * microstrip/stripline/coax calculator components.
 *
 * <p>Microstrip: Hammerstad-Jensen; stripline: zero-thickness approximation;
 * coax: exact TEM formula. Lengths are in the same unit (mm is used by the
 * components), permittivity is relative.</p>
 */
public final class LineMath {

    private LineMath() {
    }

    public static double microstripEeff(double w, double h, double er) {
        double u = Math.max(1e-9, w / Math.max(1e-9, h));
        double e = (er + 1) / 2.0 + (er - 1) / 2.0 * (1.0 / Math.sqrt(1.0 + 12.0 / u));
        if (u < 1) {
            e += 0.04 * (1 - u) * (1 - u);
        }
        return e;
    }

    public static double microstripZ0(double w, double h, double er) {
        double u = Math.max(1e-9, w / Math.max(1e-9, h));
        double ee = microstripEeff(w, h, er);
        if (u <= 1) {
            return 60.0 / Math.sqrt(ee) * Math.log(8.0 / u + u / 4.0);
        }
        return 120.0 * Math.PI / (Math.sqrt(ee) * (u + 1.393 + 0.667 * Math.log(u + 1.444)));
    }

    /** Width for a target Z0 (binary search, useful for design examples). */
    public static double microstripWidth(double z0, double h, double er) {
        double lo = 1e-4 * h;
        double hi = 100 * h;
        for (int i = 0; i < 100; i++) {
            double mid = (lo + hi) / 2.0;
            double z = microstripZ0(mid, h, er);
            if (z > z0) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return (lo + hi) / 2.0;
    }

    public static double striplineZ0(double w, double h, double er) {
        double u = Math.max(1e-9, w / Math.max(1e-9, h));
        return 30.0 * Math.PI / Math.sqrt(er) / (u / 2.0 + 0.441);
    }

    public static double coaxZ0(double a, double b, double er) {
        return 60.0 / Math.sqrt(er) * Math.log(Math.max(1e-9, b) / Math.max(1e-9, a));
    }

    public static double coaxOuterForZ0(double a, double z0, double er) {
        return a * Math.exp(z0 * Math.sqrt(er) / 60.0);
    }
}
