# Changes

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
