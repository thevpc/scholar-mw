package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;
import net.thevpc.ntexup.extension.rf.plot.RectPlot;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;

/**
 * {@code tdr} — time-domain reflectometry step/impulse trace.
 *
 * <pre>
 *   tdr(zl:"open" length:0.3 rise-time:0.1 mode:"step")
 * </pre>
 */
public class TdrBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "zl", "znl", "z0", "length", "velocity", "t-max", "t-count", "rise-time",
            "mode", "title", "color", "line-width", "font-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("tdr")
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
        double z0 = Math.max(1, ChartProps.dbl(rc, "z0", 50.0));
        Complex g = loadGamma(rc, z0);
        double length = Math.max(1e-4, ChartProps.dbl(rc, "length", 0.3));
        double v = Math.max(1e7, ChartProps.dbl(rc, "velocity", 2e8));
        double td = 2.0 * length / v * 1e9; // ns
        double tMax = ChartProps.dbl(rc, "t-max", Math.max(4 * td, 1.0));
        int n = Math.max(32, ChartProps.integer(rc, "t-count", 400));
        double rise = Math.max(1e-3, ChartProps.dbl(rc, "rise-time", Math.max(0.02 * td, 0.03)));
        boolean impulse = "impulse".equalsIgnoreCase(ChartProps.string(rc, "mode", "step"));
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            double t = tMax * i / (n - 1.0);
            xs[i] = t;
            if (impulse) {
                ys[i] = g.abs() * Math.exp(-Math.pow((t - td) / rise, 2));
            } else {
                ys[i] = 1.0 + g.re() * 0.5 * (1.0 + Math.tanh((t - td) / rise));
            }
        }
        Color color = ChartProps.color(rc, "color", new Color(0x64B5F6), new Color(0x1565C0));
        new RectPlot(rc, b)
                .title(ChartProps.string(rc, "title", "TDR " + (impulse ? "impulse" : "step")))
                .xLabel("time (ns)")
                .yLabel(impulse ? "|reflection|" : "normalized voltage")
                .legend(false)
                .margins(58, 14, 26, 36)
                .add("trace", xs, ys, color, (float) ChartProps.dbl(rc, "line-width", 1.8), false, false)
                .draw();
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("tdr"));
            ob.add("delayNs", NElement.of(td));
            ob.add("gammaRe", NElement.of(g.re()));
            dump.dump(rc, "tdr", ob.build());
        }
    }

    private Complex loadGamma(NTxRendererContext rc, double z0) {
        String s = ChartProps.string(rc, "zl", null);
        if (s != null) {
            if ("open".equalsIgnoreCase(s)) {
                return Complex.ONE;
            }
            if ("short".equalsIgnoreCase(s)) {
                return new Complex(-1, 0);
            }
            Complex z = net.thevpc.ntexup.extension.rf.chart.ComplexLiteral.parse(s);
            if (z != null) {
                return SmithConversions.gammaFromZ(z.div(z0));
            }
        }
        Complex z = ChartProps.complex(rc, "znl");
        return z == null ? new Complex(0.2, 0) : SmithConversions.gammaFromZ(z);
    }
}
