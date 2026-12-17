# Changes

## 2.0.3 – 17 December 2026

**Fixed**

- **Preview:** a take longer than a page goes on on the next page instead of being cut off at the bottom. It starts
  where it is and breaks between two lines, as in the PDF.

## 2.0.2 – 17 December 2026

**Changed**

- **New versions:** Fountainizer asks for a new version at every start, not only once a day, so a new version shows
  at the first start after it is out.
- **Linux package for Fedora:** the command in the notice of a new version is now
  `sudo dnf upgrade --refresh fountainizer-editor`; without `--refresh`, dnf often did not find the new version yet.

## 2.0.1 – 17 December 2026

**Fixed**

- **PDF:** a line of dialogue or a paragraph longer than the rest of the page goes on on the next page instead of
  running off the bottom.

## 2.0.0 – 17 December 2026

**New**

- **Tab in a dialogue:** at the end of a line of dialogue, Tab starts a new line of dialogue; in the middle of the
  text the rest goes into the new line. In an empty line Tab makes a parenthetical `()` with the cursor between the
  brackets, and a second Tab turns it back into dialogue. Enter in a parenthetical goes on below it instead of
  cutting it. The key can be changed in *Settings → Shortcuts*.
- **Sections and synopses:** `# Act 1` and `= What it is about` are recognized, highlighted in the editor and shown
  as a tree in the new *Sections* tab of the script details. They are not printed, as Fountain intends.
- **Smaller downloads:** the Windows setup is 61 instead of 101 MB, the AppImage 85 instead of 116 MB, the Linux
  packages 70–76 instead of 112–117 MB. At its first start Fountainizer no longer unpacks 118 MB into the user's
  folder.

**Changed**

- **Forced action:** the `!` at the start of a line (`!CUT.`) is no longer printed.
- **Scene numbers:** a written number (`#12A#`) no longer changes how the other scenes are counted. "Fix scene
  numbers" replaces all numbers after asking.
- **Language of the prints:** the character page, the takes and "Page" in header and footer are in the language of
  the editor, no longer in that of the system; the takes now in German too.
- **Header and footer:** if a script has both "Author" and "Authors" on its title page, both are shown.
- **One script per character** exports faster: the copies are made at the same time.
- Shift+Enter after a line of dialogue puts the cursor right where the dialogue goes.
- In the first line of a script without a title page, the editor suggests the title page keys while you type.

**Fixed**

- Enter after a quickly typed scene heading starts a new paragraph instead of making just one line break.
- The character list stays at its line when Enter near the bottom scrolls the text.
- In HTML the space before a scene heading is as large as in PDF.

**For plugins: plugin API 2.0**

Plugins for 1.x no longer run and must be rebuilt against the plugin API 2.0.

- Line types and parser extensions are made with `context.parsing().lineType(id, name)` and
  `context.parsing().extension(id)`; rules answer with `line.match(type, length)`. The classes of the API
  (`CustomLineType`, `ParserExtension` …) are now interfaces without constructors.
- `Parsing.parse(text, options)` is gone; `parse(text)` stays.
- `ScriptOptions.sort()` is a `CharacterOrder` instead of `Options.SortMode`.
- New action `BuiltInAction.TAB_IN_DIALOGUE`.

## 1.1.0 – 15 December 2026

**New**

- **Header and footer:** in *Settings → Page*, three places each (left, center, right) for title, author, source,
  date, revision, copyright, file name or page number, with lines and background as you like. Texts too long are cut
  with "…". Header and footer stand only on the pages of the script.
- **Mark characters:** on export, the names of one or more characters with a colour of their own behind them, all in
  one script or one script per character ("name (CHARACTER).pdf").
- **Export settings:** a dialog of their own, from the export, the script properties and "New script". Numbers for
  scenes, action, transitions, centered text and lyrics, their place and gap per element in *Settings → Page*;
  character names bold, italic or underlined; several blank lines made one on export. The preview follows the
  options of the script.
- **Scene numbers:** `#12A#` at the end of a scene heading is recognized and printed in the left and right margin;
  grey in the editor, with the counted numbers in the scene list. "Fix scene numbers" writes them into the script.
- **Help menu:** the Fountainizer guide (F1), also without internet, with your shortcuts; a sample script with every
  element of Fountain; What's new, Report a problem, Open log folder, Check for updates and About. Unexpected errors go to
  a log file and show as a notice in the window.
- **Title page:** Enter at the end of a line suggests the keys still missing (Title, Credit, Author …, then those of
  plugins); a second Enter ends the title page.
- **`\*` and `\_`** cancel emphasis.
- **macOS:** the menu in the menu bar of the system, texts with ⌘, ⌥ and ⌃; Fountainizer also as a disk image.

**Changed**

- The list of characters opens at once and fills as soon as the text is read; it follows the cursor when the text
  scrolls.
- The scroll bar takes the accent colour while it is dragged.

**Fixed**

- Lyrics are italic in PDF, HTML and the preview.
- Dual dialogue stands side by side in HTML.
- The notice of a new version wraps its text instead of cutting it off.

## 1.0.2 – 13 December 2026

**New**

- **Linux packages:** Fountainizer as rpm for Fedora, RHEL and related systems and as deb for Debian, Ubuntu and
  related systems, from signed package sources: new versions come with the other system updates. How to set them up
  is on the [website](https://segreeeen.github.io/fountainizer/#packages).
- **Autocomplete:** Enter (or a click) takes the name and goes on in the line below it, where the dialogue goes.
- **Characters suggested:** when Enter begins a new paragraph, after dialogue, a scene heading or in an empty line,
  the list of the characters opens there by itself. *Settings → General → Editor* switches it off.
- **Dialogue in place at once:** with the screenplay layout, the line below a character stands where the dialogue
  goes as soon as the cursor is in it, and the character in its place; nothing moves when you start typing.

**Changed**

- Enter at the end of action makes one line break, as action often goes on in the next line; a second Enter begins
  the next element.

## 1.0.1 – 13 December 2026

**New**

- **New versions:** the editor tells you when a newer version is out and opens its download in the browser. It asks
  at the start and at most once a day; in *Settings → General → Updates* you can switch this off, also offer
  development versions, or look right now.
- **Rename characters live:** in the script details, unlock the name with the padlock next to it. Every name you
  type then stands in the whole script at once. Enter or the padlock takes it, as one step to undo; Esc or a click
  elsewhere puts everything back.

**Fixed**

- Two lines with the same name one below the other (FELIX, then FELIX) are a character and what it says, one take,
  not two characters.
- Renaming a character whose name needs an @ (such as McCLANE) sets or removes the @ by the whole line, also in
  lines with several characters or short names.
- The autocomplete puts an @ in front of character names with small letters (McCLANE) when it takes them.

## 1.0.0 – 13 December 2026

The first release: the editor for screenplays and audio dramas in Fountain, with the formatted script next to the
text as you type, export as PDF and HTML, backups and versions, and plugins. Downloads for Windows, Linux and macOS.

## Earlier versions

The first Fountainizer, in 2015, before the editor of today.

### 0.5-004 – 20 January 2015

- Statistics about the takes of characters.
- The PDF printing was mostly rewritten; page numbers and line numbers can be switched on and off.
- A script of only the scenes a chosen character is in, a script for one role.

### 0.5-003 – 7 January 2015

- Links can be dragged and dropped into the source field, with notifications.
- Fixed: a new page too many when printing without a title page.
- Page numbers, and the number of every line for character lines.
- New icon by Boris Baumann. Thank you!
- Abbreviations: define one such as `THE MAN = M` and write M instead of THE MAN.

### 0.5-002 – 4 January 2015

- Files can be dragged and dropped into the source field.

### 0.5-001 – 4 January 2015

- Initial release, with the basic Fountain syntax.
