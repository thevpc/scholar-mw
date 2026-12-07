package net.thevpc.ntexup.extension.rf.scenario;

import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.CircleGeometry;
import net.thevpc.ntexup.extension.rf.chart.ComplexLiteral;
import net.thevpc.ntexup.extension.rf.chart.SmithChartModel;
import net.thevpc.ntexup.extension.rf.chart.SmithChartPainter;
import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.chart.SmithStyle;
import net.thevpc.ntexup.extension.rf.chart.SmithTransform;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.Color;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Renders a {@link ScenarioModel} as a chart + narration panel.
 *
 * <p>Print mode draws every step in its final state with numbered badges; live
 * mode derives a pure {@code (step, progress)} from the shared page clock.</p>
 */
public class ScenarioRenderer {

    private final NTxRendererContext ctx;
    private final ScenarioModel model;
    private final SmithStyle style;
    private final SmithChartModel chart;
    private final SmithChartPainter painter;
    private final NTxBounds2D bounds;
    private final NTxBounds2D chartArea;
    private final boolean panel;
    private final NTxBounds2D panelArea;
    private final boolean print;

    public ScenarioRenderer(NTxRendererContext ctx, ScenarioModel model) {
        this.ctx = ctx;
        this.model = model;
        this.style = SmithStyle.of(ctx);
        this.bounds = ctx.selfBounds2D();
        this.print = ctx.isPrint();
        boolean wantPanel = ChartProps.bool(ctx, "panel", bounds.widthX() >= 460);
        double pw = ChartProps.dbl(ctx, "panel-width", 0.36) * bounds.widthX();
        pw = Math.min(260, Math.max(0, pw));
        if (!wantPanel || pw > bounds.widthX() - 140) {
            pw = 0;
        }
        this.panel = pw > 0;
        double chartW = bounds.widthX() - pw;
        this.panelArea = panel
                ? NTxBounds2D.ofWidth(bounds.minX() + chartW, bounds.minY(), pw, bounds.widthY())
                : NTxBounds2D.ofWidth(bounds.minX(), bounds.minY(), 0, 0);
        double size = Math.max(20, Math.min(chartW, bounds.widthY()));
        double cx = bounds.minX() + chartW / 2.0;
        double cy = bounds.minY() + bounds.widthY() / 2.0;
        this.chartArea = NTxBounds2D.ofWidth(cx - size / 2.0, cy - size / 2.0, size, size);
        this.chart = SmithChartModel.create(ctx, chartArea).withoutTitle();
        this.painter = new SmithChartPainter(ctx, chart, style);
    }

    public SmithChartModel chartModel() {
        return chart;
    }

    public void render() {
        if (bounds.widthX() <= 20 || bounds.widthY() <= 20) {
            return;
        }
        drawPanelBackground();
        painter.drawBackground();
        painter.drawGrid();
        painter.drawOuterScales();
        painter.drawVswrScale();

        State state = computeState();
        drawItems(state);
        drawPanel(state);
        if (!panel) {
            drawCaption(state);
        }
        dump(state);
        if (state.animating) {
            ctx.requestAnimationFrame(true);
        }
    }

    // ------------------------------------------------------------------ state

    private static final class State {
        int step = 1;
        double progress = 1;
        boolean animating;
        boolean finished;
    }

    private State computeState() {
        State s = new State();
        int n = model.stepCount();
        double stepProp = ChartProps.dbl(ctx, "step", 0);
        double progressProp = ChartProps.dbl(ctx, "progress", Double.NaN);
        boolean animate = ChartProps.bool(ctx, "animate", true);
        double speed = Math.max(0.05, ChartProps.dbl(ctx, "speed", 1.0));
        boolean loop = ChartProps.bool(ctx, "loop", model.loopByDefault);
        double pause = Math.max(0, ChartProps.dbl(ctx, "pause-between", 0.25));

        if (print || stepProp > 0 || !Double.isNaN(progressProp)) {
            s.step = stepProp > 0 ? clamp((int) Math.round(stepProp), 1, n) : n;
            s.progress = !Double.isNaN(progressProp) ? clamp(progressProp, 0, 1) : 1;
            s.animating = false;
            s.finished = true;
            return s;
        }
        if (animate && ctx.isAnimate() && ctx.isPageShowing()) {
            double total = model.totalDuration(pause);
            double elapsed = ctx.pageElapsedSeconds() * speed;
            double t = loop ? elapsed % total : Math.min(elapsed, total);
            s.animating = true;
            double acc = 0;
            s.step = n;
            s.progress = 1;
            for (int i = 0; i < model.steps.size(); i++) {
                double dur = model.steps.get(i).durationSeconds();
                if (t < acc + dur) {
                    s.step = i + 1;
                    s.progress = (t - acc) / dur;
                    break;
                }
                acc += dur;
                if (i < model.steps.size() - 1 && t < acc + pause) {
                    s.step = i + 1;
                    s.progress = 1;
                    break;
                }
                if (i < model.steps.size() - 1) {
                    acc += pause;
                }
            }
            s.finished = !loop && elapsed >= total;
            s.animating = !s.finished || loop;
            return s;
        }
        // static preview / dump / editor: final state
        s.step = n;
        s.progress = 1;
        s.animating = false;
        s.finished = true;
        return s;
    }

    // ------------------------------------------------------------------ items

    private void drawItems(State state) {
        for (ScenarioItem item : model.items) {
            if (item.step > state.step) {
                continue;
            }
            double f = 1.0;
            if (item.step == state.step && item.progressive && state.progress < 1) {
                f = Math.max(0, Math.min(1, state.progress));
            }
            if (f <= 0) {
                continue;
            }
            drawItem(item, f, state);
        }
    }

    private void drawItem(ScenarioItem item, double f, State state) {
        Color color = colorOf(item.color);
        switch (item.kind) {
            case POINT: {
                if (item.a == null || !item.a.isFinite()) {
                    return;
                }
                double size = style.markerSize * (1.0 + 0.35 * Math.max(0, f - 0.5));
                String marker = item.marker == null ? "circle" : item.marker;
                painter.drawPoint(item.a, marker, size, color, style.light ? Color.WHITE : Color.BLACK);
                if (item.label != null && f > 0.35) {
                    painter.drawTextAt(item.labelAt == null ? item.a : item.labelAt, item.label,
                            item.labelDx, item.labelDy, item.align,
                            style.textColor, style.labelPx);
                }
                if (item.badge && (print || ChartProps.bool(ctx, "show-badges", false))) {
                    drawBadge(item.labelAt == null ? item.a : item.labelAt, item.step);
                }
                break;
            }
            case ARC: {
                if (item.a == null || item.b == null || !(item.radius > 0)) {
                    return;
                }
                double a1 = CircleGeometry.angleOf(item.cx, item.cy, item.a);
                double a2 = CircleGeometry.angleOf(item.cx, item.cy, item.b);
                CircleGeometry.Arc full = CircleGeometry.arcBetween(a1, a2, item.direction);
                double sweep = full.sweep * f;
                boolean arrow = item.arrow && f > 0.85;
                painter.drawArc(item.cx, item.cy, item.radius, full.thetaStart, sweep,
                        color, style.highlightWidth, item.dashed, arrow, chart.gammaMax);
                if (item.label != null && f > 0.55) {
                    Complex end = CircleGeometry.pointOnArc(item.cx, item.cy, item.radius, full, f);
                    painter.drawTextAt(end, item.label, item.labelDx, item.labelDy, item.align,
                            style.textColor, style.labelPx);
                }
                if (item.badge && (print || ChartProps.bool(ctx, "show-badges", false))) {
                    Complex end = CircleGeometry.pointOnArc(item.cx, item.cy, item.radius, full, f);
                    drawBadge(end, item.step);
                }
                break;
            }
            case CIRCLE: {
                if (!(item.radius > 0)) {
                    return;
                }
                painter.drawCircleClipped(item.cx, item.cy, item.radius, color,
                        item.dashed ? style.gridWidth * 1.2f : style.highlightWidth,
                        item.dashed, chart.gammaMax);
                if (item.label != null && f > 0.5) {
                    painter.drawTextAt(item.labelAt == null ? new Complex(item.cx, item.cy) : item.labelAt,
                            item.label, item.labelDx, item.labelDy, item.align,
                            style.textColor, style.labelPx);
                }
                break;
            }
            case LINE: {
                if (item.a == null || item.b == null) {
                    return;
                }
                Complex b = new Complex(
                        item.a.re() + (item.b.re() - item.a.re()) * f,
                        item.a.im() + (item.b.im() - item.a.im()) * f);
                painter.drawLine(item.a, b, color, style.highlightWidth, item.dashed);
                if (item.label != null && f > 0.6) {
                    painter.drawTextAt(b, item.label, item.labelDx, item.labelDy, item.align,
                            style.textColor, style.labelPx);
                }
                break;
            }
            case TEXT: {
                if (item.label != null && f > 0.35) {
                    painter.drawTextAt(item.a, item.label, item.labelDx, item.labelDy, item.align,
                            color, style.labelPx);
                }
                break;
            }
            case PATH: {
                if (item.path == null || item.path.size() < 2) {
                    return;
                }
                int n = Math.max(2, (int) Math.ceil(item.path.size() * f));
                painter.drawPolyline(item.path.subList(0, Math.min(item.path.size(), n)),
                        color, style.curveWidth, item.dashed, item.arrow && f > 0.9);
                break;
            }
            case REGION: {
                if (!(item.radius > 0)) {
                    return;
                }
                Color c = ChartProps.alpha(color, (int) (70 * Math.min(1, f * 2)));
                painter.drawRegion(new SmithCircles.Circle(item.cx, item.cy, item.radius), c);
                break;
            }
            case TRACE: {
                if (!(item.radius > 0)) {
                    return;
                }
                double sweep = item.sweep * f;
                painter.drawArc(item.cx, item.cy, item.radius, item.theta0, sweep,
                        color, style.highlightWidth, false, false, chart.gammaMax);
                Complex p = CircleGeometry.pointOnArc(item.cx, item.cy, item.radius,
                        new CircleGeometry.Arc(item.theta0, item.sweep), f);
                painter.drawPoint(p, "dot", style.markerSize * 1.2, color,
                        style.light ? Color.WHITE : Color.BLACK);
                if (item.label != null && f > 0.1) {
                    painter.drawTextAt(p, item.label, item.labelDx, item.labelDy, item.align,
                            style.textColor, style.labelPx);
                }
                break;
            }
            default:
                break;
        }
    }

    private void drawBadge(Complex at, int number) {
        SmithTransform t = chart.transform;
        double x = t.localX(at.re());
        double y = t.localY(at.im());
        double r = Math.max(5, style.labelPx * 0.72);
        ctx.graphics().setPaint(style.highlightColor);
        ctx.graphics().fillOval(x - r, y - r, 2 * r, 2 * r);
        ctx.graphics().setPaint(style.light ? Color.WHITE : Color.BLACK);
        ctx.graphics().setFont(new Font(ChartProps.string(ctx, "font-family", "SansSerif"),
                Font.BOLD, (int) Math.max(6, r * 1.2)));
        String s = String.valueOf(number);
        double w = ctx.graphics().getFontMetrics().stringWidth(s);
        ctx.graphics().drawString(s, x - w / 2.0, y + r * 0.45);
    }

    // ------------------------------------------------------------------ panel

    private void drawPanelBackground() {
        if (!panel) {
            return;
        }
        Color bg = ChartProps.color(ctx, "panel-bg",
                new Color(0x171D2B), new Color(0xF7F9FC));
        ctx.graphics().setPaint(bg);
        ctx.graphics().fillRect(panelArea.minX(), panelArea.minY(),
                panelArea.widthX(), panelArea.widthY());
        ctx.graphics().setPaint(ChartProps.alpha(style.mutedColor, 120));
        ctx.graphics().setStroke(style.stroke(0.8f));
        ctx.graphics().drawLine(panelArea.minX(), panelArea.minY(),
                panelArea.minX(), panelArea.minY() + panelArea.widthY());
    }

    private void drawPanel(State state) {
        if (!panel) {
            return;
        }
        double x = panelArea.minX() + 10;
        double w = panelArea.widthX() - 20;
        double y = panelArea.minY() + 8;
        double font = Math.max(9, ChartProps.dbl(ctx, "panel-font-size",
                Math.min(12, Math.max(10, style.fontPx))));
        font = Math.min(font, panelArea.widthX() / 14);
        if (!model.title.isEmpty()) {
            ctx.graphics().setFont(new Font(fontFamily(), Font.BOLD, (int) Math.round(font * 1.15)));
            ctx.graphics().setPaint(style.textColor);
            ctx.graphics().drawString(model.title, x, y + font);
            y += font * 1.5;
        }
        if (!model.subtitle.isEmpty()) {
            ctx.graphics().setFont(new Font(fontFamily(), Font.PLAIN, (int) Math.round(font * 0.82)));
            ctx.graphics().setPaint(style.mutedColor);
            for (String line : wrap(model.subtitle, w, (int) Math.round(font * 0.82))) {
                ctx.graphics().drawString(line, x, y + font * 0.85);
                y += font * 1.05;
            }
            y += 4;
        }
        double lineH = font * 1.12;
        for (ScenarioStep step : model.steps) {
            boolean current = step.index() == state.step;
            boolean future = step.index() > state.step;
            Color c = current ? style.highlightColor : future ? ChartProps.alpha(style.mutedColor, 150)
                    : style.accentColor;
            double rr = Math.max(4, font * 0.55);
            double cy = y + lineH * 0.45;
            if (current) {
                ctx.graphics().setPaint(ChartProps.alpha(style.highlightColor, 30));
                ctx.graphics().fillRoundRect(x - 4, y - 2, w + 8, lineH * 2.2, 6, 6);
            }
            ctx.graphics().setPaint(c);
            ctx.graphics().fillOval(x, cy - rr, 2 * rr, 2 * rr);
            ctx.graphics().setPaint(style.light ? Color.WHITE : Color.BLACK);
            ctx.graphics().setFont(new Font(fontFamily(), Font.BOLD, (int) Math.max(5, rr * 1.1)));
            String num = String.valueOf(step.index());
            double nw = ctx.graphics().getFontMetrics().stringWidth(num);
            ctx.graphics().drawString(num, x + rr - nw / 2.0, cy + rr * 0.4);
            ctx.graphics().setPaint(future ? ChartProps.alpha(style.textColor, 150) : style.textColor);
            ctx.graphics().setFont(new Font(fontFamily(), current ? Font.BOLD : Font.PLAIN,
                    (int) Math.round(font * 0.9)));
            ctx.graphics().drawString(step.title(), x + 2 * rr + 6, y + font * 0.9);
            y += lineH;
            if (current || !step.explanation().isEmpty()) {
                ctx.graphics().setFont(new Font(fontFamily(), Font.PLAIN,
                        (int) Math.round(font * 0.72)));
                ctx.graphics().setPaint(future ? ChartProps.alpha(style.mutedColor, 130) : style.labelColor);
                for (String line : wrap(step.explanation(), w - 2 * rr - 6,
                        (int) Math.round(font * 0.72))) {
                    ctx.graphics().drawString(line, x + 2 * rr + 6, y + font * 0.65);
                    y += font * 0.9;
                }
            }
            y += 3;
            if (y > panelArea.minY() + panelArea.widthY() - font * 3) {
                break;
            }
        }
        // footer key values
        if (!model.footer.isEmpty()) {
            double fy = panelArea.minY() + panelArea.widthY() - 6 - model.footer.size() * font * 0.95;
            ctx.graphics().setFont(new Font(fontFamily(), Font.PLAIN, (int) Math.round(font * 0.72)));
            ctx.graphics().setPaint(style.textColor);
            for (String line : model.footer) {
                ctx.graphics().drawString(line, x, fy + font * 0.7);
                fy += font * 0.95;
            }
        }
    }

    private void drawCaption(State state) {
        ScenarioStep step = model.stepAt(state.step);
        if (step == null) {
            return;
        }
        double x = chartArea.minX();
        double y = chartArea.minY() + chartArea.widthY() + style.labelPx + 6;
        double w = chartArea.widthX();
        ctx.graphics().setFont(new Font(fontFamily(), Font.BOLD, (int) Math.max(8, style.labelPx)));
        ctx.graphics().setPaint(style.textColor);
        ctx.graphics().drawString(step.index() + ". " + step.title(), x, y);
        ctx.graphics().setFont(new Font(fontFamily(), Font.PLAIN, (int) Math.max(7, style.labelPx * 0.9)));
        ctx.graphics().setPaint(style.mutedColor);
        double yy = y + style.labelPx * 1.2;
        for (String line : wrap(step.explanation(), w, (int) Math.max(7, style.labelPx * 0.9))) {
            ctx.graphics().drawString(line, x, yy);
            yy += style.labelPx * 1.1;
        }
        if (print && !model.footer.isEmpty()) {
            ctx.graphics().setFont(new Font(fontFamily(), Font.PLAIN, (int) Math.max(6, style.labelPx * 0.8)));
            ctx.graphics().setPaint(style.textColor);
            int max = Math.min(2, model.footer.size());
            for (int i = 0; i < max; i++) {
                ctx.graphics().drawString(model.footer.get(i), x, yy);
                yy += style.labelPx * 0.95;
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private Color colorOf(String key) {
        String k = key == null ? "accent" : key.trim().toLowerCase(Locale.ROOT);
        switch (k) {
            case "point":
                return style.pointColor;
            case "curve":
                return style.curveColor;
            case "highlight":
                return style.highlightColor;
            case "muted":
                return style.mutedColor;
            case "aux":
            case "auxiliary":
                return style.auxiliaryColor;
            case "forbidden":
                return style.forbiddenColor;
            case "text":
                return style.textColor;
            case "r":
                return style.rColor;
            case "x":
                return style.xColor;
            case "g":
                return style.gColor;
            case "b":
                return style.bColor;
            case "accent":
            default:
                return style.accentColor;
        }
    }

    private String fontFamily() {
        return ChartProps.string(ctx, "font-family", "SansSerif");
    }

    private List<String> wrap(String text, double maxWidth, int sizePx) {
        List<String> out = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) {
            return out;
        }
        ctx.graphics().setFont(new Font(fontFamily(), Font.PLAIN, Math.max(5, sizePx)));
        StringBuilder line = new StringBuilder();
        for (String word : text.trim().split("\\s+")) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (ctx.graphics().getFontMetrics().stringWidth(candidate) <= maxWidth || line.length() == 0) {
                line.setLength(0);
                line.append(candidate);
            } else {
                out.add(line.toString());
                line.setLength(0);
                line.append(word);
            }
        }
        if (line.length() > 0) {
            out.add(line.toString());
        }
        return out;
    }

    private void dump(State state) {
        NTxRenderDump dump = ctx.renderDump().orNull();
        if (dump == null) {
            return;
        }
        NObjectElementBuilder ob = NElement.ofObjectBuilder();
        ob.add("kind", NElement.of("smith-scenario"));
        ob.add("scenario", NElement.of(model.kind));
        ob.add("title", NElement.of(model.title));
        ob.add("stepCount", NElement.of(model.steps.size()));
        ob.add("currentStep", NElement.of(state.step));
        ob.add("progress", NElement.of(state.progress));
        ob.add("print", NElement.of(print));
        ob.add("gammaMax", NElement.of(chart.gammaMax));
        ob.add("centerX", NElement.of(chart.transform.centerX()));
        ob.add("centerY", NElement.of(chart.transform.centerY()));
        ob.add("radius", NElement.of(chart.transform.radius()));
        StringBuilder key = new StringBuilder();
        for (Map.Entry<String, Complex> e : model.keyPoints.entrySet()) {
            if (key.length() > 0) {
                key.append(';');
            }
            key.append(e.getKey()).append('=').append(ComplexLiteral.format(e.getValue()));
        }
        ob.add("points", NElement.of(key.toString()));
        dump.dump(ctx, "smith-scenario", ob.build());
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
