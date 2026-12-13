package at.felixb.fountainizer.core.api.parser;

/**
 * A note in the script ({@code [[ … ]]}): for the writer, not printed. Where it is in the text the parser was given:
 * lines count from 0 like {@link Line#getLineNr()}, columns count characters from 0. It starts at the {@code [[}
 * and ends after the {@code ]]}.
 */
public interface Note {

    /** What is written between {@code [[} and {@code ]]}, as written; lines separated by "\n". */
    String getText();

    /** The line of the {@code [[}. */
    int getLine();

    /** The column of the {@code [[} in its line. */
    int getColumn();

    /** The line of the {@code ]]}; the same as {@link #getLine()} for a note in one line. */
    int getEndLine();

    /** The column after the {@code ]]} in its line. */
    int getEndColumn();
}
