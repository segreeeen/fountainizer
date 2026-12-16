package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.ui.editorui.parser.dialect.FountainizerDialect;
import at.felixb.fountainizer.parser.extension.Extensions;
import at.felixb.fountainizer.parser.extension.ParserExtensionException;
import at.felixb.fountainizer.ui.editorui.editor.CustomMarkupLook;
import at.felixb.fountainizer.ui.editorui.editor.CustomTypeLook;
import at.felixb.fountainizer.ui.editorui.extension.Registration;
import at.felixb.fountainizer.ui.editorui.text.TitlePage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * The parser extensions that are active in the editor: one set for the whole application, which plugins add to.
 * Every parser that {@link Parsers} makes uses them, in the order of their ids.
 * <p>
 * The set may be read and changed on any thread. Each change replaces the list as a whole, so a parse sees one state
 * from start to end. An extension that throws while parsing is taken away, whoever added it is told, and the text is
 * parsed again without it: a broken extension must not leave a script without highlighting on every key.
 */
public final class ParserExtensions {

    private static final ParserExtensions SHARED = new ParserExtensions();
    /** The color in the editor of a type that is given none: that of action. */
    static final String DEFAULT_COLOR = "-fe-action";

    /**
     * An active extension, the plugin that added it (null if none did), the colors of its types and markup by their
     * ids, and who is told when it fails.
     */
    private record Entry(ParserExtension extension, String pluginId, Map<String, String> colors,
                         Consumer<ParserExtensionException> failed) {
    }

    /** Sorted by the ids of the extensions. Replaced as a whole, under the lock of this object. */
    private volatile List<Entry> active = List.of();
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    ParserExtensions() {
    }

    /** The set of the editor. */
    public static ParserExtensions shared() {
        return SHARED;
    }

    /**
     * Adds {@code extension} with the color of action for all its types, and its markup in the color of its lines; see
     * {@link #add(ParserExtension, Map, Consumer)}.
     */
    public Registration add(ParserExtension extension, Consumer<ParserExtensionException> failed) {
        return add(extension, Map.of(), failed);
    }

    /**
     * Adds {@code extension}; the open scripts are parsed again.
     *
     * @param colors the colors of its types and its markup in the editor, by their ids, as CSS colors; a type that is
     *               not in it has the color of action, the text of a markup that is not in it the color of its line
     *               (that of notes if the markup is hidden)
     * @param failed told, on the thread that parsed, when the extension throws while parsing; it is taken away then
     * @return takes the extension away again
     * @throws IllegalArgumentException if an extension with the same id is active, or a key of {@code colors} is
     *                                  neither the id of a type nor of a markup of the extension
     */
    public Registration add(ParserExtension extension, Map<String, String> colors,
                            Consumer<ParserExtensionException> failed) {
        return add(null, extension, colors, failed);
    }

    /**
     * Adds {@code extension} for the plugin {@code pluginId}; see {@link #add(ParserExtension, Map, Consumer)}. A
     * script that uses the extension names the plugin in its options when it is saved.
     */
    public Registration add(String pluginId, ParserExtension extension, Map<String, String> colors,
                            Consumer<ParserExtensionException> failed) {
        Set<String> ids = extension.lineTypes().stream().map(CustomLineType::id).collect(Collectors.toCollection(HashSet::new));
        extension.inlineMarkups().forEach(markup -> ids.add(markup.id()));
        for (String id : colors.keySet()) {
            if (!ids.contains(id)) {
                throw new IllegalArgumentException("A color is given for " + id + ", which is neither a line type nor "
                        + "a markup of the parser extension " + extension.id());
            }
        }
        Entry entry = new Entry(extension, pluginId, Map.copyOf(colors), failed);
        synchronized (this) {
            if (find(extension.id(), active).isPresent()) {
                throw new IllegalArgumentException("There is already a parser extension " + extension.id());
            }
            List<Entry> changed = new ArrayList<>(active);
            changed.add(entry);
            changed.sort(Comparator.comparing(added -> added.extension().id()));
            active = List.copyOf(changed);
        }
        changed();
        return () -> remove(entry);
    }

    /** The active extensions, in the order of their ids. */
    public List<ParserExtension> active() {
        return active.stream().map(Entry::extension).toList();
    }

    /**
     * The types of lines of the active extensions with their colors, extension by extension in the order of their
     * ids.
     */
    public List<CustomTypeLook> customTypes() {
        List<CustomTypeLook> looks = new ArrayList<>();
        for (Entry entry : active) {
            for (CustomLineType type : entry.extension().lineTypes()) {
                looks.add(new CustomTypeLook(type, entry.colors().getOrDefault(type.id(), DEFAULT_COLOR)));
            }
        }
        return looks;
    }

    /**
     * The markup of the active extensions with the colors given to them, extension by extension in the order of their
     * ids: the order in which the parser tries them.
     */
    public List<CustomMarkupLook> customMarkups() {
        List<CustomMarkupLook> looks = new ArrayList<>();
        for (Entry entry : active) {
            for (InlineMarkup markup : entry.extension().inlineMarkups()) {
                looks.add(new CustomMarkupLook(markup, Optional.ofNullable(entry.colors().get(markup.id()))));
            }
        }
        return looks;
    }

    /**
     * The plugins whose active extensions found something in {@code parsed}: a line of one of their types, a key of
     * the title page they add, or text in their markup.
     */
    public Set<String> usedPlugins(ParserResult parsed) {
        Map<String, String> pluginOf = new HashMap<>(); // ids of types, markup and keys -> the plugin
        for (Entry entry : active) {
            if (entry.pluginId() == null) {
                continue;
            }
            entry.extension().lineTypes().forEach(type -> pluginOf.put(type.id(), entry.pluginId()));
            entry.extension().inlineMarkups().forEach(markup -> pluginOf.put(markup.id(), entry.pluginId()));
        }
        // the parser gives the lines of a key of the title page by the key as the extension that has it gives it
        Map<String, String> pluginOfKey = new HashMap<>();
        for (CustomTitleField field : titlePageFields()) {
            find(field.extensionId(), active).map(Entry::pluginId)
                    .ifPresent(plugin -> pluginOfKey.put(field.field().key(), plugin));
        }
        Set<String> used = new TreeSet<>();
        parsed.content().getCustomTitlePageFields().keySet().stream().map(pluginOfKey::get)
                .filter(Objects::nonNull).forEach(used::add);
        for (Line line : parsed.content()) {
            line.getCustomType().map(type -> pluginOf.get(type.id())).ifPresent(used::add);
            line.getRichString().getStylizedTextParts().forEach(part ->
                    part.getMarkupId().map(pluginOf::get).ifPresent(used::add));
        }
        return used;
    }

    /**
     * A key of the title page of an active extension.
     *
     * @param field       the key and where it is printed
     * @param extensionId the id of the extension that adds it
     */
    public record CustomTitleField(TitlePageField field, String extensionId) {
    }

    /**
     * The keys of the title page of the active extensions, extension by extension in the order of their ids, as the
     * parser uses them: not those a built-in key has, and of two extensions with the same key (case and spaces do not
     * count) only the first.
     */
    public List<CustomTitleField> titlePageFields() {
        List<CustomTitleField> fields = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Entry entry : active) {
            for (TitlePageField field : entry.extension().titlePageFields()) {
                if (!TitlePage.isBuiltIn(field.key()) && seen.add(Extensions.normalizedKey(field.key()))) {
                    fields.add(new CustomTitleField(field, entry.extension().id()));
                }
            }
        }
        return fields;
    }

    /** The keys of {@link #titlePageFields()}, as the extensions write them. */
    public List<String> titlePageKeys() {
        return titlePageFields().stream().map(field -> field.field().key()).toList();
    }

    /**
     * {@code listener} is called after every change of the set, on the thread that made it; that may be any thread,
     * also the one that parses, when an extension failed.
     */
    public Registration onChange(Runnable listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    /**
     * {@code text} parsed with {@code options}, the Fountainizer dialect and the active extensions. If one of the
     * extensions throws, it is taken away, whoever added it is told, and the text is parsed again without it.
     */
    public ParserResult parse(Options options, String text) {
        while (true) {
            List<Entry> entries = active;
            try {
                return FountainParserFactory.create(options, FountainizerDialect.INSTANCE,
                        entries.stream().map(Entry::extension).toList()).parse(text);
            } catch (ParserExtensionException e) {
                Entry failed = find(e.extensionId(), entries).orElseThrow(() -> e);
                if (remove(failed)) {
                    failed.failed().accept(e);
                }
                // else another parse took it away already; the next round runs without it all the same
            }
        }
    }

    /** Takes {@code entry} away; whether it was still active. */
    private boolean remove(Entry entry) {
        synchronized (this) {
            List<Entry> changed = new ArrayList<>(active);
            if (!changed.removeIf(added -> added == entry)) {
                return false;
            }
            active = List.copyOf(changed);
        }
        changed();
        return true;
    }

    private static Optional<Entry> find(String id, List<Entry> entries) {
        return entries.stream().filter(entry -> entry.extension().id().equals(id)).findFirst();
    }

    private void changed() {
        listeners.forEach(Runnable::run);
    }
}
