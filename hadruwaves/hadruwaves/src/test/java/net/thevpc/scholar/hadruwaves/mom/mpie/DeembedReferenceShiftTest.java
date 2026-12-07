package net.thevpc.scholar.hadruwaves.mom.mpie;

import net.thevpc.nuts.Nuts;
import net.thevpc.scholar.hadrumaths.*;
import net.thevpc.scholar.hadrumaths.cache.CacheMode;
import net.thevpc.scholar.hadrumaths.geom.*;
import net.thevpc.scholar.hadrumaths.meshalgo.triconsdes.MeshTriangulationOptions;
import net.thevpc.scholar.hadruwaves.Material;
import net.thevpc.scholar.hadruwaves.WallBorders;
import net.thevpc.scholar.hadruwaves.mom.*;
import net.thevpc.scholar.hadruwaves.mom.sources.planar.CstPlanarSource;
import net.thevpc.scholar.hadruwaves.mom.sources.planar.DefaultPlanarSources;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Hint deembedShift (the MoM bridge's port extension): a feed drawn 20 mm longer with the reference moved
 * back 20 mm must give the S11 of the shorter feed at its own port plane. Lo 1986 NASA patch, coarse mesh.
 */
public class DeembedReferenceShiftTest {
    @BeforeAll
    public static void init() {
        Nuts.require();
    }

    static HGeometry box(double x, double y, double w, double h) {
        return new DefaultHPolygon(HPoint.create(x, y), HPoint.create(x + w, y), HPoint.create(x + w, y + h), HPoint.create(x, y + h));
    }

    static Complex gamma(double Lf, Double shift) {
        Maths.Config.setCacheEnabled(false);
        Maths.Config.setPersistenceCacheMode(CacheMode.DISABLED);
        double b = 21.5e-3, a = 32e-3, wf = 4.4e-3;
        double fx = -b / 2 + 4e-3 - wf / 2;
        HGeometry geom = box(-b / 2, 0, b, a).addGeometry(box(fx, -Lf, wf, Lf));
        MomStructure mom = new MomStructure();
        mom.setProjectType(ProjectType.PLANAR_STRUCTURE);
        mom.setDomain(Domain.ofBounds(-50e-3, 50e-3, -Lf - 10e-3, a + 20e-3));
        mom.setBorders(WallBorders.EEEE);
        mom.setFirstBoxSpace(BoxSpace.shortCircuit(Material.substrate("d", 2.62, 0.001), 1.5875e-3));
        mom.setSecondBoxSpace(BoxSpace.matchedLoad(Material.VACUUM));
        mom.setCircuitType(CircuitType.SERIAL);
        mom.setSolverType(MomSolverType.SPATIAL_MPIE);
        mom.setFrequency(4.0e9);
        mom.setTestFunctions(TestFunctionsFactory.createRWG(geom, new MeshTriangulationOptions().setMaxEdgeLength(2.5e-3)));
        mom.getHintsManager().setHint("mpieGreen", "layered");
        mom.getHintsManager().setHint("deembed", "lsq");
        if (shift != null) {
            mom.getHintsManager().setHint("deembedShift", shift);
        }
        mom.setSources(new DefaultPlanarSources(CstPlanarSource.ofVoltage(1.0,
                Domain.ofBounds(fx, fx + wf, -Lf, -Lf + 1e-3), Axis.Y, Complex.of(50))));
        Complex z = mom.inputImpedance().evalComplex();
        return z.minus(Complex.of(50)).div(z.plus(Complex.of(50)));
    }

    @Test
    public void extendedFeedReadsAtTheOriginalPortPlane() {
        Complex g35 = gamma(35e-3, null);
        Complex g55 = gamma(55e-3, null);
        Complex g55back = gamma(55e-3, 20e-3);
        System.out.printf("Gamma 35 mm %s, 55 mm %s, 55 mm moved back 20 mm %s%n", g35, g55, g55back);
        // without the shift the 20 mm of extra line turns Gamma by about 2 beta 20 mm = 2.3 rad
        assertTrue(g55.minus(g35).absdbl() > 0.2, "the extra line must matter without the shift");
        // with it, the same plane: equal up to the mesh moving under the gap
        assertEquals(g35.absdbl(), g55back.absdbl(), 0.02);
        assertTrue(g55back.minus(g35).absdbl() < 0.04, "shifted reference differs from the short feed: " + g55back.minus(g35).absdbl());
    }
}
