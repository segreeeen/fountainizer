package at.hsol.fountainizer.ui.editorui.editor;

/**
 * A place in the text that moves with it (plugin spec, 8.3): text inserted or removed before it moves it, text
 * inserted exactly at it goes before or behind it as its {@link Gravity} says, and if the text around it is removed,
 * it stays where the removal was.
 * <p>
 * The editor moves it on the JavaFX thread; {@link #position()} can be read from any thread. It holds until it is
 * released, by its holder or because the script is closed; then it stays where it was last.
 */
public final class TextAnchor {

    private final Gravity gravity;
    private volatile int position;
    private volatile boolean released;

    TextAnchor(int position, Gravity gravity) {
        this.position = position;
        this.gravity = gravity;
    }

    /** Where it is now. */
    public int position() {
        return position;
    }

    public Gravity gravity() {
        return gravity;
    }

    /** It no longer moves; the editor forgets it with the next change. */
    public void release() {
        released = true;
    }

    public boolean isReleased() {
        return released;
    }

    /** Moves it through one step of changes; on the JavaFX thread. */
    void move(ChangeSet step) {
        int moved = position;
        for (TextChange change : step.changes()) {
            moved = ChangeHistory.map(moved, change, gravity);
        }
        position = moved;
    }
}
