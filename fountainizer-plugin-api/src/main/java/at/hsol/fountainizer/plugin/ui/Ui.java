package at.hsol.fountainizer.plugin.ui;

import at.hsol.fountainizer.plugin.Registration;

/** What a plugin adds to the windows of the editor (spec 7). */
public interface Ui {

    /**
     * Adds a small element at the right of the bar under the editor (spec 7.4); the editor shows it under every
     * editor and follows its values.
     *
     * @throws IllegalArgumentException if the plugin has an element with the same id already
     */
    Registration addStatusItem(StatusItem item);

    /** Shows a notice in the window in front (spec 7.7); it goes away by itself or with a click. */
    void showNotice(NoticeLevel level, String text);
}
