package net.thevpc.scholar.hadruwaves.mom.mpie;

import net.thevpc.nuts.Nuts;
import net.thevpc.scholar.hadrumaths.*;
import net.thevpc.scholar.hadrumaths.cache.CacheMode;
import net.thevpc.scholar.hadrumaths.geom.*;
import net.thevpc.scholar.hadrumaths.meshalgo.triconsdes.MeshTriangulationOptions;
import net.thevpc.scholar.hadrumaths.meshalgo.triconsdes.SubMesh;
import net.thevpc.scholar.hadruwaves.Material;
import net.thevpc.scholar.hadruwaves.WallBorders;
import net.thevpc.scholar.hadruwaves.mom.*;
import net.thevpc.scholar.hadruwaves.mom.sources.planar.CstPlanarSource;
import net.thevpc.scholar.hadruwaves.mom.sources.planar.DefaultPlanarSources;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Diagnostic only, skipped unless -Dsheen.probe=true (each frequency is a dense solve, 20 s to 6 min):
 * Sheen patch S11 against the mesh (-Dedge, and -Dband/-Dfine for a finer strip along the patch edges),
 * and current/charge maps (#maps). Used for paper/sheen-mom-diagnostics-2026-12-06.md.
 */
public class SheenSweepProbeTest {
    @BeforeAll
    public static void init() {
        org.junit.jupiter.api.Assumptions.assumeTrue(Boolean.getBoolean("sheen.probe"), "diagnostic: -Dsheen.probe=true");
        Nuts.require();
    }

    static HGeometry box(double x, double y, double w, double h) {
        return new DefaultHPolygon(HPoint.create(x, y), HPoint.create(x + w, y), HPoint.create(x + w, y + h), HPoint.create(x, y + h));
    }

    static MomStructure build(double f, double edge, double band, double fine, double tanD) {
        Maths.Config.setCacheEnabled(false);
        Maths.Config.setPersistenceCacheMode(CacheMode.DISABLED);
        double W = 12.45e-3, L = 16e-3, wf = 2.46e-3, xf = 2.09e-3, Lf = 20e-3;
        double fx = -W / 2 + xf;
        HGeometry geom = box(-W / 2, 0, W, L).addGeometry(box(fx, -Lf, wf, Lf));
        MeshTriangulationOptions o = new MeshTriangulationOptions().setMaxEdgeLength(edge);
        if (band > 0) {
            // strips along the four patch edges (the feed is left at the base mesh)
            o.addSubMesh(new SubMesh(box(-W / 2, 0, band, L), fine));
            o.addSubMesh(new SubMesh(box(W / 2 - band, 0, band, L), fine));
            o.addSubMesh(new SubMesh(box(-W / 2, 0, W, band), fine));
            o.addSubMesh(new SubMesh(box(-W / 2, L - band, W, band), fine));
        }
        TestFunctions tf = TestFunctionsFactory.createRWG(geom, o);
        MomStructure mom = new MomStructure();
        mom.setProjectType(ProjectType.PLANAR_STRUCTURE);
        mom.setDomain(Domain.ofBounds(-40e-3, 40e-3, -40e-3, 40e-3));
        mom.setBorders(WallBorders.EEEE);
        mom.setFirstBoxSpace(BoxSpace.shortCircuit(Material.substrate("d", 2.2, tanD), 0.794e-3));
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
        double edge = Double.parseDouble(System.getProperty("edge", "1e-3"));
        double band = Double.parseDouble(System.getProperty("band", "0"));
        double fine = Double.parseDouble(System.getProperty("fine", "0.25e-3"));
        String[] fs = System.getProperty("freqs", "7.5e9,7.6e9").split(",");
        for (String s : fs) {
            double f = Double.parseDouble(s);
            long t0 = System.currentTimeMillis();
            MomStructure mom = build(f, edge, band, fine, 0);
            int n = mom.testFunctions().toArray().length;
            Complex zin = mom.inputImpedance().evalComplex();
            Complex g = zin.minus(Complex.of(50)).div(zin.plus(Complex.of(50)));
            System.out.printf("SWEEP edge=%.3f band=%.3f fine=%.3f N=%d f=%.4f GHz Zin=%.3f%+.3fj G=%.5f%+.5fj S11=%.2f dB (%.0f s)%n",
                    edge * 1e3, band * 1e3, fine * 1e3, n, f / 1e9, zin.getReal(), zin.getImag(), g.getReal(), g.getImag(),
                    20 * Math.log10(g.absdbl()), (System.currentTimeMillis() - t0) / 1e3);
        }
    }

    /** Normalised patch current (Jx, Jy) and charge (-div J / jw, per triangle) on rows of the patch. */
    @Test
    public void maps() {
        String[] fs = System.getProperty("freqs", "7.5e9,7.6e9").split(",");
        double edge = Double.parseDouble(System.getProperty("edge", "1e-3"));
        for (String s : fs) {
            double f = Double.parseDouble(s);
            MomStructure mom = build(f, edge, 0, 0, 0);
            net.thevpc.scholar.hadrumaths.symbolic.DoubleToVector[] fns = mom.testFunctions().toArray();
            net.thevpc.scholar.hadrumaths.symbolic.double2double.RWG[] r = new net.thevpc.scholar.hadrumaths.symbolic.double2double.RWG[fns.length];
            for (int i = 0; i < fns.length; i++) r[i] = RWGDeltaGapBMatrix.tryUnwrapRWG(fns[i]);
            ComplexMatrix X = mom.matrixX().evalMatrix();
            // reference: Jx at the patch centre
            Complex ref = null;
            for (double yr : new double[]{8e-3, 0.5e-3, 15.5e-3}) {
                StringBuilder sb = new StringBuilder();
                for (int k = 0; k <= 24; k++) {
                    double x = -6.2e-3 + 12.4e-3 * k / 24;
                    Complex[] jq = eval(r, X, x, yr);
                    if (ref == null && yr == 8e-3 && k == 12) ref = jq[0];
                    if (ref == null) ref = Complex.ONE;
                    sb.append(String.format(" %.3f/%.3f/%.3f", jq[0].div(ref).absdbl(), jq[1].div(ref).absdbl(), jq[2].div(ref).getReal()));
                }
                System.out.printf("MAP f=%.3f y=%.1fmm |Jx|/|Jy|/Re(q) at x=-6.2..6.2:%s%n", f / 1e9, yr * 1e3, sb);
            }
            // centre ref again for a column through the patch (along y) at x=0
            StringBuilder sb = new StringBuilder();
            for (int k = 0; k <= 16; k++) {
                double y = 0.2e-3 + 15.6e-3 * k / 16;
                Complex[] jq = eval(r, X, 0, y);
                sb.append(String.format(" %.3f/%.3f/%.3f", jq[0].div(ref).absdbl(), jq[1].div(ref).absdbl(), jq[2].div(ref).getReal()));
            }
            System.out.printf("MAP f=%.3f x=0 |Jx|/|Jy|/Re(q) at y=0.2..15.8:%s%n", f / 1e9, sb);
        }
    }

    /** {Jx, Jy, q} at (x,y); q = sum X_n div f_n (proportional to charge, units arbitrary). */
    static Complex[] eval(net.thevpc.scholar.hadrumaths.symbolic.double2double.RWG[] r, ComplexMatrix X, double x, double y) {
        Complex jx = Complex.ZERO, jy = Complex.ZERO, q = Complex.ZERO;
        for (int n = 0; n < r.length; n++) {
            HTriangle[] ts = {r[n].tr1, r[n].tr2};
            for (int k = 0; k < 2; k++) {
                HTriangle t = ts[k];
                if (!inside(t, x, y)) continue;
                double sg = k == 0 ? 1 : -1;
                double c = sg * r[n].edgeLength / (2 * t.area());
                jx = jx.plus(X.get(n, 0).mul(c * (x - t.p1().x)));
                jy = jy.plus(X.get(n, 0).mul(c * (y - t.p1().y)));
                q = q.plus(X.get(n, 0).mul(2 * c * 1e-3));
            }
        }
        return new Complex[]{jx, jy, q};
    }

    static boolean inside(HTriangle t, double x, double y) {
        double d1 = s(x, y, t.p1(), t.p2()), d2 = s(x, y, t.p2(), t.p3()), d3 = s(x, y, t.p3(), t.p1());
        boolean neg = d1 < 0 || d2 < 0 || d3 < 0, pos = d1 > 0 || d2 > 0 || d3 > 0;
        return !(neg && pos);
    }

    static double s(double x, double y, HPoint a, HPoint b) { return (x - b.x) * (a.y - b.y) - (a.x - b.x) * (y - b.y); }
}
