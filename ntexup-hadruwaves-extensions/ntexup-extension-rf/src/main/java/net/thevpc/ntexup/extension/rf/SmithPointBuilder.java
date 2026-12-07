package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.ComplexLiteral;
import net.thevpc.ntexup.extension.rf.chart.LayerSupport;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;

import java.awt.Color;

/**
 * {@code smith-point} — one complex value with marker and label.
 *
 * <pre>
 *   smith-point(zn:"2+j1" label:"Z_L" marker:"square" color:"#c00")
 *   smith-point(z:"100+j50" label:"100+j50 Ω" label-position:"right")
 *   smith-point(gamma:"0.5-j0.2" marker:"diamond")
 * </pre>
 */
public class SmithPointBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "z", "zn", "y", "yn", "gamma", "normalized",
            "label", "label-position", "label-dx", "label-dy", "label-color", "label-size",
            "marker", "marker-size", "color", "stroke-color", "chart", "register",
            "show-value", "value-format"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-point")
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
        Complex gamma = LayerSupport.gamma(rc, model);
        if (gamma == null || !gamma.isFinite()) {
            return;
        }
        SmithChartPainter p = new SmithChartPainter(rc, model, style);
        Color color = LayerSupport.color(rc, "color", style.pointColor);
        Color stroke = LayerSupport.color(rc, "stroke-color", style.light ? Color.WHITE : Color.BLACK);
        String marker = ChartProps.string(rc, "marker", "circle");
        double size = ChartProps.dbl(rc, "marker-size", style.markerSize);
        p.drawPoint(gamma, marker, size, color, stroke);

        String label = ChartProps.string(rc, "label", null);
        if (label != null && !label.trim().isEmpty()) {
            if (ChartProps.bool(rc, "show-value", false)) {
                label = label + " " + valueLabel(rc, model, gamma);
            }
            Color labelColor = LayerSupport.color(rc, "label-color", style.textColor);
            float fs = (float) ChartProps.dbl(rc, "label-size", style.labelPx);
            double dx = ChartProps.dbl(rc, "label-dx", Double.NaN);
            double dy = ChartProps.dbl(rc, "label-dy", Double.NaN);
            String pos = ChartProps.string(rc, "label-position", "top-right");
            double ox = Double.isNaN(dx) ? offsetX(pos) * (size + 4) : dx;
            double oy = Double.isNaN(dy) ? offsetY(pos) * (size + 2) : dy;
            String align = pos.contains("left") ? "right" : pos.contains("center") ? "center" : "left";
            p.drawTextAt(gamma, label, ox, oy, align, labelColor, fs);
        }

        String reg = ChartProps.string(rc, "register", rc.node().name());
        if (reg != null && !reg.trim().isEmpty()) {
            model.registerPoint(reg, gamma);
        }
        LayerSupport.dumpLayer(rc, "point", gamma, "label", label,
                "re", gamma.re(), "im", gamma.im());
    }

    private String valueLabel(NTxRendererContext rc, SmithChartModel model, Complex gamma) {
        String fmt = ChartProps.string(rc, "value-format", "auto");
        if ("gamma".equalsIgnoreCase(fmt)) {
            return ComplexLiteral.format(gamma);
        }
        Complex z = SmithConversions.zFromGamma(gamma).mul(model.z0);
        if ("z".equalsIgnoreCase(fmt) || "auto".equalsIgnoreCase(fmt)) {
            return ComplexLiteral.format(z, "\u03a9");
        }
        return ComplexLiteral.format(SmithConversions.yFromGamma(gamma).div(model.z0), "S");
    }

    private static double offsetX(String pos) {
        if (pos.contains("left")) {
            return -1;
        }
        if (pos.contains("center")) {
            return 0;
        }
        return 1;
    }

    private static double offsetY(String pos) {
        if (pos.contains("top")) {
            return -1;
        }
        if (pos.contains("bottom")) {
            return 1;
        }
        return 0;
    }
}
