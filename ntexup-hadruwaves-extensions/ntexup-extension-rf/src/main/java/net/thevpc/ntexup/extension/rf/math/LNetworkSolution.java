package net.thevpc.ntexup.extension.rf.math;

/** One feasible L-network solution with the two lumped elements. */
public final class LNetworkSolution {
    private final MatchingSolvers.ElementOrder order;
    private final MatchingSolvers.Element first;
    private final MatchingSolvers.Element second;
    private final Complex intermediateGamma;
    private final Complex finalGamma;
    private final Complex zLoad;
    private final double z0;
    private final double frequencyHz;

    public LNetworkSolution(MatchingSolvers.ElementOrder order,
                            MatchingSolvers.Element first, MatchingSolvers.Element second,
                            Complex intermediateGamma, Complex finalGamma,
                            Complex zLoad, double z0, double frequencyHz) {
        this.order = order;
        this.first = first;
        this.second = second;
        this.intermediateGamma = intermediateGamma;
        this.finalGamma = finalGamma;
        this.zLoad = zLoad;
        this.z0 = z0;
        this.frequencyHz = frequencyHz;
    }

    public MatchingSolvers.ElementOrder order() {
        return order;
    }

    public MatchingSolvers.Element first() {
        return first;
    }

    public MatchingSolvers.Element second() {
        return second;
    }

    public Complex intermediateGamma() {
        return intermediateGamma;
    }

    public Complex finalGamma() {
        return finalGamma;
    }

    public Complex zLoad() {
        return zLoad;
    }

    public double z0() {
        return z0;
    }

    public double frequencyHz() {
        return frequencyHz;
    }

    public String label() {
        return first.shortLabel() + " + " + second.shortLabel();
    }

    public String valuesLabel() {
        return first.valueLabel() + ", " + second.valueLabel();
    }
}
