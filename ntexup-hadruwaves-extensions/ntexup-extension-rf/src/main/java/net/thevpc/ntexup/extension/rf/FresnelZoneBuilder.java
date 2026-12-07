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
 * {@code fresnel-zone} — first Fresnel-zone clearance diagram.
 *
 * <pre>
 *   fresnel-zone(distance:1000 freq:2.4e9 obstruction:5 clearance:0)
 * </pre>
 */
public class FresnelZoneBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "distance", "freq", "tx-height", "rx-height", "obstruction",
            "clearance", "title", "line-color", "zone-color", "obstacle-color",
            "text-color", "line-width", "font-size", "theme"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("fresnel-zone")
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
        double distance = Math.max(0.1, ChartProps.dbl(rc, "distance", 1000));
        double freq = Math.max(1e6, ChartProps.dbl(rc, "freq", 2.4e9));
        double txH = Math.max(0.1, ChartProps.dbl(rc, "tx-height", 30));
        double rxH = Math.max(0.1, ChartProps.dbl(rc, "rx-height", 2));
        double obstruction = ChartProps.dbl(rc, "obstruction", 0);
        double lambda = 299792458.0 / freq;
        double r1 = Math.sqrt(lambda * distance / 4.0);
        double clearance = r1 - obstruction;
        String title = ChartProps.string(rc, "title", "First Fresnel zone");
        Color line = ChartProps.color(rc, "line-color", new Color(0xDCE6F5), new Color(0x263238));
        Color zone = ChartProps.color(rc, "zone-color", new Color(0x64B5F6), new Color(0x1565C0));
        Color obstacle = ChartProps.color(rc, "obstacle-color", new Color(0xEF5350), new Color(0xC62828));
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        int fs = (int) Math.max(10, ChartProps.fontSize(rc, 10));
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
        double hScale = (ground - top) / Math.max(1.0, Math.max(txH, rxH) + r1 * 1.2);
        double txY = ground - txH * hScale;
        double rxY = ground - rxH * hScale;
        g.setPaint(line);
        g.setStroke(new BasicStroke(2));
        g.drawLine((float) x0, (float) ground, (float) x1, (float) ground);
        g.drawLine((float) x0, (float) txY, (float) x1, (float) rxY);
        // zone ellipse
        g.setPaint(ChartProps.alpha(zone, 180));
        g.setStroke(new BasicStroke(1.2f));
        double[] ux = new double[81];
        double[] uy = new double[81];
        double[] lx = new double[81];
        double[] ly = new double[81];
        for (int i = 0; i <= 80; i++) {
            double t = i / 80.0;
            double x = x0 + (x1 - x0) * t;
            double r = Math.sqrt(lambda * distance * t * (1 - t));
            double yc = ground - (txH + (rxH - txH) * t) * hScale;
            ux[i] = x;
            uy[i] = yc - r * hScale;
            lx[i] = x;
            ly[i] = yc + r * hScale;
        }
        g.drawPolyline(ux, uy, ux.length);
        g.drawPolyline(lx, ly, lx.length);
        // obstruction at middle
        if (obstruction > 0) {
            double xm = (x0 + x1) / 2.0;
            g.setPaint(obstacle);
            g.fillRect((float) (xm - 8), (float) (ground - obstruction * hScale), 16,
                    (float) (obstruction * hScale));
        }
        g.setPaint(text);
        g.setFont(new Font("SansSerif", Font.PLAIN, (int) Math.max(9.5, fs - 1)));
        g.drawString("Tx", (float) x0 - 10, (float) txY - 4);
        g.drawString("Rx", (float) x1 + 4, (float) rxY - 4);
        g.drawString(String.format(java.util.Locale.ROOT, "r1 = %.2f m", r1), b.minX() + 8, b.maxY() - fs * 1.6);
        g.drawString(String.format(java.util.Locale.ROOT, "clearance = %.2f m (%s)", clearance,
                clearance >= 0 ? "clear" : "blocked"), b.minX() + 8, b.maxY() - fs * 0.6);
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("fresnel-zone"));
            ob.add("r1", NElement.of(r1));
            ob.add("clearance", NElement.of(clearance));
            dump.dump(rc, "fresnel-zone", ob.build());
        }
    }
}
