package at.hsol.fountainizer.ui.editorui.print;

import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.parser.FountainParserFactory;
import at.hsol.fountainizer.printer.html.HtmlPrinterFactory;
import at.hsol.fountainizer.printer.pdf.PdfPrinterFactory;
import at.hsol.fountainizer.ui.editorui.print.ExportSettings;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Writes a script as PDF and/or HTML (spec, 4.4). No JavaFX here: slow, so called in the background. */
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

    /** The files an export with these settings writes. */
    public static List<Path> outputs(Path base, ExportSettings settings) {
        List<Path> files = new ArrayList<>();
        if (settings.pdf()) {
            files.add(withExtension(base, ".pdf"));
        }
        if (settings.html()) {
            files.add(withExtension(base, ".html"));
        }
        return files;
    }

    /**
     * Writes {@code text} as the chosen formats next to {@code base}.
     *
     * @return the files written
     */
    public static List<Path> export(String text, Path base, ExportSettings settings) {
        if (!settings.hasOutput()) {
            throw new IllegalArgumentException("Neither PDF nor HTML is chosen");
        }
        ParserResult script = FountainParserFactory.create(settings.toPdfOptions()).parse(text);
        try {
            if (settings.pdf()) {
                PdfPrinterFactory.createFilePrinter(settings.toPdfOptions())
                        .printToFile(script, withExtension(base, ".pdf").toString());
            }
            if (settings.html()) {
                HtmlPrinterFactory.createFilePrinter(settings.toHtmlOptions())
                        .printToFile(script, withExtension(base, ".html").toString());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return outputs(base, settings);
    }

    private static Path withExtension(Path base, String extension) {
        return base.resolveSibling(base.getFileName() + extension);
    }

    /** "bigfish.fountain" gives "bigfish"; a name starting with a dot keeps it (".hidden"). */
    private static String withoutExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }
}
