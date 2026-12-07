package net.thevpc.ntexup.extension.antennas.phys;

/**
 * Approximate dipole efficiency/directivity model for teaching plots.
 *
 * <p>Radiation resistance comes from the induced-EMF model; the directivity is
 * interpolated from the classical dipole table. Loss resistance is a user input
 * (conductor/dielectric/ground equivalent).</p>
 */
public final class AntennaEfficiencyMath {

    private static final double[] L = {0.0, 0.1, 0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 2.0};
    private static final double[] D = {1.50, 1.50, 1.60, 1.64, 2.00, 2.41, 2.10, 1.80, 2.00};

    private AntennaEfficiencyMath() {
    }

    public static double radiationResistance(double lengthWavelengths) {
        double L = Math.max(0, lengthWavelengths);
        if (L < 0.4) {
            return 20.0 * Math.PI * Math.PI * L * L;
        }
        return Math.max(0, DipoleImpedance.inputImpedance(L).re());
    }

    public static double efficiency(double lengthWavelengths, double lossResistance) {
        double rr = radiationResistance(lengthWavelengths);
        return rr / Math.max(1e-9, rr + Math.max(0, lossResistance));
    }

    public static double directivity(double lengthWavelengths) {
        double x = Math.max(0, Math.min(2.0, lengthWavelengths));
        for (int i = 0; i < L.length - 1; i++) {
            if (x <= L[i + 1]) {
                double t = (x - L[i]) / (L[i + 1] - L[i]);
                return D[i] + (D[i + 1] - D[i]) * t;
            }
        }
        return D[D.length - 1];
    }

    public static double gainDb(double lengthWavelengths, double lossResistance) {
        return 10.0 * Math.log10(Math.max(1e-9, efficiency(lengthWavelengths, lossResistance) * directivity(lengthWavelengths)));
    }
}
