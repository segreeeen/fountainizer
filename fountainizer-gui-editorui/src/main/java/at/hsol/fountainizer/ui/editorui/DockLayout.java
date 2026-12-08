package at.hsol.fountainizer.ui.editorui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

/**
 * Where the panes of a window are (spec, 4.18): the editor is in the middle, the panes around it, docked at a side
 * or floating in a window of their own. Top and bottom go over the whole width; left, editor and right lie between
 * them. Several panes at one side are stacked: one below the other at the left and right, side by side at the top
 * and bottom.
 * <p>
 * Each window has its own; a new window has the {@link #defaults()}: the preview right of the editor.
 *
 * @param panes where each pane is, by its id
 * @param sizes how much of the window each side takes, 0 to 1: of the width for left and right, of the height for
 *              top and bottom
 */
record DockLayout(Map<String, Placement> panes, Map<Side, Double> sizes) {

    /** The preview (spec, 4.2). */
    static final String PREVIEW = "preview";
    /** The panes there are, in the order they are listed. */
    static final List<String> PANES = List.of(PREVIEW);

    private static final double MIN_SIZE = 0.1;
    private static final double MAX_SIZE = 0.9;
    private static final double DEFAULT_SIDE_SIZE = 0.5;
    private static final double DEFAULT_TOP_BOTTOM_SIZE = 0.3;

    enum Side {
        LEFT, RIGHT, TOP, BOTTOM;

        /** Whether it goes over the whole width of the window. */
        boolean horizontal() {
            return this == TOP || this == BOTTOM;
        }

        String messageKey() {
            return "dock.side." + name().toLowerCase(Locale.ROOT);
        }

        /** The side nearest to a point given in parts (0 to 1) of the width and the height. */
        static Side nearest(double partX, double partY) {
            Map<Side, Double> distance = Map.of(LEFT, partX, RIGHT, 1 - partX, TOP, partY, BOTTOM, 1 - partY);
            return distance.entrySet().stream().min(Map.Entry.comparingByValue()).orElseThrow().getKey();
        }
    }

    /**
     * Where a pane is on the screen, in px; for a floating pane.
     */
    record Bounds(double x, double y, double width, double height) {

        String format() {
            return x + "," + y + "," + width + "," + height;
        }

        static Optional<Bounds> parse(String value) {
            if (value == null) {
                return Optional.empty();
            }
            String[] parts = value.split(",");
            if (parts.length != 4) {
                return Optional.empty();
            }
            try {
                Bounds bounds = new Bounds(Double.parseDouble(parts[0].strip()), Double.parseDouble(parts[1].strip()),
                        Double.parseDouble(parts[2].strip()), Double.parseDouble(parts[3].strip()));
                return bounds.width() > 0 && bounds.height() > 0 ? Optional.of(bounds) : Optional.empty();
            } catch (NumberFormatException e) {
                return Optional.empty();
            }
        }
    }

    /**
     * Where one pane is.
     *
     * @param side     the side it is docked at; while it floats, the side it goes back to
     * @param order    its place among the panes of its side, from the left or the top
     * @param floating in a window of its own
     * @param shown    false while it is hidden
     * @param bounds   where its window was when it last floated; null before
     */
    record Placement(Side side, int order, boolean floating, boolean shown, Bounds bounds) {
    }

    DockLayout {
        Map<String, Placement> allPanes = new LinkedHashMap<>(panes);
        for (String pane : PANES) {
            allPanes.putIfAbsent(pane, defaultPlacement(pane));
        }
        panes = Map.copyOf(allPanes);
        Map<Side, Double> allSizes = new EnumMap<>(Side.class);
        for (Side side : Side.values()) {
            Double size = sizes.get(side);
            allSizes.put(side, size == null || size.isNaN() ? defaultSize(side) : Math.clamp(size, MIN_SIZE, MAX_SIZE));
        }
        sizes = Map.copyOf(allSizes);
    }

    /** The preview right of the editor, half the window wide. */
    static DockLayout defaults() {
        return new DockLayout(Map.of(), Map.of());
    }

    /** Where {@code pane} is; a pane the layout does not know yet is where it is by default. */
    Placement placement(String pane) {
        return panes.getOrDefault(pane, defaultPlacement(pane));
    }

    private static Placement defaultPlacement(String pane) {
        return new Placement(Side.RIGHT, PANES.indexOf(pane), false, true, null);
    }

    double size(Side side) {
        return sizes.get(side);
    }

    /** The panes docked and shown at {@code side}, from the left or the top. */
    List<String> docked(Side side) {
        return PANES.stream()
                .filter(pane -> {
                    Placement placement = placement(pane);
                    return placement.shown() && !placement.floating() && placement.side() == side;
                })
                .sorted(Comparator.comparingInt((String pane) -> placement(pane).order()))
                .toList();
    }

    /** The panes shown in a window of their own. */
    List<String> floating() {
        return PANES.stream().filter(pane -> placement(pane).shown() && placement(pane).floating()).toList();
    }

    /** With {@code pane} docked and shown at {@code side}, at {@code index} among the panes there. */
    DockLayout dockedAt(String pane, Side side, int index) {
        List<String> others = new ArrayList<>(docked(side));
        others.remove(pane);
        others.add(Math.clamp(index, 0, others.size()), pane);
        Map<String, Placement> changed = new LinkedHashMap<>(panes);
        for (int order = 0; order < others.size(); order++) {
            String name = others.get(order);
            Placement old = placement(name);
            boolean moved = name.equals(pane);
            changed.put(name, new Placement(side, order, moved ? false : old.floating(), moved || old.shown(),
                    old.bounds()));
        }
        return new DockLayout(changed, sizes);
    }

    /** With {@code pane} docked and shown again at the side it was at last, after the panes there. */
    DockLayout dockedBack(String pane) {
        Side side = placement(pane).side();
        return dockedAt(pane, side, docked(side).size());
    }

    /** With {@code pane} shown in a window of its own; at {@code bounds}, or where it was last if null. */
    DockLayout floating(String pane, Bounds bounds) {
        Placement old = placement(pane);
        return with(pane, new Placement(old.side(), old.order(), true, true, bounds != null ? bounds : old.bounds()));
    }

    /** With {@code pane} shown or hidden; shown again, it is where it was. */
    DockLayout shown(String pane, boolean shown) {
        Placement old = placement(pane);
        return with(pane, new Placement(old.side(), old.order(), old.floating(), shown, old.bounds()));
    }

    /** With the window of a floating pane at {@code bounds}. */
    DockLayout floatingAt(String pane, Bounds bounds) {
        Placement old = placement(pane);
        return with(pane, new Placement(old.side(), old.order(), old.floating(), old.shown(), bounds));
    }

    DockLayout withSize(Side side, double size) {
        Map<Side, Double> changed = new EnumMap<>(sizes);
        changed.put(side, size);
        return new DockLayout(panes, changed);
    }

    private DockLayout with(String pane, Placement placement) {
        Map<String, Placement> changed = new LinkedHashMap<>(panes);
        changed.put(pane, placement);
        return new DockLayout(changed, sizes);
    }

    private static double defaultSize(Side side) {
        return side.horizontal() ? DEFAULT_TOP_BOTTOM_SIZE : DEFAULT_SIDE_SIZE;
    }

    // ---- In the session (spec, 4.8) ----

    /**
     * Writes the layout with keys starting with {@code prefix}:
     * <pre>
     * pane.preview.side=right   left, right, top, bottom
     * pane.preview.order=0
     * pane.preview.floating=false
     * pane.preview.shown=true
     * pane.preview.bounds=100.0,80.0,600.0,800.0   the window of a floating pane: x, y, width, height
     * side.right=0.5            how much of the window the side takes
     * </pre>
     */
    void write(Properties properties, String prefix) {
        for (String pane : PANES) {
            Placement placement = placement(pane);
            String key = prefix + "pane." + pane + ".";
            properties.setProperty(key + "side", placement.side().name().toLowerCase(Locale.ROOT));
            properties.setProperty(key + "order", Integer.toString(placement.order()));
            properties.setProperty(key + "floating", Boolean.toString(placement.floating()));
            properties.setProperty(key + "shown", Boolean.toString(placement.shown()));
            if (placement.bounds() != null) {
                properties.setProperty(key + "bounds", placement.bounds().format());
            }
        }
        for (Side side : Side.values()) {
            properties.setProperty(prefix + "side." + side.name().toLowerCase(Locale.ROOT),
                    Double.toString(size(side)));
        }
    }

    /** The layout written by {@link #write}; what is missing or cannot be read is as by default. */
    static DockLayout read(Properties properties, String prefix) {
        Map<String, Placement> panes = new LinkedHashMap<>();
        for (String pane : PANES) {
            String key = prefix + "pane." + pane + ".";
            Placement fallback = defaultPlacement(pane);
            panes.put(pane, new Placement(
                    side(properties.getProperty(key + "side")).orElse(fallback.side()),
                    number(properties.getProperty(key + "order")).map(Double::intValue).orElse(fallback.order()),
                    flag(properties.getProperty(key + "floating"), fallback.floating()),
                    flag(properties.getProperty(key + "shown"), fallback.shown()),
                    Bounds.parse(properties.getProperty(key + "bounds")).orElse(null)));
        }
        Map<Side, Double> sizes = new EnumMap<>(Side.class);
        for (Side side : Side.values()) {
            number(properties.getProperty(prefix + "side." + side.name().toLowerCase(Locale.ROOT)))
                    .ifPresent(size -> sizes.put(side, size));
        }
        return new DockLayout(panes, sizes);
    }

    private static Optional<Side> side(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(Side.valueOf(value.strip().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static Optional<Double> number(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(Double.parseDouble(value.strip()));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private static boolean flag(String value, boolean fallback) {
        return value == null ? fallback : Boolean.parseBoolean(value.strip());
    }
}
