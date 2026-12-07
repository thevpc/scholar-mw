package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.extension.rf.math.Complex;

import java.util.ArrayList;
import java.util.List;

/**
 * Analytic circle/arc geometry in the reflection-coefficient plane.
 *
 * <p>No Java2D clipping is used: every arc is intersected with the chart
 * boundary analytically, then flattened into a polyline. Angles are in radians
 * in the Γ plane (Re right, Im up). A positive sweep is counter-clockwise.</p>
 */
public final class CircleGeometry {

    private CircleGeometry() {
    }

    /** A circular arc: {@code theta + sweep*t}, t in [0,1]. */
    public static final class Arc {
        public final double thetaStart;
        public final double sweep;

        public Arc(double thetaStart, double sweep) {
            this.thetaStart = thetaStart;
            this.sweep = sweep;
        }

        public boolean isFullCircle() {
            return Math.abs(Math.abs(sweep) - 2.0 * Math.PI) < 1e-9;
        }
    }

    /** Intersections of two circles (0, 1 or 2 points). Coincident circles return 0 points. */
    public static List<Complex> circleCircleIntersections(double cx1, double cy1, double r1,
                                                          double cx2, double cy2, double r2) {
        List<Complex> out = new ArrayList<>();
        double dx = cx2 - cx1;
        double dy = cy2 - cy1;
        double d = Math.hypot(dx, dy);
        if (d < 1e-12) {
            return out; // coincident or concentric
        }
        if (d > r1 + r2 + 1e-9 || d < Math.abs(r1 - r2) - 1e-9) {
            return out;
        }
        double a = (r1 * r1 - r2 * r2 + d * d) / (2.0 * d);
        double h2 = r1 * r1 - a * a;
        if (h2 < 0) {
            h2 = 0;
        }
        double h = Math.sqrt(h2);
        double mx = cx1 + a * dx / d;
        double my = cy1 + a * dy / d;
        if (h < 1e-12) {
            out.add(new Complex(mx, my));
            return out;
        }
        double rx = -dy * (h / d);
        double ry = dx * (h / d);
        out.add(new Complex(mx + rx, my + ry));
        out.add(new Complex(mx - rx, my - ry));
        return out;
    }

    /**
     * The portions of a circle inside the chart circle (center 0, radius
     * {@code clipR}). Returns 0, 1 or a full-circle arc.
     */
    public static List<Arc> arcsInsideCircle(double cx, double cy, double r, double clipR) {
        return arcsInsideCircleAt(cx, cy, r, 0, 0, clipR);
    }

    /**
     * Portions of a circle inside a clip circle with an arbitrary center.
     * Returned angles are relative to the circle center (cx,cy).
     */
    public static List<Arc> arcsInsideCircleAt(double cx, double cy, double r,
                                               double clipCx, double clipCy, double clipR) {
        List<Arc> out = new ArrayList<>();
        if (!(r > 1e-12) || !(clipR > 1e-12)) {
            return out;
        }
        double x = cx - clipCx;
        double y = cy - clipCy;
        double d = Math.hypot(x, y);
        if (d + r <= clipR + 1e-9) {
            out.add(new Arc(0, 2.0 * Math.PI));
            return out;
        }
        if (r >= d + clipR - 1e-9) {
            return out;
        }
        if (d >= clipR + r - 1e-9) {
            return out;
        }
        List<Complex> inter = circleCircleIntersections(x, y, r, 0, 0, clipR);
        if (inter.size() < 2) {
            return out;
        }
        double a1 = Math.atan2(inter.get(0).im() - y, inter.get(0).re() - x);
        double a2 = Math.atan2(inter.get(1).im() - y, inter.get(1).re() - x);
        double ccw = positiveSweep(a2 - a1);
        double mid = a1 + ccw / 2.0;
        double mx = x + r * Math.cos(mid);
        double my = y + r * Math.sin(mid);
        if (Math.hypot(mx, my) <= clipR + 1e-7) {
            out.add(new Arc(a1, ccw));
        } else {
            out.add(new Arc(a2, 2.0 * Math.PI - ccw));
        }
        return out;
    }

    /** Arc between two angles on a circle. direction = cw | ccw | short. */
    public static Arc arcBetween(double a1, double a2, String direction) {
        String dir = direction == null ? "short" : direction.trim().toLowerCase(java.util.Locale.ROOT);
        double ccw = positiveSweep(a2 - a1);
        switch (dir) {
            case "cw":
            case "clockwise": {
                double sweep = -positiveSweep(a1 - a2);
                if (Math.abs(sweep) < 1e-12) {
                    sweep = -2.0 * Math.PI;
                }
                return new Arc(a1, sweep);
            }
            case "ccw":
            case "counterclockwise":
            case "counter-clockwise": {
                double sweep = ccw;
                if (sweep < 1e-12) {
                    sweep = 2.0 * Math.PI;
                }
                return new Arc(a1, sweep);
            }
            default: {
                double sweep = ccw;
                if (sweep > Math.PI) {
                    sweep -= 2.0 * Math.PI;
                }
                return new Arc(a1, sweep);
            }
        }
    }

    public static double positiveSweep(double a) {
        double t = a % (2.0 * Math.PI);
        if (t < 0) {
            t += 2.0 * Math.PI;
        }
        return t;
    }

    /**
     * Flatten an arc into a polyline in Γ coordinates.
     *
     * @param tolerancePx     maximum sagitta error in local pixels (0.2 by default)
     * @param scalePxPerGamma local pixels per unit of Γ
     */
    public static double[] flattenArc(double cx, double cy, double r, Arc arc,
                                      double tolerancePx, double scalePxPerGamma) {
        double tol = tolerancePx > 0 ? tolerancePx : 0.2;
        double rPx = Math.abs(r * scalePxPerGamma);
        int n;
        if (rPx <= tol || Math.abs(arc.sweep) < 1e-12) {
            n = 2;
        } else {
            double cos = 1.0 - tol / rPx;
            if (cos < -1) {
                cos = -1;
            }
            if (cos > 1) {
                cos = 1;
            }
            double step = 2.0 * Math.acos(cos);
            if (!(step > 1e-6)) {
                step = 0.05;
            }
            n = (int) Math.ceil(Math.abs(arc.sweep) / step);
            if (n < 2) {
                n = 2;
            }
            if (n > 4096) {
                n = 4096;
            }
        }
        double[] xy = new double[2 * (n + 1)];
        for (int i = 0; i <= n; i++) {
            double a = arc.thetaStart + arc.sweep * i / (double) n;
            xy[2 * i] = cx + r * Math.cos(a);
            xy[2 * i + 1] = cy + r * Math.sin(a);
        }
        return xy;
    }

    /** Point on an arc at normalized progress t. */
    public static Complex pointOnArc(double cx, double cy, double r, Arc arc, double t) {
        double a = arc.thetaStart + arc.sweep * t;
        return new Complex(cx + r * Math.cos(a), cy + r * Math.sin(a));
    }

    /**
     * Clips a polygon (in Γ coordinates) to the disk of radius {@code clipR}.
     * Sutherland-Hodgman against a circle.
     */
    public static double[][] clipPolygonToCircle(double[] xs, double[] ys, double clipR) {
        int n = Math.min(xs.length, ys.length);
        if (n == 0) {
            return new double[][]{new double[0], new double[0]};
        }
        double[] inX = new double[n + 8];
        double[] inY = new double[n + 8];
        for (int i = 0; i < n; i++) {
            inX[i] = xs[i];
            inY[i] = ys[i];
        }
        int count = n;
        double r2 = clipR * clipR;
        double[] outX = new double[count * 2 + 8];
        double[] outY = new double[count * 2 + 8];
        int outCount = 0;
        for (int i = 0; i < count; i++) {
            int j = (i + 1) % count;
            double sx = inX[i];
            double sy = inY[i];
            double ex = inX[j];
            double ey = inY[j];
            boolean sIn = sx * sx + sy * sy <= r2 + 1e-9;
            boolean eIn = ex * ex + ey * ey <= r2 + 1e-9;
            if (eIn) {
                if (!sIn) {
                    double[] p = segmentCircleIntersection(sx, sy, ex, ey, clipR, true);
                    if (outCount < outX.length) {
                        outX[outCount] = p[0];
                        outY[outCount] = p[1];
                        outCount++;
                    }
                }
                if (outCount < outX.length) {
                    outX[outCount] = ex;
                    outY[outCount] = ey;
                    outCount++;
                }
            } else if (sIn) {
                double[] p = segmentCircleIntersection(sx, sy, ex, ey, clipR, false);
                if (outCount < outX.length) {
                    outX[outCount] = p[0];
                    outY[outCount] = p[1];
                    outCount++;
                }
            }
        }
        double[] rx = new double[outCount];
        double[] ry = new double[outCount];
        System.arraycopy(outX, 0, rx, 0, outCount);
        System.arraycopy(outY, 0, ry, 0, outCount);
        return new double[][]{rx, ry};
    }

    private static double[] segmentCircleIntersection(double sx, double sy, double ex, double ey,
                                                      double r, boolean entering) {
        double dx = ex - sx;
        double dy = ey - sy;
        double a = dx * dx + dy * dy;
        if (a < 1e-18) {
            return new double[]{ex, ey};
        }
        double b = 2.0 * (sx * dx + sy * dy);
        double c = sx * sx + sy * sy - r * r;
        double disc = b * b - 4.0 * a * c;
        if (disc < 0) {
            return new double[]{ex, ey};
        }
        double sq = Math.sqrt(disc);
        double t1 = (-b - sq) / (2.0 * a);
        double t2 = (-b + sq) / (2.0 * a);
        double t;
        if (entering) {
            t = Math.min(t1, t2);
        } else {
            t = Math.max(t1, t2);
        }
        if (t < 0) {
            t = Math.min(t1, t2);
        }
        if (t > 1) {
            t = Math.max(t1, t2);
        }
        t = Math.max(0, Math.min(1, t));
        return new double[]{sx + t * dx, sy + t * dy};
    }

    /** Sampling of a full circle, used to fill regions. */
    public static double[][] sampleCircle(double cx, double cy, double r, int n) {
        if (n < 8) {
            n = 8;
        }
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            double a = 2.0 * Math.PI * i / n;
            xs[i] = cx + r * Math.cos(a);
            ys[i] = cy + r * Math.sin(a);
        }
        return new double[][]{xs, ys};
    }

    /**
     * Polygon of the intersection of a disk (cx,cy,r) and the chart disk
     * (center 0, radius clipR). Returns a closed polygon (no duplicated last
     * point) or an empty array when the disks do not overlap.
     */
    public static double[][] intersectionPolygon(double cx, double cy, double r, double clipR) {
        if (!(r > 0) || !(clipR > 0)) {
            return new double[][]{new double[0], new double[0]};
        }
        double d = Math.hypot(cx, cy);
        if (d + r <= clipR + 1e-9) {
            return sampleCircle(cx, cy, r, 120);
        }
        if (d + clipR <= r + 1e-9) {
            return sampleCircle(0, 0, clipR, 120);
        }
        if (d >= r + clipR - 1e-9) {
            return new double[][]{new double[0], new double[0]};
        }
        List<Complex> inter = circleCircleIntersections(cx, cy, r, 0, 0, clipR);
        if (inter.size() < 2) {
            return new double[][]{new double[0], new double[0]};
        }
        Complex p1 = inter.get(0);
        Complex p2 = inter.get(1);
        // region arc inside the clip disk
        double a1 = Math.atan2(p1.im() - cy, p1.re() - cx);
        double a2 = Math.atan2(p2.im() - cy, p2.re() - cx);
        double ccwA = positiveSweep(a2 - a1);
        double midA = a1 + ccwA / 2.0;
        double mxA = cx + r * Math.cos(midA);
        double myA = cy + r * Math.sin(midA);
        double startA;
        double sweepA;
        if (Math.hypot(mxA, myA) <= clipR + 1e-7) {
            startA = a1;
            sweepA = ccwA;
        } else {
            startA = a2;
            sweepA = 2.0 * Math.PI - ccwA;
        }
        Complex regionStart = new Complex(cx + r * Math.cos(startA), cy + r * Math.sin(startA));
        Complex regionEnd = new Complex(cx + r * Math.cos(startA + sweepA), cy + r * Math.sin(startA + sweepA));
        // clip arc from regionEnd back to regionStart, inside the region disk
        double b1 = Math.atan2(regionEnd.im(), regionEnd.re());
        double b2 = Math.atan2(regionStart.im(), regionStart.re());
        double ccwB = positiveSweep(b2 - b1);
        double midB = b1 + ccwB / 2.0;
        double mxB = clipR * Math.cos(midB);
        double myB = clipR * Math.sin(midB);
        double startB;
        double sweepB;
        if (Math.hypot(mxB - cx, myB - cy) <= r + 1e-7) {
            startB = b1;
            sweepB = ccwB;
        } else {
            startB = b2;
            sweepB = 2.0 * Math.PI - ccwB;
        }
        int na = Math.max(8, (int) Math.ceil(Math.abs(sweepA) / (2 * Math.PI) * 120));
        int nb = Math.max(8, (int) Math.ceil(Math.abs(sweepB) / (2 * Math.PI) * 120));
        int total = na + nb;
        double[] xs = new double[total];
        double[] ys = new double[total];
        int k = 0;
        for (int i = 0; i < na; i++) {
            double a = startA + sweepA * i / (double) na;
            xs[k] = cx + r * Math.cos(a);
            ys[k] = cy + r * Math.sin(a);
            k++;
        }
        for (int i = 0; i < nb; i++) {
            double a = startB + sweepB * i / (double) nb;
            xs[k] = clipR * Math.cos(a);
            ys[k] = clipR * Math.sin(a);
            k++;
        }
        return new double[][]{xs, ys};
    }

    public static double angleOf(double cx, double cy, Complex p) {
        return Math.atan2(p.im() - cy, p.re() - cx);
    }
}
