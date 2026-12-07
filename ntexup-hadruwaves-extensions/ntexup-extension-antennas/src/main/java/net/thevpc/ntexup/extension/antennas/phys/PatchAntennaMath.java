package net.thevpc.ntexup.extension.antennas.phys;

/**
 * Rectangular inset-fed patch antenna first-order design formulas.
 * Lengths are in metres, frequencies in hertz.
 */
public final class PatchAntennaMath {

    public static final double C0 = 299792458.0;

    private PatchAntennaMath() {
    }

    public static double width(double frequency, double er) {
        return C0 / (2.0 * frequency) * Math.sqrt(2.0 / (er + 1.0));
    }

    public static double eeff(double w, double h, double er) {
        double u = Math.max(1e-9, w / Math.max(1e-9, h));
        return (er + 1.0) / 2.0 + (er - 1.0) / 2.0 / Math.sqrt(1.0 + 12.0 / u);
    }

    public static double deltaL(double w, double h, double er) {
        double ee = eeff(w, h, er);
        double u = Math.max(1e-9, w / Math.max(1e-9, h));
        return h * 0.412 * ((ee + 0.3) * (u + 0.264)) / ((ee - 0.258) * (u + 0.8));
    }

    public static double length(double frequency, double er, double h, double w) {
        double ee = eeff(w, h, er);
        return C0 / (2.0 * frequency * Math.sqrt(ee)) - 2.0 * deltaL(w, h, er);
    }

    /** First-order inset depth for a 50 Ω feed (heuristic, tune with the solver). */
    public static double insetDepth(double patchLength, double er) {
        return patchLength * 0.28 / Math.sqrt(Math.max(1.0, er / 4.4));
    }
}
