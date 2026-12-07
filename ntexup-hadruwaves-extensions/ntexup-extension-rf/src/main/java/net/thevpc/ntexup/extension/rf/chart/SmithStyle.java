package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.api.renderer.NTxRendererContext;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Stroke;

/**
 * Resolved visual style of a Smith chart. Every value comes from a property
 * (through the ntexup style system) with a theme-dependent default.
 */
public final class SmithStyle {

    public final boolean light;
    public final Color background;
    public final Color outerColor;
    public final Color rColor;
    public final Color xColor;
    public final Color gColor;
    public final Color bColor;
    public final Color labelColor;
    public final Color scaleColor;
    public final Color axisColor;
    public final Color textColor;
    public final Color pointColor;
    public final Color curveColor;
    public final Color highlightColor;
    public final Color accentColor;
    public final Color mutedColor;
    public final Color auxiliaryColor;
    public final Color forbiddenColor;
    public final float outerWidth;
    public final float gridWidth;
    public final float highlightWidth;
    public final float curveWidth;
    public final float fontPx;
    public final float labelPx;
    public final float scalePx;
    public final float markerSize;
    public final float dashLength;

    private SmithStyle(Builder b) {
        this.light = b.light;
        this.background = b.background;
        this.outerColor = b.outerColor;
        this.rColor = b.rColor;
        this.xColor = b.xColor;
        this.gColor = b.gColor;
        this.bColor = b.bColor;
        this.labelColor = b.labelColor;
        this.scaleColor = b.scaleColor;
        this.axisColor = b.axisColor;
        this.textColor = b.textColor;
        this.pointColor = b.pointColor;
        this.curveColor = b.curveColor;
        this.highlightColor = b.highlightColor;
        this.accentColor = b.accentColor;
        this.mutedColor = b.mutedColor;
        this.auxiliaryColor = b.auxiliaryColor;
        this.forbiddenColor = b.forbiddenColor;
        this.outerWidth = b.outerWidth;
        this.gridWidth = b.gridWidth;
        this.highlightWidth = b.highlightWidth;
        this.curveWidth = b.curveWidth;
        this.fontPx = b.fontPx;
        this.labelPx = b.labelPx;
        this.scalePx = b.scalePx;
        this.markerSize = b.markerSize;
        this.dashLength = b.dashLength;
    }

    public static SmithStyle of(NTxRendererContext ctx) {
        String theme = ChartProps.theme(ctx);
        boolean light = !"dark".equalsIgnoreCase(theme);
        Builder b = new Builder();
        b.light = light;
        // light palette (default, because the course slides are on a white page)
        Color L_BG = new Color(0xFFFFFF);
        Color L_OUTER = new Color(0x263238);
        Color L_R = new Color(0x546E7A);
        Color L_X = new Color(0x78909C);
        Color L_G = new Color(0x1565C0);
        Color L_B = new Color(0x42A5F5);
        Color L_LABEL = new Color(0x37474F);
        Color L_SCALE = new Color(0x546E7A);
        Color L_AXIS = new Color(0x90A4AE);
        Color L_TEXT = new Color(0x263238);
        Color L_POINT = new Color(0xD32F2F);
        Color L_CURVE = new Color(0x1565C0);
        Color L_HIGHLIGHT = new Color(0xF57C00);
        Color L_ACCENT = new Color(0x00897B);
        Color L_MUTED = new Color(0xB0BEC5);
        Color L_AUX = new Color(0x8E24AA);
        Color L_FORBIDDEN = new Color(0xE57373);
        // dark palette (original RF-instrument look)
        Color D_BG = new Color(0x0F121C);
        Color D_OUTER = new Color(0xDCE6F5);
        Color D_R = new Color(0x78909C);
        Color D_X = new Color(0x546E7A);
        Color D_G = new Color(0x64B5F6);
        Color D_B = new Color(0x4DD0E1);
        Color D_LABEL = new Color(0xB0BEC5);
        Color D_SCALE = new Color(0x90A4AE);
        Color D_AXIS = new Color(0x546E7A);
        Color D_TEXT = new Color(0xECEFF1);
        Color D_POINT = new Color(0xFFD700);
        Color D_CURVE = new Color(0x64B5F6);
        Color D_HIGHLIGHT = new Color(0xFF9800);
        Color D_ACCENT = new Color(0x4DD0E1);
        Color D_MUTED = new Color(0x546E7A);
        Color D_AUX = new Color(0xCE93D8);
        Color D_FORBIDDEN = new Color(0xB71C1C);

        b.background = ChartProps.color(ctx, "bg", D_BG, L_BG);
        b.outerColor = ChartProps.color(ctx, "outer-color", D_OUTER, L_OUTER);
        b.rColor = ChartProps.color(ctx, "r-color", D_R, L_R);
        b.xColor = ChartProps.color(ctx, "x-color", D_X, L_X);
        b.gColor = ChartProps.color(ctx, "g-color", D_G, L_G);
        b.bColor = ChartProps.color(ctx, "b-color", D_B, L_B);
        b.labelColor = ChartProps.color(ctx, "label-color", D_LABEL, L_LABEL);
        b.scaleColor = ChartProps.color(ctx, "scale-color", D_SCALE, L_SCALE);
        b.axisColor = ChartProps.color(ctx, "axis-color", D_AXIS, L_AXIS);
        b.textColor = ChartProps.color(ctx, "text-color", D_TEXT, L_TEXT);
        b.pointColor = ChartProps.color(ctx, "point-color", D_POINT, L_POINT);
        b.curveColor = ChartProps.color(ctx, "curve-color", D_CURVE, L_CURVE);
        b.highlightColor = ChartProps.color(ctx, "highlight-color", D_HIGHLIGHT, L_HIGHLIGHT);
        b.accentColor = ChartProps.color(ctx, "accent-color", D_ACCENT, L_ACCENT);
        b.mutedColor = ChartProps.color(ctx, "muted-color", D_MUTED, L_MUTED);
        b.auxiliaryColor = ChartProps.color(ctx, "auxiliary-color", D_AUX, L_AUX);
        b.forbiddenColor = ChartProps.color(ctx, "forbidden-color", D_FORBIDDEN, L_FORBIDDEN);

        b.outerWidth = (float) ChartProps.dbl(ctx, "outer-width", 1.6);
        b.gridWidth = (float) ChartProps.dbl(ctx, "grid-width", 0.8);
        b.highlightWidth = (float) ChartProps.dbl(ctx, "highlight-width", 2.4);
        b.curveWidth = (float) ChartProps.dbl(ctx, "curve-width", 1.8);
        double fs = ChartProps.fontSize(ctx, 10.0);
        b.fontPx = (float) fs;
        b.labelPx = (float) ChartProps.dbl(ctx, "label-size", Math.max(9.5, Math.min(13, fs * 0.90)));
        b.scalePx = (float) ChartProps.dbl(ctx, "scale-size", Math.max(8.5, Math.min(12, fs * 0.75)));
        b.markerSize = (float) ChartProps.dbl(ctx, "marker-size", Math.max(3, fs * 0.38));
        b.dashLength = (float) ChartProps.dbl(ctx, "dash-length", 5.0);
        return new SmithStyle(b);
    }

    public Stroke stroke(float width) {
        return new BasicStroke(Math.max(0.2f, width), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    public Stroke dashed(float width) {
        return new BasicStroke(Math.max(0.2f, width), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND,
                10f, new float[]{dashLength, dashLength * 0.8f}, 0f);
    }

    private static final class Builder {
        boolean light;
        Color background, outerColor, rColor, xColor, gColor, bColor, labelColor, scaleColor,
                axisColor, textColor, pointColor, curveColor, highlightColor, accentColor,
                mutedColor, auxiliaryColor, forbiddenColor;
        float outerWidth, gridWidth, highlightWidth, curveWidth, fontPx, labelPx, scalePx,
                markerSize, dashLength;
    }
}
