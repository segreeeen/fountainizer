package at.felixb.fountainizer.ui.editorui.plugin;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Who keeps the JavaFX thread busy, from its stack and from what the editor marked as running. */
class HangCulpritTest {

    private static final HangCulprit.PluginModules GALLERY = new HangCulprit.PluginModules("gallery", "Galerie",
            "at.example.gallery", Set.of("at.example.gallery", "shared.lib", "gallery.lib"));
    private static final HangCulprit.PluginModules SOUNDS = new HangCulprit.PluginModules("sounds", "Geräusche",
            "at.example.sounds", Set.of("at.example.sounds", "shared.lib"));
    private static final List<HangCulprit.PluginModules> PLUGINS = List.of(GALLERY, SOUNDS);

    private static StackTraceElement frame(String module, String className) {
        return new StackTraceElement(null, module, null, className, "run", "X.java", 1);
    }

    private static final StackTraceElement FX = frame("javafx.graphics", "com.sun.glass.ui.InvokeLaterDispatcher");
    private static final StackTraceElement WEBKIT = frame("javafx.web", "com.sun.webkit.Timer");

    @Test
    void codeOfAPluginOnTheStackNamesIt() {
        StackTraceElement[] stack = {frame("shared.lib", "lib.Loop"), frame("at.example.sounds", "Sounds"), FX};
        HangCulprit culprit = HangCulprit.find(stack, Optional.empty(), PLUGINS, List.of()).orElseThrow();
        assertEquals(Map.of("sounds", "Geräusche"), culprit.plugins(), "a library both have does not count");
        assertTrue(culprit.isCertain());
        assertEquals(Optional.empty(), culprit.kind());

        StackTraceElement[] inLibrary = {frame("gallery.lib", "lib.Loop"), FX};
        assertEquals(Set.of("gallery"), HangCulprit.find(inLibrary, Optional.empty(), PLUGINS, List.of())
                .orElseThrow().plugins().keySet(), "a library only one plugin has names it");
    }

    @Test
    void whatTheEditorMarkedGivesThePlace() {
        FxActivity.Activity slot = new FxActivity.Activity("gallery", "Galerie", FxActivity.Kind.SLOT, "Wellenform");
        StackTraceElement[] stack = {frame("at.example.gallery", "Loop"), FX};
        HangCulprit culprit = HangCulprit.find(stack, Optional.of(slot), PLUGINS, List.of()).orElseThrow();
        assertEquals("Wellenform", culprit.place());
        assertEquals(Optional.of(FxActivity.Kind.SLOT), culprit.kind());

        FxActivity.Activity page = new FxActivity.Activity("sounds", "Geräusche", FxActivity.Kind.WEB, "Diagramm");
        HangCulprit inPage = HangCulprit.find(new StackTraceElement[]{WEBKIT, FX}, Optional.of(page), PLUGINS,
                List.of()).orElseThrow();
        assertEquals(Map.of("sounds", "Geräusche"), inPage.plugins());
        assertEquals("Diagramm", inPage.place());
    }

    @Test
    void javaScriptFromATimerNamesThePluginsWithPages() {
        FxActivity.Activity one = new FxActivity.Activity("sounds", "Geräusche", FxActivity.Kind.WEB, "Diagramm");
        FxActivity.Activity two = new FxActivity.Activity("gallery", "Galerie", FxActivity.Kind.WEB, "Webseite");
        StackTraceElement[] timer = {WEBKIT, FX};
        HangCulprit single = HangCulprit.find(timer, Optional.empty(), PLUGINS, List.of(one)).orElseThrow();
        assertTrue(single.isCertain());
        assertEquals("Diagramm", single.place());

        HangCulprit both = HangCulprit.find(timer, Optional.empty(), PLUGINS, List.of(one, two)).orElseThrow();
        assertFalse(both.isCertain());
        assertEquals(List.of("Galerie", "Geräusche"), List.copyOf(both.plugins().values()));
        assertEquals("", both.place());
    }

    @Test
    void theEditorItselfIsNoPlugin() {
        assertEquals(Optional.empty(), HangCulprit.find(new StackTraceElement[]{FX}, Optional.empty(), PLUGINS,
                List.of()));
        assertEquals(Optional.empty(), HangCulprit.find(new StackTraceElement[]{WEBKIT, FX}, Optional.empty(),
                PLUGINS, List.of()), "the editor's own web view, such as the preview");
    }

    @Test
    void theWindowSaysWhoWhereAndWhy() {
        HangCulprit culprit = new HangCulprit(Map.of("gallery", "Galerie"), Optional.of(FxActivity.Kind.SLOT),
                "Wellenform", List.of(FX));
        String message = HangWindow.message(culprit, Duration.ofMillis(4200));
        assertTrue(message.contains("Galerie") && message.contains("Wellenform") && message.contains("4"), message);
        assertTrue(HangWindow.inShort(culprit).contains("Wellenform"));
        assertTrue(HangWindow.details(culprit).startsWith("at javafx.graphics/com.sun.glass"),
                HangWindow.details(culprit));
        HangCulprit several = new HangCulprit(Map.of("a", "A", "b", "B"), Optional.of(FxActivity.Kind.WEB), "",
                List.of());
        assertTrue(HangWindow.message(several, Duration.ofSeconds(3)).contains("A") );
    }
}
