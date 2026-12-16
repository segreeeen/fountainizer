package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.Note;
import at.felixb.fountainizer.core.api.parser.dialect.CharacterEdit;
import at.felixb.fountainizer.core.api.parser.dialect.Dialect;
import at.felixb.fountainizer.core.api.parser.dialect.Numbering;
import at.felixb.fountainizer.core.api.parser.dialect.Session;
import at.felixb.fountainizer.core.api.parser.dialect.TitlePlace;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.NoDialect;

import java.util.List;
import java.util.Optional;

/**
 * A dialect that only numbers the lines, for printing numbers: a scene has the number written in its heading or its
 * place among the scenes, a take its place among the character lines, a paragraph of action its place among them.
 * Everything else is as without a dialect.
 */
final class NumberingDialect implements Dialect {

    static final NumberingDialect INSTANCE = new NumberingDialect();

    private NumberingDialect() {
    }

    @Override
    public Session start(String text) {
        Session none = NoDialect.INSTANCE.start(text);
        return new Session() {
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
            }

            @Override
            public MetaData bodyRead(Content content, List<? extends Note> notes, Numbering numbering) {
                int takes = 0;
                for (int i = 0; i < content.getLineCount(); i++) {
                    if (content.get(i).getLineType() == LineType.CHARACTER) {
                        numbering.setTakeNumber(content.get(i), ++takes);
                    }
                }
                return none.bodyRead(content, notes, numbering);
            }

            @Override
            public void finish(Content content, Numbering numbering) {
                int scenes = 0;
                int paragraphs = 0;
                LineType before = null;
                for (int i = 0; i < content.getLineCount(); i++) {
                    Line line = content.get(i);
                    switch (line.getLineType()) {
                        case HEADING -> {
                            scenes++;
                            numbering.setNumber(line, line.getSceneNumber().orElse(Integer.toString(scenes)));
                        }
                        case CHARACTER -> numbering.setNumber(line, Integer.toString(line.getLineTypeNumber()));
                        case ACTION -> {
                            if (before != LineType.ACTION) {
                                numbering.setNumber(line, Integer.toString(++paragraphs));
                            }
                        }
                        default -> {
                        }
                    }
                    before = line.getLineType();
                }
            }
        };
    }
}
