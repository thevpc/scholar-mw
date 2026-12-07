package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.renderer.NTxGraphics;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;

import java.awt.Color;
import java.awt.Font;
import java.awt.Paint;
import java.awt.Stroke;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws a Smith chart (grid, labels, scales, and generic layer primitives) using
 * only primitives available on all ntexup backends.
 *
 * <p>No {@code drawArc} (integer-quantized) and no Java2D clip is used. Every
 * circle/arc is clipped analytically by {@link CircleGeometry} and emitted as a
 * polyline.</p>
 */
public class SmithChartPainter {

    private static final double TOL_PX = 0.2;

    protected final NTxRendererContext ctx;
    protected final SmithChartModel model;
    protected final SmithStyle style;
    protected final NTxGraphics g;
    protected final SmithTransform t;
    private final boolean fillCanvas;

    public SmithChartPainter(NTxRendererContext ctx, SmithChartModel model, SmithStyle style) {
        this(ctx, model, style, false);
    }

    public SmithChartPainter(NTxRendererContext ctx, SmithChartModel model, SmithStyle style,
                             boolean fillCanvas) {
        this.ctx = ctx;
        this.model = model;
        this.style = style;
        this.g = ctx.graphics();
        this.t = model.transform;
        this.fillCanvas = fillCanvas;
    }

    public NTxRendererContext context() {
        return ctx;
    }

    public SmithChartModel model() {
        return model;
    }

    public SmithStyle style() {
        return style;
    }

    public SmithTransform transform() {
        return t;
    }

    public NTxGraphics graphics() {
        return g;
    }

    // ------------------------------------------------------------------ background / frame

    public void drawBackground() {
        if (style.background != null) {
            g.setPaint(style.background);
            NTxBounds2D b = fillCanvas ? ctx.selfBounds2D() : t.chartBounds();
            g.fillRect(b.minX(), b.minY(), b.widthX(), b.widthY());
        }
    }

    public void drawTitle() {
        if (model.title == null || model.title.trim().isEmpty()) {
            return;
        }
        NTxBounds2D b = ctx.selfBounds2D();
        g.setFont(new Font(fontFamily(), Font.BOLD, Math.round(titlePx())));
        g.setPaint(style.textColor);
        String s = model.title;
        double w = g.getFontMetrics().stringWidth(s);
        g.drawString(s, b.minX() + (b.widthX() - w) / 2.0, b.minY() + titlePx() + 3);
    }

    // ------------------------------------------------------------------ grid

    public void drawGrid() {
        double clip = model.gammaMax;
        // outer circle
        drawCircle(0, 0, clip, style.outerColor, style.outerWidth, false);
        if (model.showRealAxis) {
            drawLine(new Complex(-clip, 0), new Complex(clip, 0), style.axisColor,
                    Math.max(0.6f, style.gridWidth * 0.8f), false);
        }
        if (model.hasGridZ()) {
            drawImpedanceGrid(clip);
        }
        if (model.hasGridY()) {
            drawAdmittanceGrid(clip);
        }
    }

    private void drawImpedanceGrid(double clip) {
        double[] rs = values("r-values", model.rValues());
        double[] xs = values("x-values", model.xValues());
        Color rc = model.hasGridY() ? ChartProps.alpha(style.rColor, 150) : style.rColor;
        Color xc = model.hasGridY() ? ChartProps.alpha(style.xColor, 150) : style.xColor;
        for (double r : rs) {
            if (r < 0 || r > 1e9) {
                continue;
            }
            if (r == 0) {
                continue; // the unit circle is the chart boundary
            }
            SmithCircles.Circle c = SmithCircles.rCircle(r);
            drawCircle(c.cx, c.cy, c.r, rc, style.gridWidth, false);
        }
        List<Double> xall = signedValues(xs);
        for (double x : xall) {
            if (Math.abs(x) < 1e-12 || Math.abs(x) > 1e9) {
                continue;
            }
            SmithCircles.Circle c = SmithCircles.xCircle(x);
            drawCircle(c.cx, c.cy, c.r, xc, style.gridWidth, false);
        }
        if (model.labels) {
            drawImpedanceLabels(rs, xs);
        }
    }

    private void drawAdmittanceGrid(double clip) {
        double[] gs = values("g-values", model.gValues());
        double[] bs = values("b-values", model.bValues());
        Color gc = model.hasGridZ() ? ChartProps.alpha(style.gColor, 140) : style.gColor;
        Color bc = model.hasGridZ() ? ChartProps.alpha(style.bColor, 140) : style.bColor;
        for (double g : gs) {
            if (g < 0 || g > 1e9) {
                continue;
            }
            if (g == 0) {
                continue;
            }
            SmithCircles.Circle c = SmithCircles.gCircle(g);
            drawCircle(c.cx, c.cy, c.r, gc, style.gridWidth, false);
        }
        List<Double> ball = signedValues(bs);
        for (double b : ball) {
            if (Math.abs(b) < 1e-12 || Math.abs(b) > 1e9) {
                continue;
            }
            SmithCircles.Circle c = SmithCircles.bCircle(b);
            drawCircle(c.cx, c.cy, c.r, bc, style.gridWidth, false);
        }
        if (model.labels) {
            drawAdmittanceLabels(gs, bs);
        }
    }

    private void drawImpedanceLabels(double[] rs, double[] xs) {
        float labelSize = labelPx();
        g.setFont(new Font(fontFamily(), Font.PLAIN, Math.round(labelSize)));
        g.setPaint(style.labelColor);
        for (double r : rs) {
            if (r <= 0 || r > 50) {
                continue;
            }
            double gammaRe = (r - 1.0) / (r + 1.0);
            drawTextAt(new Complex(gammaRe, 0), fmt(r), 0, -3, "center", style.labelColor, labelSize);
        }
        double maxLabel = ChartProps.dbl(ctx, "label-max", 10.0);
        for (double x : signedValues(xs)) {
            if (x == 0 || Math.abs(x) > maxLabel) {
                continue;
            }
            Complex p = xUnitIntersection(x);
            drawTextAt(p, fmt(x), 0, x > 0 ? -3 : 3, "center", style.labelColor, labelSize);
        }
    }

    private void drawAdmittanceLabels(double[] gs, double[] bs) {
        float labelSize = labelPx();
        g.setFont(new Font(fontFamily(), Font.PLAIN, Math.round(labelSize)));
        for (double g : gs) {
            if (g <= 0 || g > 50) {
                continue;
            }
            double gammaRe = -g / (g + 1.0);
            drawTextAt(new Complex(gammaRe, 0), fmt(g), 0, 3, "center", style.labelColor, labelSize);
        }
        double maxLabel = ChartProps.dbl(ctx, "label-max", 10.0);
        for (double b : signedValues(bs)) {
            if (b == 0 || Math.abs(b) > maxLabel) {
                continue;
            }
            Complex p = bUnitIntersection(b);
            drawTextAt(p, fmt(b), 0, b > 0 ? 3 : -3, "center", style.labelColor, labelSize);
        }
    }

    private Complex xUnitIntersection(double x) {
        double d = 1.0 + x * x;
        return new Complex((x * x - 1.0) / d, 2.0 * x / d);
    }

    private Complex bUnitIntersection(double b) {
        double d = 1.0 + b * b;
        return new Complex((1.0 - b * b) / d, -2.0 * b / d);
    }

    private double[] values(String prop, double[] def) {
        double[] v = ChartProps.doubles(ctx, prop);
        return v == null ? def : v;
    }

    private List<Double> signedValues(double[] values) {
        List<Double> out = new ArrayList<>();
        boolean hasNegative = false;
        for (double v : values) {
            if (v < 0) {
                hasNegative = true;
                break;
            }
        }
        for (double v : values) {
            if (v == 0) {
                continue;
            }
            if (Math.abs(v) > 1e-12) {
                out.add(Math.abs(v));
                if (!hasNegative) {
                    out.add(-Math.abs(v));
                }
            }
        }
        java.util.Collections.sort(out);
        return out;
    }

    // ------------------------------------------------------------------ scales

    public void drawOuterScales() {
        if (model.showWtg) {
            drawWavelengthScale(true);
        }
        if (model.showWtl) {
            drawWavelengthScale(false);
        }
        if (model.showAngle) {
            drawAngleScale();
        }
    }

    private void drawWavelengthScale(boolean towardGenerator) {
        double clip = model.gammaMax;
        double step = model.scaleStep > 0 ? model.scaleStep : 0.05;
        double labelStep = model.scaleLabelStep > 0 ? model.scaleLabelStep : 0.125;
        int n = (int) Math.round(0.5 / step);
        for (int i = 0; i <= n; i++) {
            double v = i * step;
            double theta = towardGenerator ? Math.PI - 4.0 * Math.PI * v
                    : Math.PI + 4.0 * Math.PI * v;
            double x1 = t.centerX() + t.radius() * Math.cos(theta);
            double y1 = t.centerY() - t.radius() * Math.sin(theta);
            double rr = t.radius() * (towardGenerator ? 1.035 : 1.070);            double x2 = t.centerX() + rr * Math.cos(theta);
            double y2 = t.centerY() - rr * Math.sin(theta);
            g.setStroke(style.stroke(Math.max(0.5f, style.gridWidth * 0.7f)));
            g.setPaint(style.scaleColor);
            g.drawLine(x1, y1, x2, y2);
            if (isMultiple(v, labelStep)) {
                double lr = t.radius() * (towardGenerator ? 1.10 : 1.16);
                double lx = t.centerX() + lr * Math.cos(theta);
                double ly = t.centerY() - lr * Math.sin(theta);
                drawTextAbsolute(lx, ly, fmtScale(v), "center", towardGenerator ? 0 : 0,
                        towardGenerator ? 0 : 0, style.scaleColor, scalePx());
            }
        }
    }

    private void drawAngleScale() {
        for (int deg = -180; deg <= 180; deg += 30) {
            double theta = Math.toRadians(deg);
            double x1 = t.centerX() + t.radius() * Math.cos(theta);
            double y1 = t.centerY() - t.radius() * Math.sin(theta);
            double rr = t.radius() * 1.035;
            double x2 = t.centerX() + rr * Math.cos(theta);
            double y2 = t.centerY() - rr * Math.sin(theta);
            g.setStroke(style.stroke(Math.max(0.5f, style.gridWidth * 0.7f)));
            g.setPaint(style.scaleColor);
            g.drawLine(x1, y1, x2, y2);
            if (deg % 30 == 0) {
                double lr = t.radius() * 1.12;
                double lx = t.centerX() + lr * Math.cos(theta);
                double ly = t.centerY() - lr * Math.sin(theta);
                drawTextAbsolute(lx, ly, deg + "\u00b0", "center", 0, 0, style.scaleColor, scalePx());
            }
        }
    }

    public void drawVswrScale() {
        if (!model.showVswrScale) {
            return;
        }
        NTxBounds2D cb = t.chartBounds();
        double y = cb.minY() + cb.widthY() + scalePx() + 4;
        double x0 = t.localX(-1);
        double x1 = t.localX(1);
        g.setStroke(style.stroke(Math.max(0.6f, style.gridWidth * 0.8f)));
        g.setPaint(style.scaleColor);
        g.drawLine(x0, y, x1, y);
        double[] sv = t.radius() < 120
                ? new double[]{1, 2, 5, 10}
                : new double[]{1, 1.2, 1.5, 2, 3, 5, 10};
        for (double s : sv) {
            double gx = t.localX(SmithConversions.gammaAbsFromVswr(s));
            g.drawLine(gx, y - 2.5, gx, y + 2.5);
            drawTextAbsolute(gx, y + scalePx() + 2, "S=" + fmtScale(s),
                    "center", 0, 0, style.scaleColor, scalePx());
        }
        drawTextAbsolute((x0 + x1) / 2.0, y - 4, "VSWR", "center", 0, 0, style.scaleColor, scalePx());
    }

    private boolean isMultiple(double v, double step) {
        if (step <= 0) {
            return false;
        }
        double q = v / step;
        return Math.abs(q - Math.rint(q)) < 1e-7;
    }

    // ------------------------------------------------------------------ primitives

    public void drawCircle(double cx, double cy, double r, Color color, float width, boolean dashed) {
        drawCircleClipped(cx, cy, r, color, width, dashed, model.gammaMax);
    }

    public void drawCircleClipped(double cx, double cy, double r, Color color, float width,
                                  boolean dashed, double clipRadius) {
        if (color == null || !(r > 0)) {
            return;
        }
        List<CircleGeometry.Arc> arcs = CircleGeometry.arcsInsideCircle(cx, cy, r, clipRadius);
        for (CircleGeometry.Arc a : arcs) {
            drawArc(cx, cy, r, a.thetaStart, a.sweep, color, width, dashed, false, clipRadius);
        }
    }

    public void drawArc(double cx, double cy, double r, double thetaStart, double sweep,
                        Color color, float width, boolean dashed, boolean arrow, double clipRadius) {
        if (color == null || !(r > 0) || Math.abs(sweep) < 1e-12) {
            return;
        }
        CircleGeometry.Arc arc = new CircleGeometry.Arc(thetaStart, sweep);
        double[] xy = CircleGeometry.flattenArc(cx, cy, r, arc, TOL_PX, t.pixelsPerGamma());
        double[] sx = new double[xy.length / 2];
        double[] sy = new double[xy.length / 2];
        for (int i = 0; i < sx.length; i++) {
            sx[i] = t.localX(xy[2 * i]);
            sy[i] = t.localY(xy[2 * i + 1]);
        }
        applyStroke(width, dashed);
        g.setPaint(color);
        g.drawPolyline(sx, sy, sx.length);
        if (arrow) {
            double x = sx[sx.length - 1];
            double y = sy[sy.length - 1];
            double xp = sx[sx.length - 2];
            double yp = sy[sy.length - 2];
            drawArrowHead(x, y, Math.atan2(y - yp, x - xp), style.markerSize * 1.8, color);
        }
    }

    public void drawArcBetween(double cx, double cy, double r, Complex from, Complex to,
                               String direction, Color color, float width, boolean dashed,
                               boolean arrow, double clipRadius) {
        double a1 = CircleGeometry.angleOf(cx, cy, from);
        double a2 = CircleGeometry.angleOf(cx, cy, to);
        CircleGeometry.Arc arc = CircleGeometry.arcBetween(a1, a2, direction);
        drawArc(cx, cy, r, arc.thetaStart, arc.sweep, color, width, dashed, arrow, clipRadius);
    }

    public void drawLine(Complex a, Complex b, Color color, float width, boolean dashed) {
        if (color == null) {
            return;
        }
        applyStroke(width, dashed);
        g.setPaint(color);
        g.drawLine(t.localX(a.re()), t.localY(a.im()), t.localX(b.re()), t.localY(b.im()));
    }

    public void drawPolyline(List<Complex> points, Color color, float width,
                             boolean dashed, boolean arrow) {
        if (color == null || points == null || points.size() < 2) {
            return;
        }
        int n = points.size();
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            Complex p = points.get(i);
            xs[i] = t.localX(p.re());
            ys[i] = t.localY(p.im());
        }
        applyStroke(width, dashed);
        g.setPaint(color);
        g.drawPolyline(xs, ys, n);
        if (arrow) {
            drawArrowHead(xs[n - 1], ys[n - 1], Math.atan2(ys[n - 1] - ys[n - 2], xs[n - 1] - xs[n - 2]),
                    style.markerSize * 1.8, color);
        }
    }

    public void drawPoint(Complex gamma, String marker, double size, Color fill, Color stroke) {
        if (gamma == null || !gamma.isFinite()) {
            return;
        }
        double x = t.localX(gamma.re());
        double y = t.localY(gamma.im());
        double s = Math.max(1.5, size);
        String m = marker == null ? "circle" : marker.trim().toLowerCase(java.util.Locale.ROOT);
        switch (m) {
            case "square":
            case "box": {
                if (fill != null) {
                    g.setPaint(fill);
                    g.fillRect(x - s, y - s, 2 * s, 2 * s);
                }
                if (stroke != null) {
                    g.setPaint(stroke);
                    g.setStroke(style.stroke(1.0f));
                    g.drawRect(x - s, y - s, 2 * s, 2 * s);
                }
                break;
            }
            case "diamond": {
                double[] px = {x, x + s * 1.3, x, x - s * 1.3};
                double[] py = {y - s * 1.3, y, y + s * 1.3, y};
                fillPolygon(px, py, fill, stroke);
                break;
            }
            case "triangle": {
                double[] px = {x, x + s * 1.25, x - s * 1.25};
                double[] py = {y - s * 1.25, y + s, y + s};
                fillPolygon(px, py, fill, stroke);
                break;
            }
            case "cross":
            case "x": {
                g.setPaint(stroke != null ? stroke : fill);
                g.setStroke(style.stroke((float) Math.max(1.2, s * 0.45)));
                g.drawLine(x - s, y - s, x + s, y + s);
                g.drawLine(x - s, y + s, x + s, y - s);
                break;
            }
            case "dot":
            case "small": {
                g.setPaint(fill != null ? fill : stroke);
                g.fillOval(x - s * 0.55, y - s * 0.55, s * 1.1, s * 1.1);
                break;
            }
            default: {
                if (fill != null) {
                    g.setPaint(fill);
                    g.fillOval(x - s, y - s, 2 * s, 2 * s);
                }
                if (stroke != null) {
                    g.setPaint(stroke);
                    g.setStroke(style.stroke(1.0f));
                    g.drawOval(x - s, y - s, 2 * s, 2 * s);
                }
                break;
            }
        }
    }

    private void fillPolygon(double[] xs, double[] ys, Color fill, Color stroke) {
        if (fill != null) {
            g.setPaint(fill);
            g.fillPolygon(xs, ys, xs.length);
        }
        if (stroke != null) {
            g.setPaint(stroke);
            g.setStroke(style.stroke(1.0f));
            g.drawPolygon(xs, ys, xs.length);
        }
    }

    public void drawArrowHead(double x, double y, double angle, double size, Color color) {
        if (color == null) {
            return;
        }
        double a = Math.max(3, size);
        double[] px = {
                x,
                x - a * Math.cos(angle) + a * 0.45 * Math.sin(angle),
                x - a * Math.cos(angle) - a * 0.45 * Math.sin(angle)
        };
        double[] py = {
                y,
                y - a * Math.sin(angle) - a * 0.45 * Math.cos(angle),
                y - a * Math.sin(angle) + a * 0.45 * Math.cos(angle)
        };
        g.setPaint(color);
        g.fillPolygon(px, py, 3);
    }

    public void drawRegion(SmithCircles.Circle circle, Color color) {
        if (circle == null || color == null) {
            return;
        }
        double[][] sample = CircleGeometry.sampleCircle(circle.cx, circle.cy, circle.r, 180);
        double[][] clipped = CircleGeometry.clipPolygonToCircle(sample[0], sample[1], model.gammaMax);
        if (clipped[0].length < 3) {
            return;
        }
        double[] xs = new double[clipped[0].length];
        double[] ys = new double[clipped[1].length];
        for (int i = 0; i < xs.length; i++) {
            xs[i] = t.localX(clipped[0][i]);
            ys[i] = t.localY(clipped[1][i]);
        }
        g.setPaint(color);
        g.fillPolygon(xs, ys, xs.length);
    }

    // ------------------------------------------------------------------ text

    public void drawTextAt(Complex gamma, String text, double dx, double dy,
                           String align, Color color, float sizePx) {
        if (text == null || color == null || gamma == null) {
            return;
        }
        drawTextAbsolute(t.localX(gamma.re()), t.localY(gamma.im()), text, align, dx, dy, color, sizePx);
    }

    public void drawTextAbsolute(double x, double y, String text, String align,
                                 double dx, double dy, Color color, float sizePx) {
        if (text == null || color == null) {
            return;
        }
        sizePx = Math.min(sizePx, labelPx());
        g.setFont(new Font(fontFamily(), Font.PLAIN, Math.max(5, Math.round(sizePx))));
        double w = g.getFontMetrics().stringWidth(text);
        String a = align == null ? "left" : align.toLowerCase(java.util.Locale.ROOT);
        double tx;
        switch (a) {
            case "center":
            case "middle":
                tx = x - w / 2.0;
                break;
            case "right":
                tx = x - w;
                break;
            default:
                tx = x;
                break;
        }
        g.setPaint(color);
        g.drawString(text, tx + dx, y + dy);
    }

    public double textWidth(String text, float sizePx) {
        g.setFont(new Font(fontFamily(), Font.PLAIN, Math.max(5, Math.round(sizePx))));
        return g.getFontMetrics().stringWidth(text);
    }

    // ------------------------------------------------------------------ helpers

    protected void applyStroke(float width, boolean dashed) {
        Stroke s = dashed ? style.dashed(width) : style.stroke(width);
        g.setStroke(s);
    }

    protected String fontFamily() {
        return ChartProps.string(ctx, "font-family", "SansSerif");
    }

    public float labelPx() {
        return Math.min(style.labelPx, Math.max(5.0f, (float) (t.radius() / 24.0)));
    }

    public float scalePx() {
        return Math.min(style.scalePx, Math.max(4.5f, (float) (t.radius() / 30.0)));
    }

    public float titlePx() {
        return Math.min(style.fontPx, Math.max(7.0f, (float) (t.radius() / 18.0)));
    }

    public static String fmt(double v) {
        if (Math.abs(v) < 1e-12) {
            return "0";
        }
        if (v == Math.rint(v) && Math.abs(v) < 1e12) {
            return String.valueOf((long) v);
        }
        return String.format(java.util.Locale.ROOT, "%.3g", v);
    }

    public static String fmtScale(double v) {
        if (Math.abs(v) < 1e-12) {
            return "0";
        }
        if (Math.abs(v - Math.rint(v)) < 1e-9) {
            return String.valueOf((long) Math.rint(v));
        }
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }
}
