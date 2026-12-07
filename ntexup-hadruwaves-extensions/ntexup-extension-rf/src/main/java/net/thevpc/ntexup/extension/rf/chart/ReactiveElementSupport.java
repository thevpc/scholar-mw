package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.api.renderer.NTxRendererContext;

/** Reactance / susceptance values from explicit x/b or from L/C + frequency. */
public final class ReactiveElementSupport {

    private ReactiveElementSupport() {
    }

    /**
     * @param shunt true for a shunt element (returns normalized susceptance b),
     *              false for a series element (returns normalized reactance x)
     */
    public static double value(NTxRendererContext ctx, boolean shunt, double z0) {
        String explicit = shunt ? "b" : "x";
        if (ChartProps.has(ctx, explicit)) {
            return ChartProps.dbl(ctx, explicit, 0.0);
        }
        String component = ChartProps.string(ctx, "component", "L").trim().toUpperCase(java.util.Locale.ROOT);
        boolean inductor = !component.startsWith("C");
        double element = ChartProps.dbl(ctx, "value", 1e-9);
        double freq = ChartProps.dbl(ctx, "freq", 1e9);
        if (!(freq > 0)) {
            freq = 1e9;
        }
        double omega = 2.0 * Math.PI * freq;
        if (shunt) {
            // B = ωC (C) or -1/(ωL) (L); normalized b = B·Z0
            double B = inductor ? -1.0 / (omega * element) : omega * element;
            return B * z0;
        }
        // X = ωL (L) or -1/(ωC) (C); normalized x = X/Z0
        double X = inductor ? omega * element : -1.0 / (omega * element);
        return X / z0;
    }

    public static String label(NTxRendererContext ctx, boolean shunt, double value) {
        if (ChartProps.has(ctx, shunt ? "b" : "x")) {
            return (shunt ? "b=" : "x=") + ChartProps.string(ctx, shunt ? "b" : "x", "");
        }
        String component = ChartProps.string(ctx, "component", "L").trim().toUpperCase(java.util.Locale.ROOT);
        double element = ChartProps.dbl(ctx, "value", 1e-9);
        double freq = ChartProps.dbl(ctx, "freq", 1e9);
        return (shunt ? "shunt " : "series ") + component + " "
                + ChartProps.string(ctx, "value", "") + " @ " + freq + " Hz";
    }
}
