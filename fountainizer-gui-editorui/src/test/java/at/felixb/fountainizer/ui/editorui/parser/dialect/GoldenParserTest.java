package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;
import at.felixb.fountainizer.printer.json.JsonPrinterFactory;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Golden-file test: parses the sample scripts, prints the result with the JSON printer
 * ({@code fountainizer-printer-json}) and compares it with a stored snapshot ({@code .jsonl}).
 * <p>
 * The snapshots record the parser's current behavior, including known quirks. They exist so that
 * refactorings and optimizations can prove they did not change the output.
 * <p>
 * To regenerate the snapshots after an intended behavior change, run with the environment variable
 * {@code FOUNTAINIZER_UPDATE_GOLDEN=1} (e.g. {@code FOUNTAINIZER_UPDATE_GOLDEN=1 ./gradlew
 * :fountainizer-parser-fountain:test --rerun}) and review the diff of the .jsonl files.
 */
class GoldenParserTest {

    private static final Path GOLDEN_DIR = Path.of("src/test/resources/golden");

    static final List<String> SAMPLES = List.of("bigfish", "DasUrteil", "sample", "Script-im-Wald", "edge-cases");

    @TestFactory
    Stream<DynamicTest> parserOutputMatchesSnapshot() {
        return SAMPLES.stream().map(name -> DynamicTest.dynamicTest(name, () -> check(name)));
    }

    /** An extension that adds nothing must not change the result. */
    @TestFactory
    Stream<DynamicTest> anExtensionThatAddsNothingChangesNothing() {
        List<ParserExtension> extensions = List.of(ParserExtensionBuilder.extension("test.nothing").build());
        return SAMPLES.stream().map(name -> DynamicTest.dynamicTest(name, () -> {
            String text = readResource(name + ".txt");
            assertEquals(print(parse(text)),
                    print(FountainParserFactory.create(FountainizerDialect.INSTANCE, extensions).parse(text)));
        }));
    }

    private static String print(ParserResult result) {
        return JsonPrinterFactory.createStringPrinter(ScriptOptions.DEFAULTS.toOptions()).printToString(result);
    }

    private static void check(String name) throws IOException {
        String actual = print(parse(readResource(name + ".txt")));
        Path goldenFile = GOLDEN_DIR.resolve(name + ".jsonl");

        if ("1".equals(System.getenv("FOUNTAINIZER_UPDATE_GOLDEN"))) {
            Files.writeString(goldenFile, actual, StandardCharsets.UTF_8);
            return;
        }

        if (!Files.exists(goldenFile)) {
            fail("Missing snapshot " + goldenFile + ". Create it with FOUNTAINIZER_UPDATE_GOLDEN=1.");
        }
        String expected = Files.readString(goldenFile, StandardCharsets.UTF_8);
        // Compare line by line first, so a failure points at the first differing line instead of a huge string.
        List<String> expectedLines = expected.lines().toList();
        List<String> actualLines = actual.lines().toList();
        for (int i = 0; i < Math.min(expectedLines.size(), actualLines.size()); i++) {
            assertEquals(expectedLines.get(i), actualLines.get(i), name + ".jsonl differs at line " + (i + 1));
        }
        assertEquals(expectedLines.size(), actualLines.size(), name + ".jsonl: number of lines differs");
    }

    static ParserResult parse(String text) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(text);
    }

    static String readResource(String fileName) throws IOException {
        try (InputStream in = GoldenParserTest.class.getResourceAsStream("/golden/" + fileName)) {
            assertNotNull(in, "test resource /golden/" + fileName + " not found");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
