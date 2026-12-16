package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;
import at.felixb.fountainizer.plugin.internal.Scope;
import at.felixb.fountainizer.ui.editorui.extension.Register;
import at.felixb.fountainizer.ui.editorui.extension.Registration;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import javafx.application.Platform;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/** An open script is parsed again when a parser extension is added or taken away. */
class ScriptViewParsingTest {

    private static final CustomLineType SOUND = CustomLineTypeBuilder.lineType("radio.sound", "Sound").build();
    private static final ParserExtension RADIO = ParserExtensionBuilder.extension("radio").lineType(SOUND)
            .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
                    ? Optional.of(line.match(SOUND, 6)) : Optional.empty())
            .build();

    @BeforeAll
    static void startJavaFx() throws Exception {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        fx(() -> Theme.use(Palettes.builtIn().getFirst()));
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

    private static void fx(Runnable action) throws Exception {
        fx(() -> {
            action.run();
            return null;
        });
    }

    private static boolean hasSound(ParserResult result) {
        for (Line line : result.content()) {
            if (line.getLineType() == LineType.CUSTOM) {
                return true;
            }
        }
        return false;
    }

    /** Waits for a parse that {@code wanted} accepts. */
    private static void awaitParse(BlockingQueue<ParserResult> parses, Predicate<ParserResult> wanted)
            throws InterruptedException {
        long end = System.currentTimeMillis() + 10_000;
        ParserResult result;
        do {
            result = parses.poll(end - System.currentTimeMillis(), TimeUnit.MILLISECONDS);
            assertNotNull(result, "no such parse");
        } while (!wanted.test(result));
    }

    @Test
    void theScriptIsParsedAgainWithAnExtensionAndWithoutIt() throws Exception {
        ScriptView view = fx(() -> new ScriptView(new Register<>(() -> { }), Scope.GLOBAL));
        BlockingQueue<ParserResult> parses = new LinkedBlockingQueue<>();
        try {
            fx(() -> {
                view.onParsed(() -> parses.add(view.parsed()));
                view.setText("Jim sits.\n\nSOUND: A door creaks.");
            });
            awaitParse(parses, result -> !hasSound(result) && result.content().getLineCount() > 1);

            Registration added = ParserExtensions.shared().add(RADIO, e -> { });
            try {
                awaitParse(parses, ScriptViewParsingTest::hasSound);
            } finally {
                added.close();
            }
            awaitParse(parses, result -> !hasSound(result));
        } finally {
            fx(view::close);
        }
    }
}
