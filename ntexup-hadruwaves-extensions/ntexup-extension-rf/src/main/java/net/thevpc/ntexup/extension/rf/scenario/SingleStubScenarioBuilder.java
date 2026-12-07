package net.thevpc.ntexup.extension.rf.scenario;

import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.ComplexLiteral;
import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.MatchingSolvers;
import net.thevpc.ntexup.extension.rf.math.SingleStubSolution;
import net.thevpc.ntexup.extension.rf.math.StubMath;

import java.util.List;

/**
 * {@code smith-single-stub} — animated single-stub matching.
 *
 * <pre>
 *   smith-single-stub(znL:"2" stub:"short" solution:1 position:"shunt")
 *   smith-single-stub(zL:"100+j50" stub:"open" solution:2)
 * </pre>
 */
public class SingleStubScenarioBuilder extends AbstractScenarioBuilder {

    @Override
    protected String id() {
        return "smith-single-stub";
    }

    @Override
    protected String[] specificParams() {
        return new String[]{"z-l", "zn-l", "y-l", "yn-l", "stub", "stub-position", "solution", "show-both"};
    }

    @Override
    protected ScenarioModel buildModel(NTxRendererContext rc) {
        double z0 = z0(rc);
        Complex zL = loadZ(rc, z0);
        Complex yL = zL.inv();
        MatchingSolvers.StubPosition position = position(rc);
        StubMath.StubType stubType = stubType(rc);
        boolean shunt = position == MatchingSolvers.StubPosition.SHUNT;
        Complex valueLoad = shunt ? yL : zL;
        List<SingleStubSolution> solutions = MatchingSolvers.singleStub(valueLoad, position, stubType);
        ScenarioModel m = new ScenarioModel("single-stub")
                .title(ChartProps.string(rc, "title",
                        shunt ? "Single shunt stub" : "Single series stub"))
                .subtitle(ChartProps.string(rc, "subtitle",
                        "Load " + (shunt ? "admittance" : "impedance") + " " + ComplexLiteral.format(shunt ? yL : zL)));
        if (solutions.isEmpty()) {
            m.step("No solution", "The chosen stub type cannot match this load.", 1);
            m.add(ScenarioItem.text(1, new Complex(0.0, 0.0), "no solution"));
            return m;
        }
        SingleStubSolution sol = solutions.get(Math.min(solutions.size(), solutionIndex(rc, solutions.size())) - 1);
        Complex gZ = gammaZ(zL);
        Complex gY = gammaY(yL);
        Complex gStart = shunt ? gY : gZ;
        Complex gAt = shunt ? gammaY(sol.valueAtStub()) : gammaZ(sol.valueAtStub());
        SmithCircles.Circle vswr = SmithCircles.gammaCircle(gStart.abs());
        double len = sol.stubLengthWavelengths();

        int step = 1;
        m.step("Load", "Plot " + (shunt ? "Z_L" : "Z_L") + " = " + ComplexLiteral.format(zL.mul(z0), "\u03a9"), 1.2);
        m.add(ScenarioItem.point(step, gZ).label("Z_L").badge());
        m.add(ScenarioItem.circle(step, vswr).dashed(true).color("muted"));
        m.key("z-l", gZ);

        if (shunt) {
            step++;
            m.step("Read Y_L on the admittance grid",
                    "Y_L = 1/Z_L. On the physical Γ chart the point stays put; the g/b grid is the z grid rotated 180°.",
                    1.2);
            m.add(ScenarioItem.circle(step, SmithCircles.gCircle(yL.re())).dashed(true).color("g"));
            m.add(ScenarioItem.text(step, new Complex(0.62, -0.42),
                    "g = " + f(yL.re(), 3)));
            m.key("y-l", gY);
        }
        step++;
        int rotateStep = step;
        m.step("Rotate toward the generator",
                "Move d = " + pct(sol.distanceWavelengths()) + " λ on the VSWR circle (clockwise).", 1.5);
        m.add(ScenarioItem.circle(step, SmithCircles.gCircle(1.0)).dashed(true).color("highlight"));
        m.add(ScenarioItem.arc(step, vswr, gStart, gAt).direction("cw").color("highlight").arrow(true).badge());
        m.add(ScenarioItem.point(step, gAt).label("after d"));
        m.key("atStub", gAt);

        step++;
        int stubStep = step;
        m.step("Add the " + (stubType == StubMath.StubType.SHORT ? "short" : "open") + " stub",
                "Move along the constant-" + (shunt ? "g" : "r") + " = 1 circle to the center.", 1.5);
        if (shunt) {
            String dir = sol.stubValue() >= 0 ? "cw" : "ccw";
            m.add(ScenarioItem.arc(step, SmithCircles.gCircle(1.0), gAt, Complex.ZERO)
                    .direction(dir).color("accent").arrow(true).badge());
        } else {
            String dir = sol.stubValue() >= 0 ? "ccw" : "cw";
            m.add(ScenarioItem.arc(step, SmithCircles.rCircle(1.0), gAt, Complex.ZERO)
                    .direction(dir).color("accent").arrow(true).badge());
        }
        m.add(ScenarioItem.text(step, new Complex(0.58, 0.32),
                (shunt ? "b = " : "x = ") + f(sol.stubValue(), 4) + "   l = " + pct(len) + " λ"));

        step++;
        m.step("Matched", "Γ = 0, VSWR = 1.", 1.4);
        m.add(ScenarioItem.point(step, Complex.ZERO).label("Γ=0").badge());
        m.key("final", Complex.ZERO);

        if (ChartProps.bool(rc, "show-both", false) && solutions.size() > 1) {
            SingleStubSolution other = solutions.get(0) == sol ? solutions.get(1) : solutions.get(0);
            Complex gOther = shunt ? gammaY(other.valueAtStub()) : gammaZ(other.valueAtStub());
            m.add(ScenarioItem.arc(rotateStep, vswr, gStart, gOther).direction("cw").color("muted").dashed(true).progressive(false));
            m.add(ScenarioItem.arc(stubStep, shunt ? SmithCircles.gCircle(1.0) : SmithCircles.rCircle(1.0),
                    gOther, Complex.ZERO).direction(shunt ? (other.stubValue() >= 0 ? "cw" : "ccw")
                    : (other.stubValue() >= 0 ? "ccw" : "cw")).color("muted").dashed(true).progressive(false));
            m.footer("solution 2: d = " + pct(other.distanceWavelengths()) + " λ, l = "
                    + pct(other.stubLengthWavelengths()) + " λ");
        }

        m.footer("d = " + pct(sol.distanceWavelengths()) + " λ");
        m.footer((shunt ? "b" : "x") + " = " + f(sol.stubValue(), 4));
        m.footer("l = " + pct(len) + " λ (" + (stubType == StubMath.StubType.SHORT ? "short" : "open") + ")");
        m.footer("|Γ| = 0   VSWR = 1");
        return m;
    }
}
