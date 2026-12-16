/*  Copyright (C) 2015  Felix Batusic
    You should have received a copy of the GNU General Public License along
    with this program	*/

package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.*;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.parser.block.FountainizerBlock;
import at.felixb.fountainizer.parser.extension.Extensions;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * @author Felix Batusic
 */
class FountainParser implements Parser {
    private final Options options;
    /** The extensions, in the order of their ids; none can be changed, so parsing may run anywhere. */
    private final List<ParserExtension> extensions;

    FountainParser(Options options, List<ParserExtension> extensions) {
        this.options = options;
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
        ParserContent content = new ParserContent(options);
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

        Pipeline<ParserObject> pipeline = new Pipeline<>();
        ParserObject pObj = pipeline
                .add(new PreProcessing())
                .add(new CommentParser())
                .add(new Internalizer())
                .add(new TitleParser(extensions))
                .add(new BodyParser(extensions))
                .apply(new ParserObject(fountainText, content(), new ParserMetaData(options)));
        // the block at the end stays a boneyard for the passes above; its details go to the characters
        pObj.metaData().applyCharacterDetails(FountainizerBlock.split(fountainText).details());
        // last, the extensions work on the finished result
        ResultProcessing.run(extensions, pObj);
        LineCounter.count(pObj.content());
        return pObj;
    }



}
