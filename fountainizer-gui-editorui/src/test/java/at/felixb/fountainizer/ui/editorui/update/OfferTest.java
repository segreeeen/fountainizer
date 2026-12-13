package at.felixb.fountainizer.ui.editorui.update;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OfferTest {

    private static final Instant BUILT = Instant.parse("2026-12-13T17:20:00Z");

    private static Version v(String text) {
        return Version.of(text).orElseThrow();
    }

    private static Installation running(String version) {
        return new Installation("appimage", v(version), BUILT, "Linux", "amd64");
    }

    private static Repository.Found found(String release, String snapshot, Instant published) {
        return new Repository.Found(Version.of(release),
                Version.of(snapshot).map(version -> new Repository.Snapshot(version, published)));
    }

    @Test
    void aNewerReleaseIsOffered() {
        Offer offer = Offer.of(running("1.0.0"), found("1.0.1", null, null), false).orElseThrow();
        assertEquals("1.0.1", offer.version().text());
        assertEquals("1.0.1", offer.name());
        assertTrue(offer.download().toString().contains("prerelease=false"));
    }

    @Test
    void theSameReleaseIsNotOffered() {
        assertTrue(Offer.of(running("1.0.0"), found("1.0.0", null, null), true).isEmpty());
    }

    @Test
    void snapshotsOnlyIfWanted() {
        Repository.Found found = found("1.0.0", "1.0.1-SNAPSHOT", BUILT);
        assertTrue(Offer.of(running("1.0.0"), found, false).isEmpty());
        Offer offer = Offer.of(running("1.0.0"), found, true).orElseThrow();
        assertTrue(offer.snapshot());
        assertEquals("1.0.1-SNAPSHOT@2026-12-13T17:20:00Z", offer.name());
        assertTrue(offer.download().toString().contains("prerelease=true"));
    }

    @Test
    void theSameSnapshotCountsAsNewerOnlyWhenPublishedWellAfterTheBuild() {
        assertTrue(Offer.of(running("1.0.1-SNAPSHOT"),
                found("1.0.0", "1.0.1-SNAPSHOT", BUILT.plusSeconds(300)), true).isEmpty());
        assertTrue(Offer.of(running("1.0.1-SNAPSHOT"),
                found("1.0.0", "1.0.1-SNAPSHOT", BUILT.plus(Offer.UPLOAD_TIME).plusSeconds(60)), true).isPresent());
    }

    @Test
    void anEditorFromAPackageGetsReleasesOnly() {
        Installation packaged = new Installation("rpm", v("1.0.0"), BUILT, "Linux", "amd64");
        assertTrue(Offer.of(packaged, found("1.0.0", "1.0.1-SNAPSHOT", BUILT), true).isEmpty());
        assertEquals("1.0.1", Offer.of(packaged, found("1.0.1", "1.0.2-SNAPSHOT", BUILT), true)
                .orElseThrow().version().text());
    }

    @Test
    void theReleaseOfARunningSnapshotIsOfferedEvenWithoutSnapshots() {
        Offer offer = Offer.of(running("1.0.1-SNAPSHOT"), found("1.0.1", "1.0.2-SNAPSHOT", BUILT), false)
                .orElseThrow();
        assertEquals("1.0.1", offer.version().text());
    }

    @Test
    void theMetadataGivesTheNewestVersionsAndTheTimeOfTheSnapshot() throws IOException {
        var versions = Repository.parse("""
                <metadata><groupId>at.felixb</groupId><artifactId>fountainizer-editor</artifactId><versioning>
                <release>1.0.0</release><versions><version>1.0.0-SNAPSHOT</version><version>1.0.0</version>
                <version>1.0.1-SNAPSHOT</version><version>0.9.10</version></versions></versioning></metadata>
                """.getBytes(StandardCharsets.UTF_8));
        assertEquals(Optional.of(v("1.0.0")), Repository.newest(versions, false));
        assertEquals(Optional.of(v("1.0.1-SNAPSHOT")), Repository.newest(versions, true));
        assertEquals(Optional.of(Instant.parse("2026-12-13T17:25:23Z")), Repository.snapshotTime("20261213.172523"));
    }

    @Test
    void metadataWithADoctypeIsRefused() {
        byte[] xml = "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><metadata>&e;</metadata>"
                .getBytes(StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertThrows(IOException.class, () -> Repository.parse(xml));
    }
}
