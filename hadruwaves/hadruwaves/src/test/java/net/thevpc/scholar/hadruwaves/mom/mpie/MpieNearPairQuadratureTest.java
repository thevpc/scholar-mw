package net.thevpc.scholar.hadruwaves.mom.mpie;

import net.thevpc.scholar.hadrumaths.Complex;
import net.thevpc.scholar.hadrumaths.geom.DefaultHTriangle;
import net.thevpc.scholar.hadrumaths.geom.HPoint;
import net.thevpc.scholar.hadrumaths.geom.HTriangle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Near-pair interactions of MpiePotentialHelper against a reference that subdivides the outer
 * (observation) triangle 4^6 times. The hard cases are a large triangle next to a small or sliver
 * neighbour: the inner potential of the small triangle peaks sharply over the large one near the
 * shared edge/vertex. A single 7-point outer rule missed this by several % and made the layered MPIE
 * matrix mesh-dependent (Sheen patch: feed-line eps_eff 1.77-1.85 at 0.8 mm instead of 1.91).
 */
public class MpieNearPairQuadratureTest {

    private static final MpiePotentialHelper.Kernel STATIC = new MpiePotentialHelper.Kernel() {
        @Override
        public Complex smoothA(double R) {
            return Complex.ZERO;
        }

        @Override
        public Complex smoothV(double R) {
            return Complex.ZERO;
        }
    };

    private static HTriangle tri(double ax, double ay, double bx, double by, double cx, double cy) {
        return new DefaultHTriangle(HPoint.create(ax, ay), HPoint.create(bx, by), HPoint.create(cx, cy));
    }

    private static HPoint mid(HPoint a, HPoint b) {
        return HPoint.create((a.x + b.x) / 2, (a.y + b.y) / 2);
    }

    /** {scalar, vector} 1/R integrals with the outer triangle split lev times (7 points on each leaf). */
    private static double[] reference(HTriangle ta, HPoint va, HTriangle tb, HPoint vb, int lev) {
        if (lev == 0) {
            MpiePotentialHelper.InteractionResult r = oneLeaf(ta, va, tb, vb);
            return new double[]{r.scalarIntegral.getReal(), r.vectorIntegral.getReal()};
        }
        HPoint a = ta.p1(), b = ta.p2(), c = ta.p3();
        HPoint ab = mid(a, b), bc = mid(b, c), ca = mid(c, a);
        HTriangle[] kids = {new DefaultHTriangle(a, ab, ca), new DefaultHTriangle(ab, b, bc),
                new DefaultHTriangle(ca, bc, c), new DefaultHTriangle(ab, bc, ca)};
        double[] s = new double[2];
        for (HTriangle k : kids) {
            double[] r = reference(k, va, tb, vb, lev - 1);
            s[0] += r[0];
            s[1] += r[1];
        }
        return s;
    }

    /** 7-point outer rule on one leaf, Wilton closed form inside: the integrand the helper evaluates. */
    private static MpiePotentialHelper.InteractionResult oneLeaf(HTriangle ta, HPoint va, HTriangle tb, HPoint vb) {
        double sx = 0, sa = 0;
        // plain 7-point Cowper rule (the rule the helper used over the whole outer triangle before)
        double sq = Math.sqrt(15.0);
        double a1 = (9 - 2 * sq) / 21, b1 = (6 + sq) / 21, a2 = (9 + 2 * sq) / 21, b2 = (6 - sq) / 21;
        double[][] pts = {{1 / 3.0, 1 / 3.0, 1 / 3.0}, {a1, b1, b1}, {b1, a1, b1}, {b1, b1, a1}, {a2, b2, b2}, {b2, a2, b2}, {b2, b2, a2}};
        double w1 = (155 - sq) / 1200, w2 = (155 + sq) / 1200;
        double[] ws = {0.225, w1, w1, w1, w2, w2, w2};
        for (int i = 0; i < pts.length; i++) {
            double rx = pts[i][0] * ta.p1().x + pts[i][1] * ta.p2().x + pts[i][2] * ta.p3().x;
            double ry = pts[i][0] * ta.p1().y + pts[i][1] * ta.p2().y + pts[i][2] * ta.p3().y;
            double phi = WiltonPotentialIntegrals.integrateScalarPotential(rx, ry, tb);
            double[] lin = WiltonPotentialIntegrals.integrateLinearPotential(rx, ry, vb.x, vb.y, tb);
            sx += ws[i] * phi;
            sa += ws[i] * (lin[0] * (rx - va.x) + lin[1] * (ry - va.y));
        }
        double f = ta.area() / (4 * Math.PI);
        return new MpiePotentialHelper.InteractionResult(Complex.of(sx * f), Complex.of(sa * f));
    }

    private static void check(String name, HTriangle ta, HPoint va, HTriangle tb, HPoint vb, double tol) {
        double[] ref = reference(ta, va, tb, vb, 6);
        double[] old = reference(ta, va, tb, vb, 0);
        MpiePotentialHelper.InteractionResult got = MpiePotentialHelper.computeTriangleInteraction(ta, va, tb, vb, STATIC);
        double ePhi = Math.abs(got.scalarIntegral.getReal() / ref[0] - 1);
        double eA = Math.abs(got.vectorIntegral.getReal() / ref[1] - 1);
        double oPhi = Math.abs(old[0] / ref[0] - 1);
        double oA = Math.abs(old[1] / ref[1] - 1);
        System.out.printf("%-28s scalar err %.2e (single 7-pt %.2e)  vector err %.2e (single 7-pt %.2e)%n", name, ePhi, oPhi, eA, oA);
        assertEquals(0, got.scalarIntegral.getImag(), 1e-30);
        assertTrue(ePhi < tol, name + ": scalar relative error " + ePhi);
        assertTrue(eA < 2.5 * tol, name + ": vector relative error " + eA);
        // the single 7-point outer rule is the defect this guards against: require a clear gain over it
        assertTrue(ePhi < oPhi / 2.5 && eA < oA / 3, name + ": no gain over the single 7-point outer rule");
    }

    @Test
    public void largeTriangleNextToSliver() {
        // 1 mm triangle sharing its bottom edge's left part with a 1 mm x 0.05 mm sliver below it
        HTriangle big = tri(0, 0, 1e-3, 0, 0.3e-3, 0.9e-3);
        HTriangle sliver = tri(0, 0, 0.5e-3, -0.05e-3, 1e-3, 0);
        // 20:1 sliver, the worst case: 1.6% / 7.3% with the single rule, 0.6% / 1.7% with one split
        check("big over sliver (edge)", big, big.p3(), sliver, sliver.p2(), 8e-3);
    }

    @Test
    public void largeTriangleNextToSmallAtVertex() {
        // a 0.1 mm triangle touching the 1 mm triangle at one vertex only
        HTriangle big = tri(0, 0, 1e-3, 0, 0.4e-3, 0.8e-3);
        HTriangle small = tri(1e-3, 0, 1.05e-3, -0.09e-3, 1.1e-3, 0);
        check("big next to small (vertex)", big, big.p1(), small, small.p2(), 1e-3);  // 0.36% / 0.98% -> 0.04% / 0.20%
    }

    @Test
    public void equalNeighboursUnchanged() {
        // regular adjacent pair: both rules are accurate; guards against breaking the common case
        HTriangle a = tri(0, 0, 1e-3, 0, 0.5e-3, 0.866e-3);
        HTriangle b = tri(0, 0, 0.5e-3, -0.866e-3, 1e-3, 0);
        check("equilateral neighbours", a, a.p3(), b, b.p2(), 1e-3); // 0.44% / 0.68% -> 0.07% / 0.08%
    }

    @Test
    public void legacyKernelUsesTheSameOuterRule() {
        // static limit (k -> 0) of the legacy image kernel without substrate: only the 1/R term is left
        HTriangle big = tri(0, 0, 1e-3, 0, 0.3e-3, 0.9e-3);
        HTriangle sliver = tri(0, 0, 0.5e-3, -0.05e-3, 1e-3, 0);
        MpiePotentialHelper.InteractionResult viaKernel = MpiePotentialHelper.computeTriangleInteraction(big, big.p3(), sliver, sliver.p2(), STATIC);
        MpiePotentialHelper.InteractionResult legacy = MpiePotentialHelper.computeTriangleInteraction(big, big.p3(), sliver, sliver.p2(), 1e-9, 1e-9, 0);
        assertEquals(viaKernel.scalarIntegral.getReal(), legacy.scalarIntegral.getReal(), 1e-9 * Math.abs(viaKernel.scalarIntegral.getReal()));
        assertEquals(viaKernel.vectorIntegral.getReal(), legacy.vectorIntegral.getReal(), 1e-9 * Math.abs(viaKernel.vectorIntegral.getReal()));
    }

    @Test
    public void outerRuleWeightsAndPoints() {
        double sw = 0;
        for (int i = 0; i < MpiePotentialHelper.NEAR_OUTER_WEIGHTS.length; i++) {
            sw += MpiePotentialHelper.NEAR_OUTER_WEIGHTS[i];
            double[] q = MpiePotentialHelper.NEAR_OUTER_POINTS[i];
            assertEquals(1, q[0] + q[1] + q[2], 1e-14);
            assertTrue(q[0] > 0 && q[1] > 0 && q[2] > 0);
        }
        assertEquals(28, MpiePotentialHelper.NEAR_OUTER_WEIGHTS.length);
        assertEquals(1, sw, 1e-14);
    }
}
