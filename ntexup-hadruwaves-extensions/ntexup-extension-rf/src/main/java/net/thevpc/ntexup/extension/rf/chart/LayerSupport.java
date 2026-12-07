package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.api.document.node.NTxNode;
import net.thevpc.ntexup.api.eval.NTxValue;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.util.List;

/** Shared plumbing for every layer/scenario component. */
public final class LayerSupport {

    private LayerSupport() {
    }

    /**
     * The chart model of the nearest ancestor {@code smith-chart} (or
     * {@code smith-*} scenario), or the chart referenced by {@code chart:"name"}.
     */
    public static SmithChartModel chartModel(NTxRendererContext ctx) {
        String ref = ChartProps.string(ctx, "chart", null);
        if (ref != null && !ref.trim().isEmpty()) {
            NTxNode named = ctx.findNodeByProperty("name",
                    e -> ref.equals(NTxValue.of(e).asStringOrName().orNull())).orNull();
            if (named != null) {
                Object o = named.getRenderCache(SmithChartModel.CACHE_KEY).orNull();
                if (o instanceof SmithChartModel) {
                    return (SmithChartModel) o;
                }
            }
        }
        NTxNode[] path = ctx.path();
        for (int i = path.length - 1; i >= 0; i--) {
            NTxNode n = path[i];
            Object o = n.getRenderCache(SmithChartModel.CACHE_KEY).orNull();
            if (o instanceof SmithChartModel) {
                return (SmithChartModel) o;
            }
        }
        return SmithChartModel.create(ctx, ctx.selfBounds2D());
    }

    public static double z0(NTxRendererContext ctx, SmithChartModel model) {
        return model != null ? model.z0 : ChartProps.dbl(ctx, "z0", 50.0);
    }

    /** Parses z / zn / y / yn / gamma, in that priority order. */
    public static Complex gamma(NTxRendererContext ctx, SmithChartModel model) {
        double z0 = z0(ctx, model);
        Complex g = ChartProps.complex(ctx, "gamma");
        if (g != null) {
            return g;
        }
        Complex z = ChartProps.complex(ctx, "z");
        if (z != null) {
            return SmithConversions.gammaFromZ(z.div(z0));
        }
        Complex zn = ChartProps.complex(ctx, "zn");
        if (zn != null) {
            return SmithConversions.gammaFromZ(zn);
        }
        Complex y = ChartProps.complex(ctx, "y");
        if (y != null) {
            return SmithConversions.gammaFromY(y.mul(z0));
        }
        Complex yn = ChartProps.complex(ctx, "yn");
        if (yn != null) {
            return SmithConversions.gammaFromY(yn);
        }
        return null;
    }

    /** A named point reference ({@code from:"P1"}) or a raw Γ literal. */
    public static Complex pointOrGamma(NTxRendererContext ctx, SmithChartModel model, String prop) {
        String s = ChartProps.string(ctx, prop, null);
        if (s != null) {
            Complex p = model.point(s);
            if (p != null) {
                return p;
            }
            Complex g = ComplexLiteral.parse(s);
            if (g != null) {
                return g;
            }
        }
        net.thevpc.nuts.elem.NElement e = ctx.computePropertyValue(prop).orNull();
        if (e != null) {
            Complex g = ChartProps.complexOf(e);
            if (g != null) {
                return g;
            }
        }
        return null;
    }

    public static Complex requiredGamma(NTxRendererContext ctx, SmithChartModel model,
                                        String prop, Complex def) {
        Complex p = pointOrGamma(ctx, model, prop);
        return p == null ? def : p;
    }

    public static SmithCircles.Circle circleThrough(SmithChartModel model, Complex gamma,
                                                    String kind, Double value) {
        String k = kind == null ? "gamma" : kind.trim().toLowerCase(java.util.Locale.ROOT);
        switch (k) {
            case "r": {
                double r = value != null ? value : SmithConversions.zFromGamma(gamma).re();
                return SmithCircles.rCircle(r);
            }
            case "x": {
                double x = value != null ? value : SmithConversions.zFromGamma(gamma).im();
                return SmithCircles.xCircle(x);
            }
            case "g": {
                double g = value != null ? value : SmithConversions.yFromGamma(gamma).re();
                return SmithCircles.gCircle(g);
            }
            case "b": {
                double b = value != null ? value : SmithConversions.yFromGamma(gamma).im();
                return SmithCircles.bCircle(b);
            }
            case "vswr": {
                double s = value != null ? value : SmithConversions.vswr(gamma);
                return SmithCircles.vswrCircle(s);
            }
            case "gamma":
            default:
                return SmithCircles.gammaCircle(value != null ? value : gamma.abs());
        }
    }

    public static boolean isReference(NTxRendererContext ctx, SmithChartModel model, String prop) {
        String s = ChartProps.string(ctx, prop, null);
        return s != null && model.point(s) != null;
    }

    public static java.awt.Color color(NTxRendererContext ctx, String prop, java.awt.Color def) {
        java.awt.Paint p = ctx.getColorProperty(prop).orElse(null);
        return p instanceof java.awt.Color ? (java.awt.Color) p : def;
    }

    public static void dumpLayer(NTxRendererContext ctx, String kind, Complex gamma,
                                 Object... keyValues) {
        NTxRenderDump dump = ctx.renderDump().orNull();
        if (dump == null) {
            return;
        }
        NObjectElementBuilder ob = NElement.ofObjectBuilder();
        ob.add("kind", NElement.of(kind));
        if (gamma != null) {
            ob.add("gamma", NElement.ofArrayBuilder()
                    .add(NElement.of(gamma.re()))
                    .add(NElement.of(gamma.im()))
                    .build());
        }
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            Object k = keyValues[i];
            Object v = keyValues[i + 1];
            if (k == null || v == null) {
                continue;
            }
            if (v instanceof Double || v instanceof Integer || v instanceof Boolean || v instanceof String) {
                ob.add(String.valueOf(k), NElement.of(v));
            }
        }
        dump.dump(ctx, "smith-layer", ob.build());
    }

    public static void dumpPoints(NTxRendererContext ctx, List<Complex> points, String name) {        NTxRenderDump dump = ctx.renderDump().orNull();
        if (dump == null || points == null) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < points.size(); i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(ComplexLiteral.format(points.get(i)));
        }
        NObjectElementBuilder ob = NElement.ofObjectBuilder();
        ob.add("kind", NElement.of(name));
        ob.add("count", NElement.of(points.size()));
        ob.add("points", NElement.of(sb.toString()));
        dump.dump(ctx, "smith-layer", ob.build());
    }
}
