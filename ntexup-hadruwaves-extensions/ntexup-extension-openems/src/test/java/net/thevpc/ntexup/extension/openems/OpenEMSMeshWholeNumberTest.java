package net.thevpc.ntexup.extension.openems;

import net.thevpc.nuts.Nuts;
import net.thevpc.nuts.elem.NElement;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * mesh:{refinement:1.5} used to fail the integer read silently and run the default refinement 3
 * (a 202 M-cell grid instead of 26 M). Whole numbers are accepted; anything else is an error.
 */
class OpenEMSMeshWholeNumberTest {

    @BeforeAll
    static void init() {
        Nuts.require();
    }

    @Test
    void wholeNumbersAreAccepted() {
        assertEquals(2, OpenEMSParser.meshWholeNumber(NElement.ofInt(2), "refinement"));
        assertEquals(3, OpenEMSParser.meshWholeNumber(NElement.ofDouble(3.0), "refinement"));
        assertEquals(4, OpenEMSParser.meshWholeNumber(NElement.ofInt(4), "substrate-cells"));
    }

    @Test
    void nonIntegerOrNonPositiveValuesAreRejected() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> OpenEMSParser.meshWholeNumber(NElement.ofDouble(1.5), "refinement"));
        assertTrue(e.getMessage().contains("whole number"), e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> OpenEMSParser.meshWholeNumber(NElement.ofInt(0), "refinement"));
        assertThrows(IllegalArgumentException.class, () -> OpenEMSParser.meshWholeNumber(NElement.ofString("x"), "substrate-cells"));
        assertThrows(IllegalArgumentException.class, () -> OpenEMSParser.meshWholeNumber(null, "refinement"));
    }
}
