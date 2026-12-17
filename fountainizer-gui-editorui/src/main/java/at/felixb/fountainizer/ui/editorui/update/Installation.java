package at.felixb.fountainizer.ui.editorui.update;

import at.felixb.fountainizer.ui.editorui.common.Messages;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Optional;
import java.util.jar.Manifest;

/**
 * The running editor as it was downloaded: its version, when it was built, and which of the downloads it came from.
 * Only an editor whose start script says which download it is looks for newer versions; one started from the build
 * (while developing the editor or a plugin) does not.
 *
 * @param kind    the download: {@code setup}, {@code portable}, {@code appimage}, {@code mac} or {@code minimal}; or
 *                the Linux package, {@code rpm} or {@code deb}, which the package manager updates
 * @param version the version of the editor
 * @param built   when the editor was built; null if not known
 * @param os      the operating system, as {@code os.name} gives it
 * @param arch    the processor, as {@code os.arch} gives it
 */
public record Installation(String kind, Version version, Instant built, String os, String arch) {

    /** The system property in which the start scripts give the download the editor came from. */
    public static final String KIND_PROPERTY = "fountainizer.install";
    /** The entry of the manifest of the editor's jar with the time it was built. */
    public static final String BUILT_ATTRIBUTE = "Fountainizer-Built";

    private static final System.Logger LOG = System.getLogger(Installation.class.getName());
    private static final String SEARCH = "https://nx.felixb.at/service/rest/v1/search/assets/download"
            + "?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version";
    private static final URI WEBSITE = URI.create("https://segreeeen.github.io/fountainizer/");

    /**
     * The running editor; none if it was not started from a download, or its version is not known (it does not
     * run from its jar).
     */
    public static Optional<Installation> current() {
        String kind = System.getProperty(KIND_PROPERTY);
        if (kind == null || kind.isBlank()) {
            return Optional.empty();
        }
        Optional<Manifest> manifest = manifest();
        Optional<Version> version = manifest
                .map(found -> found.getMainAttributes().getValue("Implementation-Version"))
                .flatMap(Version::of);
        Instant built = manifest.map(found -> found.getMainAttributes().getValue(BUILT_ATTRIBUTE))
                .flatMap(Installation::instant).orElse(null);
        return version.map(known -> new Installation(kind.strip(), known, built, System.getProperty("os.name", ""),
                System.getProperty("os.arch", "")));
    }

    /**
     * The address that downloads the newest file of the same kind as this editor, the newest snapshot if
     * {@code snapshot}. The repository searches for the file, so the address does not depend on the version. The
     * downloads on the website, in the language of the editor, if the kind is not known.
     */
    public URI download(boolean snapshot) {
        return download(snapshot, Messages.locale());
    }

    /** The same, with the website in {@code language}: German or English. */
    URI download(boolean snapshot, Locale language) {
        return file(snapshot).map(file -> URI.create(SEARCH + "&prerelease=" + snapshot
                        + "&maven.classifier=" + file.classifier() + "&maven.extension=" + file.extension()))
                .orElse(WEBSITE.resolve((language.getLanguage().equals("de") ? "de/" : "")
                        + (snapshot ? "#snapshot" : "#download")));
    }

    /** Whether the package manager of the system installed the editor, and updates it. */
    public boolean fromPackage() {
        return kind.equals("rpm") || kind.equals("deb");
    }

    /** The command that updates the editor, if the package manager installed it. */
    public Optional<String> upgradeCommand() {
        return Optional.ofNullable(switch (kind) {
            // without --refresh, dnf may keep its list of packages for two days and find nothing new
            case "rpm" -> "sudo dnf upgrade --refresh fountainizer-editor";
            case "deb" -> "sudo apt update && sudo apt install --only-upgrade fountainizer-editor";
            default -> null;
        });
    }

    /**
     * The classifier and extension of the download of this kind, for this system. A release comes for macOS as a disk
     * image as well; a snapshot only as a zip.
     */
    Optional<File> file(boolean snapshot) {
        String mac = arch.toLowerCase(Locale.ROOT).matches("aarch64|arm64") ? "mac-arm64" : "mac-x64";
        String system = os.toLowerCase(Locale.ROOT);
        String platform = system.startsWith("windows") ? "windows-x64"
                : system.startsWith("mac") ? mac
                : "linux-x86_64";
        return Optional.ofNullable(switch (kind) {
            case "setup" -> new File("windows-x64-setup", "exe");
            case "portable" -> new File("windows-x64-portable", "zip");
            case "appimage" -> new File("linux-x86_64", "AppImage");
            case "mac" -> new File(mac, snapshot ? "zip" : "dmg");
            case "minimal" -> new File(platform + "-minimal", "zip");
            default -> null;
        });
    }

    /** A file of the downloads: {@code fountainizer-editor-<version>-<classifier>.<extension>}. */
    record File(String classifier, String extension) {
    }

    private static Optional<Manifest> manifest() {
        try (InputStream in = Installation.class.getModule().getResourceAsStream("META-INF/MANIFEST.MF")) {
            return in == null ? Optional.empty() : Optional.of(new Manifest(in));
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The manifest of the editor could not be read", e);
            return Optional.empty();
        }
    }

    private static Optional<Instant> instant(String text) {
        try {
            return Optional.of(Instant.parse(text.strip()));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
