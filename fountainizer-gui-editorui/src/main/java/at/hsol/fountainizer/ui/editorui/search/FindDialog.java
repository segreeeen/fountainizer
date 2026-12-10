package at.hsol.fountainizer.ui.editorui.search;

import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import at.hsol.fountainizer.ui.editorui.search.Finder;
import at.hsol.fountainizer.ui.editorui.text.TextSearch;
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

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static at.hsol.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * Search and replace (spec, 4.30): a window of its own beside the editor window, for the script in front. What is
 * found is marked in the text as it is typed, the current place stronger and selected; "3 von 293" says where it is.
 * Enter goes to the next place, Shift+Enter to the one before, Escape closes the window and takes the marks away.
 * The search can be case sensitive, find whole words only, and be kept to some Fountain elements.
 */
public final class FindDialog {

    private static final PseudoClass NOTHING_FOUND = PseudoClass.getPseudoClass("none");

    private final Stage stage = new Stage();
    private final TextField search = new TextField();
    private final TextField replacement = new TextField();
    private final CheckBox caseSensitive = new CheckBox(Messages.get(MessageKey.FIND_CASE_SENSITIVE));
    private final CheckBox wholeWords = new CheckBox(Messages.get(MessageKey.FIND_WHOLE_WORDS));
    private final Map<TextSearch.Element, CheckBox> elements = new EnumMap<>(TextSearch.Element.class);
    private final Label status = new Label();
    private Runnable hiddenListener = () -> { };
    private final Finder finder = new Finder(this::query, () -> stage.isShowing(), this::showStatus);

    public FindDialog(Stage owner) {
        search.setPromptText(Messages.get(MessageKey.FIND_SEARCH_PROMPT));
        replacement.setPromptText(Messages.get(MessageKey.FIND_REPLACE_PROMPT));
        HBox.setHgrow(search, Priority.ALWAYS);
        status.getStyleClass().add("find-status");
        status.setMinWidth(Region.USE_PREF_SIZE);

        GridPane fields = new GridPane(GAP, GAP);
        ColumnConstraints labels = new ColumnConstraints();
        ColumnConstraints grow = new ColumnConstraints();
        grow.setHgrow(Priority.ALWAYS);
        fields.getColumnConstraints().addAll(labels, grow);
        fields.addRow(0, new Label(Messages.get(MessageKey.FIND_SEARCH)), new HBox(GAP, search, status));
        fields.addRow(1, new Label(Messages.get(MessageKey.FIND_REPLACE)), replacement);
        ((HBox) search.getParent()).setAlignment(Pos.CENTER_LEFT);

        FlowPane elementBoxes = new FlowPane(GAP * 1.5, GAP / 2);
        Stream.of(TextSearch.Element.values()).forEach(element -> {
            CheckBox box = new CheckBox(Messages.get(element.messageKey()));
            box.selectedProperty().addListener((observable, old, on) -> finder.search(true));
            elements.put(element, box);
            elementBoxes.getChildren().add(box);
        });
        Label only = new Label(Messages.get(MessageKey.FIND_ELEMENTS));
        only.getStyleClass().add("find-elements-label");
        HBox options = new HBox(GAP * 2, caseSensitive, wholeWords);

        Button previous = new Button(Messages.get(MessageKey.FIND_PREVIOUS));
        previous.setOnAction(event -> finder.step(false));
        Button next = new Button(Messages.get(MessageKey.FIND_NEXT));
        next.setOnAction(event -> finder.step(true));
        Button replace = new Button(Messages.get(MessageKey.FIND_REPLACE_ONE));
        replace.setOnAction(event -> finder.replaceCurrent(replacement.getText()));
        Button replaceAll = new Button(Messages.get(MessageKey.FIND_REPLACE_ALL));
        replaceAll.setOnAction(event -> {
            int count = finder.replaceAll(replacement.getText());
            if (count > 0) {
                status.setText(Messages.get(MessageKey.FIND_REPLACED, count));
            }
        });
        Button close = new Button(Messages.get(MessageKey.DIALOG_CLOSE));
        close.setOnAction(event -> stage.close());
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox buttons = new HBox(GAP, previous, next, replace, replaceAll, space, close);

        VBox root = new VBox(GAP * 1.5, fields, options, new VBox(GAP / 2, only, elementBoxes), buttons);
        root.setPadding(new Insets(GAP * 2));
        root.getStyleClass().add("find-dialog");

        search.textProperty().addListener((observable, old, text) -> finder.search(true));
        caseSensitive.selectedProperty().addListener((observable, old, on) -> finder.search(true));
        wholeWords.selectedProperty().addListener((observable, old, on) -> finder.search(true));
        root.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                stage.close();
                event.consume();
            } else if (event.getCode() == KeyCode.ENTER && !(event.getTarget() instanceof Button)) {
                if (event.getTarget() == replacement && !event.isShiftDown()) {
                    finder.replaceCurrent(replacement.getText());
                } else {
                    finder.step(!event.isShiftDown());
                }
                event.consume();
            }
        });

        stage.setScene(new Scene(root));
        stage.setTitle(Messages.get(MessageKey.FIND_TITLE));
        stage.initOwner(owner);
        stage.setResizable(true);
        stage.setOnHidden(event -> {
            finder.clearMarks();
            hiddenListener.run();
        });
    }

    /**
     * Opens the window for {@code shown}, the script in front; a selection within one line becomes what is searched
     * for.
     */
    public void open(ScriptDocument shown) {
        finder.follow(shown);
        Finder.selectionToSearch(shown).ifPresent(search::setText);
        stage.show();
        stage.toFront();
        search.requestFocus();
        search.selectAll();
        finder.search(true);
    }

    /** Searches in {@code shown} from now on, the script in front. */
    public void follow(ScriptDocument shown) {
        finder.follow(shown);
    }

    /** {@code listener} runs when the window has closed, e.g. for the search bar to mark again (spec, 4.32). */
    public void onHidden(Runnable listener) {
        hiddenListener = listener;
    }

    /** Closes the window, e.g. when the search bar opens; the marks go. */
    public void close() {
        stage.close();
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

    private void showStatus() {
        status.setText(finder.status());
        status.pseudoClassStateChanged(NOTHING_FOUND, finder.nothingFound());
    }
}
