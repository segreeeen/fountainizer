# Fountainizer

**A free editor for screenplays and audio dramas written in [Fountain](https://fountain.io/).** Write in plain text,
see the formatted script next to it as you type, and export it as PDF or HTML.

## Download

| | Recommended | Without installing | For an installed Java 25 |
|---|---|---|---|
| **Windows** (x64) | [Installer (.exe)][win-setup] | [Portable (.zip)][win-portable] | [Minimal (.zip)][win-minimal] |
| **Linux** (x86_64) | [AppImage][linux] | – | [Minimal (.zip)][linux-minimal] |
| **macOS** (Apple Silicon) | [Disk image (.dmg)][mac-arm-dmg] | [App (.zip)][mac-arm] | [Minimal (.zip)][mac-arm-minimal] |
| **macOS** (Intel) | [Disk image (.dmg)][mac-x64-dmg] | [App (.zip)][mac-x64] | [Minimal (.zip)][mac-x64-minimal] |

The installer, the AppImage, the disk images and the apps bring their own Java; nothing else is needed. The minimal downloads are
smaller and run with a Java 25 that is already on the computer (`JAVA_HOME`, or `java` on the `PATH`).

The links always give the latest release. The newest state of development, less tested, is on the
[website](https://segreeeen.github.io/fountainizer/#snapshot).

<details>
<summary>First start on Windows, macOS and Linux</summary>

The downloads are not signed, so the operating system asks once before it starts them.

- **Windows:** SmartScreen says the app is not trusted. Click *More info → Run anyway*. On computers with
  *Smart App Control* switched on, Windows may block parts of the app the first time; start it a second time.
- **macOS:** open the disk image and drag the app into *Applications* (or unzip the app), then open it with a right
  click → *Open*. On newer macOS versions, go to *System Settings →
  Privacy & Security* and click *Open Anyway*. The macOS versions have not been tested on a Mac yet; reports are
  welcome.
- **Linux:** make the AppImage executable (`chmod +x Fountainizer-Editor-*.AppImage`) and start it. On the first start
  it adds itself to the application menu.

The portable version for Windows keeps everything in a folder `data` next to it (settings, backups, plugins) and
writes nothing to the user's folders or the registry, so it can run from a USB stick.
</details>

All files, including older versions, are in the [download repository](https://nx.felixb.at/service/rest/repository/browse/fountainizer/at/felixb/fountainizer-editor/).

## What it does

Fountain is a simple way to write screenplays in plain text: `INT. KITCHEN - NIGHT` is a scene heading, a name in
capitals is the character who speaks, and the text under it is what they say. Fountainizer reads that text and
lays it out as a script.

- **Live preview** of the formatted script next to the text, as HTML or as the PDF pages that will be printed. Editor
  and preview scroll together; a click in the preview jumps to the line in the editor.
- **Screenplay layout in the editor**, syntax highlighting and take numbers in front of every line of dialogue.
- **Script details:** the scenes and characters of the script, with filters, notes, and the number of takes of each
  character. Characters can be renamed and merged, and names that look like a typo ("EDWRAD" next to "EDWARD") are
  pointed out.
- **Writing help:** completion of character names, Enter starts the next element, lines and takes can be moved,
  find and replace.
- **Export** to PDF and HTML, with title page, character page, take and page numbers, and one character highlighted
  for an actor's copy. Paper size, page templates and margins can be set.
- **Nothing gets lost:** every change is backed up every few seconds, older versions are kept, and the open scripts
  come back after a restart.
- **Your workspace:** tabs and several windows, panels to dock anywhere, color palettes from light to dark, own
  shortcuts. German or English, depending on the system.
- **Plugins** add actions, views, export formats and more (see below).

The text always stays plain Fountain. Fountainizer adds a few things that Fountain itself does not have, such as
options for the export and details about the characters; they are kept in a comment block at the end of the script,
so every other Fountain program can still read the file.

## Plugins

Plugins are JAR files that are installed in the editor under *Settings → Plugins*. They are written in Java against
the plugin API, which builds the user interface from ready-made building blocks, so a plugin cannot break the editor.

The API, the editor and a Gradle plugin that builds, checks and starts a plugin are in the same repository as the
downloads:

```groovy
// settings.gradle
pluginManagement {
    repositories {
        maven { url = uri('https://nx.felixb.at/repository/fountainizer/') }
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositories {
        maven { url = uri('https://nx.felixb.at/repository/fountainizer/') }
        mavenCentral()
    }
}

// build.gradle
plugins {
    id 'at.felixb.fountainizer.plugin' version '2.0.2'
}
```

`./gradlew build` builds the plugin, `./gradlew runFountainizer` starts the editor with it. The
[guide for plugin authors](docs/plugins/GUIDE.md) walks through a first plugin step by step;
[fountainizer-plugin-example](fountainizer-plugin-example) is a complete plugin to copy from.

## Building from source

You need Java 25. Gradle downloads everything else.

```
./gradlew :fountainizer-gui-editorui:run      # start the editor
./gradlew check                               # build everything and run the tests
./gradlew :fountainizer-gui-editorui:export   # build the downloads into fountainizer-gui-editorui/build/export
```

Building the Windows installer needs NSIS (`makensis`) on the `PATH`.

The main modules:

| Module | What it is |
|---|---|
| `fountainizer-api` | the shared types: options, parser and printer interfaces |
| `fountainizer-parser-fountain` | reads Fountain text |
| `fountainizer-printer-pdf`, `fountainizer-printer-html` | lay out the script as PDF and HTML |
| `fountainizer-gui-editorui` | the editor |
| `fountainizer-plugin-api`, `fountainizer-plugin-api-fx` | the API for plugins |
| `fountainizer-gradle-plugin` | the Gradle plugin for plugin authors |
| `fountainizer-plugin-example` | an example plugin |

## License

Fountainizer is free software under the [GNU General Public License, version 2](LICENSE).

## Authors and credits

Fountainizer is the work of Felix Batusic.

Thanks to Thomas Sulzbacher, who wrote the user interface of the first versions.

The icon was designed by Boris Baumann, thank you!

The printing is done with PDFBox, and a huge part of the printing is based on code by Lukas Theis, which he
contributed to an old project (THANK YOU!!!).

[win-setup]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=windows-x64-setup&maven.extension=exe
[win-portable]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=windows-x64-portable&maven.extension=zip
[win-minimal]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=windows-x64-minimal&maven.extension=zip
[linux]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=linux-x86_64&maven.extension=AppImage
[linux-minimal]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=linux-x86_64-minimal&maven.extension=zip
[mac-arm-dmg]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=mac-arm64&maven.extension=dmg
[mac-x64-dmg]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=mac-x64&maven.extension=dmg
[mac-arm]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=mac-arm64&maven.extension=zip
[mac-arm-minimal]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=mac-arm64-minimal&maven.extension=zip
[mac-x64]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=mac-x64&maven.extension=zip
[mac-x64-minimal]: https://nx.felixb.at/service/rest/v1/search/assets/download?repository=fountainizer&group=at.felixb&name=fountainizer-editor&sort=version&prerelease=false&maven.classifier=mac-x64-minimal&maven.extension=zip
