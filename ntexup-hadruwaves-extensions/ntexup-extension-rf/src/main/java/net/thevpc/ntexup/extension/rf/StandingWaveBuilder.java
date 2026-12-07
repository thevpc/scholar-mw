package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;
import net.thevpc.ntexup.extension.rf.math.TransmissionLine;
import net.thevpc.ntexup.extension.rf.plot.RectPlot;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;

/**
 * {@code standing-wave} — |V(d)| and |I(d)| along a terminated line.
 *
 * <pre>
 *   standing-wave(zL:"100+j50" d:0.5 mode:"both")
 *   standing-wave(znL:"2" scale:"db" title:"Voltage standing wave")
 * </pre>
 */
public class StandingWaveBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "z-l", "zn-l", "y-l", "yn-l", "z0", "d", "d-count", "mode", "scale",
            "show-vswr", "title", "voltage-color", "current-color", "line-width",
            "font-size", "chart"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("standing-wave")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(80, 2000, 420, 60, 2000, 220))
                .renderComponent(this::render);
    }

    private void render(NTxRendererContext rc) {
        NTxBounds2D b = rc.selfBounds2D();
        if (b.widthX() <= 40 || b.widthY() <= 30) {
            return;
        }
        rc.withinClip(b, rc2 -> renderBody(rc2, b));
    }

    private void renderBody(NTxRendererContext rc, NTxBounds2D b) {
        double z0 = Math.max(1, ChartProps.dbl(rc, "z0", 50.0));
        Complex zL = loadZ(rc, z0);
        Complex gL = SmithConversions.gammaFromZ(zL);
        double dMax = Math.max(1e-4, ChartProps.dbl(rc, "d", 0.5));
        int n = Math.max(8, ChartProps.integer(rc, "d-count", 241));
        String mode = ChartProps.string(rc, "mode", "both").toLowerCase(java.util.Locale.ROOT);
        boolean db = "db".equalsIgnoreCase(ChartProps.string(rc, "scale", "linear"));
        double[] xs = new double[n + 1];
        double[] v = new double[n + 1];
        double[] cur = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double d = dMax * i / (double) n;
            xs[i] = d;
            Complex g = TransmissionLine.rotateTowardGenerator(gL, d);
            double vv = Complex.ONE.add(g).abs();
            double ii = Complex.ONE.sub(g).abs();
            v[i] = db ? 20.0 * Math.log10(Math.max(1e-9, vv)) : vv;
            cur[i] = db ? 20.0 * Math.log10(Math.max(1e-9, ii)) : ii;
        }
        RectPlot plot = new RectPlot(rc, b)
                .title(ChartProps.string(rc, "title", "Standing wave"))
                .xLabel("d / \u03bb")
                .yLabel(db ? "dB" : "normalized")
                .margins(52, 14, 30, 54);
        Color vc = ChartProps.color(rc, "voltage-color", new Color(0xFFD700), new Color(0x1565C0));
        Color ic = ChartProps.color(rc, "current-color", new Color(0x64B5F6), new Color(0xD32F2F));
        float lw = (float) ChartProps.dbl(rc, "line-width", 1.8);
        if (mode.contains("both") || mode.contains("voltage") || mode.contains("v")) {
            plot.add("|V|", xs, v, vc, lw, false, false);
        }
        if (mode.contains("both") || mode.contains("current") || mode.contains("i")) {
            plot.add("|I|", xs, cur, ic, lw, false, false);
        }
        plot.draw();

        double ga = gL.abs();
        double vswr = SmithConversions.vswr(ga);
        if (ChartProps.bool(rc, "show-vswr", true)) {
            String s = "VSWR = " + RectPlot.fmt(vswr) + "   |\u0393| = " + RectPlot.fmt(ga)
                    + "   return loss = " + RectPlot.fmt(SmithConversions.returnLossDb(ga)) + " dB";
            int sfs = (int) Math.max(9, Math.min(14, ChartProps.fontSize(rc, 10)));
            java.awt.Font font;
            do {
                font = new java.awt.Font(ChartProps.string(rc, "font-family", "SansSerif"),
                        java.awt.Font.PLAIN, sfs);
                rc.graphics().setFont(font);
                if (rc.graphics().getFontMetrics().stringWidth(s) <= b.widthX() - 60) {
                    break;
                }
                sfs--;
            } while (sfs > 8);
            rc.graphics().setFont(font);
            rc.graphics().setPaint(ChartProps.color(rc, "text-color", Color.WHITE, new Color(0x263238)));
            rc.graphics().drawString(s, b.minX() + 52, b.maxY() - 8);
        }

        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("standing-wave"));
            ob.add("zL", NElement.ofArrayBuilder().add(NElement.of(zL.re()))
                    .add(NElement.of(zL.im())).build());
            ob.add("vswr", NElement.of(vswr));
            ob.add("dMax", NElement.of(dMax));
            dump.dump(rc, "standing-wave", ob.build());
        }
    }

    private Complex loadZ(NTxRendererContext rc, double z0) {
        Complex z = ChartProps.complex(rc, "z-l");
        if (z != null) {
            return z.div(z0);
        }
        Complex zn = ChartProps.complex(rc, "zn-l");
        if (zn != null) {
            return zn;
        }
        Complex y = ChartProps.complex(rc, "y-l");
        if (y != null) {
            return y.mul(z0).inv();
        }
        Complex yn = ChartProps.complex(rc, "yn-l");
        if (yn != null) {
            return yn.inv();
        }
        return Complex.ONE;
    }
}
