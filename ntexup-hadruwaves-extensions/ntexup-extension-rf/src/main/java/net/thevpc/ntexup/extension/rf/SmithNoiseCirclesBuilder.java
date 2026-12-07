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
 * {@code smith-noise-circles} — constant noise-figure circles for the source.
 *
 * <pre>
 *   smith-noise-circles(fmin:1.2 rn:0.1 gamma-opt:"0.3+j0.1" nf:"1.5,2.0,2.5")
 * </pre>
 */
public class SmithNoiseCirclesBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "fmin", "rn", "gamma-opt", "nf", "noise", "chart", "color", "width",
            "dashed", "label", "label-color", "label-size"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-noise-circles")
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
        double fminDb = ChartProps.dbl(rc, "fmin", 1.0);
        double rn = ChartProps.dbl(rc, "rn", 0.1);
        Complex gopt = ChartProps.complex(rc, "gamma-opt");
        if (gopt == null) {
            gopt = Complex.ZERO;
        }
        double[] nfs = parseValues(rc, fminDb);
        Color color = LayerSupport.color(rc, "color", style.curveColor);
        float lw = (float) ChartProps.dbl(rc, "width", style.gridWidth * 1.5);
        boolean dashed = ChartProps.bool(rc, "dashed", true);
        for (double nfDb : nfs) {
            double nf = Math.pow(10.0, nfDb / 10.0);
            AmplifierMath.Circle c = AmplifierMath.noiseCircle(Math.pow(10.0, fminDb / 10.0), rn, gopt, nf);
            p.drawCircleClipped(c.cx, c.cy, c.r, color, lw, dashed, model.gammaMax);
            if (ChartProps.bool(rc, "label", true)) {
                p.drawTextAbsolute(p.transform().localX(c.cx), p.transform().localY(c.cy),
                        String.format(java.util.Locale.ROOT, "NF=%.2f dB", nfDb),
                        "center", 0, 0, LayerSupport.color(rc, "label-color", style.textColor),
                        (float) ChartProps.dbl(rc, "label-size", style.labelPx * 0.9f));
            }
        }
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("smith-noise-circles"));
            ob.add("fminDb", NElement.of(fminDb));
            ob.add("count", NElement.of(nfs.length));
            dump.dump(rc, "smith-noise-circles", ob.build());
        }
    }

    private double[] parseValues(NTxRendererContext rc, double fminDb) {
        double nf = ChartProps.dbl(rc, "nf", Double.NaN);
        if (!Double.isNaN(nf)) {
            return new double[]{nf};
        }
        double[] nfs = ChartProps.doubles(rc, "noise");
        if (nfs != null && nfs.length > 0) {
            return nfs;
        }
        return new double[]{fminDb + 0.5, fminDb + 1.0, fminDb + 2.0};
    }
}
