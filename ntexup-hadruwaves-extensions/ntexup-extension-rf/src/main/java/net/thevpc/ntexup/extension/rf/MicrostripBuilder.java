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
 * {@code microstrip} — microstrip cross-section and Z0/εeff calculator.
 *
 * <pre>
 *   microstrip(w:3.0 h:1.6 er:4.4 t:0.035 title:"50 Ω microstrip")
 * </pre>
 */
public class MicrostripBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "w", "h", "t", "er", "length", "title", "show-labels", "unit",
            "substrate-color", "conductor-color", "ground-color", "text-color",
            "line-width", "font-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("microstrip")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 420, 70, 2000, 220))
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
        double w = Math.max(1e-6, ChartProps.dbl(rc, "w", 3.0));
        double h = Math.max(1e-6, ChartProps.dbl(rc, "h", 1.6));
        double t = Math.max(0, ChartProps.dbl(rc, "t", 0.035));
        double er = Math.max(1, ChartProps.dbl(rc, "er", 4.4));
        double z0 = LineMath.microstripZ0(w, h, er);
        double ee = LineMath.microstripEeff(w, h, er);
        String unit = ChartProps.string(rc, "unit", "mm");
        boolean labels = ChartProps.bool(rc, "show-labels", true);
        String title = ChartProps.string(rc, "title", "Microstrip");
        Color substrate = ChartProps.color(rc, "substrate-color", new Color(0x90CAF9), new Color(0xBBDEFB));
        Color conductor = ChartProps.color(rc, "conductor-color", new Color(0xFFD700), new Color(0xD32F2F));
        Color ground = ChartProps.color(rc, "ground-color", new Color(0xB0BEC5), new Color(0x546E7A));
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        int fs = (int) Math.max(8, ChartProps.fontSize(rc, 10));
        NTxGraphics g = rc.graphics();

        if (title != null && !title.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, fs));
            g.setPaint(text);
            g.drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }
        double top = b.minY() + (title == null ? 10 : fs * 1.8);
        double base = b.maxY() - fs * 2.2;
        double x0 = b.minX() + b.widthX() * 0.18;
        double x1 = b.maxX() - b.widthX() * 0.12;
        double wPx = x1 - x0;
        double hPx = Math.min(base - top - 10, b.widthY() * 0.42);
        double ySub = base - hPx;
        double traceW = Math.max(6, wPx * 0.35);
        double traceX = (x0 + x1) / 2.0 - traceW / 2.0;

        g.setPaint(substrate);
        g.fillRect(x0, ySub, wPx, hPx);
        g.setPaint(ground);
        g.setStroke(new BasicStroke(3));
        g.drawLine(x0, base, x1, base);
        g.setPaint(conductor);
        g.setStroke(new BasicStroke((float) Math.max(3, t / h * hPx * 0.5 + 2)));
        g.drawLine(traceX, ySub, traceX + traceW, ySub);
        g.setPaint(text);
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        if (labels) {
            g.drawString("w=" + fmt(w) + " " + unit, traceX, ySub - 5);
            String hs = "h=" + fmt(h) + " " + unit;
            double hw = g.getFontMetrics().stringWidth(hs);
            g.drawString(hs, Math.min(x1 + 6, b.maxX() - 4 - hw), ySub + hPx / 2);
            g.drawString("εr=" + fmt(er), x0 + 4, ySub + 12);
            g.drawString("Z0=" + fmt(z0) + " Ω", x0 + 4, base + fs);
            g.drawString("εeff=" + fmt(ee), x0 + wPx * 0.55, base + fs);
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("microstrip"));
            ob.add("z0", NElement.of(z0));
            ob.add("eeff", NElement.of(ee));
            dump.dump(rc, "microstrip", ob.build());
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.4g", v);
    }
}
