package at.felixb.fountainizer.ui.editorui.help;

import at.felixb.fountainizer.ui.editorui.update.Installation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * What a report of a problem needs to know about the running editor: its version and installation, the system, Java,
 * the language and the plugins. The same lines begin every start in the log.
 *
 * @param version      the version of the editor; "development" when it does not run from a download
 * @param installation how it was installed: setup, portable, appimage, mac, rpm, deb or minimal; empty if not known
 * @param system       name, version and architecture of the operating system
 * @param java         version and vendor of Java
 * @param language     the language of the editor
 * @param plugins      the plugins that run, each with its version
 */
public record Environment(String version, String installation, String system, String java, String language,
                          List<String> plugins) {

    public Environment {
        plugins = List.copyOf(plugins);
    }

    /** The running editor, in {@code language}, with these plugins. */
    public static Environment current(Optional<Installation> installed, Locale language, List<String> plugins) {
        return new Environment(
                installed.map(running -> running.version().text()).orElse("development"),
                installed.map(Installation::kind).orElse(""),
                System.getProperty("os.name", "") + " " + System.getProperty("os.version", "") + " "
                        + System.getProperty("os.arch", ""),
                System.getProperty("java.version", "") + " (" + System.getProperty("java.vendor", "") + ")",
                language.toLanguageTag(),
                plugins);
    }

    /**
     * The lines that begin every start in the log: all but the plugins, which start later and write their own line
     * when they do.
     */
    public List<String> header() {
        List<String> lines = new ArrayList<>(lines());
        lines.removeLast();
        return lines;
    }

    /** As lines of text, for a report. */
    public List<String> lines() {
        List<String> lines = new ArrayList<>();
        lines.add("Fountainizer " + version + (installation.isEmpty() ? "" : " (" + installation + ")"));
        lines.add("System: " + system.strip());
        lines.add("Java: " + java);
        lines.add("Language: " + language);
        lines.add("Plugins: " + (plugins.isEmpty() ? "none" : String.join(", ", plugins)));
        return lines;
    }
}
