package at.felixb.fountainizer.plugin.export;

import at.felixb.fountainizer.plugin.Registration;

/** The formats a plugin adds to the export dialog. All methods may be called on any thread. */
public interface Exports {

    /**
     * Offers {@code format} in the export dialog, until the registration is closed or the plugin stops. If writing it
     * fails, the other formats of the export are written all the same, and the user is told.
     *
     * @throws IllegalArgumentException if the plugin has a format with the same id already
     */
    Registration register(ExportFormat format);
}
