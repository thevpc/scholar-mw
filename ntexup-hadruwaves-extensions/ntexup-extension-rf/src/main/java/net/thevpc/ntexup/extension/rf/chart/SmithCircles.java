package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;

/**
 * Canonical circles of the Smith chart, in the physical Γ plane.
 *
 * <pre>
 *   constant r : center ( r/(1+r), 0 )        radius 1/(1+r)
 *   constant x : center ( 1, 1/x )            radius 1/|x|
 *   constant g : center ( -g/(1+g), 0 )       radius 1/(1+g)
 *   constant b : center ( -1, -1/b )          radius 1/|b|
 *   VSWR S     : center (0,0)                 radius (S-1)/(S+1)
 * </pre>
 */
public final class SmithCircles {

    private SmithCircles() {
    }

    public static final class Circle {
        public final double cx;
        public final double cy;
        public final double r;

        public Circle(double cx, double cy, double r) {
            this.cx = cx;
            this.cy = cy;
            this.r = Math.abs(r);
        }

        public Complex center() {
            return new Complex(cx, cy);
        }
    }

    public static Circle rCircle(double r) {
        return new Circle(r / (1.0 + r), 0, 1.0 / (1.0 + r));
    }

    public static Circle xCircle(double x) {
        return new Circle(1.0, 1.0 / x, 1.0 / Math.abs(x));
    }

    public static Circle gCircle(double g) {
        return new Circle(-g / (1.0 + g), 0, 1.0 / (1.0 + g));
    }

    public static Circle bCircle(double b) {
        return new Circle(-1.0, -1.0 / b, 1.0 / Math.abs(b));
    }

    public static Circle vswrCircle(double vswr) {
        double g = SmithConversions.gammaAbsFromVswr(vswr);
        return new Circle(0, 0, g);
    }

    public static Circle gammaCircle(double gammaAbs) {
        return new Circle(0, 0, Math.abs(gammaAbs));
    }

    public static Circle throughPoint(String kind, double value) {
        switch (kind == null ? "" : kind.trim().toLowerCase(java.util.Locale.ROOT)) {
            case "r":
                return rCircle(value);
            case "x":
                return xCircle(value);
            case "g":
                return gCircle(value);
            case "b":
                return bCircle(value);
            case "vswr":
                return vswrCircle(value);
            case "gamma":
                return gammaCircle(value);
            default:
                return new Circle(0, 0, value);
        }
    }

    /**
     * The constant real-part circle through a physical Γ point. For impedance
     * (series) it is a constant-r circle; for admittance (shunt) the constant-g
     * circle (the 180° rotated circle).
     */
    public static Circle realPartCircleThrough(Complex gamma, boolean admittance) {
        if (admittance) {
            Complex y = SmithConversions.yFromGamma(gamma);
            return gCircle(y.re());
        }
        Complex z = SmithConversions.zFromGamma(gamma);
        return rCircle(z.re());
    }

    public static Circle imagPartCircleThrough(Complex gamma, boolean admittance) {
        if (admittance) {
            Complex y = SmithConversions.yFromGamma(gamma);
            return bCircle(y.im());
        }
        Complex z = SmithConversions.zFromGamma(gamma);
        return xCircle(z.im());
    }

    /**
     * Rotates a circle in the Γ plane by an angle (radians). Used for the double
     * stub auxiliary circle: the g=1 circle rotated toward the load.
     */
    public static Circle rotate(Circle c, double angle) {
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Circle(c.cx * cos - c.cy * sin, c.cx * sin + c.cy * cos, c.r);
    }
}
