package at.felixb.fountainizer.ui.editorui.update;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A version number such as {@code 1.0.1} or {@code 1.0.1-SNAPSHOT}, compared part by part as numbers: 1.10.0 comes
 * after 1.9.0, and 1.0 is the same as 1.0.0. A snapshot comes before the release of the same number, as it is the
 * work that leads to it.
 *
 * @param text     the version as written
 * @param numbers  its numbers, without trailing zeros
 * @param snapshot whether it ends in {@code -SNAPSHOT}
 */
public record Version(String text, List<Integer> numbers, boolean snapshot) implements Comparable<Version> {

    private static final String SNAPSHOT = "-SNAPSHOT";

    /** The version {@code text}; none if it is not a version of numbers, as {@code 1.0.1} or {@code 1.0.1-SNAPSHOT}. */
    public static Optional<Version> of(String text) {
        if (text == null) {
            return Optional.empty();
        }
        String version = text.strip();
        boolean snapshot = version.endsWith(SNAPSHOT);
        String numbers = snapshot ? version.substring(0, version.length() - SNAPSHOT.length()) : version;
        if (!numbers.matches("\\d+(\\.\\d+)*")) {
            return Optional.empty();
        }
        List<Integer> parts = new ArrayList<>();
        for (String part : numbers.split("\\.")) {
            try {
                parts.add(Integer.parseInt(part));
            } catch (NumberFormatException e) {
                return Optional.empty(); // too many digits
            }
        }
        while (parts.size() > 1 && parts.getLast() == 0) {
            parts.removeLast();
        }
        return Optional.of(new Version(version, List.copyOf(parts), snapshot));
    }

    @Override
    public int compareTo(Version other) {
        for (int i = 0; i < Math.max(numbers.size(), other.numbers.size()); i++) {
            int difference = Integer.compare(part(i), other.part(i));
            if (difference != 0) {
                return difference;
            }
        }
        return Boolean.compare(other.snapshot, snapshot);
    }

    /** Whether this version comes after {@code other}. */
    public boolean isNewerThan(Version other) {
        return compareTo(other) > 0;
    }

    private int part(int index) {
        return index < numbers.size() ? numbers.get(index) : 0;
    }

    @Override
    public String toString() {
        return text;
    }
}
