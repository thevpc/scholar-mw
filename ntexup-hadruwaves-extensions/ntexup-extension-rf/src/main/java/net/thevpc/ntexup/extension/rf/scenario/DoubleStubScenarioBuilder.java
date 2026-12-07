package net.thevpc.ntexup.extension.rf.scenario;

import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.ComplexLiteral;
import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.DoubleStubResult;
import net.thevpc.ntexup.extension.rf.math.DoubleStubSolution;
import net.thevpc.ntexup.extension.rf.math.MatchingSolvers;
import net.thevpc.ntexup.extension.rf.math.StubMath;
import net.thevpc.ntexup.extension.rf.math.TransmissionLine;

/**
 * {@code smith-double-stub} — animated double-stub matching, with
 * forbidden-region detection and an optional "move stub 1" fix.
 *
 * <pre>
 *   smith-double-stub(ynL:"2+j1" d1:0.1 spacing:0.125 solution:1)
 *   smith-double-stub(ynL:"3+j0.5" d1:0 spacing:0.125 fix:true)
 * </pre>
 */
public class DoubleStubScenarioBuilder extends AbstractScenarioBuilder {

    @Override
    protected String id() {
        return "smith-double-stub";
    }

    @Override
    protected String[] specificParams() {
        return new String[]{"z-l", "zn-l", "y-l", "yn-l", "d1", "spacing", "s",
                "stub", "stub-position", "solution", "fix"};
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
        Complex gLoad = shunt ? gammaY(yL) : gammaZ(zL);
        double d1 = ChartProps.dbl(rc, "d1", 0.1);
        double s = ChartProps.has(rc, "spacing") ? ChartProps.dbl(rc, "spacing", 0.125)
                : ChartProps.dbl(rc, "s", 0.125);
        DoubleStubResult result = MatchingSolvers.doubleStub(valueLoad, d1, s, position, stubType);

        ScenarioModel m = new ScenarioModel("double-stub")
                .title(ChartProps.string(rc, "title", "Double stub"))
                .subtitle(ChartProps.string(rc, "subtitle",
                        (shunt ? "Shunt" : "Series") + " stubs, spacing s = " + pct(s) + " λ"));
        int step = 1;
        m.step("Load", "Plot the load and its VSWR circle.", 1.2);
        m.add(ScenarioItem.point(step, gLoad).label("Y_L").badge());
        m.add(ScenarioItem.circle(step, SmithCircles.gammaCircle(gLoad.abs())).dashed(true).color("muted"));
        m.key("load", gLoad);

        Complex gAt1 = gOf(TransmissionLine.zIn(valueLoad, d1), shunt);
        step++;
        m.step("Rotate to stub 1", "Move d1 = " + pct(d1) + " λ toward the generator.", 1.4);
        m.add(ScenarioItem.arc(step, SmithCircles.gammaCircle(gLoad.abs()), gLoad, gAt1)
                .direction("cw").color("highlight").arrow(true).badge());
        m.add(ScenarioItem.point(step, gAt1).label("stub 1 plane"));
        m.key("stub1", gAt1);

        if (result.isForbidden()) {
            step++;
            m.step("Forbidden region", result.message() == null ? "No solution for this d1."
                    : result.message(), 2.0);
            SmithCircles.Circle boundary = realPartCircleAtStub1(result, d1, shunt);
            m.add(ScenarioItem.region(step, boundary).color("forbidden"));
            m.add(ScenarioItem.circle(step, boundary).dashed(true).color("forbidden").progressive(false));
            m.add(ScenarioItem.text(step, new Complex(0.42, 0.55), "g1 > " + f(result.maxRealPart(), 2)));
            m.footer("g1 = " + f(result.valueAtStub1Real(), 4)
                    + "   gMax = " + f(result.maxRealPart(), 4));
            m.footer("no solution at d1 = " + pct(d1) + " λ");
            if (!ChartProps.bool(rc, "fix", false)) {
                return m;
            }
            double fixedD1 = result.suggestedD1Wavelengths();
            step++;
            m.step("Move stub 1", "Shift d1 to " + pct(fixedD1) + " λ to leave the forbidden region.",
                    1.6);
            DoubleStubResult fixed = MatchingSolvers.doubleStub(valueLoad, fixedD1, s, position, stubType);
            if (fixed.isForbidden() || fixed.solutions().isEmpty()) {
                m.add(ScenarioItem.text(step, new Complex(0.0, 0.0), "no nearby feasible d1"));
                return m;
            }
            Complex gFixed = gOf(TransmissionLine.zIn(valueLoad, fixedD1), shunt);
            m.add(ScenarioItem.line(step, gAt1, gFixed).dashed(true).color("muted"));
            m.add(ScenarioItem.point(step, gFixed).label("new stub 1 plane").badge());
            DoubleStubSolution fs = fixed.solutions().get(Math.min(fixed.solutions().size(),
                    solutionIndex(rc, fixed.solutions().size())) - 1);
            addMatchingSteps(m, step, valueLoad, fixed, fs, shunt, stubType, fixedD1, s);
            m.footer("fixed d1 = " + pct(fixedD1) + " λ");
            return m;
        }

        if (result.solutions().isEmpty()) {
            step++;
            m.step("No solution", "The solver did not find a numerical solution.", 1.0);
            m.add(ScenarioItem.text(step, new Complex(0, 0), "no solution"));
            return m;
        }
        DoubleStubSolution sol = result.solutions().get(Math.min(result.solutions().size(),
                solutionIndex(rc, result.solutions().size())) - 1);
        addMatchingSteps(m, step, valueLoad, result, sol, shunt, stubType, d1, s);
        return m;
    }

    private void addMatchingSteps(ScenarioModel m, int startStep, Complex valueLoad,
                                  DoubleStubResult result, DoubleStubSolution sol,
                                  boolean shunt, StubMath.StubType stubType,
                                  double d1, double s) {
        int step = startStep;
        Complex gAt1 = gOf(sol.valueAtStub1(), shunt);
        Complex gAfter1 = gOf(sol.valueAfterStub1(), shunt);
        Complex gAt2 = gOf(sol.valueAtStub2(), shunt);
        SmithCircles.Circle aux = new SmithCircles.Circle(result.auxiliaryCenter().re(),
                result.auxiliaryCenter().im(), result.auxiliaryRadius());

        step++;
        m.step("Auxiliary circle", "g = 1 rotated by s toward the load; stub 1 must land on it.", 1.6);
        m.add(ScenarioItem.circle(step, aux).dashed(true).color("auxiliary"));
        m.add(ScenarioItem.text(step, new Complex(aux.cx + aux.r * 0.2, aux.cy + aux.r * 0.2),
                "auxiliary g=1"));

        step++;
        m.step("Add stub 1", (shunt ? "b1 = " : "x1 = ") + f(sol.stub1Value(), 4)
                + "  →  constant-g circle to the auxiliary circle.", 1.5);
        SmithCircles.Circle c1 = shunt ? SmithCircles.gCircle(sol.valueAtStub1().re())
                : SmithCircles.rCircle(sol.valueAtStub1().re());
        String dir1 = shunt ? (sol.stub1Value() >= 0 ? "cw" : "ccw")
                : (sol.stub1Value() >= 0 ? "ccw" : "cw");
        m.add(ScenarioItem.arc(step, c1, gAt1, gAfter1).direction(dir1).color("accent").arrow(true).badge());
        m.add(ScenarioItem.point(step, gAfter1).label("stub 1"));

        step++;
        m.step("Rotate by s", "Move s = " + pct(s) + " λ toward the generator; the point lands on g = 1.",
                1.5);
        m.add(ScenarioItem.circle(step, shunt ? SmithCircles.gCircle(1.0) : SmithCircles.rCircle(1.0))
                .dashed(true).color("highlight"));
        m.add(ScenarioItem.arc(step, SmithCircles.gammaCircle(gAfter1.abs()), gAfter1, gAt2)
                .direction("cw").color("highlight").arrow(true).badge());
        m.add(ScenarioItem.point(step, gAt2).label("g = 1"));
        m.add(ScenarioItem.circle(step, new SmithCircles.Circle(aux.cx, aux.cy, aux.r))
                .dashed(true).color("auxiliary").progressive(false));

        step++;
        m.step("Add stub 2", (shunt ? "b2 = " : "x2 = ") + f(sol.stub2Value(), 4)
                + "  →  matched.", 1.5);
        SmithCircles.Circle c2 = shunt ? SmithCircles.gCircle(1.0) : SmithCircles.rCircle(1.0);
        String dir2 = shunt ? (sol.stub2Value() >= 0 ? "cw" : "ccw")
                : (sol.stub2Value() >= 0 ? "ccw" : "cw");
        m.add(ScenarioItem.arc(step, c2, gAt2, Complex.ZERO).direction(dir2).color("accent").arrow(true).badge());
        m.add(ScenarioItem.point(step, Complex.ZERO).label("Γ=0").badge());

        step++;
        m.step("Matched", "Both stubs found; Γ = 0.", 1.3);
        m.add(ScenarioItem.point(step, Complex.ZERO).badge());
        m.key("stub1after", gAfter1);
        m.key("stub2", gAt2);
        m.key("final", Complex.ZERO);
        m.footer("d1 = " + pct(d1) + " λ, s = " + pct(s) + " λ");
        m.footer((shunt ? "b1 = " : "x1 = ") + f(sol.stub1Value(), 4)
                + "  l1 = " + pct(sol.stub1LengthWavelengths()) + " λ");
        m.footer((shunt ? "b2 = " : "x2 = ") + f(sol.stub2Value(), 4)
                + "  l2 = " + pct(sol.stub2LengthWavelengths()) + " λ");
        m.footer("g1 = " + f(result.valueAtStub1Real(), 3) + "  gMax = " + f(result.maxRealPart(), 3));
    }

    private static Complex gOf(Complex value, boolean shunt) {
        return shunt ? gammaY(value) : gammaZ(value);
    }

    private static SmithCircles.Circle realPartCircleAtStub1(DoubleStubResult result, double d1, boolean shunt) {
        double gmax = result.maxRealPart();
        if (!Double.isFinite(gmax)) {
            gmax = 1e6;
        }
        SmithCircles.Circle atStub1 = shunt ? SmithCircles.gCircle(gmax) : SmithCircles.rCircle(gmax);
        return SmithCircles.rotate(atStub1, 4.0 * Math.PI * d1);
    }
}
