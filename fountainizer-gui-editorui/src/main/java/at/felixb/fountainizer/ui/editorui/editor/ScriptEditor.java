package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.ui.editorui.editor.EditorZoom;
import at.felixb.fountainizer.ui.editorui.editor.LinkHover;
import at.felixb.fountainizer.ui.editorui.editor.NameCompletion;
import at.felixb.fountainizer.ui.editorui.editor.ScriptLayout;
import at.felixb.fountainizer.ui.editorui.editor.StyleSpanLines;
import at.felixb.fountainizer.ui.editorui.editor.StyledSpan;
import at.felixb.fountainizer.ui.editorui.editor.TakeNumbers;
import at.felixb.fountainizer.ui.editorui.script.ScriptView;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import at.felixb.fountainizer.ui.editorui.settings.PageSetup;
import at.felixb.fountainizer.ui.editorui.settings.Shortcuts;
import at.felixb.fountainizer.ui.editorui.text.CharacterRenaming;
import at.felixb.fountainizer.ui.editorui.text.EmphasisScanner;
import at.felixb.fountainizer.ui.editorui.text.EmphasisToggle;
import at.felixb.fountainizer.ui.editorui.text.LineEdits;
import at.felixb.fountainizer.ui.editorui.text.LineTypes;
import at.felixb.fountainizer.ui.editorui.text.ScriptEdits;
import at.felixb.fountainizer.ui.editorui.text.TextSearch;
import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;
import at.felixb.fountainizer.ui.editorui.theme.Theme;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.util.Duration;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.LineNumberFactory;
import org.fxmisc.richtext.event.MouseOverTextEvent;
import org.fxmisc.richtext.model.PlainTextChange;
import org.fxmisc.richtext.util.UndoUtils;
import org.fxmisc.richtext.model.TwoDimensional.Bias;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Text editor for one Fountain script, with line numbers.
 * <p>
 * A component: it contains a RichTextFX {@link CodeArea} and shows it via {@link #node()}. It reports changes of the
 * text and of the cursor line; what is highlighted is decided outside ({@link ScriptView}).
 * <p>
 * Nobody writes at the very bottom of the window: below the last line there is about a window's height
 * of space, and while the cursor is moved with the keys, the editor keeps some lines free below it.
 */
public final class ScriptEditor {

    private static final String STYLE_CLASS = "script-editor";
    /** Must match the font of {@code .script-editor .text} in editor.css; its size at 100 %. */
    private static final String FONT_FAMILY = "Courier Prime";
    private static final double FONT_SIZE = 15;
    /** The size RichTextFX gives the line numbers, at 100 %. */
    private static final double LINE_NUMBER_SIZE = 13;
    /** One notch of a mouse wheel; a touchpad sends many small scrolls, summed up to that before zooming. */
    private static final double WHEEL_NOTCH = 40;
    private static final String MEASURED = "0123456789";
    private static final Duration MEASURE_DELAY = Duration.millis(100);
    /** How long the size must stay the same before the layout is fitted to it. */
    private static final Duration SIZE_SETTLE = Duration.millis(150);
    /** How long the mouse rests on a mark before what it says is shown. */
    private static final java.time.Duration MARK_TOOLTIP_DELAY = java.time.Duration.ofMillis(500);
    /** How far below the mouse what a mark says is shown, so the mouse does not cover it. */
    private static final double MARK_TOOLTIP_OFFSET = 16;
    /** Lines above and below the screen that get their paragraph styles too, so scrolling a little shows them. */
    private static final int STYLED_AROUND = 100;

    private final ScriptArea codeArea = new ScriptArea();
    private final CurrentLine currentLine = new CurrentLine(codeArea);
    /** Undo and redo, in place of the history of RichTextFX. */
    private final UndoHistory undoHistory = new UndoHistory(this::applyAs, codeArea::getText,
            System::nanoTime);
    /** The version of the text: each step of changes counts one up. */
    private long version;
    /** The changes being tried out ({@link #tryOut}); null while none are. */
    private Trial trial;
    /** Where the next changes come from; {@link ChangeOrigin#TYPED} unless set for a while ({@link #changing}). */
    private ChangeOrigin origin = ChangeOrigin.TYPED;
    /** The plugin the next changes come from, if {@link #origin} is one of a plugin. */
    private Optional<String> originPlugin = Optional.empty();
    /** Those told whenever the text, the cursor or the selection changed, on the JavaFX thread. */
    private final List<Consumer<TextSnapshot>> snapshotListeners = new ArrayList<>();
    /** Those told of every step of changes, on the JavaFX thread. */
    private final List<Consumer<ChangeSet>> changeListeners = new ArrayList<>();
    /** The steps that plugins still need, to move positions they give in an older version. */
    private final ChangeHistory history = new ChangeHistory(0);
    /** The anchors that move with the text; released ones are dropped with the next change. */
    private final List<TextAnchor> anchors = new ArrayList<>();
    /** Closed: no more anchors. */
    private boolean closed;
    /** What was published last, for reading from any thread. */
    private volatile TextSnapshot snapshot = new TextSnapshot("", 0, 0, 0, 0);
    /** Strg over a scene heading or a character line: it is a link. */
    private final LinkHover linkHover = new LinkHover(codeArea, this::showHighlightingAgain);
    /** The highlighting last shown, without the places found ({@link #showMatches}). */
    private List<StyledSpan> highlighting = List.of();
    /** The sets of marks drawn over the highlighting, under the places found; see {@link #addMarks()}. */
    private final List<TextMarks> markSets = new ArrayList<>();
    /** The stylesheet of the styles of the marks shown, if any. */
    private String marksStylesheet;
    /** Shows what the marks under the mouse say. */
    private final Tooltip markTooltip = new Tooltip();
    /** Whether the lines under and behind the text are drawn anew after the next layout. */
    private boolean redrawPlanned;
    /** The places found by the search, marked over the highlighting; the current one, or -1. */
    private List<TextSearch.Match> matches = List.of();
    private int currentMatch = -1;
    /** Drawn with the line numbers. */
    private final TakeNumbers takeNumbers = new TakeNumbers();
    /**
     * A layer above the text, for what is shown at a place of it but is not part of it: provisional text and the
     * cursors of other people.
     */
    private final Pane layer = new Pane();
    private final Node node = new StackPane(new VirtualizedScrollPane<>(codeArea), layer);
    /** The provisional text being shown, if any; at most one. */
    private ProvisionalText provisional;
    /** The places shown on the layer, told when the text changes. */
    private final List<TextPlace> places = new ArrayList<>();
    /** The cursors of other people. */
    private final List<OtherCursor> otherCursors = new ArrayList<>();
    /** The layout class of every line ({@link ScriptLayout}), from the latest parse. */
    private List<String> lineClasses = List.of();
    /**
     * Layout classes for the lines around the cursor that the parse cannot know yet, by line: a character and the
     * line of dialogue being written below it. The parser makes a line in capitals a character only once dialogue
     * follows; without these classes both lines would move when the first letter of the dialogue is typed.
     */
    private Map<Integer, String> writing = Map.of();
    /** Whether styling the lines brought on screen by scrolling is already planned. */
    private boolean stylingScrolled;
    /** The types of the active parser extensions, with their colors; in the stylesheet of the layout. */
    private List<CustomTypeLook> customTypes = List.of();
    /** The markup of the active parser extensions, with their colors; in the stylesheet of the layout. */
    private List<CustomMarkupLook> customMarkups = List.of();
    /** Width of the line numbers when the layout stylesheet was made; they grow with the number of lines. */
    private int lineNumberDigits = -1;
    /** The line numbers can be measured only after the next layout of the editor. */
    private final PauseTransition measureLater = new PauseTransition(MEASURE_DELAY);
    /**
     * A new size of the editor is fitted only once it has settled: a new layout stylesheet styles every line anew,
     * too slow while the window is being resized (it went black meanwhile).
     */
    private final PauseTransition sizeSettled = new PauseTransition(SIZE_SETTLE);
    private String layoutStylesheet;
    /** Held here: the setting knows it only weakly, so a closed editor can go. */
    private final ChangeListener<Boolean> layoutSwitch = (observable, wasOn, on) -> {
        updateLayoutStylesheet();
        updateParagraphStyles();
    };
    /** Height of the empty space below the last line: the window less one line. */
    private final DoubleProperty endSpace = new SimpleDoubleProperty();
    /**
     * Whether the cursor was last moved with the keys: then the editor keeps lines free below it. Not after a click
     * (the text would move away under the mouse) nor while the user scrolls.
     */
    private boolean keepLinesBelowCursor;
    /** The cursor or its line moved: the lines below it are checked after the next layout. */
    private boolean keepLinesPending;
    /** The editor scrolled; its new place is told after the layout. */
    private boolean scrollPending;
    /** Until when scrolling is not told: it came from {@link #scrollToLine}. */
    private long ignoreScrollUntil;
    /** Where the editor's place goes when it scrolls. */
    private DoubleConsumer scrolledTo = line -> { };
    /** The parsed current text, for the actions on lines; null until names are completed. */
    private Supplier<ParserResult> parsedScript;
    /** Completes the names of characters; null until it is set up. */
    private NameCompletion nameCompletion;
    /** Checks the lines below the cursor once per frame, after the layout ({@link #keepLinesLater()}). */
    private final Runnable afterLayout = () -> {
        if (keepLinesPending) {
            keepLinesPending = false;
            keepLinesBelowCursor();
        }
        if (nameCompletion != null) {
            nameCompletion.followCaret(); // also after the editor scrolled to keep lines free below the cursor
        }
        if (scrollPending) {
            scrollPending = false;
            if (System.nanoTime() > ignoreScrollUntil) {
                scrolledTo.accept(topLine());
            }
        }
    };

    /** {@code listener} gets the line (with a fraction) at the top whenever the editor has scrolled. */
    public void onScrolled(DoubleConsumer listener) {
        scrolledTo = listener;
    }

    /** The line at the top of the editor, with the fraction of it scrolled out at the top; 0 if none is shown. */
    double topLine() {
        try {
            int first = codeArea.firstVisibleParToAllParIndex();
            Optional<Bounds> bounds = codeArea.getParagraphBoundsOnScreen(first);
            if (bounds.isEmpty()) {
                return first;
            }
            Bounds local = codeArea.screenToLocal(bounds.get());
            double height = local.getHeight();
            if (first == codeArea.getParagraphs().size() - 1) {
                height = lineHeight(); // the last line is high with the space below the text
            }
            return first + (height > 0 ? Math.clamp(-local.getMinY() / height, 0, 0.999) : 0);
        } catch (RuntimeException e) {
            return 0; // nothing laid out
        }
    }

    /** Scrolls so that the line (with a fraction) is at the top; not told back by {@link #onScrolled}. */
    public void scrollToLine(double line) {
        ignoreScrollUntil = System.nanoTime() + 200_000_000L;
        keepLinesBelowCursor = false;
        int paragraph = Math.clamp((int) Math.floor(line), 0, codeArea.getParagraphs().size() - 1);
        codeArea.showParagraphAtTop(paragraph);
        codeArea.layout();
        codeArea.getParagraphBoundsOnScreen(paragraph).ifPresent(bounds -> {
            Bounds local = codeArea.screenToLocal(bounds);
            double height = paragraph == codeArea.getParagraphs().size() - 1 ? lineHeight() : local.getHeight();
            double delta = local.getMinY() + (line - paragraph) * height; // > 0: the text moves up
            if (Math.abs(delta) >= 1) {
                scrollBy(paragraph, local.getMinY(), delta);
            }
        });
    }

    /** {@link #goTo}, without telling the scrolling it takes: the preview stays where it is. */
    public void goToQuietly(int line) {
        ignoreScrollUntil = System.nanoTime() + 300_000_000L;
        goTo(line, 0);
    }
    /** Held here like {@link #layoutSwitch}: another page layout indents the lines differently. */
    private final ChangeListener<PageSetup> pageSwitch = (observable, oldSetup, setup) -> updateLayoutStylesheet();
    /** Held here like {@link #layoutSwitch}: the line of the cursor in the color of the palette. */
    private final ChangeListener<Palette> paletteSwitch = (observable, oldPalette, palette) -> {
        showCurrentLine(palette);
        updateMarksStylesheet(); // backgrounds are drawn see-through, from the colors of the palette
    };
    /** Held here like {@link #layoutSwitch}: everything grows with the text. */
    private final ChangeListener<Number> zoomSwitch = (observable, oldZoom, zoom) -> zoomed();
    /** Scrolled with the shortcut key down, not yet a notch of the wheel. */
    private double zoomScroll;

    public ScriptEditor() {
        codeArea.getStyleClass().add(STYLE_CLASS);
        layer.setMouseTransparent(true); // clicks go to the text; one on provisional text cancels it (below)
        layer.setPickOnBounds(false);
        codeArea.setUndoManager(UndoUtils.noOpUndoManager()); // the editor keeps its own history
        codeArea.setParagraphGraphicFactory(takeNumbers.graphics(LineNumberFactory.get(codeArea)));
        // a margin for the take numbers makes the lines narrower: the layout is fitted again
        takeNumbers.marginWidthProperty().addListener((observable, oldWidth, width) -> updateLayoutStylesheet());
        codeArea.setWrapText(true);
        showCurrentLine(Theme.palette());
        Theme.paletteProperty().addListener(new WeakChangeListener<>(paletteSwitch));
        codeArea.widthProperty().addListener((observable, oldWidth, newWidth) -> sizeChanged(oldWidth.doubleValue()));
        sizeSettled.setOnFinished(event -> updateLayoutStylesheet());
        measureLater.setOnFinished(event -> updateLayoutStylesheet());
        codeArea.estimatedScrollYProperty().addListener((observable, oldY, newY) -> scrolled());
        codeArea.heightProperty().addListener((observable, oldHeight, newHeight) -> scrolled());
        Theme.screenplayLayoutProperty().addListener(new WeakChangeListener<>(layoutSwitch));
        Theme.pageSetupProperty().addListener(new WeakChangeListener<>(pageSwitch));
        Theme.editorZoomProperty().addListener(new WeakChangeListener<>(zoomSwitch));
        updateLayoutStylesheet(); // the size of the text, before the editor is shown
        codeArea.setMouseOverTextDelay(MARK_TOOLTIP_DELAY);
        codeArea.addEventHandler(MouseOverTextEvent.MOUSE_OVER_TEXT_BEGIN,
                event -> showMarkTooltip(event.getCharacterIndex(), event.getScreenPosition()));
        codeArea.addEventHandler(MouseOverTextEvent.MOUSE_OVER_TEXT_END, event -> markTooltip.hide());

        codeArea.heightProperty().addListener((observable, oldHeight, height) -> {
            endSpace.set(Math.max(0, height.doubleValue() - lineHeight()));
            sizeChanged(oldHeight.doubleValue());
        });
        codeArea.plainTextChanges().subscribe(change -> keepEndSpaceOnLastLine());
        codeArea.plainTextChanges().subscribe(change -> showWriting());
        codeArea.currentParagraphProperty().addListener((observable, oldLine, line) -> showWriting());
        codeArea.multiPlainChanges().subscribe(this::changed);
        codeArea.caretPositionProperty().addListener((observable, oldPosition, position) -> publishSnapshot());
        codeArea.selectionProperty().addListener((observable, oldSelection, selection) -> {
            publishSnapshot();
            if (provisional != null) {
                provisional.selectionChanged(selection);
            }
        });
        node.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (provisional != null && provisional.contains(event.getSceneX(), event.getSceneY())) {
                provisional.cancel();
            }
        });
        node.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (!event.getCode().isModifierKey()) {
                keepLinesBelowCursor = true;
            }
        });
        node.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> keepLinesBelowCursor = false); // also the scroll bar
        node.addEventFilter(ScrollEvent.SCROLL, event -> keepLinesBelowCursor = false);
        node.addEventFilter(ScrollEvent.SCROLL, this::zoomWithWheel);
        new BlockDrag(codeArea, layer, this::lineTypes, edit -> apply(edit, true));
        codeArea.caretBoundsProperty().addListener((observable, oldBounds, bounds) -> keepLinesLater());
        codeArea.sceneProperty().addListener((observable, oldScene, scene) -> {
            if (oldScene != null) {
                oldScene.removePostLayoutPulseListener(afterLayout);
            }
            if (scene != null) {
                scene.addPostLayoutPulseListener(afterLayout);
            }
        });
    }

    /**
     * The empty space below the text is the bottom padding of the last line ({@link ScriptLayout#END}). A new line
     * at the end takes the paragraph style of the line it was split from: the space moves to the new last line at
     * once, not only after the next parse.
     */
    private void keepEndSpaceOnLastLine() {
        int last = codeArea.getParagraphs().size() - 1;
        for (int line = Math.max(0, last - 1); line <= last; line++) { // by line of the text
            List<String> styles = stylesOf(line, last);
            if (!codeArea.getParagraph(line).getParagraphStyle().equals(styles)) {
                codeArea.setParagraphStyle(line, styles);
            }
        }
    }

    /** The paragraph style of a line: its layout class, and the space below the text for the last line. */
    private List<String> stylesOf(int line, int last) {
        String layoutClass = !Theme.screenplayLayoutProperty().get() ? null
                : writing.containsKey(line) ? writing.get(line)
                : line < lineClasses.size() ? lineClasses.get(line) : null;
        List<String> styles = new ArrayList<>(2);
        if (layoutClass != null) {
            styles.add(layoutClass);
        }
        if (line == last) {
            styles.add(ScriptLayout.END);
        }
        return styles;
    }

    /**
     * Gives the character and the line of dialogue being written at the cursor their layout ({@link #writing}), and
     * the lines that had it before their own again.
     */
    private void showWriting() {
        Map<Integer, String> before = writing;
        writing = writingClasses();
        if (before.equals(writing)) {
            return;
        }
        Set<Integer> changed = new HashSet<>(before.keySet());
        changed.addAll(writing.keySet());
        int last = codeArea.getParagraphs().size() - 1;
        for (int line : changed) {
            if (line <= last) {
                List<String> styles = stylesOf(line, last);
                if (!codeArea.getParagraph(line).getParagraphStyle().equals(styles)) {
                    codeArea.setParagraphStyle(line, styles);
                }
            }
        }
    }

    /**
     * The layout of the lines being written at the cursor: the cursor's line is dialogue if the line above it is a
     * character, a parenthetical or dialogue (as parsed, or for dialogue also as shown while it is being written),
     * or is action that looks like a character the parse does not know as one yet; that one is then a character. A
     * line starting with "(" stays a parenthetical. Nothing without the screenplay layout.
     */
    private Map<Integer, String> writingClasses() {
        int line = codeArea.getCurrentParagraph();
        if (!Theme.screenplayLayoutProperty().get() || line == 0 || line >= codeArea.getParagraphs().size()) {
            return Map.of();
        }
        if (codeArea.getParagraph(line).getText().strip().startsWith("(")) {
            return Map.of();
        }
        String character = ScriptLayout.styleClassOf(LineType.CHARACTER);
        String dialogue = ScriptLayout.styleClassOf(LineType.DIALOGUE);
        String parsedAbove = line - 1 < lineClasses.size() ? lineClasses.get(line - 1) : null;
        String above = codeArea.getParagraph(line - 1).getText();
        // an empty line ends the dialogue, also one that is still shown as dialogue
        boolean dialogueAbove = !above.isBlank() && (dialogue.equals(parsedAbove)
                || codeArea.getParagraph(line - 1).getParagraphStyle().contains(dialogue));
        if (character.equals(parsedAbove) || ScriptLayout.styleClassOf(LineType.PARENTHETICAL).equals(parsedAbove)
                || dialogueAbove) {
            return Map.of(line, dialogue);
        }
        String twoAbove = line >= 2 ? codeArea.getParagraph(line - 2).getText() : null;
        // only action: sections, notes and the title page in capitals are no character
        if (ScriptLayout.styleClassOf(LineType.ACTION).equals(parsedAbove)
                && LineEdits.looksLikeCharacter(twoAbove, above)) {
            return Map.of(line - 1, character, line, dialogue);
        }
        return Map.of();
    }

    /**
     * Keeps the lines below the cursor free after the next layout. Not at once: while the text or the styles of the
     * lines change, the cursor may still be where it was while its line has already moved (a line becomes dialogue
     * after the parse); measured then, the editor would scroll too far, more with every line.
     */
    private void keepLinesLater() {
        if (keepLinesBelowCursor) {
            keepLinesPending = true;
            codeArea.requestLayout(); // a layout, and with it the check, also if nothing else changes
        }
    }

    /**
     * After the cursor moved with the keys: scrolls so that enough lines stay free below it. Runs after
     * the layout ({@link #keepLinesLater()}), when the cursor and its line are where they are drawn, and scrolls by
     * exactly what is missing.
     */
    private void keepLinesBelowCursor() {
        if (!keepLinesBelowCursor) {
            return;
        }
        int line = codeArea.getCurrentParagraph();
        boolean lastLine = line == codeArea.getParagraphs().size() - 1;
        Optional<Bounds> paragraph = codeArea.getParagraphBoundsOnScreen(line);
        if (paragraph.isEmpty()) {
            if (lastLine) {
                // a jump to the end: RichTextFX brings the line on screen, at the top, and it goes down from there
                codeArea.showCaretLine();
                keepLinesLater();
            }
            return; // another line: RichTextFX follows the cursor
        }
        Bounds lineBounds = paragraph.get();
        Optional<Bounds> cursor = cursorBounds(line, lineBounds);
        double cursorHeight = cursor.map(Bounds::getHeight).orElse(lineHeight());
        double lineTop = codeArea.screenToLocal(lineBounds).getMinY(); // in the editor
        double cursorTop = lineTop + cursor.map(bounds -> bounds.getMinY() - lineBounds.getMinY()).orElse(0.0);
        double free = Math.min(Theme.linesBelowCursorProperty().get() * linePitch(line, cursorHeight),
                codeArea.getHeight() / 2);
        double tooLow = cursorTop + cursorHeight + free - codeArea.getHeight(); // > 0: the free lines end below
        double delta;
        if (cursorTop - free < 0) {
            // the same free lines above the cursor, but not above the start of the text
            delta = Math.min(0, Math.max(cursorTop - free, Math.min(cursorTop, textStart())));
        } else if (lastLine) {
            // followed by the editor alone (ScriptArea): the cursor goes down to where the free lines end, as far
            // as the start of the text lets it
            delta = Math.max(tooLow, Math.min(0, textStart()));
        } else {
            delta = Math.max(0, tooLow);
        }
        if (Math.abs(delta) >= 1) {
            scrollBy(line, lineTop, delta);
        }
    }

    /**
     * The text area, which leaves following the cursor on the last line to the editor. RichTextFX shows all of the
     * cursor's line, and the last line is as high as the window with the space below the text: it would be put at the
     * top of the editor on every key, and back down by {@link #keepLinesBelowCursor()}.
     */
    private final class ScriptArea extends CodeArea {

        @Override
        public void requestFollowCaret() {
            if (getCurrentParagraph() < getParagraphs().size() - 1) {
                super.requestFollowCaret();
            } else {
                keepLinesLater(); // only after keys: a line clicked on is on screen already
            }
        }

        /**
         * Copies the selection as plain text only. RichTextFX also puts its own styled format on the clipboard, and
         * pasting that failed with JavaFX 27 (ClassCastException: it gets a ByteBuffer, not a byte[]), so Strg+V did
         * nothing.
         */
        @Override
        public void copy() {
            String selected = getSelectedText();
            if (!selected.isEmpty()) {
                ClipboardContent content = new ClipboardContent();
                content.putString(selected);
                Clipboard.getSystemClipboard().setContent(content);
            }
        }

        @Override
        public void cut() {
            if (isEditable() && !getSelectedText().isEmpty()) {
                copy();
                replaceSelection("");
            }
        }

        /** Pastes the plain text on the clipboard, from this editor or another program; line ends as \n. */
        @Override
        public void paste() {
            String text = Clipboard.getSystemClipboard().getString();
            if (isEditable() && text != null && !text.isEmpty()) {
                replaceSelection(text.replace("\r\n", "\n").replace('\r', '\n'));
            }
        }

        /** Undo and redo from the editor's own history, also for their keys. */
        @Override
        public void undo() {
            if (isEditable()) {
                takeBackTrial(); // the steps fit the text without the changes tried out
                undoHistory.undo();
            }
        }

        @Override
        public void redo() {
            if (isEditable()) {
                takeBackTrial();
                undoHistory.redo();
            }
        }

        /** Shows all of the cursor's line, as RichTextFX follows the cursor. */
        void showCaretLine() {
            super.requestFollowCaret();
        }
    }

    /** Where the first line of the text is, in the editor; far above it if it is scrolled out of sight. */
    private double textStart() {
        try {
            if (codeArea.firstVisibleParToAllParIndex() == 0) {
                return codeArea.screenToLocal(codeArea.getVisibleParagraphBoundsOnScreen(0)).getMinY();
            }
        } catch (RuntimeException e) {
            // nothing laid out
        }
        return Double.NEGATIVE_INFINITY;
    }

    /**
     * Scrolls by exactly {@code delta} px (> 0: the text moves up) and lays out at once, so the line is never drawn
     * where it was. Not {@code scrollYBy}: it goes by an estimate of the height of all lines, far off with the last
     * line as high as the window. Instead a region of {@code line} is shown that lies {@code delta} outside the
     * editor: it is moved in by exactly that much.
     */
    private void scrollBy(int line, double lineTop, double delta) {
        double regionTop = delta < 0
                ? delta - lineTop // its top delta above the editor
                : codeArea.getHeight() + delta - lineTop - 1; // its bottom delta below the editor
        codeArea.showParagraphRegion(line, new BoundingBox(0, regionTop, 1, 1));
        codeArea.layout();
    }

    /**
     * Where the cursor is on screen; none on an empty line, where it is at the top of the line. RichTextFX has no
     * bounds for the cursor while it blinks off, and wrong ones on an empty line (at the top of the editor, wherever
     * the line is): then those of the character before the cursor, or after it at the start of the line.
     */
    private Optional<Bounds> cursorBounds(int line, Bounds lineBounds) {
        Optional<Bounds> caret = codeArea.getCaretBounds()
                .filter(bounds -> bounds.getMinY() >= lineBounds.getMinY() - 1
                        && bounds.getMinY() <= lineBounds.getMaxY());
        if (caret.isPresent()) {
            return caret.filter(bounds -> bounds.getHeight() > 0);
        }
        int position = codeArea.getCaretPosition();
        Optional<Bounds> character;
        if (position > codeArea.getAbsolutePosition(line, 0)) {
            character = codeArea.getCharacterBoundsOnScreen(position - 1, position);
        } else if (codeArea.getParagraph(line).length() > 0) {
            character = codeArea.getCharacterBoundsOnScreen(position, position + 1);
        } else {
            character = Optional.empty();
        }
        return character.filter(bounds -> bounds.getHeight() > 0);
    }

    /**
     * Where the cursor is on screen, also on an empty line: there at the start of its line, a line high. None while
     * its line is not on screen.
     */
    private Optional<Bounds> caretOnScreen() {
        int line = codeArea.getCurrentParagraph();
        Optional<Bounds> paragraph = codeArea.getParagraphBoundsOnScreen(line);
        if (paragraph.isEmpty()) {
            return Optional.empty();
        }
        Bounds lineBounds = paragraph.get();
        return cursorBounds(line, lineBounds).or(() -> Optional.of(
                new BoundingBox(lineBounds.getMinX(), lineBounds.getMinY(), 1, lineHeight())));
    }

    /** From one line to the next, in px: a little more than the cursor is high. */
    private double linePitch(int line, double cursorHeight) {
        int pos = codeArea.getAbsolutePosition(line, 0);
        int end = pos + codeArea.getParagraph(line).length();
        return codeArea.getCharacterBoundsOnScreen(pos, Math.min(end, pos + 1))
                .filter(bounds -> bounds.getHeight() > 0)
                .map(Bounds::getHeight)
                .orElse(cursorHeight);
    }

    /**
     * Shortcut key and mouse wheel: up larger, down smaller, a step per notch. The editor does not
     * scroll meanwhile.
     */
    private void zoomWithWheel(ScrollEvent event) {
        if (!event.isShortcutDown()) {
            zoomScroll = 0;
            return;
        }
        event.consume();
        zoomScroll += event.getDeltaY();
        if (Math.abs(zoomScroll) >= WHEEL_NOTCH) {
            int zoom = Theme.editorZoomProperty().get();
            Theme.useEditorZoom(zoomScroll > 0 ? EditorZoom.larger(zoom) : EditorZoom.smaller(zoom));
            zoomScroll = 0;
        }
    }

    /** Another size of the text: the layout, the space below the text and the line numbers follow it. */
    private void zoomed() {
        endSpace.set(Math.max(0, codeArea.getHeight() - lineHeight()));
        updateLayoutStylesheet();
        measureLater.playFromStart(); // the line numbers are wider or narrower once laid out
        Platform.runLater(codeArea::showCaretLine); // where the cursor is stays in sight
    }

    /** The font of the text at the current zoom. */
    static Font font() {
        return Font.font(FONT_FAMILY, FONT_SIZE * zoom());
    }

    private static double zoom() {
        return Theme.editorZoomProperty().get() / 100.0;
    }

    private static double lineHeight() {
        Text text = new Text(MEASURED);
        text.setFont(font());
        return text.getLayoutBounds().getHeight();
    }

    /**
     * Gives the lines on screen, and some around them, their layout class from the latest parse, as paragraph style:
     * it changes neither the text nor what undo goes back to. The classes move with their lines while typing; they
     * are set anew after the next parse ({@link #showLayout}). Every change of a paragraph style costs (about
     * a quarter of a millisecond), so a long script gets them only where they are seen; scrolling brings the
     * others ({@link #scrolled()}). Only lines whose styles differ are changed.
     */
    private void updateParagraphStyles() {
        int lines = codeArea.getParagraphs().size();
        int first;
        int last;
        try {
            first = codeArea.firstVisibleParToAllParIndex();
            last = codeArea.lastVisibleParToAllParIndex();
        } catch (RuntimeException e) { // nothing laid out yet: the start of the text
            first = 0;
            last = 0;
        }
        int from = Math.max(0, first - STYLED_AROUND);
        int to = Math.min(lines, last + 1 + STYLED_AROUND);
        for (int line = from; line < to; line++) { // by line of the text
            List<String> styles = stylesOf(line, lines - 1);
            if (!codeArea.getParagraph(line).getParagraphStyle().equals(styles)) {
                codeArea.setParagraphStyle(line, styles);
            }
        }
        keepEndSpaceOnLastLine(); // also when it is far from the screen
    }

    private void showCurrentLine(Palette palette) {
        currentLine.setFill(palette.color(PaletteRole.CURRENT_LINE));
    }

    /** After scrolling: the lines now on screen get their styles, once the editor has been laid out. */
    private void scrolled() {
        scrollPending = true;
        if (!stylingScrolled) {
            stylingScrolled = true;
            Platform.runLater(() -> {
                stylingScrolled = false;
                updateParagraphStyles();
            });
        }
    }

    /**
     * Shows the screenplay layout for the current text, if it is switched on.
     *
     * @param classes the layout class of every line, null for lines without one
     */
    public void showLayout(List<String> classes) {
        lineClasses = classes;
        writing = writingClasses();
        int digits = String.valueOf(classes.size()).length();
        if (digits != lineNumberDigits) {
            lineNumberDigits = digits;
            measureLater.playFromStart(); // once the line numbers are laid out with the new width
        }
        updateParagraphStyles();
        keepLinesLater(); // the new styles move the lines
    }

    /** The take numbers of the current text, as {@link TakeNumbers#of} gives them. */
    public void showTakeNumbers(int[] numbers) {
        takeNumbers.show(numbers);
    }

    /** The first size at once, before anything is shown; later ones once they settled. */
    private void sizeChanged(double oldSize) {
        if (oldSize <= 0) {
            updateLayoutStylesheet();
        } else {
            sizeSettled.playFromStart();
        }
    }

    /**
     * Shows the lines of {@code types}, the types of the active parser extensions, in their colors, and lays them out
     * as they are printed; shows the text of {@code markups}, their markup, in the colors given to them.
     */
    public void useCustomLooks(List<CustomTypeLook> types, List<CustomMarkupLook> markups) {
        customTypes = List.copyOf(types);
        customMarkups = List.copyOf(markups);
        updateLayoutStylesheet();
    }

    /**
     * The paddings of the layout depend on the width of the editor, the space below the text on its height: a
     * stylesheet of its own. The take numbers go before the names, or into the margin without the layout.
     */
    private void updateLayoutStylesheet() {
        String css = ScriptLayout.endSpaceCss(endSpace.get());
        if (Theme.screenplayLayoutProperty().get() && codeArea.getWidth() > 0) {
            Node lineNumber = codeArea.lookup(".lineno");
            double numbers = (lineNumber == null ? 0 : lineNumber.getLayoutBounds().getWidth())
                    + takeNumbers.marginWidthProperty().get();
            css = ScriptLayout.css(Theme.pageLayout(), characterWidth(), codeArea.getWidth() - numbers,
                    endSpace.get(), customTypes.stream().map(CustomTypeLook::type).toList());
            double character = characterWidth();
            takeNumbers.beforeName(ScriptLayout.characterIndent(Theme.pageLayout(), character),
                    ScriptLayout.characterTop(Theme.pageLayout(), character), character);
        } else {
            takeNumbers.withoutLayout(characterWidth());
        }
        css = ScriptLayout.fontCss(FONT_SIZE * zoom(), LINE_NUMBER_SIZE * zoom())
                + CustomTypeStyles.highlightCss(customTypes, customMarkups) + css;
        String stylesheet = "data:text/css;base64,"
                + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
        if (Objects.equals(stylesheet, layoutStylesheet)) {
            return;
        }
        if (layoutStylesheet != null) {
            codeArea.getStylesheets().remove(layoutStylesheet);
        }
        if (stylesheet != null) {
            codeArea.getStylesheets().add(stylesheet);
        }
        layoutStylesheet = stylesheet;
    }

    private static double characterWidth() {
        Text text = new Text(MEASURED);
        text.setFont(font());
        return text.getLayoutBounds().getWidth() / MEASURED.length();
    }

    // ---- Changes, their origin and version ----

    /** Makes the changes of {@code change} with {@code changeOrigin}; then the origin is as it was. */
    public void changing(ChangeOrigin changeOrigin, Optional<String> pluginId, Runnable change) {
        ChangeOrigin before = origin;
        Optional<String> pluginBefore = originPlugin;
        origin = Objects.requireNonNull(changeOrigin);
        originPlugin = Objects.requireNonNull(pluginId);
        try {
            change.run();
        } finally {
            origin = before;
            originPlugin = pluginBefore;
        }
    }

    /**
     * One step of changes from RichTextFX: a key, a replacement, all of a replace all, an undo. It gets the next
     * version, goes into the history, is published, and everyone listening is told.
     */
    private void changed(List<PlainTextChange> plainChanges) {
        List<TextChange> changes = plainChanges.stream()
                .filter(change -> !change.isIdentity())
                .map(change -> new TextChange(change.getPosition(), change.getRemoved(), change.getInserted()))
                .toList();
        if (changes.isEmpty()) {
            return;
        }
        ChangeSet step = new ChangeSet(version + 1, changes, origin, originPlugin);
        version = step.version();
        history.add(step);
        anchors.removeIf(TextAnchor::isReleased);
        anchors.forEach(anchor -> anchor.move(step));
        redrawLinesAndBackgrounds();
        if (trial != null) {
            trial.changed(step); // before the history: changes that stay must be known to it first
        }
        undoHistory.changed(step);
        if (provisional != null) {
            provisional.textChanged(step.origin());
        }
        List.copyOf(places).forEach(TextPlace::textChanged);
        publishSnapshot();
        List.copyOf(changeListeners).forEach(listener -> listener.accept(step));
    }

    /**
     * Makes {@code changes} one after the other as one step, with {@code changeOrigin}: for undo and redo. The cursor
     * goes behind the text of the last one, as with the history of RichTextFX.
     */
    private void applyAs(List<Splice> changes, ChangeOrigin changeOrigin) {
        if (changes.isEmpty()) {
            return;
        }
        changing(changeOrigin, Optional.empty(), () -> make(changes));
        Splice last = changes.getLast();
        codeArea.moveTo(Math.min(last.from() + last.inserted().length(), codeArea.getLength()));
    }

    /** Makes {@code changes} one after the other, as one step; positions behind the end are taken as the end. */
    private void make(List<Splice> changes) {
        var multiChange = codeArea.createMultiChange(changes.size());
        int length = codeArea.getLength();
        for (Splice change : changes) {
            int from = Math.min(change.from(), length);
            int end = Math.min(change.end(), length);
            multiChange.replaceTextAbsolutely(from, end, change.inserted());
            length += change.inserted().length() - (end - from);
        }
        multiChange.commit();
    }

    /**
     * Makes changes from elsewhere, such as those of other people in a shared session: made on
     * the text in {@code knownVersion}, one after the other, they are moved through everything since. They are no
     * step for undo; the history, the cursor, the selection and the anchors are moved through them. They are made
     * also if the user may not edit the script.
     *
     * @param pluginId the plugin that brings them
     * @throws IllegalArgumentException if the steps since {@code knownVersion} are no longer kept, or a change does
     *                                  not fit the text of that version
     */
    public void applyRemote(long knownVersion, List<Splice> changes, Optional<String> pluginId) {
        List<Splice> local = history.since(knownVersion).orElseThrow(() -> new IllegalArgumentException(
                        "Version " + knownVersion + " is too old; the oldest kept is " + history.oldest()))
                .stream().flatMap(step -> step.changes().stream()).map(Splice::of).toList();
        int length = codeArea.getLength() - local.stream().mapToInt(Splice::shift).sum(); // as in that version
        for (Splice change : changes) {
            if (change.end() > length) {
                throw new IllegalArgumentException(change + " does not fit a text of " + length + " characters");
            }
            length += change.shift();
        }
        List<Splice> moved = ChangeTransform.withoutEmpty(ChangeTransform.transform(changes, local, true).first());
        if (moved.isEmpty()) {
            return;
        }
        int anchorBefore = codeArea.getAnchor();
        int caretBefore = codeArea.getCaretPosition();
        changing(ChangeOrigin.REMOTE, pluginId, () -> make(moved));
        // the selection does not grow by what comes at its edges; the cursor stays before what comes right at it
        Gravity anchorGravity = anchorBefore < caretBefore ? Gravity.RIGHT : Gravity.LEFT;
        Gravity caretGravity = caretBefore < anchorBefore ? Gravity.RIGHT : Gravity.LEFT;
        int anchor = anchorBefore;
        int caret = caretBefore;
        for (Splice change : moved) {
            anchor = ChangeHistory.map(anchor, change, anchorGravity);
            caret = ChangeHistory.map(caret, change, caretGravity);
        }
        if (Integer.signum(anchor - caret) == -Integer.signum(anchorBefore - caretBefore)) {
            anchor = caret; // all of the selection was removed
        }
        codeArea.selectRange(anchor, caret);
    }

    /**
     * Publishes the text, its version, the cursor and the selection together. The text is read anew only after a
     * change: a long script is not copied on every move of the cursor.
     */
    private void publishSnapshot() {
        TextSnapshot last = snapshot;
        String text = last.version() == version ? last.text() : codeArea.getText();
        snapshot = new TextSnapshot(text, version, codeArea.getCaretPosition(),
                codeArea.getSelection().getStart(), codeArea.getSelection().getEnd());
        if (!snapshot.equals(last)) {
            List.copyOf(snapshotListeners).forEach(listener -> listener.accept(snapshot));
        }
    }

    /**
     * {@code listener} gets what is published whenever the text, the cursor or the selection changed, on the JavaFX
     * thread; {@link #removeSnapshotListener} stops it.
     */
    public void onSnapshot(Consumer<TextSnapshot> listener) {
        snapshotListeners.add(Objects.requireNonNull(listener));
    }

    public void removeSnapshotListener(Consumer<TextSnapshot> listener) {
        snapshotListeners.remove(listener);
    }

    /** Whether the user, and plugins with their edits, may change the text. */
    public boolean isEditable() {
        return codeArea.isEditable();
    }

    /**
     * {@code false}: the text can only be read. Typing, pasting, the toolbar, undo, find and replace and renaming do
     * nothing; opening a file and changes from elsewhere still come in.
     */
    public void setEditable(boolean editable) {
        codeArea.setEditable(editable);
    }

    /**
     * Replaces the selection by {@code text}, or inserts it at the cursor, as a step of its own for undo; the cursor
     * is behind it then. Nothing if the script can only be read; whether it was made.
     */
    public boolean insertAtCursor(String text, ChangeOrigin changeOrigin, Optional<String> pluginId) {
        if (!isEditable()) {
            return false;
        }
        undoHistory.preventMerge();
        changing(changeOrigin, pluginId, () -> codeArea.replaceSelection(text));
        undoHistory.preventMerge();
        codeArea.requestFollowCaret();
        return true;
    }

    /** {@code listener} is told of every step of changes, on the JavaFX thread, right after it. */
    public void onChange(Consumer<ChangeSet> listener) {
        changeListeners.add(Objects.requireNonNull(listener));
    }

    /** Stops telling {@code listener}. */
    public void removeChangeListener(Consumer<ChangeSet> listener) {
        changeListeners.remove(listener);
    }

    /** The version of the text now. */
    public long version() {
        return version;
    }

    /** The text, its version, the cursor and the selection, as published last; from any thread. */
    public TextSnapshot snapshot() {
        return snapshot;
    }

    /** The steps kept for those who give positions in an older version. On the JavaFX thread. */
    public ChangeHistory history() {
        return history;
    }

    /**
     * A place that moves with the text, at {@code position} of the text in {@code knownVersion},
     * moved through everything since. On the JavaFX thread.
     *
     * @throws IllegalArgumentException if the steps since {@code knownVersion} are no longer kept, or the position is
     *                                  not in the text
     * @throws IllegalStateException    if the editor is closed
     */
    public TextAnchor createAnchor(long knownVersion, int position, Gravity gravity) {
        if (closed) {
            throw new IllegalStateException("The script is closed");
        }
        if (position < 0) {
            throw new IllegalArgumentException("Position " + position);
        }
        int now = history.map(position, knownVersion, gravity).orElseThrow(() -> new IllegalArgumentException(
                "Version " + knownVersion + " is too old; the oldest kept is " + history.oldest()));
        if (now > codeArea.getLength()) {
            throw new IllegalArgumentException("Position " + position + " is behind the end of the text");
        }
        TextAnchor anchor = new TextAnchor(now, Objects.requireNonNull(gravity));
        anchors.add(anchor);
        return anchor;
    }

    /**
     * Starts provisional text at the cursor; it replaces the selection once it is taken over. One
     * shown before is cancelled.
     */
    public ProvisionalText compose() {
        if (provisional != null) {
            provisional.cancel();
        }
        provisional = new ProvisionalText(this, codeArea, layer, codeArea.getSelection().getStart(),
                codeArea.getSelection().getEnd());
        return provisional;
    }

    /**
     * Shows the cursor of another person at {@code position} of the text of {@code version}, with
     * a tag with {@code name}, in {@code color}: a color of CSS, such as {@code #3a7bd5} or {@code -fe-accent}.
     *
     * @throws IllegalArgumentException as {@link #createAnchor} does
     */
    public OtherCursor addCursor(long version, int position, String name, String color) {
        OtherCursor cursor = new OtherCursor(this, codeArea, layer, createAnchor(version, position, Gravity.LEFT),
                name, color);
        otherCursors.add(cursor);
        return cursor;
    }

    void cursorClosed(OtherCursor cursor) {
        otherCursors.remove(cursor);
    }

    void placeAdded(TextPlace place) {
        places.add(place);
    }

    void placeRemoved(TextPlace place) {
        places.remove(place);
    }

    /** {@code ended} was taken over or cancelled. */
    void provisionalTextEnded(ProvisionalText ended) {
        if (provisional == ended) {
            provisional = null;
        }
    }

    /**
     * Replaces the text from {@code start} to {@code end} by {@code text} as a step of its own for undo. With
     * {@code cursorBehind} the cursor goes behind the new text; else the cursor and the selection stay where they
     * are, and what comes right at the cursor goes behind it. Nothing if the script can only be read; whether it was
     * made.
     */
    boolean replaceAsStep(int start, int end, String text, ChangeOrigin changeOrigin, Optional<String> pluginId,
                          boolean cursorBehind) {
        if (!isEditable()) {
            return false;
        }
        int anchorBefore = codeArea.getAnchor();
        int caretBefore = codeArea.getCaretPosition();
        undoHistory.preventMerge();
        changing(changeOrigin, pluginId, () -> codeArea.replaceText(start, end, text));
        undoHistory.preventMerge();
        if (cursorBehind) {
            codeArea.requestFollowCaret();
        } else {
            Splice made = new Splice(start, end - start, text);
            codeArea.selectRange(ChangeHistory.map(anchorBefore, made, Gravity.LEFT),
                    ChangeHistory.map(caretBefore, made, Gravity.LEFT));
        }
        return true;
    }

    /** The script is closed: its anchors are released and no more are made. */
    public void close() {
        if (provisional != null) {
            provisional.cancel();
        }
        List.copyOf(otherCursors).forEach(OtherCursor::close);
        List.copyOf(markSets).forEach(TextMarks::close);
        markTooltip.hide();
        closed = true;
        anchors.forEach(TextAnchor::release);
        anchors.clear();
    }

    /** The text area itself, for tests that type into it as with the keyboard. */
    CodeArea area() {
        return codeArea;
    }

    /** The editor to put into a window. */
    public Node node() {
        return node;
    }

    /** Replaces the whole text, e.g. after opening a file. Undo cannot go back before this text. */
    public void setText(String text) {
        setText(text, Optional.empty());
    }

    /** {@link #setText(String)}, told as made by the plugin {@code pluginId}. */
    public void setText(String text, Optional<String> pluginId) {
        changing(ChangeOrigin.LOAD, pluginId, () -> codeArea.replaceText(text)); // forgets the history
        codeArea.moveTo(0);
        codeArea.requestFollowCaret();
    }

    /**
     * Replaces a part of the text as one change that can be undone; the cursor keeps its place in the rest. For a
     * new script it is the text the script starts with, such as its title page: as when a file is opened, undo
     * cannot take it away (origin {@link ChangeOrigin#LOAD}); the cursor goes to the end, where writing
     * starts.
     */
    public void replace(int start, int end, String replacement, boolean newScript) {
        if (!newScript && !isEditable()) {
            return;
        }
        changing(newScript ? ChangeOrigin.LOAD : origin, originPlugin,
                () -> codeArea.replaceText(start, end, replacement));
        if (newScript) {
            codeArea.moveTo(codeArea.getLength());
            keepLinesBelowCursor = true; // as after a key: lines stay free below the cursor
            codeArea.requestFollowCaret();
        }
    }

    /**
     * Replaces a part of the text as part of saving: no step of its own to undo, the steps before it stay, the cursor
     * stays at its place in the text. Nothing happens if the script may not be changed.
     */
    public void replaceWhenSaving(int start, int end, String replacement) {
        if (isEditable()) {
            changing(ChangeOrigin.SAVE, Optional.empty(), () -> codeArea.replaceText(start, end, replacement));
        }
    }

    /**
     * Marks the places found by the search over the highlighting, {@code current} stronger (-1: none); no places
     * take the marks away.
     */
    public void showMatches(List<TextSearch.Match> found, int current) {
        matches = List.copyOf(found);
        currentMatch = current;
        if (!highlighting.isEmpty()) {
            showHighlighting(highlighting);
        }
    }

    /** Selects the text from {@code start} to {@code end} and shows it, in the middle if it was out of sight. */
    public void select(int start, int end) {
        codeArea.selectRange(start, end);
        int paragraph = codeArea.getCurrentParagraph();
        if (inSight(paragraph)) {
            codeArea.requestFollowCaret();
        } else {
            codeArea.showParagraphAtCenter(paragraph);
        }
    }

    /** Where the selection starts and ends (both the cursor without one). */
    public int selectionStart() {
        return codeArea.getSelection().getStart();
    }

    public int selectionEnd() {
        return codeArea.getSelection().getEnd();
    }

    public String selectedText() {
        return codeArea.getSelectedText();
    }

    /**
     * Replaces the places from {@code start} to {@code end} of each match by {@code replacement}, all as one change
     * that can be undone; the rest keeps its highlighting.
     */
    public void replaceAll(List<TextSearch.Match> places, String replacement) {
        if (places.isEmpty() || !isEditable()) {
            return;
        }
        var change = codeArea.createMultiChange(places.size());
        for (int i = places.size() - 1; i >= 0; i--) { // from the end: the places before keep their positions
            change.replaceText(places.get(i).start(), places.get(i).end(), replacement);
        }
        change.commit();
    }

    /**
     * Starts trying out changes ({@link Trial}), after taking back those tried out before. Empty if the script may
     * not be changed.
     *
     * @param interrupted runs on the JavaFX thread, after the event at hand, when something else changes the text while
     *                    the trial runs, or the editor takes the changes back itself (undo, redo, another trial)
     */
    public Optional<Trial> tryOut(Runnable interrupted) {
        if (!isEditable()) {
            return Optional.empty();
        }
        takeBackTrial();
        trial = new Trial(Objects.requireNonNull(interrupted));
        return Optional.of(trial);
    }

    /** Takes back the changes tried out, for undo, redo or another trial; whoever tried them out is told. */
    private void takeBackTrial() {
        Trial ending = trial;
        if (ending != null) {
            ending.takeBack();
            Platform.runLater(ending.interrupted);
        }
    }

    /**
     * Changes tried out, such as a character renamed while its new name is typed. They are in the text like any
     * other change, but they are no step to undo: {@link #takeBack()} takes them back as a whole, and what is to
     * stay is then made as a change of its own. Undo and redo take them back first.
     * <p>
     * If something else changes the text while they are there (a plugin, changes from elsewhere), the trial is
     * interrupted: it takes no more changes, the history moves its steps through those tried out, and taking them
     * back moves them through what came since.
     */
    public final class Trial {

        /** Every change tried out, in the order they were made. */
        private final List<TextChange> made = new ArrayList<>();
        private final Runnable interrupted;
        /** The version of the text after the last change tried out. */
        private long madeOn = version;
        private boolean wasInterrupted;

        private Trial(Runnable interrupted) {
            this.interrupted = interrupted;
            history.hold(this, madeOn);
        }

        /** Whether it takes changes: neither taken back nor interrupted. */
        public boolean isRunning() {
            return trial == this && !wasInterrupted;
        }

        /** Makes {@code edits} (in the order of the text, not overlapping); nothing if it no longer runs. */
        public void change(List<CharacterRenaming.Edit> edits) {
            if (!isRunning() || edits.isEmpty()) {
                return;
            }
            changing(ChangeOrigin.TRIAL, Optional.empty(), () -> {
                var change = codeArea.createMultiChange(edits.size());
                for (int i = edits.size() - 1; i >= 0; i--) { // from the end: the places before keep their positions
                    change.replaceText(edits.get(i).start(), edits.get(i).end(), edits.get(i).replacement());
                }
                change.commit();
            });
        }

        /** Takes back every change tried out and ends the trial; nothing if it has ended. */
        public void takeBack() {
            if (trial != this) {
                return;
            }
            trial = null;
            List<Splice> back = new ArrayList<>(made.size());
            for (int i = made.size() - 1; i >= 0; i--) { // the last first
                back.add(Splice.of(made.get(i).inverse()));
            }
            try {
                if (back.isEmpty()) {
                    return;
                }
                if (wasInterrupted) {
                    applyRemote(madeOn, back, Optional.empty());
                } else {
                    changing(ChangeOrigin.TRIAL, Optional.empty(), () -> make(back));
                }
            } catch (IllegalArgumentException replaced) {
                // the whole text was replaced meanwhile (a file opened again): nothing of the trial is left
            } finally {
                history.release(this);
            }
        }

        /** A step of changes was made in the text while the trial is there. */
        private void changed(ChangeSet step) {
            if (step.origin() == ChangeOrigin.TRIAL) {
                made.addAll(step.changes());
                madeOn = step.version();
                history.hold(this, madeOn);
            } else if (!wasInterrupted) {
                wasInterrupted = true;
                undoHistory.keptAsFromElsewhere(made);
                Platform.runLater(interrupted);
            }
        }
    }

    /**
     * Makes {@code edits} (in the order of the text, not overlapping) as one change that can be undone; undoing it
     * and doing it again also runs {@code hook}.
     */
    public void edit(List<CharacterRenaming.Edit> edits, UndoHook hook) {
        if (edits.isEmpty() || !isEditable()) {
            return;
        }
        undoHistory.preventMerge(); // a step of its own: the hook belongs to it alone
        var change = codeArea.createMultiChange(edits.size());
        for (int i = edits.size() - 1; i >= 0; i--) { // from the end: the places before keep their positions
            change.replaceText(edits.get(i).start(), edits.get(i).end(), edits.get(i).replacement());
        }
        change.commit();
        undoHistory.preventMerge();
        undoHistory.hookLastStep(hook);
    }

    /** Replaces the whole text as one change that can be undone. */
    public void replaceText(String text) {
        if (!isEditable()) {
            return;
        }
        codeArea.replaceText(text);
        codeArea.moveTo(0);
        codeArea.requestFollowCaret();
    }

    public String getText() {
        return codeArea.getText();
    }

    /** The line of the cursor, counted from 0 like {@code Line.getLineNr()}. */
    public int cursorLine() {
        return codeArea.getCurrentParagraph();
    }

    public void requestFocus() {
        codeArea.requestFocus();
    }

    /**
     * Puts the cursor at {@code line} and {@code column} (from 0, kept within the text), shows that line (in the
     * middle of the editor if it was out of sight) and gives the editor the focus, in its window.
     */
    public void goTo(int line, int column) {
        int paragraph = Math.clamp(line, 0, codeArea.getParagraphs().size() - 1);
        codeArea.moveTo(paragraph, Math.clamp(column, 0, codeArea.getParagraph(paragraph).length()));
        if (inSight(paragraph)) {
            codeArea.showCaretLine();
        } else {
            codeArea.showParagraphAtCenter(paragraph);
        }
        if (codeArea.getScene() != null && !codeArea.getScene().getWindow().isFocused()) {
            codeArea.getScene().getWindow().requestFocus(); // the list may be in a window of its own
        }
        codeArea.requestFocus();
    }

    private boolean inSight(int paragraph) {
        try {
            return paragraph >= codeArea.firstVisibleParToAllParIndex()
                    && paragraph <= codeArea.lastVisibleParToAllParIndex();
        } catch (IllegalArgumentException | IllegalStateException e) {
            return false; // not laid out yet
        }
    }

    /**
     * Suggests and completes character names while typing ({@link NameCompletion}), from a parse that is always the
     * one of the text as it is now.
     *
     * @param script the parsed current text
     */
    public void completeCharacterNames(Supplier<ParserResult> script) {
        completeCharacterNames(script, () -> true);
    }

    /**
     * Suggests and completes character names while typing ({@link NameCompletion}), from a parse that may lag
     * behind the text: {@link #scriptParsed} tells when it has caught up.
     *
     * @param script    the latest parse of the text
     * @param parsedNow whether {@code script} is the parse of the text as it is now
     */
    public void completeCharacterNames(Supplier<ParserResult> script, BooleanSupplier parsedNow) {
        parsedScript = script;
        nameCompletion = new NameCompletion(codeArea, script, parsedNow, this::caretOnScreen);
        codeArea.addEventFilter(KeyEvent.KEY_PRESSED, event -> lineKeys(script, event)); // after it: see lineKeys
    }

    /** Tells that the text as it is now has been parsed: a list of names that waits for it is filled. */
    public void scriptParsed() {
        if (nameCompletion != null) {
            nameCompletion.scriptParsed();
        }
    }

    /**
     * Suggests on the title page also the keys that {@code keys} gives, the keys of the active parser extensions,
     * after the built-in ones. Only after {@link #completeCharacterNames}.
     */
    public void suggestTitleKeys(Supplier<List<String>> keys) {
        if (nameCompletion != null) {
            nameCompletion.useExtensionKeys(keys);
        }
    }

    /**
     * Does an action on the text: emphasis or a Fountain element, as from the toolbar, one step for undo; or one of
     * the actions the editor otherwise runs on its own keys, such as a new element or completing a name, as if its
     * keys were pressed (for plugins).
     */
    public void run(EditorAction action) {
        if (!isEditable() && action != EditorAction.SCROLL_UP && action != EditorAction.SCROLL_DOWN
                && action != EditorAction.SHOW_IN_DETAILS) {
            return; // the script can only be read
        }
        if (EditorAction.IN_EDITOR.contains(action)) {
            if (parsedScript != null) {
                runInEditor(action, parsedScript);
            }
            return;
        }
        if (action == EditorAction.COMPLETE_NAME) {
            if (nameCompletion != null) {
                nameCompletion.completeOrOpen();
            }
            return;
        }
        String text = codeArea.getText();
        int start = codeArea.getSelection().getStart();
        int end = codeArea.getSelection().getEnd();
        Function<ScriptEdits.LineMark, Optional<ScriptEdits.Edit>> lineMark =
                mark -> Optional.of(ScriptEdits.toggleLineMark(text, start, end, mark));
        Optional<ScriptEdits.Edit> edit = switch (action) {
            case BOLD -> ScriptEdits.toggleEmphasis(text, start, end, EmphasisScanner.Kind.BOLD);
            case ITALIC -> ScriptEdits.toggleEmphasis(text, start, end, EmphasisScanner.Kind.ITALIC);
            case UNDERLINE -> ScriptEdits.toggleEmphasis(text, start, end, EmphasisScanner.Kind.UNDERLINE);
            case NOTE -> Optional.of(ScriptEdits.toggleAround(text, start, end, "[[", "]]"));
            case BONEYARD -> Optional.of(ScriptEdits.toggleAround(text, start, end, "/*", "*/"));
            case HEADING -> lineMark.apply(ScriptEdits.LineMark.HEADING);
            case CHARACTER -> lineMark.apply(ScriptEdits.LineMark.CHARACTER);
            case TRANSITION -> lineMark.apply(ScriptEdits.LineMark.TRANSITION);
            case CENTERED -> lineMark.apply(ScriptEdits.LineMark.CENTERED);
            case LYRICS -> lineMark.apply(ScriptEdits.LineMark.LYRICS);
            case PAGE_BREAK -> Optional.of(ScriptEdits.togglePageBreak(text, codeArea.getCaretPosition()));
            default -> throw new IllegalArgumentException("Not an action on the script: " + action);
        };
        edit.ifPresent(change -> apply(change, true)); // its own step: not merged with what was typed before or after
        codeArea.requestFocus();
    }

    /**
     * The emphasis at the cursor or of the selection, for the toolbar; none for a selection over several lines.
     */
    public Set<EmphasisScanner.Kind> emphasisAtSelection() {
        int start = codeArea.getSelection().getStart();
        int end = codeArea.getSelection().getEnd();
        int line = codeArea.offsetToPosition(start, Bias.Forward).getMajor();
        int lineEnd = codeArea.offsetToPosition(end, Bias.Backward).getMajor();
        if (line != lineEnd) {
            return EnumSet.noneOf(EmphasisScanner.Kind.class);
        }
        int lineStart = codeArea.getAbsolutePosition(line, 0);
        return EmphasisToggle.kindsAt(codeArea.getParagraph(line).getText(), start - lineStart, end - lineStart);
    }

    /** {@code listener} runs whenever the cursor or the selection moves, or the text changes. */
    public void onSelectionChanged(Runnable listener) {
        codeArea.selectionProperty().addListener((observable, oldSelection, selection) -> listener.run());
        codeArea.caretPositionProperty().addListener((observable, oldPosition, position) -> listener.run());
        codeArea.textProperty().addListener((observable, oldText, text) -> listener.run());
    }

    /** {@code listener} gets the new text after every change. */
    public void onTextChanged(Consumer<String> listener) {
        codeArea.textProperty().addListener((observable, oldText, newText) -> listener.accept(newText));
    }

    /** The menu that opens with a right click in the editor; the window gives it. */
    public void useContextMenu(ContextMenu menu) {
        codeArea.setContextMenu(menu);
    }

    /** Undo and redo, as Strg+Z and Strg+Y do. */
    public void undo() {
        codeArea.undo();
    }

    public void redo() {
        codeArea.redo();
    }

    /** Cut, copy and paste with the system clipboard, as Strg+X, C and V do. */
    public void cut() {
        codeArea.cut();
    }

    public void copy() {
        codeArea.copy();
    }

    public void paste() {
        codeArea.paste();
    }

    /** The lines from which a click with Strg leads somewhere; they show it under the mouse with Strg held. */
    public void useLinkLines(Set<Integer> lines) {
        linkHover.useLinkLines(lines);
    }

    /**
     * {@code listener} gets line and column (from 0) of a click with the shortcut key (Strg) held, and of the cursor
     * on {@link EditorAction#SHOW_IN_DETAILS}.
     */
    public void onShortcutClick(BiConsumer<Integer, Integer> listener) {
        showInDetails = listener;
        codeArea.addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
            if (event.isShortcutDown() && event.getButton() == MouseButton.PRIMARY) {
                listener.accept(codeArea.getCurrentParagraph(), codeArea.getCaretColumn());
            }
        });
    }

    /** Where {@link EditorAction#SHOW_IN_DETAILS} goes. */
    private BiConsumer<Integer, Integer> showInDetails = (line, column) -> { };

    /**
     * The keys that work on lines: the actions of {@link EditorAction#IN_EDITOR}, line breaks
     * among them, with the shortcuts set now. After the completion of names, which keeps Enter while its list
     * is open. Keys no action has do what they do in any text: Enter without a shortcut is a line break.
     */
    private void lineKeys(Supplier<ParserResult> script, KeyEvent event) {
        if (event.isConsumed()) {
            return;
        }
        Shortcuts shortcuts = Shortcuts.current();
        EditorAction.IN_EDITOR.stream()
                .filter(action -> shortcuts.matches(action, event))
                .findFirst()
                .ifPresent(action -> {
                    event.consume();
                    run(action); // also checks whether the script may be edited
                });
    }

    private void runInEditor(EditorAction action, Supplier<ParserResult> script) {
        switch (action) {
            case NEW_ELEMENT, NEW_LINE -> {
                Map<Integer, LineType> types = LineTypes.of(script.get().content());
                ScriptEdits.Edit edit = LineEdits.enter(codeArea.getText(), codeArea.getSelection().getStart(),
                        codeArea.getSelection().getEnd(), types, action == EditorAction.NEW_LINE);
                apply(edit, false);
                if (action == EditorAction.NEW_ELEMENT && atNewParagraph() && nameCompletion != null
                        && Theme.suggestCharactersProperty().get()) {
                    Platform.runLater(nameCompletion::openForNextCharacter); // once the cursor is in the new line
                } else if (action == EditorAction.NEW_ELEMENT && nameCompletion != null) {
                    // on the title page Enter starts a new entry: the keys it does not have yet
                    Platform.runLater(nameCompletion::openForTitleKey);
                }
            }
            case TAB_IN_DIALOGUE -> LineEdits.tabInDialogue(codeArea.getText(),
                            codeArea.getSelection().getStart(), codeArea.getSelection().getEnd(),
                            LineTypes.of(script.get().content()))
                    .ifPresentOrElse(edit -> apply(edit, true), () -> codeArea.replaceSelection("\t"));
            case MOVE_UP, MOVE_DOWN -> {
                Map<Integer, LineType> types = LineTypes.of(script.get().content());
                LineEdits.move(codeArea.getText(), codeArea.getSelection().getStart(),
                        codeArea.getSelection().getEnd(), action == EditorAction.MOVE_UP, types)
                        .ifPresent(edit -> apply(edit, true));
            }
            case SCROLL_UP -> scrollOneLine(-1);
            case SCROLL_DOWN -> scrollOneLine(1);
            case SHOW_IN_DETAILS -> showInDetails.accept(codeArea.getCurrentParagraph(), codeArea.getCaretColumn());
            default -> throw new IllegalArgumentException("Not an action of the editor: " + action);
        }
    }

    /**
     * Whether the cursor is in an empty line below an empty line, with nothing selected: where a new paragraph, a
     * character among others, begins.
     */
    private boolean atNewParagraph() {
        int line = codeArea.getCurrentParagraph();
        return line > 0 && codeArea.getSelection().getLength() == 0
                && codeArea.getParagraph(line).getText().isBlank()
                && codeArea.getParagraph(line - 1).getText().isBlank();
    }

    /** The types of the lines as the script is parsed now; none before a parse is at hand. */
    private Map<Integer, LineType> lineTypes() {
        return parsedScript == null ? Map.of() : LineTypes.of(parsedScript.get().content());
    }

    /** Makes the edit (nothing for null); {@code ownStep}: not merged with what is typed before or after. */
    private void apply(ScriptEdits.Edit edit, boolean ownStep) {
        if (ownStep) {
            undoHistory.preventMerge();
        }
        codeArea.replaceText(edit.from(), edit.to(), edit.replacement());
        if (ownStep) {
            undoHistory.preventMerge();
        }
        codeArea.selectRange(edit.selectionStart(), edit.selectionEnd());
        codeArea.requestFollowCaret();
    }

    /** Scrolls the editor by one line, the cursor stays where it is. */
    private void scrollOneLine(int direction) {
        keepLinesBelowCursor = false; // the cursor may leave the screen; the next move of it brings it back
        try {
            int first = codeArea.firstVisibleParToAllParIndex();
            if (direction < 0 && first == 0 && textStart() >= 0) {
                return; // the first line is at the top already
            }
            double delta = direction * lineHeight();
            if (direction < 0 && first == 0) {
                delta = Math.max(delta, textStart()); // not above the start of the text
            }
            // by so few px the estimate of the heights does not matter; a region far below the first line, as
            // scrollBy shows it, did not move the editor down
            codeArea.scrollYBy(delta);
        } catch (RuntimeException e) {
            // nothing laid out yet
        }
    }

    /** The column of the cursor in its line, from 0. */
    public int cursorColumn() {
        return codeArea.getCaretColumn();
    }

    /** {@code listener} runs whenever the cursor moves, also within its line. */
    public void onCaretMoved(Runnable listener) {
        codeArea.caretPositionProperty().addListener((observable, oldPosition, position) -> listener.run());
    }

    /** {@code listener} gets the new {@link #cursorLine()} whenever the cursor moves to another line. */
    public void onCursorLineChanged(IntConsumer listener) {
        codeArea.currentParagraphProperty().addListener((observable, oldLine, newLine) -> listener.accept(newLine));
    }

    /**
     * Shows the highlighting for the current text; the spans must cover exactly the whole text. Only lines whose
     * styles change are set: a keystroke usually changes one line, and setting all of a long script costs.
     */
    public void showHighlighting(List<StyledSpan> spans) {
        highlighting = spans;
        boolean wholeText = spans.stream().mapToInt(StyledSpan::length).sum() == codeArea.getLength();
        List<StyledSpan> shown = wholeText ? withMarks(spans) : spans;
        List<Integer> lineLengths = codeArea.getParagraphs().stream().map(paragraph -> paragraph.length()).toList();
        StyleSpanLines.byLine(shown, lineLengths).ifPresentOrElse(this::showByLine,
                () -> codeArea.setStyleSpans(0, StyleSpanLines.toStyleSpans(shown)));
        redrawLinesAndBackgrounds();
    }

    /**
     * Lays out the lines on screen once more right after the next layout, before the frame is drawn, while marks or
     * places found are shown. RichTextFX draws the lines under the text and the backgrounds of a line only when it
     * lays the line out, and a line whose text or styles just changed gets its styles only after that: without a
     * second layout, its marks would show only once the line is laid out for another reason, such as the cursor
     * leaving it. Doing it before the frame is drawn keeps the marks from flickering while the user types.
     */
    private void redrawLinesAndBackgrounds() {
        javafx.scene.Scene scene = codeArea.getScene();
        if (redrawPlanned || scene == null
                || (matches.isEmpty() && markSets.stream().allMatch(set -> set.placed().isEmpty()))) {
            return;
        }
        redrawPlanned = true;
        scene.addPostLayoutPulseListener(new Runnable() {
            @Override
            public void run() {
                scene.removePostLayoutPulseListener(this);
                redrawPlanned = false;
                codeArea.lookupAll(".paragraph-text").forEach(line -> {
                    if (line instanceof javafx.scene.Parent parent) {
                        parent.applyCss();
                        parent.requestLayout();
                        parent.layout();
                    }
                });
            }
        });
    }

    /**
     * The highlighting with the marks, the places found and the link under the mouse over it. A place found hides the
     * background of a mark, so it can be seen.
     */
    private List<StyledSpan> withMarks(List<StyledSpan> spans) {
        List<StyledSpan> marked = SpanOverlay.over(spans, markRanges());
        List<StyledSpan> found = matches.isEmpty() ? marked
                : withoutMarkBackgrounds(TextSearch.marked(marked, matches, currentMatch));
        return linkHover.link().filter(link -> link.end() <= codeArea.getLength())
                .map(link -> TextSearch.marked(found, List.of(link), -1, "link-hover", "link-hover"))
                .orElse(found);
    }

    /** Sets the styles of the lines that show others. */
    private void showByLine(List<List<StyledSpan>> lines) {
        for (int line = 0; line < lines.size(); line++) { // by line of the text
            List<StyledSpan> wanted = lines.get(line);
            if (!StyleSpanLines.sameStyles(codeArea.getParagraph(line).getStyleSpans(), wanted)) {
                codeArea.setStyleSpans(line, 0, StyleSpanLines.toStyleSpans(wanted));
            }
        }
    }

    /** Where the marks are now, with their style classes; those without text are left out. */
    private List<SpanOverlay.Range> markRanges() {
        List<SpanOverlay.Range> ranges = new ArrayList<>();
        int length = codeArea.getLength();
        for (TextMarks set : markSets) {
            for (TextMarks.Placed mark : set.placed()) {
                int from = mark.from().position();
                int to = Math.min(mark.to().position(), length);
                if (from < to) {
                    ranges.add(new SpanOverlay.Range(from, to, List.of(mark.style().styleClass())));
                }
            }
        }
        return ranges;
    }

    private static List<StyledSpan> withoutMarkBackgrounds(List<StyledSpan> spans) {
        return spans.stream().map(span -> !span.styles().contains("find-match") ? span
                : new StyledSpan(span.length(), span.styles().stream()
                        .filter(style -> !style.startsWith(TextMarkStyle.BACKGROUND_CLASS)).toList())).toList();
    }

    /**
     * A new set of marks in the text, shown until it is closed or the editor is closed.
     *
     * @throws IllegalStateException if the editor is closed
     */
    public TextMarks addMarks() {
        if (closed) {
            throw new IllegalStateException("The script is closed");
        }
        TextMarks set = new TextMarks(this);
        markSets.add(set);
        return set;
    }

    /** The sets of marks shown in the text. */
    public List<TextMarks> markSets() {
        return List.copyOf(markSets);
    }

    /** The marks of a set changed: they are drawn anew. */
    void marksChanged() {
        updateMarksStylesheet();
        showHighlightingAgain();
    }

    void marksClosed(TextMarks set) {
        markSets.remove(set);
        marksChanged();
    }

    /** A rule for each style of the marks shown, in a stylesheet of its own. */
    private void updateMarksStylesheet() {
        Set<TextMarkStyle> styles = new HashSet<>();
        markSets.forEach(set -> set.placed().forEach(mark -> styles.add(mark.style())));
        String css = TextMarkStyles.css(styles, Theme.palette());
        String stylesheet = css.isEmpty() ? null : "data:text/css;base64,"
                + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
        if (Objects.equals(stylesheet, marksStylesheet)) {
            return;
        }
        if (marksStylesheet != null) {
            codeArea.getStylesheets().remove(marksStylesheet);
        }
        if (stylesheet != null) {
            codeArea.getStylesheets().add(stylesheet);
        }
        marksStylesheet = stylesheet;
    }

    /** Shows what the marks at {@code index} of the text say, one below the other, if any says something. */
    private void showMarkTooltip(int index, javafx.geometry.Point2D screen) {
        List<String> texts = new ArrayList<>();
        for (TextMarks set : markSets) {
            for (TextMarks.Placed mark : set.placed()) {
                if (mark.from().position() <= index && index < mark.to().position()) {
                    mark.tooltip().filter(text -> !texts.contains(text)).ifPresent(texts::add);
                }
            }
        }
        if (texts.isEmpty()) {
            markTooltip.hide();
            return;
        }
        markTooltip.setText(String.join("\n", texts));
        markTooltip.show(codeArea, screen.getX(), screen.getY() + MARK_TOOLTIP_OFFSET);
    }

    /** The highlighting last shown, with the places found and the link as they are now. */
    private void showHighlightingAgain() {
        if (!highlighting.isEmpty()) {
            showHighlighting(highlighting);
        }
    }
}
