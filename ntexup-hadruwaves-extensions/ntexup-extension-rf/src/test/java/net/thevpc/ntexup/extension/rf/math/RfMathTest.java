package net.thevpc.ntexup.extension.rf.math;

import org.junit.Test;

import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RfMathTest {

    private static final double EPS = 1e-12;

    @Test
    public void referencePoints() {
        assertComplex(Complex.ZERO, SmithConversions.gammaFromZ(Complex.ONE), EPS);
        assertComplex(new Complex(-1, 0), SmithConversions.gammaFromZ(Complex.ZERO), EPS);
        assertComplex(Complex.ONE, SmithConversions.gammaFromZ(Complex.INF), EPS);
        assertComplex(Complex.J, SmithConversions.gammaFromZ(Complex.J), EPS);
    }

    @Test
    public void roundTripRandom() {
        Random rnd = new Random(42);
        for (int i = 0; i < 2000; i++) {
            double re = rnd.nextDouble() * 20 - 10;
            double im = rnd.nextDouble() * 20 - 10;
            Complex z = new Complex(re, im);
            if (Math.abs(re + 1) < 1e-6 && Math.abs(im) < 1e-6) {
                continue;
            }
            Complex g = SmithConversions.gammaFromZ(z);
            Complex back = SmithConversions.zFromGamma(g);
            assertComplex(z, back, 1e-12);
        }
    }

    @Test
    public void admittanceIsMirroredGamma() {
        Complex y = new Complex(2.0, 1.5);
        Complex z = y.inv();
        assertComplex(SmithConversions.gammaFromZ(z), SmithConversions.gammaFromY(y), EPS);
        assertComplex(SmithConversions.gammaFromY(y).neg(),
                new Complex(y.re() - 1, y.im()).div(new Complex(y.re() + 1, y.im())), EPS);
    }

    @Test
    public void halfWaveRotationIsIdentity() {
        Complex z = new Complex(2.4, -1.3);
        Complex g = SmithConversions.gammaFromZ(z);
        assertComplex(g, TransmissionLine.rotateTowardGenerator(g, 0.5), 1e-12);
        assertComplex(g, TransmissionLine.rotateTowardGenerator(g, 1.0), 1e-12);
    }

    @Test
    public void quarterWaveMapsZToInverse() {
        Complex z = new Complex(2.0, 1.0);
        Complex zin = TransmissionLine.zIn(z, 0.25);
        assertComplex(z.inv(), zin, 1e-12);
    }

    @Test
    public void singleStubKnownVector() {
        List<SingleStubSolution> sols = MatchingSolvers.singleStub(
                new Complex(0.5, 0), MatchingSolvers.StubPosition.SHUNT, StubMath.StubType.SHORT);
        assertEquals("two solutions", 2, sols.size());
        SingleStubSolution a = sols.get(0);
        SingleStubSolution b = sols.get(1);
        assertEquals(0.1520, a.distanceWavelengths(), 5e-4);
        assertEquals(0.3480, b.distanceWavelengths(), 5e-4);
        assertComplex(new Complex(1, Math.sqrt(0.5)), a.valueAtStub(), 1e-9);
        assertComplex(new Complex(1, -Math.sqrt(0.5)), b.valueAtStub(), 1e-9);
        assertEquals(-Math.sqrt(0.5), a.stubValue(), 1e-9);
        assertEquals(Math.sqrt(0.5), b.stubValue(), 1e-9);
        assertEquals(0.1520, a.stubLengthWavelengths(), 5e-4);
        assertEquals(0.3480, b.stubLengthWavelengths(), 5e-4);
        assertTrue(a.isMatched(1e-9));
        assertTrue(b.isMatched(1e-9));
    }

    @Test
    public void stubLengthRoundTrip() {
        for (StubMath.StubType type : StubMath.StubType.values()) {
            for (double l = 0.001; l < 0.5; l += 0.01) {
                double b = StubMath.normalizedSusceptance(type, l);
                if (!Double.isFinite(b) || Math.abs(b) > 1e6) {
                    continue;
                }
                double l2 = StubMath.lengthForSusceptance(type, b);
                double b2 = StubMath.normalizedSusceptance(type, l2);
                assertEquals("length round-trip " + type + " l=" + l, b, b2, 1e-9);
            }
        }
    }

    @Test
    public void doubleStubRandomProperty() {
        Random rnd = new Random(7);
        int checked = 0;
        for (int i = 0; i < 5000 && checked < 1000; i++) {
            double g = 0.05 + rnd.nextDouble() * 3.5;
            double b = rnd.nextDouble() * 6 - 3;
            Complex y = new Complex(g, b);
            double d1 = rnd.nextDouble() * 0.4;
            double s = new double[]{0.125, 0.375, 0.1, 0.2}[rnd.nextInt(4)];
            DoubleStubResult r = MatchingSolvers.doubleStub(y, d1, s,
                    MatchingSolvers.StubPosition.SHUNT, StubMath.StubType.SHORT);
            if (r.isForbidden()) {
                assertTrue("forbidden must have no solutions", r.solutions().isEmpty());
                continue;
            }
            assertFalse("feasible case must have solutions", r.solutions().isEmpty());
            for (DoubleStubSolution sol : r.solutions()) {
                assertTrue("final should be matched: " + sol.finalValue(), sol.isMatched(1e-9));
                Complex check = TransmissionLine.zIn(sol.valueAfterStub1(), s);
                assertComplex(sol.valueAtStub2(), check, 1e-9);
            }
            checked++;
        }
        assertTrue("expected many feasible random cases", checked > 500);
    }

    @Test
    public void doubleStubForbiddenRegion() {
        // s=λ/8 => gMax=2. At d1=0 the load conductance is g=3 > 2.
        DoubleStubResult r = MatchingSolvers.doubleStub(new Complex(3.0, 0.5), 0.0, 0.125,
                MatchingSolvers.StubPosition.SHUNT, StubMath.StubType.SHORT);
        assertTrue(r.isForbidden());
        assertTrue(r.solutions().isEmpty());
        assertTrue(r.message().contains("forbidden"));
        double suggested = r.suggestedD1Wavelengths();
        if (suggested != 0.0) {
            DoubleStubResult fixed = MatchingSolvers.doubleStub(new Complex(3.0, 0.5), suggested, 0.125,
                    MatchingSolvers.StubPosition.SHUNT, StubMath.StubType.SHORT);
            assertFalse("suggested d1 should be feasible: " + suggested, fixed.isForbidden());
        }
    }

    @Test
    public void quarterWaveKnownVector() {
        List<QuarterWaveSolution> sols = MatchingSolvers.quarterWave(new Complex(2.0, 0), 50);
        assertFalse(sols.isEmpty());
        QuarterWaveSolution s = sols.get(0);
        assertEquals(0.0, s.distanceWavelengths(), 1e-12);
        assertEquals(Math.sqrt(2.0), s.transformerImpedanceNormalized(), 1e-12);
        assertEquals(Math.sqrt(100.0 * 50.0), s.transformerImpedanceOhms(), 1e-9);
        assertEquals(70.710678, s.transformerImpedanceOhms(), 1e-5);
    }

    @Test
    public void quarterWaveComplexLoadReachesRealAxis() {
        Complex z = new Complex(1.2, 0.8);
        List<QuarterWaveSolution> sols = MatchingSolvers.quarterWave(z, 50);
        assertFalse(sols.isEmpty());
        for (QuarterWaveSolution s : sols) {
            Complex at = TransmissionLine.zIn(z, s.distanceWavelengths());
            assertEquals(0.0, at.im(), 1e-9);
            assertEquals(at.re(), s.loadResistanceNormalized(), 1e-9);
            assertTrue(s.transformerImpedanceOhms() > 0);
        }
    }

    @Test
    public void lNetworkSolutionsAreRealizableAndMatch() {
        Complex z = new Complex(100, 30);
        List<LNetworkSolution> sols = MatchingSolvers.lNetwork(z, 50, 2.4e9);
        assertFalse(sols.isEmpty());
        for (LNetworkSolution s : sols) {
            assertTrue(s.first().siValue() >= 0);
            assertTrue(s.second().siValue() >= 0);
            // Reconstruct the network in normalized units.
            Complex zl = z.div(50);
            Complex result;
            if (s.order() == MatchingSolvers.ElementOrder.SERIES_FIRST) {
                double xs = s.first().position() == MatchingSolvers.ElementPosition.SERIES
                        ? s.first().normalizedValue() : 0;
                double bp = s.second().normalizedValue();
                result = zl.add(new Complex(0, xs));
                Complex y = result.inv().add(new Complex(0, bp));
                result = y.inv();
            } else {
                double bp = s.first().normalizedValue();
                double xs = s.second().normalizedValue();
                Complex y = zl.inv().add(new Complex(0, bp));
                result = y.inv().add(new Complex(0, xs));
            }
            assertComplex(Complex.ONE, result, 1e-9);
        }
    }

    private static void assertComplex(Complex expected, Complex actual, double eps) {
        assertEquals("re", expected.re(), actual.re(), eps);
        assertEquals("im", expected.im(), actual.im(), eps);
    }
}
