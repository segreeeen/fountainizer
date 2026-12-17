package at.felixb.fountainizer.ui.editorui.text;

import java.util.ArrayList;
import java.util.List;

/**
 * Writes the place of every scene among the scenes into its heading ({@code #12#}), so the numbers stay the same when
 * scenes are added or taken away. A number already written there ({@code #2A#}) is replaced by the place.
 */
public final class SceneNumbering {

    private SceneNumbering() {
    }

    /**
     * The changes that end each heading of {@code scenes} with the place of its scene, in the order of the text: a
     * written number is replaced, a missing one added. None for a heading that has its place written already.
     *
     * @param text   the text of the editor the scenes were found in
     * @param scenes the scenes of {@code text}, with the lines of their headings
     */
    public static List<CharacterRenaming.Edit> fixed(String text, List<ScriptOutline.Scene> scenes) {
        List<CharacterRenaming.Edit> edits = new ArrayList<>();
        int line = 0;
        int lineStart = 0;
        for (ScriptOutline.Scene scene : scenes) { // in the order of the text
            String place = Integer.toString(scene.number());
            if (scene.written() && scene.sceneNumber().equals(place)) {
                continue;
            }
            while (line < scene.line()) {
                int next = text.indexOf('\n', lineStart);
                if (next < 0) {
                    return edits; // the scenes do not belong to this text
                }
                lineStart = next + 1;
                line++;
            }
            int lineEnd = text.indexOf('\n', lineStart);
            String content = text.substring(lineStart, lineEnd < 0 ? text.length() : lineEnd);
            int numberStart = scene.written() ? content.lastIndexOf("#" + scene.sceneNumber() + "#") : -1;
            // the number takes the place of the written one, or of the spaces at the end of the line
            int start = lineStart + (numberStart >= 0 ? numberStart : content.stripTrailing().length());
            String replacement = (numberStart >= 0 ? "" : " ") + "#" + place + "#";
            edits.add(new CharacterRenaming.Edit(start, lineStart + content.length(), replacement));
        }
        return edits;
    }
}
