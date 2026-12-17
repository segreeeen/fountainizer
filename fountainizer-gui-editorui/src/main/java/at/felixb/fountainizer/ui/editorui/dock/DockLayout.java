package at.felixb.fountainizer.ui.editorui.dock;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.dock.DockArea;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Where the panes of a window are: the editor is in the middle, the panes around it, docked at a side
 * or floating in a window of their own. Top and bottom go over the whole width; left, editor and right lie between
 * them. Several panes at one side are stacked: one below the other at the left and right, side by side at the top
 * and bottom.
 * <p>
 * A pane may hold several views, one shown at a time; docked, it can be collapsed to the bar of their
 * tabs.
 * <p>
 * Each window has its own; a new window has the {@link #defaults()}: the preview right of the editor, the script
 * details left of it, showing the scenes.
 *
 * @param panes where each pane is, by its id
 * @param sizes how much of the window each side takes, 0 to 1: of the width for left and right, of the height for
 *              top and bottom; only for the sides whose size was set (by moving a border), the others are as
 *              {@link DockArea} gives them
 * @param characterSort the order of the characters in the script details
 * @param bars          where the slim bars are: the toolbar and the search bar, by their id
 */
public record DockLayout(Map<String, Placement> panes, Map<Side, Double> sizes,
                         ScriptOutline.CharacterSort characterSort, Map<String, BarPlacement> bars) {

    /** The preview. */
    public static final String PREVIEW = "preview";
    /** The script details: notes and more, as views to switch between. */
    public static final String DETAILS = "details";
    /**
     * The editor's own panes, in the order they are listed. Other panes, those of plugins, are known by their
     * placement in {@link #panes}; they come after these, by id.
     */
    static final List<String> PANES = List.of(PREVIEW, DETAILS);
    /** The views of {@link #DETAILS}; the scenes are shown by default. */
    public static final String SCENES_VIEW = "scenes";
    public static final String SECTIONS_VIEW = "sections";
    public static final String CHARACTERS_VIEW = "characters";
    public static final String NOTES_VIEW = "notes";
    /** The toolbar and the search bar: slim bars at the outer edge of the window. */
    public static final String TOOLBAR = "toolbar";
    public static final String SEARCH = "search";
    static final List<String> BARS = List.of(TOOLBAR, SEARCH);

    /**
     * Where a slim bar is.
     *
     * @param side     the side it is docked at; while it floats, the side it goes back to
     * @param floating in a small window of its own
     * @param shown    false while it is hidden
     * @param bounds   where its window was when it last floated; null before
     */
    record BarPlacement(Side side, boolean floating, boolean shown, Bounds bounds) {

        BarPlacement at(Side newSide) {
            return new BarPlacement(newSide, false, true, bounds);
        }

        BarPlacement floating(boolean newFloating) {
            return new BarPlacement(side, newFloating, true, bounds);
        }

        BarPlacement shown(boolean newShown) {
            return new BarPlacement(side, floating, newShown, bounds);
        }

        BarPlacement bounds(Bounds newBounds) {
            return new BarPlacement(side, floating, shown, newBounds);
        }
    }

    private static final double MIN_SIZE = 0.1;
    private static final double MAX_SIZE = 0.9;


    public enum Side {
        LEFT(MessageKey.DOCK_SIDE_LEFT),
        RIGHT(MessageKey.DOCK_SIDE_RIGHT),
        TOP(MessageKey.DOCK_SIDE_TOP),
        BOTTOM(MessageKey.DOCK_SIDE_BOTTOM);

        private final MessageKey messageKey;

        Side(MessageKey messageKey) {
            this.messageKey = messageKey;
        }

        MessageKey messageKey() {
            return messageKey;
        }

        /** Whether it goes over the whole width of the window. */
        public boolean horizontal() {
            return this == TOP || this == BOTTOM;
        }

        /**
         * Of the sides {@code allowed}, the one nearest to a point given in parts (0 to 1) of the width and the
         * height; none if no side is allowed.
         */
        static Optional<Side> nearest(double partX, double partY, Set<Side> allowed) {
            Map<Side, Double> distance = Map.of(LEFT, partX, RIGHT, 1 - partX, TOP, partY, BOTTOM, 1 - partY);
            return distance.entrySet().stream().filter(side -> allowed.contains(side.getKey()))
                    .min(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
        }
    }

    /**
     * Where a pane is on the screen, in px; for a floating pane.
     */
    public record Bounds(double x, double y, double width, double height) {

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
     * @param side      the side it is docked at; while it floats, the side it goes back to
     * @param order     its place among the panes of its side, from the left or the top
     * @param floating  in a window of its own
     * @param shown     false while it is hidden
     * @param collapsed only the bar of its tabs is shown, while it is docked (a pane with views)
     * @param view      the view it shows (a pane with views); null for others
     * @param bounds    where its window was when it last floated; null before
     */
    public record Placement(Side side, int order, boolean floating, boolean shown, boolean collapsed, String view,
                     Bounds bounds) {

        Placement at(Side newSide, int newOrder) {
            return new Placement(newSide, newOrder, floating, shown, collapsed, view, bounds);
        }

        Placement floating(boolean newFloating) {
            return new Placement(side, order, newFloating, shown, collapsed, view, bounds);
        }

        Placement shown(boolean newShown) {
            return new Placement(side, order, floating, newShown, collapsed, view, bounds);
        }

        public Placement collapsed(boolean newCollapsed) {
            return new Placement(side, order, floating, shown, newCollapsed, view, bounds);
        }

        Placement view(String newView) {
            return new Placement(side, order, floating, shown, collapsed, newView, bounds);
        }

        Placement bounds(Bounds newBounds) {
            return new Placement(side, order, floating, shown, collapsed, view, newBounds);
        }

        /** Whether only the bar of its tabs is to be seen: collapsed and docked. */
        public boolean collapsedDocked() {
            return collapsed && !floating;
        }
    }

    public DockLayout {
        Map<String, Placement> allPanes = new LinkedHashMap<>(panes);
        PANES.forEach(pane -> allPanes.putIfAbsent(pane, defaultPlacement(pane)));
        panes = Map.copyOf(allPanes);
        Map<Side, Double> setSizes = new EnumMap<>(Side.class);
        sizes.forEach((side, size) -> {
            if (side != null && size != null && !size.isNaN()) {
                setSizes.put(side, Math.clamp(size, MIN_SIZE, MAX_SIZE));
            }
        });
        sizes = Map.copyOf(setSizes);
        if (characterSort == null) {
            characterSort = ScriptOutline.CharacterSort.TAKES;
        }
        Map<String, BarPlacement> allBars = new LinkedHashMap<>(bars == null ? Map.of() : bars);
        BARS.forEach(bar -> allBars.putIfAbsent(bar, defaultBar(bar)));
        bars = Map.copyOf(allBars);
    }

    /** The toolbar and the search bar shown at the top, the toolbar outermost. */
    private static BarPlacement defaultBar(String bar) {
        return new BarPlacement(Side.TOP, false, true, null);
    }

    /** Where the slim bar {@code bar} is. */
    BarPlacement bar(String bar) {
        return bars.getOrDefault(bar, defaultBar(bar));
    }

    /** With the bar {@code bar} placed so. */
    DockLayout withBar(String bar, BarPlacement placement) {
        Map<String, BarPlacement> changed = new LinkedHashMap<>(bars);
        changed.put(bar, placement);
        return new DockLayout(panes, sizes, characterSort, changed);
    }

    /** The preview right of the editor; the script details left of it, showing the scenes. */
    public static DockLayout defaults() {
        return new DockLayout(Map.of(), Map.of(), ScriptOutline.CharacterSort.TAKES, Map.of());
    }

    /** Where {@code pane} is; a pane the layout does not know yet is where it is by default. */
    Placement placement(String pane) {
        return panes.getOrDefault(pane, defaultPlacement(pane));
    }

    /** The script details at the left, showing the scenes; any other pane at the right. */
    private static Placement defaultPlacement(String pane) {
        return pane.equals(DETAILS) ? new Placement(Side.LEFT, 0, false, true, false, SCENES_VIEW, null)
                : new Placement(Side.RIGHT, 0, false, true, false, null, null);
    }

    /** How much of the window the side takes; none if it was never set. */
    Optional<Double> size(Side side) {
        return Optional.ofNullable(sizes.get(side));
    }

    /** The panes the layout knows: the editor's own, then the others by id. */
    private List<String> ids() {
        return Stream.concat(PANES.stream(), panes.keySet().stream().filter(id -> !PANES.contains(id)).sorted())
                .toList();
    }

    /** With the panes {@code ids} known, those that were not where they are by default. */
    public DockLayout knowing(Collection<String> ids) {
        Map<String, Placement> known = new LinkedHashMap<>(panes);
        ids.forEach(id -> known.putIfAbsent(id, defaultPlacement(id)));
        return new DockLayout(known, sizes, characterSort, bars);
    }

    /** The panes docked and shown at {@code side}, from the left or the top. */
    List<String> docked(Side side) {
        return ids().stream()
                .filter(pane -> {
                    Placement placement = placement(pane);
                    return placement.shown() && !placement.floating() && placement.side() == side;
                })
                .sorted(Comparator.comparingInt((String pane) -> placement(pane).order()))
                .toList();
    }

    /** The panes shown in a window of their own. */
    public List<String> floating() {
        return ids().stream().filter(pane -> placement(pane).shown() && placement(pane).floating()).toList();
    }

    /** With {@code pane} docked and shown at {@code side}, at {@code index} among the panes there. */
    public DockLayout dockedAt(String pane, Side side, int index) {
        List<String> others = new ArrayList<>(docked(side));
        others.remove(pane);
        others.add(Math.clamp(index, 0, others.size()), pane);
        Map<String, Placement> changed = new LinkedHashMap<>(panes);
        for (int order = 0; order < others.size(); order++) { // the place in the list is the order
            String name = others.get(order);
            Placement placed = placement(name).at(side, order);
            changed.put(name, name.equals(pane) ? placed.floating(false).shown(true) : placed);
        }
        return new DockLayout(changed, sizes, characterSort, bars);
    }

    /**
     * With the docked {@code pane} one place further along its side ({@code step} 1: down or right) or back
     * ({@code step} -1: up or left), past the next pane that {@code counts}: in a window, only the panes it shows,
     * and those that are drawn alike (open or collapsed to their bars), so that each move can be seen. Nothing if
     * there is no such pane in that direction, or {@code pane} floats.
     */
    Optional<DockLayout> moved(String pane, int step, Predicate<String> counts) {
        Placement placement = placement(pane);
        if (placement.floating() || !placement.shown()) {
            return Optional.empty();
        }
        List<String> others = new ArrayList<>(docked(placement.side()));
        int from = others.indexOf(pane);
        if (from < 0) {
            return Optional.empty();
        }
        others.remove(from);
        int at = from; // the place in others the pane is at now
        int neighbor = step < 0 ? at - 1 : at;
        while (neighbor >= 0 && neighbor < others.size() && !counts.test(others.get(neighbor))) {
            neighbor += step < 0 ? -1 : 1;
        }
        if (neighbor < 0 || neighbor >= others.size()) {
            return Optional.empty();
        }
        return Optional.of(dockedAt(pane, placement.side(), step < 0 ? neighbor : neighbor + 1));
    }

    /**
     * With {@code pane} at one of the sides {@code allowed}, the first of them after the panes there, if its side is
     * not allowed; shown or hidden, floating or not, as it was.
     */
    DockLayout within(String pane, Set<Side> allowed) {
        Placement placement = placement(pane);
        if (allowed.isEmpty() || allowed.contains(placement.side())) {
            return this;
        }
        Side side = Stream.of(Side.values()).filter(allowed::contains).findFirst().orElseThrow();
        return with(pane, placement.at(side, docked(side).size()));
    }

    /** With {@code pane} docked and shown again at the side it was at last, after the panes there. */
    DockLayout dockedBack(String pane) {
        Side side = placement(pane).side();
        return dockedAt(pane, side, docked(side).size());
    }

    /** With {@code pane} shown in a window of its own; at {@code bounds}, or where it was last if null. */
    public DockLayout floating(String pane, Bounds bounds) {
        Placement old = placement(pane);
        return with(pane, old.floating(true).shown(true).bounds(bounds != null ? bounds : old.bounds()));
    }

    /** With {@code pane} shown or hidden; shown again, it is where it was. */
    DockLayout shown(String pane, boolean shown) {
        return with(pane, placement(pane).shown(shown));
    }

    /** With the window of a floating pane at {@code bounds}. */
    DockLayout floatingAt(String pane, Bounds bounds) {
        return with(pane, placement(pane).bounds(bounds));
    }

    /** With {@code pane} collapsed to the bar of its tabs, or open again. */
    public DockLayout collapsed(String pane, boolean collapsed) {
        return with(pane, placement(pane).collapsed(collapsed));
    }

    /** With {@code pane} showing {@code view}, open. */
    public DockLayout showing(String pane, String view) {
        return with(pane, placement(pane).view(view).collapsed(false));
    }

    public DockLayout withSize(Side side, double size) {
        Map<Side, Double> changed = new EnumMap<>(Side.class); // not from an empty map: EnumMap refuses that
        changed.putAll(sizes);
        changed.put(side, size);
        return new DockLayout(panes, changed, characterSort, bars);
    }

    public DockLayout withCharacterSort(ScriptOutline.CharacterSort sort) {
        return new DockLayout(panes, sizes, sort, bars);
    }

    private DockLayout with(String pane, Placement placement) {
        Map<String, Placement> changed = new LinkedHashMap<>(panes);
        changed.put(pane, placement);
        return new DockLayout(changed, sizes, characterSort, bars);
    }

    // ---- In the session ----

    /**
     * Writes the layout with keys starting with {@code prefix}:
     * <pre>
     * pane.preview.side=right   left, right, top, bottom
     * pane.preview.order=0
     * pane.preview.floating=false
     * pane.preview.shown=true
     * pane.preview.bounds=100.0,80.0,600.0,800.0   the window of a floating pane: x, y, width, height
     * pane.details.collapsed=true  only the bar of the tabs
     * pane.details.view=scenes     the view it shows: scenes, characters, notes
     * pane.details.characters.sort=takes  the order of the characters: takes, name
     * side.right=0.5            how much of the window the side takes, if it was set
     * toolbar.side=top          the toolbar: side, floating, shown, bounds as for a pane
     * search.side=top           the search bar: the same
     * </pre>
     */
    public void write(Properties properties, String prefix) {
        ids().forEach(pane -> writePane(properties, prefix + "pane." + pane + ".", placement(pane)));
        properties.setProperty(prefix + "pane." + DETAILS + ".characters.sort",
                characterSort.name().toLowerCase(Locale.ROOT));
        sizes.forEach((side, size) ->
                properties.setProperty(prefix + "side." + side.name().toLowerCase(Locale.ROOT), Double.toString(size)));
        bars.forEach((bar, placement) -> writeBar(properties, prefix + bar + ".", placement));
    }

    private static void writePane(Properties properties, String key, Placement placement) {
        properties.setProperty(key + "side", placement.side().name().toLowerCase(Locale.ROOT));
        properties.setProperty(key + "order", Integer.toString(placement.order()));
        properties.setProperty(key + "floating", Boolean.toString(placement.floating()));
        properties.setProperty(key + "shown", Boolean.toString(placement.shown()));
        properties.setProperty(key + "collapsed", Boolean.toString(placement.collapsed()));
        Optional.ofNullable(placement.view()).ifPresent(view -> properties.setProperty(key + "view", view));
        Optional.ofNullable(placement.bounds())
                .ifPresent(bounds -> properties.setProperty(key + "bounds", bounds.format()));
    }

    private static void writeBar(Properties properties, String key, BarPlacement placement) {
        properties.setProperty(key + "side", placement.side().name().toLowerCase(Locale.ROOT));
        properties.setProperty(key + "floating", Boolean.toString(placement.floating()));
        properties.setProperty(key + "shown", Boolean.toString(placement.shown()));
        Optional.ofNullable(placement.bounds())
                .ifPresent(bounds -> properties.setProperty(key + "bounds", bounds.format()));
    }

    /**
     * The layout written by {@link #write}; what is missing or cannot be read is as by default. Panes that are not
     * the editor's own are read too, so that the pane of a plugin that is missing keeps its place for later.
     */
    public static DockLayout read(Properties properties, String prefix) {
        String panePrefix = prefix + "pane.";
        String sideSuffix = ".side";
        Stream<String> others = properties.stringPropertyNames().stream()
                .filter(key -> key.startsWith(panePrefix) && key.endsWith(sideSuffix))
                .map(key -> key.substring(panePrefix.length(), key.length() - sideSuffix.length()))
                .filter(id -> !id.isEmpty() && !PANES.contains(id))
                .sorted();
        Map<String, Placement> panes = Stream.concat(PANES.stream(), others).collect(Collectors.toMap(
                Function.identity(),
                pane -> readPane(properties, panePrefix + pane + ".", defaultPlacement(pane)),
                (first, second) -> first, LinkedHashMap::new));
        Map<Side, Double> sizes = new EnumMap<>(Side.class);
        Stream.of(Side.values()).forEach(side ->
                number(properties.getProperty(prefix + "side." + side.name().toLowerCase(Locale.ROOT)))
                        .ifPresent(size -> sizes.put(side, size)));
        ScriptOutline.CharacterSort sort = ScriptOutline.CharacterSort.TAKES;
        String sortValue = properties.getProperty(prefix + "pane." + DETAILS + ".characters.sort");
        if (sortValue != null) {
            try {
                sort = ScriptOutline.CharacterSort.valueOf(sortValue.strip().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                // as by default
            }
        }
        Map<String, BarPlacement> bars = BARS.stream().collect(Collectors.toMap(Function.identity(),
                bar -> readBar(properties, prefix + bar + ".", defaultBar(bar)),
                (first, second) -> first, LinkedHashMap::new));
        return new DockLayout(panes, sizes, sort, bars);
    }

    private static Placement readPane(Properties properties, String key, Placement fallback) {
        return new Placement(
                side(properties.getProperty(key + "side")).orElse(fallback.side()),
                number(properties.getProperty(key + "order")).map(Double::intValue).orElse(fallback.order()),
                flag(properties.getProperty(key + "floating"), fallback.floating()),
                flag(properties.getProperty(key + "shown"), fallback.shown()),
                flag(properties.getProperty(key + "collapsed"), fallback.collapsed()),
                Optional.ofNullable(properties.getProperty(key + "view")).map(String::strip)
                        .filter(view -> !view.isEmpty()).orElse(fallback.view()),
                Bounds.parse(properties.getProperty(key + "bounds")).orElse(null));
    }

    private static BarPlacement readBar(Properties properties, String key, BarPlacement fallback) {
        return new BarPlacement(
                side(properties.getProperty(key + "side")).orElse(fallback.side()),
                flag(properties.getProperty(key + "floating"), fallback.floating()),
                flag(properties.getProperty(key + "shown"), fallback.shown()),
                Bounds.parse(properties.getProperty(key + "bounds")).orElse(null));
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
