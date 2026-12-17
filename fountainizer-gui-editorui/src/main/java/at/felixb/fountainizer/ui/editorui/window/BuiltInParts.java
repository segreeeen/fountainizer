package at.felixb.fountainizer.ui.editorui.window;

import at.felixb.fountainizer.ui.editorui.common.Icon;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.common.Question;
import at.felixb.fountainizer.ui.editorui.details.DetailsView;
import at.felixb.fountainizer.ui.editorui.details.ScriptDetailsPane;
import at.felixb.fountainizer.ui.editorui.dock.DockLayout;
import at.felixb.fountainizer.ui.editorui.editor.EditorZoom;
import at.felixb.fountainizer.ui.editorui.editor.ScriptEditor;
import at.felixb.fountainizer.ui.editorui.editor.StatusItem;
import at.felixb.fountainizer.ui.editorui.editor.ZoomControls;
import at.felixb.fountainizer.ui.editorui.extension.Origin;
import at.felixb.fountainizer.ui.editorui.extension.Register;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import at.felixb.fountainizer.ui.editorui.text.EmphasisScanner.Kind;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.beans.property.Property;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextInputControl;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The editor's own actions, menus, toolbar buttons, the zoom in the bar under the editor, and its panes with the
 * views of the script details. They are added to the
 * {@link Extensions} like those of a plugin, as the first block of every place, and look exactly as they did before
 * the places could be extended.
 */
final class BuiltInParts {

    private final Extensions extensions;
    private final Map<EditorAction, WindowAction> actions = new EnumMap<>(EditorAction.class);

    private BuiltInParts(Extensions extensions) {
        this.extensions = extensions;
    }

    static void addTo(Extensions extensions) {
        BuiltInParts parts = new BuiltInParts(extensions);
        parts.addActions();
        parts.addMenus();
        parts.addToolbar();
        extensions.statusItems().add(Origin.EDITOR, new StatusItem("zoom", scope -> new ZoomControls().node()));
        parts.addPanes();
    }

    /**
     * Every action that is done in a window. Completing a name and the actions on lines are left out: the editor
     * runs them itself when their keys are pressed in it.
     */
    private void addActions() {
        for (EditorAction action : EditorAction.values()) {
            WindowAction windowAction = windowAction(action);
            if (windowAction != null) {
                actions.put(action, windowAction);
                extensions.addAction(Origin.EDITOR, windowAction);
            }
        }
    }

    /** What {@code action} does in a window; null if the editor runs it itself. */
    private static WindowAction windowAction(EditorAction action) {
        return switch (action) {
            case NEW -> running(action, window -> window.workspace().newScript(window));
            case OPEN -> running(action, window -> window.workspace().open(window));
            case SAVE -> onScript(action, (window, script) -> window.workspace().save(window, script));
            case SAVE_AS -> onScript(action, (window, script) -> window.workspace().saveAs(window, script));
            case EXPORT -> onScript(action, (window, script) -> window.workspace().export(window, script));
            case PROPERTIES -> onScript(action, (window, script) -> window.workspace().showProperties(window, script));
            case VERSIONS -> onScript(action, (window, script) -> window.workspace().showVersions(window, script));
            case UNSAVED -> running(action, window -> window.workspace().showUnsavedScripts(window));
            case CLOSE_TAB -> onScript(action, (window, script) -> window.workspace().close(script));
            case SETTINGS -> running(action, window -> window.workspace().showSettings(window));
            case QUIT -> running(action, window -> window.workspace().quit());
            case BOLD -> showingEmphasis(action, Kind.BOLD);
            case ITALIC -> showingEmphasis(action, Kind.ITALIC);
            case UNDERLINE -> showingEmphasis(action, Kind.UNDERLINE);
            case NOTE, BONEYARD, HEADING, CHARACTER, TRANSITION, CENTERED, LYRICS,
                 PAGE_BREAK -> onScript(action, (window, script) -> script.run(action));
            case FIX_SCENE_NUMBERS -> onScript(action, (window, script) -> {
                if (Question.of(window.stage(), Messages.get(MessageKey.FIX_SCENE_NUMBERS_HEADER),
                        Messages.get(MessageKey.FIX_SCENE_NUMBERS_TEXT))
                        .yes(Messages.get(MessageKey.FIX_SCENE_NUMBERS_DO)).ask()) {
                    script.fixSceneNumbers();
                }
            });
            case ZOOM_IN -> running(action, window -> Theme.useEditorZoom(EditorZoom.larger(zoom())));
            case ZOOM_OUT -> running(action, window -> Theme.useEditorZoom(EditorZoom.smaller(zoom())));
            case ZOOM_RESET -> running(action, window -> Theme.useEditorZoom(EditorZoom.DEFAULT));
            case FIND -> running(action, EditorWindow::openSearchBar);
            case FIND_REPLACE -> running(action, EditorWindow::openFind);
            case TOOLBAR -> switching(action, window -> window.barShownProperty(DockLayout.TOOLBAR));
            case SEARCH -> switching(action, window -> window.barShownProperty(DockLayout.SEARCH));
            case PREVIEW -> switching(action, window -> window.paneShownProperty(DockLayout.PREVIEW));
            case DETAILS -> switching(action, window -> window.paneShownProperty(DockLayout.DETAILS));
            case RESET_LAYOUT -> running(action, EditorWindow::resetLayout);
            case GUIDE -> running(action, window -> window.workspace().showGuide());
            case EXAMPLE -> running(action, window -> window.workspace().openExample(window));
            case WHATS_NEW -> running(action, window -> window.workspace().showWhatsNew());
            case REPORT_PROBLEM -> running(action, window -> window.workspace().reportProblem(window));
            case LOG_FOLDER -> running(action, window -> window.workspace().openLogFolder());
            case CHECK_UPDATES -> running(action, window -> window.workspace().checkForUpdates(window));
            case ABOUT -> running(action, window -> window.workspace().showAbout(window));
            case COMPLETE_NAME, NEW_ELEMENT, NEW_LINE, TAB_IN_DIALOGUE, MOVE_UP, MOVE_DOWN, SCROLL_UP, SCROLL_DOWN,
                 SHOW_IN_DETAILS -> null;
        };
    }

    private static int zoom() {
        return Theme.editorZoomProperty().get();
    }

    /** An action on the window it is started in. */
    private static WindowAction running(EditorAction action, Consumer<EditorWindow> run) {
        return WindowAction.running(action, Messages.get(action.messageKey()), target -> run.accept(target.window()))
                .withTip(Messages.get(action.tipKey()));
    }

    /** Bold, italic or underline: its button shows whether the text at the cursor has it. */
    private static WindowAction showingEmphasis(EditorAction action, Kind kind) {
        return WindowAction.showingState(action, Messages.get(action.messageKey()),
                        target -> target.script().ifPresent(script -> script.run(action)),
                        window -> window.emphasisShown(kind))
                .withTip(Messages.get(action.tipKey()));
    }

    /** An action on the script it is for; without a script it does nothing. */
    private static WindowAction onScript(EditorAction action, ScriptRun run) {
        return WindowAction.running(action, Messages.get(action.messageKey()),
                        target -> target.script().ifPresent(script -> run.run(target.window(), script)))
                .withTip(Messages.get(action.tipKey()));
    }

    private static WindowAction switching(EditorAction action,
                                          Function<EditorWindow, ? extends Property<Boolean>> state) {
        return WindowAction.switching(action, Messages.get(action.messageKey()), state);
    }

    /** What an action does with its script, in the window it was started in. */
    @FunctionalInterface
    private interface ScriptRun {
        void run(EditorWindow window, ScriptDocument script);
    }

    /**
     * The menus File, Edit and View, in the order they always had, and the context menus of the
     * editor and of a tab.
     */
    private void addMenus() {
        Menus menus = extensions.menus();
        menus.addToBar(Origin.EDITOR, Menus.FILE, Messages.get(MessageKey.MENU_FILE));
        menus.addToBar(Origin.EDITOR, Menus.EDIT, Messages.get(MessageKey.MENU_EDIT));
        menus.addToBar(Origin.EDITOR, Menus.VIEW, Messages.get(MessageKey.MENU_VIEW));
        menus.addToBar(Origin.EDITOR, Menus.PLUGINS, Messages.get(MessageKey.MENU_PLUGINS)); // only with entries
        menus.addToBar(Origin.EDITOR, Menus.HELP, Messages.get(MessageKey.MENU_HELP));

        add(Menus.FILE, EditorAction.NEW, EditorAction.OPEN);
        menus.add(Origin.EDITOR, Menus.FILE, new MenuEntry.Custom(target -> target.window().recentFilesMenu()));
        add(Menus.FILE, null, EditorAction.SAVE, EditorAction.SAVE_AS,
                null, EditorAction.EXPORT, EditorAction.PROPERTIES,
                null, EditorAction.VERSIONS, EditorAction.UNSAVED,
                null, EditorAction.CLOSE_TAB,
                null, EditorAction.SETTINGS,
                null, EditorAction.QUIT);

        menus.add(Origin.EDITOR, Menus.EDIT, new MenuEntry.Custom(target -> target.window().clipboardItem(
                MessageKey.MENU_EDIT_CUT, "Shortcut+X", TextInputControl::cut, ScriptEditor::cut)));
        menus.add(Origin.EDITOR, Menus.EDIT, new MenuEntry.Custom(target -> target.window().clipboardItem(
                MessageKey.MENU_EDIT_COPY, "Shortcut+C", TextInputControl::copy, ScriptEditor::copy)));
        menus.add(Origin.EDITOR, Menus.EDIT, new MenuEntry.Custom(target -> target.window().clipboardItem(
                MessageKey.MENU_EDIT_PASTE, "Shortcut+V", TextInputControl::paste, ScriptEditor::paste)));
        add(Menus.EDIT, null, EditorAction.FIND_REPLACE, null, EditorAction.FIX_SCENE_NUMBERS);

        add(Menus.VIEW, EditorAction.TOOLBAR, EditorAction.SEARCH, EditorAction.PREVIEW, EditorAction.DETAILS,
                null, EditorAction.RESET_LAYOUT);

        add(Menus.HELP, EditorAction.GUIDE, EditorAction.EXAMPLE, EditorAction.WHATS_NEW,
                null, EditorAction.REPORT_PROBLEM, EditorAction.LOG_FOLDER,
                null, EditorAction.CHECK_UPDATES, EditorAction.ABOUT);

        // the context menu of the editor: the clipboard, for the editor it was opened in
        onEditorScript(MessageKey.MENU_EDIT_CUT, ScriptEditor::cut);
        onEditorScript(MessageKey.MENU_EDIT_COPY, ScriptEditor::copy);
        onEditorScript(MessageKey.MENU_EDIT_PASTE, ScriptEditor::paste);

        // the context menu of a tab, for the script of that tab
        onTabScript(MessageKey.TAB_MOVE_TO_NEW_WINDOW, (window, script) -> window.workspace().moveToNewWindow(script));
        onTabScript(MessageKey.TAB_CLOSE, (window, script) -> window.workspace().close(script));
    }

    /** An entry of the context menu of the editor, for the editor of the script the menu was opened for. */
    private void onEditorScript(MessageKey name, Consumer<ScriptEditor> run) {
        extensions.menus().add(Origin.EDITOR, Menus.EDITOR_CONTEXT, new MenuEntry.Custom(target ->
                item(name, () -> target.script().ifPresent(script -> run.accept(script.editor())))));
    }

    /** An entry of the context menu of a tab, for the script of that tab. */
    private void onTabScript(MessageKey name, ScriptRun run) {
        extensions.menus().add(Origin.EDITOR, Menus.TAB_CONTEXT, new MenuEntry.Custom(target ->
                item(name, () -> target.script().ifPresent(script -> run.run(target.window(), script)))));
    }

    private static MenuItem item(MessageKey name, Runnable run) {
        MenuItem item = new MenuItem(Messages.get(name));
        item.setOnAction(event -> run.run());
        return item;
    }

    /** Emphasis and the Fountain elements, in the order they always had. */
    private void addToolbar() {
        button(EditorAction.BOLD, "B", "toolbar-bold");
        button(EditorAction.ITALIC, "I", "toolbar-italic");
        button(EditorAction.UNDERLINE, "U", "toolbar-underline");
        extensions.addToToolbar(Origin.EDITOR, ToolbarEntry.SEPARATOR);
        buttons(EditorAction.NOTE, EditorAction.BONEYARD);
        extensions.addToToolbar(Origin.EDITOR, ToolbarEntry.SEPARATOR);
        buttons(EditorAction.HEADING, EditorAction.CHARACTER, EditorAction.TRANSITION, EditorAction.CENTERED,
                EditorAction.LYRICS);
        extensions.addToToolbar(Origin.EDITOR, ToolbarEntry.SEPARATOR);
        buttons(EditorAction.PAGE_BREAK);
        extensions.addToToolbar(Origin.EDITOR, ToolbarEntry.SEPARATOR);
        buttons(EditorAction.FIX_SCENE_NUMBERS);
    }

    private void button(EditorAction action, String text, String styleClass) {
        extensions.addToToolbar(Origin.EDITOR, new ToolbarEntry.ActionButton(actions.get(action), text, styleClass));
    }

    /** Buttons with the names of the actions on them. */
    private void buttons(EditorAction... toolbarActions) {
        for (EditorAction action : toolbarActions) {
            button(action, Messages.get(action.messageKey()), null);
        }
    }

    /** The preview and the script details with their views. */
    private void addPanes() {
        extensions.panes().add(Origin.EDITOR, new PaneEntry(DockLayout.PREVIEW, EditorWindow::previewPane));
        extensions.panes().add(Origin.EDITOR, new PaneEntry(DockLayout.DETAILS, EditorWindow::detailsPane));
        Register<DetailsView> views = extensions.detailsViews();
        views.add(Origin.EDITOR, new DetailsView(DockLayout.SCENES_VIEW, Messages.get(MessageKey.VIEW_SCENES),
                Icon.SCENES::node, ScriptDetailsPane::scenes));
        views.add(Origin.EDITOR, new DetailsView(DockLayout.SECTIONS_VIEW, Messages.get(MessageKey.VIEW_SECTIONS),
                Icon.SECTIONS::node, ScriptDetailsPane::sections));
        views.add(Origin.EDITOR, new DetailsView(DockLayout.CHARACTERS_VIEW,
                Messages.get(MessageKey.VIEW_CHARACTERS), Icon.CHARACTERS::node, ScriptDetailsPane::characters));
        views.add(Origin.EDITOR, new DetailsView(DockLayout.NOTES_VIEW, Messages.get(MessageKey.VIEW_NOTES),
                Icon.NOTES::node, ScriptDetailsPane::notes));
    }

    /** Adds the actions to {@code menu} in this order; null stands for a line. */
    private void add(String menu, EditorAction... entries) {
        for (EditorAction action : entries) {
            MenuEntry entry = action == null ? MenuEntry.SEPARATOR : new MenuEntry.ActionItem(actions.get(action));
            extensions.menus().add(Origin.EDITOR, menu, entry);
        }
    }
}
