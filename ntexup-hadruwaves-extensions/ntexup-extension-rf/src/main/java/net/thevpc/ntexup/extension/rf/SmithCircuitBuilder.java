package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxGraphics;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.ComplexLiteral;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Stroke;

/**
 * {@code smith-circuit} — physical schematic companion to a matching scenario.
 *
 * <pre>
 *   smith-circuit(kind:"single-stub" d:0.152 l:0.152 stub:"short" position:"shunt")
 *   smith-circuit(kind:"double-stub" d:0.1 s:0.125 l:0.12 l2:0.18)
 *   smith-circuit(kind:"l-network" topology:"series-L+shunt-C" value:5e-9 value2:2e-12 freq:1e9)
 *   smith-circuit(kind:"quarter-wave" zt:70.71)
 * </pre>
 */
public class SmithCircuitBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "kind", "d", "d1", "l", "l1", "l2", "s", "spacing", "stub", "stub-position",
            "topology", "value", "value2", "freq", "zt", "title", "show-labels",
            "line-color", "load-color", "stub-color", "element-color", "text-color",
            "ground-color", "line-width", "font-size", "stub-px", "chart"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-circuit")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(80, 2000, 320, 50, 2000, 180))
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
        SmithStyle style = SmithStyle.of(rc);
        NTxGraphics g = rc.graphics();
        Color line = ChartProps.color(rc, "line-color", new Color(0xDCE6F5), new Color(0x263238));
        Color load = ChartProps.color(rc, "load-color", new Color(0xFFD700), new Color(0xD32F2F));
        Color stubColor = ChartProps.color(rc, "stub-color", new Color(0x64B5F6), new Color(0x1565C0));
        Color element = ChartProps.color(rc, "element-color", new Color(0xCE93D8), new Color(0x8E24AA));
        Color text = ChartProps.color(rc, "text-color", style.textColor, style.textColor);
        Color ground = ChartProps.color(rc, "ground-color", new Color(0xB0BEC5), new Color(0x546E7A));
        float lw = (float) ChartProps.dbl(rc, "line-width", 2.0);
        int fs = (int) Math.max(8, ChartProps.fontSize(rc, 11));
        boolean labels = ChartProps.bool(rc, "show-labels", true);
        String title = ChartProps.string(rc, "title", null);
        String kind = ChartProps.string(rc, "kind", "single-stub").trim().toLowerCase(java.util.Locale.ROOT);
        String position = ChartProps.string(rc, "stub-position", "shunt");
        String stubType = ChartProps.string(rc, "stub", "short");
        double d = ChartProps.dbl(rc, "d", ChartProps.dbl(rc, "d1", 0.15));
        double l = ChartProps.dbl(rc, "l", ChartProps.dbl(rc, "l1", 0.15));
        double l2 = ChartProps.dbl(rc, "l2", 0.18);
        double s = ChartProps.has(rc, "spacing") ? ChartProps.dbl(rc, "spacing", 0.125)
                : ChartProps.dbl(rc, "s", 0.125);
        double stubPx = Math.max(12, ChartProps.dbl(rc, "stub-px", Math.min(55, b.widthY() * 0.22)));

        double top = b.minY() + (title == null ? 0 : fs * 1.6);
        double x0 = b.minX() + 12;
        double x1 = b.maxX() - 50;
        double y = top + (b.widthY() - (top - b.minY())) * 0.48;
        double width = Math.max(20, x1 - x0);

        if (title != null && !title.trim().isEmpty()) {
            g.setFont(new Font(ChartProps.string(rc, "font-family", "SansSerif"), Font.BOLD, fs));
            g.setPaint(text);
            g.drawString(title, b.minX() + 6, b.minY() + fs);
        }
        g.setStroke(new BasicStroke(lw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(line);
        g.drawLine(x0, y, x1, y);
        // generator
        g.drawLine(x0, y - 8, x0, y + 8);
        if (labels) {
            g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
            g.drawString("Z0", x0 + 2, y - 8);
        }

        if (kind.contains("double")) {
            double span = Math.max(0.35, d + s + 0.1);
            double scale = width / span;
            drawStub(g, x1 - d * scale, y, stubPx, stubType, stubColor, ground, lw);
            drawStub(g, x1 - (d + s) * scale, y, stubPx, stubType, stubColor, ground, lw);
            if (labels) {
                labelAt(g, x1 - d * scale + 8, y + stubPx + fs + 4, "d1=" + fmt(d), text, fs);
                labelAt(g, x1 - (d + s) * scale + 8, y + stubPx + fs + 4, "s=" + fmt(s), text, fs);
                labelAt(g, x1 - d * scale + 8, y + stubPx + 2 * fs + 6, "l1=" + fmt(l), text, fs);
                labelAt(g, x1 - (d + s) * scale + 8, y + stubPx + 2 * fs + 6, "l2=" + fmt(l2), text, fs);
            }
        } else if (kind.contains("quarter")) {
            double span = 0.35;
            double scale = width / span;
            double xa = x1 - 0.25 * scale;
            g.setPaint(element);
            g.setStroke(new BasicStroke(lw * 1.8f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.drawLine(xa, y, x1, y);
            g.setPaint(line);
            g.setStroke(new BasicStroke(lw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(xa, y - 10, xa, y + 10);
            g.drawLine(x1, y - 10, x1, y + 10);
            if (labels) {
                label(g, (xa + x1) / 2, y - 12, "\u03bb/4", text, fs);
                label(g, (xa + x1) / 2, y + 22, "Z_T=" + fmt(ChartProps.dbl(rc, "zt", 70.71)) + "\u03a9", text, fs);
            }
        } else if (kind.contains("l-network") || kind.contains("l-match")) {
            String topology = ChartProps.string(rc, "topology", "series-L+shunt-C")
                    .toLowerCase(java.util.Locale.ROOT).replace(" ", "");
            boolean seriesFirst = topology.startsWith("series");
            boolean firstL = topology.contains("series-l") || topology.startsWith("shunt-l");
            boolean secondC = topology.contains("shunt-c") || topology.contains("series-c");
            double xm = x0 + width * 0.45;
            double xs = x1 - width * 0.30;
            if (seriesFirst) {
                drawSeriesElement(g, xm - 18, y, 36, firstL, element, lw);
                drawShuntElement(g, xs, y, stubPx, secondC, element, ground, lw);
                if (labels) {
                    label(g, xm - 18, y - 16, (firstL ? "series L" : "series C"), text, fs);
                    label(g, xs, y + stubPx + fs, (secondC ? "shunt C" : "shunt L"), text, fs);
                }
            } else {
                drawShuntElement(g, xm, y, stubPx, firstL, element, ground, lw);
                drawSeriesElement(g, xs - 18, y, 36, !secondC, element, lw);
                if (labels) {
                    label(g, xm, y + stubPx + fs, (firstL ? "shunt L" : "shunt C"), text, fs);
                    label(g, xs - 18, y - 16, (!secondC ? "series L" : "series C"), text, fs);
                }
            }
            if (labels) {
                labelAt(g, b.minX() + 6, b.maxY() - 4, "f=" + fmt(ChartProps.dbl(rc, "freq", 1e9)) + " Hz", text, fs);
            }
        } else {
            double span = Math.max(0.35, d + 0.1);
            double scale = width / span;
            double xs = x1 - d * scale;
            drawStub(g, xs, y, stubPx, stubType, stubColor, ground, lw);
            if (labels) {
                labelAt(g, xs + 8, y + stubPx + fs + 4, "d=" + fmt(d) + "\u03bb", text, fs);
                labelAt(g, xs + 8, y + stubPx + 2 * fs + 6, "l=" + fmt(l) + "\u03bb", text, fs);
            }
        }

        // load at the right
        g.setPaint(load);
        g.setStroke(new BasicStroke(lw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(x1, y, x1, y - 14);
        g.drawLine(x1, y, x1, y + 14);
        NTxGraphics gg = g;
        gg.setPaint(load);
        gg.fillRect(x1 + 2, y - 12, 16, 24);
        if (labels) {
            g.setPaint(text);
            g.setFont(new Font("SansSerif", Font.BOLD, fs));
            g.drawString("Z_L", x1 + 20, y + 4);
        }

        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("smith-circuit"));
            ob.add("circuitKind", NElement.of(kind));
            ob.add("d", NElement.of(d));
            ob.add("l", NElement.of(l));
            ob.add("s", NElement.of(s));
            dump.dump(rc, "smith-circuit", ob.build());
        }
    }

    private void drawStub(NTxGraphics g, double x, double y, double len, String stub,
                          Color line, Color ground, float lw) {
        g.setPaint(line);
        g.setStroke(new BasicStroke(lw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine(x, y, x, y + len);
        if ("open".equalsIgnoreCase(stub)) {
            g.drawLine(x - 5, y + len, x + 5, y + len);
        } else {
            g.setPaint(ground);
            g.drawLine(x - 6, y + len, x + 6, y + len);
            g.drawLine(x - 4, y + len + 3, x + 4, y + len + 3);
        }
    }

    private void drawSeriesElement(NTxGraphics g, double x, double y, double len,
                                   boolean inductor, Color color, float lw) {
        g.setPaint(color);
        g.setStroke(new BasicStroke(lw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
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

    private void drawShuntElement(NTxGraphics g, double x, double y, double len,
                                  boolean capacitor, Color color, Color ground, float lw) {
        g.setPaint(color);
        g.setStroke(new BasicStroke(lw, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (capacitor) {
            g.drawLine(x, y, x, y + len * 0.55);
            g.drawLine(x - 8, y + len * 0.55, x + 8, y + len * 0.55);
            g.drawLine(x - 8, y + len * 0.70, x + 8, y + len * 0.70);
            g.drawLine(x, y + len * 0.70, x, y + len);
        } else {
            g.drawLine(x, y, x, y + len);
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

    private void labelAt(NTxGraphics g, double x, double y, String s, Color color, int fs) {
        g.setPaint(color);
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(9, fs - 2)));
        g.drawString(s, (float) x, (float) y);
    }

    private static String fmt(double v) {
        if (Math.abs(v) < 1e-12) {
            return "0";
        }
        if (v == Math.rint(v) && Math.abs(v) < 1e12) {
            return String.valueOf((long) v);
        }
        return String.format(java.util.Locale.ROOT, "%.3g", v);
    }
}
