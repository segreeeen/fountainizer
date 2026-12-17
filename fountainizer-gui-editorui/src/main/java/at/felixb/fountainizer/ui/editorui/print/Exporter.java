package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.ui.editorui.print.ExportSettings;
import at.felixb.fountainizer.ui.editorui.script.Parsers;
import at.felixb.fountainizer.ui.editorui.text.PlaceholderName;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** Writes a script as PDF, HTML and the formats of plugins. No JavaFX here: slow, so called in the background. */
public final class Exporter {

    private Exporter() {
    }

    /** {@code /scripts/bigfish.fountain} gives {@code /scripts/bigfish}: the files get ".pdf" and ".html". */
    public static Path outputBase(Path script) {
        return script.resolveSibling(withoutExtension(script.getFileName().toString()));
    }

    /** A chosen file name without ".pdf", ".html" or ".fountain": the extension is added per format. */
    static Path withoutOutputExtension(Path chosen) {
        return chosen.resolveSibling(withoutExtension(chosen.getFileName().toString()));
    }

    /** A format of a plugin that could not be written, and why. */
    public record Failure(PluginFormat format, Exception error) {
    }

    /** The files an export wrote, and the formats of plugins that failed. */
    public record Result(List<Path> written, List<Failure> failures) {
    }

    /** The files an export with these settings writes, with the formats of the plugins that are there. */
    public static List<Path> outputs(Path base, ExportSettings settings) {
        return outputs(base, settings, PluginFormats.shared().of(settings.formats()));
    }

    /** The files an export with these settings writes, with {@code formats} as the formats of plugins chosen. */
    static List<Path> outputs(Path base, ExportSettings settings, List<PluginFormat> formats) {
        List<Path> files = new ArrayList<>();
        for (Copy copy : copies(base, settings)) {
            if (settings.pdf()) {
                files.add(withExtension(copy.base(), ".pdf"));
            }
            if (settings.html()) {
                files.add(withExtension(copy.base(), ".html"));
            }
            formats.forEach(format -> files.add(withExtension(copy.base(), "." + format.extension())));
        }
        return files;
    }

    /** A script an export writes: the name of its files without extension, and what it contains. */
    private record Copy(Path base, ExportSettings settings) {
    }

    /**
     * The scripts an export writes: one; or, for one script per character, one for each marked character, with only
     * that one marked and its name in brackets after the name of the files: {@code bigfish (EDWARD)}.
     */
    private static List<Copy> copies(Path base, ExportSettings settings) {
        ScriptOptions options = settings.scriptOptions();
        if (!perCharacter(settings)) {
            return List.of(new Copy(base, settings));
        }
        List<Copy> copies = new ArrayList<>();
        options.marks().forEach((name, colour) -> copies.add(new Copy(
                base.resolveSibling(base.getFileName() + " (" + inFileName(name) + ")"),
                settings.markingOnly(name, colour))));
        return copies;
    }

    /** {@code name} as part of a file name: spaces and characters file systems do not allow become "_". */
    static String inFileName(String name) {
        return PlaceholderName.NOT_IN_FILE_NAMES.matcher(name.strip().replaceAll("\\s", "_")).replaceAll("_");
    }

    /** Whether an export with these settings writes one script for each marked character. */
    public static boolean perCharacter(ExportSettings settings) {
        return settings.scriptOptions().scriptPerCharacter() && !settings.scriptOptions().marks().isEmpty();
    }

    /**
     * The files that more than one of the formats would write, in the order of {@code outputs}; names that differ
     * only in case count as the same, since some file systems do not tell them apart.
     */
    public static List<Path> sameFiles(List<Path> outputs) {
        Set<String> seen = new HashSet<>();
        Set<Path> twice = new LinkedHashSet<>();
        for (Path file : outputs) {
            if (!seen.add(file.toString().toLowerCase(Locale.ROOT))) {
                twice.add(file);
            }
        }
        return List.copyOf(twice);
    }

    /**
     * Writes {@code text} as the chosen formats next to {@code base}, with the formats of the plugins that are there.
     * A format of a plugin that fails is left out; the others are written all the same. {@code scriptName} is the
     * name in the header of the pages where the script has no title, null for none.
     *
     * @throws IllegalArgumentException if no format is chosen, or two would write the same file
     */
    public static Result export(String text, Path base, ExportSettings settings, String scriptName) {
        return export(text, base, settings, scriptName, PluginFormats.shared().of(settings.formats()));
    }

    static Result export(String text, Path base, ExportSettings settings, String scriptName,
                         List<PluginFormat> formats) {
        List<Path> outputs = outputs(base, settings, formats);
        if (outputs.isEmpty()) {
            throw new IllegalArgumentException("No format is chosen");
        }
        if (!sameFiles(outputs).isEmpty()) {
            throw new IllegalArgumentException("Two formats would write " + sameFiles(outputs));
        }
        ParserResult script = Parsers.create().parse(text);
        List<Copy> copies = copies(base, settings);
        // the editor's printers write all copies at once; plugins are not asked to write several files at once
        List<List<Path>> printed = copies.parallelStream().map(copy -> print(script, copy, scriptName)).toList();
        List<Path> written = new ArrayList<>();
        List<Failure> failures = new ArrayList<>();
        for (int i = 0; i < copies.size(); i++) { // positions in the copies, in the order they are named
            written.addAll(printed.get(i));
            writePluginFormats(script, copies.get(i), scriptName, formats, written, failures);
        }
        return new Result(written, failures);
    }

    /** Writes {@code script} as one copy in PDF and HTML, as chosen; gives the files it wrote. */
    private static List<Path> print(ParserResult script, Copy copy, String scriptName) {
        ExportSettings settings = copy.settings();
        PrintOptions options = settings.toOptions(scriptName);
        List<Path> written = new ArrayList<>();
        try {
            if (settings.pdf()) {
                Path file = withExtension(copy.base(), ".pdf");
                Printers.pdfFile(options).printToFile(script, file.toString());
                written.add(file);
            }
            if (settings.html()) {
                Path file = withExtension(copy.base(), ".html");
                Printers.htmlFile(options).printToFile(script, file.toString());
                written.add(file);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return written;
    }

    /**
     * Writes {@code script} as one copy in the formats of plugins; adds what it wrote and the formats that failed.
     */
    private static void writePluginFormats(ParserResult script, Copy copy, String scriptName,
                                           List<PluginFormat> formats, List<Path> written, List<Failure> failures) {
        PrintOptions options = copy.settings().toOptions(scriptName);
        for (PluginFormat format : formats) {
            Path file = withExtension(copy.base(), "." + format.extension());
            try {
                byte[] content = format.writer().write(script, options);
                writeWhole(file, Objects.requireNonNull(content, "The format gave no content"));
                written.add(file);
            } catch (Exception e) {
                failures.add(new Failure(format, e));
            }
        }
    }

    /** Writes {@code content} to a file next to {@code file} first, so that a failure leaves no half file. */
    private static void writeWhole(Path file, byte[] content) throws IOException {
        Path part = file.resolveSibling("." + file.getFileName() + ".part");
        try {
            Files.write(part, content);
            try {
                Files.move(part, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(part);
        }
    }

    private static Path withExtension(Path base, String extension) {
        return base.resolveSibling(base.getFileName() + extension);
    }

    /** "bigfish.fountain" gives "bigfish"; a name starting with a dot keeps it (".hidden"). */
    public static String withoutExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
