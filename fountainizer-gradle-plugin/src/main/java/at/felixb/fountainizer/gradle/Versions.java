package at.felixb.fountainizer.gradle;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

/** The versions this Gradle plugin was built with: of the plugin API and the editor, and the API version to state. */
final class Versions {

    private static final Properties VERSIONS = load();

    private Versions() {
    }

    /** The version of the plugin API, {@code fountainizer-api} and the editor, such as {@code 1.0.0}. */
    static String artifacts() {
        return VERSIONS.getProperty("version");
    }

    /** The version of the plugin API a plugin states in its properties, such as {@code 1.0}. */
    static String api() {
        return VERSIONS.getProperty("api");
    }

    /** The version of JavaFX the editor brings, such as {@code 27.0.1.1}. */
    static String javafx() {
        return VERSIONS.getProperty("javafx");
    }

    /** The classifier of the JavaFX libraries for this computer, such as {@code linux} or {@code mac-aarch64}. */
    static String javafxPlatform() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        String arch = System.getProperty("os.arch", "").toLowerCase(java.util.Locale.ROOT);
        boolean arm = arch.equals("aarch64") || arch.equals("arm64");
        if (os.contains("win")) {
            return "win";
        }
        if (os.contains("mac")) {
            return arm ? "mac-aarch64" : "mac";
        }
        return arm ? "linux-aarch64" : "linux";
    }

    private static Properties load() {
        Properties properties = new Properties();
        try (InputStream in = Versions.class.getResourceAsStream("versions.properties")) {
            if (in == null) {
                throw new IllegalStateException("The Gradle plugin was built without versions.properties");
            }
            properties.load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return properties;
    }
}
