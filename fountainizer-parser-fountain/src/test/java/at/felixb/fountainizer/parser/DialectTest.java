package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.Note;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.dialect.CharacterEdit;
import at.felixb.fountainizer.core.api.parser.dialect.Dialect;
import at.felixb.fountainizer.core.api.parser.dialect.Numbering;
import at.felixb.fountainizer.core.api.parser.dialect.Session;
import at.felixb.fountainizer.core.api.parser.dialect.TitlePlace;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;
import at.felixb.fountainizer.printer.json.JsonPrinterFactory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where the parser asks the session of a dialect, and what the session can change. */
class DialectTest {

    private static final String SCRIPT = """
            Title: Big Fish
            Source: a novel

            INT. HOUSE - DAY

            Mister Bob
            Hello.

            VORHANG AUF.

            ALICE
            Hi. [[a note]]
            """;

    /** A session that changes nothing; the tests override what they look at. */
    private static class Quiet implements Session {
        private final Session none = NoDialect.INSTANCE.start("");

        @Override
        public Optional<TitlePlace> titlePlace(String key) {
            return none.titlePlace(key);
        }

        @Override
        public boolean isTransition(Line line) {
            return none.isTransition(line);
        }

        @Override
        public boolean isCharacter(Line line) {
            return none.isCharacter(line);
        }

        @Override
        public void lineRead(Line line, CharacterEdit edit) {
            none.lineRead(line, edit);
        }

        @Override
        public MetaData bodyRead(Content content, List<? extends Note> notes, Numbering numbering) {
            return none.bodyRead(content, notes, numbering);
        }

        @Override
        public void finish(Content content, Numbering numbering) {
            none.finish(content, numbering);
        }
    }

    private record Place(LineType place, int rank) implements TitlePlace {
    }

    private static ParserResult parse(String text, Function<String, Session> sessions, ParserExtension... extensions) {
        Dialect dialect = sessions::apply;
        return FountainParserFactory.create(new TestOptions(), dialect, List.of(extensions)).parse(text);
    }

    private static Line line(ParserResult result, String text) {
        for (Line line : result.content()) {
            if (text.equals(line.getText())) {
                return line;
            }
        }
        throw new AssertionError("No line " + text);
    }

    /** The lines and the title page; the metadata of a result with a dialect are the session's. */
    @Test
    void aSessionThatChangesNothingChangesNoLine() {
        ParserResult plain = FountainParserFactory.create(new TestOptions()).parse(SCRIPT);
        ParserResult inDialect = parse(SCRIPT, text -> new Quiet() {
        });
        assertEquals(print(plain), print(new Result(inDialect.content(), plain.metaData())));
    }

    private static String print(ParserResult result) {
        return JsonPrinterFactory.createStringPrinter(new TestOptions()).printToString(result);
    }

    private record Result(Content content, MetaData metaData) implements ParserResult {
    }

    @Test
    void theSessionIsAskedInTheOrderOfTheParse() {
        List<String> calls = new ArrayList<>();
        ParserExtension last = ParserExtensionBuilder.extension("test.last")
                .resultProcessor((result, editor) -> calls.add("extension")).build();
        parse(SCRIPT, text -> {
            calls.add("start " + text.length());
            return new Quiet() {
                @Override
                public Optional<TitlePlace> titlePlace(String key) {
                    calls.add("title " + key);
                    return Optional.empty();
                }

                @Override
                public void lineRead(Line line, CharacterEdit edit) {
                    calls.add("line " + line.getLineType());
                }

                @Override
                public MetaData bodyRead(Content content, List<? extends Note> notes, Numbering numbering) {
                    calls.add("body " + notes.size());
                    return super.bodyRead(content, notes, numbering);
                }

                @Override
                public void finish(Content content, Numbering numbering) {
                    calls.add("finish");
                }
            };
        }, last);
        assertEquals(List.of("start " + SCRIPT.length(), "title title", "title source", "line HEADING", "line EMPTY",
                "line ACTION", "line ACTION", "line EMPTY", "line ACTION", "line EMPTY", "line CHARACTER",
                "line DIALOGUE", "body 1", "extension", "finish"), calls);
    }

    @Test
    void theSessionCanMakeTransitionsAndCharacters() {
        ParserResult result = parse(SCRIPT, text -> new Quiet() {
            @Override
            public boolean isTransition(Line line) {
                return line.getText().endsWith("AUF.");
            }

            @Override
            public boolean isCharacter(Line line) {
                return line.getText().equals("Mister Bob");
            }
        });
        assertEquals(LineType.TRANSITION, line(result, "VORHANG AUF.").getLineType());
        assertEquals(LineType.CHARACTER, line(result, "Mister Bob").getLineType());
        assertEquals(LineType.DIALOGUE, line(result, "Hello.").getLineType());
    }

    @Test
    void theSessionPlacesTheKeysOfTheTitlePage() {
        ParserResult result = parse(SCRIPT, text -> new Quiet() {
            @Override
            public Optional<TitlePlace> titlePlace(String key) {
                return key.equals("source") ? Optional.of(new Place(LineType.TITLEPAGE_LEFT, 0))
                        : Optional.empty();
            }
        });
        assertEquals("a novel", result.content().getTitlepageLines().get(LineType.TITLEPAGE_LEFT).getFirst().getText());

        assertThrows(IllegalArgumentException.class, () -> parse(SCRIPT, text -> new Quiet() {
            @Override
            public Optional<TitlePlace> titlePlace(String key) {
                return Optional.of(new Place(LineType.ACTION, 0));
            }
        }), "only places on the title page");
    }

    @Test
    void theSessionChangesTheTextOfACharacterLineOnly() {
        ParserResult result = parse(SCRIPT, text -> new Quiet() {
            @Override
            public void lineRead(Line line, CharacterEdit edit) {
                if (line.getLineType() == LineType.CHARACTER) {
                    edit.setText("ALICE (V.O.)");
                }
            }
        });
        assertEquals(LineType.CHARACTER, line(result, "ALICE (V.O.)").getLineType());

        assertThrows(IllegalStateException.class, () -> parse(SCRIPT, text -> new Quiet() {
            @Override
            public void lineRead(Line line, CharacterEdit edit) {
                if (line.getLineType() == LineType.ACTION) {
                    edit.setText("changed");
                }
            }
        }));
    }

    @Test
    void theSessionNumbersOnlyTheLinesOfItsResult() {
        Line[] foreign = {FountainParserFactory.create(new TestOptions()).parse("INT. CAR - DAY\n").content().getFirst()};
        ParserResult result = parse(SCRIPT, text -> new Quiet() {
            @Override
            public void finish(Content content, Numbering numbering) {
                for (Line line : content) {
                    if (line.getLineType() == LineType.HEADING) {
                        numbering.setNumber(line, "7B");
                    }
                    if (line.getLineType() == LineType.CHARACTER) {
                        numbering.setTakeNumber(line, 12);
                    }
                    if (line.getLineType() == LineType.DIALOGUE) {
                        assertThrows(IllegalArgumentException.class, () -> numbering.setNumber(line, "1"));
                        assertThrows(IllegalArgumentException.class, () -> numbering.setTakeNumber(line, 1));
                    }
                }
                assertThrows(IllegalArgumentException.class, () -> numbering.setNumber(foreign[0], "1"));
            }
        });
        assertEquals(Optional.of("7B"), line(result, "INT. HOUSE - DAY").getNumber());
        assertEquals(12, line(result, "ALICE").getLineTypeNumber());
    }

    @Test
    void withoutADialectTheMetadataOfTheSessionAreEmpty() {
        MetaData empty = NoDialect.INSTANCE.start("").bodyRead(null, List.of(), null);
        assertTrue(empty.getCharacters().isEmpty());
        assertEquals(0, empty.getCharacterLines());
    }

    @Test
    void theResultHasTheMetadataOfTheSessionAndTheExtrasOfExtensions() {
        MetaData own = NoDialect.INSTANCE.start("").bodyRead(null, List.of(), null);
        List<MetaData> seen = new ArrayList<>();
        ParserExtension extension = ParserExtensionBuilder.extension("test.extra")
                .resultProcessor((result, editor) -> {
                    seen.add(result.metaData());
                    editor.putExtra("test.extra.count", 7);
                }).build();
        ParserResult result = parse(SCRIPT, text -> new Quiet() {
            @Override
            public MetaData bodyRead(Content content, List<? extends Note> notes, Numbering numbering) {
                return own;
            }
        }, extension);
        assertEquals(0, result.metaData().getCharacterLines(), "the session's, not the parser's 2");
        assertEquals(java.util.Map.of("test.extra.count", 7), result.metaData().getExtras());
        assertEquals(0, seen.getFirst().getCharacterLines(), "the extension sees the session's metadata too");
    }
}
