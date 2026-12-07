package net.thevpc.ntexup.extension.rf.math;

/**
 * Immutable complex number used by the whole RF extension.
 *
 * <p>This class is pure Java (no ntexup, AWT or Swing dependency) so the
 * transmission-line and matching math can be unit-tested in isolation. The
 * chart layer is intentionally a thin view over these types.</p>
 *
 * <p>Physical conventions used by the extension (also documented in the
 * README):</p>
 * <ul>
 *   <li>reflection coefficient plane: Re(Γ) to the right, Im(Γ) upwards;</li>
 *   <li>moving toward the generator rotates Γ clockwise
 *       ({@code Γ(d)=Γ_L·e^{-j4πd}}, d in wavelengths);</li>
 *   <li>an admittance y is plotted at the physical Γ of z = 1/y, i.e.
 *       {@code Γ = (1-y)/(1+y) = -Γ_y}; the admittance grid is the impedance
 *       grid rotated by 180°.</li>
 * </ul>
 */
public final class Complex {

    public static final Complex ZERO = new Complex(0, 0);
    public static final Complex ONE = new Complex(1, 0);
    public static final Complex J = new Complex(0, 1);
    public static final Complex INF = new Complex(Double.POSITIVE_INFINITY, 0);

    private final double re;
    private final double im;

    public Complex(double re, double im) {
        this.re = re;
        this.im = im;
    }

    public static Complex of(double re) {
        return new Complex(re, 0);
    }

    public static Complex of(double re, double im) {
        return new Complex(re, im);
    }

    public static Complex polar(double modulus, double angleRad) {
        return new Complex(modulus * Math.cos(angleRad), modulus * Math.sin(angleRad));
    }

    public static Complex expJ(double angleRad) {
        return new Complex(Math.cos(angleRad), Math.sin(angleRad));
    }

    public double re() {
        return re;
    }

    public double im() {
        return im;
    }

    public double abs() {
        return Math.hypot(re, im);
    }

    public double abs2() {
        return re * re + im * im;
    }

    public double arg() {
        return Math.atan2(im, re);
    }

    public Complex add(Complex o) {
        return new Complex(re + o.re, im + o.im);
    }

    public Complex add(double x) {
        return new Complex(re + x, im);
    }

    public Complex sub(Complex o) {
        return new Complex(re - o.re, im - o.im);
    }

    public Complex mul(Complex o) {
        return new Complex(re * o.re - im * o.im, re * o.im + im * o.re);
    }

    public Complex mul(double k) {
        return new Complex(re * k, im * k);
    }

    public Complex div(Complex o) {
        double d = o.abs2();
        return new Complex((re * o.re + im * o.im) / d, (im * o.re - re * o.im) / d);
    }

    public Complex div(double k) {
        return new Complex(re / k, im / k);
    }

    public Complex inv() {
        double d = abs2();
        return new Complex(re / d, -im / d);
    }

    public Complex conj() {
        return new Complex(re, -im);
    }

    public Complex neg() {
        return new Complex(-re, -im);
    }

    public boolean isFinite() {
        return Double.isFinite(re) && Double.isFinite(im);
    }

    public boolean isNaN() {
        return Double.isNaN(re) || Double.isNaN(im);
    }

    public boolean isInfinite() {
        return Double.isInfinite(re) || Double.isInfinite(im);
    }

    public double distanceTo(Complex o) {
        return Math.hypot(re - o.re, im - o.im);
    }

    public boolean equals(Complex o, double epsilon) {
        return o != null && Math.abs(re - o.re) <= epsilon && Math.abs(im - o.im) <= epsilon;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Complex)) {
            return false;
        }
        Complex c = (Complex) o;
        return Double.compare(c.re, re) == 0 && Double.compare(c.im, im) == 0;
    }

    @Override
    public int hashCode() {
        return 31 * Double.hashCode(re) + Double.hashCode(im);
    }

    @Override
    public String toString() {
        if (im == 0) {
            return fmt(re);
        }
        if (re == 0) {
            return (im < 0 ? "-j" : "j") + fmt(Math.abs(im));
        }
        return fmt(re) + (im < 0 ? "-j" : "+j") + fmt(Math.abs(im));
    }

    private static String fmt(double v) {
        if (v == Math.rint(v) && Math.abs(v) < 1e15) {
            return String.valueOf((long) v);
        }
        return String.format(java.util.Locale.ROOT, "%.6g", v);
    }
}
