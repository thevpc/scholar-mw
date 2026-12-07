package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxGraphics;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.math.LineMath;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;

/**
 * {@code coax} — coaxial cross-section and Z0 calculator.
 *
 * <pre>
 *   coax(a:0.5 b:1.65 er:2.1 title:"50 Ω coax")
 * </pre>
 */
public class CoaxBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "a", "b", "d", "er", "title", "show-labels", "unit",
            "dielectric-color", "conductor-color", "shield-color", "text-color",
            "line-width", "font-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("coax")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 420, 70, 2000, 240))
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
        double a = Math.max(1e-6, ChartProps.dbl(rc, "a", 0.5));
        double bOuter = ChartProps.dbl(rc, "b", Double.NaN);
        if (Double.isNaN(bOuter)) {
            bOuter = ChartProps.dbl(rc, "d", 3.3) / 2.0;
        }
        bOuter = Math.max(a * 1.01, bOuter);
        double er = Math.max(1, ChartProps.dbl(rc, "er", 2.1));
        double z0 = LineMath.coaxZ0(a, bOuter, er);
        String unit = ChartProps.string(rc, "unit", "mm");
        boolean labels = ChartProps.bool(rc, "show-labels", true);
        String title = ChartProps.string(rc, "title", "Coax");
        Color dielectric = ChartProps.color(rc, "dielectric-color", new Color(0x90CAF9), new Color(0xBBDEFB));
        Color conductor = ChartProps.color(rc, "conductor-color", new Color(0xFFD700), new Color(0xD32F2F));
        Color shield = ChartProps.color(rc, "shield-color", new Color(0xB0BEC5), new Color(0x546E7A));
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        int fs = (int) Math.max(8, ChartProps.dbl(rc, "font-size", 10));
        NTxGraphics g = rc.graphics();
        if (title != null && !title.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, fs));
            g.setPaint(text);
            g.drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }
        double cx = b.minX() + b.widthX() / 2.0;
        double cy = b.minY() + b.widthY() / 2.0 + fs * 0.4;
        double maxR = Math.min(b.widthX(), b.widthY()) * 0.34;
        double rOuter = maxR;
        double rInner = maxR * (a / bOuter);
        g.setPaint(dielectric);
        g.fillOval(cx - rOuter, cy - rOuter, 2 * rOuter, 2 * rOuter);
        g.setPaint(shield);
        g.setStroke(new BasicStroke(3));
        g.drawOval(cx - rOuter, cy - rOuter, 2 * rOuter, 2 * rOuter);
        g.setPaint(conductor);
        g.fillOval(cx - rInner, cy - rInner, 2 * rInner, 2 * rInner);
        g.setPaint(text);
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        if (labels) {
            g.drawString("a=" + fmt(a) + " " + unit, cx + 4, cy - 4);
            g.drawString("b=" + fmt(bOuter) + " " + unit, cx + rOuter * 0.6, cy - rOuter * 0.6);
            g.drawString("εr=" + fmt(er), cx - rOuter + 4, cy + rOuter + fs);
            g.drawString("Z0=" + fmt(z0) + " Ω", cx - rOuter, cy + rOuter + 2 * fs);
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("coax"));
            ob.add("z0", NElement.of(z0));
            dump.dump(rc, "coax", ob.build());
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.4g", v);
    }
}
