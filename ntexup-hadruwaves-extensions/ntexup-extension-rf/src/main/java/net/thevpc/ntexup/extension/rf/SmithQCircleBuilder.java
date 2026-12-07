package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.LayerSupport;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;

/**
 * {@code smith-q-circle} — constant-Q circles in the impedance plane.
 *
 * <p>Q = |x|/r = 2|Im Γ| / (1-|Γ|²); the locus is the pair of circles
 * {@code u² + (v ± 1/Q)² = 1 + 1/Q²}.</p>
 *
 * <pre>
 *   smith-q-circle(qs:"1,2,3,5")
 * </pre>
 */
public class SmithQCircleBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "q", "qs", "chart", "color", "width", "dashed", "label",
            "label-color", "label-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-q-circle")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .renderComponent(this::render);
    }

    private void render(NTxRendererContext rc) {
        NTxBounds2D b = rc.selfBounds2D();
        if (b.widthX() <= 1 || b.widthY() <= 1) {
            return;
        }
        SmithChartModel model = LayerSupport.chartModel(rc);
        SmithStyle style = SmithStyle.of(rc);
        SmithChartPainter p = new SmithChartPainter(rc, model, style);
        double[] qs = ChartProps.doubles(rc, "qs");
        if (qs == null || qs.length == 0) {
            double q = ChartProps.dbl(rc, "q", 2.0);
            qs = new double[]{q};
        }
        Color color = LayerSupport.color(rc, "color", style.mutedColor);
        float lw = (float) ChartProps.dbl(rc, "width", style.gridWidth * 1.2);
        boolean dashed = ChartProps.bool(rc, "dashed", true);
        for (double q : qs) {
            if (q <= 0) {
                continue;
            }
            double r = Math.sqrt(1.0 + 1.0 / (q * q));
            p.drawCircleClipped(0, 1.0 / q, r, color, lw, dashed, model.gammaMax);
            p.drawCircleClipped(0, -1.0 / q, r, color, lw, dashed, model.gammaMax);
            if (ChartProps.bool(rc, "label", true)) {
                p.drawTextAbsolute(p.transform().localX(0), p.transform().localY(1.0 / q + r),
                        "Q=" + fmt(q), "center", 0, -2,
                        LayerSupport.color(rc, "label-color", style.textColor),
                        (float) ChartProps.dbl(rc, "label-size", style.labelPx * 0.85f));
            }
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("smith-q-circle"));
            ob.add("count", NElement.of(qs.length));
            dump.dump(rc, "smith-q-circle", ob.build());
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.3g", v);
    }
}
