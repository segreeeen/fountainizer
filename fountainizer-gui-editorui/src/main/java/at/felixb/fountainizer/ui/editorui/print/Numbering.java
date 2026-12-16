package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What is numbered in print.
 *
 * @param pages    the pages
 * @param takes    the takes, beside the names over the dialogues
 * @param numbered the other kinds of lines: of {@link #COUNTED}
 */
record Numbering(boolean pages, boolean takes, Set<LineType> numbered) {

    /** The kinds of lines that can be numbered besides takes and pages. */
    static final Set<LineType> COUNTED = Set.of(LineType.HEADING, LineType.ACTION, LineType.TRANSITION,
            LineType.CENTERED, LineType.LYRICS);
    /** The kinds of lines, in the order they are offered; {@link LineType#CHARACTER} for the takes. */
    static final Map<LineType, MessageKey> KINDS = kinds();
    /** How the names of characters can be set, with their labels, in this order. */
    static final Map<TextEmphasis, MessageKey> NAME_STYLES = new EnumMap<>(Map.of(
            TextEmphasis.BOLD, MessageKey.EXPORT_NAMES_BOLD,
            TextEmphasis.ITALIC, MessageKey.EXPORT_NAMES_ITALIC,
            TextEmphasis.UNDERLINE, MessageKey.EXPORT_NAMES_UNDERLINE));

    Numbering {
        numbered = Set.copyOf(numbered);
    }

    private static Map<LineType, MessageKey> kinds() {
        Map<LineType, MessageKey> kinds = new LinkedHashMap<>();
        kinds.put(LineType.HEADING, MessageKey.NUMBERING_SCENES);
        kinds.put(LineType.CHARACTER, MessageKey.NUMBERING_TAKES);
        kinds.put(LineType.ACTION, MessageKey.NUMBERING_ACTION);
        kinds.put(LineType.TRANSITION, MessageKey.NUMBERING_TRANSITIONS);
        kinds.put(LineType.CENTERED, MessageKey.NUMBERING_CENTERED);
        kinds.put(LineType.LYRICS, MessageKey.NUMBERING_LYRICS);
        return Collections.unmodifiableMap(kinds);
    }

    /** Whether lines of {@code type} are numbered: for {@link LineType#CHARACTER}, the takes. */
    boolean contains(LineType type) {
        return type == LineType.CHARACTER ? takes : numbered.contains(type);
    }

    /** What is numbered in a few words, as "Seiten, Takes"; "keine" for nothing. */
    String summary() {
        List<String> names = new ArrayList<>();
        if (pages) {
            names.add(Messages.get(MessageKey.NUMBERING_PAGES));
        }
        KINDS.forEach((type, key) -> {
            if (contains(type)) {
                names.add(Messages.get(key));
            }
        });
        return names.isEmpty() ? Messages.get(MessageKey.EXPORT_NUMBERING_NONE) : String.join(", ", names);
    }
}
