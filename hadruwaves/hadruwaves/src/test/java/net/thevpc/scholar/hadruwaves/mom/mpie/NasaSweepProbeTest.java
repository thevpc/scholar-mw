package net.thevpc.scholar.hadruwaves.mom.mpie;

import net.thevpc.nuts.Nuts;
import net.thevpc.scholar.hadrumaths.*;
import net.thevpc.scholar.hadrumaths.cache.CacheMode;
import net.thevpc.scholar.hadrumaths.geom.*;
import net.thevpc.scholar.hadrumaths.meshalgo.triconsdes.MeshTriangulationOptions;
import net.thevpc.scholar.hadrumaths.meshalgo.triconsdes.SubMesh;
import net.thevpc.scholar.hadrumaths.symbolic.DoubleToVector;
import net.thevpc.scholar.hadrumaths.symbolic.double2double.RWG;
import net.thevpc.scholar.hadruwaves.Material;
import net.thevpc.scholar.hadruwaves.WallBorders;
import net.thevpc.scholar.hadruwaves.mom.*;
import net.thevpc.scholar.hadruwaves.mom.sources.planar.CstPlanarSource;
import net.thevpc.scholar.hadruwaves.mom.sources.planar.DefaultPlanarSources;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Diagnostic only, skipped unless -Dnasa.probe=true (each frequency is a dense solve).
 * Lo 1986 (NASA CR, NTRS 19870000792) Fig. 2.0(a)/3.0 microstrip-fed patch: a = 32 mm along the feed,
 * b = 21.5 mm across it, w = 4.4 mm feed whose centreline is y' = 4 mm from one patch side,
 * 1/16-inch substrate, er = 2.62. The patch edge is at y = 0 and the feed runs to y = -Lf.
 * The physical feed is 27 mm (plane A); the LSQ port fit needs a longer clean line, so -Dlf sets the
 * modelled line length and the result is moved from the gap to plane B (0.5 mm from the patch edge)
 * in post-processing with the fitted line constants logged by the de-embedder.
 * Prints the gap position, Zin and Gamma at the gap. Used for paper/nasa-lo1986-validation.md.
 */
public class NasaSweepProbeTest {
    @BeforeAll
    public static void init() {
        org.junit.jupiter.api.Assumptions.assumeTrue(Boolean.getBoolean("nasa.probe"), "diagnostic: -Dnasa.probe=true");
        Nuts.require();
    }

    static HGeometry box(double x, double y, double w, double h) {
        return new DefaultHPolygon(HPoint.create(x, y), HPoint.create(x + w, y), HPoint.create(x + w, y + h), HPoint.create(x, y + h));
    }

    static MomStructure build(double f, double edge, double band, double fine, double tanD, double Lf) {
        Maths.Config.setCacheEnabled(false);
        Maths.Config.setPersistenceCacheMode(CacheMode.DISABLED);
        double b = 21.5e-3, a = 32e-3, wf = 4.4e-3, yStar = 4e-3, h = 1.5875e-3, er = 2.62;
        double fx = -b / 2 + yStar - wf / 2;
        HGeometry geom = box(-b / 2, 0, b, a).addGeometry(box(fx, -Lf, wf, Lf));
        MeshTriangulationOptions o = new MeshTriangulationOptions().setMaxEdgeLength(edge);
        if (band > 0) {
            o.addSubMesh(new SubMesh(box(-b / 2, 0, band, a), fine));
            o.addSubMesh(new SubMesh(box(b / 2 - band, 0, band, a), fine));
            o.addSubMesh(new SubMesh(box(-b / 2, 0, b, band), fine));
            o.addSubMesh(new SubMesh(box(-b / 2, a - band, b, band), fine));
        }
        TestFunctions tf = TestFunctionsFactory.createRWG(geom, o);
        MomStructure mom = new MomStructure();
        mom.setProjectType(ProjectType.PLANAR_STRUCTURE);
        mom.setDomain(Domain.ofBounds(-50e-3, 50e-3, -Lf - 10e-3, a + 20e-3));
        mom.setBorders(WallBorders.EEEE);
        mom.setFirstBoxSpace(BoxSpace.shortCircuit(Material.substrate("d", er, tanD), h));
        mom.setSecondBoxSpace(BoxSpace.matchedLoad(Material.VACUUM));
        mom.setCircuitType(CircuitType.SERIAL);
        mom.setSolverType(MomSolverType.SPATIAL_MPIE);
        mom.setFrequency(f);
        mom.setTestFunctions(tf);
        mom.getHintsManager().setHint("mpieGreen", "layered");
        mom.getHintsManager().setHint("deembed", "lsq");
        mom.setSources(new DefaultPlanarSources(CstPlanarSource.ofVoltage(1.0,
                Domain.ofBounds(fx, fx + wf, -Lf, -Lf + 1e-3), Axis.Y, Complex.of(50))));
        return mom;
    }

    @Test
    public void sweep() {
        double edge = Double.parseDouble(System.getProperty("edge", "1.5e-3"));
        double band = Double.parseDouble(System.getProperty("band", "0"));
        double fine = Double.parseDouble(System.getProperty("fine", "0.375e-3"));
        double tanD = Double.parseDouble(System.getProperty("tand", "0.001"));
        double Lf = Double.parseDouble(System.getProperty("lf", "50e-3"));
        String[] fs = System.getProperty("freqs", "4.0e9,4.1e9").split(",");
        for (String s : fs) {
            double f = Double.parseDouble(s);
            long t0 = System.currentTimeMillis();
            MomStructure mom = build(f, edge, band, fine, tanD, Lf);
            DoubleToVector[] fns = mom.testFunctions().toArray();
            // gap = mean y of the RWG edges inside the source strip, as the de-embedder takes it
            double gy = 0;
            int ng = 0;
            for (DoubleToVector fn : fns) {
                RWG r = RWGDeltaGapBMatrix.tryUnwrapRWG(fn);
                if (r == null) continue;
                HPoint m = r.getSharedEdgeMidpoint();
                if (m.y > -Lf + 1e-9 && m.y < -Lf + 1e-3 - 1e-9 && Math.abs(r.tr1.getBarycenter().y - r.tr2.getBarycenter().y) > 1e-6) {
                    gy += m.y;
                    ng++;
                }
            }
            Complex zin = mom.inputImpedance().evalComplex();
            Complex g = zin.minus(Complex.of(50)).div(zin.plus(Complex.of(50)));
            System.out.printf("NASA edge=%.3f band=%.3f fine=%.3f tand=%.4f Lf=%.1f N=%d gapY=%.4f mm (%d edges) f=%.4f GHz Zin=%.3f%+.3fj Ggap=%.5f%+.5fj (%.0f s)%n",
                    edge * 1e3, band * 1e3, fine * 1e3, tanD, Lf * 1e3, fns.length, ng == 0 ? Double.NaN : gy / ng * 1e3, ng, f / 1e9,
                    zin.getReal(), zin.getImag(), g.getReal(), g.getImag(), (System.currentTimeMillis() - t0) / 1e3);
        }
    }
}
