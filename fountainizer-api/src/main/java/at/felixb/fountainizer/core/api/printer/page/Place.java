package at.felixb.fountainizer.core.api.printer.page;

/** Where added pages go in a print. */
public enum Place {
    /** After the title page and before the script; at the start if no title page is printed. */
    AFTER_TITLE_PAGE,
    /** After the last page of the script. */
    AFTER_SCRIPT
}
