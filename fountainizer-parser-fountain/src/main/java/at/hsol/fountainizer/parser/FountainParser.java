/*  Copyright (C) 2015  Felix Batusic
    You should have received a copy of the GNU General Public License along
    with this program	*/

package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.types.CharacterDetailsBlock;
import at.hsol.fountainizer.core.api.parser.*;

import java.util.Objects;

/**
 * @author Felix Batusic
 */
class FountainParser implements Parser {
    private final Options options;


    FountainParser(Options options) {
        this.options = options;
    }

    @Override
    public ParserResult parse(String fountainText) {
        Objects.requireNonNull(fountainText);

        Pipeline<ParserObject> pipeline = new Pipeline<>();
        ParserObject pObj = pipeline
                .add(new PreProcessing())
                .add(new CommentParser())
                .add(new Internalizer())
                .add(new TitleParser())
                .add(new BodyParser())
                .apply(new ParserObject(fountainText, new ParserContent(options), new ParserMetaData(options)));
        // the block at the end stays a boneyard for the passes above; its details go to the characters (spec, 6.11)
        pObj.metaData().applyCharacterDetails(CharacterDetailsBlock.split(fountainText).details());
        return pObj;
    }



}
