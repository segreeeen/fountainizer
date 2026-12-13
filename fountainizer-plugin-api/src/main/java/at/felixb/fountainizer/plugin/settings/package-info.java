/**
 * The plugin's own settings and secrets.
 * <p>
 * A setting is a {@link at.felixb.fountainizer.plugin.Variable}: the editor saves what is set and gives it back the next
 * time. A form in a settings tab can show it directly. Passwords and keys go into the
 * {@link at.felixb.fountainizer.plugin.settings.Secrets}, which the editor keeps apart from the other settings.
 *
 * <pre>{@code
 * Variable<Boolean> upload = context.settings().booleanSetting("upload", false);
 * context.ui().addSettingsTab("Sounds", Form.builder()
 *         .addCheckbox("Upload sounds to the cloud", upload)
 *         .add("Access key", SecretField.of("access-key"))
 *         .build());
 * }</pre>
 */
package at.felixb.fountainizer.plugin.settings;
