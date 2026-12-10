package at.hsol.fountainizer.plugin.component;

/**
 * A thin line between components (spec 7.8): across a {@link Column}, upright in a {@link Row}.
 */
public final class Separator implements Component {

    private static final Separator LINE = new Separator();

    private Separator() {
    }

    public static Separator of() {
        return LINE;
    }
}
