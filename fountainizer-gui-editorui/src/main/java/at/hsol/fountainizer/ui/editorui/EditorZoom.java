package at.hsol.fountainizer.ui.editorui;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * The size of the text in the editors, in percent (spec, 4.21): the steps to go through and where it is kept
 * ({@code editor.zoom} in the settings file).
 */
final class EditorZoom {

    static final int DEFAULT = 100;
    private static final int[] STEPS = {50, 67, 80, 90, 100, 110, 125, 150, 175, 200, 250, 300};
    private static final String KEY = "editor.zoom";
    private static final System.Logger LOG = System.getLogger(EditorZoom.class.getName());

    private EditorZoom() {
    }

    /** All steps, smallest first. */
    static List<Integer> steps() {
        return Arrays.stream(STEPS).boxed().toList();
    }

    static int smallest() {
        return STEPS[0];
    }

    static int largest() {
        return STEPS[STEPS.length - 1];
    }

    /** The next step above {@code percent}; the largest stays. */
    static int larger(int percent) {
        for (int step : STEPS) {
            if (step > percent) {
                return step;
            }
        }
        return STEPS[STEPS.length - 1];
    }

    /** The next step below {@code percent}; the smallest stays. */
    static int smaller(int percent) {
        for (int i = STEPS.length - 1; i >= 0; i--) {
            if (STEPS[i] < percent) {
                return STEPS[i];
            }
        }
        return STEPS[0];
    }

    /** {@code percent} within the smallest and the largest step. */
    static int clamp(int percent) {
        return Math.clamp(percent, STEPS[0], STEPS[STEPS.length - 1]);
    }

    /** The zoom in {@code file}; 100 % if there is none or it cannot be read. */
    static int load(Path file) {
        try {
            Properties properties = SettingsFile.read(file);
            String value = properties.getProperty(KEY);
            return value == null ? DEFAULT : clamp(Integer.parseInt(value.strip()));
        } catch (IOException | NumberFormatException e) {
            LOG.log(System.Logger.Level.WARNING, "The zoom could not be read from " + file, e);
            return DEFAULT;
        }
    }

    static void save(Path file, int percent) {
        SettingsFile.update(file, Map.of(KEY, Integer.toString(percent)));
    }
}
