package at.hsol.fountainizer.ui.editorui.details;

import at.hsol.fountainizer.ui.editorui.details.DetailsList;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The filter of the lists in the script details (spec, 4.27). */
class DetailsListTest {

    @Test
    void textIsFoundAnywhereCaseIgnored() {
        assertTrue(DetailsList.contains("INT. KÜCHE - NACHT", "küche"));
        assertTrue(DetailsList.contains("EDWARD", "war"));
        assertFalse(DetailsList.contains("EDWARD", "will"));
        assertFalse(DetailsList.contains(null, "x"));
    }

    @Test
    void aNumberFindsTheSceneWithThatNumberAndHeadingsThatContainIt() {
        assertTrue(DetailsList.numbered(12, "INT. HOUSE - DAY", "12"));
        assertFalse(DetailsList.numbered(112, "INT. HOUSE - DAY", "12")); // not every number with 12 in it
        assertTrue(DetailsList.numbered(3, "INT. APARTMENT 12B - NIGHT", "12"));
        assertTrue(DetailsList.numbered(3, "INT. HOUSE - DAY", "house"));
    }
}
