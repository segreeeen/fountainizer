package at.felixb.fountainizer.ui.editorui.details;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The view "Abschnitte" of the script details: the sections of the script in front as a tree. At first only the
 * sections of the top level are shown ({@code # Act 1}). The arrow before a section opens it: below its title its
 * synopsis, then the sections inside it ({@code ## Arrival}), indented, which open the same way. Choosing a section
 * puts the cursor at its line. The tree follows the text: it changes whenever the script has been parsed.
 */
public final class SectionsView implements DetailsContent {

    /** How far each level is indented, in pixels. */
    private static final double INDENT = 14;

    /**
     * A section as an entry of the list.
     *
     * @param section the section
     * @param depth   0 for a section in no other, 1 for one inside it, and so on
     * @param key     its place in the tree, as "1.2" for the second section in the first; it stays the same while
     *                text is typed elsewhere, so the section stays open
     */
    record Row(ScriptOutline.Section section, int depth, String key) {

        boolean opens() {
            return !section.synopsis().isEmpty() || !section.sections().isEmpty();
        }
    }

    private final DetailsList<Row> list = new DetailsList<>("sections-list",
            Messages.get(MessageKey.SECTIONS_NONE), SectionEntry::new, this::goTo,
            (row, query) -> DetailsList.contains(row.section().title(), query)
                    || DetailsList.contains(row.section().synopsis(), query));
    /** The sections opened, by their keys. */
    private final OpenEntries<String> open = new OpenEntries<>(this::showRows);
    private final ChangeListener<ScriptOutline> outlineChanged = (observable, old, outline) -> showRows();
    private ScriptDocument document;

    public SectionsView() {
        list.identifiedBy(Row::key);
    }

    @Override
    public Node node() {
        return list.node();
    }

    /** Shows the sections of {@code shown}, the script in front, and follows them; none without a script. */
    @Override
    public void follow(ScriptDocument shown) {
        if (document != null) {
            document.outlineProperty().removeListener(outlineChanged);
        }
        if (document != shown) {
            open.closeAll(); // another script: its sections are closed
        }
        document = shown;
        if (document != null) {
            document.outlineProperty().addListener(outlineChanged);
        }
        showRows();
    }

    private void showRows() {
        List<ScriptOutline.Section> sections = document == null ? List.of()
                : document.outlineProperty().get().sections();
        List<Row> rows = new ArrayList<>();
        addRows(rows, sections, 0, "");
        list.show(rows);
    }

    /** Adds the rows of {@code sections} and, of those that are open, the rows of the sections inside them. */
    private void addRows(List<Row> rows, List<ScriptOutline.Section> sections, int depth, String parentKey) {
        for (int i = 0; i < sections.size(); i++) { // a loop: the place of a section is part of its key
            Row row = new Row(sections.get(i), depth, parentKey + (i + 1));
            rows.add(row);
            if (open.isOpen(row.key())) {
                addRows(rows, row.section().sections(), depth + 1, row.key() + ".");
            }
        }
    }

    private void goTo(Row row) {
        if (document != null) {
            document.goTo(row.section().line(), 0);
        }
    }

    /** Arrow, title (with "…" when too long; whole in the tooltip), line; when open, the synopsis below. */
    private final class SectionEntry implements DetailsList.Entry<Row> {

        private Row row;
        private final Label arrow = open.arrow("section-arrow", () -> Optional.ofNullable(row).map(Row::key));
        private final Label title = new Label();
        private final Label line = new Label();
        private final Label synopsis = new Label();
        private final Tooltip tooltip = new Tooltip();
        private final HBox box;
        private final VBox entry;

        SectionEntry() {
            title.getStyleClass().add("section-title");
            title.setMinWidth(0);
            title.setMaxWidth(Double.MAX_VALUE);
            title.setTooltip(tooltip);
            HBox.setHgrow(title, Priority.ALWAYS);
            line.getStyleClass().add("details-line");
            line.setMinWidth(Label.USE_PREF_SIZE);
            box = new HBox(arrow, title, line);
            box.setAlignment(Pos.BASELINE_LEFT);
            box.getStyleClass().add("section-entry");
            synopsis.getStyleClass().add("section-synopsis");
            synopsis.setWrapText(true);
            synopsis.setMinHeight(Region.USE_PREF_SIZE);
            synopsis.setMinWidth(0); // never wider than the entry: the text wraps
            synopsis.setPrefWidth(0);
            synopsis.setMaxWidth(Double.MAX_VALUE);
            entry = new VBox(box);
            entry.setMinWidth(0);
        }

        @Override
        public Node node() {
            return entry;
        }

        @Override
        public void show(Row shown, int index) {
            row = shown;
            ScriptOutline.Section section = shown.section();
            entry.setPadding(new Insets(0, 0, 0, shown.depth() * INDENT));
            open.show(arrow, shown.key());
            arrow.setVisible(shown.opens()); // a section with nothing inside keeps the room of the arrow
            boolean showSynopsis = open.isOpen(shown.key()) && !section.synopsis().isEmpty();
            if (showSynopsis) {
                synopsis.setText(section.synopsis());
                if (!entry.getChildren().contains(synopsis)) {
                    entry.getChildren().add(synopsis);
                }
            } else {
                entry.getChildren().remove(synopsis);
            }
            title.setText(section.title());
            tooltip.setText(section.title());
            line.setText(Messages.get(MessageKey.DETAILS_LINE, section.line() + 1)); // as the line numbers of the editor
        }
    }
}
