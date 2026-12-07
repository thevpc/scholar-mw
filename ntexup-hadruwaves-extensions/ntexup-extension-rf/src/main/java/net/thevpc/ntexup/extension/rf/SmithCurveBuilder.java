package net.thevpc.ntexup.extension.rf;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.ComplexLiteral;
import net.thevpc.ntexup.extension.rf.chart.LayerSupport;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;
import net.thevpc.nuts.io.NPath;
import net.thevpc.nuts.elem.NElement;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * {@code smith-curve} — a locus / frequency sweep on the chart.
 *
 * <pre>
 *   smith-curve(kind:"z" data:"50+j10;60+j20;70+j35" marker-every:1)
 *   smith-curve(source:"rlc-series" r:10 l:5e-9 c:2e-12 freq-start:1e9 freq-stop:3e9 freq-count:81)
 *   smith-curve(touchstone:"antenna.s1p" parameter:"S11")
 * </pre>
 */
public class SmithCurveBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "data", "z-data", "y-data", "gamma-data", "kind",
            "source", "r", "l", "c", "freq-start", "freq-stop", "freq-count",
            "z-l", "zn-l", "d-start", "d-stop", "d-count",
            "gamma-abs", "phase-start", "phase-stop",
            "csv", "touchstone", "parameter", "renormalize", "delimiter",
            "color", "color-start", "color-end", "width", "dashed",
            "smooth", "markers", "marker-every", "marker-size", "marker-shape",
            "marker-labels", "label-color", "label-size", "freq-unit", "frequencies",
            "start-marker", "end-marker", "direction-arrow", "chart", "register",
            "gradient", "clip"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("smith-curve")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .renderComponent(this::render);
    }

    private void render(NTxRendererContext rc) {
        NTxBounds2D b = rc.selfBounds2D();
        if (b.widthX() <= 1 || b.widthY() <= 1) {
            return;
        }
        SmithChartModel model = LayerSupport.chartModel(rc);
        SmithStyle style = SmithStyle.of(rc);
        CurveData data = loadData(rc, model);
        if (data.gammas.isEmpty()) {
            return;
        }
        List<Complex> points = ChartProps.bool(rc, "smooth", false) ? smooth(data.gammas) : data.gammas;
        SmithChartPainter p = new SmithChartPainter(rc, model, style);
        Color color = LayerSupport.color(rc, "color", style.curveColor);
        float width = (float) ChartProps.dbl(rc, "width", style.curveWidth);
        boolean dashed = ChartProps.bool(rc, "dashed", false);
        boolean gradient = ChartProps.bool(rc, "gradient", false);
        if (gradient && points.size() >= 2) {
            Color c0 = LayerSupport.color(rc, "color-start", style.curveColor);
            Color c1 = LayerSupport.color(rc, "color-end", style.highlightColor);
            for (int i = 0; i < points.size() - 1; i++) {
                double f = points.size() <= 1 ? 0 : i / (double) (points.size() - 2);
                p.drawPolyline(java.util.Arrays.asList(points.get(i), points.get(i + 1)),
                        mix(c0, c1, f), width, dashed, false);
            }
        } else {
            p.drawPolyline(points, color, width, dashed, false);
        }
        boolean arrow = ChartProps.bool(rc, "direction-arrow", false);
        if (arrow && points.size() >= 2) {
            Complex a = points.get(points.size() - 2);
            Complex z = points.get(points.size() - 1);
            p.drawArrowHead(p.transform().localX(z.re()), p.transform().localY(z.im()),
                    Math.atan2(p.transform().localY(z.im()) - p.transform().localY(a.im()),
                            p.transform().localX(z.re()) - p.transform().localX(a.re())),
                    style.markerSize * 1.8, color);
        }

        boolean markers = ChartProps.bool(rc, "markers", false);
        int every = ChartProps.integer(rc, "marker-every", markers ? 1 : 0);
        if (every > 0) {
            double ms = ChartProps.dbl(rc, "marker-size", style.markerSize * 0.8);
            String shape = ChartProps.string(rc, "marker-shape", "circle");
            Color markerColor = LayerSupport.color(rc, "marker-color", color);
            for (int i = 0; i < data.gammas.size(); i += every) {
                p.drawPoint(data.gammas.get(i), shape, ms, markerColor, style.light ? Color.WHITE : Color.BLACK);
            }
        }
        if (ChartProps.bool(rc, "start-marker", true)) {
            p.drawPoint(data.gammas.get(0), "triangle", style.markerSize * 1.15, color,
                    style.light ? Color.WHITE : Color.BLACK);
        }
        if (ChartProps.bool(rc, "end-marker", true)) {
            p.drawPoint(data.gammas.get(data.gammas.size() - 1), "square", style.markerSize * 1.15, color,
                    style.light ? Color.WHITE : Color.BLACK);
        }
        if (ChartProps.bool(rc, "marker-labels", false) && data.freqs.size() == data.gammas.size()) {
            Color lc = LayerSupport.color(rc, "label-color", style.textColor);
            float fs = (float) ChartProps.dbl(rc, "label-size", style.scalePx);
            int step = Math.max(1, every > 0 ? every : Math.max(1, data.gammas.size() / 5));
            String unit = ChartProps.string(rc, "freq-unit", "auto");
            java.util.List<double[]> placed = new java.util.ArrayList<>();
            int k = 0;
            for (int i = 0; i < data.gammas.size(); i += step) {
                String label = fmtFreq(data.freqs.get(i), unit);
                Complex gp = data.gammas.get(i);
                double sx = p.transform().localX(gp.re());
                double sy = p.transform().localY(gp.im());
                boolean clash = false;
                for (double[] q : placed) {
                    if (Math.hypot(sx - q[0], sy - q[1]) < fs * 5.5) {
                        clash = true;
                        break;
                    }
                }
                if (clash) {
                    continue;
                }
                placed.add(new double[]{sx, sy});
                double dy = (k++ % 2 == 0) ? -fs * 0.45 : fs * 1.1;
                p.drawTextAt(gp, label, 4, dy, "left", lc, fs);
            }
        }
        String reg = ChartProps.string(rc, "register", rc.node().name());
        if (reg != null && !reg.trim().isEmpty()) {
            model.registerPoint(reg, data.gammas.get(0));
        }
        LayerSupport.dumpPoints(rc, data.gammas, "curve");
    }

    // ------------------------------------------------------------------ data sources

    private static final class CurveData {
        final List<Complex> gammas = new ArrayList<>();
        final List<Double> freqs = new ArrayList<>();
    }

    private CurveData loadData(NTxRendererContext rc, SmithChartModel model) {
        CurveData d = new CurveData();
        String kind = ChartProps.string(rc, "kind", "z");
        List<Complex> raw = null;
        String chosenKind = kind;
        List<Complex> zd = ChartProps.complexList(rc, "z-data");
        List<Complex> yd = ChartProps.complexList(rc, "y-data");
        List<Complex> gd = ChartProps.complexList(rc, "gamma-data");
        if (!gd.isEmpty()) {
            raw = gd;
            chosenKind = "gamma";
        } else if (!zd.isEmpty()) {
            raw = zd;
            chosenKind = "z";
        } else if (!yd.isEmpty()) {
            raw = yd;
            chosenKind = "y";
        } else {
            raw = ChartProps.complexList(rc, "data");
        }
        if (!raw.isEmpty()) {
            for (Complex c : raw) {
                d.gammas.add(toGamma(c, chosenKind, model.z0));
            }
            double[] f = ChartProps.doubles(rc, "frequencies");
            if (f != null) {
                for (double x : f) {
                    d.freqs.add(x);
                }
            }
            return d;
        }

        String source = ChartProps.string(rc, "source", null);
        if (source != null) {
            loadAnalytic(rc, model, source, d);
            return d;
        }
        String csv = ChartProps.string(rc, "csv", null);
        if (csv != null && !csv.trim().isEmpty()) {
            loadCsv(rc, model, csv, chosenKind, d);
            return d;
        }
        String touch = ChartProps.string(rc, "touchstone", null);
        if (touch != null && !touch.trim().isEmpty()) {
            loadTouchstone(rc, model, touch, d);
        }
        return d;
    }

    private Complex toGamma(Complex value, String kind, double z0) {
        String k = kind == null ? "z" : kind.trim().toLowerCase(Locale.ROOT);
        switch (k) {
            case "gamma":
                return value;
            case "y":
                return SmithConversions.gammaFromY(value.mul(z0));
            case "yn":
                return SmithConversions.gammaFromY(value);
            case "zn":
                return SmithConversions.gammaFromZ(value);
            case "z":
            default:
                return SmithConversions.gammaFromZ(value.div(z0));
        }
    }

    private void loadAnalytic(NTxRendererContext rc, SmithChartModel model, String source, CurveData d) {
        String s = source.trim().toLowerCase(Locale.ROOT);
        double f0 = ChartProps.dbl(rc, "freq-start", 1e9);
        double f1 = ChartProps.dbl(rc, "freq-stop", 2e9);
        int n = Math.max(2, ChartProps.integer(rc, "freq-count", 81));
        double z0 = model.z0;
        switch (s) {
            case "rlc-series":
            case "series-rlc": {
                double r = ChartProps.dbl(rc, "r", 50);
                double l = ChartProps.dbl(rc, "l", 1e-9);
                double c = ChartProps.dbl(rc, "c", 1e-12);
                for (int i = 0; i < n; i++) {
                    double f = f0 + (f1 - f0) * i / (n - 1.0);
                    double w = 2 * Math.PI * f;
                    double x = w * l - (c > 0 ? 1.0 / (w * c) : 0);
                    d.gammas.add(SmithConversions.gammaFromZ(new Complex(r, x).div(z0)));
                    d.freqs.add(f);
                }
                break;
            }
            case "rlc-parallel":
            case "parallel-rlc": {
                double r = ChartProps.dbl(rc, "r", 50);
                double l = ChartProps.dbl(rc, "l", 1e-9);
                double c = ChartProps.dbl(rc, "c", 1e-12);
                for (int i = 0; i < n; i++) {
                    double f = f0 + (f1 - f0) * i / (n - 1.0);
                    double w = 2 * Math.PI * f;
                    double b = w * c - (l > 0 ? 1.0 / (w * l) : 0);
                    Complex y = new Complex(1.0 / r, b).mul(z0);
                    d.gammas.add(SmithConversions.gammaFromY(y));
                    d.freqs.add(f);
                }
                break;
            }
            case "line-with-load":
            case "line": {
                Complex zL = ChartProps.complex(rc, "z-l");
                if (zL == null) {
                    Complex zn = ChartProps.complex(rc, "zn-l");
                    zL = zn == null ? Complex.ONE : zn;
                } else {
                    zL = zL.div(z0);
                }
                double d0 = ChartProps.dbl(rc, "d-start", 0);
                double d1 = ChartProps.dbl(rc, "d-stop", 0.5);
                for (int i = 0; i < n; i++) {
                    double dd = d0 + (d1 - d0) * i / (n - 1.0);
                    d.gammas.add(SmithConversions.gammaFromZ(
                            net.thevpc.ntexup.extension.rf.math.TransmissionLine.zIn(zL, dd)));
                    d.freqs.add(dd);
                }
                break;
            }
            case "constant-vswr":
            case "vswr": {
                double ga = ChartProps.dbl(rc, "gamma-abs", 0.5);
                double a0 = Math.toRadians(ChartProps.dbl(rc, "phase-start", -180));
                double a1 = Math.toRadians(ChartProps.dbl(rc, "phase-stop", 180));
                for (int i = 0; i < n; i++) {
                    double a = a0 + (a1 - a0) * i / (n - 1.0);
                    d.gammas.add(Complex.polar(ga, a));
                    d.freqs.add(Math.toDegrees(a));
                }
                break;
            }
            default:
                break;
        }
    }

    private NPath resolveDataPath(NTxRendererContext rc, String path) {
        NPath p = NPath.of(path);
        if (p.isAbsolute()) {
            return p;
        }
        if (p.exists()) {
            return p;
        }
        java.util.List<NPath> bases = new java.util.ArrayList<>();
        try {
            NPath nodeSource = rc.node().source().path().orNull();
            if (nodeSource != null) {
                bases.add(nodeSource.parent());
            }
        } catch (Exception ignored) {
        }
        try {
            NPath docSource = rc.compiledDocument().source().path().orNull();
            if (docSource != null) {
                bases.add(docSource.parent());
            }
        } catch (Exception ignored) {
        }
        try {
            NPath docSource = rc.compiledDocument().document().source().path().orNull();
            if (docSource != null) {
                bases.add(docSource.parent());
            }
        } catch (Exception ignored) {
        }
        try {
            NPath docSource = rc.compiledDocument().sourceMonitor().path().orNull();
            if (docSource != null) {
                bases.add(docSource.parent());
            }
        } catch (Exception ignored) {
        }
        try {
            NPath docSource = rc.sourceMonitor().path().orNull();
            if (docSource != null) {
                bases.add(docSource.parent());
            }
        } catch (Exception ignored) {
        }
        for (NPath base : bases) {
            NPath candidate = base.resolve(path);
            if (candidate.exists()) {
                return candidate;
            }
            candidate = base.resolve("../" + path);
            if (candidate.exists()) {
                return candidate;
            }
        }
        return rc.resolvePath(NElement.of(path));
    }

    private void loadCsv(NTxRendererContext rc, SmithChartModel model, String path, String kind, CurveData d) {
        try {
            NPath p = resolveDataPath(rc, path);
            String text = p.readString();
            String delim = ChartProps.string(rc, "delimiter", ",");
            for (String line : text.split("\\R")) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("#") || t.startsWith("!") || t.startsWith("%")) {
                    continue;
                }
                String[] cols = t.split(java.util.regex.Pattern.quote(delim));
                if (cols.length < 2) {
                    continue;
                }
                try {
                    double re = Double.parseDouble(cols[0].trim());
                    double im = Double.parseDouble(cols[1].trim());
                    d.gammas.add(toGamma(new Complex(re, im), kind, model.z0));
                    if (cols.length >= 3) {
                        try {
                            d.freqs.add(Double.parseDouble(cols[2].trim()));
                        } catch (NumberFormatException ignored) {
                        }
                    }
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (Exception ex) {
            rc.log(net.thevpc.nuts.text.NMsg.ofC("smith-curve: unable to read CSV %s: %s", path, ex).asWarning(),
                    rc.source());
        }
    }

    private void loadTouchstone(NTxRendererContext rc, SmithChartModel model, String path, CurveData d) {
        try {
            NPath p = resolveDataPath(rc, path);
            String text = p.readString();
            double freqScale = 1e9;
            String fmt = "RI";
            double refZ = model.z0;
            String parameter = ChartProps.string(rc, "parameter", "S11");
            boolean s22 = "S22".equalsIgnoreCase(parameter) || "S22".equalsIgnoreCase(parameter.trim());
            for (String line : text.split("\\R")) {
                String t = line.trim();
                if (t.isEmpty() || t.startsWith("!")) {
                    continue;
                }
                if (t.startsWith("#")) {
                    String[] tok = t.substring(1).trim().toUpperCase(Locale.ROOT).split("\\s+");
                    for (int i = 0; i < tok.length; i++) {
                        switch (tok[i]) {
                            case "HZ":
                                freqScale = 1;
                                break;
                            case "KHZ":
                                freqScale = 1e3;
                                break;
                            case "MHZ":
                                freqScale = 1e6;
                                break;
                            case "GHZ":
                                freqScale = 1e9;
                                break;
                            case "MA":
                                fmt = "MA";
                                break;
                            case "DB":
                                fmt = "DB";
                                break;
                            case "RI":
                                fmt = "RI";
                                break;
                            case "R":
                                if (i + 1 < tok.length) {
                                    try {
                                        refZ = Double.parseDouble(tok[i + 1]);
                                    } catch (NumberFormatException ignored) {
                                    }
                                }
                                break;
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
                    int col = s22 ? (c.length >= 9 ? 7 : 3) : 1;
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
                    Complex gamma = s;
                    if (ChartProps.bool(rc, "renormalize", true) && Math.abs(refZ - model.z0) > 1e-9) {
                        Complex zAbs = new Complex(refZ, 0).mul(Complex.ONE.add(s).div(Complex.ONE.sub(s)));
                        gamma = SmithConversions.gammaFromZ(zAbs.div(model.z0));
                    }
                    d.gammas.add(gamma);
                    d.freqs.add(f);
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (Exception ex) {
            rc.log(net.thevpc.nuts.text.NMsg.ofC("smith-curve: unable to read Touchstone %s: %s", path, ex).asWarning(),
                    rc.source());
        }
    }

    // ------------------------------------------------------------------ smoothing / colors

    private List<Complex> smooth(List<Complex> pts) {
        if (pts.size() < 3) {
            return pts;
        }
        List<Complex> out = new ArrayList<>();
        int sub = 16;
        for (int i = 0; i < pts.size() - 1; i++) {
            Complex p0 = pts.get(Math.max(0, i - 1));
            Complex p1 = pts.get(i);
            Complex p2 = pts.get(i + 1);
            Complex p3 = pts.get(Math.min(pts.size() - 1, i + 2));
            int start = i == 0 ? 0 : 1;
            for (int k = start; k <= sub; k++) {
                double t = k / (double) sub;
                double t2 = t * t;
                double t3 = t2 * t;
                double x = 0.5 * ((2 * p1.re()) + (-p0.re() + p2.re()) * t
                        + (2 * p0.re() - 5 * p1.re() + 4 * p2.re() - p3.re()) * t2
                        + (-p0.re() + 3 * p1.re() - 3 * p2.re() + p3.re()) * t3);
                double y = 0.5 * ((2 * p1.im()) + (-p0.im() + p2.im()) * t
                        + (2 * p0.im() - 5 * p1.im() + 4 * p2.im() - p3.im()) * t2
                        + (-p0.im() + 3 * p1.im() - 3 * p2.im() + p3.im()) * t3);
                out.add(new Complex(x, y));
            }
        }
        return out;
    }

    private static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t),
                (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t)
        );
    }

    private static String fmtFreq(double f, String unit) {
        if (unit == null || unit.trim().isEmpty() || "auto".equalsIgnoreCase(unit)) {
            if (Math.abs(f) >= 1e9) {
                return String.format(Locale.ROOT, "%.3g GHz", f / 1e9);
            }
            if (Math.abs(f) >= 1e6) {
                return String.format(Locale.ROOT, "%.3g MHz", f / 1e6);
            }
            if (Math.abs(f) >= 1e3) {
                return String.format(Locale.ROOT, "%.3g kHz", f / 1e3);
            }
            return String.format(Locale.ROOT, "%.3g Hz", f);
        }
        return String.format(Locale.ROOT, "%.4g %s", f, unit);
    }
}
