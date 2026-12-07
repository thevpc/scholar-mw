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
import net.thevpc.ntexup.extension.rf.plot.RectPlot;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;
import net.thevpc.nuts.io.NPath;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/**
 * {@code s-parameter-plot} — rectangular S11/S21 magnitude/phase plot from a
 * Touchstone/CSV file or inline data.
 *
 * <pre>
 *   s-parameter-plot(touchstone:"data/antenna.s1p" parameter:"S11" mode:"db")
 *   s-parameter-plot(csv:"data/s21.csv" parameter:"S21" mode:"phase")
 * </pre>
 */
public class SParameterPlotBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "touchstone", "csv", "data", "parameter", "mode", "delimiter",
            "renormalize", "title", "x-label", "y-label", "color", "line-width",
            "markers", "marker-freq", "font-size", "x-range", "y-range"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("s-parameter-plot")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 3000, 520, 60, 2000, 240))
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
        List<Point> pts = load(rc);
        String mode = ChartProps.string(rc, "mode", "db").toLowerCase(java.util.Locale.ROOT);
        String parameter = ChartProps.string(rc, "parameter", "S11");
        double[] xs = new double[pts.size()];
        double[] ys = new double[pts.size()];
        for (int i = 0; i < pts.size(); i++) {
            Point p = pts.get(i);
            xs[i] = p.freq / 1e9;
            switch (mode) {
                case "phase":
                    ys[i] = Math.toDegrees(p.value.arg());
                    break;
                case "linear":
                    ys[i] = p.value.abs();
                    break;
                case "vswr":
                    ys[i] = SmithConversions.vswr(p.value);
                    break;
                case "return-loss":
                case "returnloss":
                    ys[i] = SmithConversions.returnLossDb(p.value);
                    break;
                case "db":
                default:
                    ys[i] = 20.0 * Math.log10(Math.max(1e-12, p.value.abs()));
                    break;
            }
        }
        String yLabel = switch (mode) {
            case "phase" -> "phase (deg)";
            case "linear" -> "|" + parameter + "|";
            case "vswr" -> "VSWR";
            case "return-loss", "returnloss" -> "return loss (dB)";
            default -> "|" + parameter + "| (dB)";
        };
        RectPlot plot = new RectPlot(rc, b)
                .title(ChartProps.string(rc, "title", parameter + " " + yLabel))
                .xLabel(ChartProps.string(rc, "x-label", "frequency (GHz)"))
                .yLabel(ChartProps.string(rc, "y-label", yLabel))
                .margins(56, 14, 26, 36);
        Color color = ChartProps.color(rc, "color", new Color(0x64B5F6), new Color(0x1565C0));
        float lw = (float) ChartProps.dbl(rc, "line-width", 1.8);
        plot.add(parameter, xs, ys, color, lw, false, ChartProps.bool(rc, "markers", false));
        plot.draw();

        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("s-parameter-plot"));
            ob.add("parameter", NElement.of(parameter));
            ob.add("mode", NElement.of(mode));
            ob.add("count", NElement.of(pts.size()));
            if (!pts.isEmpty()) {
                ob.add("fmin", NElement.of(pts.get(0).freq));
                ob.add("fmax", NElement.of(pts.get(pts.size() - 1).freq));
            }
            dump.dump(rc, "s-parameter-plot", ob.build());
        }
    }

    private static final class Point {
        final double freq;
        final Complex value;

        Point(double freq, Complex value) {
            this.freq = freq;
            this.value = value;
        }
    }

    private List<Point> load(NTxRendererContext rc) {
        List<Point> out = new ArrayList<>();
        String path = ChartProps.string(rc, "touchstone", null);
        if (path != null && !path.trim().isEmpty()) {
            out.addAll(loadTouchstone(rc, path));
        } else {
            path = ChartProps.string(rc, "csv", null);
            if (path != null && !path.trim().isEmpty()) {
                out.addAll(loadCsv(rc, path));
            } else {
                String data = ChartProps.string(rc, "data", null);
                if (data != null) {
                    for (String line : data.split("[;\\n]+")) {
                        String[] c = line.trim().split("[,;\\s]+");
                        if (c.length >= 3) {
                            try {
                                out.add(new Point(Double.parseDouble(c[0]),
                                        new Complex(Double.parseDouble(c[1]), Double.parseDouble(c[2]))));
                            } catch (NumberFormatException ignored) {
                            }
                        }
                    }
                }
            }
        }
        out.sort(java.util.Comparator.comparingDouble(p -> p.freq));
        return out;
    }

    private NPath resolve(NTxRendererContext rc, String path) {
        NPath p = NPath.of(path);
        if (p.isAbsolute() || p.exists()) {
            return p;
        }
        return rc.resolvePath(NElement.of(path));
    }

    private List<Point> loadCsv(NTxRendererContext rc, String path) {
        List<Point> out = new ArrayList<>();
        try {
            NPath p = resolve(rc, path);
            String delim = ChartProps.string(rc, "delimiter", ",");
            for (String line : p.readString().split("\\R")) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("#") || t.startsWith("!") || t.startsWith("%")) {
                    continue;
                }
                String[] c = t.split(java.util.regex.Pattern.quote(delim));
                if (c.length < 3) {
                    continue;
                }
                try {
                    out.add(new Point(Double.parseDouble(c[0].trim()),
                            new Complex(Double.parseDouble(c[1].trim()), Double.parseDouble(c[2].trim()))));
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (Exception ex) {
            rc.log(net.thevpc.nuts.text.NMsg.ofC("s-parameter-plot: unable to read %s: %s", path, ex).asWarning(),
                    rc.source());
        }
        return out;
    }

    private List<Point> loadTouchstone(NTxRendererContext rc, String path) {
        List<Point> out = new ArrayList<>();
        try {
            NPath p = resolve(rc, path);
            String parameter = ChartProps.string(rc, "parameter", "S11");
            boolean s22 = "S22".equalsIgnoreCase(parameter.trim());
            boolean s21 = "S21".equalsIgnoreCase(parameter.trim()) || "S12".equalsIgnoreCase(parameter.trim());
            double freqScale = 1e9;
            String fmt = "RI";
            for (String line : p.readString().split("\\R")) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("!")) {
                    continue;
                }
                if (t.startsWith("#")) {
                    String[] tok = t.substring(1).trim().toUpperCase(java.util.Locale.ROOT).split("\\s+");
                    for (String x : tok) {
                        switch (x) {
                            case "HZ" -> freqScale = 1;
                            case "KHZ" -> freqScale = 1e3;
                            case "MHZ" -> freqScale = 1e6;
                            case "GHZ" -> freqScale = 1e9;
                            case "MA" -> fmt = "MA";
                            case "DB" -> fmt = "DB";
                            case "RI" -> fmt = "RI";
                        }
                    }
                    continue;
                }
                String[] c = t.split("\\s+");
                if (c.length < 3) {
                    continue;
                }
                try {
                    double f = Double.parseDouble(c[0]) * freqScale;
                    int col = s22 ? (c.length >= 9 ? 7 : 3) : (s21 ? 3 : 1);
                    if (col + 1 >= c.length) {
                        continue;
                    }
                    double a = Double.parseDouble(c[col]);
                    double q = Double.parseDouble(c[col + 1]);
                    Complex s = switch (fmt) {
                        case "MA" -> Complex.polar(a, Math.toRadians(q));
                        case "DB" -> Complex.polar(Math.pow(10, a / 20.0), Math.toRadians(q));
                        default -> new Complex(a, q);
                    };
                    out.add(new Point(f, s));
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (Exception ex) {
            rc.log(net.thevpc.nuts.text.NMsg.ofC("s-parameter-plot: unable to read %s: %s", path, ex).asWarning(),
                    rc.source());
        }
        return out;
    }
}
