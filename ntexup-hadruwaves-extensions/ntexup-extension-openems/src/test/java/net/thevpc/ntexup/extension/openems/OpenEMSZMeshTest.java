package net.thevpc.ntexup.extension.openems;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * max-cell-z must reach the air just above a microstrip. It used to be applied on the empty region
 * [0, 0]: the first air cell above a zero-thickness Sheen strip stayed 3 mm while the substrate cells
 * were 0.265 mm, the 50-ohm line read 41 ohm and the patch null fell 4% low.
 */
class OpenEMSZMeshTest {

    private static OpenEMSParser.OpenEMSModelInfo sheen() {
        OpenEMSParser.OpenEMSModelInfo m = new OpenEMSParser.OpenEMSModelInfo();
        m.meshRefinement = 1;
        m.meshSubstrateCells = 3;
        m.infiniteGround = true;
        m.groundBoxes.add(new OpenEMSParser.OpenEMSBox(-40, -40, -0.794, 40, 40, -0.794, "ground", "ground"));
        m.substrateBoxes.add(new OpenEMSParser.OpenEMSBox(-40, -40, -0.794, 40, 40, 0, "substrate", "substrate"));
        m.antennaBoxes.add(new OpenEMSParser.OpenEMSBox(-6.225, 0, 0, 6.225, 16, 0, "antenna", "antenna"));
        m.antennaBoxes.add(new OpenEMSParser.OpenEMSBox(-4.135, -20, 0, -1.675, 0, 0, "antenna", "antenna"));
        m.sourceBoxes.add(new OpenEMSParser.OpenEMSBox(-4.135, -20, 0, -1.675, -19, 0, "source", "source"));
        return m;
    }

    private static double[] zLines(OpenEMSParser.OpenEMSModelInfo m) {
        Matcher mt = Pattern.compile("<ZLines>([^<]*)</ZLines>").matcher(OpenEMSParser.generateOpenEMSXml(m));
        assertTrue(mt.find());
        return Arrays.stream(mt.group(1).split(",")).mapToDouble(Double::parseDouble).toArray();
    }

    /** largest step between consecutive lines inside [a, b] */
    private static double maxStep(double[] z, double a, double b) {
        double mx = 0;
        for (int i = 1; i < z.length; i++) {
            if (z[i - 1] >= a - 1e-9 && z[i] <= b + 1e-9) {
                mx = Math.max(mx, z[i] - z[i - 1]);
            }
        }
        return mx;
    }

    @Test
    void maxCellZReachesTheAirAboveTheStrip() {
        OpenEMSParser.OpenEMSModelInfo m = sheen();
        m.meshMaxCellZ = 0.265;
        double[] z = zLines(m);
        assertTrue(maxStep(z, 0, 3) <= 0.265 + 1e-3, "first air band: " + Arrays.toString(z));
        assertTrue(maxStep(z, -0.794, 0) <= 0.265 + 1e-3, "substrate: " + Arrays.toString(z));
        // farther air keeps the outside cell size
        assertTrue(maxStep(z, 3, 50) > 1.0);
    }

    @Test
    void defaultGridUnchanged() {
        double[] z = zLines(sheen());
        assertArrayEquals(new double[]{-0.794, -0.529, -0.265, 0, 3}, Arrays.copyOf(z, 5), 1e-3);
    }
}
