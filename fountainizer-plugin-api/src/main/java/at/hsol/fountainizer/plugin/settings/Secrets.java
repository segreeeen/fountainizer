package at.hsol.fountainizer.plugin.settings;

import java.util.Optional;

/**
 * The plugin's secrets, such as API keys and logins (spec 8.8). They are kept apart from the settings, in a file in
 * the plugin's data folder that only the user can read; no key ring of the system is used. Every change is written
 * at once. Can be used from any thread.
 */
public interface Secrets {

    /** The secret kept under {@code key}; empty if there is none. */
    Optional<String> get(String key);

    /** Keeps {@code value} under {@code key}, in place of what was kept there. */
    void set(String key, String value);

    /** Forgets the secret kept under {@code key}, if there is one. */
    void remove(String key);
}
