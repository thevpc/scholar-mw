package net.thevpc.ntexup.extension.antennas.phys;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class PatchAntennaMathTest {

    @Test
    public void patchDimensions() {
        double w = PatchAntennaMath.width(2.4e9, 4.4);
        double l = PatchAntennaMath.length(2.4e9, 4.4, 1.6e-3, w);
        assertEquals(0.038, w, 0.002);
        assertEquals(0.029, l, 0.003);
        assertTrue(PatchAntennaMath.eeff(w, 1.6e-3, 4.4) > 3);
        assertTrue(PatchAntennaMath.insetDepth(l, 4.4) > 0);
    }
}
