package net.thevpc.ntexup.extension.rf.math;

/** One double-stub matching solution. */
public final class DoubleStubSolution {
    private final int index;
    private final double d1Wavelengths;
    private final double spacingWavelengths;
    private final Complex valueAtStub1;
    private final double stub1Value;
    private final Complex valueAfterStub1;
    private final Complex valueAtStub2;
    private final double stub2Value;
    private final double stub1LengthWavelengths;
    private final double stub2LengthWavelengths;
    private final StubMath.StubType stubType;
    private final MatchingSolvers.StubPosition position;
    private final Complex finalValue;

    public DoubleStubSolution(int index, double d1Wavelengths, double spacingWavelengths,
                              Complex valueAtStub1, double stub1Value, Complex valueAfterStub1,
                              Complex valueAtStub2, double stub2Value,
                              double stub1LengthWavelengths, double stub2LengthWavelengths,
                              StubMath.StubType stubType, MatchingSolvers.StubPosition position,
                              Complex finalValue) {
        this.index = index;
        this.d1Wavelengths = d1Wavelengths;
        this.spacingWavelengths = spacingWavelengths;
        this.valueAtStub1 = valueAtStub1;
        this.stub1Value = stub1Value;
        this.valueAfterStub1 = valueAfterStub1;
        this.valueAtStub2 = valueAtStub2;
        this.stub2Value = stub2Value;
        this.stub1LengthWavelengths = stub1LengthWavelengths;
        this.stub2LengthWavelengths = stub2LengthWavelengths;
        this.stubType = stubType;
        this.position = position;
        this.finalValue = finalValue;
    }

    public int index() {
        return index;
    }

    public double d1Wavelengths() {
        return d1Wavelengths;
    }

    public double spacingWavelengths() {
        return spacingWavelengths;
    }

    public Complex valueAtStub1() {
        return valueAtStub1;
    }

    public double stub1Value() {
        return stub1Value;
    }

    public Complex valueAfterStub1() {
        return valueAfterStub1;
    }

    public Complex valueAtStub2() {
        return valueAtStub2;
    }

    public double stub2Value() {
        return stub2Value;
    }

    public double stub1LengthWavelengths() {
        return stub1LengthWavelengths;
    }

    public double stub2LengthWavelengths() {
        return stub2LengthWavelengths;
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
