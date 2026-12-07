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
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;

/**
 * {@code smith-load-pull} — simplified load-pull power/PAE contours.
 *
 * <pre>
 *   smith-load-pull(center:"0.3+j0.1" values:"1,2,3" kind:"power")
 * </pre>
 */
public class SmithLoadPullBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "center", "values", "max-radius", "kind", "chart", "color",
            "width", "dashed", "label", "label-color", "label-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-load-pull")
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
        Complex center = ChartProps.complex(rc, "center");
        if (center == null) {
            center = new Complex(0.25, 0.1);
        }
        double[] values = ChartProps.doubles(rc, "values");
        if (values == null || values.length == 0) {
            values = new double[]{1, 2, 3};
        }
        double maxR = ChartProps.dbl(rc, "max-radius", 0.35);
        Color color = LayerSupport.color(rc, "color", style.highlightColor);
        float lw = (float) ChartProps.dbl(rc, "width", style.gridWidth * 1.8);
        boolean dashed = ChartProps.bool(rc, "dashed", true);
        double max = 0;
        for (double v : values) {
            max = Math.max(max, v);
        }
        String kind = ChartProps.string(rc, "kind", "power");
        for (int i = 0; i < values.length; i++) {
            double r = maxR * (i + 1) / values.length;
            p.drawCircleClipped(center.re(), center.im(), r, color, lw, dashed, model.gammaMax);
        }
        // compact legend in the free bottom-left corner (inside the component bounds)
        if (ChartProps.bool(rc, "label", true)) {
            float lfs = (float) ChartProps.dbl(rc, "label-size", style.labelPx * 0.9f);
            Color lc = LayerSupport.color(rc, "label-color", style.textColor);
            for (int i = 0; i < values.length; i++) {
                String text = ("pae".equalsIgnoreCase(kind) ? "PAE " : "P ") + fmt(values[i]) + " dB";
                p.drawTextAbsolute(b.minX() + 12,
                        b.maxY() - 12 - (values.length - 1 - i) * lfs * 1.4,
                        text, "left", 0, 0, lc, lfs);
            }
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("smith-load-pull"));
            ob.add("count", NElement.of(values.length));
            dump.dump(rc, "smith-load-pull", ob.build());
        }
    }

    private static String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.3g", v);
    }
}
