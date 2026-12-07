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
import net.thevpc.ntexup.extension.rf.math.AmplifierMath;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;

/**
 * {@code smith-gain-circles} — constant operating-gain circles (unilateral).
 *
 * <pre>
 *   smith-gain-circles(s11:"0.2" s21:"2" s22:"0.3" gains:"10,8,6" kind:"both")
 * </pre>
 */
public class SmithGainCirclesBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "s11", "s21", "s22", "s12", "gain", "gains", "kind", "chart",
            "color", "source-color", "load-color", "width", "dashed",
            "label", "label-color", "label-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-gain-circles")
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
        Complex s21 = ChartProps.complex(rc, "s21");
        Complex s22 = ChartProps.complex(rc, "s22");
        if (s11 == null || s21 == null || s22 == null) {
            return;
        }
        double maxDb = AmplifierMath.maxUnilateralGainDb(s11, s21, s22);
        double[] gains = parseGains(rc, maxDb);
        String kind = ChartProps.string(rc, "kind", "both").toLowerCase(java.util.Locale.ROOT);
        boolean source = kind.contains("source") || kind.contains("both");
        boolean load = kind.contains("load") || kind.contains("both");
        Color sourceColor = LayerSupport.color(rc, "source-color", style.auxiliaryColor);
        Color loadColor = LayerSupport.color(rc, "load-color", style.highlightColor);
        Color oneColor = LayerSupport.color(rc, "color", style.accentColor);
        float lw = (float) ChartProps.dbl(rc, "width", style.gridWidth * 1.5);
        boolean dashed = ChartProps.bool(rc, "dashed", true);
        int n = gains.length;
        for (int i = 0; i < n; i++) {
            double g = gains[i];
            if (source) {
                AmplifierMath.Circle c = AmplifierMath.gainCircle(s11, s21, s22, g, false);
                p.drawCircleClipped(c.cx, c.cy, c.r, source && load ? sourceColor : oneColor, lw, dashed, model.gammaMax);
                label(rc, p, c, "S " + fmt(g), style);
            }
            if (load) {
                AmplifierMath.Circle c = AmplifierMath.gainCircle(s11, s21, s22, g, true);
                p.drawCircleClipped(c.cx, c.cy, c.r, source && load ? loadColor : oneColor, lw, dashed, model.gammaMax);
                label(rc, p, c, "L " + fmt(g), style);
            }
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("smith-gain-circles"));
            ob.add("maxGainDb", NElement.of(maxDb));
            ob.add("count", NElement.of(gains.length));
            dump.dump(rc, "smith-gain-circles", ob.build());
        }
    }

    private double[] parseGains(NTxRendererContext rc, double maxDb) {
        double g = ChartProps.dbl(rc, "gain", Double.NaN);
        if (!Double.isNaN(g)) {
            return new double[]{g};
        }
        double[] gs = ChartProps.doubles(rc, "gains");
        if (gs != null && gs.length > 0) {
            return gs;
        }
        if (Double.isInfinite(maxDb)) {
            return new double[]{10, 6, 3};
        }
        return new double[]{maxDb - 1, maxDb - 2, maxDb - 3};
    }

    private void label(NTxRendererContext rc, SmithChartPainter p, AmplifierMath.Circle c,
                       String text, SmithStyle style) {
        if (!ChartProps.bool(rc, "label", true)) {
            return;
        }
        p.drawTextAbsolute(p.transform().localX(c.cx), p.transform().localY(c.cy), text,
                "center", 0, 0, LayerSupport.color(rc, "label-color", style.textColor),
                (float) ChartProps.dbl(rc, "label-size", style.labelPx * 0.9f));
    }

    private String fmt(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f dB", v);
    }
}
