# Fountainizer 2.0.0 – Spezifikation

Was aus 1.1.0 übrig ist: die kleinere Auslieferung (1), die Anleitung auf der Website (2), zwei Lücken im Parser,
die beim Beispielskript aufgefallen sind (3), und die Vereinfachungen aus dem Review von 1.1.0, die noch offen sind
(4, 5), und die Figurenseite mit den Texten der Drucker (7).

**Kern-Code:** Die Punkte 3, 4 und 7 ändern den Kern. Mit der Freigabe dieser Spec sind genau die dort aufgeführten
Änderungen freigegeben, nicht mehr.

---

## 1. Die Auslieferung verkleinern

**Heute** (App für macOS, Apple Silicon, als ZIP: 106 MB; die anderen ähnlich):

| Teil | gepackt |
|---|---|
| Java-Laufzeit (`runtime/lib/modules`) | 40 MB |
| `javafx-web` (WebView, für die HTML-Vorschau) | 40 MB |
| JVM (`libjvm`) | 6 MB |
| übrige JavaFX-Teile | 10 MB |
| PDFBox, FontBox, RichTextFX und andere | 9 MB |

**Vorgehen:** Jeder Weg wird gemessen und nur genommen, wenn der Editor danach alles kann wie vorher. Ergebnis
als Tabelle vorher/nachher in dieser Spec.

1. **Weniger Module in der Laufzeit:** mit `jdeps` prüfen, welche Module der Editor, die Bibliotheken und die
   Plugin-API wirklich brauchen; alles andere raus. Plugins können nur Module nutzen, die die Laufzeit hat: Welche
   das sind, steht dann in der Plugin-Anleitung.
2. **Doppelt gepackt vermeiden:** jlink packt die Module heute selbst (`--compress=zip-6`); danach packt die ZIP,
   das AppImage oder die DMG noch einmal, was kaum etwas bringt. Ungepackt in jlink und dafür stärker im Archiv
   ergibt meist eine kleinere Datei. Wird je Format gemessen (ZIP, AppImage mit xz/zstd, DMG mit ULFO/ULMO, NSIS mit
   LZMA).
3. **Nur nötige Teile von JavaFX:** `javafx-media` wird nur von WebView gebraucht. Prüfen, ob es mit WebView
   wegfallen kann (eher nicht).
4. **Native Dateien kürzen:** `--strip-debug` heute nur für Linux; für Windows und macOS prüfen, ob ein `strip`
   möglich ist, ohne Signaturen von Apple zu brechen.
5. **Schriften:** Nur die Schnitte mitliefern, die gebraucht werden.

**Nicht ohne Rückfrage:** Die HTML-Vorschau aufgeben (WebView, 40 MB). Das wäre der größte Brocken, aber sie ist
eine Funktion. Ergebnis der Messung entscheidet, ob wir darüber reden.

**Kein Kern.**

**Gemessen** (Stand 2.0.0-SNAPSHOT, App für macOS arm64, als ZIP):

| Weg | Ergebnis |
|---|---|
| 1. Weniger Module | Nur was `jdeps` findet, dazu Zeichensätze und Sprachdaten: 3–4 MB weniger. `java.desktop` brauchen JavaFX und PDFBox ohnehin. Plugins könnten dann Teile von Java SE nicht nutzen: nicht genommen. |
| 2. Doppelt gepackt | Die Laufzeit ungepackt aus jlink und JavaFX in der Laufzeit statt als JARs: siehe unten. Genommen. |
| 3. Teile von JavaFX | `javafx.web` verlangt `javafx.media`: geht nicht. |
| 4. Native Dateien | `libjvm` und `libjfxwebkit` haben kaum noch Symbole und sind signiert; `strip` bräche die Signatur und spart höchstens 1,5 MB: nicht genommen. |
| 5. Schriften | Nur die vier Schnitte von Courier Prime (0,4 MB), alle gebraucht: nichts zu holen. |

Der größte Brocken war WebKit: eine Datei von 108 MB in `javafx-web.jar`, im JAR gepackt auf 38 MB. Ein Archiv
außen herum konnte daran nichts mehr tun; ungepackt schafft xz sie auf 23 MB. Darum kommt JavaFX jetzt aus den
jmods von Gluon in die Laufzeit der eigenständigen Versionen, und jlink packt nicht mehr selbst. JavaFX packt seine
nativen Dateien dann auch nicht mehr beim ersten Start nach `~/.openjfx/cache` aus (dort lagen 118 MB). Dazu: ZIP mit
`-9`, das AppImage mit zstd 19 und Blöcken von 1 MiB, das deb mit xz, das rpm ausdrücklich mit zstd 19, die DMG mit
ULMO statt UDZO.

| Datei | vorher | nachher |
|---|---|---|
| Windows Setup | 100,7 MB | 61,0 MB |
| Windows portabel (ZIP) | 104,7 MB | 92,9 MB |
| Linux AppImage | 116,0 MB | 84,8 MB |
| Linux rpm | 112,4 MB | 75,9 MB |
| Linux deb | 116,6 MB | 70,1 MB |
| macOS arm64 (ZIP) | 105,9 MB | 93,9 MB |
| macOS x64 (ZIP) | 108,3 MB | 96,3 MB |
| macOS DMG arm64 / x64 | 108,8 MB / – | 66,9 MB / 71,3 MB |
| minimal (ohne Laufzeit) | 55–63 MB | unverändert |

Ausgepackt ist die App größer (macOS: 259 MB statt 124 MB), dafür entfallen die 118 MB im Cache von JavaFX.

## 2. Die Anleitung auf der Website

Die Fountainizer-Anleitung aus dem Menü „Hilfe“ (`help/guide.de.html`, `help/guide.en.html` im Editor) steht auch
auf der Website, Deutsch und Englisch, mit den Standard-Tastenkürzeln an der Stelle von `<!-- shortcuts -->`.
`_tools/build.py` auf `gh-pages` baut sie aus den Dateien des Editors, damit es nur eine Fassung gibt.

**Kein Kern.**

**Stand:** erledigt (gh-pages 68d8e85).

## 3. Fountain: Abschnitte, Synopsen und erzwungene Handlung

Beim Beispielskript aufgefallen; dort heute weggelassen.

1. **Abschnitte** (`# Akt 1`) und **Synopsen** (`= Worum es geht`) werden als Handlung gedruckt. Fountain sieht sie
   nur im Editor vor: im Druck fehlen sie, im Editor und in der Szenenliste sind sie zu sehen.
2. **Erzwungene Handlung:** Das `!` am Anfang (`!SCHNITT.`) wird mitgedruckt. Es gehört zur Markierung und fällt im
   Druck weg.

Danach kommen beide in das Beispielskript.

**Kern:** `fountainizer-parser-fountain` (Erkennung), `fountainizer-printer-pdf` und `fountainizer-printer-html`
(nicht drucken bzw. ohne `!`), gegebenenfalls neue Werte in `LineType`.

## 4. Vereinfachungen im Kern

Aus dem Review von 1.1.0. Kein Verhalten ändert sich; die Tests bleiben, wie sie sind.

1. **Takenummern im HTML:** `HtmlPrinter.numberOf` nimmt die Takenummer aus `LineNumbers` wie der PDF-Drucker, ohne
   eigenen Zweig für `CHARACTER`. `LineNumbers.of(content, …)` direkt mit dem `Content` (er ist `Iterable`) statt
   über `Stream.iterate`, und ohne das veränderliche Feld `numbers` als Platzhalter.
2. **Titelschlüssel einheitlich:** Der Parser legt die Schlüssel der Titelseite unter ihrem eigentlichen Namen ab
   (`authors` → `author`, `date` → `draft date`). Dann fallen die Doppelnamen in `PageLayout.HeaderFooter.text` und
   `TitleKeys.SAME_AS` im Editor weg. `getCustomTitlePageFields` wird aus `getTitlePageFields` abgeleitet.
3. **Text ohne Markup an einer Stelle:** `HeaderFooter.plainText`, `ScriptDocument.withoutMarkup` und der Filter in
   `HtmlPrinter.textParts` tun dasselbe; eine Methode in der API.
4. **Konstruktor von `PageLayout` mit fünf Werten:** prüfen, ob er für Plugins noch gebraucht wird, die mit 1.0
   gebaut sind; sonst entfernen.

**Stand nach dem Umbau der API auf reine Schnittstellen** (die API enthält keinen Code mehr, siehe
`fountainizer-api/CLAUDE.md`):

1. Erledigt durch den Umbau: Der Parser zählt alle Nummern (`Line.getNumber()`), beide Drucker nehmen sie;
   `LineNumbers` gibt es nicht mehr.
2. Gebaut: `TitleParser.key` legt jeden Schlüssel unter einem Namen ab („Authors“ unter `author`, „Date“ unter
   `draft date`); die Doppelnamen in beiden Kopf- und Fußzeilen und `TitleKeys.SAME_AS` im Editor sind weg, der
   Editor fragt den Parser. Hat ein Skript „Author“ und „Authors“, stehen in Kopf- oder Fußzeile jetzt beide.
   `getCustomTitlePageFields` bleibt eine eigene Liste: Sie ist nach der Schreibweise der Erweiterung geordnet,
   `getTitlePageFields` nach dem Namen des Parsers; daraus ableiten würde ihre Schlüssel ändern.
3. Gebaut, anders als oben: keine Methode mit Code in der API, sondern `Line.getPlainText()`, vom Parser
   umgesetzt. Die Kopien in beiden Kopf- und Fußzeilen und in `ScriptDocument` sind weg. `HtmlPrinter.textParts`
   bleibt: Es behält die Teile mit ihrer Hervorhebung, das ist etwas anderes.
4. Entfällt: `PageLayout` ist eine Schnittstelle ohne Konstruktor.

**Kern:** `fountainizer-api` (`Line.getPlainText()`), `fountainizer-parser-fountain` (Titelschlüssel, Text ohne
Markup), `fountainizer-printer-pdf` und `fountainizer-printer-html` (Kopf- und Fußzeile).

## 5. Vereinfachungen im Editor

Aus dem Review von 1.1.0. Kein Verhalten ändert sich, außer wo es dabei steht.

1. **Titelseite an einer Stelle:** `TitlePage` bekommt eine Methode wie `contains(lines, line)` nach der Regel des
   Parsers (erster Schlüssel bekannt oder von einem Plugin); `LineEdits.inTitlePage` und `TitleKeys` bauen darauf.
2. **`ScriptOptions`:** `numbered` enthält auch `CHARACTER`, `takeNumbers()` wird daraus gelesen; Wortlisten in den
   Eigenschaften mit einem gemeinsamen `readWords`/`writeWords`. `Numbering` wird kleiner, `PrintOptionsForm`
   sammelt alle Kästchen.
3. **Skriptname:** wird gesetzt, wo die Optionen entstehen (`ScriptOptions.applyTo` oder `ExportSettings`), statt
   durch `PreviewDocument`, `PdfPreview` und `Exporter` gereicht zu werden.
4. **Einzelne Leerzeilen:** eine Option in `Options`, die die Drucker beachten, statt den Text vorher umzuschreiben
   (`BlankLines`). Bleibt nur beim Export; die Vorschau setzt sie nicht. (Kern: eine Option in `Options`, PDF und
   HTML.)
5. **Links im WebView:** ein gemeinsamer Wächter für `GuideWindow` und `plugin/WebNode` (Adresse prüfen, Popups
   abfangen, Navigation zurücksetzen). Die Adresse prüfen beide schon gemeinsam (`common/BrowserAddress`); offen
   sind Popups und Navigation.
6. **Szenennummer im Editor:** `ScriptHighlighter` nimmt `getSceneNumber()` der gelesenen Überschrift statt der
   kopierten Regex `SCENE_NUMBER_AT_END`.
7. **Ein Skript je Figur:** `Exporter` schreibt die Kopien parallel, die Ergebnisse in der bisherigen Reihenfolge.
8. **`CharacterMarks`:** einen Farbwähler nur für gewählte Zeilen, oder eine `ListView`.
9. **Log-Datei:** `EditorLog.RotatingFileHandler` hält die Datei offen und zählt die Größe mit.
10. **Szenennummern festschreiben:** nimmt das letzte Lesen des Parsers, wenn es zum Text passt, sonst liest es ohne
    Hervorhebung (`ScriptDocument`, `ScriptView`).
11. **`ExportSettings.of`:** weniger Fabrikmethoden; `ExportOptionsChoice` bekommt eine `List<String>` statt eines
    `Supplier`.
12. **Umgebrochener Text in Dialogen:** `DialogParts.wrapped(String, width)` für `UpdateNotice`, `HelpDialogs` und
    `ExportOptionsChoice`.
13. **Ressourcen lesen und HTML escapen:** eine gemeinsame Stelle für `HelpPages.read`/`escape`,
    `PreviewDocument.readResource` und `HangWindow`.

**Kein Kern**, außer 4.

## 7. Seiten des Aufrufers: Figurenseite und Texte der Drucker

### 7.1 Heute

Die Drucker wissen, was eine Figurenseite ist: Sie wählen die Figuren und die Angaben, schreiben ihre Wörter als
Strings in den Code, wählen die Sprache selbst nach der Systemsprache, und alles steht zweimal da, im PDF- und im
HTML-Drucker:

| Text | Wo |
|---|---|
| Überschrift der Figurenseite: „Figuren“ / „Characters“ | `CharacterPager` (PDF), `HtmlPrinter` |
| Angaben der Figurenseite: „Geschlecht“, „Eigenschaften“, „Hintergrund“ / „Gender“, „Traits“, „Background“ | `CharacterPageText` (in beiden) |
| Geschlechter: „male“ wird „männlich“, „female“ „weiblich“, „diverse“ „divers“, „unknown“ „unbekannt“ | `CharacterPageText.genderText` (in beiden); dieselbe Übersetzung wie `Gender` im Editor |
| Takes neben dem Namen: „1 Take“, „12 Takes“, nur Englisch | `CharacterPager.takes`, `HtmlPrinter` |
| Seitenzahl in Kopf- und Fußzeile: „Seite 12“ / „Page 12“ | `PdfHeaderFooter.pageLabel`, `HtmlHeaderFooter.pageLabel` |
| die Sprache selbst: `Locale.getDefault()` an drei Stellen je Drucker | `CharacterPageText.german`, `pageLabel`, `CharacterPager` |

### 7.2 Entscheidung: Die Drucker drucken Seiten, die der Aufrufer anmeldet

Die Figurenseite ist nicht Teil von Fountain, sondern etwas, das Fountainizer dazugibt. Sie gehört deshalb dem, der
sie dazugibt: dem Editor. Die Drucker bekommen dafür einen Weg, wie der Parser für Zeilen: **Der Aufrufer meldet
zusätzliche Seiten an, mit ihrem Inhalt und ihrem Aufbau, und die Drucker drucken sie**, ohne zu wissen, was sie
sind. Die Figurenseite ist die erste solche Seite.

Die Aufteilung der Arbeit:

- **Der Aufrufer beschreibt** den Inhalt und den Aufbau: welche Texte, in welcher Spalte, wie ausgerichtet und
  hervorgehoben, was zusammengehört und wo Leerzeilen stehen.
- **Der Drucker misst und setzt:** Er kennt Papier, Ränder und Schrift; er rechnet die Breite der Spalten aus,
  bricht Texte in ihrer Spalte um und verteilt alles auf Seiten. Der Aufrufer weiß nie, wie groß eine Seite ist.

### 7.3 API

Ein neues Paket `at.felixb.fountainizer.core.api.printer.page`, nur Schnittstellen und Aufzählungen:

```java
/** Pages a caller adds to a print. The printer asks for them while printing and lays them out as described. */
public interface AddedPages {
    /** Where in the print the pages go. */
    Place place();
    /** The pages for this script, as they are laid out; empty for none. */
    List<? extends PageContent> pages(ParserResult script);
}

/** Where added pages go: after the title page, before the script; or after the script. */
enum Place { AFTER_TITLE_PAGE, AFTER_SCRIPT }

/** What an added page prints, top to bottom; the printer breaks it onto as many pages as needed. */
interface PageContent { List<? extends Column> columns(); List<? extends Block> blocks(); }

/** A column of the page: as wide as its widest text, or the rest of the line. */
interface Column { Width width(); }
enum Width { FIT, FILL }

/** Rows kept together on one page if they fit, with empty lines before them. */
interface Block { int spaceBefore(); List<? extends Row> rows(); }

/** A printed line, wrapped if needed: its cells side by side. */
interface Row { List<? extends Cell> cells(); }

/** A text in a row: in which column it starts, over how many columns, aligned and emphasised how. */
interface Cell { String text(); int column(); int span(); Alignment alignment(); Set<TextEmphasis> emphasis(); }
enum Alignment { LEFT, CENTER, RIGHT }
```

`TextEmphasis` gibt es schon (fett, kursiv, unterstrichen).

**Seitenzahl:** `PageLayout.HeaderFooter` bekommt das Wort vor der Zahl, `String pageWord()` („Seite“, „Page“);
der Drucker setzt ein Leerzeichen und die Zahl dahinter. Kopf- und Fußzeile bleiben sonst, wie sie sind.

### 7.4 Anmelden

Die Fabriken der Drucker bekommen die Seiten neben den `Options`, so wie `FountainParserFactory.create` die
Erweiterungen bekommt:

```java
PdfPrinterFactory.createFilePrinter(options, List.of(characterPage)).printToFile(script, file);
```

Der Editor baut seine Drucker an einer Stelle, wie `script/Parsers` den Parser: Export (`print/Exporter`) und
Vorschau (`preview/PdfPreviewDocument`, `preview/PreviewDocument`) bekommen immer dieselben Seiten.

### 7.5 Wie die Drucker drucken

1. **Reihenfolge:** Titelseite; dann die Seiten aller angemeldeten `AddedPages` mit `AFTER_TITLE_PAGE`, in der
   Reihenfolge der Anmeldung; dann das Skript; dann die mit `AFTER_SCRIPT`. `pages(script)` wird bei jedem Druck
   gefragt, mit dem Skript, das gerade gedruckt wird.
2. **Spalten:** Eine `FIT`-Spalte ist so breit wie ihr breitester Text (aus Zellen, die nur sie belegen) und ein
   kleiner Abstand; die `FILL`-Spalten teilen sich den Rest.
3. **Zellen:** Ein Text wird in der Breite seiner Spalten umgebrochen, zwischen Wörtern, ein zu langes Wort in sich;
   `\n` beginnt eine neue Zeile. Eine Zeile ist so hoch wie ihre längste Zelle.
4. **Seitenumbrüche:**
   1. Jeder `PageContent` beginnt auf einer neuen Seite.
   2. Ein Block wird zusammengehalten: Passt er nicht mehr auf die Seite, kommt er ganz auf die nächste.
   3. Ein Block, der länger ist als eine ganze Seite, läuft weiter; der Drucker bricht ihn zwischen Zeilen.
   4. Leerzeilen vor einem Block (`spaceBefore`) entfallen oben auf einer Seite.
5. **Ohne Seitenzahl, Kopf- und Fußzeile** wie heute auf der Figurenseite.
6. **Gleich in PDF und HTML:** Beide setzen dieselbe Beschreibung um. Was heute im `CharacterPager` und in der
   Figurenseite des `HtmlPrinter` steht, wird dieser allgemeine Satz.

### 7.6 Die Figurenseite im Editor

Der Editor setzt `AddedPages` für die Figurenseite um, mit kleinen eigenen Records für die Schnittstellen. Der
Aufbau wie heute:

- **Spalten:** Bezeichnung (`FIT`), Text (`FILL`), Takes (`FIT`).
- **Überschrift:** eine Zeile mit einer Zelle über alle Spalten, mittig, fett, in Großbuchstaben: „FIGUREN“.
- **Je Figur ein Block:** zuerst der Name, fett, über die ersten beiden Spalten, und rechtsbündig „12 Takes“; dann
  eine Zeile je notierter Angabe, die Bezeichnung kursiv mit Doppelpunkt, der Text über den Rest.
- **Leerzeile** vor jeder Figur, wenn irgendeine Figur eine der gewählten Angaben notiert hat.
- **Wörter** aus `messages.properties`/`messages_de.properties` (die Schlüssel `characters.field.*` gibt es schon;
  neu: die Überschrift und „Take“/„Takes“); Geschlechter über `Gender`. Die Übersetzung der Geschlechter gibt es
  dann nur noch einmal. Die Sprache des Editors gilt auch für den Druck.
- **Ob gedruckt wird und welche Angaben:** die Einstellungen des Editors (`ScriptOptions`), wie heute.

Eine Abweichung ist möglich: Heute hängt der Platz für den Namen von den eigenen Takes der Figur ab, danach von der
breitesten Takes-Angabe. Das betrifft nur Namen, die umbrechen.

### 7.7 Was wegfällt, was bleibt

1. **Drucker:** `CharacterPageText` (in beiden), `pageLabel` (in beiden), die Wörter und jede Frage nach der
   Systemsprache. Die Drucker kennen keine Figuren, Angaben, Geschlechter und Takes mehr.
2. **`Options.printCharacterPage()` und `characterPageDetails()`:** Die eingebauten Drucker lesen sie nicht mehr.
   Sie bleiben trotzdem, weil Formate von Plugins (`ExportWriter`) über die `Options` erfahren, was der Benutzer
   drucken will, und `ScriptOptions` der Plugin-API sie weitergibt. Damit bleibt auch `CharacterPageDetail`.
3. **Einfache Oberfläche:** meldet keine Seiten an und druckt ohne Figurenseite; sie wird mit der Aufteilung des
   Parsers gelöscht.
4. **Coding Guidelines:** Die Ausnahme in 1. Sprache („Inhalte von Dokumenten (z. B. „Character Index“ im PDF/HTML)
   sind keine Oberfläche und bleiben vorerst Englisch“) fällt weg.

Meldungen im Code (Ausnahmen, Log) bleiben Englisch, wie die Coding Guidelines es sagen.

### 7.8 Tests

1. **Drucker:** Der allgemeine Satz wird mit einer Testseite geprüft, für PDF und HTML: Spaltenbreiten, Umbruch in
   Zellen, Block auf die nächste Seite, Block länger als eine Seite, keine Leerzeile oben, Reihenfolge der Plätze.
   Die bisherigen Tests der Figurenseite in `PdfPagesTest`, `HtmlPagesTest` und `HtmlOptionsTest` werden zu diesen
   Tests oder ziehen in den Editor.
2. **Seitenzahl:** Die Tests, die heute die Systemsprache auf Deutsch stellen (`PdfHeaderTest`, `HtmlHeaderTest`),
   geben stattdessen `pageWord()` „Seite“.
3. **Editor:** Die Figurenseite baut die richtige Beschreibung: Überschrift, Name und Takes, nur notierte Angaben,
   Geschlecht übersetzt, Leerzeilen nur wenn Angaben da sind, nichts ohne Figuren oder wenn abgewählt.
4. **Vergleich:** Ein Beispielskript vor und nach dem Umbau als PDF und HTML gedruckt; die Figurenseite sieht gleich
   aus (bis auf die Abweichung aus 7.6).

### 7.9 Später

- **Seiten aus Plugins:** Plugins melden eigene Seiten an (Besetzungsliste, Requisiten), über die Plugin-API, mit
  Bausteinen für die Records. Ein eigener Punkt, mit neuer Version der Plugin-API.
- **Formate von Plugins** bekommen die angemeldeten Seiten nicht; wer die Drucker selbst aufruft, meldet seine
  Seiten selbst an.

**Kern:** `fountainizer-api` (das neue Paket, `pageWord()`), `fountainizer-printer-pdf`, `fountainizer-printer-html`.

## 6. Reihenfolge des Baus

1. Vereinfachungen im Kern (4): erledigt
2. Seiten des Aufrufers: Figurenseite und Texte der Drucker (7): erledigt
3. Dialekte: reines Fountain im Parser, Fountainizer als Dialekt im Editor (eigene Spec:
   `docs/parser-split/SPEC.md`): erledigt
4. Fountain: Abschnitte, Synopsen, erzwungene Handlung (3), im reinen Parser; danach das Beispielskript ergänzen:
   erledigt
5. Vereinfachungen im Editor (5): erledigt
6. Auslieferung verkleinern (1): zuletzt, weil sie alles andere mit misst: erledigt

Die Anleitung auf der Website (2) ist erledigt.

Jeder Punkt auf einem eigenen Branch von `master`, wie bisher.
