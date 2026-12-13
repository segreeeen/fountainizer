package at.felixb.fountainizer.ui.editorui.search;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.editor.CustomTypeLook;
import at.felixb.fountainizer.ui.editorui.extension.Registration;
import at.felixb.fountainizer.ui.editorui.script.ParserExtensions;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.search.Finder;
import at.felixb.fountainizer.ui.editorui.text.TextSearch;
import javafx.application.Platform;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static at.felixb.fountainizer.ui.editorui.common.DialogParts.GAP;

/**
 * Search and replace: a window of its own beside the editor window, for the script in front. What is
 * found is marked in the text as it is typed, the current place stronger and selected; "3 von 293" says where it is.
 * Enter goes to the next place, Shift+Enter to the one before, Escape closes the window and takes the marks away.
 * The search can be case sensitive, find whole words only, and be kept to some Fountain elements and to types of
 * lines of the active parser extensions. The boxes of those types follow the parser extensions while the window is
 * open; a box stays ticked as long as its type is there.
 */
public final class FindDialog {

    private static final PseudoClass NOTHING_FOUND = PseudoClass.getPseudoClass("none");

    private final Stage stage = new Stage();
    private final TextField search = new TextField();
    private final TextField replacement = new TextField();
    private final CheckBox caseSensitive = new CheckBox(Messages.get(MessageKey.FIND_CASE_SENSITIVE));
    private final CheckBox wholeWords = new CheckBox(Messages.get(MessageKey.FIND_WHOLE_WORDS));
    private final Map<TextSearch.Element, CheckBox> elements = new EnumMap<>(TextSearch.Element.class);
    /** The boxes of the types of lines of parser extensions, by the ids of the types, in the order they are shown. */
    private final Map<String, CheckBox> customTypes = new LinkedHashMap<>();
    private final FlowPane elementBoxes = new FlowPane(GAP * 1.5, GAP / 2);
    private final VBox root;
    /** Follows the parser extensions while the window is open; null while it is closed. */
    private Registration extensionsListener;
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

        root = new VBox(GAP * 1.5, fields, options, new VBox(GAP / 2, only, elementBoxes), buttons);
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
            if (extensionsListener != null) {
                extensionsListener.close();
                extensionsListener = null;
            }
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
        if (extensionsListener == null) {
            ParserExtensions extensions = ParserExtensions.shared();
            showCustomTypes(types(extensions));
            extensionsListener = extensions.onChange(() -> Platform.runLater(() -> {
                if (extensionsListener != null) {
                    showCustomTypes(types(extensions));
                }
            }));
        }
        stage.show();
        growToContent();
        stage.toFront();
        search.requestFocus();
        search.selectAll();
        finder.search(true);
    }

    /** Searches in {@code shown} from now on, the script in front. */
    public void follow(ScriptDocument shown) {
        finder.follow(shown);
    }

    /** {@code listener} runs when the window has closed, e.g. for the search bar to mark again. */
    public void onHidden(Runnable listener) {
        hiddenListener = listener;
    }

    /** Closes the window, e.g. when the search bar opens; the marks go. */
    public void close() {
        stage.close();
    }

    private static List<CustomLineType> types(ParserExtensions extensions) {
        return extensions.customTypes().stream().map(CustomTypeLook::type).toList();
    }

    /**
     * Puts a box for each of {@code types} after the boxes of the Fountain elements, in place of those shown before.
     * The box of a type that was ticked before is ticked again; if a ticked type is gone, the places are found anew.
     */
    private void showCustomTypes(List<CustomLineType> types) {
        Set<String> ticked = new HashSet<>();
        customTypes.forEach((id, box) -> {
            if (box.isSelected()) {
                ticked.add(id);
            }
        });
        elementBoxes.getChildren().removeAll(customTypes.values());
        customTypes.clear();
        for (CustomLineType type : types) {
            CheckBox box = new CheckBox(type.name());
            box.setTooltip(new Tooltip(type.id()));
            box.setSelected(ticked.remove(type.id()));
            box.selectedProperty().addListener((observable, old, on) -> finder.search(true));
            customTypes.put(type.id(), box);
            elementBoxes.getChildren().add(box);
        }
        if (stage.isShowing()) {
            growToContent();
            if (!ticked.isEmpty()) {
                finder.search(false);
            }
        }
    }

    /** Makes the window taller if its content needs more room than it has, e.g. after more boxes were added. */
    private void growToContent() {
        Scene scene = stage.getScene();
        root.applyCss();
        double needed = root.prefHeight(scene.getWidth());
        if (needed > scene.getHeight()) {
            stage.setHeight(stage.getHeight() + needed - scene.getHeight());
        }
    }

    private TextSearch.Query query() {
        Set<TextSearch.Element> chosen = EnumSet.noneOf(TextSearch.Element.class);
        elements.forEach((element, box) -> {
            if (box.isSelected()) {
                chosen.add(element);
            }
        });
        Set<String> chosenTypes = new HashSet<>();
        customTypes.forEach((id, box) -> {
            if (box.isSelected()) {
                chosenTypes.add(id);
            }
        });
        return new TextSearch.Query(search.getText(), caseSensitive.isSelected(), wholeWords.isSelected(), chosen,
                chosenTypes);
    }

    private void showStatus() {
        status.setText(finder.status());
        status.pseudoClassStateChanged(NOTHING_FOUND, finder.nothingFound());
    }
}
