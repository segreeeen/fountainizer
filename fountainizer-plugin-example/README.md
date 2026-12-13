# Example plugin “Geräusche”

A plugin for the Fountainizer editor and a template for your own: sounds and music for radio plays.

- Lines that start with `GERÄUSCH:` or `MUSIK:` are sounds and music: indented and printed in italics.
- The title page knows the key `Sprecher:`.
- The script details have a list of all sounds and music; a click jumps to the line.
- “Geräusch einfügen” (Ctrl+Alt+G, Cmd+Alt+G on a Mac) adds a line for a sound.
- A sound or music without a description gets a wavy line.
- The settings have a tab “Geräusche” with the prefixes of the lines.

## Build

The Gradle plugin, the plugin API and the editor come from the Fountainizer repository
(`https://nx.felixb.at/repository/fountainizer/`), or from Maven Local after `./gradlew publishToMavenLocal` in the
Fountainizer repository. In this folder:

```
gradle build            # build/libs/sounds-1.0.0.jar, checked as the editor will
gradle runFountainizer  # starts the editor with the plugin
```

Install the JAR in the editor under Settings → Plugins → “Installieren …”.

## Writing your own

The guide for plugin authors explains this plugin step by step: `docs/plugins/GUIDE.md` in the Fountainizer
repository. The Javadoc of the plugin API describes every class; each package starts with an
introduction and an example.
