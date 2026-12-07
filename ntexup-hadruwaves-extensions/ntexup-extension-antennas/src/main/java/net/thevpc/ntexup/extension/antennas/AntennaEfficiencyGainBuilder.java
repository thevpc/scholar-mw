package net.thevpc.ntexup.extension.antennas;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.antennas.phys.AntennaEfficiencyMath;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.plot.RectPlot;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;

/**
 * {@code antenna-efficiency-gain} — dipole efficiency / realized gain vs length.
 *
 * <pre>
 *   antenna-efficiency-gain(length-start:0.2 length-stop:1.2 loss-resistance:2 mode:"gain")
 * </pre>
 */
public class AntennaEfficiencyGainBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "length-start", "length-stop", "length-count", "loss-resistance",
            "mode", "title", "color", "line-width", "font-size", "x-label", "y-label",
            "theme", "text-color", "muted-color"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("antenna-efficiency-gain")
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
        double l0 = ChartProps.dbl(rc, "length-start", 0.2);
        double l1 = ChartProps.dbl(rc, "length-stop", 1.2);
        int n = Math.max(16, ChartProps.integer(rc, "length-count", 200));
        double loss = ChartProps.dbl(rc, "loss-resistance", 2.0);
        String mode = ChartProps.string(rc, "mode", "gain").toLowerCase(java.util.Locale.ROOT);
        boolean eff = mode.contains("eff");
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            double len = l0 + (l1 - l0) * i / (n - 1.0);
            xs[i] = len;
            ys[i] = eff
                    ? 100.0 * AntennaEfficiencyMath.efficiency(len, loss)
                    : AntennaEfficiencyMath.gainDb(len, loss);
        }
        Color color = ChartProps.color(rc, "color", new Color(0x64B5F6), new Color(0x1565C0));
        new RectPlot(rc, b)
                .title(ChartProps.string(rc, "title", eff ? "Radiation efficiency" : "Realized gain"))
                .xLabel(ChartProps.string(rc, "x-label", "length / \u03bb"))
                .yLabel(ChartProps.string(rc, "y-label", eff ? "efficiency (%)" : "gain (dBi)"))
                .legend(false)
                .margins(56, 14, 26, 36)
                .add(eff ? "efficiency" : "gain", xs, ys, color,
                        (float) ChartProps.dbl(rc, "line-width", 1.8), false, false)
                .draw();
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("antenna-efficiency-gain"));
            ob.add("mode", NElement.of(eff ? "efficiency" : "gain"));
            dump.dump(rc, "antenna-efficiency-gain", ob.build());
        }
    }
}
