# Änderungen

## 2.0.3 – 17. Dezember 2026

**Behoben**

- **Vorschau:** Ein Take, der länger als eine Seite ist, geht auf der nächsten Seite weiter, statt unten
  abgeschnitten zu werden. Er beginnt dort, wo er steht, und bricht zwischen zwei Zeilen um, wie im PDF.

## 2.0.2 – 17. Dezember 2026

**Geändert**

- **Neue Versionen:** Fountainizer fragt bei jedem Start nach einer neuen Version, nicht nur einmal am Tag; eine neue
  Version erscheint so beim ersten Start nach ihrem Erscheinen.
- **Linux-Paket für Fedora:** Der Befehl im Hinweis auf eine neue Version ist jetzt
  `sudo dnf upgrade --refresh fountainizer-editor`; ohne `--refresh` fand dnf die neue Version oft noch nicht.

## 2.0.1 – 17. Dezember 2026

**Behoben**

- **PDF:** Eine Dialogzeile oder ein Absatz, der länger als der Rest der Seite ist, geht auf der nächsten Seite
  weiter, statt unten über den Rand zu laufen.

## 2.0.0 – 17. Dezember 2026

**Neu**

- **Tab im Dialog:** Am Ende einer Dialogzeile beginnt Tab eine neue Dialogzeile, mitten im Text kommt der Rest in
  die neue Zeile. In einer leeren Zeile macht Tab eine Regieanweisung `()` mit dem Cursor zwischen den Klammern, ein
  zweites Tab macht wieder Dialog daraus. Enter in einer Regieanweisung geht darunter weiter, statt sie zu
  zerschneiden. Die Taste lässt sich unter *Einstellungen → Tastenkürzel* ändern.
- **Abschnitte und Synopsen:** `# Akt 1` und `= Worum es geht` werden erkannt, im Editor hervorgehoben und im neuen
  Reiter *Abschnitte* der Skriptdetails als Baum gezeigt. Gedruckt werden sie nicht, wie Fountain es vorsieht.
- **Kleinere Downloads:** Das Setup für Windows hat 61 statt 101 MB, das AppImage 85 statt 116 MB, die Pakete für
  Linux 70–76 statt 112–117 MB. Beim ersten Start packt Fountainizer keine 118 MB mehr in den Benutzerordner aus.

**Geändert**

- **Erzwungene Handlung:** Das `!` am Anfang einer Zeile (`!SCHNITT.`) wird nicht mehr mitgedruckt.
- **Szenennummern:** Eine geschriebene Nummer (`#12A#`) ändert die Zählung der übrigen Szenen nicht mehr.
  „Szenennummern festschreiben“ ersetzt nach einer Rückfrage alle Nummern.
- **Sprache der Drucke:** Figurenseite, Takes und „Seite“ in Kopf- und Fußzeile stehen in der Sprache des Editors,
  nicht mehr in der des Systems; die Takes jetzt auch auf Deutsch.
- **Kopf- und Fußzeile:** Hat ein Skript „Author“ und „Authors“ auf der Titelseite, stehen beide darin.
- **Ein Skript je Figur** wird schneller exportiert: Die Kopien entstehen gleichzeitig.
- Shift+Enter nach einer Dialogzeile setzt den Cursor gleich an den Platz des Dialogs.
- In der ersten Zeile eines Skripts ohne Titelseite schlägt der Editor beim Tippen die Schlüssel der Titelseite vor.

**Behoben**

- Enter nach einer schnell getippten Szenenüberschrift beginnt einen neuen Absatz, statt nur einen Zeilenumbruch zu
  machen.
- Die Figurenliste bleibt an ihrer Zeile, wenn Enter weit unten den Text scrollt.
- Im HTML ist der Abstand vor einer Szenenüberschrift so groß wie im PDF.

**Für Plugins: Plugin-API 2.0**

Plugins für 1.x laufen nicht mehr und müssen gegen die Plugin-API 2.0 neu gebaut werden.

- Zeilentypen und Erweiterungen des Parsers entstehen mit `context.parsing().lineType(id, name)` und
  `context.parsing().extension(id)`; Regeln antworten mit `line.match(type, length)`. Die Klassen der API
  (`CustomLineType`, `ParserExtension` …) sind jetzt Schnittstellen ohne Konstruktoren.
- `Parsing.parse(text, options)` fällt weg, `parse(text)` bleibt.
- `ScriptOptions.sort()` ist eine `CharacterOrder` statt `Options.SortMode`.
- Neu ist die Aktion `BuiltInAction.TAB_IN_DIALOGUE`.

## 1.1.0 – 15. Dezember 2026

**Neu**

- **Kopf- und Fußzeile:** Unter *Einstellungen → Seite* je drei Plätze (links, Mitte, rechts) für Titel, Autor,
  Vorlage, Datum, Fassung, Copyright, Dateiname oder Seitenzahl, mit Linien und Hintergrund nach Wahl. Zu lange Texte
  werden mit „…“ gekürzt. Kopf- und Fußzeile stehen nur auf den Seiten des Skripts.
- **Figuren markieren:** Beim Export die Namen einer oder mehrerer Figuren in eigener Farbe hinterlegt, alle in einem
  Skript oder ein Skript je Figur („name (FIGUR).pdf“).
- **Export-Einstellungen:** ein eigener Dialog, aus dem Export, den Skript-Eigenschaften und „Neues Skript“. Nummern
  für Szenen, Handlung, Übergänge, zentrierten Text und Lyrics, ihr Platz und Abstand je Element unter
  *Einstellungen → Seite*; Figurennamen fett, kursiv oder unterstrichen; mehrfache Leerzeilen beim Export
  zusammenfassen. Die Vorschau beachtet die Optionen des Skripts.
- **Szenennummern:** `#12A#` am Ende einer Szenenüberschrift wird erkannt und links und rechts im Rand gedruckt; im
  Editor grau, in der Szenenliste mit den gezählten Nummern. „Szenennummern festschreiben“ schreibt sie ins Skript.
- **Menü Hilfe:** die Fountainizer-Anleitung (F1), auch ohne Internet, mit den eingestellten Tastenkürzeln; ein
  Beispielskript mit allen Elementen von Fountain; Was ist neu, Fehler melden, Log-Ordner, Nach Updates suchen und
  Über. Unerwartete Fehler landen in einer Log-Datei und als Hinweis im Fenster.
- **Titelseite:** Enter am Ende einer Zeile schlägt die fehlenden Schlüssel vor (Title, Credit, Author …, danach die
  der Plugins); ein zweites Enter beendet die Titelseite.
- **`\*` und `\_`** heben eine Hervorhebung auf.
- **macOS:** das Menü in der Menüleiste des Systems, Texte mit ⌘, ⌥ und ⌃; Fountainizer auch als Disk-Image.

**Geändert**

- Die Figurenliste öffnet sofort und füllt sich, sobald der Text gelesen ist; sie folgt dem Cursor, wenn der Text
  scrollt.
- Der Scrollbalken steht in der Akzentfarbe, solange er gezogen wird.

**Behoben**

- Lyrics sind in PDF, HTML und Vorschau kursiv.
- Dual Dialogue steht im HTML nebeneinander.
- Der Hinweis auf eine neue Version bricht seinen Text um, statt ihn abzuschneiden.

## 1.0.2 – 13. Dezember 2026

**Neu**

- **Linux-Pakete:** Fountainizer als rpm für Fedora, RHEL und verwandte Systeme und als deb für Debian, Ubuntu und
  verwandte Systeme, aus signierten Paketquellen: Neue Versionen kommen mit den übrigen Systemupdates. Wie man sie
  einrichtet, steht auf der [Website](https://segreeeen.github.io/fountainizer/de/#packages).
- **Autocomplete:** Enter (oder ein Klick) übernimmt den Namen und setzt den Cursor in die Zeile darunter, wo der
  Dialog hingehört.
- **Figuren vorgeschlagen:** Beginnt Enter einen neuen Absatz, nach Dialog, einer Szenenüberschrift oder in einer
  leeren Zeile, öffnet sich dort von selbst die Liste der Figuren. Abschalten unter *Einstellungen → Allgemein →
  Editor*.
- **Dialog sofort an seinem Platz:** Mit dem Drehbuch-Layout steht die Zeile unter einer Figur sofort an der Stelle
  des Dialogs, sobald der Cursor darin steht, und die Figur an ihrer; beim ersten Buchstaben springt nichts mehr.

**Geändert**

- Enter am Ende einer Handlung macht einen Zeilenumbruch, weil sie oft in der nächsten Zeile weitergeht; ein zweites
  Enter beginnt das nächste Element.

## 1.0.1 – 13. Dezember 2026

**Neu**

- **Neue Versionen:** Der Editor sagt Bescheid, wenn es eine neuere Version gibt, und öffnet ihren Download im
  Browser. Er fragt beim Start und höchstens einmal am Tag; unter *Einstellungen → Allgemein → Updates* lässt sich
  das abschalten, auf Entwicklungsversionen erweitern oder sofort nachschauen.
- **Figuren live umbenennen:** In den Skript-Details den Namen mit dem Schloss daneben entsperren. Jeder getippte
  Name steht dann sofort im ganzen Skript. Enter oder das Schloss übernimmt ihn, als ein Schritt zum Rückgängigmachen;
  Esc oder ein Klick woanders stellt alles wieder her.

**Behoben**

- Zwei Zeilen mit demselben Namen untereinander (FELIX, dann FELIX) sind eine Figur und was sie sagt, ein Take,
  nicht zwei Figuren.
- Beim Umbenennen einer Figur, deren Name ein @ braucht (etwa McCLANE), wird das @ nach der ganzen Zeile gesetzt oder
  entfernt, auch in Zeilen mit mehreren Figuren oder Kurznamen.
- Das Autocomplete setzt bei Figurennamen mit Kleinbuchstaben (McCLANE) beim Übernehmen ein @ davor.

## 1.0.0 – 13. Dezember 2026

Das erste Release: der Editor für Drehbücher und Hörspiele in Fountain, mit dem formatierten Skript neben dem Text
beim Tippen, Export als PDF und HTML, Backups und Versionen, und Plugins. Downloads für Windows, Linux und macOS.

## Frühere Versionen

Der erste Fountainizer von 2015 (Versionen 0.5-001 bis 0.5-004), vor dem heutigen Editor: Fountain-Grundsyntax,
Dateien und Links per Drag and Drop, PDF-Druck mit Seiten- und Zeilennummern, Statistik der Takes je Figur, ein
Skript nur mit den Szenen einer Figur, Abkürzungen für Namen (`THE MAN = M`) und das Icon von Boris Baumann. Die
Einzelheiten stehen im [englischen Changelog](https://segreeeen.github.io/fountainizer/changes/#earlier-versions).
