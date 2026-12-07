package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.api.eval.NTxValue;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.nuts.elem.NElement;

import java.awt.Color;
import java.awt.Paint;
import java.util.ArrayList;
import java.util.List;

/** Typed property readers shared by the chart, layers and scenarios. */
public final class ChartProps {

    private ChartProps() {
    }

    public static String string(NTxRendererContext ctx, String name, String def) {
        return NTxValue.of(ctx.computePropertyValue(name).orNull()).asStringOrName().orElse(def);
    }

    public static double dbl(NTxRendererContext ctx, String name, double def) {
        return NTxValue.of(ctx.computePropertyValue(name).orNull()).asDoubleOrNumber().orElse(def);
    }

    public static int integer(NTxRendererContext ctx, String name, int def) {
        return NTxValue.of(ctx.computePropertyValue(name).orNull()).asInt().orElse(def);
    }

    public static boolean bool(NTxRendererContext ctx, String name, boolean def) {
        return NTxValue.of(ctx.computePropertyValue(name).orNull()).asBoolean().orElse(def);
    }

    public static boolean has(NTxRendererContext ctx, String name) {
        return ctx.computePropertyValue(name).isPresent();
    }

    public static String[] strings(NTxRendererContext ctx, String name) {
        return NTxValue.of(ctx.computePropertyValue(name).orNull()).asStringArray().orNull();
    }

    public static double[] doubles(NTxRendererContext ctx, String name) {
        return NTxValue.of(ctx.computePropertyValue(name).orNull()).asDoubleArray().orNull();
    }

    public static Complex complex(NTxRendererContext ctx, String name) {
        NElement e = ctx.computePropertyValue(name).orNull();
        return complexOf(e);
    }

    /** Parses an NElement as a complex literal (string, number, or 2-element array). */
    public static Complex complexOf(NElement e) {
        if (e == null) {
            return null;
        }
        NTxValue v = NTxValue.of(e);
        Double d = v.asDouble().orNull();
        if (d != null) {
            return new Complex(d, 0);
        }
        String s = v.asString().orNull();
        if (s != null) {
            return ComplexLiteral.parse(s);
        }
        double[] a = v.asDoubleArray().orNull();
        if (a != null && a.length >= 2) {
            return new Complex(a[0], a[1]);
        }
        return null;
    }

    /** Parses a list of complex literals from an array or a `;`/`,` separated string. */
    public static List<Complex> complexList(NTxRendererContext ctx, String name) {
        return complexList(ctx.computePropertyValue(name).orNull());
    }

    public static List<Complex> complexList(NElement e) {
        List<Complex> out = new ArrayList<>();
        if (e == null) {
            return out;
        }
        NTxValue v = NTxValue.of(e);
        NElement[] arr = v.asElementArray().orNull();
        if (arr != null) {
            for (NElement c : arr) {
                Complex z = complexOf(c);
                if (z != null) {
                    out.add(z);
                }
            }
            return out;
        }
        String s = v.asString().orNull();
        if (s != null) {
            for (String part : s.split("[;\\n]+")) {
                String p = part.trim();
                if (!p.isEmpty()) {
                    Complex z = ComplexLiteral.parse(p);
                    if (z != null) {
                        out.add(z);
                    }
                }
            }
            return out;
        }
        double[] a = v.asDoubleArray().orNull();
        if (a != null) {
            for (double d : a) {
                out.add(new Complex(d, 0));
            }
        }
        return out;
    }

    public static Color color(NTxRendererContext ctx, String name, Color dark, Color light) {
        Paint p = ctx.getColorProperty(name).orElse(null);
        if (p instanceof Color) {
            return (Color) p;
        }
        return "light".equalsIgnoreCase(theme(ctx)) ? light : dark;
    }

    /**
     * Resolves the font size for a custom canvas component.
     *
     * <p>An explicit {@code font-size} on the component itself (inline or via a
     * class) wins. Otherwise a size is derived from the component box, which keeps
     * charts readable in narrow grid cells without letting inherited page/theme
     * percentages blow them up. The fallback {@code def} is only used when no
     * bounds are available.</p>
     */
    public static double fontSize(NTxRendererContext ctx, double def) {
        try {
            if (ctx.node() != null && ctx.node().getPropertyValue("font-size").isPresent()) {
                double e = ctx.getFontSize();
                if (e > 4.0 && Double.isFinite(e)) {
                    return e;
                }
            }
        } catch (Exception ignored) {
        }
        try {
            net.thevpc.ntexup.api.document.elem2d.NTxBounds2D b = ctx.selfBounds2D();
            if (b != null && Double.isFinite(b.widthX()) && Double.isFinite(b.widthY())) {
                double m = Math.min(b.widthX(), b.widthY());
                if (m > 20) {
                    return Math.max(10.0, Math.min(16.0, m * 0.04));
                }
            }
        } catch (Exception ignored) {
        }
        return def;
    }

    public static String theme(NTxRendererContext ctx) {
        return string(ctx, "theme", "light");
    }

    public static Color alpha(Color c, int a) {
        if (c == null) {
            return null;
        }
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }
}
