package net.thevpc.ntexup.extension.rf.plot;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.renderer.NTxGraphics;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

/**
 * Small rectangular-plot helper shared by the RF components (standing wave,
 * S-parameters, path loss, efficiency, ...). It uses only lines, polylines and
 * text, so it works on every ntexup backend.
 */
public class RectPlot {

    public static final class Series {
        public final String name;
        public final double[] xs;
        public final double[] ys;
        public final Color color;
        public final float width;
        public final boolean dashed;
        public final boolean markers;

        public Series(String name, double[] xs, double[] ys, Color color, float width,
                      boolean dashed, boolean markers) {
            this.name = name;
            this.xs = xs;
            this.ys = ys;
            this.color = color;
            this.width = width;
            this.dashed = dashed;
            this.markers = markers;
        }
    }

    private final NTxRendererContext ctx;
    private final NTxBounds2D bounds;
    private final SmithStyle style;
    private final NTxGraphics g;
    private final List<Series> series = new ArrayList<>();
    private String title;
    private String xLabel;
    private String yLabel;
    private double xMin = Double.NaN;
    private double xMax = Double.NaN;
    private double yMin = Double.NaN;
    private double yMax = Double.NaN;
    private boolean autoRange = true;
    private boolean showLegend = true;
    private boolean showGrid = true;
    private int xTicks = 5;
    private int yTicks = 5;
    private double leftMargin = 50;
    private double rightMargin = 12;
    private double topMargin = 36;
    private double bottomMargin = 38;

    public RectPlot(NTxRendererContext ctx, NTxBounds2D bounds) {
        this.ctx = ctx;
        this.bounds = bounds;
        this.style = SmithStyle.of(ctx);
        this.g = ctx.graphics();
    }

    public RectPlot title(String title) {
        this.title = title;
        return this;
    }

    public RectPlot xLabel(String xLabel) {
        this.xLabel = xLabel;
        return this;
    }

    public RectPlot yLabel(String yLabel) {
        this.yLabel = yLabel;
        return this;
    }

    public RectPlot rangeX(double min, double max) {
        this.xMin = min;
        this.xMax = max;
        this.autoRange = false;
        return this;
    }

    public RectPlot rangeY(double min, double max) {
        this.yMin = min;
        this.yMax = max;
        this.autoRange = false;
        return this;
    }

    public RectPlot legend(boolean show) {
        this.showLegend = show;
        return this;
    }

    public RectPlot grid(boolean show) {
        this.showGrid = show;
        return this;
    }

    public RectPlot margins(double left, double right, double top, double bottom) {
        this.leftMargin = left;
        this.rightMargin = right;
        this.topMargin = top;
        this.bottomMargin = bottom;
        return this;
    }

    public RectPlot add(String name, double[] xs, double[] ys, Color color, float width,
                        boolean dashed, boolean markers) {
        if (xs != null && ys != null && xs.length > 0) {
            series.add(new Series(name, xs, ys, color, width, dashed, markers));
        }
        return this;
    }

    public void draw() {
        if (bounds.widthX() <= 20 || bounds.widthY() <= 20) {
            return;
        }
        Color bg = ChartProps.color(ctx, "bg", new Color(0x0F121C), new Color(0xFFFFFF));
        if (bg != null) {
            g.setPaint(bg);
            g.fillRect(bounds.minX(), bounds.minY(), bounds.widthX(), bounds.widthY());
        }
        double x0 = bounds.minX() + leftMargin;
        double x1 = bounds.maxX() - rightMargin;
        double y0 = bounds.minY() + topMargin;
        double y1 = bounds.maxY() - bottomMargin;
        if (x1 <= x0 + 5 || y1 <= y0 + 5) {
            return;
        }
        if (Double.isNaN(xMin) || Double.isNaN(xMax)) {
            computeRanges();
        }
        if (!(xMax > xMin)) {
            xMax = xMin + 1;
        }
        if (!(yMax > yMin)) {
            yMax = yMin + 1;
        }
        Color axis = style.axisColor;
        Color grid = ChartProps.alpha(style.mutedColor, 90);
        Color text = style.textColor;
        float fs = Math.max(9.5f, Math.min(style.labelPx, (float) Math.max(9.5, (y1 - y0) / 14.0)));

        if (title != null && !title.trim().isEmpty()) {
            float tfs = style.fontPx * 0.95f;
            g.setFont(font(Font.BOLD, tfs));
            g.setPaint(text);
            g.drawString(title, bounds.minX() + 4, bounds.minY() + tfs + 2);
        }
        // axes
        g.setPaint(axis);
        g.setStroke(new BasicStroke(1.0f));
        g.drawLine(x0, y1, x1, y1);
        g.drawLine(x0, y0, x0, y1);

        // grid + ticks
        g.setFont(font(Font.PLAIN, fs * 0.95f));
        for (int i = 0; i <= xTicks; i++) {
            double xv = xMin + (xMax - xMin) * i / xTicks;
            double px = mapX(xv, x0, x1);
            if (showGrid) {
                g.setPaint(grid);
                g.setStroke(new BasicStroke(0.6f));
                g.drawLine(px, y0, px, y1);
            }
            g.setPaint(axis);
            g.setStroke(new BasicStroke(0.8f));
            g.drawLine(px, y1, px, y1 + 3);
            g.setPaint(text);
            String s = fmt(xv);
            double w = g.getFontMetrics().stringWidth(s);
            double tx = px - w / 2.0;
            tx = Math.max(bounds.minX() + 1, Math.min(tx, bounds.maxX() - 1 - w));
            g.drawString(s, (float) tx, y1 + fs + 4);
        }
        for (int i = 0; i <= yTicks; i++) {
            double yv = yMin + (yMax - yMin) * i / yTicks;
            double py = mapY(yv, y0, y1);
            if (showGrid) {
                g.setPaint(grid);
                g.setStroke(new BasicStroke(0.6f));
                g.drawLine(x0, py, x1, py);
            }
            g.setPaint(axis);
            g.setStroke(new BasicStroke(0.8f));
            g.drawLine(x0 - 3, py, x0, py);
            g.setPaint(text);
            String s = fmt(yv);
            double w = g.getFontMetrics().stringWidth(s);
            g.drawString(s, x0 - 5 - w, py + fs * 0.35);
        }
        if (xLabel != null && !xLabel.isEmpty()) {
            g.setFont(font(Font.PLAIN, fs));
            g.setPaint(text);
            double w = g.getFontMetrics().stringWidth(xLabel);
            g.drawString(xLabel, (x0 + x1) / 2.0 - w / 2.0, y1 + fs * 2.4);
        }
        if (yLabel != null && !yLabel.isEmpty()) {
            g.setFont(font(Font.PLAIN, fs));
            g.setPaint(text);
            double w = g.getFontMetrics().stringWidth(yLabel);
            g.drawString(yLabel, x1 - w, y0 - fs * 0.35);
        }

        // series
        double[] xs = new double[2];
        double[] ys = new double[2];
        for (Series s : series) {
            int n = Math.min(s.xs.length, s.ys.length);
            double[] px = new double[n];
            double[] py = new double[n];
            for (int i = 0; i < n; i++) {
                px[i] = mapX(s.xs[i], x0, x1);
                py[i] = mapY(s.ys[i], y0, y1);
            }
            g.setPaint(s.color);
            g.setStroke(s.dashed
                    ? new BasicStroke(s.width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10f,
                    new float[]{5, 4}, 0)
                    : new BasicStroke(s.width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawPolyline(px, py, n);
            if (s.markers) {
                for (int i = 0; i < n; i += Math.max(1, n / 20)) {
                    g.fillOval(px[i] - 2, py[i] - 2, 4, 4);
                }
            }
        }

        // legend
        if (showLegend && !series.isEmpty()) {
            double lx = x1 - 110;
            double ly = y0 + fs * 0.4;
            g.setFont(font(Font.PLAIN, fs * 0.82f));
            for (Series s : series) {
                if (s.name == null || s.name.isEmpty()) {
                    continue;
                }
                g.setPaint(s.color);
                g.setStroke(new BasicStroke(s.width));
                g.drawLine(lx, ly, lx + 18, ly);
                g.setPaint(text);
                g.drawString(s.name, lx + 22, ly + fs * 0.35);
                ly += fs * 1.15;
            }
        }
    }

    private void computeRanges() {
        double x0 = Double.POSITIVE_INFINITY;
        double x1 = Double.NEGATIVE_INFINITY;
        double y0 = Double.POSITIVE_INFINITY;
        double y1 = Double.NEGATIVE_INFINITY;
        for (Series s : series) {
            for (double x : s.xs) {
                if (Double.isFinite(x)) {
                    x0 = Math.min(x0, x);
                    x1 = Math.max(x1, x);
                }
            }
            for (double y : s.ys) {
                if (Double.isFinite(y)) {
                    y0 = Math.min(y0, y);
                    y1 = Math.max(y1, y);
                }
            }
        }
        if (!Double.isFinite(x0)) {
            x0 = 0;
            x1 = 1;
        }
        if (!Double.isFinite(y0)) {
            y0 = 0;
            y1 = 1;
        }
        double xPad = (x1 - x0) * 0.02;
        double yPad = (y1 - y0) * 0.08;
        if (xPad == 0) {
            xPad = 0.5;
        }
        if (yPad == 0) {
            yPad = 0.5;
        }
        if (Double.isNaN(xMin)) {
            xMin = x0 - xPad;
            xMax = x1 + xPad;
        }
        if (Double.isNaN(yMin)) {
            yMin = y0 - yPad;
            yMax = y1 + yPad;
        }
    }

    private double mapX(double x, double x0, double x1) {
        return x0 + (x - xMin) / (xMax - xMin) * (x1 - x0);
    }

    private double mapY(double y, double y0, double y1) {
        return y1 - (y - yMin) / (yMax - yMin) * (y1 - y0);
    }

    private Font font(int style, float size) {
        return new Font(ChartProps.string(ctx, "font-family", "SansSerif"), style,
                (int) Math.max(6, Math.round(size)));
    }

    public static String fmt(double v) {
        if (Math.abs(v) < 1e-12) {
            return "0";
        }
        if (v == Math.rint(v) && Math.abs(v) < 1e6) {
            return String.valueOf((long) v);
        }
        return String.format(java.util.Locale.ROOT, "%.3g", v);
    }
}
