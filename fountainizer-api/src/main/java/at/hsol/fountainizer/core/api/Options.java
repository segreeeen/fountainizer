package at.hsol.fountainizer.core.api;

import at.hsol.fountainizer.core.api.types.CharacterPageDetail;
import at.hsol.fountainizer.core.api.types.PageLayout;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public abstract class Options {
	public enum SortMode {
		BY_NAME, BY_TAKE_COUNT
	}

	private boolean printTakeNumbers;
	private boolean printPageNumbers;
	private boolean printTitlePage;
	private boolean printCharacterPage;
	private boolean customCharacterScript;
	private SortMode sortCharacters;
	private String customCharacter;
	/** Paper, margins and spacing of the printed pages; Fountainizer on US Letter unless set. */
	private PageLayout pageLayout = PageLayout.standard();
	/** What the character page prints of each character besides name and takes, if noted; all unless set. */
	private Set<CharacterPageDetail> characterPageDetails = EnumSet.allOf(CharacterPageDetail.class);

	public Options() {
		this.printPageNumbers = true;
		this.printTakeNumbers = true;
		this.sortCharacters = SortMode.BY_NAME;
		this.printCharacterPage = true;
		this.customCharacter = null;
		this.customCharacterScript = false;
	}

	public Options(boolean printTakeNumbers, boolean printPageNumbers, boolean printTitlePage,
                   boolean printCharacterPage, boolean customCharacterScript, SortMode sortCharacters,
                   String customCharacter) {
		this.printTakeNumbers = printTakeNumbers;
		this.printPageNumbers = printPageNumbers;
		this.printTitlePage = printTitlePage;
		this.printCharacterPage = printCharacterPage;
		this.customCharacterScript = customCharacterScript;
		this.sortCharacters = sortCharacters;
		this.customCharacter = customCharacter;
	}

	public boolean printTakeNumber() {
		return printTakeNumbers;
	}

	public void setPrintTakeNumbers(boolean printTakeNumbers) {
		this.printTakeNumbers = printTakeNumbers;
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

	public String getCustomCharacter() {
		return customCharacter;
	}

	public void setCustomCharacter(String customCharacter) {
		this.customCharacter = customCharacter;
	}

	public boolean customCharacterScript() {
		return customCharacterScript;
	}

	public void setCustomCharacterScript(boolean customCharacterScript) {
		this.customCharacterScript = customCharacterScript;
	}

	public PageLayout pageLayout() {
		return pageLayout;
	}

	public void setPageLayout(PageLayout pageLayout) {
		this.pageLayout = Objects.requireNonNull(pageLayout);
	}

	/** What the character page prints of each character besides name and takes, if noted (spec, 6.9). */
	public Set<CharacterPageDetail> characterPageDetails() {
		return EnumSet.copyOf(characterPageDetails); // in the order of the enum
	}

	public void setCharacterPageDetails(Set<CharacterPageDetail> details) {
		this.characterPageDetails = details.isEmpty() ? EnumSet.noneOf(CharacterPageDetail.class)
				: EnumSet.copyOf(details);
	}

}
