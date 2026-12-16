package at.felixb.fountainizer.core.api.types;

/** A colour of the screen, each part from 0 to 255. */
public interface Rgb {

    /** The red part, from 0 to 255. */
    int red();

    /** The green part, from 0 to 255. */
    int green();

    /** The blue part, from 0 to 255. */
    int blue();
}
