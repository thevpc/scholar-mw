package net.thevpc.ntexup.extension.rf.math;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class LinkMathTest {

    @Test
    public void fsplReference() {
        // 1 m at 1 GHz: FSPL = 20 log10(4*pi*1*1e9/c) ~= 31.68 dB
        assertEquals(32.45, LinkMath.fsplDb(1e9, 1.0), 0.05);
    }

    @Test
    public void linkAndRadarSanity() {
        double prx = LinkMath.receivedPowerDbm(20, 6, 2, 2.4e9, 1000, 3);
        assertTrue(prx < 0);
        double rmax = LinkMath.radarMaxRange(60, 30, 30, 10e9, 1.0, 3, 1e6, 3, 13);
        assertTrue(rmax > 1);
    }
}
