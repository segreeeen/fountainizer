package at.felixb.fountainizer.ui.editorui.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Only pages on the net and e-mail addresses go to the browser of the system. */
class BrowserAddressTest {

    @Test
    void addressesOfTheNetGoToTheBrowser() {
        assertTrue(BrowserAddress.of("https://fountain.io/syntax/").isPresent());
        assertTrue(BrowserAddress.of("https://example.org/a").isPresent());
        assertTrue(BrowserAddress.of("mailto:someone@example.org").isPresent());
    }

    @Test
    void everythingElseStays() {
        assertFalse(BrowserAddress.of("").isPresent());
        assertFalse(BrowserAddress.of(null).isPresent());
        assertFalse(BrowserAddress.of("about:blank#tasten").isPresent(), "a place in the guide itself");
        assertFalse(BrowserAddress.of("file:///etc/passwd").isPresent());
        assertFalse(BrowserAddress.of("fountainizer-plugin://other/x.html").isPresent(), "a page of a plugin");
        assertFalse(BrowserAddress.of("not an address").isPresent());
    }
}
