package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.internal.WebAccess;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class WebTest {

    @Test
    void aFileIsNamedFromTheRootOfTheJar() {
        assertEquals("web/chart.html", Web.builder("web/chart.html").build().source());
        assertThrows(IllegalArgumentException.class, () -> Web.builder("/web/chart.html"));
        assertThrows(IllegalArgumentException.class, () -> Web.builder("web/../chart.html"));
        assertThrows(IllegalArgumentException.class, () -> Web.builder("web//chart.html"));
        assertThrows(IllegalArgumentException.class, () -> Web.builder(""));
    }

    @Test
    void aPageFromTheNetHasAnAddressOfTheNet() {
        assertEquals(Web.Kind.URL, Web.url("https://example.org/app").build().kind());
        assertThrows(IllegalArgumentException.class, () -> Web.url("file:///etc/passwd"));
        assertThrows(IllegalArgumentException.class, () -> Web.url("example.org"));
    }

    @Test
    void postedTextGoesToThePagesThatListen() {
        Web web = Web.html("<p>x</p>").build();
        List<String> page = new ArrayList<>();
        web.post("before");
        Registration listening = WebAccess.posts(web).listen(page::add);
        web.post("one");
        listening.close();
        web.post("after");
        assertEquals(List.of("one"), page);
    }
}
