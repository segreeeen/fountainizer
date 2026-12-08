package at.hsol.fountainizer.ui.editorui;

import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Search and replace (spec, 4.30): a window of its own beside the editor window, for the script in front. What is
 * found is marked in the text as it is typed, the current place stronger and selected; "3 von 293" says where it is.
 * Enter goes to the next place, Shift+Enter to the one before, Escape closes the window and takes the marks away.
 * The search can be case sensitive, find whole words only, and be kept to some Fountain elements.
 */
final class FindDialog {

    private static final double GAP = 8;
    private static final PseudoClass NOTHING_FOUND = PseudoClass.getPseudoClass("none");

    private final Stage stage = new Stage();
    private final TextField search = new TextField();
    private final TextField replacement = new TextField();
    private final CheckBox caseSensitive = new CheckBox(Messages.get("find.caseSensitive"));
    private final CheckBox wholeWords = new CheckBox(Messages.get("find.wholeWords"));
    private final Map<TextSearch.Element, CheckBox> elements = new EnumMap<>(TextSearch.Element.class);
    private final Label status = new Label();
    private ScriptDocument document;
    private List<TextSearch.Match> matches = List.of();
    private int current = -1;
    /** Documents that tell this dialog when they are parsed anew; each is asked only once. */
    private final Set<ScriptDocument> following = Collections.newSetFromMap(new WeakHashMap<>());

    FindDialog(Stage owner) {
        search.setPromptText(Messages.get("find.search.prompt"));
        replacement.setPromptText(Messages.get("find.replace.prompt"));
        HBox.setHgrow(search, Priority.ALWAYS);
        status.getStyleClass().add("find-status");
        status.setMinWidth(Region.USE_PREF_SIZE);

        GridPane fields = new GridPane(GAP, GAP);
        ColumnConstraints labels = new ColumnConstraints();
        ColumnConstraints grow = new ColumnConstraints();
        grow.setHgrow(Priority.ALWAYS);
        fields.getColumnConstraints().addAll(labels, grow);
        fields.addRow(0, new Label(Messages.get("find.search")), new HBox(GAP, search, status));
        fields.addRow(1, new Label(Messages.get("find.replace")), replacement);
        ((HBox) search.getParent()).setAlignment(Pos.CENTER_LEFT);

        FlowPane elementBoxes = new FlowPane(GAP * 1.5, GAP / 2);
        for (TextSearch.Element element : TextSearch.Element.values()) {
            CheckBox box = new CheckBox(Messages.get(element.messageKey()));
            box.selectedProperty().addListener((observable, old, on) -> searchAgain(true));
            elements.put(element, box);
            elementBoxes.getChildren().add(box);
        }
        Label only = new Label(Messages.get("find.elements"));
        only.getStyleClass().add("find-elements-label");
        HBox options = new HBox(GAP * 2, caseSensitive, wholeWords);

        Button previous = new Button(Messages.get("find.previous"));
        previous.setOnAction(event -> step(false));
        Button next = new Button(Messages.get("find.next"));
        next.setOnAction(event -> step(true));
        Button replace = new Button(Messages.get("find.replaceOne"));
        replace.setOnAction(event -> replaceCurrent());
        Button replaceAll = new Button(Messages.get("find.replaceAll"));
        replaceAll.setOnAction(event -> replaceAll());
        Button close = new Button(Messages.get("dialog.close"));
        close.setOnAction(event -> stage.close());
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox buttons = new HBox(GAP, previous, next, replace, replaceAll, space, close);

        VBox root = new VBox(GAP * 1.5, fields, options, new VBox(GAP / 2, only, elementBoxes), buttons);
        root.setPadding(new Insets(GAP * 2));
        root.getStyleClass().add("find-dialog");

        search.textProperty().addListener((observable, old, text) -> searchAgain(true));
        caseSensitive.selectedProperty().addListener((observable, old, on) -> searchAgain(true));
        wholeWords.selectedProperty().addListener((observable, old, on) -> searchAgain(true));
        root.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                stage.close();
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER && !(event.getTarget() instanceof Button)) {
                if (event.getTarget() == replacement && !event.isShiftDown()) {
                    replaceCurrent();
                } else {
                    step(!event.isShiftDown());
                }
                event.consume();
            }
        });

        stage.setScene(new Scene(root));
        stage.setTitle(Messages.get("find.title"));
        stage.initOwner(owner);
        stage.setResizable(true);
        stage.setOnHidden(event -> showMatches(List.of(), -1));
    }

    /**
     * Opens the window for {@code shown}, the script in front; a selection within one line becomes what is searched
     * for.
     */
    void open(ScriptDocument shown) {
        follow(shown);
        if (document != null) {
            String selected = document.editor().selectedText();
            if (!selected.isEmpty() && !selected.contains("\n")) {
                search.setText(selected);
            }
        }
        stage.show();
        stage.toFront();
        search.requestFocus();
        search.selectAll();
        searchAgain(true);
    }

    /** Searches in {@code shown} from now on, the script in front; the marks go from the one before. */
    void follow(ScriptDocument shown) {
        if (shown == document) {
            return;
        }
        showMatches(List.of(), -1);
        document = shown;
        if (document != null && following.add(document)) {
            ScriptDocument added = document;
            added.onParsed(() -> {
                if (added == document && stage.isShowing()) {
                    searchAgain(false); // written on, or the element of a line has become known
                }
            });
        }
        if (stage.isShowing()) {
            searchAgain(true);
        }
    }

    private TextSearch.Query query() {
        Set<TextSearch.Element> chosen = EnumSet.noneOf(TextSearch.Element.class);
        elements.forEach((element, box) -> {
            if (box.isSelected()) {
                chosen.add(element);
            }
        });
        return new TextSearch.Query(search.getText(), caseSensitive.isSelected(), wholeWords.isSelected(), chosen);
    }

    /**
     * Finds all places again. {@code jump}: the first place from the start of the selection becomes the current one
     * and is selected (the search changed); else the current one is the place that is selected, if any (the text
     * changed).
     */
    private void searchAgain(boolean jump) {
        if (document == null || !stage.isShowing()) {
            matches = List.of();
            current = -1;
            showStatus();
            return;
        }
        ScriptEditor editor = document.editor();
        matches = TextSearch.find(editor.getText(), query(), document.lineTypes());
        if (jump) {
            current = TextSearch.nextFrom(matches, editor.selectionStart());
            if (current >= 0) {
                editor.select(matches.get(current).start(), matches.get(current).end());
            }
        } else {
            current = matches.indexOf(new TextSearch.Match(editor.selectionStart(), editor.selectionEnd()));
        }
        showMatches(matches, current);
        showStatus();
    }

    /** To the next place ({@code forward}) or the one before, from the current one or else from the cursor. */
    private void step(boolean forward) {
        if (document == null || matches.isEmpty()) {
            return;
        }
        ScriptEditor editor = document.editor();
        if (current >= 0) {
            current = Math.floorMod(current + (forward ? 1 : -1), matches.size());
        } else {
            current = forward ? TextSearch.nextFrom(matches, editor.selectionEnd())
                    : TextSearch.previousFrom(matches, editor.selectionStart());
        }
        editor.select(matches.get(current).start(), matches.get(current).end());
        showMatches(matches, current);
        showStatus();
    }

    /** Replaces the current place and goes to the next one; without a current place, goes to the next one. */
    private void replaceCurrent() {
        if (document == null || current < 0) {
            step(true);
            return;
        }
        ScriptEditor editor = document.editor();
        TextSearch.Match match = matches.get(current);
        editor.replace(match.start(), match.end(), replacement.getText(), false);
        editor.select(match.start() + replacement.getText().length(), match.start() + replacement.getText().length());
        searchAgain(true);
    }

    /** Replaces every place found, as one change that can be undone. */
    private void replaceAll() {
        if (document == null || matches.isEmpty()) {
            return;
        }
        int count = matches.size();
        document.editor().replaceAll(matches, replacement.getText());
        searchAgain(false);
        status.setText(Messages.get("find.replaced", count));
    }

    private void showMatches(List<TextSearch.Match> found, int index) {
        if (document != null) {
            document.editor().showMatches(found, index);
        }
    }

    private void showStatus() {
        if (search.getText().isEmpty()) {
            status.setText("");
        } else if (matches.isEmpty()) {
            status.setText(Messages.get("find.none"));
        } else if (current < 0) {
            status.setText(Messages.get("find.count", matches.size()));
        } else {
            status.setText(Messages.get("find.position", current + 1, matches.size()));
        }
        status.pseudoClassStateChanged(NOTHING_FOUND, !search.getText().isEmpty() && matches.isEmpty());
    }
}
