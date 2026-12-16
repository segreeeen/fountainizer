package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The spacing of lines of types that parser extensions add. */
class ScriptPageLayoutCustomSpacingTest {

    private static final ScriptPageLayout.Spacing INDENTED = new ScriptPageLayout.Spacing(30, 0, 0, 0,
            ScriptPageLayout.Alignment.LEFT);
    private static final ScriptPageLayout.Spacing RIGHT = new ScriptPageLayout.Spacing(0, 10, 0, 0,
            ScriptPageLayout.Alignment.RIGHT);

    /** A line that answers only its type and its custom type. */
    private static Line line(LineType type, CustomLineType custom) {
        return (Line) Proxy.newProxyInstance(Line.class.getClassLoader(), new Class<?>[] {Line.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getLineType" -> type;
                    case "getCustomType" -> Optional.ofNullable(custom);
                    default -> throw new UnsupportedOperationException(method.getName());
                });
    }

    @Test
    void aCustomLineHasTheSpacingOfTheLayoutElseOfItsTypeElseOfAction() {
        CustomLineType plain = CustomLineTypeBuilder.lineType("radio.sound", "Sound").build();
        CustomLineType indented = CustomLineTypeBuilder.lineType("radio.music", "Music").spacing(INDENTED).build();
        ScriptPageLayout layout = ScriptPageLayout.standard();

        assertEquals(layout.spacing(LineType.ACTION), layout.spacing(line(LineType.CUSTOM, plain)));
        assertEquals(INDENTED, layout.spacing(line(LineType.CUSTOM, indented)));
        ScriptPageLayout changed = layout.withCustomSpacing("radio.music", RIGHT);
        assertEquals(RIGHT, changed.spacing(line(LineType.CUSTOM, indented)));
        assertEquals(changed.spacing(LineType.DIALOGUE), changed.spacing(line(LineType.DIALOGUE, null)));
    }

    @Test
    void theCustomSpacingStaysWhenOtherPartsChange() {
        ScriptPageLayout layout = ScriptPageLayout.standard().withCustomSpacing("radio.music", RIGHT)
                .withPaper(ScriptPageLayout.Paper.A4)
                .withMargins(new ScriptPageLayout.Margins(1, 2, 3, 4))
                .withSpacing(LineType.ACTION, INDENTED);
        assertEquals(RIGHT, layout.customSpacings().get("radio.music"));
        assertEquals(0, ScriptPageLayout.standard().customSpacings().size());
    }
}
