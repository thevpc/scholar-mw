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
 * {@code wilkinson} — N-way Wilkinson divider schematic + ideal S-parameters.
 *
 * <pre>
 *   wilkinson(n:2 z0:50 freq:2.4e9)
 * </pre>
 */
public class WilkinsonBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "n", "z0", "freq", "isolation", "return-loss", "title",
            "line-color", "branch-color", "resistor-color", "text-color",
            "line-width", "font-size", "theme"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("wilkinson")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 460, 140, 2000, 340))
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
        int n = Math.max(2, Math.min(4, ChartProps.integer(rc, "n", 2)));
        double z0 = ChartProps.dbl(rc, "z0", 50.0);
        double branchZ = z0 * Math.sqrt(n);
        double res = n * z0;
        String title = ChartProps.string(rc, "title", "Wilkinson divider");
        Color line = ChartProps.color(rc, "line-color", new Color(0xDCE6F5), new Color(0x263238));
        Color branch = ChartProps.color(rc, "branch-color", new Color(0x64B5F6), new Color(0x1565C0));
        Color resistor = ChartProps.color(rc, "resistor-color", new Color(0xFFD700), new Color(0xD32F2F));
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        int fs = (int) Math.max(8, ChartProps.dbl(rc, "font-size", 10));
        NTxGraphics g = rc.graphics();
        if (title != null && !title.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, fs));
            g.setPaint(text);
            g.drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }
        double x0 = b.minX() + b.widthX() * 0.18;
        double xj = b.minX() + b.widthX() * 0.45;
        double x1 = b.maxX() - b.widthX() * 0.18;
        double cy = b.minY() + b.widthY() * 0.45;
        g.setPaint(line);
        g.setStroke(new BasicStroke(2));
        g.drawLine((float) x0, (float) cy, (float) xj, (float) cy);
        double span = b.widthY() * 0.16;
        for (int i = 0; i < n; i++) {
            double y = cy - span * (n - 1) / 2.0 + span * i;
            g.setPaint(branch);
            g.drawLine((float) xj, (float) cy, (float) xj, (float) y);
            g.drawLine((float) xj, (float) y, (float) x1, (float) y);
            g.setPaint(text);
            g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
            g.drawString("P" + (i + 1), (float) x1 + 4, (float) y + 3);
        }
        g.setPaint(resistor);
        g.setStroke(new BasicStroke(2.5f));
        double ry = cy;
        g.drawLine((float) (xj + 10), (float) (ry - 12), (float) (xj + 10), (float) (ry + 12));
        g.setPaint(text);
        g.drawString("R=" + fmt(res) + "\u03a9", (float) xj + 14, (float) ry + 20);
        // table
        double tx = b.minX() + b.widthX() * 0.58;
        double ty = b.minY() + fs * 3;
        String[][] rows = {
                {"N", String.valueOf(n)},
                {"Z0", fmt(z0) + " \u03a9"},
                {"branch Z", fmt(branchZ) + " \u03a9"},
                {"isolation R", fmt(res) + " \u03a9"},
                {"S21", fmt(-10 * Math.log10(n)) + " dB"},
                {"S32", "< -20 dB"},
                {"return loss", "> 20 dB"}
        };
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        for (String[] row : rows) {
            g.setPaint(text);
            g.drawString(row[0], (float) tx, (float) ty);
            double tw = g.getFontMetrics().stringWidth(row[1]);
            g.drawString(row[1], (float) (b.maxX() - 12 - tw), (float) ty);
            ty += fs * 1.35;
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("wilkinson"));
            ob.add("n", NElement.of(n));
            ob.add("z0", NElement.of(z0));
            dump.dump(rc, "wilkinson", ob.build());
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }
}
