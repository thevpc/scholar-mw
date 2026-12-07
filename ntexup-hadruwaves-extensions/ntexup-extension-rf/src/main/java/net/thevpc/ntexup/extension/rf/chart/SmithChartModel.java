package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.math.Complex;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable geometry + parameters of one chart render, plus the mutable registry
 * of named Γ points used by sibling layers during that render.
 */
public final class SmithChartModel {

    /** Key used in {@code NTxNode#setRenderCache} so child layers can find the chart. */
    public static final String CACHE_KEY = "rf.smith-chart.model";

    public final SmithTransform transform;
    public final double z0;
    public final String mode;       // z | y | zy
    public final String grid;       // coarse | standard | fine | none
    public final String extent;     // unit | extended
    public final double gammaMax;
    public final boolean labels;
    public final boolean showRealAxis;
    public final boolean showVswrScale;
    public final boolean showWtg;
    public final boolean showWtl;
    public final boolean showAngle;
    public final String title;
    public final double padding;
    public final double scaleStep;
    public final double scaleLabelStep;
    public final Map<String, Complex> namedPoints = new LinkedHashMap<>();

    public SmithChartModel(SmithTransform transform, double z0, String mode, String grid,
                           String extent, double gammaMax, boolean labels, boolean showRealAxis,
                           boolean showVswrScale, boolean showWtg, boolean showWtl, boolean showAngle,
                           String title, double padding, double scaleStep, double scaleLabelStep) {
        this.transform = transform;
        this.z0 = z0;
        this.mode = mode;
        this.grid = grid;
        this.extent = extent;
        this.gammaMax = gammaMax;
        this.labels = labels;
        this.showRealAxis = showRealAxis;
        this.showVswrScale = showVswrScale;
        this.showWtg = showWtg;
        this.showWtl = showWtl;
        this.showAngle = showAngle;
        this.title = title;
        this.padding = padding;
        this.scaleStep = scaleStep;
        this.scaleLabelStep = scaleLabelStep;
    }

    public static SmithChartModel create(NTxRendererContext ctx, NTxBounds2D bounds) {
        double z0 = ChartProps.dbl(ctx, "z0", 50.0);
        if (!(z0 > 0)) {
            z0 = 50.0;
        }
        String mode = norm(ChartProps.string(ctx, "mode", "z"));
        if (!mode.equals("y") && !mode.equals("zy")) {
            mode = "z";
        }
        String grid = norm(ChartProps.string(ctx, "grid", "standard"));
        String extent = norm(ChartProps.string(ctx, "extent", "unit"));
        double gammaMax;
        if (extent.equals("extended") || extent.equals("full")) {
            gammaMax = ChartProps.dbl(ctx, "gamma-max", 2.0);
        } else {
            gammaMax = 1.0;
        }
        if (!(gammaMax > 0.1)) {
            gammaMax = 1.0;
        }
        boolean labels = ChartProps.bool(ctx, "labels", true);
        boolean showRealAxis = ChartProps.bool(ctx, "show-real-axis", true);
        boolean showVswrScale = ChartProps.bool(ctx, "show-vswr-scale", false);
        String scales = ChartProps.string(ctx, "outer-scales", "wtg");
        boolean showWtg = hasToken(scales, "wtg") || hasToken(scales, "all");
        boolean showWtl = hasToken(scales, "wtl") || hasToken(scales, "all");
        boolean showAngle = hasToken(scales, "angle") || hasToken(scales, "all");
        showWtg = ChartProps.bool(ctx, "show-wtg", showWtg);
        showWtl = ChartProps.bool(ctx, "show-wtl", showWtl);
        showAngle = ChartProps.bool(ctx, "show-angle", showAngle);
        String title = ChartProps.string(ctx, "title", null);
        double minDim = Math.min(bounds.widthX(), bounds.widthY());
        double padding = ChartProps.dbl(ctx, "chart-padding",
                Math.max(4.0, Math.min(10.0, minDim * 0.025)));
        if (padding < 2) {
            padding = 2;
        }
        double scaleStep = ChartProps.dbl(ctx, "scale-step", 0.05);
        double scaleLabelStep = ChartProps.dbl(ctx, "scale-label-step", 0.125);
        if (scaleStep <= 0) {
            scaleStep = 0.05;
        }
        if (scaleLabelStep <= 0) {
            scaleLabelStep = 0.125;
        }
        double scaleMargin = (showWtg || showWtl || showAngle
                ? ChartProps.dbl(ctx, "scale-margin",
                Math.max(14.0, Math.min(34.0, minDim * 0.09))) : 0)
                + (showVswrScale ? 16 : 0);
        int scaleCount = (showWtg ? 1 : 0) + (showWtl ? 1 : 0) + (showAngle ? 1 : 0);
        if (scaleCount > 1) {
            scaleMargin += 10.0 * (scaleCount - 1);
        }
        double titleMargin = title != null && !title.trim().isEmpty() ? 14 : 0;
        double effPadding = padding + scaleMargin + (showVswrScale ? 8 : 0) + titleMargin;
        SmiTransformHolder h = holder(ctx, bounds, effPadding, gammaMax, titleMargin);
        return new SmithChartModel(h.transform, z0, mode, grid, extent, gammaMax, labels,
                showRealAxis, showVswrScale, showWtg, showWtl, showAngle, title,
                padding, scaleStep, scaleLabelStep);
    }

    private static SmiTransformHolder holder(NTxRendererContext ctx, NTxBounds2D bounds,
                                             double padding, double gammaMax, double titleMargin) {
        double w = bounds.widthX();
        double h = bounds.widthY();
        double size = Math.max(4, Math.min(w, h) - 2 * padding);
        double cx = bounds.minX() + w / 2.0;
        double cy = bounds.minY() + h / 2.0;
        SmithTransform t = SmithTransform.of(bounds, 0, gammaMax, cx, cy, size / 2.0);
        return new SmiTransformHolder(t);
    }

    private static final class SmiTransformHolder {
        final SmithTransform transform;

        SmiTransformHolder(SmithTransform transform) {
            this.transform = transform;
        }
    }

    public void registerPoint(String name, Complex gamma) {
        if (name != null && !name.trim().isEmpty() && gamma != null) {
            namedPoints.put(name.trim(), gamma);
        }
    }

    public SmithChartModel withoutTitle() {
        return new SmithChartModel(transform, z0, mode, grid, extent, gammaMax, labels,
                showRealAxis, showVswrScale, showWtg, showWtl, showAngle, null,
                padding, scaleStep, scaleLabelStep);
    }

    public SmithChartModel withTransform(SmithTransform transform) {
        return new SmithChartModel(transform, z0, mode, grid, extent, gammaMax, labels,
                showRealAxis, showVswrScale, showWtg, showWtl, showAngle, title,
                padding, scaleStep, scaleLabelStep);
    }

    public Complex point(String name) {
        return name == null ? null : namedPoints.get(name);
    }

    public boolean hasGridZ() {
        return mode.equals("z") || mode.equals("zy");
    }

    public boolean hasGridY() {
        return mode.equals("y") || mode.equals("zy");
    }

    public double[] rValues() {
        return gridValues("r", grid);
    }

    public double[] xValues() {
        return gridValues("x", grid);
    }

    public double[] gValues() {
        return gridValues("g", grid);
    }

    public double[] bValues() {
        return gridValues("b", grid);
    }

    private double[] gridValues(String kind, String grid) {
        // explicit lists are read in the painter (they need the renderer context);
        // this method returns the preset only.
        switch (grid) {
            case "none":
                return new double[0];
            case "coarse":
                if (kind.equals("r")) return new double[]{0, 0.2, 0.5, 1, 2, 5};
                if (kind.equals("g")) return new double[]{0, 0.2, 0.5, 1, 2, 5};
                if (kind.equals("x")) return new double[]{0.2, 0.5, 1, 2, 5};
                return new double[]{0.2, 0.5, 1, 2, 5};
            case "fine":
                if (kind.equals("r")) return new double[]{0, 0.1, 0.2, 0.3, 0.5, 0.7, 1, 1.5, 2, 3, 5, 10, 20};
                if (kind.equals("g")) return new double[]{0, 0.1, 0.2, 0.3, 0.5, 0.7, 1, 1.5, 2, 3, 5, 10, 20};
                if (kind.equals("x")) return new double[]{0.05, 0.1, 0.2, 0.3, 0.5, 0.7, 1, 1.5, 2, 3, 5, 10, 20};
                return new double[]{0.05, 0.1, 0.2, 0.3, 0.5, 0.7, 1, 1.5, 2, 3, 5, 10, 20};
            default:
                if (kind.equals("r")) return new double[]{0, 0.2, 0.5, 1, 2, 5, 10};
                if (kind.equals("g")) return new double[]{0, 0.2, 0.5, 1, 2, 5, 10};
                if (kind.equals("x")) return new double[]{0.1, 0.2, 0.5, 1, 2, 5, 10};
                return new double[]{0.1, 0.2, 0.5, 1, 2, 5, 10};
        }
    }

    private static String norm(String s) {
        return s == null ? "" : s.trim().toLowerCase(java.util.Locale.ROOT)
                .replace("_", "-").replace(" ", "");
    }

    private static boolean hasToken(String list, String token) {
        if (list == null) {
            return false;
        }
        for (String t : list.toLowerCase(java.util.Locale.ROOT).split("[,;|\\s]+")) {
            if (t.equals(token)) {
                return true;
            }
        }
        return false;
    }
}
