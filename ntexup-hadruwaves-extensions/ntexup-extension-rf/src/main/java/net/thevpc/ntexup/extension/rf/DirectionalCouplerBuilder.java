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
 * {@code directional-coupler} — 4-port directional coupler schematic + table.
 *
 * <pre>
 *   directional-coupler(coupling:10 directivity:20 isolation:30)
 * </pre>
 */
public class DirectionalCouplerBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "coupling", "directivity", "isolation", "insertion-loss", "title",
            "line-color", "box-color", "text-color", "line-width", "font-size", "theme"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("directional-coupler")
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
        double coupling = ChartProps.dbl(rc, "coupling", 10.0);
        double directivity = ChartProps.dbl(rc, "directivity", 20.0);
        double isolation = ChartProps.dbl(rc, "isolation", 30.0);
        double loss = ChartProps.dbl(rc, "insertion-loss", 0.5);
        String title = ChartProps.string(rc, "title", "Directional coupler");
        Color line = ChartProps.color(rc, "line-color", new Color(0xDCE6F5), new Color(0x263238));
        Color box = ChartProps.color(rc, "box-color", new Color(0x64B5F6), new Color(0xBBDEFB));
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        int fs = (int) Math.max(8, ChartProps.dbl(rc, "font-size", 10));
        NTxGraphics g = rc.graphics();
        if (title != null && !title.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, fs));
            g.setPaint(text);
            g.drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }
        double cx = b.minX() + b.widthX() * 0.30;
        double cy = b.minY() + b.widthY() * 0.47;
        double w = b.widthX() * 0.24;
        double h = b.widthY() * 0.22;
        g.setPaint(box);
        g.fillRect(cx - w / 2, cy - h / 2, w, h);
        g.setPaint(line);
        g.setStroke(new BasicStroke(2));
        g.drawRect((float) (cx - w / 2), (float) (cy - h / 2), (float) w, (float) h);
        // ports
        g.drawLine((float) (cx - w / 2 - 40), (float) cy, (float) (cx - w / 2), (float) cy);
        g.drawLine((float) (cx + w / 2), (float) cy, (float) (cx + w / 2 + 40), (float) cy);
        g.drawLine((float) cx, (float) (cy - h / 2), (float) cx, (float) (cy - h / 2 - 35));
        g.drawLine((float) cx, (float) (cy + h / 2), (float) cx, (float) (cy + h / 2 + 35));
        g.setPaint(text);
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        g.drawString("P1 in", (float) (cx - w / 2 - 40), (float) cy - 5);
        g.drawString("P2 thru", (float) (cx + w / 2 + 4), (float) cy - 5);
        g.drawString("P3 coupled", (float) cx + 5, (float) (cy - h / 2 - 20));
        g.drawString("P4 isolated", (float) cx + 5, (float) (cy + h / 2 + 30));
        // table
        double tx = b.minX() + b.widthX() * 0.58;
        double ty = b.minY() + fs * 3;
        String[][] rows = {
                {"Coupling", fmt(coupling) + " dB"},
                {"Directivity", fmt(directivity) + " dB"},
                {"Isolation", fmt(isolation) + " dB"},
                {"Insertion loss", fmt(loss) + " dB"},
                {"S31", fmt(-coupling) + " dB"},
                {"S41", fmt(-isolation) + " dB"}
        };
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
            ob.add("kind", NElement.of("directional-coupler"));
            ob.add("coupling", NElement.of(coupling));
            dump.dump(rc, "directional-coupler", ob.build());
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }
}
