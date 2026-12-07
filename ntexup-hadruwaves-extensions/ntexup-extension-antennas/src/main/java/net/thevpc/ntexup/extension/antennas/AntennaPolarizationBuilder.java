package net.thevpc.ntexup.extension.antennas;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxGraphics;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;

/**
 * {@code antenna-polarization} — polarization ellipse / axial ratio.
 *
 * <pre>
 *   antenna-polarization(axial-ratio:3 tilt:20 handedness:"rhcp")
 *   antenna-polarization(handedness:"linear" tilt:45)
 * </pre>
 */
public class AntennaPolarizationBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "axial-ratio", "tilt", "handedness", "title", "curve-color",
            "axis-color", "text-color", "line-width", "font-size", "theme"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("antenna-polarization")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 380, 100, 2000, 300))
                .renderComponent(this::render);
    }

    private void render(NTxRendererContext rc) {
        NTxBounds2D b = rc.selfBounds2D();
        if (b.widthX() <= 40 || b.widthY() <= 30) {
            return;
        }
        rc.withinClip(b, rc2 -> renderBody(rc2, b));
    }

    private void renderBody(NTxRendererContext rc, NTxBounds2D b) {
        double arDb = ChartProps.dbl(rc, "axial-ratio", 0.0);
        double tilt = Math.toRadians(ChartProps.dbl(rc, "tilt", 0.0));
        String hand = ChartProps.string(rc, "handedness", arDb <= 0.01 ? "rhcp" : "elliptical").toLowerCase(java.util.Locale.ROOT);
        String title = ChartProps.string(rc, "title", "Polarization");
        Color curve = ChartProps.color(rc, "curve-color", new Color(0xFFD700), new Color(0xD32F2F));
        Color axis = ChartProps.color(rc, "axis-color", new Color(0x90A4AE), new Color(0x546E7A));
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        int fs = (int) Math.max(8, ChartProps.dbl(rc, "font-size", 10));
        NTxGraphics g = rc.graphics();
        if (title != null && !title.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, fs));
            g.setPaint(text);
            g.drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }
        double cx = b.minX() + b.widthX() / 2.0;
        double cy = b.minY() + b.widthY() / 2.0 + fs * 0.5;
        double R = Math.min(b.widthX(), b.widthY()) * 0.30;
        g.setPaint(axis);
        g.setStroke(new BasicStroke(1));
        g.drawLine(cx - R * 1.2, cy, cx + R * 1.2, cy);
        g.drawLine(cx, cy - R * 1.2, cx, cy + R * 1.2);
        g.drawOval(cx - R, cy - R, 2 * R, 2 * R);

        g.setPaint(curve);
        g.setStroke(new BasicStroke((float) ChartProps.dbl(rc, "line-width", 2.2),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (hand.contains("linear") || Double.isInfinite(arDb)) {
            double dx = R * Math.cos(tilt), dy = R * Math.sin(tilt);
            g.drawLine(cx - dx, cy + dy, cx + dx, cy - dy);
        } else {
            double a = R;
            double bb = R / Math.pow(10, Math.max(0, arDb) / 20.0);
            double[] xs = new double[121];
            double[] ys = new double[121];
            for (int i = 0; i <= 120; i++) {
                double t = 2 * Math.PI * i / 120.0;
                double ex = a * Math.cos(t), ey = bb * Math.sin(t);
                xs[i] = cx + ex * Math.cos(tilt) - ey * Math.sin(tilt);
                ys[i] = cy - (ex * Math.sin(tilt) + ey * Math.cos(tilt));
            }
            g.drawPolyline(xs, ys, xs.length);
            // handedness arrow
            int k = 20;
            double ang = Math.atan2(ys[k + 1] - ys[k], xs[k + 1] - xs[k]);
            double s = 6;
            g.drawLine(xs[k], ys[k], xs[k] - s * Math.cos(ang - 0.4), ys[k] - s * Math.sin(ang - 0.4));
            g.drawLine(xs[k], ys[k], xs[k] - s * Math.cos(ang + 0.4), ys[k] - s * Math.sin(ang + 0.4));
        }
        g.setPaint(text);
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        String arText = hand.contains("linear") || Double.isInfinite(arDb)
                ? "AR = \u221e (linear)"
                : String.format(java.util.Locale.ROOT, "AR = %.2f dB", arDb);
        g.drawString(arText, b.minX() + 8, b.maxY() - fs * 2.2);
        g.drawString(String.format(java.util.Locale.ROOT, "tilt = %.1f°   %s",
                Math.toDegrees(tilt), hand.toUpperCase(java.util.Locale.ROOT)), b.minX() + 8, b.maxY() - fs);
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("antenna-polarization"));
            ob.add("axialRatio", NElement.of(arDb));
            ob.add("handedness", NElement.of(hand));
            dump.dump(rc, "antenna-polarization", ob.build());
        }
    }
}
