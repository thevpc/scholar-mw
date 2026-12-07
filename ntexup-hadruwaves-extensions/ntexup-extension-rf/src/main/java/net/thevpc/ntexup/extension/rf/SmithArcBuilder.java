package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.LayerSupport;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.math.Complex;

import java.awt.Color;

/**
 * {@code smith-arc} — an arc between two Γ points, on a named circle.
 *
 * <pre>
 *   smith-arc(from:"P1" to:"P2" on:"vswr" direction:"cw" arrow:true)
 *   smith-arc(from:"P1" to:"P2" on:"g" color:"#f80")
 *   smith-arc(from:(0,0) to:(0.5,0) on:"custom" center:(0,0) radius:0.5)
 * </pre>
 */
public class SmithArcBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "from", "to", "on", "value", "center", "radius", "direction",
            "arrow", "color", "width", "dashed", "chart", "register", "clip"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-arc")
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
        Complex to = LayerSupport.pointOrGamma(rc, model, "to");
        if (from == null || to == null) {
            return;
        }
        String on = ChartProps.string(rc, "on", "gamma");
        Double value = ChartProps.has(rc, "value") ? ChartProps.dbl(rc, "value", Double.NaN) : null;
        if (value != null && Double.isNaN(value)) {
            value = null;
        }
        SmithCircles.Circle circle;
        if ("custom".equalsIgnoreCase(on)) {
            Complex center = ChartProps.complex(rc, "center");
            if (center == null) {
                center = new Complex(0, 0);
            }
            circle = new SmithCircles.Circle(center.re(), center.im(),
                    ChartProps.dbl(rc, "radius", 0.5));
        } else {
            circle = LayerSupport.circleThrough(model, from, on, value);
        }
        if (!(circle.r > 0)) {
            return;
        }
        SmithChartPainter p = new SmithChartPainter(rc, model, style);
        Color color = LayerSupport.color(rc, "color", style.highlightColor);
        float width = (float) ChartProps.dbl(rc, "width", style.highlightWidth);
        boolean dashed = ChartProps.bool(rc, "dashed", false);
        boolean arrow = ChartProps.bool(rc, "arrow", true);
        String dir = ChartProps.string(rc, "direction", "short");
        double clip = ChartProps.has(rc, "clip")
                ? Math.max(0.01, ChartProps.dbl(rc, "clip", model.gammaMax)) : model.gammaMax;
        p.drawArcBetween(circle.cx, circle.cy, circle.r, from, to, dir, color, width,
                dashed, arrow, clip);

        String reg = ChartProps.string(rc, "register", rc.node().name());
        if (reg != null && !reg.trim().isEmpty()) {
            model.registerPoint(reg, to);
        }
        LayerSupport.dumpLayer(rc, "arc", to,
                "fromRe", from.re(), "fromIm", from.im(),
                "toRe", to.re(), "toIm", to.im(),
                "circleKind", on, "cx", circle.cx, "cy", circle.cy, "r", circle.r,
                "direction", dir);
    }
}
