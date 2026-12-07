package net.thevpc.ntexup.extension.rf.scenario;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.MatchingSolvers;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;
import net.thevpc.ntexup.extension.rf.math.StubMath;

import java.util.ArrayList;
import java.util.List;

/** Common base for smith-* scenario components. */
abstract class AbstractScenarioBuilder implements NTxNodeBuilder {

    private static final String[] COMMON = {
            "z0", "mode", "grid", "extent", "gamma-max", "labels", "label-max",
            "show-real-axis", "show-vswr-scale", "outer-scales", "show-wtg", "show-wtl",
            "show-angle", "scale-step", "scale-label-step", "chart-padding", "scale-margin",
            "r-values", "x-values", "g-values", "b-values",
            "title", "subtitle", "panel", "panel-width", "panel-bg", "panel-font-size",
            "animate", "speed", "loop", "pause-between", "step", "progress", "show-badges",
            "theme", "bg", "outer-color", "r-color", "x-color", "g-color", "b-color",
            "label-color", "scale-color", "axis-color", "text-color", "point-color",
            "curve-color", "highlight-color", "accent-color", "muted-color",
            "auxiliary-color", "forbidden-color", "outer-width", "grid-width",
            "highlight-width", "curve-width", "font-size", "label-size", "scale-size",
            "marker-size", "dash-length", "font-family"
    };

    protected abstract String id();

    protected abstract String[] specificParams();

    protected abstract ScenarioModel buildModel(NTxRendererContext rc);

    @Override
    public void build(NTxNodeBuilderContext c) {
        String[] params = specificParams();
        String[] all = new String[COMMON.length + params.length];
        System.arraycopy(COMMON, 0, all, 0, COMMON.length);
        System.arraycopy(params, 0, all, COMMON.length, params.length);
        c.id(id())
                .parseParam()
                .matchesNamedPair(all)
                .end()
                .renderComponent(this::render);
    }

    private void render(NTxRendererContext rc) {
        NTxBounds2D b = rc.selfBounds2D();
        if (b.widthX() <= 20 || b.widthY() <= 20) {
            return;
        }
        rc.withinClip(b, rc2 -> {
            ScenarioModel model = buildModel(rc2);
            new ScenarioRenderer(rc2, model).render();
        });
        rc.drawContour();
    }

    // ------------------------------------------------------------------ inputs

    protected double z0(NTxRendererContext rc) {
        double z0 = ChartProps.dbl(rc, "z0", 50.0);
        return z0 > 0 ? z0 : 50.0;
    }

    /** Normalized load impedance. Accepts zL (Ω), znL, yL (S), ynL. */
    protected Complex loadZ(NTxRendererContext rc, double z0) {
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

    protected Complex loadY(NTxRendererContext rc, double z0) {
        Complex y = ChartProps.complex(rc, "y-l");
        if (y != null) {
            return y.mul(z0);
        }
        Complex yn = ChartProps.complex(rc, "yn-l");
        if (yn != null) {
            return yn;
        }
        return loadZ(rc, z0).inv();
    }

    protected StubMath.StubType stubType(NTxRendererContext rc) {
        String s = ChartProps.string(rc, "stub", "short");
        return "open".equalsIgnoreCase(s.trim()) ? StubMath.StubType.OPEN : StubMath.StubType.SHORT;
    }

    protected MatchingSolvers.StubPosition position(NTxRendererContext rc) {
        String s = ChartProps.string(rc, "stub-position", "shunt");
        return "series".equalsIgnoreCase(s.trim())
                ? MatchingSolvers.StubPosition.SERIES : MatchingSolvers.StubPosition.SHUNT;
    }

    protected int solutionIndex(NTxRendererContext rc, int max) {
        int i = ChartProps.integer(rc, "solution", 1);
        return Math.max(1, Math.min(Math.max(1, max), i));
    }

    protected static String f(double v, int digits) {
        return String.format(java.util.Locale.ROOT, "%." + digits + "f", v);
    }

    protected static String pct(double v) {
        return String.format(java.util.Locale.ROOT, "%.4f", v);
    }

    protected static Complex gammaZ(Complex z) {
        return SmithConversions.gammaFromZ(z);
    }

    protected static Complex gammaY(Complex y) {
        return SmithConversions.gammaFromY(y);
    }

    protected static List<Complex> list(Complex... c) {
        List<Complex> out = new ArrayList<>();
        for (Complex x : c) {
            out.add(x);
        }
        return out;
    }
}
