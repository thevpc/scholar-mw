package net.thevpc.ntexup.extension.rf.math;

import java.util.Collections;
import java.util.List;

/** Result of the double-stub solver, including the forbidden-region diagnostics. */
public final class DoubleStubResult {
    private final boolean forbidden;
    private final List<DoubleStubSolution> solutions;
    private final double valueAtStub1Real; // g1 (shunt) or r1 (series)
    private final double maxRealPart;      // 1/sin²(2πs)
    private final Complex auxiliaryCenter;
    private final double auxiliaryRadius;
    private final double d1Wavelengths;
    private final double spacingWavelengths;
    private final MatchingSolvers.StubPosition position;
    private final String message;
    private final double suggestedD1Wavelengths;

    public DoubleStubResult(boolean forbidden, List<DoubleStubSolution> solutions,
                            double valueAtStub1Real, double maxRealPart,
                            Complex auxiliaryCenter, double auxiliaryRadius,
                            double d1Wavelengths, double spacingWavelengths,
                            MatchingSolvers.StubPosition position,
                            String message, double suggestedD1Wavelengths) {
        this.forbidden = forbidden;
        this.solutions = solutions == null ? Collections.emptyList() : solutions;
        this.valueAtStub1Real = valueAtStub1Real;
        this.maxRealPart = maxRealPart;
        this.auxiliaryCenter = auxiliaryCenter;
        this.auxiliaryRadius = auxiliaryRadius;
        this.d1Wavelengths = d1Wavelengths;
        this.spacingWavelengths = spacingWavelengths;
        this.position = position;
        this.message = message;
        this.suggestedD1Wavelengths = suggestedD1Wavelengths;
    }

    public boolean isForbidden() {
        return forbidden;
    }

    public List<DoubleStubSolution> solutions() {
        return solutions;
    }

    public double valueAtStub1Real() {
        return valueAtStub1Real;
    }

    public double maxRealPart() {
        return maxRealPart;
    }

    public Complex auxiliaryCenter() {
        return auxiliaryCenter;
    }

    public double auxiliaryRadius() {
        return auxiliaryRadius;
    }

    public double d1Wavelengths() {
        return d1Wavelengths;
    }

    public double spacingWavelengths() {
        return spacingWavelengths;
    }

    public MatchingSolvers.StubPosition position() {
        return position;
    }

    public String message() {
        return message;
    }

    public double suggestedD1Wavelengths() {
        return suggestedD1Wavelengths;
    }
}
