package net.thevpc.ntexup.extension.antennas;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.antennas.phys.Complex2;
import net.thevpc.ntexup.extension.antennas.phys.DipoleImpedance;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.ComplexLiteral;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.MatchingSolvers;
import net.thevpc.ntexup.extension.rf.math.SingleStubSolution;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;
import net.thevpc.ntexup.extension.rf.math.StubMath;
import net.thevpc.ntexup.extension.rf.math.TransmissionLine;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code antenna-smith} — dipole input impedance on a Smith chart, with an
 * optional single-stub match at a design length.
 *
 * <p>This is the antennas-side glue: the chart, math and layers live in
 * {@code ntexup-extension-rf}; this component only feeds the dipole model into
 * them. Properties:</p>
 *
 * <pre>
 *   antenna-smith(length:0.5 freq:1e9 show-match:true stub:"short" solution:1)
 *   antenna-smith(length-start:0.3 length-stop:1.2 length-count:41 design-length:0.5)
 * </pre>
 */
public class AntennaSmithBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "length", "preset", "length-start", "length-stop", "length-count",
            "design-length", "freq", "z0", "wire-radius",
            "show-match", "stub", "solution", "title", "subtitle",
            "mode", "grid", "extent", "gamma-max", "labels", "label-max",
            "show-real-axis", "show-vswr-scale", "outer-scales", "show-wtg", "show-wtl",
            "show-angle", "scale-step", "scale-label-step", "chart-padding", "scale-margin",
            "r-values", "x-values", "g-values", "b-values",
            "theme", "bg", "outer-color", "r-color", "x-color", "g-color", "b-color",
            "label-color", "scale-color", "axis-color", "text-color", "point-color",
            "curve-color", "highlight-color", "accent-color", "muted-color",
            "auxiliary-color", "forbidden-color", "outer-width", "grid-width",
            "highlight-width", "curve-width", "font-size", "label-size", "scale-size",
            "marker-size", "dash-length", "font-family"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("antenna-smith")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .renderComponent(this::render);
    }

    private void render(NTxRendererContext rc) {
        NTxBounds2D b = rc.selfBounds2D();
        if (b.widthX() <= 40 || b.widthY() <= 40) {
            return;
        }
        rc.withinClip(b, rc2 -> renderBody(rc2, b));
    }

    private void renderBody(NTxRendererContext rc, NTxBounds2D b) {
        double z0 = Math.max(1, ChartProps.dbl(rc, "z0", 50.0));
        double wireR = ChartProps.dbl(rc, "wire-radius", 0.002);
        String title = ChartProps.string(rc, "title", "Dipole input impedance");
        String subtitle = ChartProps.string(rc, "subtitle", null);
        double titleH = title == null || title.trim().isEmpty() ? 0 : 22;
        double footH = 54;
        NTxBounds2D chartArea = NTxBounds2D.ofWidth(
                b.minX() + 6, b.minY() + titleH + 4,
                Math.max(20, b.widthX() - 12), Math.max(20, b.widthY() - titleH - footH - 8));
        SmithChartModel model = SmithChartModel.create(rc, chartArea).withoutTitle();
        SmithStyle style = SmithStyle.of(rc);
        SmithChartPainter p = new SmithChartPainter(rc, model, style);
        p.drawBackground();
        p.drawGrid();
        p.drawOuterScales();
        p.drawVswrScale();

        double design = designLength(rc);
        double ls = ChartProps.dbl(rc, "length-start", Double.NaN);
        double le = ChartProps.dbl(rc, "length-stop", Double.NaN);
        int n = Math.max(2, ChartProps.integer(rc, "length-count", 41));
        List<Complex> gammas = new ArrayList<>();
        List<Double> lengths = new ArrayList<>();
        if (!Double.isNaN(ls) && !Double.isNaN(le) && Math.abs(le - ls) > 1e-9) {
            for (int i = 0; i < n; i++) {
                double L = ls + (le - ls) * i / (n - 1.0);
                lengths.add(L);
                gammas.add(gammaOf(L, z0, wireR));
            }
        } else {
            lengths.add(design);
            gammas.add(gammaOf(design, z0, wireR));
        }
        if (gammas.size() >= 2) {
            p.drawPolyline(gammas, style.curveColor, style.curveWidth, false, false);
        }
        float cfs = (float) (style.scalePx * 0.9);
        java.util.List<double[]> placed = new java.util.ArrayList<>();
        for (int i = 0; i < gammas.size(); i += Math.max(1, gammas.size() / 6)) {
            p.drawPoint(gammas.get(i), "dot", style.markerSize * 0.65, style.curveColor,
                    style.light ? Color.WHITE : Color.BLACK);
            Complex gp = gammas.get(i);
            double sx = p.transform().localX(gp.re());
            double sy = p.transform().localY(gp.im());
            boolean clash = false;
            for (double[] q : placed) {
                if (Math.hypot(sx - q[0], sy - q[1]) < cfs * 5.5) {
                    clash = true;
                    break;
                }
            }
            if (clash) {
                continue;
            }
            placed.add(new double[]{sx, sy});
            p.drawTextAt(gp, ComplexLiteral.format(new Complex(lengths.get(i), 0)) + "λ",
                    4, -3, "left", style.mutedColor, cfs);
        }

        Complex2 zin = DipoleImpedance.inputImpedance(design, wireR);
        Complex zNorm = new Complex(zin.re() / z0, zin.im() / z0);
        Complex gDesign = SmithConversions.gammaFromZ(zNorm);
        p.drawPoint(gDesign, "square", style.markerSize * 1.25, style.pointColor,
                style.light ? Color.WHITE : Color.BLACK);
        p.drawTextAt(gDesign, "Z_in", 5, -5, "left", style.textColor, style.labelPx);
        p.drawCircleClipped(0, 0, gDesign.abs(), style.mutedColor, style.gridWidth, true, model.gammaMax);

        String matchLine = "";
        if (ChartProps.bool(rc, "show-match", true)) {
            StubMath.StubType stub = "open".equalsIgnoreCase(ChartProps.string(rc, "stub", "short"))
                    ? StubMath.StubType.OPEN : StubMath.StubType.SHORT;
            List<SingleStubSolution> sols = MatchingSolvers.singleStub(
                    zNorm.inv(), MatchingSolvers.StubPosition.SHUNT, stub);
            if (!sols.isEmpty()) {
                SingleStubSolution sol = sols.get(Math.min(sols.size(),
                        Math.max(1, ChartProps.integer(rc, "solution", 1))) - 1);
                Complex gAt = SmithConversions.gammaFromY(sol.valueAtStub());
                Complex gStart = SmithConversions.gammaFromY(zNorm.inv());
                SmithCircles.Circle vswr = SmithCircles.gammaCircle(gStart.abs());
                p.drawCircleClipped(0, 0, vswr.r, style.mutedColor, style.gridWidth, true, model.gammaMax);
                p.drawArcBetween(0, 0, vswr.r, gStart, gAt, "cw", style.highlightColor,
                        style.highlightWidth, false, true, model.gammaMax);
                p.drawPoint(gAt, "circle", style.markerSize, style.highlightColor,
                        style.light ? Color.WHITE : Color.BLACK);
                p.drawCircleClipped(SmithCircles.gCircle(1).cx, 0, 0.5, style.highlightColor,
                        style.gridWidth, true, model.gammaMax);
                String dir = sol.stubValue() >= 0 ? "cw" : "ccw";
                p.drawArcBetween(SmithCircles.gCircle(1).cx, 0, 0.5, gAt, Complex.ZERO, dir,
                        style.accentColor, style.highlightWidth, false, true, model.gammaMax);
                p.drawPoint(Complex.ZERO, "triangle", style.markerSize * 1.1, style.accentColor,
                        style.light ? Color.WHITE : Color.BLACK);
                matchLine = "stub d=" + fmt(sol.distanceWavelengths(), 4) + "λ, l="
                        + fmt(sol.stubLengthWavelengths(), 4) + "λ";
                dump(rc, "antenna-smith", design, zNorm, gDesign, sol, matchLine);
            } else {
                dump(rc, "antenna-smith", design, zNorm, gDesign, null, "");
            }
        } else {
            dump(rc, "antenna-smith", design, zNorm, gDesign, null, "");
        }

        if (title != null && !title.trim().isEmpty()) {
            rc.graphics().setFont(new Font(ChartProps.string(rc, "font-family", "SansSerif"),
                    Font.BOLD, (int) Math.max(10, style.fontPx * 1.15)));
            rc.graphics().setPaint(style.textColor);
            rc.graphics().drawString(title, b.minX() + 8, b.minY() + style.fontPx * 1.3);
        }
        if (subtitle != null && !subtitle.trim().isEmpty()) {
            rc.graphics().setFont(new Font(ChartProps.string(rc, "font-family", "SansSerif"),
                    Font.PLAIN, (int) Math.max(8, style.labelPx)));
            rc.graphics().setPaint(style.mutedColor);
            rc.graphics().drawString(subtitle, b.minX() + 8, b.minY() + titleH + style.labelPx);
        }
        double fy = b.minY() + b.widthY() - (matchLine.isEmpty() ? 10 : style.labelPx * 2.2);
        rc.graphics().setFont(new Font(ChartProps.string(rc, "font-family", "SansSerif"),
                Font.PLAIN, (int) Math.max(8, style.labelPx)));
        rc.graphics().setPaint(style.textColor);
        rc.graphics().drawString("L = " + fmt(design, 3) + " λ   Z_in = "
                + ComplexLiteral.format(new Complex(zin.re(), zin.im()), "Ω")
                + "   VSWR = " + fmt(SmithConversions.vswr(gDesign), 3), b.minX() + 8, fy);
        if (!matchLine.isEmpty()) {
            rc.graphics().setPaint(style.mutedColor);
            rc.graphics().drawString("single-stub match: " + matchLine, b.minX() + 8, fy + style.labelPx * 1.2);
        }
    }

    private Complex gammaOf(double length, double z0, double wireR) {
        Complex2 z = DipoleImpedance.inputImpedance(length, wireR);
        return SmithConversions.gammaFromZ(new Complex(z.re() / z0, z.im() / z0));
    }

    private double designLength(NTxRendererContext rc) {
        double l = ChartProps.dbl(rc, "length", Double.NaN);
        if (!Double.isNaN(l) && l > 0) {
            return l;
        }
        String preset = ChartProps.string(rc, "preset", "half-wave");
        return switch (preset.toLowerCase(java.util.Locale.ROOT).replace("_", "-")) {
            case "short" -> 0.1;
            case "quarter", "quarter-wave" -> 0.25;
            case "full", "full-wave" -> 1.0;
            case "three-half", "3/2-wave" -> 1.5;
            case "two", "two-wave" -> 2.0;
            default -> 0.5;
        };
    }

    private void dump(NTxRendererContext rc, String kind, double design, Complex zNorm,
                      Complex gDesign, SingleStubSolution sol, String matchLine) {
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump == null) {
            return;
        }
        NObjectElementBuilder ob = NElement.ofObjectBuilder();
        ob.add("kind", NElement.of(kind));
        ob.add("designLength", NElement.of(design));
        ob.add("zin", NElement.ofArrayBuilder()
                .add(NElement.of(zNorm.re())).add(NElement.of(zNorm.im())).build());
        ob.add("gamma", NElement.ofArrayBuilder()
                .add(NElement.of(gDesign.re())).add(NElement.of(gDesign.im())).build());
        ob.add("match", NElement.of(matchLine));
        if (sol != null) {
            ob.add("d", NElement.of(sol.distanceWavelengths()));
            ob.add("l", NElement.of(sol.stubLengthWavelengths()));
            ob.add("final", NElement.ofArrayBuilder()
                    .add(NElement.of(sol.finalValue().re()))
                    .add(NElement.of(sol.finalValue().im())).build());
        }
        dump.dump(rc, kind, ob.build());
    }

    private static String fmt(double v, int d) {
        return String.format(java.util.Locale.ROOT, "%." + d + "f", v);
    }
}
