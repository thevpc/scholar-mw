package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.LayerSupport;
import net.thevpc.ntexup.extension.rf.chart.ReactiveElementSupport;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;

import java.awt.Color;

/** Shared implementation of smith-series / smith-shunt. */
abstract class AbstractReactiveBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "from", "x", "b", "component", "value", "freq",
            "arrow", "color", "width", "dashed", "chart", "register", "label"
    };

    private final boolean shunt;

    protected AbstractReactiveBuilder(boolean shunt) {
        this.shunt = shunt;
    }

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id(shunt ? "smith-shunt" : "smith-series")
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
        double value = ReactiveElementSupport.value(rc, shunt, model.z0);
        Complex to;
        SmithCircles.Circle circle;
        String dir;
        if (shunt) {
            Complex y = SmithConversions.yFromGamma(from);
            Complex y2 = y.add(new Complex(0, value));
            to = SmithConversions.gammaFromY(y2);
            circle = SmithCircles.gCircle(y.re());
            dir = value >= 0 ? "cw" : "ccw";
        } else {
            Complex z = SmithConversions.zFromGamma(from);
            Complex z2 = z.add(new Complex(0, value));
            to = SmithConversions.gammaFromZ(z2);
            circle = SmithCircles.rCircle(z.re());
            dir = value >= 0 ? "ccw" : "cw";
        }
        if (circle.r > 0 && Math.abs(value) > 1e-12) {
            SmithChartPainter p = new SmithChartPainter(rc, model, style);
            Color color = LayerSupport.color(rc, "color", style.highlightColor);
            float width = (float) ChartProps.dbl(rc, "width", style.highlightWidth);
            boolean dashed = ChartProps.bool(rc, "dashed", false);
            boolean arrow = ChartProps.bool(rc, "arrow", true);
            p.drawArcBetween(circle.cx, circle.cy, circle.r, from, to, dir, color, width,
                    dashed, arrow, model.gammaMax);
            String label = ChartProps.string(rc, "label", null);
            if (label != null && !label.trim().isEmpty()) {
                p.drawTextAt(to, label, 4, -4, "left", LayerSupport.color(rc, "label-color", style.textColor),
                        style.labelPx);
            }
        }
        String reg = ChartProps.string(rc, "register", rc.node().name());
        if (reg != null && !reg.trim().isEmpty()) {
            model.registerPoint(reg, to);
        }
        LayerSupport.dumpLayer(rc, shunt ? "shunt" : "series", to,
                "fromRe", from.re(), "fromIm", from.im(),
                "value", value, "toRe", to.re(), "toIm", to.im(),
                "cx", circle.cx, "cy", circle.cy, "r", circle.r);
    }
}
