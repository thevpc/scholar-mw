package net.thevpc.ntexup.extension.antennas.phys;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class AntennaEfficiencyMathTest {

    @Test
    public void halfWaveGain() {
        assertEquals(1.0, AntennaEfficiencyMath.efficiency(0.5, 0), 1e-9);
        assertEquals(1.64, AntennaEfficiencyMath.directivity(0.5), 0.01);
        assertEquals(2.15, AntennaEfficiencyMath.gainDb(0.5, 0), 0.05);
        assertTrue(AntennaEfficiencyMath.gainDb(0.5, 10) < 2.15);
    }
}
