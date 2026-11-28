package net.thevpc.scholar.hadruwaves.mom.mpie;

import net.thevpc.scholar.hadrumaths.Complex;
import net.thevpc.scholar.hadrumaths.geom.HPoint;
import net.thevpc.scholar.hadrumaths.geom.HTriangle;

/**
 * Evaluates scalar and vector potential interactions between two planar triangles
 * in the Spatial-Domain Mixed Potential Integral Equation (MPIE).
 *
 * <p>Uses closed-form Wilton singularity extraction for self and near triangle pairs
 * (outer integral over the smaller triangle, split into midpoint sub-triangles),
 * and Gaussian quadrature for the smooth remainder and far pairs.</p>
 */
public final class MpiePotentialHelper {

    // 7-point symmetric Gauss-Legendre quadrature on simplex (Cowper 1973)
    private static final double SQ15 = Math.sqrt(15.0);
    private static final double A1 = (9.0 - 2.0 * SQ15) / 21.0;
    private static final double B1 = (6.0 + SQ15) / 21.0;
    private static final double A2 = (9.0 + 2.0 * SQ15) / 21.0;
    private static final double B2 = (6.0 - SQ15) / 21.0;

    private static final double[][] GAUSS_7_POINTS = {
            {1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0},
            {A1, B1, B1},
            {B1, A1, B1},
            {B1, B1, A1},
            {A2, B2, B2},
            {B2, A2, B2},
            {B2, B2, A2}
    };

    private static final double[] GAUSS_7_WEIGHTS = {
            0.225,
            (155.0 - SQ15) / 1200.0,
            (155.0 - SQ15) / 1200.0,
            (155.0 - SQ15) / 1200.0,
            (155.0 + SQ15) / 1200.0,
            (155.0 + SQ15) / 1200.0,
            (155.0 + SQ15) / 1200.0
    };

    // 4-point Gauss quadrature on simplex (degree 3)
    private static final double[][] GAUSS_4_POINTS = {
            {1.0 / 3.0, 1.0 / 3.0, 1.0 / 3.0},
            {3.0 / 5.0, 1.0 / 5.0, 1.0 / 5.0},
            {1.0 / 5.0, 3.0 / 5.0, 1.0 / 5.0},
            {1.0 / 5.0, 1.0 / 5.0, 3.0 / 5.0}
    };

    private static final double[] GAUSS_4_WEIGHTS = {
            -9.0 / 16.0,
            25.0 / 48.0,
            25.0 / 48.0,
            25.0 / 48.0
    };

    /**
     * Outer (observation) rules for near pairs: the 7-point rule on the midpoint sub-triangles of the
     * outer triangle (barycentric coordinates of the parent, weights summing to 1); one level (28 points)
     * for distinct triangles, two levels (112 points) for a triangle with itself.
     * <p>The inner potential of a neighbouring small or sliver triangle peaks sharply near the shared
     * edge/vertex; 7 points over the whole outer triangle under-resolve it and make the matrix
     * mesh-dependent (Sheen patch: feed eps_eff 1.77-1.85 at 0.8 mm instead of 1.91). The pair integral
     * is symmetric, so the smaller triangle is taken as the outer one: the closed-form inner integral then
     * carries the larger triangle, and the outer points only have to resolve the small one.</p>
     */
    static final double[][] NEAR_OUTER_POINTS;
    static final double[] NEAR_OUTER_WEIGHTS;
    static final double[][] SELF_OUTER_POINTS;
    static final double[] SELF_OUTER_WEIGHTS;

    static {
        java.util.List<double[][]> one = new java.util.ArrayList<>();
        java.util.List<double[][]> two = new java.util.ArrayList<>();
        double[][] parent = {{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
        for (double[][] t : split(parent)) {
            one.add(t);
            two.addAll(split(t));
        }
        Object[] r1 = outerRule(one), r2 = outerRule(two);
        NEAR_OUTER_POINTS = (double[][]) r1[0];
        NEAR_OUTER_WEIGHTS = (double[]) r1[1];
        SELF_OUTER_POINTS = (double[][]) r2[0];
        SELF_OUTER_WEIGHTS = (double[]) r2[1];
    }

    /** the 4 midpoint sub-triangles of a triangle given by the barycentric coordinates of its corners */
    private static java.util.List<double[][]> split(double[][] t) {
        double[] m01 = new double[3], m12 = new double[3], m20 = new double[3];
        for (int c = 0; c < 3; c++) {
            m01[c] = (t[0][c] + t[1][c]) / 2;
            m12[c] = (t[1][c] + t[2][c]) / 2;
            m20[c] = (t[2][c] + t[0][c]) / 2;
        }
        return java.util.Arrays.asList(
                new double[][]{t[0], m01, m20},
                new double[][]{m01, t[1], m12},
                new double[][]{m20, m12, t[2]},
                new double[][]{m01, m12, m20});
    }

    /** {points, weights}: the 7-point rule mapped onto each sub-triangle (all of equal area) */
    private static Object[] outerRule(java.util.List<double[][]> subs) {
        int n = GAUSS_7_POINTS.length;
        double[][] pts = new double[subs.size() * n][3];
        double[] ws = new double[subs.size() * n];
        for (int s = 0; s < subs.size(); s++) {
            double[][] sub = subs.get(s);
            for (int i = 0; i < n; i++) {
                for (int c = 0; c < 3; c++) {
                    pts[s * n + i][c] = GAUSS_7_POINTS[i][0] * sub[0][c] + GAUSS_7_POINTS[i][1] * sub[1][c] + GAUSS_7_POINTS[i][2] * sub[2][c];
                }
                ws[s * n + i] = GAUSS_7_WEIGHTS[i] / subs.size();
            }
        }
        return new Object[]{pts, ws};
    }

    /** same three vertices, in any order (each RWG keeps its own copies of its triangles) */
    static boolean sameTriangle(HTriangle a, HTriangle b) {
        double tol = 1e-9 * a.longestEdge();
        HPoint[] pa = {a.p1(), a.p2(), a.p3()}, pb = {b.p1(), b.p2(), b.p3()};
        for (HPoint p : pa) {
            boolean found = false;
            for (HPoint q : pb) {
                if (Math.abs(p.x - q.x) <= tol && Math.abs(p.y - q.y) <= tol) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    public static class InteractionResult {
        public final Complex scalarIntegral;
        public final Complex vectorIntegral;

        public InteractionResult(Complex scalarIntegral, Complex vectorIntegral) {
            this.scalarIntegral = scalarIntegral;
            this.vectorIntegral = vectorIntegral;
        }
    }

    private MpiePotentialHelper() {
    }

    /**
     * Smooth (non-1/R) parts of the vector- and scalar-potential kernels, in "g units": the full
     * kernels are g_A(R) = 1/R + smoothA(R) and g_V(R) = 1/R + smoothV(R); the physical constants
     * (mu0/(4 pi), 1/(4 pi eps0 epsSingular)) are applied by the caller.
     */
    public interface Kernel {
        Complex smoothA(double R);

        Complex smoothV(double R);
    }

    /** Kernel backed by the tabulated grounded-slab Sommerfeld remainders. */
    public static Kernel layeredKernel(GroundedSlabGreen.Table table) {
        return new Kernel() {
            @Override
            public Complex smoothA(double R) {
                GroundedSlabGreen.Cx c = table.remA(R);
                return Complex.of(c.re, c.im);
            }

            @Override
            public Complex smoothV(double R) {
                GroundedSlabGreen.Cx c = table.remV(R);
                return Complex.of(c.re, c.im);
            }
        };
    }

    /**
     * Same integrals as {@link #computeTriangleInteraction(HTriangle, HPoint, HTriangle, HPoint, double, double, double)}
     * but with distinct vector- and scalar-potential kernels: scalarIntegral uses g_V, vectorIntegral g_A.
     * The 1/R part is integrated in closed form (Wilton) for near pairs.
     */
    public static InteractionResult computeTriangleInteraction(
            HTriangle ta, HPoint va,
            HTriangle tb, HPoint vb,
            Kernel kernel) {
        double areaA = ta.area();
        double areaB = tb.area();
        if (areaA <= 1e-15 || areaB <= 1e-15) {
            return new InteractionResult(Complex.ZERO, Complex.ZERO);
        }
        double distCent = ta.getBarycenter().distance(tb.getBarycenter());
        boolean isNear = distCent < 1.5 * (ta.longestEdge() + tb.longestEdge());
        double inv4Pi = 1.0 / (4.0 * Math.PI);
        Complex totalPhi = Complex.ZERO;
        Complex totalA = Complex.ZERO;
        if (isNear) {
            if (areaB < areaA) { // symmetric pair integral: the smaller triangle is the outer one
                HTriangle t = ta;
                ta = tb;
                tb = t;
                HPoint v = va;
                va = vb;
                vb = v;
                double ar = areaA;
                areaA = areaB;
                areaB = ar;
            }
            boolean self = sameTriangle(ta, tb);
            double[][] op = self ? SELF_OUTER_POINTS : NEAR_OUTER_POINTS;
            double[] ow = self ? SELF_OUTER_WEIGHTS : NEAR_OUTER_WEIGHTS;
            for (int i = 0; i < op.length; i++) {
                double wa = ow[i];
                double rx = op[i][0] * ta.p1().x + op[i][1] * ta.p2().x + op[i][2] * ta.p3().x;
                double ry = op[i][0] * ta.p1().y + op[i][1] * ta.p2().y + op[i][2] * ta.p3().y;
                double singPhi = WiltonPotentialIntegrals.integrateScalarPotential(rx, ry, tb);
                double[] singA = WiltonPotentialIntegrals.integrateLinearPotential(rx, ry, vb.x, vb.y, tb);
                Complex smoothPhi = Complex.ZERO;
                Complex smoothAx = Complex.ZERO;
                Complex smoothAy = Complex.ZERO;
                for (int j = 0; j < GAUSS_7_POINTS.length; j++) {
                    double wb = GAUSS_7_WEIGHTS[j];
                    double px = GAUSS_7_POINTS[j][0] * tb.p1().x + GAUSS_7_POINTS[j][1] * tb.p2().x + GAUSS_7_POINTS[j][2] * tb.p3().x;
                    double py = GAUSS_7_POINTS[j][0] * tb.p1().y + GAUSS_7_POINTS[j][1] * tb.p2().y + GAUSS_7_POINTS[j][2] * tb.p3().y;
                    double R = Math.hypot(rx - px, ry - py);
                    Complex gA = kernel.smoothA(R);
                    Complex gV = kernel.smoothV(R);
                    smoothPhi = smoothPhi.plus(gV.mul(wb));
                    smoothAx = smoothAx.plus(gA.mul(wb * (px - vb.x)));
                    smoothAy = smoothAy.plus(gA.mul(wb * (py - vb.y)));
                }
                Complex innerPhi = Complex.of(singPhi, 0).plus(smoothPhi.mul(areaB)).mul(inv4Pi);
                Complex innerAx = Complex.of(singA[0], 0).plus(smoothAx.mul(areaB)).mul(inv4Pi);
                Complex innerAy = Complex.of(singA[1], 0).plus(smoothAy.mul(areaB)).mul(inv4Pi);
                Complex dotA = innerAx.mul(rx - va.x).plus(innerAy.mul(ry - va.y));
                totalPhi = totalPhi.plus(innerPhi.mul(wa));
                totalA = totalA.plus(dotA.mul(wa));
            }
            return new InteractionResult(totalPhi.mul(areaA), totalA.mul(areaA));
        }
        for (int i = 0; i < GAUSS_4_POINTS.length; i++) {
            double wa = GAUSS_4_WEIGHTS[i];
            double rx = GAUSS_4_POINTS[i][0] * ta.p1().x + GAUSS_4_POINTS[i][1] * ta.p2().x + GAUSS_4_POINTS[i][2] * ta.p3().x;
            double ry = GAUSS_4_POINTS[i][0] * ta.p1().y + GAUSS_4_POINTS[i][1] * ta.p2().y + GAUSS_4_POINTS[i][2] * ta.p3().y;
            for (int j = 0; j < GAUSS_4_POINTS.length; j++) {
                double wb = GAUSS_4_WEIGHTS[j];
                double px = GAUSS_4_POINTS[j][0] * tb.p1().x + GAUSS_4_POINTS[j][1] * tb.p2().x + GAUSS_4_POINTS[j][2] * tb.p3().x;
                double py = GAUSS_4_POINTS[j][0] * tb.p1().y + GAUSS_4_POINTS[j][1] * tb.p2().y + GAUSS_4_POINTS[j][2] * tb.p3().y;
                double R = Math.hypot(rx - px, ry - py);
                Complex invR = Complex.of(1 / R);
                Complex gA = invR.plus(kernel.smoothA(R)).mul(inv4Pi);
                Complex gV = invR.plus(kernel.smoothV(R)).mul(inv4Pi);
                double w = wa * wb;
                double dot = (rx - va.x) * (px - vb.x) + (ry - va.y) * (py - vb.y);
                totalPhi = totalPhi.plus(gV.mul(w));
                totalA = totalA.plus(gA.mul(w * dot));
            }
        }
        double areaFactor = areaA * areaB;
        return new InteractionResult(totalPhi.mul(areaFactor), totalA.mul(areaFactor));
    }

    /**
     * Computes the scalar and vector potential interaction between triangle Ta
     * (with free vertex va) and triangle Tb (with free vertex vb).
     *
     * @param ta observation triangle
     * @param va free vertex associated with ta
     * @param tb source triangle
     * @param vb free vertex associated with tb
     * @param k  wavenumber in dielectric/effective medium
     * @param h  substrate thickness (image theory at 2h; if &lt;= 0, free space)
     * @return interaction result containing scalar and vector integrals
     */
    public static InteractionResult computeTriangleInteraction(
            HTriangle ta, HPoint va,
            HTriangle tb, HPoint vb,
            double k, double h) {
        return computeTriangleInteraction(ta, va, tb, vb, k, k, h);
    }

    /**
     * Computes the scalar and vector potential interaction between triangle Ta
     * (with free vertex va) and triangle Tb (with free vertex vb).
     *
     * @param ta observation triangle
     * @param va free vertex associated with ta
     * @param tb source triangle
     * @param vb free vertex associated with tb
     * @param k  wavenumber in dielectric/effective medium (reactive near fields)
     * @param k0 free-space wavenumber in air (far-field radiation damping)
     * @param h  substrate thickness (image theory at 2h; if &lt;= 0, free space)
     * @return interaction result containing scalar and vector integrals
     */
    public static InteractionResult computeTriangleInteraction(
            HTriangle ta, HPoint va,
            HTriangle tb, HPoint vb,
            double k, double k0, double h) {

        double areaA = ta.area();
        double areaB = tb.area();
        if (areaA <= 1e-15 || areaB <= 1e-15) {
            return new InteractionResult(Complex.ZERO, Complex.ZERO);
        }

        HPoint ca = ta.getBarycenter();
        HPoint cb = tb.getBarycenter();
        double distCent = ca.distance(cb);
        double sizeA = ta.longestEdge();
        double sizeB = tb.longestEdge();

        // Check if near or far
        boolean isNear = distCent < 1.5 * (sizeA + sizeB);

        if (isNear) {
            return computeNearInteraction(ta, va, tb, vb, k, k0, h, areaA, areaB);
        } else {
            return computeFarInteraction(ta, va, tb, vb, k, k0, h, areaA, areaB);
        }
    }

    private static InteractionResult computeNearInteraction(
            HTriangle ta, HPoint va,
            HTriangle tb, HPoint vb,
            double k, double k0, double h,
            double areaA, double areaB) {

        Complex totalPhi = Complex.ZERO;
        Complex totalA = Complex.ZERO;

        if (areaB < areaA) { // symmetric pair integral: the smaller triangle is the outer one
            HTriangle t = ta;
            ta = tb;
            tb = t;
            HPoint v = va;
            va = vb;
            vb = v;
            double ar = areaA;
            areaA = areaB;
            areaB = ar;
        }
        boolean self = sameTriangle(ta, tb);
        double[][] op = self ? SELF_OUTER_POINTS : NEAR_OUTER_POINTS;
        double[] ow = self ? SELF_OUTER_WEIGHTS : NEAR_OUTER_WEIGHTS;
        // Outer integral over Ta: 7-point rule on its midpoint sub-triangles (see NEAR_OUTER_POINTS)
        for (int i = 0; i < op.length; i++) {
            double wa = ow[i];
            double rx = op[i][0] * ta.p1().x + op[i][1] * ta.p2().x + op[i][2] * ta.p3().x;
            double ry = op[i][0] * ta.p1().y + op[i][1] * ta.p2().y + op[i][2] * ta.p3().y;

            // 1. Singular 1/R part via Wilton closed-form integrals
            double singPhi = WiltonPotentialIntegrals.integrateScalarPotential(rx, ry, tb);
            double[] singA = WiltonPotentialIntegrals.integrateLinearPotential(rx, ry, vb.x, vb.y, tb);

            // 2. Smooth remainder: (cos(kR) - 1)/R - cos(k R_img)/R_img - j sin(k0 R)/R
            // Integrated over Tb using 7-point Gauss quadrature
            Complex smoothPhi = Complex.ZERO;
            Complex smoothAx = Complex.ZERO;
            Complex smoothAy = Complex.ZERO;

            for (int j = 0; j < GAUSS_7_POINTS.length; j++) {
                double wb = GAUSS_7_WEIGHTS[j];
                double px = GAUSS_7_POINTS[j][0] * tb.p1().x + GAUSS_7_POINTS[j][1] * tb.p2().x + GAUSS_7_POINTS[j][2] * tb.p3().x;
                double py = GAUSS_7_POINTS[j][0] * tb.p1().y + GAUSS_7_POINTS[j][1] * tb.p2().y + GAUSS_7_POINTS[j][2] * tb.p3().y;

                double dx = rx - px;
                double dy = ry - py;
                double R = Math.hypot(dx, dy);

                Complex gSmooth = evalSmoothGreen(R, k, k0, h);

                smoothPhi = smoothPhi.plus(gSmooth.mul(wb));

                double vbx = px - vb.x;
                double vby = py - vb.y;
                smoothAx = smoothAx.plus(gSmooth.mul(wb * vbx));
                smoothAy = smoothAy.plus(gSmooth.mul(wb * vby));
            }
            smoothPhi = smoothPhi.mul(areaB);
            smoothAx = smoothAx.mul(areaB);
            smoothAy = smoothAy.mul(areaB);

            // Full inner potential at (rx, ry) = (sing + smooth) / (4 * PI)
            double inv4Pi = 1.0 / (4.0 * Math.PI);
            Complex innerPhi = Complex.of(singPhi, 0).plus(smoothPhi).mul(inv4Pi);
            Complex innerAx = Complex.of(singA[0], 0).plus(smoothAx).mul(inv4Pi);
            Complex innerAy = Complex.of(singA[1], 0).plus(smoothAy).mul(inv4Pi);

            // Dot with (r - va) for vector potential
            double drx = rx - va.x;
            double dry = ry - va.y;
            Complex dotA = innerAx.mul(drx).plus(innerAy.mul(dry));

            totalPhi = totalPhi.plus(innerPhi.mul(wa));
            totalA = totalA.plus(dotA.mul(wa));
        }

        totalPhi = totalPhi.mul(areaA);
        totalA = totalA.mul(areaA);

        return new InteractionResult(totalPhi, totalA);
    }

    private static InteractionResult computeFarInteraction(
            HTriangle ta, HPoint va,
            HTriangle tb, HPoint vb,
            double k, double k0, double h,
            double areaA, double areaB) {

        Complex totalPhi = Complex.ZERO;
        Complex totalA = Complex.ZERO;

        for (int i = 0; i < GAUSS_4_POINTS.length; i++) {
            double wa = GAUSS_4_WEIGHTS[i];
            double rx = GAUSS_4_POINTS[i][0] * ta.p1().x + GAUSS_4_POINTS[i][1] * ta.p2().x + GAUSS_4_POINTS[i][2] * ta.p3().x;
            double ry = GAUSS_4_POINTS[i][0] * ta.p1().y + GAUSS_4_POINTS[i][1] * ta.p2().y + GAUSS_4_POINTS[i][2] * ta.p3().y;
            double dra_x = rx - va.x;
            double dra_y = ry - va.y;

            for (int j = 0; j < GAUSS_4_POINTS.length; j++) {
                double wb = GAUSS_4_WEIGHTS[j];
                double px = GAUSS_4_POINTS[j][0] * tb.p1().x + GAUSS_4_POINTS[j][1] * tb.p2().x + GAUSS_4_POINTS[j][2] * tb.p3().x;
                double py = GAUSS_4_POINTS[j][0] * tb.p1().y + GAUSS_4_POINTS[j][1] * tb.p2().y + GAUSS_4_POINTS[j][2] * tb.p3().y;
                double drb_x = px - vb.x;
                double drb_y = py - vb.y;

                double R = Math.hypot(rx - px, ry - py);
                Complex G = evalFullGreen(R, k, k0, h);
                double w = wa * wb;

                totalPhi = totalPhi.plus(G.mul(w));

                double dot = dra_x * drb_x + dra_y * drb_y;
                totalA = totalA.plus(G.mul(w * dot));
            }
        }

        double areaFactor = areaA * areaB;
        totalPhi = totalPhi.mul(areaFactor);
        totalA = totalA.mul(areaFactor);

        return new InteractionResult(totalPhi, totalA);
    }

    private static Complex evalSmoothGreen(double R, double k, double k0, double h) {
        // (cos(kR) - 1) / R - cos(k R_img) / R_img for real part
        // -sin(k0 R) / R for imaginary part (radiation damping into upper air half-space)
        double realTerm;
        if (R < 1e-10) {
            realTerm = -0.5 * k * k * R;
        } else {
            double kr = k * R;
            realTerm = (Math.cos(kr) - 1.0) / R;
        }

        if (h > 0) {
            double rImg = Math.sqrt(R * R + 4.0 * h * h);
            double krImg = k * rImg;
            realTerm -= Math.cos(krImg) / rImg;
        }

        double imagTerm;
        if (R < 1e-10) {
            imagTerm = -k0;
        } else {
            imagTerm = -Math.sin(k0 * R) / R;
        }

        return Complex.of(realTerm, imagTerm);
    }

    private static Complex evalFullGreen(double R, double k, double k0, double h) {
        double inv4Pi = 1.0 / (4.0 * Math.PI);
        if (R < 1e-15) {
            R = 1e-15;
        }
        double kr = k * R;
        double realTerm = Math.cos(kr) / R;

        if (h > 0) {
            double rImg = Math.sqrt(R * R + 4.0 * h * h);
            double krImg = k * rImg;
            realTerm -= Math.cos(krImg) / rImg;
        }

        double imagTerm = -Math.sin(k0 * R) / R;

        return Complex.of(realTerm, imagTerm).mul(inv4Pi);
    }
}

