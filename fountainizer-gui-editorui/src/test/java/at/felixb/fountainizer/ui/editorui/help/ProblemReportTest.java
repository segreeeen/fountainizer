package at.felixb.fountainizer.ui.editorui.help;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProblemReportTest {

    private static final Environment ENVIRONMENT = new Environment("1.1.0", "setup", "Windows 11 10.0 amd64",
            "25.0.1 (Eclipse Adoptium)", "de-AT", List.of("at.felixb.gallery 1.2.0"));

    @Test
    void theIssueIsFilledInWithTheEnvironment() {
        URI issue = ProblemReport.issue(ENVIRONMENT, true);
        assertTrue(issue.toString().startsWith(ProblemReport.NEW_ISSUE + "?body="), issue.toString());
        String body = URLDecoder.decode(issue.getRawQuery().substring("body=".length()), StandardCharsets.UTF_8);
        assertTrue(body.startsWith("**Was ist passiert?**"), body);
        assertTrue(body.contains("Fountainizer 1.1.0 (setup)\nSystem: Windows 11 10.0 amd64\n"), body);
        assertTrue(body.contains("Plugins: at.felixb.gallery 1.2.0"), body);
        assertTrue(body.contains("fountainizer.log"), body);
        assertTrue(URLDecoder.decode(ProblemReport.issue(ENVIRONMENT, false).getRawQuery(), StandardCharsets.UTF_8)
                .contains("**What happened?**"));
    }

    @Test
    void theHeaderOfTheLogLeavesOutThePlugins() {
        assertEquals(List.of("Fountainizer 1.1.0 (setup)", "System: Windows 11 10.0 amd64",
                "Java: 25.0.1 (Eclipse Adoptium)", "Language: de-AT"), ENVIRONMENT.header());
        Environment development = new Environment("development", "", "Linux 6 amd64", "25", "en", List.of());
        assertEquals("Fountainizer development", development.lines().getFirst());
        assertEquals("Plugins: none", development.lines().getLast());
    }
}
