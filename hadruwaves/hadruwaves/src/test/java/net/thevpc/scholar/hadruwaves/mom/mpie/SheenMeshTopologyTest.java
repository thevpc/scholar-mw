package net.thevpc.scholar.hadruwaves.mom.mpie;

import net.thevpc.nuts.Nuts;
import net.thevpc.scholar.hadrumaths.*;
import net.thevpc.scholar.hadrumaths.cache.CacheMode;
import net.thevpc.scholar.hadrumaths.geom.*;
import net.thevpc.scholar.hadrumaths.meshalgo.triconsdes.MeshTriangulationOptions;
import net.thevpc.scholar.hadrumaths.symbolic.DoubleToVector;
import net.thevpc.scholar.hadrumaths.symbolic.double2double.RWG;
import net.thevpc.scholar.hadruwaves.Material;
import net.thevpc.scholar.hadruwaves.WallBorders;
import net.thevpc.scholar.hadruwaves.mom.*;
import net.thevpc.scholar.hadruwaves.mom.sources.planar.CstPlanarSource;
import net.thevpc.scholar.hadruwaves.mom.sources.planar.DefaultPlanarSources;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The Sheen line-fed patch is two touching polygons (patch and feed sharing the y = 0 segment). The RWG
 * mesh must join them: RWG functions across the junction, no free boundary edge on it, the exact metal
 * area and the outer perimeter of the union, and the published dimensions. Checked while investigating
 * the +1.3% resonance offset (6 Dec 2026); it rules out a broken patch-feed contact.
 */
public class SheenMeshTopologyTest {
    @BeforeAll
    public static void init() { Nuts.require(); }

    static HGeometry box(double x, double y, double w, double h) {
        return new DefaultHPolygon(HPoint.create(x, y), HPoint.create(x + w, y), HPoint.create(x + w, y + h), HPoint.create(x, y + h));
    }

    @Test
    public void patchAndFeedAreOneConductor() {
        Maths.Config.setCacheEnabled(false);
        Maths.Config.setPersistenceCacheMode(CacheMode.DISABLED);
        double W = 12.45e-3, L = 16e-3, wf = 2.46e-3, xf = 2.09e-3, Lf = 20e-3;
        double fx = -W / 2 + xf;
        double edge = Double.parseDouble(System.getProperty("edge", "1e-3"));
        HGeometry geom = box(-W / 2, 0, W, L).addGeometry(box(fx, -Lf, wf, Lf));
        TestFunctions tf = TestFunctionsFactory.createRWG(geom, new MeshTriangulationOptions().setMaxEdgeLength(edge));
        MomStructure mom = new MomStructure();
        mom.setProjectType(ProjectType.PLANAR_STRUCTURE);
        mom.setDomain(Domain.ofBounds(-40e-3, 40e-3, -40e-3, 40e-3));
        mom.setBorders(WallBorders.EEEE);
        mom.setFirstBoxSpace(BoxSpace.shortCircuit(Material.substrate("d", 2.2, 0.0), 0.794e-3));
        mom.setSecondBoxSpace(BoxSpace.matchedLoad(Material.VACUUM));
        mom.setCircuitType(CircuitType.SERIAL);
        mom.setSolverType(MomSolverType.SPATIAL_MPIE);
        mom.setFrequency(7.5e9);
        mom.setTestFunctions(tf);
        mom.getHintsManager().setHint("mpieGreen", "layered");
        mom.setSources(new DefaultPlanarSources(CstPlanarSource.ofVoltage(1.0,
                Domain.ofBounds(fx, fx + wf, -Lf, -Lf + 1e-3), Axis.Y, Complex.of(50))));
        DoubleToVector[] fs = tf.toArray();
        Map<String, HTriangle> tris = new LinkedHashMap<>();
        Map<String, Integer> edgeCount = new HashMap<>();
        Map<String, double[]> edgeGeom = new HashMap<>();
        int junction = 0;
        for (DoubleToVector f : fs) {
            RWG r = RWGDeltaGapBMatrix.tryUnwrapRWG(f);
            for (HTriangle t : new HTriangle[]{r.tr1, r.tr2}) tris.put(key(t), t);
            HPoint m = r.getSharedEdgeMidpoint();
            if (Math.abs(m.y) < 1e-9 && m.x > fx && m.x < fx + wf) junction++;
        }
        double area = 0;
        for (HTriangle t : tris.values()) {
            area += t.area();
            HPoint[] p = {t.p1(), t.p2(), t.p3()};
            for (int e = 0; e < 3; e++) {
                HPoint a = p[e], b = p[(e + 1) % 3];
                String k = ek(a, b);
                edgeCount.merge(k, 1, Integer::sum);
                edgeGeom.put(k, new double[]{a.x, a.y, b.x, b.y});
            }
        }
        double perim = 0; int bndJunction = 0;
        for (Map.Entry<String, Integer> e : edgeCount.entrySet()) {
            if (e.getValue() == 1) {
                double[] g = edgeGeom.get(e.getKey());
                perim += Math.hypot(g[2] - g[0], g[3] - g[1]);
                double mx = 0.5 * (g[0] + g[2]), my = 0.5 * (g[1] + g[3]);
                if (Math.abs(my) < 1e-9 && mx > fx + 1e-9 && mx < fx + wf - 1e-9) {
                    bndJunction++;
                    System.out.printf("BOUNDARY edge on the junction: (%.4f,%.4f)-(%.4f,%.4f) mm%n", g[0]*1e3, g[1]*1e3, g[2]*1e3, g[3]*1e3);
                }
            }
            assertTrue(e.getValue() <= 2, "non-manifold edge " + e.getKey());
        }
        double expectedPerim = 2 * (W + L) - wf + 2 * Lf + wf; // patch outline minus the junction, feed sides and far end
        System.out.printf("RWG=%d triangles=%d area=%.4f mm2 (expected %.4f) perimeter=%.4f mm (expected %.4f)%n",
                fs.length, tris.size(), area * 1e6, (W * L + wf * Lf) * 1e6, perim * 1e3, expectedPerim * 1e3);
        System.out.printf("junction RWGs (shared edge on y=0 within the feed)=%d, boundary edges on junction=%d%n", junction, bndJunction);
        // bounding boxes
        double[] bb = {1e9, -1e9, 1e9, -1e9};
        for (HTriangle t : tris.values()) for (HPoint p : new HPoint[]{t.p1(), t.p2(), t.p3()}) {
            bb[0] = Math.min(bb[0], p.x); bb[1] = Math.max(bb[1], p.x); bb[2] = Math.min(bb[2], p.y); bb[3] = Math.max(bb[3], p.y);
        }
        System.out.printf("bounds x=[%.4f, %.4f] y=[%.4f, %.4f] mm%n", bb[0]*1e3, bb[1]*1e3, bb[2]*1e3, bb[3]*1e3);
        // min triangle quality
        double minAng = 180;
        for (HTriangle t : tris.values()) minAng = Math.min(minAng, minAngle(t));
        System.out.printf("min triangle angle %.2f deg%n", minAng);
        assertTrue(junction >= 2, "RWG functions must cross the patch-feed junction, found " + junction);
        assertEquals(0, bndJunction, "free boundary edges on the patch-feed junction");
        assertEquals((W * L + wf * Lf) * 1e6, area * 1e6, 1e-6, "metal area, mm2");
        assertEquals(expectedPerim * 1e3, perim * 1e3, 1e-6, "outer perimeter of the union, mm");
        assertArrayEquals(new double[]{-W / 2, W / 2, -Lf, L}, bb, 1e-12, "bounds");
    }

    static double minAngle(HTriangle t) {
        HPoint[] p = {t.p1(), t.p2(), t.p3()};
        double m = 180;
        for (int i = 0; i < 3; i++) {
            HPoint a = p[i], b = p[(i + 1) % 3], c = p[(i + 2) % 3];
            double ux = b.x - a.x, uy = b.y - a.y, vx = c.x - a.x, vy = c.y - a.y;
            m = Math.min(m, Math.toDegrees(Math.acos((ux * vx + uy * vy) / Math.hypot(ux, uy) / Math.hypot(vx, vy))));
        }
        return m;
    }

    static String pk(HPoint p) { return Math.round(p.x * 1e9) + "_" + Math.round(p.y * 1e9); }
    static String ek(HPoint a, HPoint b) { String s = pk(a), t = pk(b); return s.compareTo(t) < 0 ? s + ":" + t : t + ":" + s; }
    static String key(HTriangle t) { String[] k = {pk(t.p1()), pk(t.p2()), pk(t.p3())}; Arrays.sort(k); return String.join("|", k); }
}
