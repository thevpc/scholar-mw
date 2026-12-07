package net.thevpc.ntexup.extension.rf.math;

/** One single-stub matching solution. */
public final class SingleStubSolution {
    private final int index;
    private final double distanceWavelengths;
    private final Complex valueAtStub;
    private final double stubValue; // normalized susceptance (shunt) or reactance (series)
    private final double stubLengthWavelengths;
    private final StubMath.StubType stubType;
    private final MatchingSolvers.StubPosition position;
    private final Complex finalValue;

    public SingleStubSolution(int index, double distanceWavelengths, Complex valueAtStub,
                              double stubValue, double stubLengthWavelengths,
                              StubMath.StubType stubType, MatchingSolvers.StubPosition position,
                              Complex finalValue) {
        this.index = index;
        this.distanceWavelengths = distanceWavelengths;
        this.valueAtStub = valueAtStub;
        this.stubValue = stubValue;
        this.stubLengthWavelengths = stubLengthWavelengths;
        this.stubType = stubType;
        this.position = position;
        this.finalValue = finalValue;
    }

    public int index() {
        return index;
    }

    public double distanceWavelengths() {
        return distanceWavelengths;
    }

    public Complex valueAtStub() {
        return valueAtStub;
    }

    public double stubValue() {
        return stubValue;
    }

    public double stubLengthWavelengths() {
        return stubLengthWavelengths;
    }

    public StubMath.StubType stubType() {
        return stubType;
    }

    public MatchingSolvers.StubPosition position() {
        return position;
    }

    public Complex finalValue() {
        return finalValue;
    }

    public boolean isMatched(double eps) {
        return Math.abs(finalValue.re() - 1.0) <= eps && Math.abs(finalValue.im()) <= eps;
    }
}
