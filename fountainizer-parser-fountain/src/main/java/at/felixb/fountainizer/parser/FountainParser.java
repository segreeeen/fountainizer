/*  Copyright (C) 2015  Felix Batusic
    You should have received a copy of the GNU General Public License along
    with this program	*/

package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.*;
import at.felixb.fountainizer.core.api.parser.dialect.Dialect;
import at.felixb.fountainizer.core.api.parser.dialect.Session;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.parser.extension.Extensions;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * @author Felix Batusic
 */
class FountainParser implements Parser {
    /** The dialect of every script this parser reads; {@link NoDialect} for Fountain as it is. */
    private final Dialect dialect;
    /** The extensions, in the order of their ids; none can be changed, so parsing may run anywhere. */
    private final List<ParserExtension> extensions;

    /** A parser with {@code dialect}, or without one if it is null. */
    FountainParser(Dialect dialect, List<ParserExtension> extensions) {
        this.dialect = dialect == null ? NoDialect.INSTANCE : dialect;
        this.extensions = sorted(extensions);
    }

    /**
     * {@code extensions} in the order of their ids, each checked.
     *
     * @throws IllegalArgumentException if two have the same id, or one breaks a rule of {@link Extensions#check}
     */
    private static List<ParserExtension> sorted(List<ParserExtension> extensions) {
        extensions.forEach(Extensions::check);
        List<ParserExtension> sorted = extensions.stream()
                .sorted(Comparator.comparing(ParserExtension::id))
                .toList();
        for (int i = 1; i < sorted.size(); i++) {
            if (sorted.get(i).id().equals(sorted.get(i - 1).id())) {
                throw new IllegalArgumentException("Two parser extensions have the id " + sorted.get(i).id());
            }
        }
        return sorted;
    }

    /** Content whose lines get the markup of the extensions, in the order of their ids. */
    private ParserContent content() {
        ParserContent content = new ParserContent();
        content.setInlineMarkups(extensions.stream().flatMap(extension -> extension.inlineMarkups().stream())
                .toList());
        return content;
    }

    /** The extensions, in the order they run. */
    List<ParserExtension> extensions() {
        return extensions;
    }

    @Override
    public ParserResult parse(String fountainText) {
        Objects.requireNonNull(fountainText);

        Session session = dialect.start(fountainText);
        Pipeline<ParserObject> pipeline = new Pipeline<>();
        ParserObject pObj = pipeline
                .add(new PreProcessing())
                .add(new CommentParser())
                .add(new Internalizer())
                .add(new TitleParser(extensions, session))
                .add(new BodyParser(extensions, session))
                .apply(new ParserObject(fountainText, content(), new ParserMetaData()));
        LineNumbering numbering = new LineNumbering(pObj.content());
        MetaData metaData = session.bodyRead(pObj.content(), pObj.metaData().getNotes(), numbering);
        // the result has the metadata of the dialect and what extensions put into it
        ParserResult result = new Result(pObj.content(), new DialectMetaData(metaData, pObj.metaData()));
        // the extensions work on the finished result
        ResultProcessing.run(extensions, pObj, result);
        session.finish(pObj.content(), numbering);
        return result;
    }




    /** The content of the parser with the metadata of the dialect. */
    private record Result(Content content, MetaData metaData) implements ParserResult {
    }
}
