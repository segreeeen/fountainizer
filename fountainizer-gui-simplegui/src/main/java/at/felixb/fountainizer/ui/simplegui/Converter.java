package at.felixb.fountainizer.ui.simplegui;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.printer.html.HtmlPrinterFactory;
import at.felixb.fountainizer.printer.pdf.PdfOptions;
import at.felixb.fountainizer.printer.pdf.PdfPrinterFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/** Reads a Fountain script and writes PDF and/or HTML. No JavaFX here, so it can be tested on its own. */
final class Converter {

    /** What a conversion did. */
    record Result(List<Path> written, int lines, int characters, int scenes, Duration parseTime,
                  Duration printTime) {
    }

    private Converter() {
    }

    /** "/scripts/bigfish.fountain" gives "/scripts/bigfish": the output files get ".pdf" and ".html". */
    static Path outputBase(Path script) {
        String name = script.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return script.resolveSibling(dot > 0 ? name.substring(0, dot) : name);
    }

    static Path pdfFile(Path base) {
        return base.resolveSibling(base.getFileName() + ".pdf");
    }

    static Path htmlFile(Path base) {
        return base.resolveSibling(base.getFileName() + ".html");
    }

    /** The files a conversion with these settings writes. */
    static List<Path> outputs(Path base, GuiSettings settings) {
        List<Path> files = new ArrayList<>();
        if (settings.pdf()) {
            files.add(pdfFile(base));
        }
        if (settings.html()) {
            files.add(htmlFile(base));
        }
        return files;
    }

    /** The characters of a script, as written in it ("McCLANE"), sorted by name. */
    static List<String> characters(Path script) throws IOException {
        ParserResult result = FountainParserFactory.create(new PdfOptions()).parse(read(script));
        return result.metaData().getCharacters().stream().map(CharacterInfo::getDisplayName).toList();
    }

    static Result convert(Path script, Path base, GuiSettings settings) throws IOException {
        if (!settings.hasOutput()) {
            throw new IllegalArgumentException("Neither PDF nor HTML is checked");
        }
        String text = read(script);

        long start = System.nanoTime();
        ParserResult result = FountainParserFactory.create(settings.toPdfOptions()).parse(text);
        Duration parseTime = Duration.ofNanos(System.nanoTime() - start);

        start = System.nanoTime();
        List<Path> written = new ArrayList<>();
        if (settings.pdf()) {
            Path pdf = pdfFile(base);
            PdfPrinterFactory.createFilePrinter(settings.toPdfOptions()).printToFile(result, pdf.toString());
            written.add(pdf);
        }
        if (settings.html()) {
            Path html = htmlFile(base);
            HtmlPrinterFactory.createFilePrinter(settings.toHtmlOptions()).printToFile(result, html.toString());
            written.add(html);
        }
        Duration printTime = Duration.ofNanos(System.nanoTime() - start);

        return new Result(written, result.content().getLineCount(), result.metaData().getCharacters().size(),
                result.metaData().getHeading(), parseTime, printTime);
    }

    private static String read(Path script) throws IOException {
        return Files.readString(script, StandardCharsets.UTF_8);
    }
}
