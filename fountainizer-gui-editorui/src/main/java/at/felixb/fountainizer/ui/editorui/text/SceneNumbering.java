package at.felixb.fountainizer.ui.editorui.text;

import java.util.ArrayList;
import java.util.List;

/**
 * Writes the counted number of every scene without a number of its own into its heading ({@code #12#}), so the
 * numbers stay the same when scenes are added or taken away.
 */
public final class SceneNumbering {

    private SceneNumbering() {
    }

    /**
     * The changes that put the scene number at the end of each heading of {@code scenes} that has none written, in
     * the order of the text; none if every scene has its number.
     *
     * @param text   the text of the editor the scenes were found in
     * @param scenes the scenes of {@code text}, with the lines of their headings
     */
    public static List<CharacterRenaming.Edit> fixed(String text, List<ScriptOutline.Scene> scenes) {
        List<CharacterRenaming.Edit> edits = new ArrayList<>();
        int line = 0;
        int lineStart = 0;
        for (ScriptOutline.Scene scene : scenes) { // in the order of the text
            if (scene.written()) {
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
            // the number takes the place of spaces at the end of the line
            int end = lineStart + content.stripTrailing().length();
            edits.add(new CharacterRenaming.Edit(end, lineStart + content.length(), " #" + scene.sceneNumber() + "#"));
        }
        return edits;
    }
}
