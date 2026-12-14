package at.felixb.fountainizer.ui.editorui.help;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * A new issue on GitHub about a problem: the address opens the form of the project, filled in with questions for the
 * user and what the editor knows about itself. The user writes the rest and sends it; nothing is sent by the editor.
 */
public final class ProblemReport {

    /** Where the issues of the project are. */
    static final String NEW_ISSUE = "https://github.com/segreeeen/fountainizer/issues/new";

    private ProblemReport() {
    }

    /** The address of a new issue, its text in German if {@code german}, else in English. */
    public static URI issue(Environment environment, boolean german) {
        String questions = german
                ? "**Was ist passiert?**\n\n\n**Was hast du erwartet?**\n\n\n**Wie kann man es nachstellen?**\n\n\n"
                : "**What happened?**\n\n\n**What did you expect?**\n\n\n**How can it be reproduced?**\n\n\n";
        String log = german
                ? "Bitte die Log-Datei anhängen: Hilfe → Log-Ordner öffnen, dann fountainizer.log hierher ziehen."
                : "Please attach the log file: Help → Open log folder, then drag fountainizer.log here.";
        String body = questions + "---\n" + String.join("\n", environment.lines()) + "\n\n" + log + "\n";
        return URI.create(NEW_ISSUE + "?body=" + URLEncoder.encode(body, StandardCharsets.UTF_8).replace("+", "%20"));
    }
}
