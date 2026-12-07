package net.thevpc.ntexup.extension.openems;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/**
 * A polygon antenna used to be written as its bounding box: a 45-degree rotated 13 mm patch became an
 * 18.4 mm square. Its outline must reach openEMS as a CSXCAD Polygon (flat) or LinPoly (thick).
 */
class OpenEMSPolygonTest {

    private static OpenEMSParser.OpenEMSModelInfo withDiamond(double z1, double z2) {
        OpenEMSParser.OpenEMSModelInfo m = new OpenEMSParser.OpenEMSModelInfo();
        m.meshRefinement = 1;
        m.infiniteGround = true;
        m.groundBoxes.add(new OpenEMSParser.OpenEMSBox(-40, -40, -0.787, 40, 40, -0.787, "ground", "ground"));
        m.substrateBoxes.add(new OpenEMSParser.OpenEMSBox(-40, -40, -0.787, 40, 40, 0, "substrate", "substrate"));
        double d = 13 / Math.sqrt(2);
        OpenEMSParser.OpenEMSBox p = new OpenEMSParser.OpenEMSBox(-d, -d, z1, d, d, z2, "patch", "polygon");
        p.outline = Arrays.asList(new double[]{d, 0}, new double[]{0, d}, new double[]{-d, 0}, new double[]{0, -d});
        m.antennaBoxes.add(p);
        return m;
    }

    @Test
    void flatPolygonIsWrittenAsAPolygonSheet() {
        String xml = OpenEMSParser.generateOpenEMSXml(withDiamond(0, 0));
        String metal = xml.substring(xml.indexOf("<Metal Name=\"antenna\">"), xml.indexOf("</Metal>", xml.indexOf("<Metal Name=\"antenna\">")));
        assertTrue(metal.contains("<Polygon Priority=\"10\" Elevation=\"0.000000\" NormDir=\"2\" QtyVertices=\"4\">"), metal);
        assertTrue(metal.contains("<Vertex X1=\"9.192388\" X2=\"0.000000\" />"), metal);
        assertFalse(metal.contains("<Box"), "the bounding box must not be written: " + metal);
    }

    @Test
    void thickPolygonIsExtruded() {
        String xml = OpenEMSParser.generateOpenEMSXml(withDiamond(0, 0.035));
        assertTrue(xml.contains("<LinPoly Priority=\"10\" Elevation=\"0.000000\" NormDir=\"2\" QtyVertices=\"4\" Length=\"0.035000\">"), xml);
    }
}
