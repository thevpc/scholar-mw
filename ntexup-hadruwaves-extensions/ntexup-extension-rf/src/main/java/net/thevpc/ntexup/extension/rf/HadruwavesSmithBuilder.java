package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.data.SweepData;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;
import java.awt.Font;
import java.util.List;

/**
 * {@code hadruwaves-smith} — plot a Hadruwaves (or VNA) export on a Smith chart.
 *
 * <p>Hadruwaves can export S11/Zin as Touchstone or CSV. This bridge consumes
 * that file (or inline data) and draws the locus with frequency markers; it is
 * deliberately independent of the heavy Hadruwaves runtime so it can be used in
 * any deck.</p>
 *
 * <pre>
 *   hadruwaves-smith(touchstone:"data/patch.s1p" parameter:"S11" kind:"gamma")
 *   hadruwaves-smith(csv:"data/zin.csv" kind:"z" z0:50)
 * </pre>
 */
public class HadruwavesSmithBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "touchstone", "csv", "data", "parameter", "kind", "z0", "title",
            "mode", "grid", "extent", "gamma-max", "labels", "outer-scales",
            "show-wtg", "show-wtl", "show-angle", "chart-padding", "scale-margin",
            "theme", "bg", "outer-color", "r-color", "x-color", "g-color", "b-color",
            "label-color", "scale-color", "axis-color", "text-color", "point-color",
            "curve-color", "highlight-color", "accent-color", "muted-color",
            "outer-width", "grid-width", "highlight-width", "curve-width",
            "font-size", "label-size", "scale-size", "marker-size", "dash-length",
            "font-family", "markers", "marker-labels", "color-start", "color-end",
            "gradient", "start-marker", "end-marker"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("hadruwaves-smith")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 420, 100, 2000, 420))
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
        SmithChartModel model = SmithChartModel.create(rc, b).withoutTitle();
        SmithStyle style = SmithStyle.of(rc);
        SmithChartPainter p = new SmithChartPainter(rc, model, style, true);
        p.drawBackground();
        p.drawGrid();
        p.drawOuterScales();

        String parameter = ChartProps.string(rc, "parameter", "S11");
        List<SweepData.Point> pts = SweepData.load(rc,
                ChartProps.string(rc, "touchstone", null),
                ChartProps.string(rc, "csv", null),
                ChartProps.string(rc, "data", null), parameter);
        String kind = ChartProps.string(rc, "kind", "gamma").toLowerCase(java.util.Locale.ROOT);
        java.util.List<Complex> gammas = new java.util.ArrayList<>();
        for (SweepData.Point pt : pts) {
            Complex g = switch (kind) {
                case "z", "zin" -> SmithConversions.gammaFromZ(pt.value.div(model.z0));
                case "y", "yin" -> SmithConversions.gammaFromY(pt.value.mul(model.z0));
                default -> pt.value;
            };
            gammas.add(g);
        }
        Color color = ChartProps.color(rc, "curve-color", new Color(0x64B5F6), new Color(0x1565C0));
        float lw = (float) ChartProps.dbl(rc, "curve-width", style.curveWidth);
        if (gammas.size() >= 2) {
            p.drawPolyline(gammas, color, lw, false, false);
        }
        if (ChartProps.bool(rc, "markers", true)) {
            int every = Math.max(1, gammas.size() / 8);
            for (int i = 0; i < gammas.size(); i += every) {
                p.drawPoint(gammas.get(i), "dot", style.markerSize * 0.75, color,
                        style.light ? Color.WHITE : Color.BLACK);
                if (ChartProps.bool(rc, "marker-labels", false)) {
                    p.drawTextAt(gammas.get(i), String.format(java.util.Locale.ROOT, "%.3g GHz",
                            pts.get(i).freq / 1e9), 4, -3, "left", style.textColor, style.scalePx);
                }
            }
        }
        if (ChartProps.bool(rc, "start-marker", true) && !gammas.isEmpty()) {
            p.drawPoint(gammas.get(0), "triangle", style.markerSize * 1.1, color,
                    style.light ? Color.WHITE : Color.BLACK);
        }
        if (ChartProps.bool(rc, "end-marker", true) && !gammas.isEmpty()) {
            p.drawPoint(gammas.get(gammas.size() - 1), "square", style.markerSize * 1.1, color,
                    style.light ? Color.WHITE : Color.BLACK);
        }

        String title = ChartProps.string(rc, "title", "Hadruwaves " + parameter);
        rc.graphics().setFont(new Font(ChartProps.string(rc, "font-family", "SansSerif"),
                Font.BOLD, (int) Math.max(8, p.titlePx())));
        rc.graphics().setPaint(style.textColor);
        rc.graphics().drawString(title, b.minX() + 6, b.minY() + p.titlePx());
        if (!pts.isEmpty()) {
            rc.graphics().setFont(new Font(ChartProps.string(rc, "font-family", "SansSerif"),
                    Font.PLAIN, (int) Math.max(7, p.labelPx())));
            rc.graphics().setPaint(style.mutedColor);
            String range = String.format(java.util.Locale.ROOT, "%d points   %.3g–%.3g GHz",
                    pts.size(), pts.get(0).freq / 1e9, pts.get(pts.size() - 1).freq / 1e9);
            rc.graphics().drawString(range, b.minX() + 6, b.maxY() - 5);
        }

        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("hadruwaves-smith"));
            ob.add("parameter", NElement.of(parameter));
            ob.add("count", NElement.of(pts.size()));
            dump.dump(rc, "hadruwaves-smith", ob.build());
        }
    }
}
