package at.felixb.fountainizer.ui.editorui.update;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.net.URI;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InstallationTest {

    private static Installation installed(String kind, String os, String arch) {
        return new Installation(kind, Version.of("1.0.0").orElseThrow(), null, os, arch);
    }

    @ParameterizedTest
    @CsvSource({
            "setup,    Windows 11, amd64,   windows-x64-setup.exe",
            "portable, Windows 11, amd64,   windows-x64-portable.zip",
            "appimage, Linux,      amd64,   linux-x86_64.AppImage",
            "mac,      Mac OS X,   aarch64, mac-arm64.dmg",
            "mac,      Mac OS X,   x86_64,  mac-x64.dmg",
            "minimal,  Windows 10, amd64,   windows-x64-minimal.zip",
            "minimal,  Linux,      amd64,   linux-x86_64-minimal.zip",
            "minimal,  Mac OS X,   aarch64, mac-arm64-minimal.zip",
    })
    void theDownloadIsOfTheSameKind(String kind, String os, String arch, String file) {
        Installation.File download = installed(kind, os, arch).file(false).orElseThrow();
        assertEquals(file, download.classifier() + "." + download.extension());
    }

    @Test
    void aSnapshotForMacIsAZip() {
        Installation.File download = installed("mac", "Mac OS X", "aarch64").file(true).orElseThrow();
        assertEquals("mac-arm64.zip", download.classifier() + "." + download.extension());
    }

    @Test
    void theRepositorySearchesForTheNewestFile() {
        URI release = installed("appimage", "Linux", "amd64").download(false, Locale.ENGLISH);
        assertEquals("https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer"
                + "&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false"
                + "&maven.classifier=linux-x86_64&maven.extension=AppImage", release.toString());
        URI snapshot = installed("appimage", "Linux", "amd64").download(true, Locale.ENGLISH);
        assertTrue(snapshot.toString().contains("&prerelease=true&"), snapshot.toString());
    }

    @Test
    void aPackageIsUpdatedByThePackageManager() {
        assertEquals("sudo dnf upgrade --refresh fountainizer-editor",
                installed("rpm", "Linux", "amd64").upgradeCommand().orElseThrow());
        assertTrue(installed("deb", "Linux", "amd64").upgradeCommand().orElseThrow().startsWith("sudo apt update"));
        assertTrue(installed("deb", "Linux", "amd64").fromPackage());
        assertTrue(installed("appimage", "Linux", "amd64").upgradeCommand().isEmpty());
    }

    @Test
    void anUnknownKindGoesToTheWebsiteInTheLanguageOfTheEditor() {
        Installation unknown = installed("other", "Linux", "amd64");
        assertEquals("https://segreeeen.github.io/fountainizer/#download",
                unknown.download(false, Locale.ENGLISH).toString());
        assertEquals("https://segreeeen.github.io/fountainizer/de/#download",
                unknown.download(false, Locale.GERMAN).toString());
        assertEquals("https://segreeeen.github.io/fountainizer/de/#snapshot",
                unknown.download(true, Locale.GERMANY).toString());
    }
}
