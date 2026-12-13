package at.felixb.fountainizer.ui.editorui.plugin;

/** Compares versions such as "1.10.2" with "1.9": number by number, so 1.10 comes after 1.9. */
final class Versions {

    private Versions() {
    }

    /** Less than zero if {@code a} is older than {@code b}, zero if they are the same, else greater than zero. */
    static int compare(String a, String b) {
        String[] partsA = a.strip().split("[.\\-+]");
        String[] partsB = b.strip().split("[.\\-+]");
        for (int i = 0; i < Math.max(partsA.length, partsB.length); i++) {
            String partA = i < partsA.length ? partsA[i] : "0";
            String partB = i < partsB.length ? partsB[i] : "0";
            int compared = isNumber(partA) && isNumber(partB)
                    ? Long.compare(Long.parseLong(partA), Long.parseLong(partB))
                    : partA.compareTo(partB);
            if (compared != 0) {
                return compared;
            }
        }
        return 0;
    }

    private static boolean isNumber(String part) {
        return !part.isEmpty() && part.length() < 18 && part.chars().allMatch(Character::isDigit);
    }
}
