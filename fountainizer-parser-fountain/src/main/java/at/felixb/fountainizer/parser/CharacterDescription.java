package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.types.CharacterDetails;
import at.felixb.fountainizer.parser.block.CharacterNotes;

import java.util.HashSet;

class CharacterDescription implements CharacterInfo {

	public final static int G_FEMALE = 1;
	public final static int G_MALE = 2;
	public final static int G_UNKNOWN = 3;

	private final HashSet<String> abbreviations = new HashSet<>();
	private int takes = 0;
	private String name;
	/** The name as first written in the script ("McCLANE"), without extension; {@link #name} is normalized. */
	private String displayName;
	private int age = G_UNKNOWN;
	private int gender = G_UNKNOWN;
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
	public int getGender() {
		return gender;
	}

	@Override
	public boolean isEmpty() {
		return abbreviations.isEmpty();
	}

	@Override
	public int getAge() {
		return age;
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

	/** What the script's block of characters notes about this one; the gender follows from it. */
	void setDetails(CharacterDetails details) {
		this.details = details;
		String noted = details.gender().toLowerCase(java.util.Locale.ROOT);
		this.gender = noted.equals(CharacterNotes.MALE) ? G_MALE
				: noted.equals(CharacterNotes.FEMALE) ? G_FEMALE : G_UNKNOWN;
	}

	void setGender(int gender) {
		this.gender = gender;
	}

	void setAge(int age) {
		this.age = age;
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

