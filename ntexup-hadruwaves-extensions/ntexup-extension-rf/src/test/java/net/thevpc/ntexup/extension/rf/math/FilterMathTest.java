package net.thevpc.ntexup.extension.rf.math;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class FilterMathTest {

    @Test
    public void butterworthReference() {
        // 5th order Butterworth: -3 dB at cutoff and -30 dB at 2*fc
        assertEquals(3.01, FilterMath.attenuationDb("lowpass", "butterworth", 5, 1e9, 0.2e9, 0.5, 1e9), 0.05);
        assertEquals(30.1, FilterMath.attenuationDb("lowpass", "butterworth", 5, 1e9, 0.2e9, 0.5, 2e9), 0.3);
    }

    @Test
    public void chebyshevRipple() {
        assertEquals(0.5, FilterMath.attenuationDb("lowpass", "chebyshev", 3, 1e9, 0.2e9, 0.5, 0.2e9), 0.6);
        assertEquals(0.0, FilterMath.attenuationDb("lowpass", "chebyshev", 3, 1e9, 0.2e9, 0.5, 1e-9), 0.1);
    }
}
