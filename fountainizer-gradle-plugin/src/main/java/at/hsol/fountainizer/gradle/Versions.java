package at.hsol.fountainizer.gradle;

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
