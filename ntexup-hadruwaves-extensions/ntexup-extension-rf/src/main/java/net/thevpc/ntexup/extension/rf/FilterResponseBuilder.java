package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.math.FilterMath;
import net.thevpc.ntexup.extension.rf.plot.RectPlot;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;

/**
 * {@code filter-response} — Butterworth/Chebyshev insertion-loss plot.
 *
 * <pre>
 *   filter-response(type:"lowpass" response:"butterworth" order:5 f0:2e9)
 *   filter-response(type:"bandpass" response:"chebyshev" order:3 f0:2.4e9 bw:0.3e9 ripple:0.5)
 * </pre>
 */
public class FilterResponseBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "type", "response", "order", "f0", "fc", "bw", "ripple",
            "f-start", "f-stop", "f-count", "title", "color", "line-width",
            "font-size", "x-label", "y-label", "grid"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("filter-response")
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
        String type = ChartProps.string(rc, "type", "lowpass");
        String response = ChartProps.string(rc, "response", "butterworth");
        int order = Math.max(1, Math.min(12, ChartProps.integer(rc, "order", 5)));
        double f0 = ChartProps.dbl(rc, "f0", ChartProps.dbl(rc, "fc", 2e9));
        double bw = ChartProps.dbl(rc, "bw", Math.max(1e-9, f0 * 0.2));
        double ripple = ChartProps.dbl(rc, "ripple", 0.5);
        double f0Plot = ChartProps.dbl(rc, "f-start", f0 / 5.0);
        double f1Plot = ChartProps.dbl(rc, "f-stop", f0 * 5.0);
        int n = Math.max(16, ChartProps.integer(rc, "f-count", 401));
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            double f = f0Plot + (f1Plot - f0Plot) * i / (n - 1.0);
            xs[i] = f / 1e9;
            ys[i] = FilterMath.attenuationDb(type, response, order, f0, bw, ripple, f);
        }
        Color color = ChartProps.color(rc, "color", new Color(0x64B5F6), new Color(0x1565C0));
        RectPlot plot = new RectPlot(rc, b)
                .title(ChartProps.string(rc, "title", type + " " + response + " n=" + order))
                .xLabel(ChartProps.string(rc, "x-label", "frequency (GHz)"))
                .yLabel(ChartProps.string(rc, "y-label", "attenuation (dB)"))
                .legend(false)
                .margins(56, 14, 26, 36);
        plot.add("attenuation", xs, ys, color, (float) ChartProps.dbl(rc, "line-width", 1.8), false, false);
        plot.draw();

        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("filter-response"));
            ob.add("type", NElement.of(type));
            ob.add("response", NElement.of(response));
            ob.add("order", NElement.of(order));
            ob.add("f0", NElement.of(f0));
            dump.dump(rc, "filter-response", ob.build());
        }
    }
}
