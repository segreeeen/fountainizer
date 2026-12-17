# Writing plugins for Fountainizer

This guide shows how to build a plugin for the Fountainizer editor. It assumes you know Java, but neither JavaFX nor
anything about the editor. Two examples carry it: a small **word count**, which is entirely in this guide, and the
example plugin **"Sounds"** in `fountainizer-plugin-example`, which you can copy as a template.

The details of every class are in the Javadoc of the plugin API; each package there starts with a short introduction
and an example.

## 1. What a plugin can do

A plugin is a JAR file that is installed in the editor under *Settings → Plugins*. It can:

- offer **actions**: entries in menus, buttons in the toolbar, shortcuts.
- show **views**: as a tab in the script details (next to scenes, characters and notes) or as a pane of its own.
- show a short text in the **bar below the editor**.
- have a **tab in the settings** and store settings, including passwords and keys.
- **extend** the Fountain format: its own kinds of lines, its own entries on the title page.
- **mark** places in the text, for example with a wavy line and a tooltip.
- **read and change** scripts, in a way that never gets in the way of what the user is typing.
- offer its own **export formats**.
- show **dialogs**, questions, notices and progress.

A plugin builds its user interface from **building blocks** (texts, fields, lists, tables, a canvas …), not with
JavaFX. The editor turns them into the user interface in every window, in its own look and in every color palette,
and keeps them up to date. A plugin cannot reach the insides of the editor, so it cannot break it either.

### Permissions

Whatever goes beyond the usual, a plugin names in its permissions. The editor shows them when the plugin is
installed, and the user has to agree.

| Permission | What for | Enforced? |
|---|---|---|
| `native` | loading native code, for example speech recognition | yes |
| `javafx` | its own JavaFX user interface in slots | yes |
| `web` | its own web pages with HTML and JavaScript (building block `Web`) | yes |
| `network` | connections to the network | no, only shown |
| `microphone` | recording sound | no, only shown |
| `files` | reading or writing files outside its own data folder | no, only shown |
| `edit` | changing the text of scripts | no, only shown |

"Only shown" means: the user sees what the plugin intends to do. An honest plugin names everything it does.

## 2. Setting up

### What you need

- Java 25 and Gradle.
- Nothing else: the Gradle plugin for Fountainizer plugins, the plugin API and the editor come from the
  Fountainizer repository at `https://nx.felixb.at/repository/fountainizer/`, which anyone can read.

### The project

A plugin is an ordinary Gradle project with three files that matter.

**`settings.gradle`** gets the Gradle plugin and the API from the Fountainizer repository:

```groovy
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

rootProject.name = 'words'
```

**`build.gradle`** says what the plugin tells about itself:

```groovy
plugins {
    id 'at.felixb.fountainizer.plugin' version '2.0.3'
}

version = '1.0.0'

fountainizerPlugin {
    id = 'at.example.words'          // unique: lower-case letters, digits, dots, hyphens
    name = 'Word count'              // its name in the editor
    author = 'Jane Doe'
    description = 'Shows the words of the script below the editor'
    website = 'https://example.org'  // optional
    permissions = []                 // for example ['network', 'edit']
}
```

The Gradle plugin adds the plugin API (`compileOnly`, because the editor brings it along), writes these details into
the JAR and checks the JAR the way the editor checks it.

**`src/main/java/module-info.java`**: a plugin is a Java module, and the editor finds it as a service:

```java
module at.example.words {
    requires fountainizer.plugin.api; // brings fountainizer.api with the types of the parser

    provides at.felixb.fountainizer.plugin.Plugin with at.example.words.WordCountPlugin;
}
```

### Building and trying it out

```
gradle build            # build/libs/words-1.0.0.jar, checked as in the editor
gradle runFountainizer  # starts the editor with the plugin
```

`gradle build` fails with a clear message when something is wrong: an invalid id, an unknown permission, a missing
`provides`, classes of the API in the JAR, a module the editor does not have, or JavaFX without the permission
`javafx`. If a plugin needs a library, it goes into the dependencies (`implementation`); it is then packed into the
JAR.

`gradle runFountainizer` starts the editor with the plugin, without installing it. The editor keeps its settings in a
folder of its own for this; your own installation stays untouched.

To install: *Settings → Plugins → Install …* and choose the JAR.

## 3. The first plugin: word count

The word count shows below the editor how many words the dialogue and action of the selected script have. When you
switch tabs or type, the number follows.

```java
package at.example.words;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.plugin.Plugin;
import at.felixb.fountainizer.plugin.PluginContext;
import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.ui.StatusItem;

public final class WordCountPlugin implements Plugin {

    @Override
    public void start(PluginContext context) {
        // source: the result of the parser for the selected script; empty when no script is open
        // computation: from it the text "1234 words"
        Value<String> words = context.scripts().selectedParserResult()
                .map(result -> result.map(parsed -> count(parsed) + " words").orElse(""));

        // display: the bar below the editor shows the text and follows it
        context.ui().addStatusItem(StatusItem.builder("words")
                .showText(words)
                .visibleWhen(words.map(text -> !text.isEmpty()))
                .build());
    }

    /** The words in dialogue and action. */
    static int count(ParserResult parsed) {
        int words = 0;
        for (Line line : parsed.content()) {
            if (line.getLineType() == LineType.DIALOGUE || line.getLineType() == LineType.ACTION) {
                String text = line.getText().strip();
                if (!text.isEmpty()) {
                    words += text.split("\\s+").length;
                }
            }
        }
        return words;
    }
}
```

That is the whole plugin. Three things about it hold for every plugin.

**`start` registers everything.** The editor calls `start` once and passes the `PluginContext`. Everything goes
through it: `actions()`, `ui()`, `scripts()`, `parsing()`, `exports()`, `settings()`, `messages()` and more. After
that, the plugin has nothing more to do: the editor makes sure the bar is in every window, including windows that open
later.

**Source, computation, display.** A plugin never writes into the user interface itself. It describes *where* a value
comes from (a source such as `selectedParserResult()`), *what becomes of it* (`map`) and *where it appears* (a
building block such as `StatusItem`). When the source changes, the editor computes again and shows the result
everywhere. Such a value is a `Value`; more about it in section 4.

**Everything runs on the plugin's thread.** `start` and the computation in `map` run on the plugin's own thread, never
on the thread of the user interface. Even a slow computation does not hold up the editor.

Whatever a plugin registers returns a `Registration`. `close()` takes it away again. A plugin that, like the word
count, registers everything at the start and keeps it does not need that.

## 4. Basic concepts

### The plugin's thread

Every plugin has a thread of its own. All calls from the editor into the plugin arrive there, one after the other:
`start`, actions, events, computations. So a plugin needs no synchronization, as long as it starts no threads of its
own.

- **Long work** (network, files, recognition) belongs in `context.background()`. Otherwise the plugin's actions wait
  until it is done.
- **Back to its own thread** a plugin gets with `context.pluginThread()`, for example with messages that a library
  delivers on its own thread.
- **Calls into the editor** may come from any thread. Whatever needs an answer, such as a dialog, returns a
  `CompletableFuture` that is completed on the plugin's thread.
- **Exception:** parser extensions and markers run where the parsing happens, in the background. They may only use
  immutable data.

```java
context.background().execute(() -> {
    String answer = download();                      // takes a while, but blocks only the background
    context.pluginThread().execute(() -> result.set(answer));
});
```

### Values: `Value` and `Variable`

A `Value<T>` is a value that can change, and building blocks follow it. There are three kinds:

- **Sources of the editor**, for example `scripts().selectedScript()` and `scripts().selectedParserResult()`.
- **Settings**: `settings().booleanSetting("visible", true)` gives a `Variable<Boolean>` that the editor stores.
- **Your own variables**: `context.createVariable(initialValue)`. The plugin changes them with `set`, and the display
  follows.

`map` turns one value into another. `flatMap` follows a value that another one selects. With `onChange` the plugin
itself learns about changes.

```java
Variable<Boolean> loud = context.createVariable(false);
Value<String> label = loud.map(on -> on ? "Loud" : "Quiet");
```

Building blocks *show* values. What the user enters, the building block writes into a `Variable`: a `TextField` into
a `Variable<String>`, a `Checkbox` into a `Variable<Boolean>`.

### Reading and changing scripts

`context.scripts()` knows the open scripts: `all()`, `focused()`, `selectedScript()`. A `ScriptHandle` reads from any
thread: `text()`, `parsed()`, `outline()` (scenes and characters as ready-made data), `cursor()`, `selection()`,
`characterDetails()`, `scriptOptions()`.

Whoever changes the text names the **version** of the text that their positions refer to. If the user has typed in
the meantime, the editor rejects the change instead of putting it in the wrong place. The plugin learns about it and
can compute again.

```java
context.scripts().focused().ifPresent(script -> {
    Snapshot now = script.snapshot();                // text, version and cursor that belong together
    script.edit(now.version(), TextEdit.insert(now.cursor(), "(Pause) "))
            .thenAccept(done -> {
                if (!done) {
                    // the text has changed in the meantime; nothing happened
                }
            });
});
```

Every change is one step for *Undo*, like the user's typing. For inserting at the cursor there is the short form
`insertAtCursor(text)`. A plugin that changes text names the permission `edit`.

### Texts in several languages

The texts of a plugin are in `src/main/resources/messages.properties` (English) and next to it, for example, in
`messages_de.properties` (German). The editor picks them by its language, and the plugin reads them with
`context.messages().getString("key")`.

### When something goes wrong

Every call into a plugin is guarded. An exception shows a notice ("The plugin “X” had an error: …"), and the editor
keeps running. If `start` fails, the plugin stays off for this session. A parser extension that throws an exception
is switched off for the session.

## 5. The example "Sounds"

The example plugin in `fountainizer-plugin-example` is meant for audio dramas. In the editor it is called
"Geräusche", and its lines start with German prefixes by default (they can be changed in its settings):

- Lines that start with `GERÄUSCH:` (sound) or `MUSIK:` (music) are sounds and music: printed indented and in italics.
- The title page knows the entry `Sprecher:` (narrator).
- The script details have a list of all sounds; a click jumps to the line.
- "Insert sound" (Ctrl+Alt+G) inserts a line.
- A sound without a description gets a wavy line.
- A tab in the settings changes the prefixes.

Every part is in a class of its own. The excerpts here are shortened.

### The entry point: `SoundsPlugin`

```java
@Override
public void start(PluginContext context) {
    this.context = context;
    SoundSettings settings = new SoundSettings(context);
    useLines(settings.lines());
    settings.start(this::useLines);                  // new prefixes: a new parser extension

    context.parsing().addMarker(new EmptySounds(context.messages()));
    new SoundList(context).start();
    Place menu = context.ui().addMenu("sounds", context.messages().getString("menu.sounds"));
    new InsertSound(context, () -> lines).start(menu);
}
```

### Own kinds of lines: `SoundLines`

A parser extension teaches the parser new kinds of lines. A **line type** (`CustomLineType`) says how the line is
printed. Its id starts with the id of the plugin, so it does not clash with other plugins. A **rule** (`lineRule`)
says which lines belong to it. The editor builds both: `parsing().lineType(…)` and `parsing().extension(…)` give
builders, and a rule answers with `line.match(…)`.

```java
static final String SOUND_ID = "at.example.sounds.sound";

ParserExtension extension(Parsing parsing) {
    CustomLineType sound = parsing.lineType(SOUND_ID, "Geräusch")
            .spacing(108, 0, 12, 0, PageLayout.Alignment.LEFT)
            .italic()
            .build();
    CustomLineType music = …; // the same for music
    return parsing.extension("at.example.sounds")
            .lineType(sound)
            .lineType(music)
            // asked before the built-in kinds: "MUSIK:" on its own would otherwise be a transition
            .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> test(line, sound, music))
            .titlePageField("Sprecher", TitlePageField.Place.CENTERED)
            .build();
}

Optional<Match> test(LineContext line, CustomLineType sound, CustomLineType music) {
    if (line.text().startsWith(soundPrefix)) {
        return Optional.of(line.match(sound, soundPrefix.length())); // the prefix is not printed
    }
    // … the same for music
    return Optional.empty();
}
```

The extension is registered together with the colors in which the editor shows the lines, by the ids of the line
types. Palette colors such as `Color.TRANSITION` fit every palette:

```java
extension = context.parsing().addExtension(newLines.extension(context.parsing()),
        Map.of(SOUND_ID, Color.TRANSITION, MUSIC_ID, Color.CHARACTER));
```

Whether a parsed line is a sound, the plugin tells by the id of its type:
`line.getCustomType().map(CustomLineType::id).filter(SOUND_ID::equals).isPresent()`.

The rule runs in the background, where the parsing happens. That is why `SoundLines` is an immutable record. When the
prefixes change, the plugin closes the old registration and registers a new extension. The editor then parses all
open scripts again.

As soon as the extension recognizes something in a script, the editor records the plugin in the block
`/* Fountainizer */` at the end of the script. If someone opens the script without the plugin, a notice appears above
the editor. The lines then appear as action, and the text stays unchanged; with the plugin, the script looks as before
again.

### A list in the script details: `SoundList`

The list follows the result of the parser for the selected script, like the word count. Every entry jumps to its line
with `withLine`:

```java
Value<List<Item>> items = context.scripts().selectedParserResult()
        .map(result -> result.map(this::items).orElse(List.of()));
context.ui().addDetailsView(View.builder("sounds")
        .setName(messages.getString("view.sounds"))
        .setIcon(SoundsPlugin.ICON)
        .showComponent(ItemList.of(items).withPlaceholder(messages.getString("view.empty")))
        .build());

// in items(…), for every line that is a sound:
items.add(Item.of(text)
        .withDetail(kind + " · " + scene)
        .withColor(Color.TRANSITION)
        .withLine(line.getLineNr()));
```

An `ItemList` looks like the list of scenes, with a filter field and keyboard control. An icon (`Icon`) consists of a
few SVG paths on 16 × 16 pixels, each in a role that the editor colors:

```java
static final Icon ICON = Icon.of(
        Icon.frame("M2.5 6h3l4-3v10l-4-3h-3z"),      // outline in the color of the text
        Icon.accent("M11.5 5.5c1.3 1.4 1.3 3.6 0 5"), // highlighted in the accent color
        Icon.line("M13 3.5c2.3 2.5 2.3 6.5 0 9"));   // strokes in the color of the text
```

### An action: `InsertSound`

```java
context.actions().register(Action.builder("insert-sound")
        .setName(context.messages().getString("action.insert"))
        .setIcon(SoundsPlugin.ICON)
        .setDefaultShortcut(Shortcut.of(Key.G, Modifier.SHORTCUT, Modifier.ALT))
        .showIn(menu, Place.TOOLBAR, Place.EDITOR_CONTEXT_MENU)
        .enabledWhen(action -> action.hasScript())
        .onRun(action -> context.scripts().focused().ifPresent(this::insert))
        .build());
```

- `Modifier.SHORTCUT` is Ctrl, Cmd on the Mac. A shortcut with a letter or digit needs `SHORTCUT` or `ALT`, so it
  does not get in the way of typing; only function keys may stand alone.
- The user can change the shortcut in the settings. If the default shortcut is already taken, the action gets none,
  and the editor shows a notice.
- An action is always in a menu of the menu bar as well; if you name none, it goes into the menu "Plugins".

`insert` changes the text with a version, as shown in section 4, and then sets the cursor with `select`.

### Marks: `EmptySounds`

After every parse, a `Marker` gets the text and the result and returns marks. They replace the ones it returned for
this script before:

```java
private static final MarkStyle STYLE = MarkStyle.wavy(Color.hex("#e08a00"));

@Override
public List<Mark> marks(String text, ParserResult parsed) {
    List<Mark> marks = new ArrayList<>();
    for (Line line : parsed.content()) {
        if (SoundLines.isSound(line) && line.getText().isBlank()) {
            int from = /* start of the line in the text */;
            int to = /* end of the line */;
            marks.add(Mark.of(from, to, STYLE, messages.getString("mark.emptySound")));
        }
    }
    return marks;
}
```

Like parser extensions, markers run in the background.

### Settings: `SoundSettings`

A setting is a `Variable` that the editor stores. A `Form` shows settings with labels, like the tabs of the editor.
Input only takes effect when the user presses OK; Cancel leaves everything as it was.

```java
Variable<String> soundPrefix = context.settings().stringSetting("prefix.sound", "GERÄUSCH:");

context.ui().addSettingsTab(messages.getString("settings.tab"), Form.builder()
        .addHeading(messages.getString("settings.heading"))
        .addExplanation(messages.getString("settings.explanation"))
        .add(messages.getString("settings.sound"), TextField.of(soundPrefix).withPrompt("GERÄUSCH:"))
        .build());

soundPrefix.onChange(prefix -> changed.accept(lines()));
```

Passwords and keys do not belong in the settings but in `context.secrets()`. A `SecretField` in a form writes there.

## 6. Building blocks at a glance

Every building block is immutable; methods named `with…` return a changed copy.

| Building block | What for |
|---|---|
| `Column`, `Row`, `Grid` | arranging below each other, side by side, in a grid |
| `Scroll`, `Tabs`, `Section`, `Split` | scrolling, tabs, collapsible, two parts with a movable border |
| `Text` | text, also as a heading, faint, warning or error |
| `Icon`, `Dot`, `Image` | icon, colored dot, image |
| `Level`, `Progress` | level (for example volume), progress |
| `Separator`, `Link` | dividing line, link that opens in the browser |
| `Button` | button that runs code or starts an action |
| `TextField`, `TextArea`, `NumberField`, `Slider` | input of text and numbers |
| `Checkbox`, `Toggle`, `ChoiceField` | on/off, choice from a list |
| `FileField`, `FolderField`, `SecretField` | file, folder, secret value |
| `Form` | settings with labels, like the tabs of the editor |
| `ItemList` | list like the scenes, with a filter and actions on right click |
| `Table` | table with columns |
| `Canvas` | drawing area for your own things, with mouse and keyboard |
| `Web` | web page with HTML and JavaScript (permission `web`) |

Where building blocks appear:

- `ui().addDetailsView(view)`: as a tab in the script details.
- `ui().addPane(view)`: as a pane of its own.
- `ui().addSettingsTab(name, component)`: as a tab in the settings.
- `ui().showDialog(title, component)`: in a dialog.

Questions and notices need no building blocks: `confirm`, `askForText`, `chooseFile`, `showNotice`, `showProgress`.

## 7. Testing and publishing

**Test the logic without the editor.** What a plugin computes can be checked with ordinary JUnit tests, with nothing
but the plugin API. The types of the API are interfaces, so a test gives small records of its own where the editor
would give its objects. `SoundLinesTest` in the example checks the rule for sounds with single lines:

```java
private record Found(CustomLineType type, int markerLength) implements Match {
}

/** A line alone, as a rule sees it; match(…) gives a Found. */
private record Context(String text) implements LineContext {
    // … previousType() empty, previousText() and nextText() "", match(type, length) gives new Found(type, length)
}

private static Optional<Match> test(SoundLines lines, String text) {
    return lines.test(new Context(text), SOUND, MUSIC);
}

@Test
void linesWithAPrefixAreSoundsOrMusic() {
    SoundLines lines = SoundLines.defaults();
    assertEquals(Optional.of(new Found(SOUND, 9)), test(lines, "GERÄUSCH: Tür knarrt"));
    assertEquals(Optional.empty(), test(lines, "Die Tür knarrt."));
}
```

Whether the plugin does what it should in the editor, `gradle runFountainizer` shows.

**Versions.** The plugin API has a version of its own, independent of the editor. Within a major version it stays
backward compatible: a plugin built against API 2.0 runs on every editor with API 2.x. A plugin that needs a newer
minor version is not loaded by an older editor, which shows it as "Not loaded". A plugin for another major version,
such as one built against API 1.x, is not loaded either.

**New versions of the plugin** get a higher `version` in `build.gradle`. If permissions are added, the editor asks
again when the plugin is updated.

## 8. Common mistakes

- **Long work on the plugin's thread.** Network or files directly in an action make all further calls of the plugin
  wait. That belongs in `background()`.
- **A change with an old version.** Whoever computes first and reads `snapshot()` afterwards changes the text with a
  version that does not match their positions. First `snapshot()`, then compute, then `edit` with
  `snapshot.version()`.
- **Mutable data in parser extensions and markers.** They run in the background. Whatever they need must be
  immutable; when it changes, register a new extension.
- **Registrations that are not closed.** Whoever replaces an extension or a view closes the old `Registration` first;
  otherwise there are two of them.
- **A shortcut without Ctrl or Alt.** `Shortcut.of(Key.G)` throws an exception: it would get in the way of typing.
- **Classes of the API in the JAR.** The API is `compileOnly`; the Gradle plugin sets that up. Whoever adds it as
  `implementation` gets a message when building.
