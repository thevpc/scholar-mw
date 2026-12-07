package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxGraphics;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.math.LinkMath;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;

/**
 * {@code link-budget} — one-way link budget table with margin.
 *
 * <pre>
 *   link-budget(ptx:20 gtx:6 grx:2 freq:2.4e9 distance:1000 margin-required:10)
 * </pre>
 */
public class LinkBudgetBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "ptx", "gtx", "grx", "freq", "distance", "losses", "rx-sensitivity",
            "margin-required", "bandwidth", "noise-figure", "title", "theme",
            "bg", "text-color", "muted-color", "good-color", "bad-color",
            "font-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("link-budget")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 460, 100, 2000, 280))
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
        double ptx = ChartProps.dbl(rc, "ptx", 20.0);
        double gtx = ChartProps.dbl(rc, "gtx", 6.0);
        double grx = ChartProps.dbl(rc, "grx", 2.0);
        double freq = ChartProps.dbl(rc, "freq", 2.4e9);
        double distance = ChartProps.dbl(rc, "distance", 1000.0);
        double losses = ChartProps.dbl(rc, "losses", 3.0);
        double sensitivity = ChartProps.dbl(rc, "rx-sensitivity", -95.0);
        double required = ChartProps.dbl(rc, "margin-required", 10.0);
        double fspl = LinkMath.fsplDb(freq, distance);
        double prx = LinkMath.receivedPowerDbm(ptx, gtx, grx, freq, distance, losses);
        double margin = prx - sensitivity;
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        Color muted = ChartProps.color(rc, "muted-color", new Color(0xB0BEC5), new Color(0x546E7A));
        Color good = ChartProps.color(rc, "good-color", new Color(0x4CAF50), new Color(0x2E7D32));
        Color bad = ChartProps.color(rc, "bad-color", new Color(0xEF5350), new Color(0xC62828));
        NTxGraphics g = rc.graphics();
        Color bg = ChartProps.color(rc, "bg", new Color(0x0F121C), new Color(0xFFFFFF));
        if (bg != null) {
            g.setPaint(bg);
            g.fillRect(b.minX(), b.minY(), b.widthX(), b.widthY());
        }
        String title = ChartProps.string(rc, "title", "Link budget");
        int fs = (int) Math.max(10, ChartProps.fontSize(rc, 11));
        double x = b.minX() + 10;
        double y = b.minY() + fs + 4;
        g.setFont(new Font("SansSerif", Font.BOLD, (int) (fs * 1.1)));
        g.setPaint(text);
        g.drawString(title, x, y);
        y += fs * 1.6;
        String[][] rows = {
                {"TX power", fmt(ptx) + " dBm"},
                {"TX gain", fmt(gtx) + " dBi"},
                {"RX gain", fmt(grx) + " dBi"},
                {"Frequency", fmt(freq / 1e9) + " GHz"},
                {"Distance", fmt(distance) + " m"},
                {"FSPL", fmt(fspl) + " dB"},
                {"Other losses", fmt(losses) + " dB"},
                {"Received power", fmt(prx) + " dBm"},
                {"Receiver sensitivity", fmt(sensitivity) + " dBm"},
                {"Margin", fmt(margin) + " dB (" + (margin >= required ? "OK" : "LOW") + ")"}
        };
        g.setFont(new Font("SansSerif", Font.PLAIN, (int) Math.max(9.5, fs - 2)));
        for (String[] row : rows) {
            g.setPaint(muted);
            g.drawString(row[0], x, y);
            g.setPaint(text);
            double w = g.getFontMetrics().stringWidth(row[1]);
            g.drawString(row[1], b.maxX() - 12 - w, y);
            y += fs * 1.25;
            if (y > b.maxY() - fs * 2) {
                break;
            }
        }
        // margin bar
        double bx = x;
        double by = b.maxY() - fs * 1.5;
        double bw = b.widthX() - 20;
        double frac = Math.max(0, Math.min(1, (margin + 10) / 40.0));
        g.setPaint(muted);
        g.setStroke(new BasicStroke(0.8f));
        g.drawRect((float) bx, (float) by, (float) bw, (float) fs * 0.75f);
        g.setPaint(margin >= required ? good : bad);
        g.fillRect((float) bx, (float) by, (float) (bw * frac), (float) fs * 0.75f);
        g.setPaint(text);
        g.setFont(new Font("SansSerif", Font.PLAIN, (int) Math.max(9.5, fs - 2)));
        g.drawString("required " + fmt(required) + " dB", bx, by - 3);

        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("link-budget"));
            ob.add("prx", NElement.of(prx));
            ob.add("fspl", NElement.of(fspl));
            ob.add("margin", NElement.of(margin));
            dump.dump(rc, "link-budget", ob.build());
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.3g", v);
    }
}
