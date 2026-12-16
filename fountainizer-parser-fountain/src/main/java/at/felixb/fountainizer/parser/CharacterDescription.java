package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.types.CharacterDetails;

import java.util.HashSet;

class CharacterDescription implements CharacterInfo {

	private final HashSet<String> abbreviations = new HashSet<>();
	private int takes = 0;
	private String name;
	/** The name as first written in the script ("McCLANE"), without extension; {@link #name} is normalized. */
	private String displayName;
	private Integer firstTake = null;
	private Integer lastTake = null;
	/** From the script's block of characters, or null. */
	private CharacterDetails details;

	CharacterDescription(String name, String displayName) {
		this.name = name;
		this.displayName = displayName;
	}

	@Override
	public String getDisplayName() {
		return displayName;
	}

	@Override
	public int getTakes() {
		return takes;
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public Integer getFirstTake() {
		return firstTake;
	}

	@Override
	public Integer getLastTake() {
		return lastTake;
	}

	@Override
	public String getGenderText() {
		return details == null ? "" : details.gender();
	}

	@Override
	public String getTraits() {
		return details == null ? "" : details.traits();
	}

	@Override
	public String getBackground() {
		return details == null ? "" : details.background();
	}

	/** What the script's block of characters notes about this one. */
	void setDetails(CharacterDetails details) {
		this.details = details;
	}

	void incTakes() {
		takes++;
	}

	void setLastTake(Integer lastTake) {
		this.lastTake = lastTake;
	}

	void setFirstTake(Integer firstTake) {
		this.firstTake = firstTake;
	}

	public HashSet<String> getAbbreviations() {
		return this.abbreviations;
	}
}

