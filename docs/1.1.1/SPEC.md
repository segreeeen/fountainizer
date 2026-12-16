# Fountainizer 1.1.1 – Spezifikation

Was aus 1.1.0 übrig ist: die kleinere Auslieferung (1), die Anleitung auf der Website (2), zwei Lücken im Parser,
die beim Beispielskript aufgefallen sind (3), und die Vereinfachungen aus dem Review von 1.1.0, die noch offen sind
(4, 5).

**Kern-Code:** Die Punkte 3 und 4 ändern den Kern. Mit der Freigabe dieser Spec sind genau die dort aufgeführten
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

## 7. Texte der Drucker

Die Drucker schreiben ihre Texte als Strings in den Code, wählen die Sprache selbst nach der Systemsprache, und
jeder Text steht zweimal da, im PDF- und im HTML-Drucker:

| Text | Wo |
|---|---|
| Überschrift der Figurenseite: „Figuren“ / „Characters“ | `CharacterPager` (PDF), `HtmlPrinter` |
| Angaben der Figurenseite: „Geschlecht“, „Eigenschaften“, „Hintergrund“ / „Gender“, „Traits“, „Background“ | `CharacterPageText` (in beiden) |
| Geschlechter: „male“ wird „männlich“, „female“ „weiblich“, „diverse“ „divers“, „unknown“ „unbekannt“ | `CharacterPageText.genderText` (in beiden); dieselbe Übersetzung wie `Gender` im Editor |
| Seitenzahl in Kopf- und Fußzeile: „Seite 12“ / „Page 12“ | `PdfHeaderFooter.pageLabel`, `HtmlHeaderFooter.pageLabel` |
| die Sprache selbst: `Locale.getDefault()` an drei Stellen je Drucker | `CharacterPageText.german`, `pageLabel`, `CharacterPager` |

**Die Texte gehören dem Editor.** Die Figurenseite und die Kopf- und Fußzeile sind nicht Teil von Fountain,
sondern etwas, das Fountainizer dazugibt. Ihre Wörter gehören deshalb dem, der sie dazugibt, nicht den Druckern; so
wie Erweiterungen die Namen ihrer Zeilenarten selbst mitbringen und die Drucker sie nur drucken.

1. **API:** eine Schnittstelle für die gedruckten Wörter, die die Drucker über die `Options` bekommen: der Titel der
   Figurenseite, die Bezeichnung jeder Angabe (Geschlecht, Eigenschaften, Hintergrund), ein Geschlecht, wie es
   gedruckt wird („male“ als „männlich“), und die Seitenzahl in Kopf- und Fußzeile („Seite 12“).
2. **Drucker:** drucken, was sie bekommen. Ihre Wörter, `CharacterPageText.german`, `genderText` und `pageLabel`
   fallen weg; kein Drucker fragt mehr nach der Systemsprache.
3. **Editor:** setzt die Schnittstelle um, aus `messages.properties` und `messages_de.properties` und mit `Gender`.
   Die Übersetzung der Geschlechter gibt es dann nur noch einmal, im Editor. Die Sprache des Editors gilt auch für
   den Druck, Vorschau und Export haben immer dieselbe.
4. **Einfache Oberfläche:** ruft die Drucker auch auf und gibt die Wörter selbst; sie hat keine Textdateien und
   bekommt eine kleine eigene Umsetzung.
5. **Formate von Plugins** bekommen dieselben Wörter über die `Options`, ohne eigenes Zutun.

Meldungen im Code (Ausnahmen, Log) bleiben Englisch, wie die Coding Guidelines es sagen.

Die Ausnahme in den Coding Guidelines (1. Sprache: „Inhalte von Dokumenten (z. B. „Character Index“ im PDF/HTML)
sind keine Oberfläche und bleiben vorerst Englisch“) stimmt schon heute nicht mehr und fällt mit diesem Punkt weg.

**Kern:** `fountainizer-api` (die Schnittstelle und eine Methode in `Options`), `fountainizer-printer-pdf`,
`fountainizer-printer-html`.

## 6. Reihenfolge des Baus

1. Vereinfachungen im Kern (4), dann die Texte der Drucker (7), dann die Vereinfachungen im Editor (5)
2. Fountain: Abschnitte, Synopsen, erzwungene Handlung (3), danach das Beispielskript ergänzen
3. Anleitung auf der Website (2)
4. Auslieferung verkleinern (1): zuletzt, weil sie alles andere mit misst

Jeder Punkt auf einem eigenen Branch von `master`, wie bisher.
