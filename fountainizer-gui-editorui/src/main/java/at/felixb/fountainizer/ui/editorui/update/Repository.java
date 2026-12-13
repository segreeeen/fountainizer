package at.felixb.fountainizer.ui.editorui.update;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * The public repository the editor is downloaded from: which versions of the editor it has. It is asked for two
 * small files, the list of the versions and, for the newest snapshot, when it was published; nothing is sent but
 * the address.
 */
public final class Repository {

    private static final URI EDITOR = URI.create(
            "https://nx.felixb.at/repository/fountainizer/at/felixb/fountainizer-editor/");
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    /** How a snapshot gives the time it was published, in UTC: {@code 20261213.172523}. */
    private static final DateTimeFormatter SNAPSHOT_TIME = DateTimeFormatter.ofPattern("yyyyMMdd.HHmmss");

    private Repository() {
    }

    /**
     * What the repository has now.
     *
     * @throws IOException if it cannot be asked or does not answer as expected
     */
    public static Found ask() throws IOException {
        Document versions = metadata(EDITOR.resolve("maven-metadata.xml"));
        Optional<Version> release = newest(versions, false);
        Optional<Version> snapshotVersion = newest(versions, true);
        Optional<Snapshot> snapshot = Optional.empty();
        if (snapshotVersion.isPresent()) {
            Document published = metadata(EDITOR.resolve(snapshotVersion.get().text() + "/maven-metadata.xml"));
            snapshot = text(published, "timestamp").flatMap(Repository::snapshotTime)
                    .map(time -> new Snapshot(snapshotVersion.get(), time));
        }
        return new Found(release, snapshot);
    }

    /**
     * The newest versions in the repository.
     *
     * @param release  the newest release
     * @param snapshot the newest snapshot, with the time it was published
     */
    public record Found(Optional<Version> release, Optional<Snapshot> snapshot) {
    }

    /** A snapshot, published at {@code published}. */
    public record Snapshot(Version version, Instant published) {
    }

    /** The newest of the versions listed in {@code metadata}: of the snapshots, or of the releases. */
    static Optional<Version> newest(Document metadata, boolean snapshots) {
        NodeList versions = metadata.getElementsByTagName("version");
        return IntStream.range(0, versions.getLength())
                .mapToObj(i -> Version.of(versions.item(i).getTextContent()))
                .flatMap(Optional::stream)
                .filter(version -> version.snapshot() == snapshots)
                .max(Comparator.naturalOrder());
    }

    static Optional<Instant> snapshotTime(String text) {
        try {
            return Optional.of(LocalDateTime.parse(text.strip(), SNAPSHOT_TIME).toInstant(ZoneOffset.UTC));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    static Optional<String> text(Document metadata, String element) {
        NodeList found = metadata.getElementsByTagName(element);
        return found.getLength() == 0 ? Optional.empty() : Optional.of(found.item(0).getTextContent());
    }

    private static Document metadata(URI address) throws IOException {
        return parse(read(address));
    }

    /** The XML of a metadata file; it may not refer to other files. */
    static Document parse(byte[] xml) throws IOException {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
        } catch (ParserConfigurationException | SAXException e) {
            throw new IOException("Not the metadata of a repository", e);
        }
    }

    private static byte[] read(URI address) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) address.toURL().openConnection();
        connection.setConnectTimeout((int) TIMEOUT.toMillis());
        connection.setReadTimeout((int) TIMEOUT.toMillis());
        connection.setRequestProperty("User-Agent", "Fountainizer");
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException(address + " answered " + status);
            }
            try (InputStream in = connection.getInputStream()) {
                return in.readNBytes(1 << 20);
            }
        } finally {
            connection.disconnect();
        }
    }
}
