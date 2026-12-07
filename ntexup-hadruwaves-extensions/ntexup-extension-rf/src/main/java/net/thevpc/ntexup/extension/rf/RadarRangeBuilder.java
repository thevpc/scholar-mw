package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.math.LinkMath;
import net.thevpc.ntexup.extension.rf.plot.RectPlot;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;
import java.awt.Font;

/**
 * {@code radar-range} — radar SNR versus range and maximum range.
 *
 * <pre>
 *   radar-range(ptx:60 gtx:30 grx:30 freq:10e9 rcs:1 bw:1e6 nf:3 snr-min:13)
 * </pre>
 */
public class RadarRangeBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "ptx", "gtx", "grx", "freq", "rcs", "losses", "bandwidth", "nf",
            "snr-min", "range-start", "range-stop", "range-count", "title",
            "color", "line-width", "font-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("radar-range")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 3000, 520, 60, 2000, 240))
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
        double ptx = ChartProps.dbl(rc, "ptx", 60);
        double gtx = ChartProps.dbl(rc, "gtx", 30);
        double grx = ChartProps.dbl(rc, "grx", 30);
        double freq = ChartProps.dbl(rc, "freq", 10e9);
        double rcs = ChartProps.dbl(rc, "rcs", 1.0);
        double losses = ChartProps.dbl(rc, "losses", 3.0);
        double bw = ChartProps.dbl(rc, "bandwidth", 1e6);
        double nf = ChartProps.dbl(rc, "nf", 3.0);
        double snrMin = ChartProps.dbl(rc, "snr-min", 13.0);
        double rmax = LinkMath.radarMaxRange(ptx, gtx, grx, freq, rcs, losses, bw, nf, snrMin);
        double r0 = ChartProps.dbl(rc, "range-start", Math.max(1, rmax / 50));
        double r1 = ChartProps.dbl(rc, "range-stop", Math.max(r0 * 1.1, rmax * 1.5));
        int n = Math.max(16, ChartProps.integer(rc, "range-count", 240));
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            double r = r0 + (r1 - r0) * i / (n - 1.0);
            xs[i] = r;
            ys[i] = LinkMath.radarReceivedDbm(ptx, gtx, grx, freq, rcs, r, losses)
                    - LinkMath.noiseFloorDbm(bw, nf);
        }
        Color color = ChartProps.color(rc, "color", new Color(0x64B5F6), new Color(0x1565C0));
        new RectPlot(rc, b)
                .title(ChartProps.string(rc, "title", "Radar SNR vs range"))
                .xLabel("range (m)")
                .yLabel("SNR (dB)")
                .legend(false)
                .margins(58, 14, 26, 36)
                .add("SNR", xs, ys, color, (float) ChartProps.dbl(rc, "line-width", 1.8), false, false)
                .draw();
        rc.graphics().setFont(new Font("SansSerif", Font.PLAIN, (int) Math.max(8,
                ChartProps.dbl(rc, "font-size", 10))));
        rc.graphics().setPaint(ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238)));
        rc.graphics().drawString(String.format(java.util.Locale.ROOT,
                "R_max = %.3g m (SNR_min = %.1f dB)", rmax, snrMin), b.minX() + 58, b.maxY() - 5);
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("radar-range"));
            ob.add("rmax", NElement.of(rmax));
            ob.add("snrMin", NElement.of(snrMin));
            dump.dump(rc, "radar-range", ob.build());
        }
    }
}
