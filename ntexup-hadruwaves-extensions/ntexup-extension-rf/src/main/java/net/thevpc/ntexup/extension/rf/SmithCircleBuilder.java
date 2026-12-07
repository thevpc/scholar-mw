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
import net.thevpc.ntexup.extension.rf.math.SmithConversions;

import java.awt.Color;

/**
 * {@code smith-circle} — a generic circle/arc in the Γ plane.
 *
 * <pre>
 *   smith-circle(kind:"vswr" value:2.5 dashed:true)
 *   smith-circle(kind:"r" value:1 highlight:true)
 *   smith-circle(kind:"custom" center:(0,0) radius:0.5)
 * </pre>
 */
public class SmithCircleBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "kind", "value", "center", "radius", "chart",
            "color", "stroke-color", "width", "dashed", "highlight",
            "label", "label-color", "label-size", "clip"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-circle")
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
        String kind = ChartProps.string(rc, "kind", "vswr");
        Double value = ChartProps.has(rc, "value") ? ChartProps.dbl(rc, "value", Double.NaN) : null;
        if (value != null && Double.isNaN(value)) {
            value = null;
        }
        SmithCircles.Circle circle;
        if ("custom".equalsIgnoreCase(kind)) {
            Complex center = ChartProps.complex(rc, "center");
            double radius = ChartProps.dbl(rc, "radius", 0.5);
            if (center == null) {
                return;
            }
            circle = new SmithCircles.Circle(center.re(), center.im(), radius);
        } else {
            if (value == null) {
                if ("vswr".equalsIgnoreCase(kind)) {
                    value = 2.0;
                } else if ("r".equalsIgnoreCase(kind) || "g".equalsIgnoreCase(kind)) {
                    value = 1.0;
                } else if ("x".equalsIgnoreCase(kind) || "b".equalsIgnoreCase(kind)) {
                    value = 1.0;
                } else {
                    value = 1.0;
                }
            }
            if ("x".equalsIgnoreCase(kind) && Math.abs(value) < 1e-12) {
                p.drawLine(new Complex(-model.gammaMax, 0), new Complex(model.gammaMax, 0),
                        color(rc, style), width(rc, style), ChartProps.bool(rc, "dashed", false));
                return;
            }
            if ("b".equalsIgnoreCase(kind) && Math.abs(value) < 1e-12) {
                p.drawLine(new Complex(-model.gammaMax, 0), new Complex(model.gammaMax, 0),
                        color(rc, style), width(rc, style), ChartProps.bool(rc, "dashed", false));
                return;
            }
            circle = SmithCircles.throughPoint(kind, value);
        }
        boolean highlight = ChartProps.bool(rc, "highlight", false);
        Color color = highlight ? style.highlightColor : color(rc, style);
        float w = highlight ? style.highlightWidth : width(rc, style);
        boolean dashed = ChartProps.bool(rc, "dashed", false);
        double clip = ChartProps.has(rc, "clip")
                ? Math.max(0.01, ChartProps.dbl(rc, "clip", model.gammaMax)) : model.gammaMax;
        p.drawCircleClipped(circle.cx, circle.cy, circle.r, color, w, dashed, clip);

        if (highlight) {
            // a soft halo is deliberately not used (no Java2D clip/alpha stack):
            // the thicker highlight stroke is the visual cue.
        }
        LayerSupport.dumpLayer(rc, "circle", null,
                "circleKind", kind, "value", value,
                "cx", circle.cx, "cy", circle.cy, "r", circle.r,
                "highlight", highlight);
    }

    private Color color(NTxRendererContext rc, SmithStyle style) {
        return LayerSupport.color(rc, "color", style.rColor);
    }

    private float width(NTxRendererContext rc, SmithStyle style) {
        return (float) ChartProps.dbl(rc, "width", style.gridWidth * 1.3);
    }
}
