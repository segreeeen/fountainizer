package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.plugin.parsing.Marker;
import at.felixb.fountainizer.plugin.script.Mark;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;
import at.felixb.fountainizer.ui.editorui.script.ParserExtensions;
import at.felixb.fountainizer.ui.editorui.window.Extensions;
import at.felixb.fountainizer.ui.editorui.window.ToolbarEntry;
import at.felixb.fountainizer.ui.editorui.window.WindowAction;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import javafx.application.Platform;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The example plugin "Geräusche" as a user gets it: its JAR is installed like in the plugin management, the editor
 * starts it, and what it adds works. The JAR is built in its own folder with the Gradle plugin; {@code gradle
 * checkExample} builds it and runs this test with its path, other runs leave it out.
 */
@EnabledIfSystemProperty(named = "fountainizer.exampleJar", matches = ".+")
class ExamplePluginTest {

    private static final String ID = "at.example.sounds";
    private static final String SOUND = ID + ".sound";
    private static final String MUSIC = ID + ".music";
    private static final Options OPTIONS = ScriptOptions.DEFAULTS.toOptions();
    private static final String SCRIPT = """
            Title: Die Tür
            Sprecher: Anna, Bert

            INT. KÜCHE – NACHT

            GERÄUSCH: Tür knarrt

            MUSIK:

            Anna wartet.
            """;

    @TempDir
    Path home;

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        Platform.setImplicitExit(false);
    }

    private static <T> T fx(Callable<T> action) throws Exception {
        CompletableFuture<T> done = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                done.complete(action.call());
            } catch (Throwable e) {
                done.completeExceptionally(e);
            }
        });
        return done.get(10, TimeUnit.SECONDS);
    }

    private static void waitFor(BooleanSupplier condition) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (!fx(condition::getAsBoolean)) {
            if (System.nanoTime() > end) {
                throw new AssertionError("did not happen in time");
            }
            Thread.sleep(20);
        }
    }

    /** The type of each line that is not empty: the id of a line type of an extension, else the built-in one. */
    private static List<String> types(ParserResult parsed) {
        List<String> types = new ArrayList<>();
        for (Line line : parsed.content()) {
            String type = line.getCustomType().map(custom -> custom.id()).orElse(line.getLineType().name());
            if (!type.equals("EMPTY")) {
                types.add(type);
            }
        }
        return types;
    }

    private static Line firstOf(ParserResult parsed, String type) {
        for (Line line : parsed.content()) {
            if (line.getCustomType().filter(custom -> custom.id().equals(type)).isPresent()) {
                return line;
            }
        }
        throw new AssertionError("no line of " + type);
    }

    @Test
    void theExampleInstallsAndWorksInTheEditor() throws Exception {
        Path jar = Path.of(System.getProperty("fountainizer.exampleJar"));
        Extensions extensions = fx(Extensions::withBuiltInParts);
        PluginHost host = new PluginHost(extensions, Runnable::run, home.resolve("settings.properties"),
                home.resolve("plugins"), home.resolve("plugin-data"));
        fx(() -> {
            host.install(host.inspect(jar), jar);
            host.start();
            return null;
        });
        RunningPlugin plugin = fx(() -> host.running(ID)).orElseThrow();
        try {
            // what the plugin adds in start, on its own thread
            waitFor(() -> extensions.action("plugin." + ID + ".insert-sound").isPresent()
                    && !plugin.markers().active().isEmpty());
            WindowAction insert = fx(() -> extensions.action("plugin." + ID + ".insert-sound")).orElseThrow();
            assertTrue(fx(() -> extensions.toolbar().stream().anyMatch(entry ->
                    entry instanceof ToolbarEntry.ActionButton button && button.action() == insert)),
                    "the action is in the toolbar");
            assertTrue(fx(() -> extensions.detailsViews().items().stream()
                    .anyMatch(view -> view.id().equals("plugin." + ID + ".sounds"))), "the view in the details");
            assertTrue(fx(() -> extensions.settingsTabs().items().stream()
                    .anyMatch(tab -> tab.name().equals("Geräusche") || tab.name().equals("Sounds"))),
                    "the tab in the settings");

            // the lines and the title page
            ParserResult parsed = ParserExtensions.shared().parse(OPTIONS, SCRIPT);
            assertEquals(List.of("TITLEPAGE_TITLE", "TITLEPAGE_CENTERED", "HEADING", SOUND, MUSIC, "ACTION"),
                    types(parsed), "Sprecher is printed centered under the title");
            assertEquals("Tür knarrt", firstOf(parsed, SOUND).getText().strip(), "without the prefix");
            assertEquals("Anna, Bert", parsed.content().getCustomTitlePageFields().get("Sprecher").getFirst()
                    .getText().strip());

            // the marker: music without a description
            Marker marker = fx(() -> plugin.markers().active()).getFirst();
            List<Mark> marks = marker.marks(SCRIPT, parsed);
            assertEquals(1, marks.size());
            int music = SCRIPT.indexOf("MUSIK:");
            assertEquals(music, marks.getFirst().from());
            assertEquals(music + "MUSIK:".length(), marks.getFirst().to());
            assertTrue(marks.getFirst().tooltip().isPresent());

            // a prefix changed in the settings is used at once, the old one no longer
            plugin.thread().execute(() -> plugin.settings().stringSetting("prefix.sound", "GERÄUSCH:")
                    .set("SFX:"));
            waitFor(() -> types(ParserExtensions.shared().parse(OPTIONS, "INT. HAUS\n\nSFX: Donner\n"))
                    .contains(SOUND));
            assertFalse(types(ParserExtensions.shared().parse(OPTIONS, "INT. HAUS\n\nGERÄUSCH: Donner\n"))
                    .contains(SOUND));
        } finally {
            fx(() -> {
                host.stop();
                plugin.parts().removeAll(); // else its parts stay in the editor, which other tests share
                return null;
            });
        }
    }
}
