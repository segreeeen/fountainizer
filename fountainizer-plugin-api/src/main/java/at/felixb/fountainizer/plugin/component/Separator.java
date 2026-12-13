package at.felixb.fountainizer.plugin.component;

/**
 * A thin line between components: across a {@link Column}, upright in a {@link Row}.
 */
public final class Separator implements Component {

    private static final Separator LINE = new Separator();

    private Separator() {
    }

    /** A thin line, across a column and upright in a row. */
    public static Separator of() {
        return LINE;
    }
}
