package net.thevpc.ntexup.extension.antennas;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.antennas.phys.Complex2;
import net.thevpc.ntexup.extension.antennas.phys.DipoleImpedance;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.ComplexLiteral;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;
import java.awt.Font;

/**
 * {@code antenna-input-impedance} — a compact table of the dipole input
 * impedance Z(f) at a fixed length. Dumps the same values for scripts/tests.
 *
 * <pre>
 *   antenna-input-impedance(length:0.5 freq-start:0.8e9 freq-stop:1.2e9 freq-count:9)
 * </pre>
 */
public class AntennaInputImpedanceBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "length", "preset", "length-m", "design-freq", "freq-start", "freq-stop", "freq-count",
            "z0", "wire-radius", "title", "font-size", "text-color",
            "muted-color", "bg", "line-color"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("antenna-input-impedance")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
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
        double z0 = Math.max(1, net.thevpc.ntexup.extension.rf.chart.ChartProps.dbl(rc, "z0", 50.0));
        double length = net.thevpc.ntexup.extension.rf.chart.ChartProps.dbl(rc, "length", 0.5);
        double wireR = net.thevpc.ntexup.extension.rf.chart.ChartProps.dbl(rc, "wire-radius", 0.002);
        double designFreq = net.thevpc.ntexup.extension.rf.chart.ChartProps.dbl(rc, "design-freq", 1e9);
        double lengthM = net.thevpc.ntexup.extension.rf.chart.ChartProps.dbl(rc, "length-m",
                length * 299792458.0 / Math.max(1.0, designFreq));
        double f0 = net.thevpc.ntexup.extension.rf.chart.ChartProps.dbl(rc, "freq-start", 1e9);
        double f1 = net.thevpc.ntexup.extension.rf.chart.ChartProps.dbl(rc, "freq-stop", f0);
        int n = Math.max(1, net.thevpc.ntexup.extension.rf.chart.ChartProps.integer(rc, "freq-count", 1));
        if (!(f0 > 0)) {
            f0 = 1e9;
        }
        if (!(f1 > 0)) {
            f1 = f0;
        }
        String title = net.thevpc.ntexup.extension.rf.chart.ChartProps.string(rc,
                "title", "Dipole Z(f) table");
        Color text = net.thevpc.ntexup.extension.rf.chart.ChartProps.color(rc, "text-color",
                Color.WHITE, new Color(0x263238));
        Color muted = net.thevpc.ntexup.extension.rf.chart.ChartProps.color(rc, "muted-color",
                new Color(0xB0BEC5), new Color(0x546E7A));
        Color bg = net.thevpc.ntexup.extension.rf.chart.ChartProps.color(rc, "bg",
                new Color(0x0F121C), new Color(0xF7F9FC));
        rc.graphics().setPaint(bg);
        rc.graphics().fillRect(b.minX(), b.minY(), b.widthX(), b.widthY());
        int fs = (int) Math.min(14, Math.max(10,
                net.thevpc.ntexup.extension.rf.chart.ChartProps.fontSize(rc, 11)));
        double x = b.minX() + 10;
        double right = b.maxX() - 12;
        double y = b.minY() + fs + 4;
        rc.graphics().setFont(new Font("SansSerif", Font.BOLD, fs + 1));
        rc.graphics().setPaint(text);
        rc.graphics().drawString(title, x, y);
        y += fs * 1.55;

        // five compact numeric columns: f, Re Z, Im Z, |Gamma|, VSWR
        double[] col = {
                x,
                x + b.widthX() * 0.25,
                x + b.widthX() * 0.46,
                x + b.widthX() * 0.66,
                right
        };
        String[] heads = {"f (GHz)", "Re Z (\u03a9)", "Im Z (\u03a9)", "|\u0393|", "VSWR"};
        int hfs = Math.max(8, fs - 1);
        rc.graphics().setFont(new Font("SansSerif", Font.BOLD, hfs));
        rc.graphics().setPaint(muted);
        for (int c = 0; c < heads.length; c++) {
            double w = rc.graphics().getFontMetrics().stringWidth(heads[c]);
            double hx = c == 0 ? col[c] : col[c] - w;
            rc.graphics().drawString(heads[c], hx, y);
        }
        y += fs * 0.95;
        rc.graphics().setStroke(new java.awt.BasicStroke(0.8f));
        rc.graphics().setPaint(ChartProps.alpha(muted, 160));
        rc.graphics().drawLine(x, y, right, y);
        y += fs * 1.15;

        NObjectElementBuilder data = NElement.ofObjectBuilder();
        StringBuilder rows = new StringBuilder();
        int rfs = Math.max(8, fs - 1);
        rc.graphics().setFont(new Font("SansSerif", Font.PLAIN, rfs));
        double lineH = fs * 1.35;
        for (int i = 0; i < n; i++) {
            double f = n == 1 ? f0 : f0 + (f1 - f0) * i / (n - 1.0);
            double lengthAtF = f * lengthM / 299792458.0;
            Complex2 zi = DipoleImpedance.inputImpedance(lengthAtF, wireR);
            Complex z = new Complex(zi.re() / z0, zi.im() / z0);
            Complex g = SmithConversions.gammaFromZ(z);
            if (y > b.maxY() - lineH) {
                break;
            }
            if (i % 2 == 1) {
                rc.graphics().setPaint(ChartProps.alpha(muted, 26));
                rc.graphics().fillRect(x - 4, y - rfs, right - x + 8, lineH);
            }
            String[] vals = {
                    String.format(java.util.Locale.ROOT, "%.3f", f / 1e9),
                    String.format(java.util.Locale.ROOT, "%.1f", zi.re()),
                    String.format(java.util.Locale.ROOT, "%+.1f", zi.im()),
                    String.format(java.util.Locale.ROOT, "%.3f", g.abs()),
                    String.format(java.util.Locale.ROOT, "%.2f", SmithConversions.vswr(g))
            };
            rc.graphics().setPaint(text);
            for (int c = 0; c < vals.length; c++) {
                double w = rc.graphics().getFontMetrics().stringWidth(vals[c]);
                rc.graphics().drawString(vals[c], c == 0 ? col[c] : col[c] - w, y);
            }
            if (rows.length() > 0) {
                rows.append(';');
            }
            rows.append(String.format(java.util.Locale.ROOT, "%.6g", f)).append(':')
                    .append(ComplexLiteral.format(new Complex(zi.re(), zi.im())));
            y += lineH;
        }
        data.add("kind", NElement.of("antenna-input-impedance"));
        data.add("length", NElement.of(length));
        data.add("z0", NElement.of(z0));
        data.add("rows", NElement.of(rows.toString()));
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            dump.dump(rc, "antenna-input-impedance", data.build());
        }
    }
}
