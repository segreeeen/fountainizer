package at.felixb.fountainizer.ui.editorui.theme;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.theme.Palette;

import java.util.Locale;
import java.util.Optional;
import java.util.Arrays;

/**
 * What a color of a {@link Palette} is used for. Each role is a looked-up CSS color in the stylesheets:
 * {@code HEADING} is {@code -fe-heading}.
 */
public enum PaletteRole {

    WINDOW_BACKGROUND(Section.INTERFACE, MessageKey.PALETTE_ROLE_WINDOW_BACKGROUND),
    UI_TEXT(Section.INTERFACE, MessageKey.PALETTE_ROLE_UI_TEXT),
    ACCENT(Section.INTERFACE, MessageKey.PALETTE_ROLE_ACCENT),
    EDITOR_BACKGROUND(Section.EDITOR, MessageKey.PALETTE_ROLE_EDITOR_BACKGROUND),
    EDITOR_TEXT(Section.EDITOR, MessageKey.PALETTE_ROLE_EDITOR_TEXT),
    SELECTION(Section.EDITOR, MessageKey.PALETTE_ROLE_SELECTION),
    CARET(Section.EDITOR, MessageKey.PALETTE_ROLE_CARET),
    CURRENT_LINE(Section.EDITOR, MessageKey.PALETTE_ROLE_CURRENT_LINE),
    LINE_NUMBER_BACKGROUND(Section.EDITOR, MessageKey.PALETTE_ROLE_LINE_NUMBER_BACKGROUND),
    LINE_NUMBER_TEXT(Section.EDITOR, MessageKey.PALETTE_ROLE_LINE_NUMBER_TEXT),
    HEADING(Section.LINE_TYPES, MessageKey.ELEMENT_HEADING),
    CHARACTER(Section.LINE_TYPES, MessageKey.ELEMENT_CHARACTER),
    DIALOGUE(Section.LINE_TYPES, MessageKey.ELEMENT_DIALOGUE),
    PARENTHETICAL(Section.LINE_TYPES, MessageKey.ELEMENT_PARENTHETICAL),
    TRANSITION(Section.LINE_TYPES, MessageKey.ELEMENT_TRANSITION),
    ACTION(Section.LINE_TYPES, MessageKey.ELEMENT_ACTION),
    LYRICS(Section.LINE_TYPES, MessageKey.ELEMENT_LYRICS),
    CENTERED(Section.LINE_TYPES, MessageKey.ELEMENT_CENTERED),
    SECTION(Section.LINE_TYPES, MessageKey.PALETTE_ROLE_SECTION),
    SYNOPSIS(Section.LINE_TYPES, MessageKey.PALETTE_ROLE_SYNOPSIS),
    PAGE_BREAK(Section.LINE_TYPES, MessageKey.PALETTE_ROLE_PAGE_BREAK),
    TITLE_PAGE(Section.LINE_TYPES, MessageKey.PALETTE_ROLE_TITLE_PAGE),
    COMMENT(Section.LINE_TYPES, MessageKey.PALETTE_ROLE_COMMENT);

    /** Where a role is shown in the settings. */
    enum Section {
        INTERFACE(MessageKey.PALETTE_SECTION_INTERFACE),
        EDITOR(MessageKey.PALETTE_SECTION_EDITOR),
        LINE_TYPES(MessageKey.PALETTE_SECTION_LINE_TYPES);

        private final MessageKey messageKey;

        Section(MessageKey messageKey) {
            this.messageKey = messageKey;
        }

        MessageKey messageKey() {
            return messageKey;
        }
    }

    private final Section section;
    private final MessageKey messageKey;

    PaletteRole(Section section, MessageKey messageKey) {
        this.section = section;
        this.messageKey = messageKey;
    }

    Section section() {
        return section;
    }

    /** The name in palette files: {@code LINE_NUMBER_TEXT} is {@code line-number-text}. */
    public String key() {
        return name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** The looked-up color in the stylesheets: {@code -fe-line-number-text}. */
    String cssName() {
        return "-fe-" + key();
    }

    MessageKey messageKey() {
        return messageKey;
    }

    /** The role whose looked-up color is {@code cssName}, such as {@code -fe-accent}. */
    public static Optional<PaletteRole> ofCssName(String cssName) {
        return Arrays.stream(values()).filter(role -> role.cssName().equals(cssName)).findFirst();
    }
}
