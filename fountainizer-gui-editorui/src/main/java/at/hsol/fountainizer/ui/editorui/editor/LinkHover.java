package at.hsol.fountainizer.ui.editorui.editor;

import at.hsol.fountainizer.ui.editorui.text.TextSearch;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.model.TwoDimensional.Bias;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * With Strg held, the line under the mouse is underlined and the mouse pointer a hand, if a click there leads
 * somewhere (spec, 4.37): scene headings and character lines.
 */
final class LinkHover {

    private final CodeArea area;
    /** Shows the highlighting again with the new link. */
    private final Runnable changed;
    private Set<Integer> linkLines = Set.of();
    /** The line under the mouse while Strg is held; null: none. */
    private TextSearch.Match link;
    /** Where the mouse was last over the text; null when it is outside. */
    private Point2D mouse;

    LinkHover(CodeArea area, Runnable changed) {
        this.area = area;
        this.changed = changed;
        area.addEventFilter(MouseEvent.MOUSE_MOVED, event -> {
            mouse = new Point2D(event.getX(), event.getY());
            show(event.isShortcutDown());
        });
        area.addEventFilter(MouseEvent.MOUSE_EXITED, event -> {
            mouse = null;
            show(false);
        });
        area.addEventFilter(KeyEvent.KEY_PRESSED, event -> show(event.isShortcutDown()));
        area.addEventFilter(KeyEvent.KEY_RELEASED, event -> show(event.isShortcutDown()));
    }

    /** The lines from which a click with Strg leads somewhere. */
    void useLinkLines(Set<Integer> lines) {
        linkLines = Set.copyOf(lines);
        show(false);
    }

    /** The part of the line under the mouse to underline; none without Strg or where a click leads nowhere. */
    Optional<TextSearch.Match> link() {
        return Optional.ofNullable(link);
    }

    private void show(boolean shortcutDown) {
        TextSearch.Match wanted = shortcutDown ? underMouse().orElse(null) : null;
        area.setCursor(wanted == null ? null : Cursor.HAND); // null: the pointer of the text
        if (!Objects.equals(wanted, link)) {
            link = wanted;
            changed.run();
        }
    }

    /** The text of the line under the mouse, without the blanks around it, if a click there leads somewhere. */
    private Optional<TextSearch.Match> underMouse() {
        if (mouse == null) {
            return Optional.empty();
        }
        int position = area.hit(mouse.getX(), mouse.getY()).getInsertionIndex();
        int line = area.offsetToPosition(position, Bias.Forward).getMajor();
        if (!linkLines.contains(line)) {
            return Optional.empty();
        }
        String text = area.getParagraph(line).getText();
        int start = text.length() - text.stripLeading().length();
        int end = text.stripTrailing().length();
        int lineStart = area.getAbsolutePosition(line, 0);
        return end > start ? Optional.of(new TextSearch.Match(lineStart + start, lineStart + end)) : Optional.empty();
    }
}
