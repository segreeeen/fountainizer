package at.felixb.fountainizer.core.api;

import at.felixb.fountainizer.core.api.types.CharacterPageDetail;
import at.felixb.fountainizer.core.api.types.LineNumbers;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.core.api.types.TextEmphasis;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public abstract class Options {
	public enum SortMode {
		BY_NAME, BY_TAKE_COUNT
	}

	private boolean printPageNumbers;
	/** The kinds of lines printed with a number beside them; {@link LineType#CHARACTER} for the takes. */
	private EnumSet<LineType> numbered = EnumSet.of(LineType.CHARACTER);
	/** How the name over a dialogue is set apart; not at all unless set. */
	private EnumSet<TextEmphasis> characterStyle = EnumSet.noneOf(TextEmphasis.class);
	private boolean printTitlePage;
	private boolean printCharacterPage;
	private SortMode sortCharacters;
	/** The one character of {@link #setCustomCharacter}, marked if {@link #setCustomCharacterScript} is on. */
	private String customCharacter;
	private boolean customCharacterScript;
	/** The characters marked in print, by name, each with its colour, in the order they were chosen. */
	private Map<String, Rgb> highlightedCharacters = new LinkedHashMap<>();
	/** Paper, margins and spacing of the printed pages; Fountainizer on US Letter unless set. */
	private PageLayout pageLayout = PageLayout.standard();
	/** The name of the script where the title page has no title, such as the name of its file; none unless set. */
	private String scriptName;
	/** What the character page prints of each character besides name and takes, if noted; all unless set. */
	private EnumSet<CharacterPageDetail> characterPageDetails = EnumSet.allOf(CharacterPageDetail.class);

	public Options() {
		this.printPageNumbers = true;
		this.sortCharacters = SortMode.BY_NAME;
		this.printCharacterPage = true;
	}

	public Options(boolean printTakeNumbers, boolean printPageNumbers, boolean printTitlePage,
                   boolean printCharacterPage, boolean customCharacterScript, SortMode sortCharacters,
                   String customCharacter) {
		setPrintTakeNumbers(printTakeNumbers);
		this.printPageNumbers = printPageNumbers;
		this.printTitlePage = printTitlePage;
		this.printCharacterPage = printCharacterPage;
		this.sortCharacters = sortCharacters;
		this.customCharacter = customCharacter;
		setCustomCharacterScript(customCharacterScript);
	}

	/** Whether the takes are numbered: whether {@link #numbered()} holds {@link LineType#CHARACTER}. */
	public boolean printTakeNumber() {
		return numbered.contains(LineType.CHARACTER);
	}

	/** Numbers the takes or not; the other kinds in {@link #numbered()} stay as they are. */
	public void setPrintTakeNumbers(boolean printTakeNumbers) {
		if (printTakeNumbers) {
			numbered.add(LineType.CHARACTER);
		} else {
			numbered.remove(LineType.CHARACTER);
		}
	}

	/**
	 * The kinds of lines printed with a number beside them: {@link LineType#CHARACTER} for the takes, and those
	 * {@link LineNumbers} counts, such as the scenes and the paragraphs of action. The pages have their own option,
	 * {@link #printPageNumber()}.
	 */
	public Set<LineType> numbered() {
		return numbered.clone();
	}

	public void setNumbered(Set<LineType> numbered) {
		this.numbered = copy(numbered, LineType.class);
	}

	/** How the name over a dialogue is set apart in print: bold, italic, underlined, or a mix of them. */
	public Set<TextEmphasis> characterStyle() {
		return characterStyle.clone();
	}

	public void setCharacterStyle(Set<TextEmphasis> characterStyle) {
		this.characterStyle = copy(characterStyle, TextEmphasis.class);
	}

	public boolean printPageNumber() {
		return printPageNumbers;
	}

	public void setPrintPageNumbers(boolean printPageNumbers) {
		this.printPageNumbers = printPageNumbers;
	}

	public SortMode sortCharacters() {
		return sortCharacters;
	}

	public void setSortCharacters(SortMode sortCharacters) {
		this.sortCharacters = sortCharacters;
	}

	public boolean printTitlePage() {
		return printTitlePage;
	}

	public void setPrintTitlePage(boolean printTitlePage) {
		this.printTitlePage = printTitlePage;
	}

	public boolean printCharacterPage() {
		return printCharacterPage;
	}

	public void setPrintCharacterPage(boolean printCharacterPage) {
		this.printCharacterPage = printCharacterPage;
	}

	/** The first of the {@link #highlightedCharacters()}, for those that know only one; null if none is marked. */
	public String getCustomCharacter() {
		return highlightedCharacters.isEmpty() ? null : highlightedCharacters.keySet().iterator().next();
	}

	/**
	 * Marks {@code customCharacter} alone, in {@link Rgb#LIGHT_RED}, while {@link #setCustomCharacterScript} is on.
	 * Replaces the {@link #highlightedCharacters()}.
	 */
	public void setCustomCharacter(String customCharacter) {
		this.customCharacter = customCharacter;
		markCustomCharacter();
	}

	/**
	 * The characters whose names over a dialogue are marked in print, each with the colour put behind it, in the order
	 * they were chosen.
	 */
	public Map<String, Rgb> highlightedCharacters() {
		return Collections.unmodifiableMap(highlightedCharacters);
	}

	public void setHighlightedCharacters(Map<String, Rgb> characters) {
		this.highlightedCharacters = new LinkedHashMap<>(characters);
	}

	/** Whether a character is marked. */
	public boolean customCharacterScript() {
		return !highlightedCharacters.isEmpty();
	}

	/** Marks the character of {@link #setCustomCharacter} or none. Replaces the {@link #highlightedCharacters()}. */
	public void setCustomCharacterScript(boolean customCharacterScript) {
		this.customCharacterScript = customCharacterScript;
		markCustomCharacter();
	}

	private void markCustomCharacter() {
		highlightedCharacters = new LinkedHashMap<>();
		if (customCharacterScript && customCharacter != null && !customCharacter.isBlank()) {
			highlightedCharacters.put(customCharacter.strip(), Rgb.LIGHT_RED);
		}
	}

	/**
	 * The name of the file of the script without its extension, for header and footer of the pages
	 * ({@link PageLayout.HeaderFooter.Field#FILE_NAME}, and {@link PageLayout.HeaderFooter.Field#TITLE} where the title
	 * page has no title). Null if there is none.
	 */
	public String scriptName() {
		return scriptName;
	}

	public void setScriptName(String scriptName) {
		this.scriptName = scriptName;
	}

	public PageLayout pageLayout() {
		return pageLayout;
	}

	public void setPageLayout(PageLayout pageLayout) {
		this.pageLayout = Objects.requireNonNull(pageLayout);
	}

	/** What the character page prints of each character besides name and takes, if noted. */
	public Set<CharacterPageDetail> characterPageDetails() {
		return characterPageDetails.clone(); // in the order of the enum
	}

	public void setCharacterPageDetails(Set<CharacterPageDetail> details) {
		this.characterPageDetails = copy(details, CharacterPageDetail.class);
	}

	/** A copy of {@code values} that the caller cannot change; {@code EnumSet.copyOf} fails on an empty set. */
	private static <E extends Enum<E>> EnumSet<E> copy(Set<E> values, Class<E> type) {
		EnumSet<E> copy = EnumSet.noneOf(type);
		copy.addAll(values);
		return copy;
	}

}
