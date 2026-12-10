package at.hsol.fountainizer.plugin.ui;

import at.hsol.fountainizer.plugin.Registration;
import at.hsol.fountainizer.plugin.action.Place;
import at.hsol.fountainizer.plugin.component.Component;

import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * What a plugin adds to the windows of the editor (spec 7). Everything here can be called from any thread. A dialog
 * gives its answer as a {@link CompletableFuture} that the editor completes on the plugin's thread (spec 6.2); the
 * plugin goes on with {@code thenAccept} and does not wait for it.
 */
public interface Ui {

    /**
     * Adds a small element at the right of the bar under the editor (spec 7.4); the editor shows it under every
     * editor and follows its values.
     *
     * @throws IllegalArgumentException if the plugin has an element with the same id already
     */
    Registration addStatusItem(StatusItem item);

    /**
     * Adds a menu to the menu bar (spec 7.2), after "View" and before "Plugins": a place for actions
     * ({@code Action.Builder.showIn}) and submenus. A menu without entries is not shown.
     *
     * @param id   unique among the plugin's menus and submenus; lower-case letters, digits, dots and hyphens
     * @param name the text in the menu bar
     * @throws IllegalArgumentException if the plugin has a menu or submenu with the same id already
     */
    Place addMenu(String id, String name);

    /**
     * Adds a submenu (spec 7.2) at the end of the plugin's entries in {@code inside}: a menu of the editor, one of
     * the plugin's own menus or submenus, or a context menu. A submenu without entries is not shown.
     *
     * @param id   unique among the plugin's menus and submenus; lower-case letters, digits, dots and hyphens
     * @param name the text of its entry
     * @throws IllegalArgumentException if the plugin has a menu or submenu with the same id already, or if
     *                                  {@code inside} is the toolbar
     */
    Place addSubmenu(String id, String name, Place inside);

    /**
     * Adds a pane around the editor (spec 7.3) that shows {@code view}, in every window. It behaves like the
     * editor's own panes: it can be docked at any side, float, be collapsed and hidden, and keeps its place. The menu
     * "View" has an entry to show and hide it. At first it is docked at the right.
     *
     * @throws IllegalArgumentException if the plugin has a pane with the same id already
     */
    PaneHandle addPane(View view);

    /**
     * Adds a view to the script details (spec 7.3), with a tab next to "Scenes", "Characters" and "Notes", in every
     * window.
     *
     * @throws IllegalArgumentException if the plugin has a view with the same id already
     */
    Registration addDetailsView(View view);

    /**
     * Adds a tab to the editor's settings (spec 7.5) that shows {@code content}, usually a {@code Form}. Inputs there
     * that are tied to settings are held back until the user presses OK, as on the editor's own tabs; Cancel leaves
     * the settings as they were. So is a secret typed into a {@code SecretField}.
     */
    Registration addSettingsTab(String name, Component content);

    /** Asks a yes-or-no question in the window in front; true for yes. */
    CompletableFuture<Boolean> confirm(String question);

    /** Asks for a text in the window in front, with {@code suggestion} in the field; empty if the user cancels. */
    CompletableFuture<Optional<String>> askForText(String question, String suggestion);

    /**
     * Shows {@code content}, such as a {@code Form}, in a dialog with OK and Cancel, in the window in front; true for
     * OK. As on a settings tab, inputs tied to settings and secrets are kept only with OK.
     */
    CompletableFuture<Boolean> showDialog(String title, Component content);

    /** Lets the user choose a file to open; empty if the user cancels. */
    CompletableFuture<Optional<Path>> chooseFile(String title);

    /**
     * Lets the user choose a file to open among those with these extensions, such as {@code chooseFile("Model",
     * "Models", "bin", "gguf")}; empty if the user cancels.
     *
     * @param filterName what the files are, shown in the chooser
     * @param extensions without the dot
     */
    CompletableFuture<Optional<Path>> chooseFile(String title, String filterName, String... extensions);

    /** Lets the user choose a folder; empty if the user cancels. */
    CompletableFuture<Optional<Path>> chooseFolder(String title);

    /** Shows that something takes a while, in the bar under the editor (spec 7.7), until it is closed. */
    ProgressHandle showProgress(String title);

    /**
     * Shows that something takes a while, with a button to cancel it: {@code onCancel} runs on the plugin's thread
     * when the user presses it, and from then on {@link ProgressHandle#isCancelled()} is true.
     */
    ProgressHandle showProgress(String title, Runnable onCancel);

    /** Shows a notice in the window in front (spec 7.7); it goes away by itself or with a click. */
    void showNotice(NoticeLevel level, String text);
}
