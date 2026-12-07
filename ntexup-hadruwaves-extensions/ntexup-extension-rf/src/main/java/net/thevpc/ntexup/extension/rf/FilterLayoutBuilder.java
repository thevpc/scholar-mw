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
 * {@code filter-layout} — LC ladder or stub-filter schematic.
 *
 * <pre>
 *   filter-layout(type:"lowpass" order:5 topology:"lc-ladder")
 *   filter-layout(type:"bandpass" topology:"stub" order:3)
 * </pre>
 */
public class FilterLayoutBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "type", "order", "topology", "values", "title", "show-labels",
            "line-color", "element-color", "text-color", "ground-color",
            "line-width", "font-size", "stub-px"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("filter-layout")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 420, 70, 2000, 200))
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
        String type = ChartProps.string(rc, "type", "lowpass").toLowerCase(java.util.Locale.ROOT);
        int order = Math.max(1, Math.min(10, ChartProps.integer(rc, "order", 5)));
        String topology = ChartProps.string(rc, "topology", "lc-ladder").toLowerCase(java.util.Locale.ROOT);
        boolean labels = ChartProps.bool(rc, "show-labels", true);
        String title = ChartProps.string(rc, "title", "Filter");
        Color line = ChartProps.color(rc, "line-color", new Color(0xDCE6F5), new Color(0x263238));
        Color element = ChartProps.color(rc, "element-color", new Color(0xCE93D8), new Color(0x8E24AA));
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        Color ground = ChartProps.color(rc, "ground-color", new Color(0xB0BEC5), new Color(0x546E7A));
        int fs = (int) Math.max(8, ChartProps.dbl(rc, "font-size", 10));
        NTxGraphics g = rc.graphics();
        if (title != null && !title.isEmpty()) {
            g.setFont(new Font("SansSerif", Font.BOLD, fs));
            g.setPaint(text);
            g.drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }
        double top = b.minY() + fs * 2.0;
        double y = top + (b.maxY() - top) * 0.45;
        double x0 = b.minX() + 18;
        double x1 = b.maxX() - 18;
        double width = x1 - x0;
        g.setPaint(line);
        g.setStroke(new BasicStroke((float) ChartProps.dbl(rc, "line-width", 2.0),
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(x0, y, x1, y);
        g.drawLine(x0, y - 6, x0, y + 6);
        g.drawLine(x1, y - 6, x1, y + 6);
        if (topology.contains("stub")) {
            double stubPx = Math.max(15, ChartProps.dbl(rc, "stub-px", (b.maxY() - y) * 0.55));
            for (int i = 0; i < order; i++) {
                double x = x0 + width * (i + 1) / (order + 1.0);
                g.setPaint(element);
                g.setStroke(new BasicStroke(2f));
                g.drawLine(x, y, x, y + stubPx);
                g.setPaint(ground);
                g.drawLine(x - 5, y + stubPx, x + 5, y + stubPx);
                g.drawLine(x - 3, y + stubPx + 3, x + 3, y + stubPx + 3);
                if (labels) {
                    g.setPaint(text);
                    g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
                    g.drawString("stub " + (i + 1), x - 10, y + stubPx + fs + 6);
                }
            }
        } else {
            boolean high = type.contains("high");
            boolean band = type.contains("band");
            for (int i = 0; i < order; i++) {
                boolean series = i % 2 == 0;
                double x = x0 + width * (i + 1) / (order + 1.0);
                if (series) {
                    drawSeries(g, x - 18, y, 36, !high, element);
                    if (labels) {
                        label(g, x, y - 12, (high ? "C" : "L") + (i + 1), text, fs);
                    }
                } else {
                    drawShunt(g, x, y, 34, high, element, ground);
                    if (labels) {
                        label(g, x, y + 34 + fs, (high ? "L" : "C") + (i + 1), text, fs);
                    }
                }
                if (band) {
                    // band-pass: mark the resonant nature in the label
                    if (labels) {
                        label(g, x, y + 34 + 2 * fs + 2, "LC", text, fs);
                    }
                }
            }
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("filter-layout"));
            ob.add("type", NElement.of(type));
            ob.add("order", NElement.of(order));
            ob.add("topology", NElement.of(topology));
            dump.dump(rc, "filter-layout", ob.build());
        }
    }

    private void drawSeries(NTxGraphics g, double x, double y, double len, boolean inductor, Color color) {
        g.setPaint(color);
        g.setStroke(new BasicStroke(2f));
        if (inductor) {
            double step = len / 4.0;
            g.drawLine(x, y, x + step / 2, y);
            for (int i = 0; i < 3; i++) {
                double cx = x + step / 2 + i * step;
                g.drawArc(cx - step / 2, y - step / 2, step, step, 0, 180);
            }
            g.drawLine(x + len - step / 2, y, x + len, y);
        } else {
            g.drawLine(x, y, x + len * 0.4, y);
            g.drawLine(x + len * 0.4, y - 7, x + len * 0.4, y + 7);
            g.drawLine(x + len * 0.6, y - 7, x + len * 0.6, y + 7);
            g.drawLine(x + len * 0.6, y, x + len, y);
        }
    }

    private void drawShunt(NTxGraphics g, double x, double y, double len, boolean inductor,
                           Color color, Color ground) {
        g.setPaint(color);
        g.setStroke(new BasicStroke(2f));
        if (inductor) {
            g.drawLine(x, y, x, y + len);
        } else {
            g.drawLine(x, y, x, y + len * 0.55);
            g.drawLine(x - 8, y + len * 0.55, x + 8, y + len * 0.55);
            g.drawLine(x - 8, y + len * 0.70, x + 8, y + len * 0.70);
            g.drawLine(x, y + len * 0.70, x, y + len);
        }
        g.setPaint(ground);
        g.drawLine(x - 6, y + len, x + 6, y + len);
        g.drawLine(x - 3, y + len + 3, x + 3, y + len + 3);
    }

    private void label(NTxGraphics g, double x, double y, String s, Color color, int fs) {
        g.setPaint(color);
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        double w = g.getFontMetrics().stringWidth(s);
        g.drawString(s, x - w / 2.0, y);
    }
}
