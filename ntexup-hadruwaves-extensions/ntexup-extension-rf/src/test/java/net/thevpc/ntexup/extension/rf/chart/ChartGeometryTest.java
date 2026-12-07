package net.thevpc.ntexup.extension.rf.chart;

import net.thevpc.ntexup.extension.rf.math.Complex;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ChartGeometryTest {

    @Test
    public void complexLiterals() {
        assertComplex(new Complex(50, 25), ComplexLiteral.parse("50+j25"));
        assertComplex(new Complex(50, -25), ComplexLiteral.parse("50 - j25"));
        assertComplex(new Complex(0, 25), ComplexLiteral.parse("j25"));
        assertComplex(new Complex(0, -25), ComplexLiteral.parse("-j25"));
        assertComplex(new Complex(50, 0), ComplexLiteral.parse("50"));
        assertComplex(new Complex(50, 25), ComplexLiteral.parse("(50,25)"));
        assertComplex(new Complex(50, 0), ComplexLiteral.parse("50<0"));
    }

    @Test
    public void circleIntersections() {
        List<Complex> i = CircleGeometry.circleCircleIntersections(0, 0, 1, 1, 1, 1);
        assertEquals(2, i.size());
        // (1,0) and (0,1)
        boolean has10 = i.stream().anyMatch(p -> p.equals(new Complex(1, 0), 1e-12));
        boolean has01 = i.stream().anyMatch(p -> p.equals(new Complex(0, 1), 1e-12));
        assertTrue(has10);
        assertTrue(has01);

        assertTrue(CircleGeometry.circleCircleIntersections(0, 0, 1, 3, 0, 1).isEmpty());
        assertEquals(1, CircleGeometry.circleCircleIntersections(0, 0, 1, 2, 0, 1).size());
        assertTrue(CircleGeometry.circleCircleIntersections(0, 0, 1, 0, 0, 1).isEmpty());
    }

    @Test
    public void constantCirclesAreInsideUnitDisk() {
        // r=1 circle: center (0.5,0), radius 0.5 -> full circle inside
        List<CircleGeometry.Arc> r1 = CircleGeometry.arcsInsideCircle(0.5, 0, 0.5, 1);
        assertEquals(1, r1.size());
        assertTrue(r1.get(0).isFullCircle());

        // x=1 circle: center (1,1), radius 1 -> only one arc inside
        List<CircleGeometry.Arc> x1 = CircleGeometry.arcsInsideCircle(1, 1, 1, 1);
        assertEquals(1, x1.size());
        CircleGeometry.Arc a = x1.get(0);
        Complex start = CircleGeometry.pointOnArc(1, 1, 1, a, 0);
        Complex end = CircleGeometry.pointOnArc(1, 1, 1, a, 1);
        assertTrue(Math.hypot(start.re(), start.im()) <= 1 + 1e-9);
        assertTrue(Math.hypot(end.re(), end.im()) <= 1 + 1e-9);
        // (1,0) and (0,1) are the endpoints
        assertTrue(start.equals(new Complex(1, 0), 1e-9) || end.equals(new Complex(1, 0), 1e-9));
        assertTrue(start.equals(new Complex(0, 1), 1e-9) || end.equals(new Complex(0, 1), 1e-9));
    }

    @Test
    public void arcFlatteningAndPolygonClip() {
        CircleGeometry.Arc full = new CircleGeometry.Arc(0, 2 * Math.PI);
        double[] xy = CircleGeometry.flattenArc(0, 0, 1, full, 0.2, 300);
        assertTrue(xy.length >= 6);
        assertEquals(1, xy[0], 1e-12);
        assertEquals(0, xy[1], 1e-12);
        assertEquals(1, xy[xy.length - 2], 1e-9);
        assertEquals(0, xy[xy.length - 1], 1e-9);

        double[][] poly = CircleGeometry.sampleCircle(0, 0, 2, 64);
        double[][] clipped = CircleGeometry.intersectionPolygon(0, 0, 2, 1);
        assertTrue(clipped[0].length > 3);
        for (int i = 0; i < clipped[0].length; i++) {
            assertTrue(Math.hypot(clipped[0][i], clipped[1][i]) <= 1 + 1e-9);
        }
    }

    @Test
    public void canonicalCircleCenters() {
        SmithCircles.Circle r = SmithCircles.rCircle(1);
        assertEquals(0.5, r.cx, 1e-12);
        assertEquals(0.5, r.r, 1e-12);
        SmithCircles.Circle x = SmithCircles.xCircle(1);
        assertEquals(1, x.cx, 1e-12);
        assertEquals(1, x.cy, 1e-12);
        SmithCircles.Circle g = SmithCircles.gCircle(1);
        assertEquals(-0.5, g.cx, 1e-12);
        SmithCircles.Circle b = SmithCircles.bCircle(1);
        assertEquals(-1, b.cx, 1e-12);
        assertEquals(-1, b.cy, 1e-12);
        assertFalse(SmithCircles.vswrCircle(2).r <= 0);
    }

    private static void assertComplex(Complex e, Complex a) {
        assertEquals(e.re(), a.re(), 1e-12);
        assertEquals(e.im(), a.im(), 1e-12);
    }
}
