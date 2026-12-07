package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.ComplexLiteral;
import net.thevpc.ntexup.extension.rf.chart.LayerSupport;
import net.thevpc.ntexup.extension.rf.chart.CircleGeometry;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.chart.SmithTransform;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;

import java.awt.Color;
import java.awt.Font;
import java.util.Map;

/**
 * {@code smith-zoom} — zoomed inset of the parent chart.
 *
 * <pre>
 *   smith-zoom(center:(0,0) radius:0.25 zoom-at:"top-right" zoom-size:0.38)
 * </pre>
 *
 * The zoom draws the r/x/g/b grid clipped to the zoom circle, all named points
 * registered by earlier sibling layers, a locator circle on the parent chart and
 * a dashed connector. It does not need Java2D clipping.
 */
public class SmithZoomBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "center", "radius", "zoom-at", "zoom-size", "zoom-padding",
            "label", "zoom-bg", "border-color", "text-color", "label-size",
            "show-locator", "show-points", "chart"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-zoom")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .renderComponent(this::render);
    }

    private void render(NTxRendererContext rc) {
        NTxBounds2D b = rc.selfBounds2D();
        if (b.widthX() <= 40 || b.widthY() <= 40) {
            return;
        }
        rc.withinClip(b, rc2 -> renderBody(rc2, b));
    }

    private void renderBody(NTxRendererContext rc, NTxBounds2D b) {
        SmithChartModel parent = LayerSupport.chartModel(rc);
        SmithStyle style = SmithStyle.of(rc);
        Complex center = ChartProps.complex(rc, "center");
        if (center == null) {
            center = Complex.ZERO;
        }
        double radius = Math.max(1e-4, ChartProps.dbl(rc, "radius", 0.25));
        double size = Math.max(40, ChartProps.dbl(rc, "zoom-size", 0.38) * Math.min(b.widthX(), b.widthY()));
        size = Math.min(size, Math.min(b.widthX(), b.widthY()) * 0.62);
        double margin = ChartProps.dbl(rc, "zoom-padding", 8);
        String at = ChartProps.string(rc, "zoom-at", "top-right").toLowerCase(java.util.Locale.ROOT);
        double ix;
        double iy;
        if (at.contains("left")) {
            ix = b.minX() + margin;
        } else {
            ix = b.maxX() - margin - size;
        }
        if (at.contains("bottom")) {
            iy = b.maxY() - margin - size;
        } else {
            iy = b.minY() + margin;
        }
        NTxBounds2D inset = NTxBounds2D.ofWidth(ix, iy, size, size);
        double icx = ix + size / 2.0;
        double icy = iy + size / 2.0;
        double ir = size / 2.0 - 6;
        SmithTransform zt = SmithTransform.zoomed(icx, icy, ir, center.re(), center.im(), radius);
        SmithChartModel zoomModel = parent.withTransform(zt);
        SmithChartPainter zp = new SmithChartPainter(rc, zoomModel, style, false);

        Color bg = ChartProps.color(rc, "zoom-bg", new Color(0x0F121C), new Color(0xFFFFFF));
        rc.graphics().setPaint(bg);
        rc.graphics().fillRect(ix, iy, size, size);
        rc.graphics().setPaint(ChartProps.color(rc, "border-color",
                new Color(0xDCE6F5), new Color(0x90A4AE)));
        rc.graphics().setStroke(style.stroke(1.2f));
        rc.graphics().drawRect(ix, iy, size, size);

        // zoom grid, clipped to the zoom circle analytically
        String mode = parent.mode;
        if (mode.equals("z") || mode.equals("zy")) {
            for (double r : values(rc, "r-values", parent.rValues())) {
                if (r <= 0 || r > 1e9) {
                    continue;
                }
                drawCircleInZoom(zp, rc, style, SmithCircles.rCircle(r), center.re(), center.im(), radius,
                        style.rColor, style.gridWidth * 0.85f);
            }
            for (double x : signed(values(rc, "x-values", parent.xValues()))) {
                if (Math.abs(x) < 1e-12 || Math.abs(x) > 1e9) {
                    continue;
                }
                drawCircleInZoom(zp, rc, style, SmithCircles.xCircle(x), center.re(), center.im(), radius,
                        style.xColor, style.gridWidth * 0.85f);
            }
        }
        if (mode.equals("y") || mode.equals("zy")) {
            for (double g : values(rc, "g-values", parent.gValues())) {
                if (g <= 0 || g > 1e9) {
                    continue;
                }
                drawCircleInZoom(zp, rc, style, SmithCircles.gCircle(g), center.re(), center.im(), radius,
                        style.gColor, style.gridWidth * 0.85f);
            }
            for (double bb : signed(values(rc, "b-values", parent.bValues()))) {
                if (Math.abs(bb) < 1e-12 || Math.abs(bb) > 1e9) {
                    continue;
                }
                drawCircleInZoom(zp, rc, style, SmithCircles.bCircle(bb), center.re(), center.im(), radius,
                        style.bColor, style.gridWidth * 0.85f);
            }
        }
        // real axis
        if (Math.abs(center.im()) <= radius) {
            double dx = Math.sqrt(Math.max(0, radius * radius - center.im() * center.im()));
            zp.drawLine(new Complex(center.re() - dx, 0), new Complex(center.re() + dx, 0),
                    style.axisColor, Math.max(0.6f, style.gridWidth * 0.8f), false);
        }
        // zoom boundary
        drawCircleInZoom(zp, rc, style, new SmithCircles.Circle(center.re(), center.im(), radius),
                center.re(), center.im(), radius * 1.02, style.outerColor, style.outerWidth);

        if (ChartProps.bool(rc, "show-points", true)) {
            for (Map.Entry<String, Complex> e : parent.namedPoints.entrySet()) {
                Complex p = e.getValue();
                if (p.distanceTo(center) <= radius * 1.02) {
                    zp.drawPoint(p, "circle", style.markerSize, style.pointColor,
                            style.light ? Color.WHITE : Color.BLACK);
                    zp.drawTextAt(p, e.getKey(), 3, -3, "left", style.textColor, style.labelPx * 0.9f);
                }
            }
        }
        String label = ChartProps.string(rc, "label", "zoom");
        if (label != null && !label.trim().isEmpty()) {
            rc.graphics().setFont(new Font(ChartProps.string(rc, "font-family", "SansSerif"),
                    Font.BOLD, (int) Math.max(7, style.labelPx * 0.9f)));
            rc.graphics().setPaint(ChartProps.color(rc, "text-color", style.textColor, style.textColor));
            rc.graphics().drawString(label, ix + 5, iy + style.labelPx);
        }

        if (ChartProps.bool(rc, "show-locator", true)) {
            drawLocator(rc, parent, style, center, radius, icx, icy);
        }
        NTxRenderDumpHook.dump(rc, "smith-zoom", center, radius, inset);
    }

    private void drawCircleInZoom(SmithChartPainter zp, NTxRendererContext rc, SmithStyle style,
                                  SmithCircles.Circle c, double zx, double zy, double zr,
                                  Color color, float width) {
        for (CircleGeometry.Arc a : CircleGeometry.arcsInsideCircleAt(c.cx, c.cy, c.r, zx, zy, zr)) {
            double[] xy = CircleGeometry.flattenArc(c.cx, c.cy, c.r, a, 0.2, zp.transform().pixelsPerGamma());
            double[] xs = new double[xy.length / 2];
            double[] ys = new double[xy.length / 2];
            for (int i = 0; i < xs.length; i++) {
                xs[i] = zp.transform().localX(xy[2 * i]);
                ys[i] = zp.transform().localY(xy[2 * i + 1]);
            }
            rc.graphics().setPaint(color);
            rc.graphics().setStroke(style.stroke(width));
            rc.graphics().drawPolyline(xs, ys, xs.length);
        }
    }

    private void drawLocator(NTxRendererContext rc, SmithChartModel parent, SmithStyle style,
                             Complex center, double radius, double icx, double icy) {
        SmithChartPainter pp = new SmithChartPainter(rc, parent, style);
        for (CircleGeometry.Arc a : CircleGeometry.arcsInsideCircleAt(
                center.re(), center.im(), radius, 0, 0, parent.gammaMax)) {
            double[] xy = CircleGeometry.flattenArc(center.re(), center.im(), radius, a, 0.2,
                    pp.transform().pixelsPerGamma());
            double[] xs = new double[xy.length / 2];
            double[] ys = new double[xy.length / 2];
            for (int i = 0; i < xs.length; i++) {
                xs[i] = pp.transform().localX(xy[2 * i]);
                ys[i] = pp.transform().localY(xy[2 * i + 1]);
            }
            rc.graphics().setPaint(style.highlightColor);
            rc.graphics().setStroke(style.dashed(Math.max(0.8f, style.gridWidth)));
            rc.graphics().drawPolyline(xs, ys, xs.length);
        }
        double lx = pp.transform().localX(center.re());
        double ly = pp.transform().localY(center.im());
        rc.graphics().setPaint(ChartProps.alpha(style.highlightColor, 150));
        rc.graphics().setStroke(style.dashed(0.9f));
        rc.graphics().drawLine(lx, ly, icx, icy);
    }

    private double[] values(NTxRendererContext rc, String prop, double[] def) {
        double[] v = ChartProps.doubles(rc, prop);
        return v == null ? def : v;
    }

    private double[] signed(double[] values) {
        java.util.List<Double> out = new java.util.ArrayList<>();
        boolean neg = false;
        for (double v : values) {
            if (v < 0) {
                neg = true;
                break;
            }
        }
        for (double v : values) {
            if (v == 0) {
                continue;
            }
            out.add(Math.abs(v));
            if (!neg) {
                out.add(-Math.abs(v));
            }
        }
        return out.stream().mapToDouble(Double::doubleValue).sorted().toArray();
    }

    /** Small indirection so the dump hook stays optional. */
    private static final class NTxRenderDumpHook {
        static void dump(NTxRendererContext rc, String kind, Complex center, double radius, NTxBounds2D inset) {
            net.thevpc.ntexup.api.renderer.NTxRenderDump dump = rc.renderDump().orNull();
            if (dump == null) {
                return;
            }
            dump.dump(rc, kind, net.thevpc.nuts.elem.NElement.ofObjectBuilder()
                    .add("kind", net.thevpc.nuts.elem.NElement.of(kind))
                    .add("centerRe", net.thevpc.nuts.elem.NElement.of(center.re()))
                    .add("centerIm", net.thevpc.nuts.elem.NElement.of(center.im()))
                    .add("radius", net.thevpc.nuts.elem.NElement.of(radius))
                    .add("insetW", net.thevpc.nuts.elem.NElement.of(inset.widthX()))
                    .build());
        }
    }
}
