package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.extension.rf.math.Complex;

/**
 * Maps the physical reflection-coefficient plane to local chart pixels.
 *
 * <p>Γ plane: Re(Γ) to the right, Im(Γ) upwards. The chart center is Γ=0 and the
 * boundary is {@code |Γ| = gammaMax} (1 for a normal Smith chart).</p>
 */
public final class SmithTransform {

    public record ScreenPoint(double x, double y) {
    }

    private final double cx;
    private final double cy;
    private final double radius;
    private final double gammaMax;
    private final NTxBounds2D chartBounds;
    private final double centerGammaRe;
    private final double centerGammaIm;

    public SmithTransform(double cx, double cy, double radius, double gammaMax, NTxBounds2D chartBounds) {
        this(cx, cy, radius, gammaMax, chartBounds, 0, 0);
    }

    public SmithTransform(double cx, double cy, double radius, double gammaMax, NTxBounds2D chartBounds,
                          double centerGammaRe, double centerGammaIm) {
        this.cx = cx;
        this.cy = cy;
        this.radius = radius;
        this.gammaMax = gammaMax > 0 ? gammaMax : 1.0;
        this.chartBounds = chartBounds;
        this.centerGammaRe = centerGammaRe;
        this.centerGammaIm = centerGammaIm;
    }

    public static SmithTransform of(NTxBounds2D bounds, double padding, double gammaMax) {
        double w = bounds.widthX();
        double h = bounds.widthY();
        double size = Math.max(4, Math.min(w, h) - 2 * padding);
        double cx = bounds.minX() + w / 2.0;
        double cy = bounds.minY() + h / 2.0;
        NTxBounds2D chart = NTxBounds2D.ofWidth(cx - size / 2.0, cy - size / 2.0, size, size);
        return new SmithTransform(cx, cy, size / 2.0, gammaMax, chart);
    }

    public static SmithTransform of(NTxBounds2D bounds, double padding, double gammaMax,
                                    double centerX, double centerY, double radius) {
        double size = 2 * radius;
        NTxBounds2D chart = NTxBounds2D.ofWidth(centerX - radius, centerY - radius, size, size);
        return new SmithTransform(centerX, centerY, radius, gammaMax, chart);
    }

    public double centerX() {
        return cx;
    }

    public double centerY() {
        return cy;
    }

    public double radius() {
        return radius;
    }

    public double gammaMax() {
        return gammaMax;
    }

    public double centerGammaRe() {
        return centerGammaRe;
    }

    public double centerGammaIm() {
        return centerGammaIm;
    }

    public static SmithTransform zoomed(double cx, double cy, double radius,
                                        double gammaCenterRe, double gammaCenterIm,
                                        double gammaRadius) {
        NTxBounds2D b = NTxBounds2D.ofWidth(cx - radius, cy - radius, 2 * radius, 2 * radius);
        return new SmithTransform(cx, cy, radius, gammaRadius, b, gammaCenterRe, gammaCenterIm);
    }

    public double clipGamma() {
        return gammaMax;
    }

    public NTxBounds2D chartBounds() {
        return chartBounds;
    }

    public double pixelsPerGamma() {
        return radius / gammaMax;
    }

    public ScreenPoint toLocal(Complex gamma) {
        return new ScreenPoint(
                cx + radius * (gamma.re() - centerGammaRe) / gammaMax,
                cy - radius * (gamma.im() - centerGammaIm) / gammaMax
        );
    }

    public ScreenPoint toLocal(double gammaRe, double gammaIm) {
        return new ScreenPoint(
                cx + radius * (gammaRe - centerGammaRe) / gammaMax,
                cy - radius * (gammaIm - centerGammaIm) / gammaMax
        );
    }

    public Complex fromLocal(double x, double y) {
        return new Complex(
                centerGammaRe + (x - cx) * gammaMax / radius,
                centerGammaIm - (y - cy) * gammaMax / radius
        );
    }

    public double localRadius(double gammaRadius) {
        return radius * gammaRadius / gammaMax;
    }

    public double localX(double gammaRe) {
        return cx + radius * (gammaRe - centerGammaRe) / gammaMax;
    }

    public double localY(double gammaIm) {
        return cy - radius * (gammaIm - centerGammaIm) / gammaMax;
    }
}
