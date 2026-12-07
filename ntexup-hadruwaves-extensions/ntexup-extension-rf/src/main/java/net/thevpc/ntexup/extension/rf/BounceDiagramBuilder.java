package net.thevpc.ntexup.extension.rf;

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
 * {@code bounce-diagram} — lattice/bounce diagram for a source-line-load system.
 *
 * <pre>
 *   bounce-diagram(gamma-s:"0.2" gamma-l:"-0.5" length:0.3 bounces:4)
 * </pre>
 */
public class BounceDiagramBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "gamma-s", "gamma-l", "length", "velocity", "bounces", "title",
            "line-color", "source-color", "load-color", "text-color",
            "line-width", "font-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("bounce-diagram")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 420, 100, 2000, 300))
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
        double gs = ChartProps.dbl(rc, "gamma-s", 0.2);
        double gl = ChartProps.dbl(rc, "gamma-l", -0.5);
        double length = Math.max(1e-4, ChartProps.dbl(rc, "length", 0.3));
        double v = Math.max(1e7, ChartProps.dbl(rc, "velocity", 2e8));
        double td = length / v * 1e9; // one-way ns
        int bounces = Math.max(1, ChartProps.integer(rc, "bounces", 4));
        String title = ChartProps.string(rc, "title", "Bounce diagram");
        Color line = ChartProps.color(rc, "line-color", new Color(0xDCE6F5), new Color(0x263238));
        Color src = ChartProps.color(rc, "source-color", new Color(0x64B5F6), new Color(0x1565C0));
        Color load = ChartProps.color(rc, "load-color", new Color(0xFFD700), new Color(0xD32F2F));
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        int fs = (int) Math.max(10, ChartProps.fontSize(rc, 10));
        NTxGraphics g = rc.graphics();
        if (title != null && !title.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, fs));
            g.setPaint(text);
            g.drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }
        double x0 = b.minX() + b.widthX() * 0.22;
        double x1 = b.maxX() - b.widthX() * 0.22;
        double y0 = b.minY() + fs * 2.2;
        double y1 = b.maxY() - fs * 2.4;
        g.setPaint(line);
        g.setStroke(new BasicStroke(2f));
        g.drawLine((float) x0, (float) y0, (float) x0, (float) y1);
        g.drawLine((float) x1, (float) y0, (float) x1, (float) y1);
        g.setPaint(src);
        g.setFont(new Font("SansSerif", Font.BOLD, fs));
        g.drawString("source", (float) x0 - 20, (float) y0 - 4);
        g.setPaint(load);
        g.drawString("load", (float) x1 - 12, (float) y0 - 4);
        g.setPaint(text);
        g.setFont(new Font("SansSerif", Font.PLAIN, (int) Math.max(9.5, fs - 1)));
        g.drawString("Γs=" + fmt(gs), (float) x0 - 30, (float) y1 + fs);
        g.drawString("Γl=" + fmt(gl), (float) x1 - 12, (float) y1 + fs);

        double total = 2.0 * td * bounces;
        double tScale = (y1 - y0) / total;
        double t = 0;
        double amp = 1.0;
        double x = x0;
        for (int i = 0; i < bounces * 2; i++) {
            double xn = (i % 2 == 0) ? x1 : x0;
            double tn = t + td;
            double a = Math.abs(amp);
            g.setPaint(a > 0.5 ? src : load);
            g.setStroke(new BasicStroke((float) Math.max(1.0, 4.0 * a)));
            g.drawLine((float) x, (float) (y0 + t * tScale), (float) xn, (float) (y0 + tn * tScale));
            g.setPaint(text);
            g.setFont(new Font("SansSerif", Font.PLAIN, (int) Math.max(9.5, fs - 2)));
            g.drawString(fmt(amp), (float) ((x + xn) / 2.0), (float) (y0 + (t + td / 2) * tScale));
            x = xn;
            t = tn;
            amp *= (i % 2 == 0) ? gl : gs;
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("bounce-diagram"));
            ob.add("tdNs", NElement.of(td));
            ob.add("bounces", NElement.of(bounces));
            dump.dump(rc, "bounce-diagram", ob.build());
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }
}
