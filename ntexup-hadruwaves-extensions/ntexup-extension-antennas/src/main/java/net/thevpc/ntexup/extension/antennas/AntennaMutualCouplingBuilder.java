package net.thevpc.ntexup.extension.antennas;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.plot.RectPlot;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;

/**
 * {@code antenna-mutual-coupling} — |S21| versus element spacing.
 *
 * <p>First-order exponential coupling model for the course slides; replace with
 * a MoM/measured sweep via the dump data when available.</p>
 *
 * <pre>
 *   antenna-mutual-coupling(d-start:0.1 d-stop:2 a0:0.7 decay:0.8)
 * </pre>
 */
public class AntennaMutualCouplingBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "d-start", "d-stop", "d-count", "freq", "a0", "decay", "title",
            "color", "line-width", "font-size", "x-label", "y-label"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("antenna-mutual-coupling")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 460, 60, 2000, 240))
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
        double d0 = ChartProps.dbl(rc, "d-start", 0.1);
        double d1 = ChartProps.dbl(rc, "d-stop", 2.0);
        int n = Math.max(16, ChartProps.integer(rc, "d-count", 200));
        double a0 = ChartProps.dbl(rc, "a0", 0.7);
        double decay = Math.max(1e-3, ChartProps.dbl(rc, "decay", 0.8));
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            double d = d0 + (d1 - d0) * i / (n - 1.0);
            xs[i] = d;
            ys[i] = 20.0 * Math.log10(Math.max(1e-9, a0 * Math.exp(-d / decay)));
        }
        Color color = ChartProps.color(rc, "color", new Color(0x64B5F6), new Color(0x8E24AA));
        new RectPlot(rc, b)
                .title(ChartProps.string(rc, "title", "Mutual coupling |S21|"))
                .xLabel(ChartProps.string(rc, "x-label", "spacing / \u03bb"))
                .yLabel(ChartProps.string(rc, "y-label", "|S21| (dB)"))
                .legend(false)
                .margins(56, 14, 26, 36)
                .add("S21", xs, ys, color, (float) ChartProps.dbl(rc, "line-width", 1.8), false, false)
                .draw();
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("antenna-mutual-coupling"));
            dump.dump(rc, "antenna-mutual-coupling", ob.build());
        }
    }
}
