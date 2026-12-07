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
import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.math.AmplifierMath;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;

/**
 * {@code smith-stability-circles} — source/load stability circles from S-params.
 *
 * <pre>
 *   smith-stability-circles(s11:"0.4+j0.1" s12:"0.05" s21:"2.5" s22:"0.3-j0.2" kind:"both")
 * </pre>
 */
public class SmithStabilityCirclesBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "s11", "s12", "s21", "s22", "kind", "chart", "color", "width",
            "dashed", "label", "label-color", "label-size", "source-color", "load-color"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-stability-circles")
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
        Complex s11 = ChartProps.complex(rc, "s11");
        Complex s12 = ChartProps.complex(rc, "s12");
        Complex s21 = ChartProps.complex(rc, "s21");
        Complex s22 = ChartProps.complex(rc, "s22");
        if (s11 == null || s12 == null || s21 == null || s22 == null) {
            return;
        }
        String kind = ChartProps.string(rc, "kind", "both").toLowerCase(java.util.Locale.ROOT);
        boolean source = kind.contains("source") || kind.contains("both");
        boolean load = kind.contains("load") || kind.contains("both");
        Color sourceColor = LayerSupport.color(rc, "source-color", style.auxiliaryColor);
        Color loadColor = LayerSupport.color(rc, "load-color", style.highlightColor);
        Color oneColor = LayerSupport.color(rc, "color", style.auxiliaryColor);
        float lw = (float) ChartProps.dbl(rc, "width", style.gridWidth * 1.6);
        boolean dashed = ChartProps.bool(rc, "dashed", true);
        if (source) {
            AmplifierMath.Circle c = AmplifierMath.sourceStabilityCircle(s11, s12, s21, s22);
            p.drawCircleClipped(c.cx, c.cy, c.r, source ? (kind.contains("both") ? sourceColor : oneColor) : oneColor,
                    lw, dashed, model.gammaMax);
            label(rc, p, c, "S", style);
        }
        if (load) {
            AmplifierMath.Circle c = AmplifierMath.loadStabilityCircle(s11, s12, s21, s22);
            p.drawCircleClipped(c.cx, c.cy, c.r, load ? (kind.contains("both") ? loadColor : oneColor) : oneColor,
                    lw, dashed, model.gammaMax);
            label(rc, p, c, "L", style);
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("smith-stability-circles"));
            ob.add("k", NElement.of(AmplifierMath.k(s11, s12, s21, s22)));
            ob.add("mu", NElement.of(AmplifierMath.mu(s11, s12, s21, s22)));
            dump.dump(rc, "smith-stability-circles", ob.build());
        }
    }

    private void label(NTxRendererContext rc, SmithChartPainter p, AmplifierMath.Circle c,
                       String name, SmithStyle style) {
        String label = ChartProps.string(rc, "label", null);
        if (label == null) {
            label = name;
        } else if (!label.isEmpty()) {
            label = label + " " + name;
        }
        if (label.isEmpty()) {
            return;
        }
        p.drawTextAbsolute(p.transform().localX(c.cx), p.transform().localY(c.cy), label,
                "center", 0, 0, LayerSupport.color(rc, "label-color", style.textColor),
                (float) ChartProps.dbl(rc, "label-size", style.labelPx));
    }
}
