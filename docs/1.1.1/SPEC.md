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

**Kern:** `fountainizer-api` (`LineNumbers`, `PageLayout`, eine Methode für Text ohne Markup),
`fountainizer-parser-fountain` (Titelschlüssel), `fountainizer-printer-html`.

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
   abfangen, Navigation zurücksetzen).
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

## 6. Reihenfolge des Baus

1. Vereinfachungen im Kern (4), dann im Editor (5)
2. Fountain: Abschnitte, Synopsen, erzwungene Handlung (3), danach das Beispielskript ergänzen
3. Anleitung auf der Website (2)
4. Auslieferung verkleinern (1): zuletzt, weil sie alles andere mit misst

Jeder Punkt auf einem eigenen Branch von `master`, wie bisher.
