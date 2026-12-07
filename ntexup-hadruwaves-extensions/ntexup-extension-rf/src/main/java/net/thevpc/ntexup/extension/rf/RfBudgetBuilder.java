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
 * {@code rf-budget} — receiver/transmitter cascade gain and noise figure.
 *
 * <pre>
 *   rf-budget(stages:"LNA,20,1.5;Filter,-3,3;Mixer,-8,9;IF amp,30,4")
 * </pre>
 */
public class RfBudgetBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "stages", "title", "theme", "text-color", "muted-color",
            "gain-color", "nf-color", "font-size", "line-width"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("rf-budget")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 520, 120, 2000, 320))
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
        String spec = ChartProps.string(rc, "stages",
                "LNA,20,1.5;Filter,-3,3;Mixer,-8,9;IF amp,30,4");
        String[] parts = spec.split(";");
        java.util.List<String> names = new java.util.ArrayList<>();
        java.util.List<Double> gains = new java.util.ArrayList<>();
        java.util.List<Double> nfs = new java.util.ArrayList<>();
        for (String p : parts) {
            String[] q = p.trim().split(",");
            if (q.length >= 3) {
                try {
                    names.add(q[0].trim());
                    gains.add(Double.parseDouble(q[1].trim()));
                    nfs.add(Double.parseDouble(q[2].trim()));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        double[] cumGain = new double[gains.size()];
        double[] cumNf = new double[gains.size()];
        double g = 0;
        double f = 0;
        for (int i = 0; i < gains.size(); i++) {
            double gi = Math.pow(10, gains.get(i) / 10.0);
            double fi = Math.pow(10, nfs.get(i) / 10.0);
            if (i == 0) {
                f = fi;
            } else {
                f = f + (fi - 1.0) / Math.max(1e-12, Math.pow(10, g / 10.0));
            }
            g += gains.get(i);
            cumGain[i] = g;
            cumNf[i] = 10.0 * Math.log10(Math.max(1e-12, f));
        }
        Color text = ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        Color muted = ChartProps.color(rc, "muted-color", new Color(0xB0BEC5), new Color(0x546E7A));
        Color gc = ChartProps.color(rc, "gain-color", new Color(0x64B5F6), new Color(0x1565C0));
        Color nc = ChartProps.color(rc, "nf-color", new Color(0xFFD700), new Color(0xD32F2F));
        int fs = (int) Math.max(8, ChartProps.dbl(rc, "font-size", 10));
        NTxGraphics gfx = rc.graphics();
        String title = ChartProps.string(rc, "title", "RF budget");
        gfx.setFont(new Font("SansSerif", Font.BOLD, (int) (fs * 1.1)));
        gfx.setPaint(text);
        gfx.drawString(title, b.minX() + 8, b.minY() + fs);
        double y = b.minY() + fs * 2.4;
        double x0 = b.minX() + 8;
        double x1 = b.maxX() - 8;
        gfx.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        gfx.setPaint(muted);
        gfx.drawString("stage", x0, (float) y);
        gfx.drawString("G (dB)", x0 + (x1 - x0) * 0.3, (float) y);
        gfx.drawString("NF (dB)", x0 + (x1 - x0) * 0.48, (float) y);
        gfx.drawString("cum G", x0 + (x1 - x0) * 0.66, (float) y);
        gfx.drawString("cum NF", x0 + (x1 - x0) * 0.82, (float) y);
        y += fs;
        gfx.setStroke(new BasicStroke(0.8f));
        gfx.drawLine((float) x0, (float) y, (float) x1, (float) y);
        y += fs * 1.1;
        gfx.setPaint(text);
        for (int i = 0; i < names.size(); i++) {
            gfx.drawString(names.get(i), x0, (float) y);
            gfx.drawString(fmt(gains.get(i)), x0 + (x1 - x0) * 0.3, (float) y);
            gfx.drawString(fmt(nfs.get(i)), x0 + (x1 - x0) * 0.48, (float) y);
            gfx.setPaint(gc);
            gfx.drawString(fmt(cumGain[i]), x0 + (x1 - x0) * 0.66, (float) y);
            gfx.setPaint(nc);
            gfx.drawString(fmt(cumNf[i]), x0 + (x1 - x0) * 0.82, (float) y);
            gfx.setPaint(text);
            y += fs * 1.3;
            if (y > b.maxY() - fs) {
                break;
            }
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("rf-budget"));
            ob.add("stages", NElement.of(names.size()));
            if (!names.isEmpty()) {
                ob.add("gain", NElement.of(cumGain[cumGain.length - 1]));
                ob.add("nf", NElement.of(cumNf[cumNf.length - 1]));
            }
            dump.dump(rc, "rf-budget", ob.build());
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f", v);
    }
}
