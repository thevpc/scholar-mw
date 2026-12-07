package net.thevpc.ntexup.extension.rf.scenario;

import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.math.Complex;

import java.util.ArrayList;
import java.util.List;

/**
 * One drawable item of a scenario. Every item is tagged with the step it belongs
 * to, so the whole picture is a pure function of {@code (model, step, progress)}.
 */
public final class ScenarioItem {

    public enum Kind {
        POINT, ARC, CIRCLE, LINE, TEXT, PATH, REGION, TRACE
    }

    public final Kind kind;
    public int step = 1;
    public Complex a;
    public Complex b;
    public double cx;
    public double cy;
    public double radius;
    public String direction = "short";
    public boolean dashed;
    public boolean arrow;
    public boolean progressive = true;
    public boolean badge;
    public String color = "accent";
    public String label;
    public Complex labelAt;
    public double labelDx = 4;
    public double labelDy = -4;
    public String align = "left";
    public List<Complex> path = new ArrayList<>();
    public double theta0;
    public double sweep;
    public String marker = "circle";

    private ScenarioItem(Kind kind) {
        this.kind = kind;
    }

    public static ScenarioItem point(int step, Complex gamma) {
        ScenarioItem i = new ScenarioItem(Kind.POINT);
        i.step = step;
        i.a = gamma;
        i.labelAt = gamma;
        return i;
    }

    public static ScenarioItem arc(int step, SmithCircles.Circle circle, Complex from, Complex to) {
        ScenarioItem i = new ScenarioItem(Kind.ARC);
        i.step = step;
        i.cx = circle.cx;
        i.cy = circle.cy;
        i.radius = circle.r;
        i.a = from;
        i.b = to;
        i.labelAt = to;
        return i;
    }

    public static ScenarioItem arc(int step, double cx, double cy, double radius,
                                   Complex from, Complex to) {
        ScenarioItem i = new ScenarioItem(Kind.ARC);
        i.step = step;
        i.cx = cx;
        i.cy = cy;
        i.radius = radius;
        i.a = from;
        i.b = to;
        i.labelAt = to;
        return i;
    }

    public static ScenarioItem circle(int step, SmithCircles.Circle circle) {
        ScenarioItem i = new ScenarioItem(Kind.CIRCLE);
        i.step = step;
        i.cx = circle.cx;
        i.cy = circle.cy;
        i.radius = circle.r;
        return i;
    }

    public static ScenarioItem line(int step, Complex from, Complex to) {
        ScenarioItem i = new ScenarioItem(Kind.LINE);
        i.step = step;
        i.a = from;
        i.b = to;
        i.labelAt = to;
        return i;
    }

    public static ScenarioItem text(int step, Complex at, String text) {
        ScenarioItem i = new ScenarioItem(Kind.TEXT);
        i.step = step;
        i.a = at;
        i.labelAt = at;
        i.label = text;
        i.progressive = false;
        return i;
    }

    public static ScenarioItem path(int step, List<Complex> points) {
        ScenarioItem i = new ScenarioItem(Kind.PATH);
        i.step = step;
        i.path = points;
        if (points != null && !points.isEmpty()) {
            i.labelAt = points.get(points.size() - 1);
        }
        return i;
    }

    public static ScenarioItem region(int step, SmithCircles.Circle circle) {
        ScenarioItem i = new ScenarioItem(Kind.REGION);
        i.step = step;
        i.cx = circle.cx;
        i.cy = circle.cy;
        i.radius = circle.r;
        i.color = "forbidden";
        i.progressive = false;
        return i;
    }

    public static ScenarioItem trace(int step, SmithCircles.Circle circle,
                                     double theta0, double sweep) {
        ScenarioItem i = new ScenarioItem(Kind.TRACE);
        i.step = step;
        i.cx = circle.cx;
        i.cy = circle.cy;
        i.radius = circle.r;
        i.theta0 = theta0;
        i.sweep = sweep;
        i.labelAt = new Complex(circle.cx + circle.r * Math.cos(theta0 + sweep),
                circle.cy + circle.r * Math.sin(theta0 + sweep));
        return i;
    }

    public ScenarioItem color(String c) {
        this.color = c;
        return this;
    }

    public ScenarioItem label(String label, Complex at) {
        this.label = label;
        this.labelAt = at;
        return this;
    }

    public ScenarioItem label(String label) {
        this.label = label;
        return this;
    }

    public ScenarioItem badge(boolean badge) {
        this.badge = badge;
        return this;
    }

    public ScenarioItem badge() {
        this.badge = true;
        return this;
    }

    public ScenarioItem arrow(boolean arrow) {
        this.arrow = arrow;
        return this;
    }

    public ScenarioItem dashed(boolean dashed) {
        this.dashed = dashed;
        return this;
    }

    public ScenarioItem progressive(boolean progressive) {
        this.progressive = progressive;
        return this;
    }

    public ScenarioItem direction(String direction) {
        this.direction = direction;
        return this;
    }

    public ScenarioItem marker(String marker) {
        this.marker = marker;
        return this;
    }

    public ScenarioItem labelOffset(double dx, double dy) {
        this.labelDx = dx;
        this.labelDy = dy;
        return this;
    }

    public ScenarioItem align(String align) {
        this.align = align;
        return this;
    }
}
