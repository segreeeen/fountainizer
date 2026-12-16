package at.felixb.fountainizer.ui.editorui.parser.dialect;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Simple parser benchmark (no JMH): warms up, then measures full parses of the golden samples.
 * <p>
 * Disabled by default. Run with:
 * {@code FOUNTAINIZER_BENCH=1 ./gradlew :fountainizer-parser-fountain:test --tests '*ParserBenchmarkTest' --rerun}
 * <p>
 * Results are printed and appended to {@code build/reports/parser-benchmark.txt}. Numbers are only comparable
 * between runs on the same machine.
 */
@EnabledIfEnvironmentVariable(named = "FOUNTAINIZER_BENCH", matches = "1")
class ParserBenchmarkTest {

    private static final int WARMUP_ROUNDS = 50;
    private static final int MEASURE_ROUNDS = 50;

    @Test
    void benchmark() throws IOException {
        Map<String, String> inputs = new LinkedHashMap<>();
        inputs.put("DasUrteil", GoldenParserTest.readResource("DasUrteil.txt"));
        String bigfish = GoldenParserTest.readResource("bigfish.txt");
        inputs.put("bigfish", bigfish);
        inputs.put("bigfish x3", bigfish.repeat(3));

        StringBuilder report = new StringBuilder("== parser benchmark " + LocalDateTime.now()
                + " (java " + System.getProperty("java.version") + ")\n");

        for (Map.Entry<String, String> e : inputs.entrySet()) {
            String text = e.getValue();
            for (int i = 0; i < WARMUP_ROUNDS; i++) {
                GoldenParserTest.parse(text);
            }
            double[] ms = new double[MEASURE_ROUNDS];
            for (int i = 0; i < MEASURE_ROUNDS; i++) {
                long t = System.nanoTime();
                GoldenParserTest.parse(text);
                ms[i] = (System.nanoTime() - t) / 1e6;
            }
            Arrays.sort(ms);
            report.append(String.format("%-12s lines=%6d  median=%7.2f ms  min=%7.2f ms  p90=%7.2f ms%n",
                    e.getKey(), text.split("\n", -1).length,
                    ms[MEASURE_ROUNDS / 2], ms[0], ms[(int) (MEASURE_ROUNDS * 0.9)]));
        }

        System.out.print(report);
        Path out = Path.of("build/reports/parser-benchmark.txt");
        Files.createDirectories(out.getParent());
        Files.writeString(out, report, StandardCharsets.UTF_8,
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
    }
}
