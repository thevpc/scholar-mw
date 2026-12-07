package net.thevpc.ntexup.extension.rf.data;

import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.io.NPath;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared Touchstone/CSV/inline sweep reader. Used by the S-parameter plot and
 * the Hadruwaves Smith bridge.
 */
public final class SweepData {

    public static final class Point {
        public final double freq;
        public final Complex value;

        public Point(double freq, Complex value) {
            this.freq = freq;
            this.value = value;
        }
    }

    private SweepData() {
    }

    public static List<Point> load(NTxRendererContext rc, String touchstone, String csv, String data,
                                   String parameter) {
        List<Point> out = new ArrayList<>();
        if (touchstone != null && !touchstone.trim().isEmpty()) {
            out.addAll(loadTouchstone(rc, touchstone, parameter));
        } else if (csv != null && !csv.trim().isEmpty()) {
            out.addAll(loadCsv(rc, csv));
        } else if (data != null) {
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
        out.sort(java.util.Comparator.comparingDouble(p -> p.freq));
        return out;
    }

    public static NPath resolve(NTxRendererContext rc, String path) {
        NPath p = NPath.of(path);
        if (p.isAbsolute() || p.exists()) {
            return p;
        }
        return rc.resolvePath(NElement.of(path));
    }

    public static List<Point> loadCsv(NTxRendererContext rc, String path) {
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
            rc.log(net.thevpc.nuts.text.NMsg.ofC("sweep: unable to read %s: %s", path, ex).asWarning(),
                    rc.source());
        }
        return out;
    }

    public static List<Point> loadTouchstone(NTxRendererContext rc, String path, String parameter) {
        List<Point> out = new ArrayList<>();
        try {
            NPath p = resolve(rc, path);
            boolean s22 = "S22".equalsIgnoreCase(parameter == null ? "S11" : parameter.trim());
            boolean s21 = "S21".equalsIgnoreCase(parameter == null ? "" : parameter.trim())
                    || "S12".equalsIgnoreCase(parameter == null ? "" : parameter.trim());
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
            rc.log(net.thevpc.nuts.text.NMsg.ofC("sweep: unable to read %s: %s", path, ex).asWarning(),
                    rc.source());
        }
        return out;
    }
}
