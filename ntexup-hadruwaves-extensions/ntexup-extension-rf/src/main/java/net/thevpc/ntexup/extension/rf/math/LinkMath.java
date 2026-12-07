package net.thevpc.ntexup.extension.rf.math;

/**
 * Link-budget / Friis / radar-equation helpers.
 * Powers are dBm, gains dBi, distances metres, frequencies hertz.
 */
public final class LinkMath {

    public static final double C0 = 299792458.0;
    public static final double K_BOLTZMANN = 1.380649e-23;
    public static final double T0 = 290.0;

    private LinkMath() {
    }

    public static double fsplDb(double frequency, double distance) {
        double d = Math.max(1e-6, distance);
        double f = Math.max(1e-9, frequency);
        return 20.0 * Math.log10(4.0 * Math.PI * d * f / C0);
    }

    public static double receivedPowerDbm(double ptxDbm, double gtxDbi, double grxDbi,
                                          double frequency, double distance, double lossesDb) {
        return ptxDbm + gtxDbi + grxDbi - fsplDb(frequency, distance) - lossesDb;
    }

    public static double noiseFloorDbm(double bandwidthHz, double noiseFigureDb) {
        return 10.0 * Math.log10(K_BOLTZMANN * T0 * Math.max(1e-9, bandwidthHz) * 1000.0) + noiseFigureDb;
    }

    public static double snrDb(double receivedDbm, double bandwidthHz, double noiseFigureDb) {
        return receivedDbm - noiseFloorDbm(bandwidthHz, noiseFigureDb);
    }

    /**
     * Radar maximum range for a required SNR.
     */
    public static double radarMaxRange(double ptxDbm, double gtxDbi, double grxDbi,
                                       double frequency, double rcsM2, double lossesDb,
                                       double bandwidthHz, double noiseFigureDb, double snrMinDb) {
        double ptx = Math.pow(10, ptxDbm / 10.0) * 1e-3;
        double gtx = Math.pow(10, gtxDbi / 10.0);
        double grx = Math.pow(10, grxDbi / 10.0);
        double lambda = C0 / Math.max(1e-9, frequency);
        double pmin = Math.pow(10, (noiseFloorDbm(bandwidthHz, noiseFigureDb) + snrMinDb) / 10.0) * 1e-3;
        double loss = Math.pow(10, lossesDb / 10.0);
        double num = ptx * gtx * grx * lambda * lambda * Math.max(1e-9, rcsM2);
        double den = Math.pow(4.0 * Math.PI, 3) * pmin * loss;
        return Math.pow(num / Math.max(1e-30, den), 0.25);
    }

    public static double radarReceivedDbm(double ptxDbm, double gtxDbi, double grxDbi,
                                          double frequency, double rcsM2, double distance,
                                          double lossesDb) {
        double lambda = C0 / Math.max(1e-9, frequency);
        double r = Math.max(1e-6, distance);
        double pr = ptxDbm + gtxDbi + grxDbi + 20 * Math.log10(lambda)
                - 40 * Math.log10(r) + 10 * Math.log10(Math.max(1e-12, rcsM2))
                - 30 * Math.log10(4 * Math.PI) - lossesDb;
        return pr;
    }
}
