package net.thevpc.ntexup.extension.rf.math;

/** One quarter-wave transformer solution. */
public final class QuarterWaveSolution {
    private final int index;
    private final double distanceWavelengths;
    private final Complex impedanceAtTransformer;
    private final double loadResistanceNormalized;
    private final double transformerImpedanceNormalized;
    private final double transformerImpedanceOhms;
    private final double z0;

    public QuarterWaveSolution(int index, double distanceWavelengths,
                               Complex impedanceAtTransformer, double loadResistanceNormalized,
                               double transformerImpedanceNormalized, double transformerImpedanceOhms,
                               double z0) {
        this.index = index;
        this.distanceWavelengths = distanceWavelengths;
        this.impedanceAtTransformer = impedanceAtTransformer;
        this.loadResistanceNormalized = loadResistanceNormalized;
        this.transformerImpedanceNormalized = transformerImpedanceNormalized;
        this.transformerImpedanceOhms = transformerImpedanceOhms;
        this.z0 = z0;
    }

    public int index() {
        return index;
    }

    public double distanceWavelengths() {
        return distanceWavelengths;
    }

    public Complex impedanceAtTransformer() {
        return impedanceAtTransformer;
    }

    public double loadResistanceNormalized() {
        return loadResistanceNormalized;
    }

    public double transformerImpedanceNormalized() {
        return transformerImpedanceNormalized;
    }

    public double transformerImpedanceOhms() {
        return transformerImpedanceOhms;
    }

    public double z0() {
        return z0;
    }
}
