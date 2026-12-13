package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;

import java.util.Map;

/** The permissions a plugin can ask for, each with a sentence that explains it. */
final class Permissions {

    /** Lets a plugin show web pages. */
    static final String WEB = "web";
    /** Lets a plugin reach the net. */
    static final String NETWORK = "network";

    private static final Map<String, MessageKey> KNOWN = Map.of(
            "native", MessageKey.PERMISSION_NATIVE,
            "javafx", MessageKey.PERMISSION_JAVAFX,
            "web", MessageKey.PERMISSION_WEB,
            "network", MessageKey.PERMISSION_NETWORK,
            "microphone", MessageKey.PERMISSION_MICROPHONE,
            "files", MessageKey.PERMISSION_FILES,
            "edit", MessageKey.PERMISSION_EDIT);

    private Permissions() {
    }

    /** What {@code permission} means; for one this editor does not know, that it does not know it. */
    static String explanation(String permission) {
        MessageKey key = KNOWN.get(permission);
        return Messages.get(key != null ? key : MessageKey.PERMISSION_UNKNOWN);
    }
}
