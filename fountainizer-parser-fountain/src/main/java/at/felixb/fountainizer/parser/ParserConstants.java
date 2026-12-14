package at.felixb.fountainizer.parser;

import java.util.regex.Pattern;

/**
 * @author Felix Batusic
 */
final class ParserConstants {
	// Precompiled: String.matches/replaceAll would compile the regex again on every call.

	/**
	 * Scene heading prefixes are followed by a dot or a space and are case-insensitive
	 * (https://fountain.io/syntax#scene-headings).
	 */
	private static final int HEADING_FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

	/**
	 * Matches int heading
	 */
	static final Pattern L_HEADING_INT = Pattern.compile("INT[. ].*", HEADING_FLAGS);

	/**
	 * Matches ext heading
	 */
	static final Pattern L_HEADING_EXT = Pattern.compile("EXT[. ].*", HEADING_FLAGS);

	/**
	 * Matches est heading
	 */
	static final Pattern L_HEADING_EST = Pattern.compile("EST[. ].*", HEADING_FLAGS);

	/**
	 * Matches int/ext heading: INT./EXT, INT/EXT, I/E (and I./E.)
	 */
	static final Pattern L_HEADING_INT_EXT = Pattern.compile("(?:INT\\.?/EXT|I\\.?/E)[. ].*", HEADING_FLAGS);

	/**
	 * Matches a forced heading: a single period followed by a letter or digit (".FLASHBACK", not "...")
	 */
	static final Pattern L_HEADING_CUSTOM = Pattern.compile("\\.[\\p{L}\\p{N}].*");

	/**
	 * Matches headings
	 */
	static final Pattern L_HEADING = Pattern.compile(L_HEADING_INT_EXT.pattern() + "|" + L_HEADING_INT.pattern()
			+ "|" + L_HEADING_EXT.pattern() + "|" + L_HEADING_EST.pattern() + "|" + L_HEADING_CUSTOM.pattern(),
			HEADING_FLAGS);

	/**
	 * Matches "text ^"
	 */
	static final Pattern L_DUAL_DIALOGUE = Pattern.compile("(.*?)\\s+\\^");

	/**
	 * Matches "@text"
	 */
	static final Pattern L_CHARACTER = Pattern.compile("@(.*?)");

	/**
	 * Matches (text)
	 */
	static final Pattern L_PARENTHETICAL = Pattern.compile("\\((.*?)\\)");

	/**
	 * Matches "text TO:"
	 */
	static final Pattern L_TRANSITION_1 = Pattern.compile("(.*?)TO:");

	/**
	 * Matches German transitions in capitals, "SCHNITT AUF:", "ÜBERBLENDE ZU:"
	 */
	static final Pattern L_TRANSITION_DE = Pattern.compile("[^\\p{Ll}]*\\s(ZU|AUF):");

	/**
	 * Matches >text
	 */
	static final Pattern L_TRANSITION_2 = Pattern.compile(">(.*?)");

	/**
	 * Matches ~
	 */
	static final Pattern L_LYRICS = Pattern.compile("~(.*?)");

	/**
	 * The number at the end of a scene heading: {@code #12A#}, {@code #I-1-A#}, {@code #110.#}; letters, digits, dash
	 * and period between two #, spaces before it.
	 */
	static final Pattern L_SCENE_NUMBER = Pattern.compile("\\s*#([\\p{L}\\p{N}.\\-]+)#\\s*$");

	/**
	 * Matches < text >
	 */
	static final Pattern L_CENTERED = Pattern.compile("\\>(.*?)\\<");

	/**
	 * Matches ===
	 */
	static final Pattern L_PAGEBREAK = Pattern.compile("={3,}+");


}
