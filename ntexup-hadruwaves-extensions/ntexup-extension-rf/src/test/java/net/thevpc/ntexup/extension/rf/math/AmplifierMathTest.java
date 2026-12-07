package net.thevpc.ntexup.extension.rf.math;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AmplifierMathTest {

    @Test
    public void stabilityMetrics() {
        Complex s11 = new Complex(0.2, 0);
        Complex s12 = new Complex(0.1, 0);
        Complex s21 = new Complex(2.0, 0);
        Complex s22 = new Complex(0.3, 0);
        assertEquals(-0.14, AmplifierMath.delta(s11, s12, s21, s22).re(), 1e-12);
        assertEquals(2.224, AmplifierMath.k(s11, s12, s21, s22), 1e-3);
        assertEquals(1.818, AmplifierMath.mu(s11, s12, s21, s22), 1e-3);
        assertTrue(AmplifierMath.loadStabilityCircle(s11, s12, s21, s22).r > 0);
        assertTrue(AmplifierMath.sourceStabilityCircle(s11, s12, s21, s22).r > 0);
    }

    @Test
    public void gainAndNoiseCircles() {
        Complex s11 = new Complex(0.2, 0);
        Complex s21 = new Complex(2.0, 0);
        Complex s22 = new Complex(0.3, 0);
        assertTrue(AmplifierMath.maxUnilateralGain(s11, s21, s22) > 1);
        assertTrue(AmplifierMath.gainCircle(s11, s21, s22, 5, false).r > 0);
        assertTrue(AmplifierMath.noiseCircle(1.0, 0.1, new Complex(0.3, 0.1), 1.5).r > 0);
    }
}
