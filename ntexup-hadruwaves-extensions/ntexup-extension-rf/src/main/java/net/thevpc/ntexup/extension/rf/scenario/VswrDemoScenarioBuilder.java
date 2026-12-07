package net.thevpc.ntexup.extension.rf.scenario;

import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;
import net.thevpc.ntexup.extension.rf.math.TransmissionLine;

/**
 * {@code smith-vswr-demo} — pedagogical rotation on a VSWR circle.
 *
 * <pre>
 *   smith-vswr-demo(znL:"2+j1" d-start:0 d-stop:0.5 period:8 loop:true)
 * </pre>
 */
public class VswrDemoScenarioBuilder extends AbstractScenarioBuilder {

    @Override
    protected String id() {
        return "smith-vswr-demo";
    }

    @Override
    protected String[] specificParams() {
        return new String[]{"z-l", "zn-l", "y-l", "yn-l", "d-start", "d-stop", "period"};
    }

    @Override
    protected ScenarioModel buildModel(NTxRendererContext rc) {
        double z0 = z0(rc);
        Complex zL = loadZ(rc, z0);
        Complex gZ = gammaZ(zL);
        double d0 = ChartProps.dbl(rc, "d-start", 0.0);
        double d1 = ChartProps.dbl(rc, "d-stop", 0.5);
        double period = ChartProps.dbl(rc, "period", 8.0);
        double ga = gZ.abs();
        double vswr = SmithConversions.vswr(ga);
        SmithCircles.Circle c = SmithCircles.gammaCircle(ga);
        ScenarioModel m = new ScenarioModel("vswr-demo")
                .title(ChartProps.string(rc, "title", "VSWR circle"))
                .subtitle(ChartProps.string(rc, "subtitle",
                        "|Γ| = " + f(ga, 4) + "   VSWR = " + f(vswr, 3)));
        m.loopByDefault = true;

        m.step("Load", "Plot Z_L and its VSWR circle; |Γ| is constant everywhere on it.", 1.2);
        m.add(ScenarioItem.point(1, gZ).label("Z_L").badge());
        m.add(ScenarioItem.circle(1, c).color("muted"));
        m.key("load", gZ);

        m.step("Rotate along the line", "Moving toward the generator rotates Γ clockwise.", period);
        m.add(ScenarioItem.trace(2, c, gZ.arg(), -4.0 * Math.PI * d1).color("highlight"));
        double[] marks = {0.0, 0.125, 0.25, 0.375};
        String[] names = {"0", "λ/8", "λ/4", "3λ/8"};
        for (int i = 0; i < marks.length; i++) {
            Complex p = TransmissionLine.rotateTowardGenerator(gZ, marks[i]);
            m.add(ScenarioItem.point(2, p).label(names[i]).color("muted").progressive(false).marker("dot"));
        }
        m.add(ScenarioItem.text(2, new Complex(-0.78, 0.72), "|Γ| = " + f(ga, 3)));
        m.footer("|Γ| = " + f(ga, 4) + "   VSWR = " + f(vswr, 3));
        m.footer("return loss = " + f(SmithConversions.returnLossDb(ga), 2) + " dB");
        m.footer("d sweeps " + pct(d0) + " → " + pct(d1) + " λ");
        m.key("final", TransmissionLine.rotateTowardGenerator(gZ, d1));
        return m;
    }
}
