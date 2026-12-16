package at.felixb.fountainizer.ui.editorui.theme;

import at.felixb.fountainizer.ui.editorui.editor.EditorZoom;
import at.felixb.fountainizer.ui.editorui.settings.EditorSettings;
import at.felixb.fountainizer.ui.editorui.settings.PageSetup;
import at.felixb.fountainizer.ui.editorui.settings.ScriptPageLayout;
import at.felixb.fountainizer.ui.editorui.theme.Palette;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import javafx.application.ColorScheme;
import javafx.beans.binding.Bindings;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.Scene;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.layout.HeaderBar;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/**
 * Gives every window of the editor, dialogs included, the chosen {@link Palette}, the flat look of the
 * controls (flat.css) and the editor's stylesheet. The palette is a stylesheet of its own, made from its
 * colors; changing the palette swaps it in all windows at once. Popups (menus, lists) take the styles of the window
 * they open from.
 */
public final class Theme {

    private static final String EDITOR_CSS = Objects.requireNonNull(Theme.class.getResource("editor.css"),
            "editor.css is missing").toExternalForm();
    /** The flat look of the controls, after the palette (its colors) and before editor.css. */
    private static final String FLAT_CSS = Objects.requireNonNull(Theme.class.getResource("flat.css"),
            "flat.css is missing").toExternalForm();

    private static final ReadOnlyObjectWrapper<Palette> PALETTE = new ReadOnlyObjectWrapper<>();
    private static final ReadOnlyBooleanWrapper SCREENPLAY_LAYOUT = new ReadOnlyBooleanWrapper(true);
    private static final ReadOnlyObjectWrapper<PageSetup> PAGE_SETUP =
            new ReadOnlyObjectWrapper<>(PageSetup.defaults());
    /** The layout of {@link #PAGE_SETUP}, for the threads that print (the preview parses in the background). */
    private static volatile ScriptPageLayout pageLayout = PageSetup.defaults().layout();
    private static final ReadOnlyIntegerWrapper EDITOR_ZOOM = new ReadOnlyIntegerWrapper(EditorZoom.DEFAULT);
    private static final ReadOnlyIntegerWrapper LINES_BELOW_CURSOR =
            new ReadOnlyIntegerWrapper(EditorSettings.DEFAULT_LINES_BELOW_CURSOR);
    private static String paletteCss;
    private static boolean installed;

    private Theme() {
    }

    /** The buttons of the system in a window's own title bar: light on a light palette, dark on a dark. */
    public static void colorSystemButtons(Stage stage) {
        HeaderBar.systemColorSchemeProperty(stage).bind(Bindings.createObjectBinding(
                () -> palette() != null && palette().isDark() ? ColorScheme.DARK : ColorScheme.LIGHT,
                paletteProperty()));
    }

    /** Uses {@code palette} now and for every window opened from now on. Call on the JavaFX thread. */
    public static void use(Palette newPalette) {
        String old = paletteCss;
        paletteCss = "data:text/css;base64," + Base64.getEncoder().encodeToString(
                newPalette.css().getBytes(StandardCharsets.UTF_8));
        if (!installed) {
            installed = true;
            Window.getWindows().addListener((ListChangeListener<Window>) change -> {
                while (change.next()) { // how a list change is read
                    change.getAddedSubList().forEach(window -> style(window, null));
                }
            });
        }
        Window.getWindows().forEach(window -> style(window, old));
        PALETTE.set(newPalette);
    }

    public static Palette palette() {
        return PALETTE.get();
    }

    /** The palette in use; for what is not styled by the stylesheets, like the page of the HTML preview. */
    public static ReadOnlyObjectProperty<Palette> paletteProperty() {
        return PALETTE.getReadOnlyProperty();
    }

    /** Whether the editors show the screenplay layout. Call on the JavaFX thread. */
    public static void useScreenplayLayout(boolean on) {
        SCREENPLAY_LAYOUT.set(on);
    }

    public static ReadOnlyBooleanProperty screenplayLayoutProperty() {
        return SCREENPLAY_LAYOUT.getReadOnlyProperty();
    }

    /** The size of the text in all editors, in percent. Call on the JavaFX thread. */
    public static void useEditorZoom(int percent) {
        EDITOR_ZOOM.set(EditorZoom.clamp(percent));
    }

    public static ReadOnlyIntegerProperty editorZoomProperty() {
        return EDITOR_ZOOM.getReadOnlyProperty();
    }

    /** How many lines the editors keep free below the cursor. Call on the JavaFX thread. */
    public static void useLinesBelowCursor(int lines) {
        LINES_BELOW_CURSOR.set(lines);
    }

    public static ReadOnlyIntegerProperty linesBelowCursorProperty() {
        return LINES_BELOW_CURSOR.getReadOnlyProperty();
    }

    private static final ReadOnlyBooleanWrapper SCROLL_TOGETHER =
            new ReadOnlyBooleanWrapper(true);

    /** Whether editors and HTML previews scroll together. Call on the JavaFX thread. */
    public static void useScrollTogether(boolean together) {
        SCROLL_TOGETHER.set(together);
    }

    public static ReadOnlyBooleanProperty scrollTogetherProperty() {
        return SCROLL_TOGETHER.getReadOnlyProperty();
    }

    private static final ReadOnlyBooleanWrapper SUGGEST_CHARACTERS = new ReadOnlyBooleanWrapper(true);

    /**
     * Whether the editors open the list of the characters when Enter begins a new paragraph. Call on the JavaFX
     * thread.
     */
    public static void useSuggestCharacters(boolean suggest) {
        SUGGEST_CHARACTERS.set(suggest);
    }

    public static ReadOnlyBooleanProperty suggestCharactersProperty() {
        return SUGGEST_CHARACTERS.getReadOnlyProperty();
    }

    /** The page layout of all scripts: preview, export and editor follow it. Call on the JavaFX thread. */
    public static void usePageSetup(PageSetup setup) {
        pageLayout = setup.layout();
        PAGE_SETUP.set(setup);
    }

    public static ReadOnlyObjectProperty<PageSetup> pageSetupProperty() {
        return PAGE_SETUP.getReadOnlyProperty();
    }

    /** The page layout in use; from any thread. */
    public static ScriptPageLayout pageLayout() {
        return pageLayout;
    }

    /**
     * Makes {@code dialog} open at the size of its content; call it once the dialog has its owner, content and
     * buttons. On Linux a window keeps the size it was created with: a change right after it opens is undone. Windows
     * get the stylesheets only when they open, and a tab pane has no height before it is styled, so the settings were
     * created only as high as their buttons; and the title bar, which JavaFX adds to the height only once the window is
     * open, was cut off from the content. So the content gets the stylesheets and is measured before the window is
     * created, and the window is created at that size plus the title bar and borders of an open window with title
     * bar, which the window manager gives every window alike. Without such a window JavaFX sizes the dialog itself.
     */
    public static void openAtContentSize(Dialog<?> dialog) {
        DialogPane pane = dialog.getDialogPane();
        style(pane.getScene().getWindow(), null);
        pane.applyCss();
        pane.layout();
        decoratedWindow(dialog.getOwner()).ifPresent(decorated -> {
            double width = pane.prefWidth(-1);
            dialog.setWidth(width + decorated.getWidth() - decorated.getScene().getWidth());
            dialog.setHeight(pane.prefHeight(width) + decorated.getHeight() - decorated.getScene().getHeight());
        });
    }

    /** {@code owner} if it is an open window with the system's title bar, else another such window. */
    private static Optional<Stage> decoratedWindow(Window owner) {
        return Stream.concat(Stream.ofNullable(owner), Window.getWindows().stream())
                .filter(window -> window instanceof Stage stage && stage.getStyle() == StageStyle.DECORATED)
                .filter(window -> window.isShowing() && window.getScene() != null)
                .map(Stage.class::cast)
                .findFirst();
    }

    private static void style(Window window, String oldPaletteCss) {
        Scene scene = window.getScene();
        if (!(window instanceof Stage) || scene == null) {
            return;
        }
        ObservableList<String> stylesheets = scene.getStylesheets();
        if (oldPaletteCss != null) {
            stylesheets.remove(oldPaletteCss);
        }
        if (!stylesheets.contains(paletteCss)) {
            stylesheets.addFirst(paletteCss);
        }
        if (!stylesheets.contains(FLAT_CSS)) {
            stylesheets.add(stylesheets.indexOf(paletteCss) + 1, FLAT_CSS);
        }
        if (!stylesheets.contains(EDITOR_CSS)) {
            stylesheets.add(EDITOR_CSS);
        }
    }
}
