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
 * {@code ray-tracing-2d} — two-ray ground-reflection diagram.
 *
 * <pre>
 *   ray-tracing-2d(distance:100 tx-height:20 rx-height:2 reflection-coefficient:-1)
 * </pre>
 */
public class RayTracing2DBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "distance", "tx-height", "rx-height", "reflection-coefficient",
            "title", "line-color", "direct-color", "reflected-color", "text-color",
            "line-width", "font-size", "theme"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("ray-tracing-2d")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 520, 100, 2000, 280))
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
        double distance = Math.max(0.1, ChartProps.dbl(rc, "distance", 100));
        double txH = Math.max(0.1, ChartProps.dbl(rc, "tx-height", 20));
        double rxH = Math.max(0.1, ChartProps.dbl(rc, "rx-height", 2));
        double gamma = ChartProps.dbl(rc, "reflection-coefficient", -1.0);
        String title = ChartProps.string(rc, "title", "Two-ray reflection");
        Color line = ChartProps.color(rc, "line-color", new Color(0xDCE6F5), new Color(0x263238));
        Color direct = ChartProps.color(rc, "direct-color", new Color(0x64B5F6), new Color(0x1565C0));
        Color refl = ChartProps.color(rc, "reflected-color", new Color(0xFFD700), new Color(0xD32F2F));
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        int fs = (int) Math.max(8, ChartProps.dbl(rc, "font-size", 10));
        NTxGraphics g = rc.graphics();
        if (title != null && !title.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, fs));
            g.setPaint(text);
            g.drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }
        double top = b.minY() + fs * 2.2;
        double ground = b.maxY() - fs * 2.2;
        double x0 = b.minX() + b.widthX() * 0.1;
        double x1 = b.maxX() - b.widthX() * 0.1;
        double hScale = (ground - top) / Math.max(1.0, Math.max(txH, rxH) * 1.2);
        double txY = ground - txH * hScale;
        double rxY = ground - rxH * hScale;
        double xr = x0 + (x1 - x0) * (txH / (txH + rxH));
        g.setPaint(line);
        g.setStroke(new BasicStroke(2));
        g.drawLine((float) x0, (float) ground, (float) x1, (float) ground);
        g.setPaint(direct);
        g.setStroke(new BasicStroke(2));
        g.drawLine((float) x0, (float) txY, (float) x1, (float) rxY);
        g.setPaint(refl);
        g.drawLine((float) x0, (float) txY, (float) xr, (float) ground);
        g.drawLine((float) xr, (float) ground, (float) x1, (float) rxY);
        // image
        g.setPaint(ChartProps.alpha(refl, 100));
        g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10,
                new float[]{4, 4}, 0));
        g.drawLine((float) x0, (float) (ground + txH * hScale), (float) x1, (float) rxY);
        g.setPaint(text);
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        g.drawString("Tx", (float) x0 - 10, (float) txY - 4);
        g.drawString("Rx", (float) x1 + 4, (float) rxY - 4);
        g.drawString("ground reflection", (float) xr - 26, (float) ground + fs + 2);
        double directLen = Math.hypot(distance, txH - rxH);
        double reflLen = Math.hypot(distance * txH / (txH + rxH), txH)
                + Math.hypot(distance * rxH / (txH + rxH), rxH);
        g.drawString(String.format(java.util.Locale.ROOT,
                "direct %.2f m   reflected %.2f m   Γ=%.2f", directLen, reflLen, gamma),
                b.minX() + 8, b.maxY() - fs * 0.6);
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("ray-tracing-2d"));
            ob.add("direct", NElement.of(directLen));
            ob.add("reflected", NElement.of(reflLen));
            dump.dump(rc, "ray-tracing-2d", ob.build());
        }
    }
}
