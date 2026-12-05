package at.hsol.fountainizer.parser;

import java.util.regex.Pattern;

/**
 * @author Felix Batusic
 */
final class ParserConstants {
	// Precompiled: String.matches/replaceAll would compile the regex again on every call.

	/**
	 * Matches headings
	 */
	static final Pattern L_HEADING = Pattern.compile("INT[\\.?](.*?)|EXT[\\.?](.*?)|EST[\\.?](.*?)|INT[\\.?]/EXT[\\.?](.*?)|I[\\.?]/E[\\.?](.*?)|\\.(.*?)");

	/**
	 * Matches int heading
	 */
	static final Pattern L_HEADING_INT = Pattern.compile("INT[\\.?](.*?)");

	/**
	 * Matches ext heading
	 */
	static final Pattern L_HEADING_EXT = Pattern.compile("EXT[\\.?](.*?)");

	/**
	 * Matches est heading
	 */
	static final Pattern L_HEADING_EST = Pattern.compile("EST[\\.?](.*?)");

	/**
	 * Matches int/ext heading
	 */
	static final Pattern L_HEADING_INT_EXT = Pattern.compile("INT[\\.?]/EXT[\\.?](.*?)|INT/EXT(.*?)|I[\\.?]/E[\\.?](.*?)|I/E(.*?)");

	/**
	 * Matches . (heading start)
	 */
	static final Pattern L_HEADING_CUSTOM = Pattern.compile("\\.(.*?)");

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
	 * Matches >text
	 */
	static final Pattern L_TRANSITION_2 = Pattern.compile(">(.*?)");

	/**
	 * Matches ~
	 */
	static final Pattern L_LYRICS = Pattern.compile("~(.*?)");

	/**
	 * Matches < text >
	 */
	static final Pattern L_CENTERED = Pattern.compile("\\>(.*?)\\<");

	/**
	 * Matches ===
	 */
	static final Pattern L_PAGEBREAK = Pattern.compile("={3,}+");

	/**
	 * Matches TitlePageLines linestarts for the centered text
	 */
	static final Pattern TP_CENTERED = Pattern.compile("^(\\s+)?[cC]redit:(.*?)|^(\\s+)?[Aa]uthor:(.*?)|^(\\s+)?[Ss]ource:(.*?)");

	/**
	 * Matches TitlePageLines linestarts for the down-left text
	 */
	static final Pattern TP_LEFT = Pattern.compile("^(\\s+)?[Cc]ontact:(.*?)|^(\\s+)?[Nn]otes:(.*?)|^(\\s+)?[Cc]opyright:(.*?)|^(\\s+)?[Dd]raft [Dd]ate:(.*?)");

	static final Pattern TP_TITLE = Pattern.compile("^(\\s+)?[Tt]itle:(.*?)");

}
