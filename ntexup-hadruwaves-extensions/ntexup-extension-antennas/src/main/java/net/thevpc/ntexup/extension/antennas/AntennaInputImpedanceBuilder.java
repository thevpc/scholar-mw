package net.thevpc.ntexup.extension.antennas;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.antennas.phys.Complex2;
import net.thevpc.ntexup.extension.antennas.phys.DipoleImpedance;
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
        int fs = (int) Math.max(8, net.thevpc.ntexup.extension.rf.chart.ChartProps.dbl(rc, "font-size", 11));
        double x = b.minX() + 8;
        double y = b.minY() + fs + 4;
        rc.graphics().setFont(new Font("SansSerif", Font.BOLD, fs));
        rc.graphics().setPaint(text);
        rc.graphics().drawString(title, x, y);
        y += fs * 1.5;
        rc.graphics().setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        rc.graphics().setPaint(muted);
        rc.graphics().drawString("f (GHz)", x, y);
        rc.graphics().drawString("Z_in (Ω)", x + b.widthX() * 0.22, y);
        rc.graphics().drawString("Γ", x + b.widthX() * 0.52, y);
        rc.graphics().drawString("VSWR", x + b.widthX() * 0.75, y);
        y += fs * 1.2;
        rc.graphics().setStroke(new java.awt.BasicStroke(0.8f));
        rc.graphics().drawLine(x, y - fs * 0.7, x + b.widthX() - 16, y - fs * 0.7);
        NObjectElementBuilder data = NElement.ofObjectBuilder();
        StringBuilder rows = new StringBuilder();
        rc.graphics().setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
        rc.graphics().setPaint(text);
        for (int i = 0; i < n; i++) {
            double f = n == 1 ? f0 : f0 + (f1 - f0) * i / (n - 1.0);
            double lengthAtF = f * lengthM / 299792458.0;
            Complex2 zi = DipoleImpedance.inputImpedance(lengthAtF, wireR);
            Complex z = new Complex(zi.re() / z0, zi.im() / z0);
            Complex g = SmithConversions.gammaFromZ(z);
            if (y > b.minY() + b.widthY() - fs) {
                break;
            }
            rc.graphics().drawString(String.format(java.util.Locale.ROOT, "%.4g", f / 1e9), x, y);
            rc.graphics().drawString(ComplexLiteral.format(new Complex(zi.re(), zi.im())), x + b.widthX() * 0.22, y);
            rc.graphics().drawString(ComplexLiteral.format(g), x + b.widthX() * 0.52, y);
            rc.graphics().drawString(String.format(java.util.Locale.ROOT, "%.3f",
                    SmithConversions.vswr(g)), x + b.widthX() * 0.75, y);
            if (rows.length() > 0) {
                rows.append(';');
            }
            rows.append(String.format(java.util.Locale.ROOT, "%.6g", f)).append(':')
                    .append(ComplexLiteral.format(new Complex(zi.re(), zi.im())));
            y += fs * 1.1;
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
