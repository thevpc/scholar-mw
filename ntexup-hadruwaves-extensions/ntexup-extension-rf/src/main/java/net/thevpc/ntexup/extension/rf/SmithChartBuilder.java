package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.document.node.NTxNode;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.util.Map;

/**
 * {@code smith-chart} — a static Smith chart.
 *
 * <pre>
 *   smith-chart(z0:50 size:(300,300) mode:"z" grid:"standard")
 *   smith-chart(mode:"zy" outer-scales:"all" title:"Immittance chart")
 * </pre>
 *
 * <p>All circles/arcs are computed analytically and flattened into polylines.
 * Children (smith-point, smith-circle, smith-arc, smith-curve, ...) are drawn on
 * top of the grid and share the chart's {@link SmithChartModel}.</p>
 */
public class SmithChartBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "z0", "mode", "grid", "extent", "gamma-max",
            "labels", "label-max", "show-real-axis", "show-vswr-scale",
            "outer-scales", "show-wtg", "show-wtl", "show-angle",
            "scale-step", "scale-label-step", "title", "chart-padding", "scale-margin",
            "r-values", "x-values", "g-values", "b-values",
            // style
            "theme", "bg", "outer-color", "r-color", "x-color", "g-color", "b-color",
            "label-color", "scale-color", "axis-color", "text-color", "point-color",
            "curve-color", "highlight-color", "accent-color", "muted-color",
            "auxiliary-color", "forbidden-color",
            "outer-width", "grid-width", "highlight-width", "curve-width",
            "font-size", "label-size", "scale-size", "marker-size", "dash-length",
            "font-family"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-chart")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .renderComponent(this::render);
    }

    private void render(NTxRendererContext rc) {
        NTxBounds2D b = rc.selfBounds2D();
        if (b.widthX() <= 20 || b.widthY() <= 20) {
            return;
        }
        rc.withinClip(b, this::renderBody);
        rc.drawContour();
    }

    private void renderBody(NTxRendererContext rc) {
        final NTxBounds2D b = rc.selfBounds2D();
        SmithChartModel model = SmithChartModel.create(rc, b);
        SmithStyle style = SmithStyle.of(rc);
        rc.node().setRenderCache(SmithChartModel.CACHE_KEY, model);

        SmithChartPainter p = new SmithChartPainter(rc, model, style, true);
        p.drawBackground();
        p.drawGrid();
        p.drawOuterScales();
        p.drawVswrScale();
        p.drawTitle();

        NTxBounds2D chartBounds = model.transform.chartBounds();
        for (NTxNode child : rc.node().children()) {
            NTxRendererContext cctx = rc.resolveNode(child, chartBounds);
            if (cctx.isVisible()) {
                cctx.render();
            }
        }
        // after children: named points registered by layers are part of the payload
        dump(rc, model);
    }

    private void dump(NTxRendererContext rc, SmithChartModel model) {
        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump == null) {
            return;
        }
        NObjectElementBuilder ob = NElement.ofObjectBuilder();
        ob.add("kind", NElement.of("smith-chart"));
        ob.add("z0", NElement.of(model.z0));
        ob.add("mode", NElement.of(model.mode));
        ob.add("grid", NElement.of(model.grid));
        ob.add("extent", NElement.of(model.extent));
        ob.add("gammaMax", NElement.of(model.gammaMax));
        ob.add("centerX", NElement.of(model.transform.centerX()));
        ob.add("centerY", NElement.of(model.transform.centerY()));
        ob.add("radius", NElement.of(model.transform.radius()));
        ob.add("clipGamma", NElement.of(model.transform.clipGamma()));
        NTxBounds2D sb = rc.selfBounds2D();
        ob.add("boundsMinX", NElement.of(sb.minX()));
        ob.add("boundsMinY", NElement.of(sb.minY()));
        ob.add("boundsW", NElement.of(sb.widthX()));
        ob.add("boundsH", NElement.of(sb.widthY()));
        ob.add("r1CircleCenter", NElement.of(0.5));
        ob.add("r1CircleRadius", NElement.of(0.5));
        NObjectElementBuilder points = NElement.ofObjectBuilder();
        for (Map.Entry<String, Complex> e : model.namedPoints.entrySet()) {
            points.add(e.getKey(), NElement.ofArrayBuilder()
                    .add(NElement.of(e.getValue().re()))
                    .add(NElement.of(e.getValue().im()))
                    .build());
        }
        ob.add("points", points.build());
        dump.dump(rc, "smith-chart", ob.build());
    }
}
