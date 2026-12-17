package at.felixb.fountainizer.core.api;

import at.felixb.fountainizer.core.api.types.CharacterPageDetail;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.core.api.types.TextEmphasis;

import java.util.Map;
import java.util.Set;

/** What the printers are told about a script: how it is printed. */
public interface Options {

	/**
	 * The kinds of lines printed with their number ({@code Line#getNumber()}) beside them: {@link LineType#CHARACTER}
	 * for the takes, and others such as the scenes and the paragraphs of action. The pages have their own option,
	 * {@link #printPageNumber()}.
	 */
	Set<LineType> numbered();

	/** How the name over a dialogue is set apart in print: bold, italic, underlined, a mix of them, or not at all. */
	Set<TextEmphasis> characterStyle();

	/** Whether the pages of the script have their number below the text. */
	boolean printPageNumber();

	/** Whether the script is printed with its title page. */
	boolean printTitlePage();

	/**
	 * Whether the user wants the script printed with the page of its characters. The printers do not read it: whoever
	 * adds that page to a print reads it, as does an export format that prints such a page itself.
	 */
	boolean printCharacterPage();

	/**
	 * The characters whose names over a dialogue are marked in print, each with the colour put behind it, in the order
	 * they were chosen.
	 */
	Map<String, Rgb> highlightedCharacters();

	/**
	 * The name of the file of the script without its extension, for header and footer of the pages
	 * ({@link PageLayout.HeaderFooter.Field#FILE_NAME}, and {@link PageLayout.HeaderFooter.Field#TITLE} where the title
	 * page has no title). Null if there is none.
	 */
	String scriptName();

	/**
	 * Whether empty lines that follow one another are printed as one, for a print without the gaps a script collected
	 * while it was written. Lines that are not printed, such as comments, keep the empty lines around them apart.
	 */
	boolean singleBlankLines();

	/** Paper, margins and spacing of the printed pages. The printers need one. */
	PageLayout pageLayout();

	/**
	 * What the user wants the character page to show of each character besides name and takes, if noted. Like
	 * {@link #printCharacterPage()}, it is read by whoever prints that page, not by the printers.
	 */
	Set<CharacterPageDetail> characterPageDetails();
}
