package at.hsol.fountainizer.ui.editorui.theme;

import at.hsol.fountainizer.ui.editorui.theme.Palette;

import java.util.Locale;

/**
 * What a color of a {@link Palette} is used for (spec, 4.10). Each role is a looked-up CSS color in the stylesheets:
 * {@code HEADING} is {@code -fe-heading}.
 */
public enum PaletteRole {

    WINDOW_BACKGROUND(Section.INTERFACE),
    UI_TEXT(Section.INTERFACE),
    ACCENT(Section.INTERFACE),
    EDITOR_BACKGROUND(Section.EDITOR),
    EDITOR_TEXT(Section.EDITOR),
    SELECTION(Section.EDITOR),
    CARET(Section.EDITOR),
    CURRENT_LINE(Section.EDITOR),
    LINE_NUMBER_BACKGROUND(Section.EDITOR),
    LINE_NUMBER_TEXT(Section.EDITOR),
    HEADING(Section.LINE_TYPES),
    CHARACTER(Section.LINE_TYPES),
    DIALOGUE(Section.LINE_TYPES),
    PARENTHETICAL(Section.LINE_TYPES),
    TRANSITION(Section.LINE_TYPES),
    ACTION(Section.LINE_TYPES),
    LYRICS(Section.LINE_TYPES),
    CENTERED(Section.LINE_TYPES),
    PAGE_BREAK(Section.LINE_TYPES),
    TITLE_PAGE(Section.LINE_TYPES),
    COMMENT(Section.LINE_TYPES);

    /** Where a role is shown in the settings. */
    enum Section {
        INTERFACE, EDITOR, LINE_TYPES;

        String messageKey() {
            return "palette.section." + name().toLowerCase(Locale.ROOT);
        }
    }

    private final Section section;

    PaletteRole(Section section) {
        this.section = section;
    }

    Section section() {
        return section;
    }

    /** The name in palette files: {@code LINE_NUMBER_TEXT} is {@code line-number-text}. */
    String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** The looked-up color in the stylesheets: {@code -fe-line-number-text}. */
    String cssName() {
        return "-fe-" + key();
    }

    String messageKey() {
        return "palette.role." + key();
    }
}
