package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.LayerSupport;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.TransmissionLine;

import java.awt.Color;

/**
 * {@code smith-line-move} — move along a transmission line by {@code d}
 * wavelengths. Clockwise is toward the generator (standard Smith chart
 * convention).
 *
 * <pre>
 *   smith-line-move(from:"Z_L" d:0.152 toward:"generator" arrow:true)
 * </pre>
 */
public class SmithLineMoveBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "from", "d", "toward", "arrow", "color", "width", "dashed",
            "chart", "register", "label"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-line-move")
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
        Complex from = LayerSupport.pointOrGamma(rc, model, "from");
        if (from == null) {
            from = LayerSupport.gamma(rc, model);
        }
        if (from == null) {
            return;
        }
        double d = ChartProps.dbl(rc, "d", 0.0);
        boolean towardGenerator = !"load".equalsIgnoreCase(ChartProps.string(rc, "toward", "generator"));
        Complex to = towardGenerator
                ? TransmissionLine.rotateTowardGenerator(from, d)
                : TransmissionLine.rotateTowardLoad(from, d);

        SmithChartPainter p = new SmithChartPainter(rc, model, style);
        Color color = LayerSupport.color(rc, "color", style.highlightColor);
        float width = (float) ChartProps.dbl(rc, "width", style.highlightWidth);
        boolean dashed = ChartProps.bool(rc, "dashed", false);
        boolean arrow = ChartProps.bool(rc, "arrow", true);
        double radius = from.abs();
        if (radius > 1e-9) {
            double angle = from.arg();
            double sweep = towardGenerator ? -4.0 * Math.PI * d : 4.0 * Math.PI * d;
            p.drawArc(0, 0, radius, angle, sweep, color, width, dashed, arrow, model.gammaMax);
        }
        String label = ChartProps.string(rc, "label", null);
        if (label != null && !label.trim().isEmpty()) {
            p.drawTextAt(to, label, 4, -4, "left", LayerSupport.color(rc, "label-color", style.textColor),
                    style.labelPx);
        }
        String reg = ChartProps.string(rc, "register", rc.node().name());
        if (reg != null && !reg.trim().isEmpty()) {
            model.registerPoint(reg, to);
        }
        LayerSupport.dumpLayer(rc, "line-move", to,
                "fromRe", from.re(), "fromIm", from.im(),
                "d", d, "toward", towardGenerator ? "generator" : "load",
                "toRe", to.re(), "toIm", to.im());
    }
}
