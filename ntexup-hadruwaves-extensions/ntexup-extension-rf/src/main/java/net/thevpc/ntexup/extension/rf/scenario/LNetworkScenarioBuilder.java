package net.thevpc.ntexup.extension.rf.scenario;

import net.thevpc.ntexup.api.renderer.NTxRendererContext;
import net.thevpc.ntexup.extension.rf.chart.ChartProps;
import net.thevpc.ntexup.extension.rf.chart.ComplexLiteral;
import net.thevpc.ntexup.extension.rf.chart.SmithCircles;
import net.thevpc.ntexup.extension.rf.math.Complex;
import net.thevpc.ntexup.extension.rf.math.LNetworkSolution;
import net.thevpc.ntexup.extension.rf.math.MatchingSolvers;
import net.thevpc.ntexup.extension.rf.math.SmithConversions;

import java.util.List;

/**
 * {@code smith-l-match} — animated lumped L-network matching.
 *
 * <pre>
 *   smith-l-match(zL:"100+j30" freq:2.4e9 topology:"series-L+shunt-C")
 *   smith-l-match(znL:"2+j0.5" freq:1e9)
 * </pre>
 */
public class LNetworkScenarioBuilder extends AbstractScenarioBuilder {

    @Override
    protected String id() {
        return "smith-l-match";
    }

    @Override
    protected String[] specificParams() {
        return new String[]{"z-l", "zn-l", "y-l", "yn-l", "freq", "topology", "solution"};
    }

    @Override
    protected ScenarioModel buildModel(NTxRendererContext rc) {
        double z0 = z0(rc);
        Complex zL = loadZ(rc, z0);
        double freq = ChartProps.dbl(rc, "freq", 1e9);
        if (!(freq > 0)) {
            freq = 1e9;
        }
        List<LNetworkSolution> all = MatchingSolvers.lNetwork(zL.mul(z0), z0, freq);
        List<LNetworkSolution> sols = MatchingSolvers.filterTopology(all,
                ChartProps.string(rc, "topology", "all"));
        ScenarioModel m = new ScenarioModel("l-match")
                .title(ChartProps.string(rc, "title", "L-network"))
                .subtitle(ChartProps.string(rc, "subtitle",
                        "Z_L = " + ComplexLiteral.format(zL.mul(z0), "\u03a9") + "   f = "
                                + f(freq, 3) + " Hz"));
        if (sols.isEmpty()) {
            m.step("No feasible L-network", "The requested topology does not match this load.", 1);
            m.add(ScenarioItem.text(1, new Complex(0, 0), "no feasible topology"));
            if (!all.isEmpty()) {
                StringBuilder sb = new StringBuilder("available: ");
                for (LNetworkSolution s : all) {
                    if (sb.length() > 11) {
                        sb.append(" | ");
                    }
                    sb.append(s.label());
                }
                m.footer(sb.toString());
            }
            return m;
        }
        LNetworkSolution sol = sols.get(Math.min(sols.size(), solutionIndex(rc, sols.size())) - 1);
        Complex gZ = gammaZ(zL);
        Complex gY = gammaY(zL.inv());
        Complex gMid = sol.intermediateGamma();
        boolean seriesFirst = sol.order() == MatchingSolvers.ElementOrder.SERIES_FIRST;
        Complex firstStart = seriesFirst ? gZ : gY;
        SmithCircles.Circle firstCircle = seriesFirst
                ? SmithCircles.rCircle(zL.re())
                : SmithCircles.gCircle(zL.inv().re());
        Complex zMid = SmithConversions.zFromGamma(gMid);
        SmithCircles.Circle secondCircle = seriesFirst
                ? SmithCircles.gCircle(zMid.inv().re())
                : SmithCircles.rCircle(zMid.re());

        m.step("Load", "Plot Z_L and convert to the admittance/impedance plane as needed.", 1.2);
        m.add(ScenarioItem.point(1, gZ).label("Z_L").badge());
        m.add(ScenarioItem.circle(1, SmithCircles.gammaCircle(gZ.abs())).dashed(true).color("muted"));
        if (!seriesFirst) {
            m.add(ScenarioItem.point(1, gY).label("Y_L").color("muted").progressive(false));
        }
        m.key("load", gZ);

        m.step("First element: " + sol.first().shortLabel(),
                sol.first().shortLabel() + " = " + sol.first().valueLabel()
                        + " moves along the constant-" + (seriesFirst ? "r" : "g") + " circle.", 1.6);
        String dir1 = seriesFirst
                ? (sol.first().normalizedValue() >= 0 ? "ccw" : "cw")
                : (sol.first().normalizedValue() >= 0 ? "cw" : "ccw");
        m.add(ScenarioItem.circle(2, firstCircle).dashed(true).color("highlight").progressive(false));
        m.add(ScenarioItem.arc(2, firstCircle, firstStart, gMid).direction(dir1)
                .color("highlight").arrow(true).badge());
        m.add(ScenarioItem.point(2, gMid).label("after " + sol.first().shortLabel()));
        m.key("mid", gMid);

        m.step("Second element: " + sol.second().shortLabel(),
                sol.second().shortLabel() + " = " + sol.second().valueLabel() + " reaches the center.", 1.6);
        boolean secondSeries = sol.second().position() == MatchingSolvers.ElementPosition.SERIES;
        String dir2 = secondSeries
                ? (sol.second().normalizedValue() >= 0 ? "ccw" : "cw")
                : (sol.second().normalizedValue() >= 0 ? "cw" : "ccw");
        m.add(ScenarioItem.circle(3, secondCircle).dashed(true).color("accent").progressive(false));
        m.add(ScenarioItem.arc(3, secondCircle, gMid, Complex.ZERO).direction(dir2)
                .color("accent").arrow(true).badge());
        m.add(ScenarioItem.point(3, Complex.ZERO).label("Γ=0").badge());
        m.key("final", Complex.ZERO);

        m.step("Matched", "Element values at f = " + f(freq, 3) + " Hz.", 1.3);
        m.add(ScenarioItem.point(4, Complex.ZERO).badge());

        m.footer(sol.label());
        m.footer(sol.first().shortLabel() + " = " + sol.first().valueLabel());
        m.footer(sol.second().shortLabel() + " = " + sol.second().valueLabel());
        m.footer("all feasible: " + all.size() + " network(s)");
        return m;
    }
}
