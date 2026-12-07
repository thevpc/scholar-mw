package net.thevpc.ntexup.extension.rf.math;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LineMathTest {

    @Test
    public void microstripFiftyOhm() {
        double z = LineMath.microstripZ0(3.0, 1.6, 4.4);
        assertEquals(50.8, z, 0.5);
        double ee = LineMath.microstripEeff(3.0, 1.6, 4.4);
        assertEquals(3.33, ee, 0.02);
        double w = LineMath.microstripWidth(50.0, 1.6, 4.4);
        assertEquals(50.0, LineMath.microstripZ0(w, 1.6, 4.4), 0.05);
    }

    @Test
    public void striplineAndCoax() {
        assertTrue(LineMath.striplineZ0(2.0, 1.6, 4.4) > 0);
        assertEquals(50.0, LineMath.coaxZ0(0.5, 1.65, 2.1), 1.0);
    }
}
