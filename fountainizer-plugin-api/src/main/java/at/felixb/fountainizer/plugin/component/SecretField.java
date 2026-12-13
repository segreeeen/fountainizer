package at.felixb.fountainizer.plugin.component;

import java.util.Objects;

/**
 * A field for a secret, such as an API key or a password: what is typed is not shown, and it is kept
 * in the plugin's secrets ({@code PluginContext.secrets()}) under {@code key}, not in its settings. The field shows
 * whether a secret is kept, not the secret itself.
 */
public final class SecretField implements Component {

    private final String key;

    private SecretField(String key) {
        this.key = key;
    }

    /** @param key the name of the secret in {@code secrets()} */
    public static SecretField of(String key) {
        return new SecretField(Objects.requireNonNull(key));
    }

    /** The name of the secret in {@code secrets()}. */
    public String key() {
        return key;
    }
}
