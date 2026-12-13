package at.felixb.fountainizer.core.api.parser.extension;

/**
 * An extension failed while parsing: one of its rules threw, or gave a marker longer than the line. It tells which
 * extension, so that one can be switched off and the script parsed without it.
 */
public class ParserExtensionException extends RuntimeException {

    private final String extensionId;

    public ParserExtensionException(String extensionId, String message, Throwable cause) {
        super("The parser extension " + extensionId + " failed: " + message, cause);
        this.extensionId = extensionId;
    }

    /** The id of the extension that failed. */
    public String extensionId() {
        return extensionId;
    }
}
