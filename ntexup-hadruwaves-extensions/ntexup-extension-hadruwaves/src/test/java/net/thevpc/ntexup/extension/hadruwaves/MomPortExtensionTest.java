package net.thevpc.ntexup.extension.hadruwaves;

import net.thevpc.scholar.hadrumaths.Domain;
import net.thevpc.scholar.hadrumaths.geom.DefaultHPolygon;
import net.thevpc.scholar.hadrumaths.geom.HGeometry;
import net.thevpc.scholar.hadrumaths.geom.HPoint;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

/** port:{deembed:<length>} on the MoM bridge: the feed is drawn longer at its open end and the source moves there. */
public class MomPortExtensionTest {
    static HGeometry box(double x0, double x1, double y0, double y1) {
        return new DefaultHPolygon(Arrays.asList(new HPoint(x0, y0), new HPoint(x1, y0), new HPoint(x1, y1), new HPoint(x0, y1)));
    }

    // NASA Lo 1986 patch: patch y in [0, 32] mm, feed x in [-8.95, -4.55] mm, y in [-27, 0], source the first 1 mm
    static final HGeometry PATCH = box(-10.75e-3, 10.75e-3, 0, 32e-3);
    static final HGeometry FEED = box(-8.95e-3, -4.55e-3, -27e-3, 0);
    static final Domain SOURCE = Domain.ofBounds(-8.95e-3, -4.55e-3, -27e-3, -26e-3);

    @Test
    public void extendsTheFeedAtItsOpenEnd() {
        MomParser.PortExtension e = MomParser.PortExtension.of(SOURCE, Arrays.asList(PATCH, FEED), 25e-3, null);
        assertNotNull(e);
        assertEquals(-52e-3, e.line.ymin(), 1e-12);
        assertEquals(-27e-3, e.line.ymax(), 1e-12);
        assertEquals(SOURCE.xmin(), e.line.xmin(), 1e-12);
        assertEquals(SOURCE.xmax(), e.line.xmax(), 1e-12);
        assertEquals(0, e.dx, 0);
        assertEquals(-25e-3, e.dy, 1e-12);
        // the source moves to the new end of the line
        Domain s = e.apply(box(SOURCE.xmin(), SOURCE.xmax(), SOURCE.ymin(), SOURCE.ymax()), true).getDomain();
        assertEquals(-52e-3, s.ymin(), 1e-12);
        assertEquals(-51e-3, s.ymax(), 1e-12);
        // the feed carrying the port gets the extra line, the patch alone does not
        HGeometry feed = e.apply(FEED, false);
        assertTrue(feed.contains(-6.75e-3, -40e-3));
        assertTrue(feed.contains(-6.75e-3, -10e-3));
        assertFalse(e.apply(PATCH, false).contains(-6.75e-3, -40e-3));
        // the MoM domain is widened to hold it
        Domain d = e.cover(Domain.ofBounds(-50e-3, 50e-3, -45e-3, 75e-3));
        assertEquals(-52e-3, d.ymin(), 1e-12);
        assertEquals(75e-3, d.ymax(), 1e-12);
    }

    @Test
    public void findsTheOpenSideWhateverTheFeedDirection() {
        // feed along +x ending at x = 30 mm, source at that end
        HGeometry feed = box(0, 30e-3, -2e-3, 2e-3);
        MomParser.PortExtension e = MomParser.PortExtension.of(Domain.ofBounds(29e-3, 30e-3, -2e-3, 2e-3), Arrays.asList(feed), 10e-3, null);
        assertNotNull(e);
        assertEquals(10e-3, e.dx, 1e-12);
        assertEquals(40e-3, e.line.xmax(), 1e-12);
    }

    @Test
    public void refusesASourceThatIsNotAtALineEnd() {
        // a source in the middle of a line has metal on both sides
        HGeometry feed = box(0, 30e-3, -2e-3, 2e-3);
        assertNull(MomParser.PortExtension.of(Domain.ofBounds(14e-3, 15e-3, -2e-3, 2e-3), Arrays.asList(feed), 10e-3, null));
    }
}
