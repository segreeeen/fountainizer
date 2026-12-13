package at.felixb.fountainizer.plugin.script;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.CharacterPageDetail;

import java.util.Optional;
import java.util.Set;

/**
 * What the print of a script contains and which plugins it uses, as the script keeps them in the block at its end.
 * Preview and export follow these options.
 *
 * @param titlePage        whether the title page is printed
 * @param characterPage    whether the page with the characters is printed
 * @param sort             the order of the characters on that page
 * @param takeNumbers      whether take numbers are printed next to the character lines
 * @param pageNumbers      whether page numbers are printed
 * @param highlight        the character whose lines are printed in red, if any
 * @param characterDetails what the page with the characters prints of each character besides name and takes
 * @param plugins          the ids of the plugins whose parser extensions the script uses
 */
public record ScriptOptions(boolean titlePage, boolean characterPage, Options.SortMode sort, boolean takeNumbers,
                            boolean pageNumbers, Optional<String> highlight,
                            Set<CharacterPageDetail> characterDetails, Set<String> plugins) {

    /** Copies the sets, so the options do not change afterwards. */
    public ScriptOptions {
        characterDetails = Set.copyOf(characterDetails);
        plugins = Set.copyOf(plugins);
    }
}
