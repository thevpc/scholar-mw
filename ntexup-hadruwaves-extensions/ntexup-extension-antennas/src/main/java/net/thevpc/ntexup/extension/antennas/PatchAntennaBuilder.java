package net.thevpc.ntexup.extension.antennas;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxGraphics;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.antennas.phys.PatchAntennaMath;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;

/**
 * {@code patch-antenna} — rectangular inset-fed patch top view with dimensions.
 *
 * <pre>
 *   patch-antenna(freq:2.4e9 er:4.4 h:1.6e-3 inset:0.25)
 *   patch-antenna(w:38mm l:29mm h:1.6mm er:4.4)
 * </pre>
 */
public class PatchAntennaBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "freq", "w", "l", "h", "er", "inset", "gap", "feed-w", "title",
            "show-labels", "show-dimensions", "substrate-color", "patch-color",
            "feed-color", "text-color", "font-size", "theme"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("patch-antenna")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 460, 100, 2000, 360))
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
        double freq = Props.dbl(rc, "freq", 2.4e9);
        double er = Props.dbl(rc, "er", 4.4);
        double h = Props.dbl(rc, "h", 1.6e-3);
        double w = Props.dbl(rc, "w", PatchAntennaMath.width(freq, er));
        double l = Props.dbl(rc, "l", PatchAntennaMath.length(freq, er, h, w));
        double inset = Props.dbl(rc, "inset", PatchAntennaMath.insetDepth(l, er));
        double gap = Props.dbl(rc, "gap", w * 0.04);
        double feedW = Props.dbl(rc, "feed-w", w * 0.08);
        boolean labels = Props.bool(rc, "show-labels", true);
        boolean dims = Props.bool(rc, "show-dimensions", true);
        String title = Props.string(rc, "title", "Inset-fed patch");
        Color substrate = Props.color(rc, "substrate-color", new Color(0x90CAF9), new Color(0xE3F2FD));
        Color patch = Props.color(rc, "patch-color", new Color(0xFFD700), new Color(0xD32F2F));
        Color feed = Props.color(rc, "feed-color", new Color(0xFFD700), new Color(0xB71C1C));
        Color text = Props.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        int fs = (int) Math.max(8, Props.dbl(rc, "font-size", 10));
        NTxGraphics g = rc.graphics();

        if (title != null && !title.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, fs));
            g.setPaint(text);
            g.drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }
        double top = b.minY() + fs * 2.0;
        double bottom = b.maxY() - fs * 1.5;
        double scale = Math.min((b.widthX() - 70) / w, (bottom - top) / l) * 0.82;
        double pw = w * scale;
        double pl = l * scale;
        double cx = b.minX() + b.widthX() / 2.0;
        double px = cx - pw / 2.0;
        double py = top + 10;
        // substrate
        g.setPaint(substrate);
        g.fillRect(cx - pw * 0.7, py - 10, pw * 1.4, pl + 34);
        g.setPaint(substrate.darker());
        g.setStroke(new BasicStroke(1.0f));
        g.drawRect((float) (cx - pw * 0.7), (float) (py - 10), (float) (pw * 1.4), (float) (pl + 34));
        // patch body above the inset
        double iy = py + pl - inset * scale;
        double bodyH = iy - py;
        double flankW = (pw - feedW * scale - 2 * gap * scale) / 2.0;
        g.setPaint(patch);
        g.fillRect(px, py, pw, bodyH);
        g.fillRect(px, iy, flankW, inset * scale);
        g.fillRect(px + flankW + feedW * scale + 2 * gap * scale, iy, flankW, inset * scale);
        // feed line
        g.setPaint(feed);
        g.fillRect(cx - feedW * scale / 2.0, iy, feedW * scale, pl - bodyH + 12);
        // dimensions
        g.setPaint(text);
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        if (labels) {
            g.drawString("W=" + mm(w), cx - 20, py - 4);
            g.drawString("L=" + mm(l), px + pw + 6, py + pl / 2);
            g.drawString("y0=" + mm(inset), cx + 6, iy + 4);
            g.drawString("g=" + mm(gap) + "  wf=" + mm(feedW), cx + 6, iy + fs + 2);
            g.drawString("εr=" + fmt(er) + "  h=" + mm(h), cx - pw * 0.7 + 4, py + pl + 24);
        }
        if (dims) {
            g.setPaint(text);
            g.setStroke(new BasicStroke(0.8f));
            arrow(g, px, py - 8, px + pw, py - 8);
            arrow(g, px + pw + 10, py, px + pw + 10, py + pl);
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("patch-antenna"));
            ob.add("w", NElement.of(w));
            ob.add("l", NElement.of(l));
            ob.add("inset", NElement.of(inset));
            dump.dump(rc, "patch-antenna", ob.build());
        }
    }

    private void arrow(NTxGraphics g, double x1, double y1, double x2, double y2) {
        g.drawLine(x1, y1, x2, y2);
        double a = Math.atan2(y2 - y1, x2 - x1);
        double s = 4;
        g.drawLine(x2, y2, x2 - s * Math.cos(a - 0.4), y2 - s * Math.sin(a - 0.4));
        g.drawLine(x2, y2, x2 - s * Math.cos(a + 0.4), y2 - s * Math.sin(a + 0.4));
        g.drawLine(x1, y1, x1 + s * Math.cos(a - 0.4), y1 + s * Math.sin(a - 0.4));
        g.drawLine(x1, y1, x1 + s * Math.cos(a + 0.4), y1 + s * Math.sin(a + 0.4));
    }

    private static String mm(double m) {
        return String.format(java.util.Locale.ROOT, "%.2f mm", m * 1000.0);
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.3g", v);
    }
}
