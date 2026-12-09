package at.hsol.fountainizer.ui.editorui.editor;

import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.ui.editorui.editor.ScriptEditor;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.beans.binding.Bindings;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;

import java.util.Arrays;
import java.util.function.IntFunction;

/**
 * The take numbers of the character lines in the editor (spec, 4.22), as the preview shows them: in the font and
 * color of the script, a character before the name, but only displayed: the text gets nothing. They are drawn with
 * the line numbers, as the graphic RichTextFX puts in front of every line. Where the indent of the name has room for
 * them (screenplay layout), they stand in it; else the text gets a margin like the margin of a page, and they stand
 * there.
 */
public final class TakeNumbers {

    private static final String NUMBER_STYLE_CLASS = "take-number";

    /** The take number of every line of the text; 0 for lines without one. */
    private final ObjectProperty<int[]> takes = new SimpleObjectProperty<>(new int[0]);
    /** Where a number ends, from the start of the text, in px; NaN: in the margin. */
    private final DoubleProperty end = new SimpleDoubleProperty(Double.NaN);
    /** Where the name of a character line starts, from the start of the text, in px; NaN without the layout. */
    private double nameStart = Double.NaN;
    /** How far down a number is, in px: as the first line of a character line. */
    private final DoubleProperty top = new SimpleDoubleProperty();
    /** Width of the margin right of the line numbers, in px; 0 when the numbers are in the indent. */
    private final DoubleProperty marginWidth = new SimpleDoubleProperty();
    /** One character of the editor's font, in px, for the margin. */
    private double characterWidth;

    /**
     * The take number of every line: for character lines the number of their take, else 0; all 0 when the script
     * does not print take numbers ({@code shown}, "no take numbers" in its options, spec 4.17).
     */
    public static int[] of(Content parsed, int lineCount, boolean shown) {
        int[] numbers = new int[lineCount];
        if (shown) {
            for (Line line : parsed) { // by the position of each line in the text
                int lineNr = line.getLineNr();
                if (line.getLineType() == LineType.CHARACTER && lineNr >= 0 && lineNr < lineCount) {
                    numbers[lineNr] = Math.max(0, line.getLineTypeNumber());
                }
            }
        }
        return numbers;
    }

    /** The take numbers of the text, as {@link #of} gives them. */
    void show(int[] numbers) {
        if (!Arrays.equals(numbers, takes.get())) {
            takes.set(numbers);
            fitMargin();
        }
    }

    /**
     * With the screenplay layout: the name of a character line starts at {@code nameX}, its first line at
     * {@code topY}.
     */
    void beforeName(double nameX, double topY, double characterWidth) {
        this.nameStart = nameX;
        this.characterWidth = characterWidth;
        top.set(topY);
        fitMargin();
    }

    /** Without the screenplay layout: the names start at the left of the text. */
    void withoutLayout(double characterWidth) {
        beforeName(Double.NaN, 0, characterWidth);
    }

    /** Width of the margin left of the text, in px: as {@link ScriptEditor} needs it for the width of the lines. */
    DoubleProperty marginWidthProperty() {
        return marginWidth;
    }

    /** In the indent if the longest number and a space fit there; else in a margin just as wide. */
    private void fitMargin() {
        int largest = Arrays.stream(takes.get()).max().orElse(0);
        double needed = largest == 0 ? 0 : (String.valueOf(largest).length() + 1) * characterWidth;
        boolean inIndent = !Double.isNaN(nameStart) && nameStart >= needed;
        end.set(inIndent ? nameStart - characterWidth : Double.NaN);
        marginWidth.set(inIndent ? 0 : needed);
    }

    /** The graphic of every line: its line number from {@code lineNumbers}, and its take number. */
    IntFunction<Node> graphics(IntFunction<Node> lineNumbers) {
        return index -> {
            Node lineNumber = lineNumbers.apply(index);
            if (lineNumber instanceof Region region) {
                region.setMaxHeight(Double.MAX_VALUE); // its color all down a wrapped line, as without the box
            }
            HBox graphic = new HBox(lineNumber, new Slot(index));
            graphic.setViewOrder(-1); // over the line: the current line is painted over the whole indent
            return graphic;
        };
    }

    /** Where the take number of a line is: the margin, and from there the number, wherever it goes. */
    private final class Slot extends Pane {

        private final Label number = new Label();
        /** Held here: the properties of the editor know it only weakly, so a line that went can go. */
        private final InvalidationListener moved = observable -> requestLayout();

        Slot(int index) {
            number.getStyleClass().add(NUMBER_STYLE_CLASS);
            number.setMouseTransparent(true); // a click in the indent puts the cursor into the line
            number.textProperty().bind(Bindings.createStringBinding(() -> {
                int[] numbers = takes.get();
                return index < numbers.length && numbers[index] > 0 ? Integer.toString(numbers[index]) : "";
            }, takes));
            getChildren().add(number);
            minWidthProperty().bind(marginWidth);
            prefWidthProperty().bind(marginWidth);
            maxWidthProperty().bind(marginWidth);
            WeakInvalidationListener weak = new WeakInvalidationListener(moved);
            end.addListener(weak);
            top.addListener(weak);
        }

        @Override
        protected void layoutChildren() {
            number.autosize();
            double width = number.getWidth();
            double x = Double.isNaN(end.get()) ? getWidth() - characterWidth - width : end.get() - width;
            number.relocate(x, top.get());
        }
    }
}
