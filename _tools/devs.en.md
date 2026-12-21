# Fountainizer developer handbook

This handbook is for people who want to change or extend Fountainizer itself: the parser that reads Fountain, and
the editor. It explains how the program is put together, what each part does, where new code goes, and, for every
kind of change, which files you touch, in which order, with examples.

Plugin authors need something else: they build against the plugin API and never touch this code. Their guide is
[Writing plugins](plugins/GUIDE.md). The printers (PDF, HTML, JSON) are not covered here.

**How to use it.** Look up what you want to do in [I want to …](#i-want-to) and follow the recipe. If your change
fits none of them, read [The big picture](#the-big-picture) and [What goes where](#what-goes-where): with those
two you can find the place for anything.

## I want to …

| … | Recipe |
|---|---|
| change how a line is recognised (when is it a transition, a character, …) | [Change how lines are recognised](#change-how-lines-are-recognised) |
| teach the parser a new kind of line | [Add a built-in line type](#add-a-built-in-line-type), or a [parser extension](#built-in-or-parser-extension) |
| give the editor or the printers a new piece of information about the script | [Add information to the parser result](#add-information-to-the-parser-result) |
| add a key to the title page | [Add a title page key](#add-a-title-page-key) |
| add a whole new step to the parser | [Add a pass to the parser](#add-a-pass-to-the-parser) |
| change what Fountainizer adds to Fountain (abbreviations, numbers, the characters) | [Change the Fountainizer dialect](#change-the-fountainizer-dialect) |
| store something in the script file that only Fountainizer reads | [Store something in the Fountainizer block](#store-something-in-the-fountainizer-block) |
| show a text in the user interface | [Add a text of the user interface](#add-a-text-of-the-user-interface) |
| add a menu entry, a toolbar button or a shortcut | [Add an action](#add-an-action) |
| add a command that changes the script's text | [Change the text of a script](#change-the-text-of-a-script) |
| add a setting the user can change | [Add a setting](#add-a-setting) |
| add an option of how a script is printed | [Add a print option of a script](#add-a-print-option-of-a-script) |
| add a list to the script details (like scenes, characters, notes) | [Add a view to the script details](#add-a-view-to-the-script-details) |
| add a pane around the editor or something to the bar under it | [Add a pane or a status item](#add-a-pane-or-a-status-item) |
| change the colours of the highlighting or add a colour | [Change the highlighting and the colours](#change-the-highlighting-and-the-colours) |
| add a dialog | [Add a dialog](#add-a-dialog) |
| give plugins something new | [Extend the plugin API](#extend-the-plugin-api) |
| write tests for any of this | [Testing](#testing) |

## The big picture

Everything starts with the text of a script. Fountain is plain text: a line in capitals followed by dialogue is a
character, a line starting with `INT.` is a scene heading, and so on. Fountainizer reads that text with its
**parser** and gets a **result**: every line with its type (heading, character, dialogue, …), the characters with
their takes, the scenes, the notes. Everything else works with that result.

The parser reads **pure Fountain**. What Fountainizer adds to Fountain (abbreviations like `ROBERT = ROB`, German
transitions, the block at the end of a script, the takes and the numbers of the lines, where the title page puts
its entries) is a **dialect**, and the Fountainizer dialect lives in the editor. The parser asks the dialect at
fixed points while it reads; see [Dialects and extensions](#dialects-and-extensions).

```
            the text of the script
                     │
                     ▼
   ┌──────────────────────────────────┐
   │ parser (fountainizer-parser-     │   reads Fountain, decides what every line is,
   │         fountain)                │   collects the notes
   │   asks: the Fountainizer dialect │   characters, takes, numbers, title page places
   │         (in the editor)          │
   └──────────────────────────────────┘
                     │  ParserResult (interfaces of fountainizer-api)
       ┌─────────────┼───────────────┬──────────────────┐
       ▼             ▼               ▼                  ▼
  highlighting   script details   preview           export
  in the editor  (scenes, …)      (HTML/PDF)        (PDF, HTML, plugin formats)
```

In the editor this happens after every change: the text is parsed once, in the background, and the same result
feeds the highlighting, the layout of the lines, the script details and the preview. That is why the editor shows
exactly what will be printed: it never guesses on its own what a line is, it asks the parser.

### The modules

| Module | What it is |
|---|---|
| `fountainizer-api` | The language the modules speak with each other: **only interfaces and plain enums**. `Line`, `Content`, `MetaData`, `ParserResult`, `Options`, `PageLayout`, the interfaces of parser extensions and of dialects. No code at all. |
| `fountainizer-parser-fountain` | The parser. Reads pure Fountain and gives a `ParserResult`; asks a dialect where one is given. Builds and checks parser extensions. |
| `fountainizer-printer-pdf`, `-html`, `-json` | The printers. Turn a `ParserResult` into a PDF, an HTML page or JSON. Not covered here. |
| `fountainizer-gui-editorui` | The editor: windows, tabs, the text area, previews, script details, settings, export, backups, plugins, and the Fountainizer dialect. |
| `fountainizer-plugin-api` | What plugins compile against. Interfaces and building blocks; the editor implements them. |
| `fountainizer-plugin-api-fx` | The JavaFX part of the plugin API, for plugins that are allowed to use JavaFX. |
| `fountainizer-plugin-example` | An example plugin; a template for plugin authors and a test of the plugin API. |
| `fountainizer-gradle-plugin` | The Gradle plugin that plugin authors use to build and run their plugins. |

The arrows only go one way: the parser and the printers know `fountainizer-api` and nothing else; the editor knows
all of them. The parser never knows the editor exists.

## What goes where

One rule decides where code goes: **code lives with its real owner**, the module whose job it is.

- What a piece of Fountain *means* (is this a heading? is this a transition?) is the parser's job. It goes into the
  parser, and the result offers it through a getter of an API interface. The editor and the printers read it there
  and never work it out again on their own.
- What Fountainizer *adds* to Fountain (abbreviations, takes, the numbers of scenes and paragraphs, the block at the
  end of a script) belongs to the Fountainizer dialect in the editor. It reaches the result the same way: through
  the API's getters, which the dialect fills while the parser reads.
- How something is *printed* belongs to the printer that prints it.
- Everything about *editing*, settings, windows, templates and files belongs to the editor.
- What plugins can do is offered by the plugin API and carried out by the editor.

`fountainizer-api` is not a place for shared code. It holds only interfaces and plain enums (enums that are just
a list of values, with no fields or methods). No classes, no records, no builders, no default or static methods,
no constants. A test, `OnlyInterfacesTest`, fails the build when anything else gets in. If two modules seem to need
the same code, one of them owns the idea: put it there and let the other ask for the result.

### Where things are in the parser

All in `fountainizer-parser-fountain`, package `at.felixb.fountainizer.parser`:

| Class | What it does |
|---|---|
| `FountainParserFactory` | The way in: `create()` (pure Fountain), `create(extensions)`, or `create(dialect, extensions)` gives a parser. |
| `FountainParser` | Runs the steps one after the other (see [How the parser works](#how-the-parser-works)). |
| `ParserObject` | What travels through the steps: the text, the lines (`ParserContent`) and what the parser collects (`ParserMetaData`). |
| `ParserContent` | The list of lines. |
| `ParserLine` | One line: its text, type, number, take number, and its neighbours. Implements the API's `Line`. |
| `ParserMetaData` | What the parser itself collects: the notes, where the body starts, and what parser extensions put into the result. |
| `DialectMetaData` | The `MetaData` of the result: the dialect's metadata with the parser's notes and extras. |
| `NoDialect` | The dialect of pure Fountain: it adds nothing. Used when no dialect is given. |
| `LineNumbering` | How a dialect sets numbers on the lines; it checks that only lines of this result and only numbered kinds get one. |
| `LineClassifier` | Decides the type of a line of the body: heading? lyrics? transition? character? … |
| `ParserConstants` | The regular expressions of Fountain's markup (`INT.`, `@NAME`, `> TO:`, `#12#`, …). |
| `Formatter` | Turns the written text into the printed text: removes the markup (`@`, `>`, `~`), capitals for headings. |
| `EmphasizedText` | Bold, italic, underline and the markup of extensions inside a line. |
| `PreProcessing`, `CommentParser`, `Internalizer`, `TitleParser`, `BodyParser` | The steps of the parser (`Pass`es). |
| `ResultProcessing`, `LineRules` | Run what parser extensions add. |
| `extension.*` | Builders for parser extensions, the rules every extension must keep, `ParserExtensionException`. |

The interfaces of dialects are in `fountainizer-api`, package `at.felixb.fountainizer.core.api.parser.dialect`:
`Dialect`, `Session`, `Numbering`, `CharacterEdit`, `TitlePlace`.

### Where things are in the editor

All in `fountainizer-gui-editorui`, under `at.felixb.fountainizer.ui.editorui`:

| Package | What it holds |
|---|---|
| (top) | `EditorUi` starts the program. |
| `window` | The windows: `Workspace` (everything that is open), `EditorWindow` (one window), `Menus`, `Extensions` (the places that can be extended), `BuiltInParts` (the editor's own menus, buttons and panes), `WindowAction`. |
| `script` | One open script: `ScriptDocument` (the script in a tab, its file), `ScriptView` (editor plus preview, parses after every change), `ScriptProcessor` (parse once, highlight), `Parsers` (the one place the editor gets a parser from, always with the Fountainizer dialect). |
| `parser.dialect` | The Fountainizer dialect: `FountainizerDialect`, `FountainizerSession` (one parse), `Characters`, `FountainizerMetaData`, `LineNumbers`, and the block at the end of a script (`FountainizerBlock`, `CharacterNotes`). |
| `editor` | The text area: `ScriptEditor`, highlighting (`ScriptHighlighter`), layout (`ScriptLayout`), undo, marks in the text, name completion, the bar under the editor. |
| `text` | Pure text work without JavaFX: renaming characters, scene numbers, search, emphasis on and off, line moves, the title page. Easy to test. |
| `details` | The script details pane and its views: scenes, characters, notes. |
| `preview` | The HTML and PDF previews. |
| `print` | What a script prints and how: `ScriptOptions` (stored in the script), `PrintOptions` (handed to the printers), the export, its dialogs. |
| `settings` | The settings: `EditorSettings`, `SettingsDialog`, shortcuts (`EditorAction`, `Shortcuts`), the page layout (`PageSetup`, `ScriptPageLayout`). |
| `theme` | Colours and stylesheets: `Palette`, `PaletteRole`, `Theme` (also holds the current values of settings that change things live). |
| `dock` | Panes docked around the editor, floating windows, the toolbar, dragging tabs. |
| `search` | The search bar and the search and replace dialog. |
| `backup` | Backups, versions, restoring the last session. |
| `plugin` | Everything to load and run plugins, and the editor's side of the plugin API. |
| `extension` | The general mechanism of extendable places: `Register`, `Origin`, `Registration`. |
| `common` | Small shared parts: `Messages` and `MessageKey` (texts), `Icon`, `DialogParts`, `ScriptFiles`, `Colour`. |
| `help`, `update`, `log` | The menu Help, the check for newer versions, the log file. |

Resources (texts, stylesheets, palettes, the guide) are under `src/main/resources/at/felixb/fountainizer/ui/editorui/`.

## Building, running, testing

Java 25 and Gradle (the wrapper in the repository).

```bash
./gradlew build                                  # compile everything and run all tests
./gradlew :fountainizer-parser-fountain:test     # only the parser's tests
./gradlew :fountainizer-gui-editorui:run         # start the editor
./gradlew :fountainizer-gui-editorui:run --args="$PWD/samples/bigfish.txt"   # … with a script open
```

The samples in `samples/` are real scripts to try things with; `bigfish.txt` is long (about 4600 lines) and good
to feel whether something is fast enough.

## The parser

### How the parser works

`FountainParser.parse` runs these steps, each a `Pass` that takes the `ParserObject` and hands it on:

1. **`PreProcessing`** trims the text and remembers how many empty lines it cut at the start, so that line numbers
   still fit the original text.
2. **`CommentParser`** takes out what is never printed: boneyard (`/* … */`) and notes (`[[ … ]]`). It remembers
   where each was, for the editor's list of notes.
3. **`Internalizer`** splits the text into lines and cleans each one (tabs, stray characters).
4. **`TitleParser`** reads the title page at the start (`Title:`, `Author:`, …) up to the first empty line. Where
   an entry is printed comes from the dialect (`Session.titlePlace`), else from Fountain's own keys.
5. **`BodyParser`** goes through the rest line by line. For each line it asks the rules of parser extensions
   first, then `LineClassifier`, sets the type, lets `Formatter` make the printed text, takes off a written scene
   number (`#12#`) and the marker of a dual dialogue (`^`), and tells the dialect about the line
   (`Session.lineRead`).

After the steps:

6. **`Session.bodyRead`**: the dialect gives the character lines their take numbers and returns the metadata of
   the script (characters, counts). The result has them from now on.
7. The **result processors** of parser extensions work on the finished result.
8. **`Session.finish`**: the dialect numbers the lines (in the Fountainizer dialect: scenes, takes, and the
   paragraphs of action, transitions, centered text and lyrics). It numbers everything; whether a number is printed
   is decided by the printer from the options.

Every session belongs to one parse: `Dialect.start(text)` makes a new one for each text, so a session may keep what
it learns while reading (the characters named so far, for example).

The order in `LineClassifier.getType` matters: the first test that says yes wins.

```java
static LineType getType(ParserLine l, Session session) {
    if (l.getText() == null || l.getText().isBlank()) return LineType.EMPTY;
    if (isHeading(l)) return LineType.HEADING;
    if (isLyrics(l)) return LineType.LYRICS;
    if (isCentered(l)) return LineType.CENTERED;
    if (isPagebreak(l)) return LineType.PAGEBREAK;
    if (isTransition(l, session)) return LineType.TRANSITION;
    if (isCharacter(l, session)) return LineType.CHARACTER;
    if (isParenthetical(l)) return LineType.PARENTHETICAL;
    if (isDialogue(l)) return LineType.DIALOGUE;
    return LineType.ACTION;
}
```

A line can look at its neighbours: `l.hasEmptyLineBefore()`, `l.hasEmptyLineAfter()`, `l.prevSkippingComments()`,
`l.nextSkippingComments()`. The line before already has its type when a line is classified; the line after does
not yet. `isTransition` and `isCharacter` ask the dialect too, when Fountain's own rule says no: that is how the
Fountainizer dialect makes `KÜCHE ZU:` a transition and a known name in capitals a character.

### Change how lines are recognised

Example: "`FADE OUT.`" on its own line should be a transition, not action.

First decide whose rule it is. If Fountain says so for every script, it goes into the parser, as below. If only
Fountainizer reads it so, it goes into the dialect: see [Change the Fountainizer dialect](#change-the-fountainizer-dialect).

1. Add the pattern to `ParserConstants`, with a comment that says what it matches:

   ```java
   /** A transition that ends with a period instead of "TO:", such as "FADE OUT." or "CUT TO BLACK." */
   static final Pattern L_TRANSITION_END = Pattern.compile("(FADE OUT|CUT TO BLACK)\\.");
   ```

2. Use it in the test of `LineClassifier`:

   ```java
   private static boolean isTransition(ParserLine l, Session session) {
       if (l.hasEmptyLineBefore() && l.hasEmptyLineAfter()) {
           return ParserConstants.L_TRANSITION_2.matcher(l.getText()).matches()
                   || ParserConstants.L_TRANSITION_1.matcher(l.getText()).matches()
                   || ParserConstants.L_TRANSITION_END.matcher(l.getText()).matches()
                   || session.isTransition(l);
       }
       return false;
   }
   ```

3. If the written text has markup that is not printed, take it off in `Formatter.formatLineType`, in the `case`
   of its type.
4. Write a test in the style of `TransitionCenteredTest` (parse a small script, check the type of one line).
5. Run all tests. The [golden files](#golden-files) show every line of the sample scripts whose result changed.
   Look at each: are they all intended? Then update the golden files.

Nothing else is needed: the editor colours the line, lays it out and lists it, and the printers print it, all
because they read the type from the result.

### Add a built-in line type

A new value of `LineType` touches every module: the API, the parser, every printer and the editor. First check
whether a [parser extension](#built-in-or-parser-extension) is enough.

The steps, for a type `SHOT` (a line like `ANGLE ON THE DOOR`):

1. `fountainizer-api`: add `SHOT` to `LineType`, with a comment of what it is.
2. Parser: a pattern in `ParserConstants`, a test in `LineClassifier.getType` at the right place in the order, and
   the printed text in `Formatter`.
3. The Fountainizer dialect: in `FountainizerMetaData` if it is counted, in `LineNumbers` if it is numbered. A type
   that is numbered must also be allowed in the parser's `LineNumbering`.
4. The printers: each printer has to know how to place it.
5. Editor:
   - Highlighting: the line gets the style class `line-shot` by itself (`ScriptHighlighter.styleClassOf`). Give it a
     rule in `theme/editor.css`. For a colour of its own, see
     [Change the highlighting and the colours](#change-the-highlighting-and-the-colours).
   - Layout in the editor: `ScriptLayout` lays lines out from the page layout. Add the type to
     `ScriptPageLayout.ELEMENTS` and give it a spacing in every `ScriptPageLayout.Template` (the Fountainizer
     layout and the US screenplay format).
   - Search by element: `text.TextSearch` has an enum of the elements one can search in; add it there.
   - The names of elements shown to the user are texts (`element.shot`, see
     [Add a text](#add-a-text-of-the-user-interface)).
6. Tests and golden files as above.

The compiler helps: every `switch` over `LineType` without a `default` fails until the new value is handled.

### Built-in or parser extension?

Parser extensions are the way plugins add to Fountain: their own kinds of lines (`SOUND: A door creaks`), title page
keys and markup inside lines (`{{read slowly}}`). They need no change of the core, the printers handle them, and
the editor colours them.

Make something **built-in** when it is part of Fountain itself or every user needs it. Make it an **extension** when
it belongs to one kind of script (radio plays, stage plays) or one group of users; then it goes into a plugin.

The parser's own tests build extensions like this (plugins get the same builders from the editor):

```java
CustomLineType sound = CustomLineTypeBuilder.lineType("radio.sound", "Sound").uppercase().build();
ParserExtension radio = ParserExtensionBuilder.extension("radio")
        .lineType(sound)
        .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> line.text().startsWith("SOUND:")
                ? Optional.of(line.match(sound, 6)) : Optional.empty())
        .titlePageField("Narrator", TitlePageField.Place.CENTERED)
        .build();

ParserResult result = FountainParserFactory.create(List.of(radio)).parse(text);
```

A line of the extension's type has `LineType.CUSTOM` and its type in `line.getCustomType()`.

### Dialects and extensions

Both change how a script is read, but they may do different things:

| | Parser extension | Dialect |
|---|---|---|
| What it may do | add new things: its own kinds of lines, title page keys, markup | change what Fountain's own things mean: when a line is a character or a transition, what a character's name is, the numbers, where title page entries go |
| Effect on the rest of the script | none: without it, every other line means the same | on the whole script |
| Who turns it on | the user, with a plugin | the program: every parser of the editor reads with the Fountainizer dialect |
| Example | "Sounds" in the example plugin | Fountainizer itself |

An extension never decides that a line is a character: if it could, turning on a plugin would change the meaning
of a script for every other plugin, printer and export. A dialect may, because every reader of a script sees the
same dialect. At most one dialect reads a script.

The parser's tests read pure Fountain (`FountainParserFactory.create()`); the editor reads with
`FountainizerDialect.INSTANCE` through `script.Parsers`.

### Change the Fountainizer dialect

The dialect is in the editor, package `parser.dialect`. `FountainizerSession` is one parse; the parser asks it at
the points named in `Session`:

- **Is this line a transition, a character?** `isTransition` and `isCharacter`, asked only where Fountain's own
  rule says no. The German transitions (`KÜCHE ZU:`) and known names in capitals are here.
- **A line was read:** `lineRead` sees every line of the body in order. A character line comes with its names as
  written (`ROBERT = ROB`), and the session may change its text: that is how abbreviations are defined and resolved
  (`Characters`).
- **The body is read:** `bodyRead` sets the take numbers and returns the metadata (`FountainizerMetaData`): the
  characters in the order the script's options give, with what the block at the end notes about them.
- **The parse is finished:** `finish` numbers the lines (`LineNumbers`).
- **Where does a title page entry go?** `titlePlace` gives the place and the order within it.

Example: a German transition that ends with `ÜBER:`. Change the pattern in `FountainizerSession`, add a line to
`GermanTransitionTest`, run all tests and read the diff of the golden files.

The session sees lines through the API's `Line`, so it cannot change their types; only the text of a character
line, through `CharacterEdit`, and numbers, through `Numbering`.

### Add information to the parser result

Example: the editor should show how many page breaks a script has.

1. **The interface** in `fountainizer-api`: add an abstract method with a comment that says exactly
   what it gives.

   ```java
   // MetaData.java
   /** The number of forced page breaks ({@code ===}) in the body. */
   int getPageBreaks();
   ```

2. **The Fountainizer dialect** works it out: `FountainizerMetaData` counts the lines of the body when asked, so a
   line a parser extension changes afterwards is counted right.

   ```java
   // FountainizerMetaData.java
   @Override
   public int getPageBreaks() {
       return count(LineType.PAGEBREAK);
   }
   ```

   Notice what this example changes: `counted` gives every type it does not name to action, so page breaks were
   counted as action before and `getAction()` changes too, unless you name `PAGEBREAK` there. The golden files show
   it; decide whether that is right.

3. **The parser** passes it on and has a value for pure Fountain: `DialectMetaData` hands the call to the dialect's
   metadata, and `NoDialect.EmptyMetaData` gives the empty value (0, an empty list).
4. **Everyone else who implements the interface** has to implement the new method too: test stubs in the printers'
   tests and the editor's tests. The compiler lists them. Give the stubs the simplest correct value.
5. **The editor** reads it: `document.parsedScript().parsed().metaData().getPageBreaks()`, or, for something shown, in the
   listener that runs after every parse (see [Add a view](#add-a-view-to-the-script-details)).

Never compute something in the editor or a printer that the result could give. If two places compute the same
meaning, they will one day disagree.

For information about one line, the steps go through `Line` and `ParserLine` instead; a number on a line is set by
the dialect through `Numbering`.

### Add a title page key

The parser knows Fountain's keys in `TitleParser.KEYS`, with where Fountain prints them; a key mapped to
`Optional.empty()` is known but not printed. Without a dialect, entries keep the order of the script within their
place.

Where Fountainizer prints an entry, and in which order, is the dialect's: `FountainizerSession.TITLE_PLACES`.

```java
"episode", new Place(LineType.TITLEPAGE_CENTERED, 3),   // after the source
```

A key the dialect places is known to the parser even if `KEYS` lacks it. A place of `LineType.TITLEPAGE` means the
key belongs to the title page but is not printed.

The editor knows the keys in two more places, and they have to be kept in step by hand: `text.TitleKeys.BUILT_IN`
(the keys it suggests while typing) and `text.TitlePage.KNOWN` (the keys the script properties dialog reads).

### Add a pass to the parser

A pass is a class that extends `Pass<ParserObject>` and is added to the pipeline in `FountainParser.parse`.

```java
/** Joins a character's line with "(CONT'D)" to the character before, if nothing else came between them. */
class ContinuedDialogue extends Pass<ParserObject> {

    @Override
    public ParserObject apply(ParserObject parserObject) {
        for (Line line : parserObject.content()) {
            …
        }
        return parserObject;
    }
}
```

```java
ParserObject pObj = pipeline
        .add(new PreProcessing())
        .add(new CommentParser())
        .add(new Internalizer())
        .add(new TitleParser(extensions, session))
        .add(new BodyParser(extensions, session))
        .add(new ContinuedDialogue())
        .apply(new ParserObject(fountainText, content(), new ParserMetaData()));
```

Before you add a pass, check whether the work belongs into an existing one: a pass that walks all lines again
costs time on every key the user types. And check whether it is Fountain at all: what only Fountainizer does goes
into the dialect.

### Store something in the Fountainizer block

The Fountainizer block is a boneyard at the very end of a script. Fountain ignores it, other programs keep it, and
Fountainizer keeps there what only it needs:

```
/* Fountainizer
Options: no character page, highlight EDWARD
Plugins: at.example.sounds
Characters:

EDWARD
Gender: male
Traits: storyteller, charming
*/
```

`parser.dialect.FountainizerBlock` in the editor reads it (`split(text)` gives the script, the entries and the
characters) and writes it (`join(script, entries, characters)`). The Fountainizer dialect reads the characters'
details and the options from it while it parses. Every entry is a line `Key: value`. Entries it does not know are kept as
they are, so a newer version's entries survive an older editor.

To store something new, choose a key and read and write it where it is used. The print options show how:
`print.ScriptOptions.of(Map<String, String> entries)` reads the entry `Options`, and `entries()` gives it back for
writing. The editor writes the block when the script is saved.

## The editor

### How the editor is put together

```
Workspace                          everything that is open; opens, saves, closes scripts
 └─ EditorWindow                   one window: menus, toolbar, tabs, panes
     ├─ DockArea                   the editor in the middle, panes around it
     │   ├─ preview pane           shows the ScriptView's preview of the script in front
     │   └─ script details pane    views: scenes, characters, notes, views of plugins
     └─ tabs, one per script
         └─ ScriptDocument         one script: its file, its options, its characters
             └─ ScriptView         editor + previews; parses after every change
                 ├─ ScriptEditor   the text area (RichTextFX CodeArea)
                 ├─ HtmlPreview
                 └─ PdfPreview
```

**After every change** of the text, `ScriptView` hands the text to `ScriptProcessor` on the parser thread. It parses
once (with the parser from `Parsers`) and computes the highlighting. Back on the JavaFX thread, `ScriptView.parsed`
shows highlighting, layout and take numbers, and tells its listeners (`onParsed`). `ScriptDocument` listens and
updates its notes and its outline (scenes and characters), which the script details follow. The preview follows
after a short pause in typing.

**Extendable places.** Menus, the toolbar, the panes, the views of the script details and the bar under the editor
are lists in `window.Extensions`, each a `Register` with blocks by `Origin` (the editor, or a plugin).
`BuiltInParts` adds the editor's own entries, exactly as a plugin adds its entries. A window builds its menus and
panes from these lists.

**Threads.**

- Everything you see happens on the **JavaFX thread**. Only there may you touch controls and properties that are
  shown.
- Slow work goes to the background: parsing (one parser thread per script), the PDF preview, reading and writing
  files (`ScriptFiles`), the export (`Exporter`). When it is done, come back with `Platform.runLater(…)`.
- Every plugin has a thread of its own (`PluginThread`). Calls into a plugin run there, never on the JavaFX thread.

A rule of thumb: if a user could feel it while typing, it does not belong on the JavaFX thread.

**State that changes live.** Settings that change how all editors behave right away (zoom, the palette,
"suggest characters") are properties in `theme.Theme`. The settings dialog sets them, the editors listen to them.

### Add a text of the user interface

Every text the user sees comes from `common.Messages`, in English and German. Never write a text into the code.

1. Add a key to `common.MessageKey`, at the place that fits (the enum is ordered like the files):

   ```java
   ACTION_REMOVE_NOTES("action.removeNotes"),
   ACTION_REMOVE_NOTES_TIP("action.removeNotes.tip"),
   ```

2. Add the texts to `messages.properties` (English) and `messages_de.properties` (German), in
   `src/main/resources/at/felixb/fountainizer/ui/editorui/common/`:

   ```properties
   action.removeNotes=Remove notes
   action.removeNotes.tip=Removes every note ([[ … ]]) from the script.
   ```

   ```properties
   action.removeNotes=Notizen entfernen
   action.removeNotes.tip=Entfernt alle Notizen ([[ … ]]) aus dem Skript.
   ```

3. Use it: `Messages.get(MessageKey.ACTION_REMOVE_NOTES)`. With values: `Messages.get(key, name, count)` and
   `{0}`, `{1}` in the text.

`MessageKeyTest` fails if a key has no text in one of the languages, or a text no key, or the two languages take
different values.

### Add an action

An action is something the user can do from a menu, the toolbar or a shortcut. Example: "Remove notes" in the
menu Edit.

1. **The action** in `settings.EditorAction`, with its group (where it appears in the shortcut settings), its
   default shortcut (or `null`) and its texts:

   ```java
   /** Takes every note out of the script. */
   REMOVE_NOTES(Group.ELEMENTS, null, MessageKey.ACTION_REMOVE_NOTES, MessageKey.ACTION_REMOVE_NOTES_TIP),
   ```

   That alone makes it appear in the settings, under Shortcuts, where the user can give it a shortcut.

2. **What it does**, in `window.BuiltInParts.windowAction`. The `switch` has to handle every action, so the
   compiler reminds you:

   ```java
   case REMOVE_NOTES -> onScript(action, (window, script) -> script.removeNotes());
   ```

   The helpers say what the action works on: `running` (the window), `onScript` (the script it is for; nothing
   without one), `switching` (a state that is on or off, like showing a pane), `showingEmphasis` (a button that
   shows the state at the cursor).

3. **Where it appears**, in `BuiltInParts.addMenus` (`null` is a separator line) and, if it gets a button,
   `addToolbar`:

   ```java
   add(Menus.EDIT, null, EditorAction.FIND_REPLACE, null, EditorAction.FIX_SCENE_NUMBERS,
           EditorAction.REMOVE_NOTES);
   ```

4. **The same action for plugins**, in `BuiltInAction` of `fountainizer-plugin-api`, at the same place in the
   list: plugins start the editor's actions by it. `PluginMenusTest` fails while the two lists differ.
5. **The texts**, see [Add a text](#add-a-text-of-the-user-interface).

Some actions work on the lines of the text and are run by the editor itself, not by the window: Enter, Shift+Enter,
Tab in a dialogue, moving lines. They are in `EditorAction.IN_EDITOR`, `BuiltInParts.windowAction` gives them
`null`, and `ScriptEditor.runInEditor` carries them out, usually with an edit computed in `text.LineEdits` (which is
tested without a window). A shortcut without Ctrl, Alt or Meta is not allowed, as it would get in the way of typing;
an action of the text may allow plain Enter (`takesPlainEnter`) or plain Tab (`takesPlainTab`).

What the action does to the script is the next recipe.

### Change the text of a script

Anything that changes the text should be one step for undo and work on the text as it is now. The pattern has two
parts:

1. **A pure function** in the package `text` that gets the text (and, if needed, the parser result) and gives the
   edits, without touching the editor. This is where the logic is, and it is easy to test.

   ```java
   package at.felixb.fountainizer.ui.editorui.text;

   /** Where the notes of a script stand, to take them out of its text. */
   public final class NoteRemoval {

       private NoteRemoval() {
       }

       /** The edits that remove {@code notes}, which the parser found in {@code text}, in the order of the text. */
       public static List<CharacterRenaming.Edit> edits(String text, List<? extends Note> notes) {
           List<Integer> lineStarts = lineStarts(text);
           return notes.stream()
                   .map(note -> new CharacterRenaming.Edit(
                           lineStarts.get(note.getLine()) + note.getColumn(),
                           lineStarts.get(note.getEndLine()) + note.getEndColumn(), ""))
                   .toList();
       }

       private static List<Integer> lineStarts(String text) {
           List<Integer> starts = new ArrayList<>(List.of(0));
           for (int i = text.indexOf('\n'); i >= 0; i = text.indexOf('\n', i + 1)) {
               starts.add(i + 1);
           }
           return starts;
       }
   }
   ```

   The places of the notes come from the parser (`metaData().getNotes()`). The editor does not look for `[[` itself:
   the parser knows the rules (a note cannot span an empty line, an unclosed `[[` is text).

2. **A method of `ScriptDocument`** that makes the edits as one step:

   ```java
   /** Takes every note out of the script, as one change that can be undone. */
   public void removeNotes() {
       String text = editorText();
       List<? extends Note> notes = view.parse(text).metaData().getNotes();
       view.editor().edit(NoteRemoval.edits(text, notes), new UndoHook(() -> { }, () -> { }));
   }
   ```

   `ScriptEditor.edit` makes all edits as one change; the `UndoHook` is for things that have to be undone along with
   the text (the details of characters when they are renamed). Most changes need none.

`fixSceneNumbers` (`text.SceneNumbering`) and the renaming of characters (`text.CharacterRenaming`) are complete
examples of this pattern.

### Add a setting

Settings are kept in `~/.fountainizer/settings.properties`. Example: a check box "Highlight the line of the
cursor".

1. **`settings.EditorSettings`** is a record of all general settings. Add a component, a key, and reading,
   writing and the default:

   ```java
   public record EditorSettings(…, boolean offerSnapshots, boolean showCurrentLine) {

       private static final String SHOW_CURRENT_LINE = "editor.showCurrentLine";

       static EditorSettings defaults() { … }               // the new value's default

       public static EditorSettings load(Path file) {
           …
           return new EditorSettings(…,
                   Boolean.parseBoolean(properties.getProperty(SHOW_CURRENT_LINE,
                           Boolean.toString(defaults.showCurrentLine()))));
       }

       public void save(Path file) {
           SettingsFile.update(file, Map.ofEntries(
                   …,
                   Map.entry(SHOW_CURRENT_LINE, Boolean.toString(showCurrentLine))));
       }
   }
   ```

   Every `with…` method and constructor call of the record gets the new value too; the compiler finds them.
   A missing or unreadable value always falls back to the default, so old settings files keep working.

2. **`settings.SettingsDialog`**: a control, filled from the current settings, placed in the form with a note, and
   read back when the settings are applied:

   ```java
   private final CheckBox showCurrentLine = new CheckBox(Messages.get(MessageKey.SETTINGS_SHOW_CURRENT_LINE));
   …
   showCurrentLine.setSelected(current.showCurrentLine());
   …
   form.add(showCurrentLine, 0, row++, 3, 1);
   form.add(note(MessageKey.SETTINGS_SHOW_CURRENT_LINE_NOTE), 0, row++, 3, 1);
   …
   new EditorSettings(…, showCurrentLine.isSelected())
   ```

3. **Make it take effect.** If it changes how all editors behave right away, give `theme.Theme` a property:

   ```java
   private static final ReadOnlyBooleanWrapper SHOW_CURRENT_LINE = new ReadOnlyBooleanWrapper(true);

   /** Whether the editors highlight the line of the cursor. Call on the JavaFX thread. */
   public static void useShowCurrentLine(boolean show) {
       SHOW_CURRENT_LINE.set(show);
   }

   public static ReadOnlyBooleanProperty showCurrentLineProperty() {
       return SHOW_CURRENT_LINE.getReadOnlyProperty();
   }
   ```

   `window.Workspace` hands the settings to `Theme` at the start and whenever they are applied (look for
   `Theme.useSuggestCharacters`); add your line next to it. The editor listens to the property.

4. **The texts** of the control and its note.

Settings of other kinds have their own record, all in the same file: the export (`print.ExportSettings`), the page
(`settings.PageSetup`), shortcuts (`settings.Shortcuts`). `settings.SettingsFile` lets each one change only its own
entries.

### Add a print option of a script

Print options belong to one script (title page or not, what is numbered, which characters are marked) and are kept
in the script itself, in the [Fountainizer block](#store-something-in-the-fountainizer-block), as words:
`Options: no character page, numbered scenes`. Only what differs from the defaults is written.

There are two kinds, and the difference matters:

- **Options the editor carries out itself** around printing. Example: "one script per character" makes the export
  (`print.Exporter`) print one copy for every marked character. Nothing in the core changes.
- **Options the printers must know.** They go into the `Options` interface of `fountainizer-api`, which the
  printers read, and every printer has to carry them out. Example: "single blank lines"
  (`Options.singleBlankLines()`), which both printers follow when they print empty lines. Changing `Options` is a
  change of the core.

The steps, for an option of the first kind, "no notes" (the print leaves out notes):

1. **`print.ScriptOptions`**: a component, its word, reading it in `parse` and writing it in `format`, and the
   default in `DEFAULTS`:

   ```java
   private static final String NO_NOTES = "no notes";
   …
   case NO_NOTES -> noNotes = true;          // in parse
   …
   if (noNotes) {                            // in format
       parts.add(NO_NOTES);
   }
   ```

   `ScriptOptionsPrintTest` checks that what is written is read back the same; add your option there.

2. **Carry it out**: for the first kind in the export (`print.Exporter`); for the second kind in `toOptions(scriptName)`, which makes the `PrintOptions`
   the printers get, and in every printer. `ScriptOptions.forPreview()` decides which options the preview leaves
   out (it shows no marks, for example). The parser gets no options: what changes how a
   script is read (the order of the characters, for example) the dialect reads from the block itself.
3. **The form** `print.PrintOptionsForm` shows the options in the script properties and the export settings: a
   control, filled from the options, read back in the method that makes the new `ScriptOptions`.
4. **The short summary** beside the export settings button, `print.ExportOptionsChoice`, if it should mention it.
5. **The texts.**

Preview and export both follow the options, so the user sees the effect at once.

### Add a view to the script details

The script details pane has views to switch between: scenes, characters, notes. A view shows something about the
script in front and follows it as it changes.

1. **What it shows** comes from the parser result. `ScriptDocument` keeps what its views show as properties that it
   sets after every parse, in its `onParsed` listener (next to `notes` and `outline`). Give it one more:

   ```java
   private final ReadOnlyObjectWrapper<Integer> pageBreaks = new ReadOnlyObjectWrapper<>(0);
   …
   view.onParsed(() -> {
       …
       pageBreaks.set(view.parsed().metaData().getPageBreaks());
   });
   …
   /** The number of forced page breaks of the script, as of its latest parse. */
   public ReadOnlyObjectProperty<Integer> pageBreaksProperty() {
       return pageBreaks.getReadOnlyProperty();
   }
   ```

2. **The content**: a class that implements `details.DetailsContent`. `follow(document)` is called whenever another
   script comes to the front (null for none). It stops listening to the script before and listens to the new one:

   ```java
   /** The view "Page breaks": how many forced page breaks the script in front has. */
   final class PageBreaksView implements DetailsContent {

       private final Label count = new Label();
       private final ChangeListener<Integer> changed = (property, before, now) -> show(now);
       private ScriptDocument document;

       @Override
       public Node node() {
           return count;
       }

       @Override
       public void follow(ScriptDocument shown) {
           if (document != null) {
               document.pageBreaksProperty().removeListener(changed);
           }
           document = shown;
           if (document == null) {
               count.setText("");
               return;
           }
           document.pageBreaksProperty().addListener(changed);
           show(document.pageBreaksProperty().get());
       }

       @Override
       public void dispose() {
           follow(null);
       }

       private void show(int pageBreaks) {
           count.setText(Messages.get(MessageKey.VIEW_PAGE_BREAKS_COUNT, pageBreaks));
       }
   }
   ```

   `NotesView` is a complete view of this kind, and `DetailsList` a list whose entries lead to their place in the
   script.

3. **Register it** in `BuiltInParts.addPanes`, with an id, a name, an icon, and how a window makes its content:

   ```java
   views.add(Origin.EDITOR, new DetailsView("pageBreaks", Messages.get(MessageKey.VIEW_PAGE_BREAKS),
           Icon.NOTES::node, pane -> new PageBreaksView()));
   ```

   Every window makes its own content, because a control can only be in one window.

### Add a pane or a status item

**A pane** around the editor (like the preview) is a `window.PaneEntry` with an id and how a window makes its
`DockablePane`; the editor's own are registered in `BuiltInParts.addPanes`, their ids are in `dock.DockLayout`,
which also decides where a pane is docked at first.

**A status item** in the bar under every editor is a `editor.StatusItem`, registered like the zoom:

```java
extensions.statusItems().add(Origin.EDITOR, new StatusItem("words", scope -> new WordCount(scope).node()));
```

Each editor has a bar of its own, so each makes its own node.

### Change the highlighting and the colours

`editor.ScriptHighlighter` gives every part of the text CSS style classes: the line's type (`line-heading`,
`line-character`, …, made from the `LineType`), and emphasis, notes and markup inside the line. The rules for
these classes are in `theme/editor.css`:

```css
.script-editor .line-heading {
    -fx-fill: -fe-heading;
    -fx-font-weight: bold;
}
```

`-fe-heading` is a colour of the palette. The user chooses a palette, and every palette gives every **role** a
colour. To add a colour:

1. A role in `theme.PaletteRole`, with its section in the palette editor and its name (a text):

   ```java
   SHOT(Section.LINE_TYPES, MessageKey.ELEMENT_SHOT),
   ```

   In CSS it is called `-fe-shot` (the role's name in lower case, `_` as `-`).

2. A colour for it in **every** built-in palette in `theme/palettes.properties`:

   ```properties
   paper.shot=#5a6f8c
   solarized-light.shot=#268bd2
   …
   ```

   A built-in palette without a colour for a role stops the editor at the start, so none can be forgotten.
   Palettes the user made keep working: a role their file does not have gets its colour from the built-in palette
   they started from.

3. Use it in `editor.css`.

Check the result with the light and the dark palettes. Text has to stay easy to read on both.

### Add a dialog

Dialogs are JavaFX `Dialog`s or `Stage`s; look at an existing one of the same kind first (`help.HelpDialogs` for a
simple one, `print.ScriptPropertiesDialog` for a form). Build them from `common.DialogParts`, so they all look alike:

```java
GridPane form = new GridPane();
form.setHgap(DialogParts.GAP);
form.setVgap(DialogParts.GAP);
form.add(DialogParts.section(MessageKey.SETTINGS_EDITOR), 0, 0, 2, 1);
```

Give a dialog its window as owner (`dialog.initOwner(window)`), so it opens over that window. You do not have to
style it: `theme.Theme` watches every window that opens, dialogs included, and gives it the chosen palette and
stylesheets.

Keep the logic out of the dialog: the dialog shows values and gives a result (a record), something else carries it
out. Then the logic can be tested without a window.

### Extend the plugin API

The plugin API is a promise to plugin authors. Plugins compiled against it must keep working within a major
version.

1. **Design** it as an interface or a declarative building block in `fountainizer-plugin-api`. Plugins get no raw
   JavaFX and no direct access to the editor's objects; they describe what they want, the editor carries it out.
2. **Comment** every public type and method: the build fails without (`checkApiDocs`), and also on a broken
   reference in a comment.
3. **Implement** it in the editor's package `plugin`. Example: `PluginParsing` implements `Parsing` for one plugin;
   `RunningPlugin` gives a plugin its context. Code of a plugin runs on its own thread; what the plugin adds to the
   windows is changed on the JavaFX thread.
4. **Compatibility**, checked by japicmp against the last published version (`pluginApiBaseline` in
   `gradle.properties`):
   - Interfaces the editor implements (`PluginContext`, `Parsing`, `Scripts`, …) may get new methods.
   - Interfaces plugins implement themselves (`Plugin`, `Registration`) only get new methods with a `default`;
     `checkApiForPlugins` fails the build otherwise. If you add another interface that plugins implement, add it
     to that check in `fountainizer-plugin-api/build.gradle`.
   - Nothing may be removed or changed in a way that breaks plugins. That needs a new major version: raise
     `PluginLoader.API_VERSION` and the `api` of the Gradle plugin, and empty `pluginApiBaseline` until the new
     version is published.
5. **Document** it for plugin authors in `docs/plugins/GUIDE.md`, and use it in the example plugin if it is a main
   feature.

## Testing

Tests are JUnit 5, next to the code they test (`src/test/java`, same package). They test logic: what a function
gives for an input. They do not open windows or fire keys; the user interface is tried by hand. Keep the suite
fast.

**Parser tests** parse a small script in pure Fountain and check the result:

```java
private static Line lineOf(String text, int index) {
    return FountainParserFactory.create().parse(text).content().get(index);
}

@Test
void fadeOutIsATransition() {
    assertEquals(LineType.TRANSITION, lineOf("Jim leaves.\n\nFADE OUT.\n\nINT. HOUSE - DAY", 2).getLineType());
}
```

Tests of the Fountainizer dialect (abbreviations, takes, numbers, the block) are in the editor, package
`parser.dialect`, and parse with `FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of())`.

`TestOptions` (in the parser's tests) gives fixed options to the JSON printer.

#### Golden files

`GoldenParserTest` (in the editor, package `parser.dialect`) parses the sample scripts in the Fountainizer dialect,
prints the results as JSON, and compares them with stored files in
`fountainizer-gui-editorui/src/test/resources/golden/`. If any line of any sample is parsed differently, it fails and shows where. This
catches changes nobody intended. After an intended change, write the files anew and read the diff:

```bash
FOUNTAINIZER_UPDATE_GOLDEN=1 ./gradlew :fountainizer-gui-editorui:test --tests '*GoldenParserTest' --rerun
git diff fountainizer-gui-editorui/src/test/resources/golden/
```

**Editor tests** test the pure parts: the functions in `text`, the records of settings and options (written and
read back), what the processor gives for a text. To get a parsed script in an editor test:

```java
ParserResult parsed = Parsers.create().parse(text);
```

```java
@Test
void everyNoteGoes() {
    String text = "Jim sits. [[check this]]\n\nHe stands.";
    ParserResult parsed = Parsers.create().parse(text);
    List<CharacterRenaming.Edit> edits = NoteRemoval.edits(text, parsed.metaData().getNotes());
    assertEquals(List.of(new CharacterRenaming.Edit(10, 24, "")), edits);
}
```

## Rules that always apply

- **Names and code a person can follow**: names say what something is, small methods, no magic numbers, plain
  rather than clever. The full rules are in `docs/CODING_GUIDELINES.md`.
- **No duplicate code.** What can be one, is one. Duplicates you find are merged in a commit of their own.
- **Composition before inheritance**: a class uses another (a field) rather than extends it.
- **Comments describe the code**: what it does, why, what a caller must know, in full English sentences.
- **Every text for the user** in both languages, through `Messages`.

## Where to read more

| Document | What is in it |
|---|---|
| `docs/CODING_GUIDELINES.md` | How code is written in this project. |
| `docs/editorui/SPEC.md` | What the editor does, feature by feature. |
| `docs/plugins/GUIDE.md` | Writing plugins, for plugin authors. |
| `docs/plugins/SPEC.md` | How the plugin framework is designed. |
| `CHANGELOG.md` | What changed in each version. |
