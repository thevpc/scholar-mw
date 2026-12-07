package net.thevpc.ntexup.extension.antennas;

import net.thevpc.ntexup.api.document.NTxSizeRequirements;
import net.thevpc.ntexup.api.document.elem2d.NTxBounds2D;
import net.thevpc.ntexup.api.engine.NTxNodeBuilderContext;
import net.thevpc.ntexup.api.extension.NTxNodeBuilder;
import net.thevpc.ntexup.api.renderer.NTxGraphics;
import net.thevpc.ntexup.api.renderer.NTxRenderDump;
import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.antennas.phys.LinearArrayModel;
import net.thevpc.nuts.elem.NElement;
import net.thevpc.nuts.elem.NObjectElementBuilder;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;

/**
 * {@code antenna-3d-pattern} — 3D far-field pattern of a linear array/dipole.
 *
 * <p>The array factor is rotationally symmetric about the array axis; the
 * component draws it as a shaded wireframe surface of revolution with an
 * isometric projection. It is a static print component; with {@code animate:true}
 * it rotates in live/editor mode.</p>
 *
 * <pre>
 *   antenna-3d-pattern(n:8 d-lambda:0.5 steering:20 element-pattern:"dipole")
 *   antenna-3d-pattern(n:1 element-pattern:"dipole" animate:true)
 * </pre>
 */
public class Antenna3DPatternBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "n", "d-lambda", "lambda", "frequency", "steering", "beta", "taper",
            "chebyshev-sll", "amplitude", "phase", "element-pattern",
            "azimuth-count", "elevation-count", "db-floor", "scale",
            "rotate-x", "rotate-z", "animate", "speed", "title",
            "theme", "bg", "low-color", "high-color", "axis-color", "text-color",
            "line-width", "font-size", "show-axis", "show-surface", "show-axes"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("antenna-3d-pattern")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 520, 100, 2000, 420))
                .renderComponent(this::render);
    }

    private void render(NTxRendererContext rc) {
        NTxBounds2D b = rc.selfBounds2D();
        if (b.widthX() <= 40 || b.widthY() <= 40) {
            return;
        }
        rc.withinClip(b, rc2 -> renderBody(rc2, b));
    }

    private void renderBody(NTxRendererContext rc, NTxBounds2D b) {
        LinearArrayModel model = ArrayConfig.model(rc);
        int naz = Math.max(12, Props.integer(rc, "azimuth-count", 48));
        int nel = Math.max(8, Props.integer(rc, "elevation-count", 28));
        double floor = Props.dbl(rc, "db-floor", -30.0);
        boolean db = !"linear".equalsIgnoreCase(Props.string(rc, "scale", "db"));
        double rotX = Math.toRadians(Props.dbl(rc, "rotate-x", 35.0));
        double rotZ = Math.toRadians(Props.dbl(rc, "rotate-z", 35.0));
        boolean animate = Props.bool(rc, "animate", false);
        if (animate && rc.isAnimate() && !rc.isPrint() && rc.isPageShowing()) {
            rotZ += rc.pageElapsedSeconds() * Props.dbl(rc, "speed", 0.35);
        }
        double cosA = Math.cos(rotZ);
        double sinA = Math.sin(rotZ);
        double cosE = Math.cos(rotX);
        double sinE = Math.sin(rotX);
        double R = Math.min(b.widthX(), b.widthY()) * 0.38;
        double cx = b.minX() + b.widthX() / 2.0;
        double cy = b.minY() + b.widthY() / 2.0;

        Color low = Props.color(rc, "low-color", new Color(0x1A237E), new Color(0xBBDEFB));
        Color high = Props.color(rc, "high-color", new Color(0xFFD700), new Color(0xD32F2F));
        Color axis = Props.color(rc, "axis-color", new Color(0x90A4AE), new Color(0x546E7A));
        Color text = Props.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        float lw = (float) Props.dbl(rc, "line-width", 0.9);
        int fs = (int) Math.max(8, Props.dbl(rc, "font-size", 10));

        String title = Props.string(rc, "title", "3D pattern");
        if (title != null && !title.isEmpty()) {
            rc.graphics().setFont(new Font("SansSerif", Font.BOLD, fs));
            rc.graphics().setPaint(text);
            rc.graphics().drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }

        // project a unit-sphere point
        double[][][] proj = new double[nel][naz][3];
        double[][] radii = new double[nel][naz];
        for (int ie = 0; ie < nel; ie++) {
            double theta = Math.PI * ie / (nel - 1.0);
            double modelTheta = Math.toRadians(90.0 - Math.toDegrees(theta));
            double af = model.getNormalizedArrayFactor(modelTheta) * model.getElementPatternFactor(modelTheta);
            double rr = db
                    ? Math.max(0, (20 * Math.log10(Math.max(1e-6, af)) - floor) / (-floor))
                    : af;
            for (int ja = 0; ja < naz; ja++) {
                double phi = 2 * Math.PI * ja / naz;
                double x = rr * Math.sin(theta) * Math.cos(phi);
                double y = rr * Math.sin(theta) * Math.sin(phi);
                double z = rr * Math.cos(theta);
                double x1 = x * cosA - y * sinA;
                double y1 = x * sinA + y * cosA;
                proj[ie][ja][0] = cx + R * x1;
                proj[ie][ja][1] = cy + R * (z * cosE - y1 * sinE);
                proj[ie][ja][2] = y1 * cosE + z * sinE;
                radii[ie][ja] = rr;
            }
        }

        NTxGraphics g = rc.graphics();
        if (Props.bool(rc, "show-surface", true)) {
            // sparse wireframe on top of the shaded surface
            for (int ie = 1; ie < nel - 1; ie++) {
                double[] xs = new double[naz + 1];
                double[] ys = new double[naz + 1];
                for (int ja = 0; ja <= naz; ja++) {
                    xs[ja] = proj[ie][ja % naz][0];
                    ys[ja] = proj[ie][ja % naz][1];
                }
                double theta = Math.PI * ie / (nel - 1.0);
                double modelTheta = Math.toRadians(90.0 - Math.toDegrees(theta));
                double af = model.getNormalizedArrayFactor(modelTheta) * model.getElementPatternFactor(modelTheta);
                double rr = db ? Math.max(0, (20 * Math.log10(Math.max(1e-6, af)) - floor) / (-floor)) : af;
                g.setPaint(ChartProps.alpha(mix(low, high, rr), 190));
                g.setStroke(new BasicStroke(lw));
                g.drawPolyline(xs, ys, xs.length);
            }
            for (int ja = 0; ja < naz; ja += Math.max(1, naz / 12)) {
                double[] xs = new double[nel];
                double[] ys = new double[nel];
                for (int ie = 0; ie < nel; ie++) {
                    xs[ie] = proj[ie][ja][0];
                    ys[ie] = proj[ie][ja][1];
                }
                g.setPaint(ChartProps.alpha(axis, 100));
                g.setStroke(new BasicStroke(lw * 0.8f));
                g.drawPolyline(xs, ys, xs.length);
            }
        }

        if (Props.bool(rc, "show-axes", true)) {
            g.setPaint(axis);
            g.setStroke(new BasicStroke(1.2f));
            double[][] ax = {{1.2, 0, 0}, {0, 1.2, 0}, {0, 0, 1.2}};
            String[] names = {"x", "y", "z"};
            for (int i = 0; i < 3; i++) {
                double x = ax[i][0], y = ax[i][1], z = ax[i][2];
                double x1 = x * cosA - y * sinA;
                double y1 = x * sinA + y * cosA;
                double sx = cx + R * x1;
                double sy = cy + R * (z * cosE - y1 * sinE);
                g.drawLine(cx, cy, sx, sy);
                g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
                g.drawString(names[i], sx + 2, sy - 2);
                g.setPaint(axis);
            }
        }
        if (animate) {
            rc.requestAnimationFrame(true);
        }

        NTxRenderDump dump = rc.renderDump().orNull();
        if (dump != null) {
            NObjectElementBuilder ob = NElement.ofObjectBuilder();
            ob.add("kind", NElement.of("antenna-3d-pattern"));
            ob.add("n", NElement.of(model.getNumElements()));
            ob.add("dLambda", NElement.of(model.getDOverLambda()));
            ob.add("azimuthCount", NElement.of(naz));
            ob.add("elevationCount", NElement.of(nel));
            dump.dump(rc, "antenna-3d-pattern", ob.build());
        }
    }

    private static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t)
        );
    }

    private static final class Quad {
        double[] x;
        double[] y;
        double depth;
        double rr;
    }

    private static final class ChartProps {
        static double dbl(NTxRendererContext ctx, String n, double d) {
            return net.thevpc.ntexup.extension.rf.chart.ChartProps.dbl(ctx, n, d);
        }

        static int integer(NTxRendererContext ctx, String n, int d) {
            return net.thevpc.ntexup.extension.rf.chart.ChartProps.integer(ctx, n, d);
        }

        static boolean bool(NTxRendererContext ctx, String n, boolean d) {
            return net.thevpc.ntexup.extension.rf.chart.ChartProps.bool(ctx, n, d);
        }

        static String string(NTxRendererContext ctx, String n, String d) {
            return net.thevpc.ntexup.extension.rf.chart.ChartProps.string(ctx, n, d);
        }

        static Color color(NTxRendererContext ctx, String n, Color dark, Color light) {
            return net.thevpc.ntexup.extension.rf.chart.ChartProps.color(ctx, n, dark, light);
        }

        static Color alpha(Color c, int a) {
            return net.thevpc.ntexup.extension.rf.chart.ChartProps.alpha(c, a);
        }
    }
}
