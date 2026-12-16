package at.felixb.fountainizer.ui.editorui.details;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The genders are kept in the script in English and shown in the language of the editor. */
class GenderTest {

    @Test
    void gendersInTheLanguageOfTheEditor() {
        assertEquals("male", Gender.toKept(Gender.toShown("male")));
        assertEquals("female", Gender.toKept("Female"));
        assertEquals("Mädchen", Gender.toKept(" Mädchen "), "own words as typed");
    }
}
