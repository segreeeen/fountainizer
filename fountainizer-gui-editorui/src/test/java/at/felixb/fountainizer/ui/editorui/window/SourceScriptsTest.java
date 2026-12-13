package at.felixb.fountainizer.ui.editorui.window;

import at.felixb.fountainizer.ui.editorui.backup.BackupStore;
import at.felixb.fountainizer.ui.editorui.extension.Register;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.script.ScriptSource;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.application.Platform;
import javafx.scene.shape.Circle;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Scripts that come from a source of a plugin, not from a file. */
class SourceScriptsTest {

    @BeforeAll
    static void startJavaFx() throws Exception {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
        fx(() -> {
            Theme.use(Palettes.builtIn().getFirst());
            return null;
        });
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

    private static ScriptSource source(String key) {
        return new ScriptSource("at.share", key, "Geteilt: " + key, Optional.of(new Circle(4)),
                Optional.of("Mit 2 Personen geteilt"),
                text -> CompletableFuture.completedFuture(ScriptSource.SaveResult.SAVED));
    }

    @Test
    void theScriptOfASourceHasItsTitleItsMarkAndItsBackups() throws Exception {
        fx(() -> {
            ScriptDocument document = new ScriptDocument(new Register<>(() -> { }));
            document.openSource(source("42"), "INT. RAUM - TAG\n");
            assertEquals("Geteilt: 42", document.nameProperty().get());
            assertEquals("Geteilt: 42", document.tabTitle().getText(), "the text of the source counts as saved");
            assertNotNull(document.tabTitle().getGraphic());
            assertEquals("Mit 2 Personen geteilt", document.tabTitle().getTooltip().getText());
            assertEquals(BackupStore.keyFor("at.share", "42"), document.backupKey());
            assertEquals(Optional.empty(), document.file());
            assertFalse(document.isUnused());
            assertTrue(document.editsSinceBackup() > 0, "backed up even if it is never changed");

            document.replaceText("INT. RAUM - NACHT\n");
            assertTrue(document.tabTitle().getText().startsWith("•"));
            document.savedAtSource("INT. RAUM - NACHT\n");
            assertEquals("Geteilt: 42", document.tabTitle().getText());
            document.close();
            return null;
        });
    }

    @Test
    void aRestoredScriptGetsTheTextOfItsSourceOnceThePluginOpensItAgain() throws Exception {
        fx(() -> {
            ScriptDocument document = new ScriptDocument(new Register<>(() -> { }));
            ScriptSource.Reference reference = new ScriptSource.Reference("at.share", "42");
            document.restoring(BackupStore.keyFor("at.share", "42"));
            document.restoringSource(reference);
            document.restored("Aus der Sicherung\n");
            assertEquals(Optional.of(reference), document.sourceReference());
            assertEquals(Optional.empty(), document.source());

            document.sourceReopened(source("42"), "Vom Server\n");
            assertEquals("Vom Server\n", document.text());
            assertEquals("Geteilt: 42", document.tabTitle().getText());

            document.restored("Eine späte Sicherung\n"); // the backup came after the source: the source's text stays
            assertEquals("Vom Server\n", document.text());
            document.close();
            return null;
        });
    }

    @Test
    void aSourceThatIsOpenAlreadyIsFound() throws Exception {
        fx(() -> {
            ScriptDocument shared = new ScriptDocument(new Register<>(() -> { }));
            shared.openSource(source("42"), "");
            ScriptDocument other = new ScriptDocument(new Register<>(() -> { }));
            assertEquals(Optional.of(shared), Workspace.withSource(List.of(other, shared),
                    new ScriptSource.Reference("at.share", "42")));
            assertEquals(Optional.empty(), Workspace.withSource(List.of(other, shared),
                    new ScriptSource.Reference("at.share", "43")));
            shared.close();
            other.close();
            return null;
        });
    }
}
