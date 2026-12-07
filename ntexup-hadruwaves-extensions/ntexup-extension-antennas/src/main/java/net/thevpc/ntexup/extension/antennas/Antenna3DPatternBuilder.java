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
import java.util.ArrayList;
import java.util.List;

/**
 * {@code antenna-3d-pattern} — cutaway 3D far-field pattern.
 *
 * <p>The array is along X and the pattern is rotationally symmetric about X, so
 * the component draws a 270° cutaway surface of revolution. Filled, depth-sorted
 * quads give the 3D reading; a 2D polar cut is drawn as an inset so the lobe
 * shape is unambiguous.</p>
 *
 * <pre>
 *   antenna-3d-pattern(n:1 element-pattern:"dipole" title:"Dipole")
 *   antenna-3d-pattern(n:8 d-lambda:0.5 steering:20 title:"Array")
 * </pre>
 */
public class Antenna3DPatternBuilder implements NTxNodeBuilder {

    private static final String[] PARAMS = {
            "n", "d-lambda", "lambda", "frequency", "steering", "beta", "taper",
            "chebyshev-sll", "amplitude", "phase", "element-pattern",
            "azimuth-count", "elevation-count", "db-floor", "scale",
            "rotate-x", "rotate-z", "animate", "speed", "title", "theme",
            "bg", "low-color", "high-color", "axis-color", "text-color",
            "line-width", "font-size", "show-surface", "show-axes", "show-cutaway",
            "show-inset"
    };

    @Override
    public void build(NTxNodeBuilderContext c) {
        c.id("antenna-3d-pattern")
                .parseParam()
                .matchesNamedPair(PARAMS)
                .end()
                .sizeRequirements(rc -> new NTxSizeRequirements(100, 2000, 560, 120, 2000, 420))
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
        int naz = Math.max(24, Props.integer(rc, "azimuth-count", 72));
        int nel = Math.max(12, Props.integer(rc, "elevation-count", 36));
        double floor = Props.dbl(rc, "db-floor", -30.0);
        boolean db = !"linear".equalsIgnoreCase(Props.string(rc, "scale", "db"));
        double rotX = Math.toRadians(Props.dbl(rc, "rotate-x", 28.0));
        double rotZ = Math.toRadians(Props.dbl(rc, "rotate-z", 35.0));
        boolean animate = Props.bool(rc, "animate", false);
        if (animate && rc.isAnimate() && !rc.isPrint() && rc.isPageShowing()) {
            rotZ += rc.pageElapsedSeconds() * Props.dbl(rc, "speed", 0.35);
        }
        double cosA = Math.cos(rotZ), sinA = Math.sin(rotZ);
        double cosE = Math.cos(rotX), sinE = Math.sin(rotX);
        double R = Math.min(b.widthX(), b.widthY()) * 0.36;
        double cx = b.minX() + b.widthX() * 0.47;
        double cy = b.minY() + b.widthY() * 0.54;
        double phiMax = Math.toRadians(Props.bool(rc, "show-cutaway", true) ? 270 : 360);

        Color low = Props.color(rc, "low-color", new Color(0x1A237E), new Color(0xE3F2FD));
        Color high = Props.color(rc, "high-color", new Color(0xFFD700), new Color(0xD32F2F));
        Color axis = Props.color(rc, "axis-color", new Color(0x90A4AE), new Color(0x546E7A));
        Color text = Props.color(rc, "text-color", Color.WHITE, new Color(0x263238));
        float lw = (float) Props.dbl(rc, "line-width", 1.0);
        int fs = (int) Math.max(8, Props.fontSize(rc, 10));

        String title = Props.string(rc, "title", "3D pattern");
        if (title != null && !title.isEmpty()) {
            rc.graphics().setFont(new Font("SansSerif", Font.BOLD, fs));
            rc.graphics().setPaint(text);
            rc.graphics().drawString(title, b.minX() + 6, b.minY() + fs + 2);
        }

        // Radial pattern revolved around the array axis (X).  The model measures
        // theta from broadside (+Y) towards +X, so a dipole becomes a torus whose
        // hole points along X and a broadside array becomes a lobe around Y.
        double[][] rr = new double[nel][naz];
        for (int ie = 0; ie < nel; ie++) {
            double mt = Math.PI * ie / (nel - 1.0);
            double modelTheta = Math.PI / 2.0 - mt;
            double af = model.getNormalizedArrayFactor(modelTheta) * model.getElementPatternFactor(modelTheta);
            double radius = db
                    ? Math.max(0, (20 * Math.log10(Math.max(1e-6, af)) - floor) / (-floor))
                    : af;
            for (int ja = 0; ja < naz; ja++) {
                rr[ie][ja] = radius;
            }
        }
        double[][][] proj = new double[nel][naz][3];
        for (int ie = 0; ie < nel; ie++) {
            double mt = Math.PI * ie / (nel - 1.0);
            double ct = Math.cos(mt);
            double st = Math.sin(mt);
            for (int ja = 0; ja < naz; ja++) {
                double phi = phiMax * ja / (naz - 1.0);
                double x = rr[ie][ja] * ct;
                double y = rr[ie][ja] * st * Math.cos(phi);
                double z = rr[ie][ja] * st * Math.sin(phi);
                project(x, y, z, cosA, sinA, cosE, sinE, cx, cy, R, proj[ie][ja]);
            }
        }

        // ground grid in the xy plane
        if (Props.bool(rc, "show-axes", true)) {
            rc.graphics().setPaint(ChartPropsAlpha(axis, 70));
            rc.graphics().setStroke(new BasicStroke(0.6f));
            for (double gr : new double[]{0.5, 1.0, 1.4}) {
                double[] gx = new double[73];
                double[] gy = new double[73];
                for (int i = 0; i <= 72; i++) {
                    double a = 2 * Math.PI * i / 72;
                    double[] p = projectPoint(gr * Math.cos(a), gr * Math.sin(a), -1.25,
                            cosA, sinA, cosE, sinE, cx, cy, R);
                    gx[i] = p[0];
                    gy[i] = p[1];
                }
                rc.graphics().drawPolyline(gx, gy, gx.length);
            }
        }

        // filled cutaway surface, sorted far-to-near
        if (Props.bool(rc, "show-surface", true)) {
            List<Quad> quads = new ArrayList<>();
            for (int ie = 0; ie < nel - 1; ie++) {
                for (int ja = 0; ja < naz - 1; ja++) {
                    Quad q = new Quad();
                    q.x = new double[]{
                            proj[ie][ja][0], proj[ie][ja + 1][0],
                            proj[ie + 1][ja + 1][0], proj[ie + 1][ja][0]
                    };
                    q.y = new double[]{
                            proj[ie][ja][1], proj[ie][ja + 1][1],
                            proj[ie + 1][ja + 1][1], proj[ie + 1][ja][1]
                    };
                    q.depth = (proj[ie][ja][2] + proj[ie][ja + 1][2]
                            + proj[ie + 1][ja + 1][2] + proj[ie + 1][ja][2]) / 4.0;
                    q.rr = (rr[ie][ja] + rr[ie][ja + 1] + rr[ie + 1][ja + 1] + rr[ie + 1][ja]) / 4.0;
                    quads.add(q);
                }
            }
            quads.sort(java.util.Comparator.comparingDouble(q -> -q.depth));
            for (Quad q : quads) {
                Color c = mix(low, high, Math.max(0, Math.min(1, q.rr)));
                rc.graphics().setPaint(ChartPropsAlpha(c, 215));
                rc.graphics().fillPolygon(q.x, q.y, 4);
                rc.graphics().setPaint(ChartPropsAlpha(axis, 55));
                rc.graphics().setStroke(new BasicStroke(0.5f));
                rc.graphics().drawPolygon(q.x, q.y, 4);
            }
            // cut faces (phi=0 and phi=phiMax) make the solid readable
            rc.graphics().setStroke(new BasicStroke(Math.max(1.2f, lw * 1.6f)));
            for (int cut = 0; cut < 2; cut++) {
                int ja = cut == 0 ? 0 : naz - 1;
                double[] xs = new double[nel];
                double[] ys = new double[nel];
                for (int ie = 0; ie < nel; ie++) {
                    xs[ie] = proj[ie][ja][0];
                    ys[ie] = proj[ie][ja][1];
                }
                rc.graphics().setPaint(cut == 0 ? high : ChartPropsAlpha(high, 170));
                rc.graphics().drawPolyline(xs, ys, xs.length);
            }
        }

        // axes
        if (Props.bool(rc, "show-axes", true)) {
            rc.graphics().setPaint(axis);
            rc.graphics().setStroke(new BasicStroke(1.4f));
            String[] names = {"x", "y", "z"};
            double[][] ends = {{1.45, 0, 0}, {0, 1.45, 0}, {0, 0, 1.35}};
            for (int i = 0; i < 3; i++) {
                double[] p = projectPoint(ends[i][0], ends[i][1], ends[i][2],
                        cosA, sinA, cosE, sinE, cx, cy, R);
                rc.graphics().drawLine((float) cx, (float) cy, (float) p[0], (float) p[1]);
                rc.graphics().setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 2)));
                rc.graphics().drawString(names[i], (float) p[0] + 3, (float) p[1] - 2);
            }
        }

        // 2D polar cut inset
        if (Props.bool(rc, "show-inset", true)) {
            drawInset(rc, model, floor, db, low, high, axis, text, fs,
                    b.maxX() - 78, b.maxY() - 86, 58);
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

    private void drawInset(NTxRendererContext rc, LinearArrayModel model, double floor, boolean db,
                           Color low, Color high, Color axis, Color text, int fs,
                           double cx, double cy, double R) {
        NTxGraphics g = rc.graphics();
        g.setPaint(ChartPropsAlpha(axis, 90));
        g.setStroke(new BasicStroke(0.8f));
        g.drawOval((float) (cx - R), (float) (cy - R), (float) (2 * R), (float) (2 * R));
        g.drawLine((float) (cx - R), (float) cy, (float) (cx + R), (float) cy);
        g.drawLine((float) cx, (float) (cy - R), (float) cx, (float) (cy + R));
        double[] xs = new double[361];
        double[] ys = new double[361];
        for (int i = 0; i <= 360; i++) {
            double a = 2 * Math.PI * i / 360.0; // X-Y plane cut, from +X
            double mt = a <= Math.PI ? a : 2 * Math.PI - a;
            double modelTheta = Math.PI / 2.0 - mt;
            double f = model.getNormalizedArrayFactor(modelTheta) * model.getElementPatternFactor(modelTheta);
            double rr = db ? Math.max(0, (20 * Math.log10(Math.max(1e-6, f)) - floor) / (-floor)) : f;
            xs[i] = cx + R * rr * Math.cos(a);
            ys[i] = cy - R * rr * Math.sin(a);
        }
        g.setPaint(mix(low, high, 0.65));
        g.setStroke(new BasicStroke(1.4f));
        g.drawPolyline(xs, ys, xs.length);
        g.setFont(new Font("SansSerif", Font.PLAIN, Math.max(7, fs - 3)));
        g.setPaint(text);
        g.drawString("cut \u03c6=0", (float) (cx - R), (float) (cy + R + fs));
        g.drawString(db ? "dB" : "lin", (float) (cx + R - 16), (float) (cy - R - 3));
    }

    private static void project(double x, double y, double z,
                                double cosA, double sinA, double cosE, double sinE,
                                double cx, double cy, double R, double[] out) {
        double x1 = x * cosA - y * sinA;
        double y1 = x * sinA + y * cosA;
        double depth = y1 * cosE + z * sinE;
        double persp = 1.0 / (1.0 + 0.30 * (depth + 1.0));
        out[0] = cx + R * x1 * persp;
        out[1] = cy + R * (z * cosE - y1 * sinE) * persp;
        out[2] = depth;
    }

    private static double[] projectPoint(double x, double y, double z,
                                         double cosA, double sinA, double cosE, double sinE,
                                         double cx, double cy, double R) {
        double[] p = new double[3];
        project(x, y, z, cosA, sinA, cosE, sinE, cx, cy, R, p);
        return p;
    }

    private static Color mix(Color a, Color b, double t) {
        t = Math.max(0, Math.min(1, t));
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t)
        );
    }

    private static Color ChartPropsAlpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    private static final class Quad {
        double[] x;
        double[] y;
        double depth;
        double rr;
    }
}
