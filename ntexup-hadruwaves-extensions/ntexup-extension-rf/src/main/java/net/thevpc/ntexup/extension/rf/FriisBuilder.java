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

/**
 * {@code friis} — received power versus distance.
 *
 * <pre>
 *   friis(ptx:20 gtx:6 grx:2 freq:2.4e9 distance-start:1 distance-stop:1000)
 * </pre>
 */
public class FriisBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "ptx", "gtx", "grx", "freq", "losses", "distance-start", "distance-stop",
            "distance-count", "title", "color", "line-width", "font-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("friis")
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
        double ptx = ChartProps.dbl(rc, "ptx", 20);
        double gtx = ChartProps.dbl(rc, "gtx", 6);
        double grx = ChartProps.dbl(rc, "grx", 2);
        double freq = ChartProps.dbl(rc, "freq", 2.4e9);
        double losses = ChartProps.dbl(rc, "losses", 3);
        double d0 = Math.max(1e-3, ChartProps.dbl(rc, "distance-start", 1));
        double d1 = Math.max(d0 * 1.01, ChartProps.dbl(rc, "distance-stop", 1000));
        int n = Math.max(16, ChartProps.integer(rc, "distance-count", 200));
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            double d = d0 + (d1 - d0) * i / (n - 1.0);
            xs[i] = d;
            ys[i] = LinkMath.receivedPowerDbm(ptxDbi(ptx), gtx, grx, freq, d, losses);
        }
        Color color = ChartProps.color(rc, "color", new Color(0x64B5F6), new Color(0x1565C0));
        new RectPlot(rc, b)
                .title(ChartProps.string(rc, "title", "Received power vs distance"))
                .xLabel("distance (m)")
                .yLabel("P_rx (dBm)")
                .legend(false)
                .margins(58, 14, 26, 36)
                .add("P_rx", xs, ys, color, (float) ChartProps.dbl(rc, "line-width", 1.8), false, false)
                .draw();
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("friis"));
            ob.add("freq", NElement.of(freq));
            dump.dump(rc, "friis", ob.build());
        }
    }

    private double ptxDbi(double ptxDbm) {
        return ptxDbm;
    }
}
