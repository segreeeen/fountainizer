# editorUI – Spezifikation

Status: Entwurf, wird gemeinsam verfeinert.

## 1. Ziel

editorUI ist ein Desktop-Editor für Fountain-Skripte (Drehbuch und Hörspiel). Man schreibt das Skript direkt
im Programm und sieht beim Schreiben, wie Fountainizer den Text versteht und wie das Ergebnis aussieht.

## 2. Abgrenzung

- editorUI ist eine **eigenständige Anwendung** im neuen Modul `fountainizer-gui-editorui`.
- Sie steht vorerst **neben** `fountainizer-gui-simplegui` und **ersetzt** simplegui, **sobald editorUI gut genug
  ist**. Das entscheidet Felix. Bis dahin werden beide gepflegt.
- editorUI nutzt Parser und Printer nur über ihre öffentliche API (`fountainizer-api`, die Factories).
  Nötige Änderungen am Core (API, Parser, Printer) werden einzeln beschrieben und abgestimmt, siehe Abschnitt 6.
- Der Editor ist **kein WYSIWYG-Editor**. Der Text bleibt reiner Fountain-Text, alle Markup-Zeichen
  (`@`, `>`, `~`, `*`, `_`, `/* */` …) bleiben sichtbar.

## 3. Plattform

- JavaFX-Desktop-Anwendung, Java 21, JPMS-Modul wie die übrigen Module.
- Editor-Komponente: **RichTextFX** (`CodeArea`).
- HTML-Vorschau: **JavaFX `WebView`** (Modul `javafx.web`).
- PDF-Vorschau: Seiten werden mit **PDFBox** (`PDFRenderer`) als Bilder gerendert und angezeigt. PDFBox ist über
  `fountainizer-printer-pdf` ohnehin dabei; editorUI braucht es zusätzlich direkt als Abhängigkeit.
- Oberfläche **Deutsch oder Englisch, je nach Sprache des Betriebssystems** (siehe `docs/CODING_GUIDELINES.md`,
  Abschnitt 1).
- Linux, Windows und macOS sollen unterstützt werden (Verpackung analog zu simplegui: jlink, AppImage, Export).

## 4. Funktionen

### 4.1 Syntax-Highlighting

Der Editor färbt den Text nach den Zeilentypen ein, die der Fountainizer-Parser erkennt (`LineType`):
Scene Heading, Character, Dialogue, Parenthetical, Transition, Action, Lyrics, Centered, Page Break,
Kommentare/Boneyard und Titelseite.

- **Zeilentyp:** kommt aus dem Ergebnis des echten Parsers, nicht aus einer eigenen Nachbildung der Regeln.
  Was der Editor anzeigt, entspricht damit dem, was gedruckt wird. Geparste Zeilen und Editorzeilen werden
  über `Line.getLineNr()` einander zugeordnet (Zeile im Originaltext, siehe 4.3).
- **Emphasis:** wird direkt im Editor erkannt und dargestellt, ohne Umweg über die API:
  `*text*` kursiv, `**text**` fett, `***text***` fett und kursiv, `_text_` unterstrichen.
  Die Markup-Zeichen bleiben stehen und werden mit formatiert.
- **Neu parsen:** nach **jedem Tastendruck**.
- **Farben:** aus der gewählten Farbpalette, siehe 4.10.

### 4.2 Live-Vorschau

Neben dem Editor zeigt eine Vorschau das formatierte Skript (wo, bestimmt die Anordnung des Fensters, 4.18). Man kann zwischen zwei Ansichten **umschalten**:

| | HTML (Standard) | PDF |
|---|---|---|
| erzeugt mit | `fountainizer-printer-html` | `fountainizer-printer-pdf` |
| aktualisiert | nach **250 ms** Schreibpause | im Hintergrund, nach **500 ms** Schreibpause |
| folgt dem Cursor | ja | **nein** |

Für beide Ansichten gilt:
- Es gelten die **Standardoptionen**, mit denen auch der Export-Dialog vorbelegt ist (Take-Nummern,
  Seitennummern, keine hervorgehobene Figur …), mit einer Ausnahme:

  Die Vorschau zeigt **immer Titelseite und Figurenseite**, unabhängig von den Export-Optionen. Das ist der
  angestrebte Normalzustand eines Skripts, so wie es exportiert werden sollte. Dafür setzt die Vorschau
  `printTitlePage()` und `printCharacterPage()` immer (siehe 6.2). Hat das Skript keine Titelseite bzw. keine
  Figuren, lassen beide Printer die Seite weg (keine leeren Seiten).
- Beim Aktualisieren bleibt die Scroll-Position erhalten.

Nur HTML:
- Das Highlighting kommt bei jedem Tastendruck, die HTML-Vorschau nach einer kurzen Schreibpause: Die Seite eines
  langen Skripts zu laden und in Seiten aufzuteilen dauert im FX-Thread spürbar (gemessen: `bigfish`, 155 Seiten,
  ca. 260 ms; `DasUrteil`, 307 Zeilen, ca. 20–40 ms) und würde das Tippen ruckeln lassen.
- Die Vorschau **folgt dem Cursor**: Die Zeile, in der der Cursor steht, wird in der Vorschau sichtbar
  gescrollt (und markiert). Grundlage ist das Attribut `data-line` im HTML (siehe 6.1).

Nur PDF:
- Umschalten über zwei Schaltflächen „HTML“ / „PDF“ über der Vorschau. Aktualisiert wird nur die sichtbare
  Vorschau; beim Umschalten zeigt sie sofort den neuesten Stand.
- Es werden nur die sichtbaren Seiten als Bild gerendert (ein langes Skript hat über 150 Seiten). Die Position
  bleibt beim Aktualisieren auf derselben Seite.
- Das PDF braucht deutlich länger als das HTML (gemessen mit `samples/bigfish.txt`, 155 Seiten: Parsen ca. 10 ms,
  HTML ca. 3 ms, PDF ca. 285 ms). Deshalb wird es im Hintergrund erzeugt und blockiert das Tippen nicht.
  Highlighting und HTML-Vorschau bleiben bei jedem Tastendruck.

### 4.3 Zeilenzuordnung

`Line.getLineNr()` ist die Zeile im Originaltext, gezählt ab 0. Die im Editor angezeigte Zeilennummer ist
`getLineNr() + 1`. (Der Absatzindex in RichTextFX zählt wie `getLineNr()` ab 0.)

Diese Zuordnung wird von Highlighting (4.1) und Cursor-Synchronisation (4.2) gemeinsam genutzt.

### 4.4 Export

Ein **Export-Dialog** erzeugt PDF und/oder HTML. Dort sind alle Optionen wählbar, die simplegui heute anbietet
(Take-Nummern, Seitennummern, Titelseite, Figurenseite, Sortierung der Figuren, hervorgehobene Figur).

Umsetzung (Schritt 7):

- **Datei > Exportieren…** (Strg+E) exportiert den Tab im Vordergrund. Exportiert wird der **Text im Editor**,
  auch mit Änderungen, die noch nicht gespeichert sind.
- Dialog: Formate (PDF, HTML), Ordner mit „Ändern…“ und die Namen der Dateien, die entstehen, dann Inhalt:
  Titelseite, Figurenseite (sortiert nach Name oder nach Anzahl der Takes), Take-Nummern, Seitenzahlen, Figur
  hervorheben (Auswahl aus den Figuren des Skripts) und „Dateien danach öffnen“. Die Optionen gelten für PDF und
  HTML.
- **Ziel:** beim ersten Export neben der Datei mit ihrem Namen (`bigfish.fountain` → `bigfish.pdf`), für ein Skript
  ohne Datei im zuletzt benutzten Ordner mit seinem Platzhalternamen. Danach merkt sich jeder Tab sein Ziel für die
  Sitzung.
- Gibt es eine Datei schon, wird gefragt, ob sie überschrieben wird.
- Die Optionen merkt sich der Editor für den nächsten Export (`export.*` in `settings.properties`); die
  hervorgehobene Figur nur, wenn das nächste Skript sie auch hat.
- Exportiert wird im Hintergrund; danach werden die Dateien im Programm des Systems geöffnet oder, ohne „danach
  öffnen“, ihre Pfade angezeigt.

### 4.5 Datei-Handling

- Neu, Öffnen, Speichern, Speichern unter.
- Liste der zuletzt geöffneten Dateien.
- **Keine Warnung** bei ungespeicherten Änderungen, weder beim Schließen eines Tabs noch eines Fensters oder
  der Anwendung. Grund: In editorUI kann nichts verloren gehen (siehe 4.7).
- Menü **Datei**: Neu (Strg+N), Öffnen… (Strg+O, mehrere Dateien auf einmal), Zuletzt geöffnet, Speichern
  (Strg+S), Speichern unter… (Strg+Umschalt+S), Tab schließen (Strg+W).
- Eine Datei, die schon offen ist, wird nicht ein zweites Mal geöffnet; ihr Tab kommt nach vorne.
- Das leere Skript beim Start wird durch die erste geöffnete Datei ersetzt, solange niemand hineingetippt hat.
- Ein **Punkt** vor dem Tab-Titel (`• bigfish.txt`) zeigt, dass der Text von der Datei abweicht.
- Gespeichert wird in UTF-8 mit `\n` als Zeilenende.
- Die zuletzt geöffneten Dateien (höchstens 10) stehen in `~/.fountainizer/recent-files.txt`. Eine Datei, die
  sich nicht mehr öffnen lässt, fällt aus der Liste.

### 4.6 Tabs und Fenster

- Mehrere Fountain-Dateien können **gleichzeitig in Tabs** geöffnet sein. Jeder Tab hat seinen eigenen Editor;
  die Vorschau des Fensters zeigt den Tab im Vordergrund (4.18).
- Tabs lassen sich **abdocken** und in ein **eigenes Fenster** ziehen (und wieder zurück in ein anderes Fenster).
- Schließen eines Fensters schließt seine Tabs ohne Rückfrage.
- Ziehen am Tab-Titel: Auf die Tab-Leiste eines Fensters (desselben oder eines anderen) fallen gelassen, kommt
  der Tab dorthin, zwischen die Tabs, wo er losgelassen wurde. Irgendwo anders bekommt er ein eigenes Fenster an
  dieser Stelle. Ist er allein in seinem Fenster, wandert einfach das Fenster dorthin.
- Rechtsklick auf einen Tab: „In neues Fenster verschieben“ und „Schließen“.
- Ein Fenster, dessen letzter Tab geschlossen oder weggezogen wird, verschwindet – außer es ist das einzige.

### 4.7 Backups

In editorUI kann nichts verloren gehen.

- **Alle 5 Sekunden** wird von jeder geöffneten Datei mit Änderungen der aktuelle Stand gesichert.
- Gesichert wird standardmäßig **nur ins Backup**, die eigentliche Datei bleibt unberührt: Ob sie überschrieben
  wird, entscheidet der Nutzer, indem er speichert. In den Einstellungen kann man zusätzlich **Autosave**
  einschalten, dann wird im selben Takt auch die Datei gespeichert.
- Zusätzlich werden **Backup-Stände** aufbewahrt. In den Einstellungen wählbar:
  - **wie oft** ein neuer Stand aufbewahrt wird, standardmäßig **alle 1000 Edits**,
  - **wie lange** Stände aufbewahrt werden, standardmäßig **für immer**. Wer eine Zahl von Tagen einstellt, bei dem
    werden ältere beim Start gelöscht.
- **Ort:** standardmäßig `~/.fountainizer/backups/`, in den Einstellungen
  änderbar.
- **Versionsliste:** Im Editor gibt es pro Datei eine Liste der aufbewahrten Stände. Daraus lässt sich ein Stand
  ansehen und wiederherstellen.

Umsetzung (Schritt 6a):

- Ein **Edit** ist eine Änderung des Texts: ein Tastendruck, ein Einfügen, ein Wiederherstellen.
- Beim ersten Backup einer Datei wird zusätzlich ihr **Stand beim Öffnen** als Version aufbewahrt (in der Liste
  „(beim Öffnen)“). So kommt man immer zurück zu dem, was vor dem Bearbeiten in der Datei stand – auch mit Autosave.
- Wer einen Tab oder die Anwendung schließt, bekommt sofort ein Backup des letzten Stands; beim Beenden wartet der
  Editor, bis alle Backups geschrieben sind.
- Wird eine Datei geöffnet, deren letztes Backup von der Datei abweicht (Änderungen einer früheren Sitzung, nie
  gespeichert), wird dieses Backup zuerst als Version aufbewahrt („(nicht gespeichert)“, mit der Zeit des
  letzten Tippens). Sonst würde das nächste Backup es überschreiben.
- Menü **Datei > Ungespeicherte Skripte…**: alle Skripte, deren neuestes Backup Änderungen hat, die in keiner
  Datei stehen und die gerade nicht offen sind – nie gespeicherte Skripte (z. B. aus einer Sitzung, die nicht
  wiederhergestellt wurde) und Dateien, die ohne Speichern geschlossen wurden. „Öffnen“ zeigt das Skript mit
  diesem Stand in einem Tab (bei einer Datei führt Strg+Z zurück zur Datei). „Verwerfen…“ fragt nach: ein nie
  gespeichertes Skript wird mit allen Backups gelöscht; bei einer Datei verschwinden die Änderungen nur aus der
  Liste und bleiben als Version erhalten.
- Jeder Text wird nur einmal als Version aufbewahrt: Gibt es schon eine Version mit genau diesem Text (etwa beim
  wiederholten Öffnen derselben unveränderten Datei), kommt keine neue dazu.
- Ist dieser Stand **neuer als die Datei**, fragt der Editor: „„bigfish.txt“ hat Änderungen, die nie gespeichert
  wurden. Zuletzt bearbeitet: … Sollen sie geladen werden?“ mit „Änderungen laden“ / „Datei so lassen“. Laden setzt
  den Stand in den Editor (Strg+Z geht zurück zur Datei). Ist die Datei neuer (außerhalb des Editors geändert),
  wird nicht gefragt; der Stand bleibt trotzdem als Version erhalten.
- Gefragt wird nur, wenn eine Datei **während der Arbeit** geöffnet wird (Öffnen, Zuletzt geöffnet). Beim **Start
  des Editors** – wiederhergestellte Sitzung (4.8) und Dateien auf der Kommandozeile – wird nicht gefragt: Ein
  neuerer Stand wird gleich gezeigt, mit dem Punkt für Änderungen, und Strg+Z führt zurück zur Datei.
- Ablage: ein Ordner pro Skript. Für eine Datei ist sein Name aus ihrem Pfad abgeleitet, so findet die
  Versionsliste auch die Stände früherer Sitzungen. Ein Skript ohne Namen hat einen zufälligen Ordner; beim ersten
  Speichern wandern seine Backups in den Ordner der Datei. Backups werden erst in eine neue Datei geschrieben und
  dann umbenannt, ein Absturz hinterlässt also nie ein halbes Backup.
- Menü **Datei > Versionen…**: Liste nach Zeit, rechts der Text, „Wiederherstellen“ setzt ihn in den Editor
  (mit Strg+Z rückgängig zu machen).
- Schlägt das Schreiben fehl, erscheint einmal eine Warnung; der Editor versucht es weiter.
- Einstellungen unter **Datei > Einstellungen…** (Strg+Komma), gespeichert in
  `~/.fountainizer/settings.properties` (`backup.directory`, `backup.autosave`, `backup.editsPerVersion`,
  `backup.keepDays` – Tage oder `never`, `session.restore`). Sie gelten sofort; eine Aufbewahrungszeit beim
  nächsten Start.
- **Neuer Backup-Ordner:** Die vorhandenen Backups ziehen sofort dorthin um (Datei für Datei, auch auf ein anderes
  Laufwerk); Backups desselben Skripts, die dort schon liegen, werden zusammengeführt. Erst danach wird die
  Einstellung gespeichert – klappt der Umzug nicht, bleibt der alte Ordner.
- Aufgeräumt und umgezogen werden nur Ordner, deren Name ein Backup-Schlüssel ist. Der Backup-Ordner kann also
  auch einer sein, in dem andere Dinge liegen; die bleiben unberührt.

#### Dateien ohne Namen

Neue Dateien, die noch nie gespeichert wurden, werden genauso gesichert. Sie bekommen einen **Platzhalternamen**:

- der **Titel** von der Titelseite (`Title:`), wenn es einen gibt,
- sonst der **Anfang des Texts**.

Leerzeichen werden zu `_`. Ist der Name zu lang, wird er **in der Mitte** mit `...` gekürzt, nicht am Ende
(höchstens **15 Zeichen**, z. B. `Die_unglaubliche_Geschichte` → `Die_un...hichte`). Zeichen, die in Dateinamen
nicht erlaubt sind, werden entfernt. Der Platzhalter gilt auch als Tab-Titel und als Vorschlag bei
„Speichern unter“.

### 4.8 Sitzung wiederherstellen

- Beim **Start** fragt ein Dialog, ob die letzte Sitzung wiederhergestellt werden soll. Wiederhergestellt werden
  alle Tabs mit ihrem letzten Stand aus den Backups (auch ungespeicherte), ihre **Reihenfolge**, die Aufteilung
  auf die Fenster sowie **Position und Größe** der Fenster.
- Der Dialog hat ein Häkchen **„Nicht mehr anzeigen und Auswahl immer anwenden“**. Ist es gesetzt, erscheint der
  Dialog nicht mehr und die gewählte Antwort (wiederherstellen oder nicht) gilt bei jedem Start. In den
  Einstellungen lässt sich das zurücksetzen bzw. ändern.

Umsetzung (Schritt 6b):

- **Was zur Sitzung gehört:** Bei **Datei > Beenden** (Strg+Q) alle offenen Fenster. Wird stattdessen das letzte
  Fenster geschlossen, ist es das, was darin offen war; ein Fenster, das geschlossen wird, während andere offen
  bleiben, gehört nicht mehr dazu. Das leere Skript vom Start zählt nicht; ist sonst nichts offen, wird beim
  nächsten Start nicht gefragt.
- Gespeichert in `~/.fountainizer/session.properties`: pro Fenster Position, Größe, maximiert, der Tab im
  Vordergrund und die Tabs in Reihenfolge (Ordner der Backups, Datei).
- **Stand eines Tabs:** Für eine Datei das neueste Backup, wenn es neuer ist als die Datei, sonst die Datei. Ist
  es das Backup, zeigt der Tab den Punkt für Änderungen, und Strg+Z führt zurück zum Stand der Datei. Gefragt wird
  dabei nicht (anders als beim Öffnen, 4.7). Ein Skript ohne Datei, oder dessen Datei fehlt, bekommt sein neuestes
  Backup. Gibt es weder Datei noch Backup, fällt der Tab weg.
- Liegt die gespeicherte Position auf keinem Bildschirm mehr (Monitor abgesteckt), bekommt das Fenster nur seine
  Größe. Unter Wayland bestimmt das System die Position der Fenster.
- Dialog: „Letzte Sitzung wiederherstellen? – 3 Skripte in 2 Fenstern, mit allen nicht gespeicherten Änderungen.“
  mit „Wiederherstellen“ / „Leer beginnen“. Die Antwort für jeden Start lässt sich unter Datei > Einstellungen…
  ändern: „Letzte Sitzung wiederherstellen: Jedes Mal fragen / Immer / Nie“.
- Dateien auf der Kommandozeile werden zusätzlich zur wiederhergestellten Sitzung im ersten Fenster geöffnet.

### 4.9 Autocomplete für Figurennamen

Beim Schreiben eines Figurennamens schlägt der Editor bekannte Figuren vor.

- **Wann:** in einer Zeile, die eine Figurenzeile werden kann: nach einer Leerzeile, wenn man in Großbuchstaben
  zu tippen beginnt, oder nach `@`. Bei Gruppenzeilen auch nach `+` (`ALICE + B…`).
- **Vorschläge:** alle Figuren des Skripts aus den Metadaten des Parsers (`getCharacters()`), so geschrieben wie
  im Skript (`getDisplayName()`, z. B. `McCLANE`). Gefiltert wird nach dem Anfang des Namens, Groß-/Kleinschreibung
  egal. Der Name, der gerade getippt wird, wird nicht selbst vorgeschlagen.
- **Nicht der vorherige Sprecher:** Die Figur der letzten Figurenzeile vor dem Cursor wird nicht vorgeschlagen.
  Hat JIM gerade gesprochen, fehlt JIM im nächsten Vorschlag, denn eine Figur antwortet selten sich selbst.
  Bei einer Gruppenzeile (`ALICE + BOB`) fehlen alle ihre Sprecher. Ebenso fehlen in einer Gruppenzeile, die
  gerade geschrieben wird, die Sprecher, die schon darin stehen (`ALICE + ` schlägt ALICE nicht vor).
- **Reihenfolge:** Ganz oben steht die Figur, die **vor dem vorherigen Sprecher** gesprochen hat. Im Dialog
  zwischen JIM und ANNA steht nach JIM also ANNA oben, und Strg+Leertaste trifft fast immer. Die übrigen Figuren
  folgen nach Anzahl der Takes (häufige zuerst), bei Gleichstand alphabetisch.
- **Abkürzungen** (`ROBERT = ROB`) werden nicht vorgeschlagen, nur die vollen Namen. Getippte Abkürzungen erkennt
  der Parser weiterhin wie gewohnt (Highlighting, Vorschau, Takes).
- **Bedienung:**
  - Die Liste erscheint automatisch unter dem Cursor, sobald man einen Namen zu tippen beginnt.
  - **Strg+Leertaste am leeren Zeilenanfang** öffnet die Liste, ohne dass man etwas getippt hat.
  - **Strg+Leertaste mitten im Namen** vervollständigt direkt mit dem **ersten Eintrag**.
  - **Pfeil rauf/runter** wählt einen Eintrag, **Enter** (oder ein Klick) übernimmt ihn und setzt den Cursor in
    die Zeile darunter, für den Dialog. Steht hinter dem Namen noch etwas (`(V.O.)`), kommt der Umbruch dahinter.
    Name und Umbruch sind ein Schritt zum Rückgängigmachen.
  - **Nach Enter in einen neuen Absatz** öffnet sich die Liste von selbst (4.38).
  - **Esc** schließt die Liste; Weitertippen filtert sie weiter.
- Vervollständigt wird nur der Name. Eine Extension wie `(V.O.)` tippt man selbst: nach Strg+Leertaste, das den Namen
  übernimmt, ohne die Zeile zu wechseln.
- Umgesetzt in `TypedName` (wo ein Name getippt wird), `CharacterSuggestions` (welche Namen in welcher Reihenfolge,
  beide ohne JavaFX und getestet) und `NameCompletion` (die Liste im Editor).

### 4.10 Farbpaletten

Das Aussehen des ganzen Editors kommt aus einer **Farbpalette**: Editor, Fenster, Menüs, Tabs und Dialoge. Eine
dunkle Palette macht also das ganze Programm dunkel, nicht nur die Textfläche.

- **Mitgeliefert**, Farbwerte der bekannten (frei nutzbaren) Paletten, verteilt auf die Rollen unten:
  - hell: **Papier** (das bisherige Schema, Standard), **Solarized Light**, **GitHub Light**,
    **Catppuccin Latte**
  - dunkel: **One Dark**, **Solarized Dark**, **Dracula**, **Catppuccin Mocha**, **Nord**, **Gruvbox Dark**,
    **Tokyo Night**
- **Rollen** einer Palette:
  - Oberfläche: Fensterhintergrund, Text der Oberfläche, Akzent (Auswahl in Listen, Fokus, Markierung beim Ziehen
    von Tabs)
  - Editor: Hintergrund, Text, Auswahl, Cursor, aktuelle Zeile, Zeilennummern (Hintergrund und Text)
  - Zeilentypen: Szenenüberschrift, Figur, Dialog, Klammer, Übergang, Action, Lyrics, Zentriert, Seitenumbruch,
    Titelseite, Kommentar/Notiz/Boneyard
- Die **HTML-Vorschau** bleibt weiß wie Papier: Sie zeigt, wie das Skript gedruckt aussieht, und steht als Blatt
  auf dem Hintergrund der Palette. Die PDF-Vorschau ist ohnehin weiß.
- **Eigene Paletten:** Unter Einstellungen > Farben hat jede Rolle einen **Farbwähler** und ein **Hex-Feld**
  (`#1f4e8c`). Die mitgelieferten Paletten bleiben unverändert: Wer eine davon ändert, bekommt eine Kopie
  („Nord – eigene“), die sich umbenennen lässt. Es kann **beliebig viele eigene Paletten** geben; sie lassen sich
  umbenennen, kopieren und löschen. „Auf Vorlage zurücksetzen“ holt die Farben der Palette, von der sie stammt.
- Eine **Vorschau** im Einstellungsdialog zeigt ein paar Beispielzeilen (Szene, Figur, Dialog, Klammer,
  Übergang, Kommentar) in der Palette, während man Farben ändert.
- Eigene Paletten liegen als eine Datei pro Palette in `~/.fountainizer/palettes/`; die gewählte Palette steht in
  den Einstellungen.

Umsetzung (Schritt 8):

- Einstellungen haben zwei Reiter: **Allgemein** (Backups, Start) und **Farben**. Unter Farben: Auswahl der
  Palette, „Kopieren“, „Umbenennen…“, „Löschen“, „Auf Vorlage zurücksetzen“; die Rollen in zwei Spalten
  (Oberfläche und Editor, Zeilentypen), daneben die Vorschau. Gespeichert und angewendet wird erst mit OK.
- Ändert man eine Farbe einer mitgelieferten Palette, entsteht sofort die Kopie „Nord – eigene“ und wird gewählt.
- Die mitgelieferten Paletten stehen in `palettes.properties` im Modul; Text und Szenenfarben haben auf dem
  Editorhintergrund mindestens einen Kontrast von 3:1 (geprüft im Test). Solarized ist von Haus aus
  kontrastarm und bleibt so.
- Die Steuerelemente von JavaFX (Menüs, Reiter, Knöpfe, Listen) bekommen ihre Farben aus der Palette:
  Fensterhintergrund, Akzent und Text der Oberfläche. Die Palette gilt für alle Fenster und Dialoge, auch für
  Popups.
- Die Vorschauen: Das Blatt bleibt weiß, die Fläche darum ist der Fensterhintergrund, etwas dunkler.
- Die aktuelle Zeile ist eine Hinterlegung der Zeile mit dem Cursor; sie ändert weder den Text noch das
  Rückgängigmachen.
- Kommentare sind Boneyard `/* … */`. Notizen `[[ … ]]` kennt der Parser nicht; sie werden wie normaler Text
  gezeigt und gedruckt.

### 4.11 Drehbuch-Layout im Editor

Der Editor zeigt das Skript eingerückt wie im Druck, damit es sich schon beim Schreiben wie ein Drehbuch liest.

- **Nur Darstellung:** Die Einrückung entsteht beim Anzeigen. In der Datei bleiben keine Leerzeichen zurück;
  Kopieren, Speichern und Git sehen reines Fountain.
- **Abstände:** in Zeichen der Editorschrift, mit denselben Werten wie der PDF-Druck (seit Schritt 12 aus dem
  Seitenlayout, 4.14, damit beides übereinstimmt):
  - **Figur** am linken Rand wie im Druck, **Klammer** leicht eingerückt, **Dialog** weiter eingerückt und
    schmaler (bricht wie im Druck um, mit derselben Einrückung in jeder Folgezeile)
  - **Übergang** rechtsbündig, **Zentriert** (`> text <`) zentriert
  - **Szenenüberschrift** fett, mit etwas Abstand davor
  - Action und Titelseite ohne Einrückung
- Ein schmales Fenster bricht früher um; die Abstände bleiben.
- **Abschaltbar** unter Einstellungen > Allgemein („Drehbuch-Layout im Editor“), standardmäßig **an**. Aus: alles
  linksbündig wie bisher, die Farben bleiben.

Umsetzung (Schritt 9):

- Die Werte stammen aus `LineTypeMarginDecorator` und `PdfPrinter` des PDF-Druckers (US Letter, Ränder 80/40 pt,
  Courier 12 pt): Szenenüberschrift links 80 pt, Klammer 20 pt, Dialog links 40 pt und rechts 80 pt, Action rechts
  40 pt, Übergang rechtsbündig 40 pt vor dem Rand, Lyrics und Zentriert in der Mitte. Das Paket des Druckers ist
  nicht exportiert; der Editor wiederholt die Werte deshalb in `ScriptLayout` und rechnet sie in Zeichen seiner
  Schrift um. Dadurch bricht er an denselben Stellen um wie der Druck.
- Ist der Editor breiter als die Textspalte des Drucks (gut 68 Zeichen), bleibt der Text in dieser Spalte; rechts
  davon ist frei.
- Die Einrückungen sind Abstände der Absätze in der Anzeige: Cursor, Auswahl und Mausklicks treffen weiter das
  richtige Zeichen, und Rückgängig sieht keine Änderung.
- Ein- und ausschalten: Einstellungen > Allgemein > Editor.

### 4.12 Toolbar

Über dem Editor liegt eine Toolbar mit Buttons für Hervorhebungen und Fountain-Elemente. Jeder Button hat ein
Tastenkürzel (4.13); der Tooltip nennt es.

**Hervorhebungen:** **Fett** (Strg+B, `**`), *Kursiv* (Strg+I, `*`), Unterstrichen (Strg+U, `_`).

Sie wirken wie ein **Schalter**: Der Editor erkennt, welche Hervorhebungen an der Auswahl schon gelten.

- **Ist die ganze Auswahl schon so hervorgehoben, wird die Hervorhebung entfernt**, sonst gesetzt. Dabei ist egal,
  ob die Markup-Zeichen mit ausgewählt sind:
  - `*test*` markiert, Strg+I → `test`
  - nur `test` in `*test*` markiert, Strg+I → `test`
- **Ein Teil aus einer Hervorhebung heraus** teilt sie: In `*das ist ein test*` wird `ein` markiert, Strg+I →
  `*das ist* ein *test*`. Bleibt auf einer Seite nichts übrig, entfällt dort das Paar (`ein` in `*ein test*` →
  `ein *test*`).
- **Hervorheben:** Die Zeichen kommen direkt an den Text, Leerzeichen am Rand der Auswahl bleiben draußen
  (`test ` markiert → `*test* `), denn Fountain erkennt `* test*` nicht.
- **Teilweise schon hervorgehoben:** Die ganze Auswahl wird hervorgehoben, überlappende und angrenzende Bereiche
  werden zu einem zusammengelegt (`*das* ist` ganz markiert, Strg+I → `*das ist*`).
- **Kombinieren:** Fett auf kursivem Text gibt `***text***`; Kursiv davon wieder weg gibt `**text**`.
- **Ohne Auswahl:** Steht der Cursor in einer Hervorhebung, wird diese entfernt; sonst wird ein leeres Paar
  eingesetzt und der Cursor steht dazwischen (`*|*`).
- **Mehrere Zeilen:** Fountain hebt nur innerhalb einer Zeile hervor; eine Auswahl über mehrere Zeilen wird Zeile
  für Zeile behandelt.
- **Anzeige:** Die Buttons zeigen, was am Cursor gilt (in fettem Text ist „Fett“ gedrückt).
- Jede Änderung ist **ein** Schritt für Strg+Z.

**Fountain-Elemente**, ebenfalls als Schalter:

- **um die Auswahl:** Notiz `[[ … ]]`, Boneyard `/* … */` (auch über mehrere Zeilen)
- **für die Zeile(n) der Auswahl oder des Cursors:** Szenenüberschrift erzwingen (`.`), Figur erzwingen (`@`),
  Übergang erzwingen (`>`), Zentriert (`> … <`), Lyrics (`~`)
- **einfügen:** Seitenumbruch (`===` als eigene Zeile)

Steht das Element schon da, wird es entfernt. Ohne voreingestelltes Kürzel, in 4.13 frei belegbar.

Umsetzung (Schritt 10a):

- Die Toolbar lag zuerst über dem Editor jedes Tabs; seit 4.31 gehört sie zum Fenster und ist andockbar.
  **B**, *I*, U | Notiz, Boneyard | Szene, Figur, Übergang, Zentriert, Lyrics | Seitenumbruch. Die Knöpfe nehmen
  dem Editor den Fokus nicht; der Tooltip erklärt die Aktion und nennt das Kürzel.
- Fountain verschachtelt Sternchen nur begrenzt: Ein Paar darf keine anderen Sternchen berühren, außer in
  `***Text***`. Ein Schalter ändert deshalb zuerst nur die Zeichen der einen Hervorhebung (der Rest der Zeile bleibt
  wie geschrieben, z. B. `*kommt **nicht** mehr*`). Liest der Editor das Ergebnis nicht wie gewollt, schreibt er die
  Zeile in einfachen Abschnitten neu (`***fett*** *kursiv*`).
- Nach dem Umschalten ist der Text ausgewählt, der sich geändert hat, ohne seine Markup-Zeichen.
- Erzwungene Elemente schließen sich aus: Szene auf einer `@`-Zeile ersetzt das `@`. Übergang setzt `> `,
  Zentriert `> … <`.
- Seitenumbruch: eine eigene Zeile `===` nach der Zeile des Cursors; eine leere Zeile wird selbst zum Umbruch.

### 4.13 Tastenkürzel

- **Alle Aktionen** haben einstellbare Kürzel: Menü (Neu, Öffnen, Speichern, Beenden, Einstellungen …), Toolbar,
  Autocomplete (Strg+Leertaste).
- Unter Einstellungen > Tastenkürzel: eine Liste der Aktionen mit ihrem Kürzel. Man klickt in das Feld und drückt
  die neue Kombination; Entf entfernt das Kürzel.
- Ist eine Kombination schon vergeben, sagt der Dialog, an welche Aktion, und fragt, ob sie umgehängt werden soll.
- „Standard wiederherstellen“ für eine Aktion und für alle.
- Gespeichert in den Einstellungen; Menüs und Tooltips zeigen immer das aktuelle Kürzel.
- Die Einstellungen bekommen dafür Reiter: **Allgemein** (Backups, Start, Drehbuch-Layout), **Farben**,
  **Tastenkürzel**; später **Seite** (4.14).

Umsetzung (Schritt 10b):

- Die Aktionen stehen im Reiter in Gruppen: Datei (das Datei-Menü), Hervorhebung (B/I/U, Notiz, Boneyard),
  Fountain-Elemente (Szene bis Seitenumbruch), Editor (Figurennamen vervollständigen, Standard Strg+Leertaste) und,
  seit 4.45, Ansicht.
- Ein Kürzel braucht Strg, Alt oder Meta; ohne sie gehen nur F1 bis F24, eine einfache Taste würde beim Tippen
  auslösen. Ausnahme: „Neues Element“ und „Neue Zeile“ (4.45) nehmen auch Enter und Umschalt+Enter allein. Strg+Z, Y, Umschalt+Z, X, C, V und A gehören dem Editor und können nicht vergeben werden. Bei einer
  nicht erlaubten Kombination sagt der Reiter warum und wartet weiter auf Tasten.
- Gespeichert als `shortcut.<aktion>` in `settings.properties` (`none`: kein Kürzel). „Strg“ wird als
  `Shortcut` gespeichert, also auf dem Mac als Cmd.
- Änderungen gelten nach OK sofort in allen Fenstern: Menü, Toolbar-Tooltips, Autocomplete.

### 4.14 Seitenlayout: Papierformat, Vorlagen, Abstände

Wie die Seiten aussehen, ist einstellbar: Papierformat, Vorlage und jeder Abstand. Das gilt für PDF, HTML-Vorschau
und das Drehbuch-Layout im Editor (4.11) gleich, damit Vorschau und Editor zeigen, was gedruckt wird.

- **Global:** eine Einstellung für alle Skripte, unter Einstellungen > Seite.
- **Papierformat:** US Letter, A4, US Legal, A5.
- **Vorlage:**
  - **Fountainizer** (Standard): das bisherige Layout. Ränder links 80, rechts 40, oben 60, unten 80 pt; Figur am
    linken Rand, Dialog eingerückt; Abstände vor Szenen und Action.
  - **Hollywood** (US-Format, der Industriestandard; keine Norm, aber überall üblich): Ränder links 1,5″, sonst 1″;
    Figur bei 3,7″, Klammer bei 3,1″ bis 5,5″, Dialog bei 2,5″ bis 6″, Übergang rechtsbündig (jeweils von der
    linken Papierkante); keine zusätzlichen Abstände, nur die Leerzeilen des Skripts. Auf anderem Papier stehen
    die Elemente an derselben Stelle von links, die Seite ist nur anders breit und hoch.
  - **Eigene:** Wer einen Wert ändert, hat eine eigene Vorlage. Wählt man wieder eine Vorlage, gelten deren Werte.
- **Abstände selbst einstellen**, in mm:
  - Seitenränder oben, unten, links, rechts
  - je Element (Szene, Action, Figur, Klammer, Dialog, Übergang, Zentriert, Lyrics): Einrückung links und rechts
    (von der Textspalte aus), Abstand davor und danach, Ausrichtung (links, Mitte, rechts)
- Schrift (Courier Prime 12 pt) und Zeilenabstand bleiben fest; Titelseite und Figurenseite richten sich nach den
  Seitenrändern.
- Ein Wechsel gilt nach OK sofort: Vorschau und Editor-Layout aller offenen Skripte, der nächste Export.

Umsetzung (Schritt 12):

- Die Fountainizer-Vorlage hat die Werte, die der PDF-Drucker tatsächlich druckt, nicht die seiner alten Konstanten:
  Übergänge enden 160 pt vor dem rechten Rand der Textspalte, Zentriertes und Lyrics stehen in der Mitte des
  Papiers, nur der Abstand nach einem Element wurde gedruckt. Das PDF bleibt so bei allen Beispielskripten gleich
  (jede Textposition geprüft). Im Editor stehen Übergänge dadurch weiter links als vorher, wie im Druck.
- Hollywood auf A5: Dialog und Klammer enden am Rand der Textspalte, die dort vor 6″ bzw. 5,4″ endet.
- Reiter „Seite“ (`PageEditor`): Papier, Vorlage, Ränder und je Element Links, Rechts, Davor, Danach in mm und die
  Ausrichtung. Eine Änderung eines Werts macht „Eigene Werte“; andere Vorlage füllt deren Werte ein; anderes
  Papier legt eine Vorlage neu an, eigene Werte bleiben.
- Gespeichert als `page.paper`, `page.template` (`custom` für eigene Werte) und alle Werte in mm
  (`page.margin.top`, `page.dialogue.left`, `page.dialogue.align` …) in `settings.properties` (`PageSetup`).
- Editor: Einrückungen und Ausrichtung aus dem Layout; der Abstand davor kommt zum kleinen Abstand über Szenen.

### 4.15 Platz unter dem Text

Man schreibt nie ganz unten am Fensterrand.

- **Platz am Ende:** Unter der letzten Zeile ist etwa eine Fensterhöhe leere Fläche, ohne Zeilennummern. Die letzte
  Zeile lässt sich so bis an den oberen Rand scrollen. Die Fläche ist nur Anzeige, der Text bekommt keine
  Leerzeilen.
- **Abstand zum unteren Rand:** Kommt der Cursor beim Tippen oder mit den Pfeiltasten näher als N Zeilen an den
  unteren Rand, scrollt der Editor mit, sodass N Zeilen darunter frei bleiben.
  - N ist einstellbar unter Einstellungen > Allgemein > Editor, Standard 10, 0 schaltet es ab.
  - In einem niedrigen Fenster höchstens die halbe Fensterhöhe.
  - Scrollt man selbst (Mausrad, Scrollbalken), greift der Editor nicht ein; erst die nächste Bewegung des
    Cursors.

Umsetzung (Schritt 11):

- Der Platz am Ende ist ein Abstand unten an der letzten Zeile (Absatz-Stil `script-end`), so hoch wie das
  Fenster weniger eine Zeile. Er wandert beim Tippen sofort mit der letzten Zeile; Text und Rückgängig sehen ihn
  nicht.
- Freie Zeilen: Nach jedem Tastendruck, der kein Modifier ist, zeigt der Editor den Bereich vom Cursor bis N Zeilen
  darunter (`showParagraphRegion`). Ein Mausklick oder Scrollen schaltet das bis zur nächsten Taste ab. In der
  letzten Zeile bleibt der Cursor dort, wo die freien Zeilen beginnen, auch nach Strg+Ende.
- Gespeichert als `editor.linesBelowCursor` (0 bis 50).

### 4.16 Neues Skript mit „+“

- Am Ende der Tab-Leiste jedes Fenster ein **„+“**: legt ein neues Skript an, wie Datei > Neu (Strg+N).
- Neue Skripte über „+“, Datei > Neu und Strg+N öffnen zuerst den Dialog **Skript-Eigenschaften** (4.17). OK legt
  das Skript an (mit leeren Feldern ein leeres Skript), Abbrechen legt keines an.
- Das leere Skript beim Start ohne Dateien bekommt keinen Dialog.
- Abschaltbar unter Einstellungen > Allgemein („Beim Anlegen nach den Skript-Eigenschaften fragen“, Standard an);
  aus: neue Skripte sind sofort leer da, wie bisher.

### 4.17 Skript-Eigenschaften: Titelseite und Optionen

Ein Dialog für die Titelseite und die Optionen eines Skripts; beim Anlegen (4.16) und später über
**Datei > Skript-Eigenschaften…**.

- **Titelseite:** die Angaben, die Fountain kennt: Titel, Credit, Autor(en), Vorlage (Source), Datum (Draft date;
  beim Anlegen das heutige Datum), Kontakt und Notizen (mehrzeilig), Copyright. Leere Felder werden nicht
  geschrieben.
- **Optionen:** Titelseite drucken, Figurenseite drucken (sortiert nach Name oder Takes; „mit: ☑ Geschlecht
  ☑ Eigenschaften ☑ Hintergrund“, was zu jeder Figur mitgedruckt wird, wenn eingetragen; Standard: alles, 6.9), Take-Nummern, Seitenzahlen, Figur
  hervorheben (Auswahl aus den Figuren des Skripts; beim Anlegen noch leer).
- **Im Skript gespeichert:** Titelseite und Optionen stehen in der Datei. Die Titelseite steht am Anfang, die
  Optionen stehen im Block am Ende, in dem alles steht, was nur Fountainizer braucht (6.11), nur was vom Standard
  abweicht:

      Title: Das Urteil
      Author: SeGreeeen

      …

      /* Fountainizer
      Options: no character page, characters by takes, highlight KÖNIG
      */

  Werte: `no title page`, `no character page`, `characters by takes`, `characters without gender`,
  `characters without traits`, `characters without background`, `no take numbers`, `no page numbers`,
  `highlight <NAME>`. Ohne den Eintrag gilt der Standard (alles drucken, Figuren nach Name, nichts hervorgehoben).
  Der Block ist ein Boneyard: Fountain druckt ihn nicht, andere Programme lassen ihn stehen. Der Editor zeigt ihn
  nicht an.
- **Ältere Skripte** hatten die Optionen als Zeile `Fountainizer: …` auf der Titelseite. Beim Öffnen liest der
  Editor sie, nimmt sie aus dem Text und schreibt sie beim nächsten Speichern in den Block; allein dadurch gilt das
  Skript nicht als geändert. Der Parser druckt die Zeile weiterhin nicht.
- **Vorschau und Export** nutzen die Optionen des Skripts: Die Vorschau (HTML und PDF) zeigt, was exportiert
  wird, und der Export-Dialog ist damit vorausgefüllt. Ändert man dort etwas, wird es ins Skript übernommen.
  Global bleiben nur Formate, Ziel und „Dateien danach öffnen“.
- **Später ändern:** Der Dialog liest Titelseite und Optionen aus dem Skript. OK schreibt die Titelseite neu, als
  ein Schritt, den Rückgängig zurücknimmt; geänderte Optionen kommen in den Block am Ende. Sie stehen nicht im Text,
  also nimmt Rückgängig sie nicht zurück, das Skript gilt aber als geändert. Angaben, die der Dialog nicht kennt (z. B. `Revision:`), bleiben stehen;
  Hervorhebungen im Text (`**…**`) bleiben erhalten.

Umsetzung (Schritt 13):

- „+“ steht rechts neben dem letzten Tab; sind die Tabs zu viele, am rechten Ende der Leiste, rechts vom Menü der
  übrigen Tabs.
- Dialog (`ScriptPropertiesDialog`): Titelseite oben, Druck-Optionen unten; beim Anlegen „Anlegen“ und das heutige
  Datum, sonst „Übernehmen“. Ein neues Skript bekommt die Titelseite und eine Leerzeile, der Cursor steht darunter.
- Geschrieben werden nur geänderte Angaben, an ihrer Stelle; neue kommen ans Ende der Titelseite. Eine Zeile
  `Fountainizer:` älterer Skripte fällt weg. Werte über mehrere Zeilen werden eingerückt. Wird ein Feld geleert, fallen
  alle Angaben dieses Felds weg (Autor: `Author` und `Authors`). Ohne Angaben fällt die Titelseite samt Leerzeile
  weg. Ein Byte Order Mark am Anfang der Datei bleibt vorne.
- Die Titelseite liest der Editor nach den Regeln des Parsers (`TitlePage`): Sie beginnt mit einer bekannten Angabe
  in der ersten Zeile und endet an der ersten Leerzeile.
- Vorschau (HTML und PDF) und Export nehmen die Optionen des Skripts; der Export-Dialog zeigt sie, und was man dort
  ändert, kommt in den Block am Ende des Skripts (nicht rückgängig machbar). In den Einstellungen bleiben nur
  Formate und „danach öffnen“.
- Einstellungen > Allgemein: „Beim Anlegen eines Skripts nach Titelseite und Optionen fragen“
  (`editor.askPropertiesOnNew`).

### 4.18 Andockbare Bereiche

Die Teile eines Fensters lassen sich frei anordnen, wie die Werkzeugfenster in IntelliJ. Den Anfang macht die
Vorschau; die Skript-Details (4.20) kommen genauso dazu.

- **Standard:** links der Editor, rechts die Vorschau, wie bisher.
- Der **Editor ist der Fixpunkt**: Er bleibt in der Mitte, alle anderen Bereiche liegen um ihn herum.
- Ein Bereich lässt sich **links, rechts, oben oder unten** an den Editor andocken.
- Auf einer Seite lassen sich mehrere Bereiche **stapeln**, z. B. rechts vom Editor oben die Vorschau und darunter
  die Notizen.
- **Vorrang der Seiten:** Oben und unten gehen über die ganze Breite des Fensters; links, Editor und rechts liegen
  dazwischen.

      +---------------------------------+
      |              oben               |
      +-------+-------------+-----------+
      | links |   Editor    | Vorschau  |
      |       |             +-----------+
      |       |             | Notizen   |
      +-------+-------------+-----------+
      |              unten              |
      +---------------------------------+

- Ein Bereich lässt sich **abdocken**: Er bekommt ein eigenes Fenster und lässt sich von dort wieder andocken.
- **Bedienung am Bereich:** Jeder Bereich hat eine Kopfzeile mit
  - einer Schaltfläche zum **Abdocken** (abgedockt: zum Wieder-Andocken an die Seite, an der er zuletzt war),
  - einer kleinen **Auswahlliste**, in der man wählt, wo er angedockt wird: links, rechts, oben, unten.
- **Mit der Maus:** Zusätzlich lässt sich ein Bereich an seiner Kopfzeile an eine Seite des Fensters ziehen; außerhalb
  des Fensters losgelassen, wird er abgedockt.
- Ein Bereich lässt sich ein- und ausblenden.
- **Je Programmfenster:** Jedes Fenster (4.6) hat seine eigene Anordnung; das Fenster bestimmt sie, nicht der Tab.
  Ein Tab, der in ein anderes Fenster wandert, zeigt sich in dessen Anordnung. Ein neues Fenster bekommt den
  Standard, auch wenn ein Tab herausgezogen wurde.
- Die Anordnung jedes Fensters bleibt über einen Neustart erhalten (mit der Sitzung, 4.8).
- **Bereiche zeigen den Tab im Vordergrund:** Ein Fenster hat eine Vorschau, nicht mehr eine je Tab. Wechselt
  man den Tab, zeigt sie dessen Skript; das gilt auch angedockt an einer anderen Seite oder abgedockt.

Umsetzung (Schritt 14):

- `DockLayout` hält die Anordnung eines Fensters: je Bereich Seite, Platz in der Seite, abgedockt, sichtbar und
  wo sein Fenster zuletzt war; je Seite ihr Anteil am Fenster (Standard: links und rechts die Hälfte, oben und unten
  30 %). `DockArea` legt Editor und Bereiche danach mit Trennern aus, die sich verschieben lassen; die Anteile
  bleiben dabei erhalten.
- Kopfzeile (`DockablePane`): Titel, HTML/PDF (nur die Vorschau), die Auswahlliste der Seite (zeigt die Seite oder
  „Abgedockt“), „Abdocken“/„Andocken“ und „ד zum Ausblenden. Wieder einblenden: **Ansicht > Vorschau**.
  **Ansicht > Anordnung zurücksetzen** stellt den Standard her.
- Abgedockt: ein eigenes Fenster, das zum Hauptfenster gehört (Titel „Vorschau – <Skript> – Fountainizer Editor“).
  Beim ersten Abdocken liegt es genau dort, wo der Bereich war, danach dort, wo es zuletzt war. Schließen dockt
  den Bereich wieder an.
- Ziehen an der Kopfzeile: Über dem Fenster zeigt eine Markierung die Seite, die dem Mauszeiger am nächsten ist;
  dort wird der Bereich angedockt, bei mehreren Bereichen an einer Seite zwischen ihnen. Außerhalb des Fensters
  losgelassen, wird er abgedockt, an diese Stelle.
- HTML oder PDF gilt für das Fenster: Ein Tab, der nach vorne kommt oder ins Fenster wandert, zeigt dieselbe
  Ansicht.
- In der Sitzung (`session.properties`) je Fenster als `window.<n>.pane.preview.*` und `window.<n>.side.*`; eine
  Sitzung ohne diese Angaben bekommt den Standard.

### 4.19 Notizen

Eine Liste aller **Notizen** (`[[ … ]]`) des Skripts, als Ansicht im Bereich „Skript-Details“ (4.20).

- Die Notizen stehen in der Reihenfolge im Skript, nummeriert von 1 bis n. Ein Eintrag zeigt die Nummer, die Zeile im
  Skript („Zeile 129“, wie die Zeilennummern des Editors) und den Text der Notiz, in einem Absatz; lange Notizen
  werden nach etwa drei Zeilen gekürzt („…“), eine leere zeigt „(leer)“.
- **Springen:** Ein einfacher **Klick** auf eine Notiz setzt den Cursor im Skript genau vor ihr `[[`, ohne etwas zu
  markieren, und gibt dem Editor den Fokus, damit man gleich weiterschreibt. Ist die Zeile nicht zu sehen, rückt sie
  in die Mitte des Editors. Das Drücken der Maus ändert noch nichts (die Liste nimmt dem Editor den Fokus nicht); erst
  der Klick wählt die Notiz aus, schlicht grau markiert. Erreicht man die Liste mit Tab, wählt man mit den
  Pfeiltasten, **Enter** springt ebenso.
- Die Liste zeigt die Notizen des Skripts im vorderen Tab ihres Fensters; ohne Notizen einen Hinweis, wie man eine
  schreibt.
- Die Liste folgt dem Text: Sie wird nach jedem Parsen aktualisiert.
- **Nur Notizen:** Der Boneyard (`/* … */`) kommt nicht in die Liste. Er ist zum Wegräumen da, und im Editor ist er
  ohnehin sichtbar (grau) und mit der Suche zu finden.
- **Nicht auf der Titelseite:** Notizen dort werden nicht gesammelt; auf der Titelseite wird nicht kommentiert.
- Notizen und Positionen kommen vom Parser (6.7), nicht aus einer eigenen Suche im Editor.

Umsetzung (Schritt 16): `NotesView` ist die Ansicht „Notizen“ in den Skript-Details; `ScriptDocument.notesProperty()`
gibt nach jedem Parsen die Notizen aus `MetaData.getNotes()`, `ScriptEditor.goTo(Zeile, Spalte)` springt.

### 4.20 Skript-Details

Ein andockbarer Bereich (4.18) für alles, was man über das Skript wissen will: Er enthält mehrere **Ansichten**,
die Szenen (4.25), die Figuren (4.26) und die Notizen (4.19), später vielleicht Statistiken und andere Angaben über
das Skript. Zu sehen
ist immer eine; man schaltet zwischen ihnen um. So braucht eine neue Ansicht keinen
neuen Bereich, und man muss nicht immer mehr einblenden.

- **Leiste mit Tabs:** Am äußeren Rand des Bereichs steht je Ansicht ein Tab mit Symbol und gedrehtem Text
  („Notizen“). Ein Klick zeigt die Ansicht.
  - Links angedockt steht die Leiste links außen, rechts angedockt rechts außen, senkrecht.
  - Oben oder unten angedockt (und abgedockt) stehen die Tabs waagerecht am oberen Rand des Bereichs.
- **Einklappen:** Ein Klick auf den Tab der Ansicht, die gerade zu sehen ist, klappt den Bereich zu; nur die Leiste
  bleibt. Ein Klick auf einen Tab klappt ihn wieder auf, mit dieser Ansicht.
- **Die Vorschau gehört nicht dazu:** Sie bleibt ein eigener Bereich, man will sie neben einer Liste sehen.
- **Einer je Fenster:** Ansichten einzeln herausziehen oder an eine andere Seite legen kommt später, wenn nötig.
- **Merken:** Welche Ansicht zu sehen ist und ob der Bereich eingeklappt ist, gilt je Fenster und bleibt mit der
  Sitzung (4.8) erhalten, wie die Anordnung.
- **Standard:** links vom Editor, schmal (etwa 280 px, so breit wie eine Liste braucht), aufgeklappt mit den Szenen.
  Tabs in der Reihenfolge Szenen, Figuren, Notizen.

Umsetzung (Schritt 15):

- `ScriptDetailsPane` ist der Bereich mit der Leiste, mit den Ansichten „Szenen“, „Figuren“ und „Notizen“. Die
  Kopfzeile zeigt den Namen der Ansicht, die zu sehen ist, das eigene Fenster ebenso („Notizen – …“).
- Tabs: Symbol und Name; senkrecht links von unten nach oben, rechts von oben nach unten gelesen, das Symbol bleibt
  aufrecht. Der Tab der Ansicht, die zu sehen ist, ist hervorgehoben; eingeklappt keiner.
- Eingeklappt liegt nur die Leiste am Rand ihrer Seite, außerhalb der verschiebbaren Trenner; die Seite behält ihre
  Breite für das nächste Aufklappen. Abgedockt wird nicht eingeklappt.
- Breiten: Eine Seite, deren Trenner nie verschoben wurde, hat ihre Standardbreite (links und rechts die Hälfte,
  oben und unten 30 %; die Skript-Details allein an einer Seite 280 px). Gespeichert werden nur Breiten, die eingestellt
  wurden.
- **Ansicht > Skript-Details** blendet den Bereich ein und aus. In der Sitzung als `pane.details.collapsed` und
  `pane.details.view`.

### 4.21 Zoom im Editor

Die Schrift im Editor lässt sich vergrößern und verkleinern. Nur im Editor: Vorschau, Export und die übrige
Oberfläche bleiben, wie sie sind.

- **Für alle Editoren:** Eine Größe gilt für alle Tabs und Fenster. Sie wird in den Einstellungen gespeichert
  (`editor.zoom` in `settings.properties`, in Prozent) und gilt beim nächsten Start wieder.
- **Stufen:** 50, 67, 80, 90, 100, 110, 125, 150, 175, 200, 250, 300 %; 100 % ist die bisherige Größe (Courier
  Prime 15 px).
- **Alles wächst mit,** wie bei einer Lupe: Text, Zeilennummern, die Einrückungen und Abstände des Drehbuch-Layouts
  (4.11) und die Zeilen unter dem Cursor (4.15). Die Zeilennummern bleiben auf der Höhe ihrer Zeile.
- **Bedienung:**
  - **Strg + Plus / Minus / 0:** eine Stufe größer, eine kleiner, zurück auf 100 %. Die Kürzel stehen in den
    Einstellungen in der Gruppe „Editor“ und lassen sich ändern (4.13). Plus, Minus und 0 des Ziffernblocks gehen
    mit Strg immer.
  - **Strg + Mausrad** über dem Editor: nach oben größer, nach unten kleiner; ein Touchpad zoomt nicht bei jeder
    kleinen Bewegung, sondern etwa je Raste eines Mausrads.
  - **In der Werkzeugleiste:** Rechts über dem Editor stehen „−“, die Größe („100 %“) und „+“. Ein Klick auf die
    Größe öffnet die Liste der Stufen zum Auswählen; „−“ und „+“ gehen eine Stufe weiter und sind an der kleinsten
    und größten Stufe ausgegraut.
- Wo der Cursor steht, bleibt beim Zoomen im Blick.

Umsetzung (Schritt 17): `EditorZoom` kennt die Stufen und liest und schreibt `editor.zoom`; `Theme.editorZoomProperty()`
gilt für alle Editoren, `Workspace` speichert jede Änderung. `ScriptEditor` setzt Schrift- und Zeilennummerngröße in
seinem eigenen Stylesheet (`ScriptLayout.fontCss`) und misst Zeichenbreite und Zeilenhöhe mit der gezoomten Schrift;
der Abstand über Szenenüberschriften ist in Zeichen angegeben und wächst mit. Die Zoom-Knöpfe stehen rechts in der
kleinen Leiste unter jedem Editor (4.33). Aktionen `ZOOM_IN`,
`ZOOM_OUT`, `ZOOM_RESET` in der Gruppe „Editor“.

### 4.22 Takenummern im Editor

Der Editor zeigt vor jeder Figurenzeile ihre **Takenummer**, wie die Vorschau: „1 EDWARD (V.O.)“.

- **Wie Text:** in der Schrift und Farbe des Skripts, ein Zeichen Abstand vor dem Namen. Sie ist nur angezeigt: Im
  Text steht sie nicht, man kann sie nicht auswählen oder löschen, und ein Klick darauf setzt den Cursor in die Zeile.
- **Wo:** Hat der Name eine Einrückung, in der die Nummer Platz hat (Drehbuch-Layout, z. B. Vorlage „Hollywood“),
  steht sie darin. Sonst (Vorlage „Fountainizer“, oder ohne Drehbuch-Layout) bekommt der Text links einen schmalen
  Rand, so breit wie die längste Nummer, wie der Seitenrand in der Vorschau, und die Nummer steht dort.
- **Wie die Vorschau:** Steht im Skript „Options: no take numbers“ (4.17), zeigt auch der Editor keine Nummern,
  und der Rand fällt weg.
- Die Nummern kommen vom Parser (die Nummer der Figurenzeile, `Line.getLineTypeNumber()`) und folgen dem Text nach
  jedem Parsen. Sie wachsen mit dem Zoom (4.21).

Umsetzung (Schritt 18): `TakeNumbers` zeichnet die Nummern zusammen mit den Zeilennummern (die Grafik, die
RichTextFX vor jede Zeile setzt), über der Zeile, damit die Markierung der Cursorzeile sie nicht verdeckt.
`ScriptView` holt die Nummern beim Parsen, `ScriptEditor` legt fest, ob sie in der Einrückung oder im Rand stehen.

### 4.23 Flacher Stil

Die Bedienelemente sind flach statt im Stil von JavaFX (Modena) mit Verläufen und Kanten.

- **Flächen** von Knöpfen, Menüknöpfen, Tabs, Auswahllisten und Leisten sind einfarbig: kein Verlauf, keine helle
  Kante oben, kein Schatten darunter. Überfahren und Drücken zeigen sich nur an der Farbe der Fläche.
- **Ränder** sind dünn und dezent. **Textfelder** haben eine Linie und keinen eingedrückten Schatten.
- **Fokus:** eine schlichte Linie in der Akzentfarbe statt eines Leuchtrahmens.
- **Bildlaufleisten:** ein schmaler, abgerundeter Griff ohne Rinne und ohne Pfeile in einer Fläche.
- Gilt für alle Fenster und Dialoge und mit jeder Farbpalette (4.10); die Farben bleiben die der Palette.

Umsetzung (Schritt 19): `flat.css`, das `Theme` jedem Fenster nach der Palette und vor `editor.css` gibt. Es setzt
die Farben, aus denen Modena seine Elemente zeichnet (`-fx-body-color`, `-fx-inner-border`,
`-fx-shadow-highlight-color`, `-fx-faint-focus-color` …), auf schlichte Werte und ersetzt die wenigen Verläufe, die
Modena direkt zeichnet (Menü-, Werkzeug- und Tableiste, Textfelder, Bildlaufleisten, Trenner).

### 4.24 Eigene Titelleiste

Das Hauptfenster hat statt der Fensterleiste des Systems eine eigene Titelleiste in den Farben der Palette, flach wie
der Rest (4.23).

- Links das Menü (Datei, Ansicht), in der Mitte der Titel des Fensters, rechts die Knöpfe des Systems (minimieren,
  maximieren, schließen). Sie werden zur Palette passend hell oder dunkel gezeichnet.
- Verschieben, Doppelklick zum Maximieren, Einrasten am Bildschirmrand und Größe ändern gehen wie gewohnt; gezogen
  wird an der freien Fläche und am Titel.
- Abgedockte Bereiche (4.18) bekommen dieselbe Titelleiste: oben der Titel des Fensters und die Knöpfe des Systems
  (maximieren, schließen), darunter die Kopfzeile des Bereichs wie angedockt. An der Titelleiste wird das Fenster
  verschoben; an der Kopfzeile lässt sich der Bereich wie gewohnt ins Hauptfenster ziehen. Schließen dockt ihn wieder
  an; das eigene „ד zum Ausblenden fällt im abgedockten Fenster weg. Minimieren gibt es dort nicht: Das Fenster gehört
  zum Hauptfenster und wird mit ihm minimiert.
- Dialoge behalten vorerst die Fensterleiste des Systems.

Umsetzung (Schritt 20): editorUI nutzt dafür JavaFX 27 (vorher 19; simplegui bleibt auf 19). `EditorWindow` öffnet
sein Fenster mit `StageStyle.EXTENDED` und setzt eine `HeaderBar` mit dem Menü und dem Titel oben hinein.

### 4.25 Szenen

Eine Liste aller **Szenen** des Skripts, als Ansicht im Bereich „Skript-Details“ (4.20), dort der erste Tab.

- Die Szenen stehen in der Reihenfolge im Skript, nummeriert von 1 bis n. Ein Eintrag ist eine Zeile: die Nummer,
  die Szenenüberschrift so, wie sie im Skript steht (ohne den Punkt einer erzwungenen Überschrift), und rechts die
  Zeile im Skript („Zeile 120“). Eine Überschrift, die nicht in die Breite passt, endet mit „…“; ganz zu lesen ist
  sie im Tooltip.
- **Springen:** wie bei den Notizen (4.19). Ein einfacher Klick setzt den Cursor an den Anfang der Überschrift und
  gibt dem Editor den Fokus; ist die Zeile nicht zu sehen, rückt sie in die Mitte. Das Drücken der Maus ändert noch
  nichts; erst der Klick wählt die Szene aus, schlicht grau markiert. Mit Tab erreicht: Pfeiltasten und Enter.
- **Läuft nicht mit:** Die Liste markiert nur die Szene, die man angeklickt hat, nicht die, in der der Cursor steht.
- Ohne Szenen zeigt sie einen Hinweis, wie man eine schreibt („INT.“, „EXT.“ … am Zeilenanfang, oder ein Punkt).
- Die Liste zeigt die Szenen des Skripts im vorderen Tab und folgt dem Text: Sie wird nach jedem Parsen
  aktualisiert. Die Szenen kommen vom Parser (Zeilen vom Typ Szenenüberschrift), nicht aus einer eigenen Suche.

### 4.26 Figuren

Eine Liste aller **Figuren** des Skripts, als Ansicht im Bereich „Skript-Details“ (4.20), dort der zweite Tab.

- Ein Eintrag zeigt, wie die Figurenseite im Druck: den Namen (so, wie er zuerst im Skript steht), die Anzahl der
  Takes und den ersten und letzten Take („84 Takes · 1–312“). Kurznamen (`ROBERT = ROB`) zählen zur Figur, wie im
  Druck.
- **Sortierung:** umschaltbar über der Liste, **nach Takes** (die meisten zuerst; Standard) oder **nach Name**. Die
  Wahl gilt je Fenster und bleibt mit der Sitzung (4.8) erhalten, als `pane.details.characters.sort`.
- **Durch die Takes gehen:** Ein Klick auf eine Figur setzt den Cursor vor den Namen ihres ersten Takes und gibt dem
  Editor den Fokus. Jeder weitere Klick auf dieselbe Figur springt zu ihrem nächsten Take, nach dem letzten wieder
  zum ersten. „Weiter“ heißt: Steht der Cursor auf einem Take dieser Figur, geht es zum nächsten; sonst zum ersten.
  Der Eintrag zeigt dabei, wo man ist („Take 3 von 84“), bis man eine andere Figur wählt oder weiterschreibt.
  Sonst wie bei den Notizen: Drücken ändert nichts, die Markierung ist schlicht grau, mit Tab erreicht springt Enter.
- Die Takes und ihre Zählung sind die des Parsers, auch wenn das Skript keine Takenummern druckt (4.22).
- Ohne Figuren zeigt die Liste einen Hinweis, wie man eine schreibt (Name in Großbuchstaben nach einer Leerzeile,
  oder `@`).
- Die Liste zeigt die Figuren des Skripts im vorderen Tab und folgt dem Text: Sie wird nach jedem Parsen
  aktualisiert.

Umsetzung (Schritt 21, für 4.25 und 4.26): `ScriptOutline` holt aus dem Parse-Ergebnis die Szenen (Zeilen vom Typ
Szenenüberschrift) und die Figuren (`MetaData.getCharacters()`, dazu die Zeilen ihrer Takes über
`resolveCharacterAbbreviation`); `ScriptDocument.outlineProperty()` gibt es nach jedem Parsen. `ScenesView` und
`CharactersView` zeigen es; alle drei Listen der Skript-Details (auch `NotesView`) teilen sich `DetailsList` (Klick,
Enter, Drücken ändert nichts, graue Markierung). Die Sortierung der Figuren gehört zur Anordnung des Fensters
(`DockLayout.characterSort`).

### 4.27 Filter in den Skript-Details

Über jeder Liste der Skript-Details (Szenen, Figuren, Notizen) steht ein kleines Feld zum **Filtern**.

- Was man eingibt, filtert die Liste sofort: Es bleiben nur die Einträge, die den Text enthalten, ohne auf Groß- und
  Kleinschreibung zu achten. Szenen nach ihrer Überschrift, Figuren nach ihrem Namen, Notizen nach ihrem Text.
- **Nummern:** Bei Szenen und Notizen findet eine Zahl den Eintrag mit genau dieser Nummer (und Überschriften bzw.
  Notizen, die die Zahl enthalten): „12“ findet Szene 12, nicht Szene 112. Die Einträge behalten ihre Nummern.
- **Tasten im Feld:** Enter springt zum ersten Treffer, Pfeil nach unten geht in die Liste, Escape leert das Feld.
- Passt nichts, sagt die Liste es („Nichts passt zum Filter.“). Der Filter bleibt, wenn sich der Text ändert oder man
  das Skript wechselt; er gilt dann für das neue.

Umsetzung (Schritt 24): das Feld gehört zu `DetailsList`; jede Ansicht gibt an, wann ein Eintrag passt.

### 4.28 Szenen aufklappen

In der Ansicht „Szenen“ (4.25) steht vor jeder Szene ein kleiner Pfeil (▸). Ein Klick darauf **klappt die Szene auf**
(▾): darunter steht, wer in ihr spricht, in der Reihenfolge des ersten Auftritts, mit der Zahl seiner Takes in dieser
Szene, z. B. „EDWARD (3), WILL (1)“. Ohne Takes: „Niemand spricht.“ Ein zweiter Klick klappt sie wieder zu.

- Der Klick auf den Pfeil springt nicht zur Szene; der Klick auf den Rest des Eintrags schon, wie bisher.
- **Zur Figur springen:** Die Namen sind Links (beim Darüberfahren unterstrichen). Ein Klick wechselt in die Ansicht
  „Figuren“ (4.26) und wählt dort den Eintrag der Figur aus, in die Liste gescrollt; der Cursor bleibt, wo er ist.
  Versteckt der Filter der Figuren den Eintrag, wird er geleert.
- Abkürzungen und Gruppen („ANNA + BOB“) zählen für jede Figur, wie auf der Figurenseite. Was vor der ersten
  Überschrift gesprochen wird, gehört zu keiner Szene.
- Der **Filter** (4.27) findet Szenen auch nach den Figuren, die darin sprechen: „jenny“ zeigt alle Szenen mit Jenny.
- Aufgeklappte Szenen bleiben offen, solange man im selben Skript schreibt; beim Wechsel des Skripts sind alle zu.

Umsetzung (Schritt 25): `ScriptOutline.Scene` hat die Figuren der Szene mit den Zeilen ihrer Takes dort (`SceneCharacter`); `ScenesView` merkt sich die
offenen Szenen nach ihrer Nummer.

### 4.29 Hinweis, wenn kein Skript offen ist

Ist kein Tab offen, steht mitten im Editor-Bereich ein Hinweis: „Kein Skript offen“, darunter „Leg ein neues Skript
an, oder öffne eines über Datei > Öffnen…“ und ein Knopf **Neues Skript**. Er tut dasselbe wie das „+“
(4.16): zuerst die Skript-Eigenschaften (4.17), dann der neue Tab. Sobald ein Tab offen ist, verschwindet der Hinweis.

### 4.30 Suchen und Ersetzen

**Bearbeiten > Suchen/Ersetzen…** (Strg+F) öffnet ein eigenes kleines Fenster „Suchen und Ersetzen“ neben dem
Editor; es sucht im Skript, das vorne ist, und folgt dem Tab-Wechsel. Das Kürzel ist einstellbar (4.13, Gruppe
Editor). Ist im Editor ein Stück einer Zeile ausgewählt, wird es der Suchtext.

- **Felder:** Suchen und Ersetzen; daneben „3 von 293“, „Nicht gefunden“ (rot) oder nach dem Ersetzen „12 ersetzt“.
- **Häkchen:** „Groß-/Kleinschreibung beachten“ (aus: „will“ findet auch „WILL“) und „Nur ganze Wörter“ („Will“
  findet nicht „William“; ein Apostroph beendet das Wort, „WILL'S“ zählt also).
- **Nur in:** Häkchen für die Fountain-Elemente Szenen, Figuren, Dialog, Klammern, Handlung, Übergänge, Zentriert,
  Lyrics und Titelseite. Gesucht wird nur in Zeilen dieser Elemente; ist nichts angekreuzt, überall.
- **Treffer:** Schon beim Tippen werden alle Treffer im Text hinterlegt, der aktuelle kräftiger und ausgewählt; der
  Editor scrollt zu ihm. Der erste aktuelle ist der erste ab dem Cursor.
- **Knöpfe und Tasten:** Weiter (Enter), Zurück (Umschalt+Enter), beide springen am Ende wieder an den Anfang.
  Ersetzen (Enter im Ersetzen-Feld) ersetzt den aktuellen Treffer und geht zum nächsten; Alle ersetzen ersetzt alle
  Treffer als **ein** Schritt, den Rückgängig wieder zurücknimmt. Schließen oder Escape schließt das Fenster und nimmt
  die Markierungen weg.
- Gesucht wird der Text, wie er dasteht (keine Muster). Schreibt man weiter, während das Fenster offen ist, werden
  die Treffer nach dem nächsten Parsen neu gefunden.

Umsetzung (Schritt 27): `TextSearch` (Suchen, Ersetzen, Markieren), `FindDialog` (eines je Fenster), die
Markierungen legt `ScriptEditor` als Stilklassen `find-match`/`find-current` über das Highlighting.

### 4.31 Andockbare Toolbar

Die Toolbar (4.12) gehört nicht mehr zu jedem Editor-Tab, sondern zum **Fenster**: eine Toolbar je Fenster, die
immer auf das Skript im Tab vorne wirkt. Sie lässt sich wie die Bereiche (4.18) an eine Seite andocken oder
abdocken, ist aber eine **schlanke Leiste ohne Kopfzeile**.

**Inhalt:** **B**, *I*, U | Notiz, Boneyard | Szene, Figur, Übergang, Zentriert, Lyrics | Seitenumbruch. Die
Hervorhebungs-Knöpfe zeigen, was am Cursor des Tabs vorne gilt. Ohne offenen Tab sind die Knöpfe gesperrt. Der Zoom
ist nicht mehr in der Toolbar, sondern in der Leiste unter jedem Editor (4.33).

**Griff:** Vorne an der Leiste ein Griff (⋮⋮) mit einem kleinen ▾.

- **Ziehen am Griff** an eine Seite des Fensters dockt sie dort an; die Markierung zeigt die nächste Seite, wie bei
  den Bereichen. Außerhalb des Fensters losgelassen, wird sie abgedockt, an diese Stelle.
- **Klick auf ▾ oder Rechtsklick auf den Griff** öffnet ein Menü: Oben, Unten, Links, Rechts (die aktuelle Seite
  ist angehakt), Abdocken bzw. Andocken, Ausblenden.

**Plätze:**

- **Oben** (Standard) und **unten:** waagrecht über die ganze Breite des Fensters, ganz außen: oben direkt unter der
  Titelleiste mit dem Menü, über allen Bereichen; unten unter allen Bereichen.
- **Links** und **rechts:** senkrecht, ganz außen am Fensterrand, außerhalb der Bereiche und ihrer Tab-Leisten. Die
  Knöpfe stehen untereinander, alle gleich breit; die Trenner sind waagrecht.
- **Abgedockt:** ein kleines eigenes Fenster ohne Titelleiste, so groß wie die waagrechte Leiste, das über seinem
  Hauptfenster bleibt. Verschoben wird es am Griff; das Menü am Griff dockt es wieder an (an die Seite, an der es
  zuletzt war) oder blendet es aus.
- Was nicht hineinpasst, kommt wie bisher in das Menü » am Ende der Leiste (senkrecht: unten).

**Ein- und ausblenden:** **Ansicht > Toolbar** (Häkchen). **Ansicht > Anordnung zurücksetzen** legt sie wieder
oben hin und blendet sie ein.

**Gemerkt** wird sie mit der Anordnung des Fensters (4.18): Seite, abgedockt, sichtbar und wo ihr Fenster zuletzt
war; in der Sitzung als `window.<n>.toolbar.*`. Eine Sitzung ohne diese Angaben bekommt den Standard (oben).

Die Tastenkürzel (4.13) bleiben, wie sie sind, und wirken auch bei ausgeblendeter Toolbar.

### 4.32 Andockbare Suchleiste

Neben dem Dialog Suchen/Ersetzen (4.30) gibt es eine **schlanke Suchleiste** für das schnelle Suchen, wie in einem
Browser. Sie gehört zum Fenster, sucht im Skript im Tab vorne und folgt dem Tab-Wechsel.

**Inhalt:** Griff (⋮⋮ ▾) | Suchfeld | „3 von 293“ bzw. „Nicht gefunden“ | ↑ ↓ | Häkchen „Aa“
(Groß-/Kleinschreibung beachten). Kein ×: ausblenden über Ansicht > Suchleiste oder Escape im Suchfeld.

- Schon beim Tippen werden alle Treffer im Text markiert, der aktuelle ausgewählt; der erste ist der erste ab dem
  Cursor. Markiert wird wie im Dialog (4.30).
- **Enter** springt zum nächsten Treffer, **Umschalt+Enter** zum vorigen, ↑ und ↓ ebenso; am Ende geht es am
  Anfang weiter.
- **Escape** oder × blendet die Leiste aus, nimmt die Markierungen weg und gibt dem Editor den Fokus zurück; der
  Cursor steht dann beim aktuellen Treffer.
- Zum Ersetzen gibt es den Dialog Suchen/Ersetzen (4.30, Strg+H). Öffnet man ihn, bleibt die Leiste stehen, aber
  solange der Dialog offen ist, markiert nur er; schließt er, markiert wieder die Leiste.
- Mehr Häkchen (ganze Wörter, nur in Elementen) hat nur der Dialog; die Leiste bleibt einfach.

**Sichtbar** ist die Leiste von Anfang an, wie die Toolbar; ein- und ausblenden über **Ansicht > Suchleiste**
(Ansicht ist für das, was zu sehen ist; Bearbeiten öffnet Dialoge). Gemerkt wird, ob sie zu sehen ist.

**Strg+F** (Aktion „Suchen“, einstellbar, 4.13) blendet die Leiste ein und setzt den Fokus ins Suchfeld; der Text
darin ist ausgewählt, so dass man gleich Neues tippen kann. Ist im Editor ein Stück einer Zeile ausgewählt, wird es
der Suchtext. **Bearbeiten > Suchen/Ersetzen…** öffnet den Dialog (4.30), mit dem Kürzel **Strg+H**.

Solange die Leiste zu sehen ist und etwas darin steht, sind die Treffer markiert; beim Tab-Wechsel werden sie im
neuen Skript markiert, ohne dass der Cursor springt.

**Andocken** wie die Toolbar (4.31), am Griff ziehen oder über das Menü am Griff:

- **Oben** (Standard) und **unten:** waagrecht über die ganze Breite des Fensters. Liegt die Toolbar auf derselben
  Seite, ist die Toolbar weiter außen und die Suchleiste zwischen ihr und den Bereichen.
- **Abgedockt:** ein kleines eigenes Fenster ohne Titelleiste über dem Hauptfenster, verschoben am Griff.
- Links und rechts gibt es nicht: ein Suchfeld braucht Breite.

**Gemerkt** wird mit der Anordnung des Fensters, wo sie liegt und ob sie zu sehen ist (`window.<n>.search.*`).

### 4.33 Leiste unter dem Editor

Unter jedem Editor liegt eine kleine Leiste, die zum Editor gehört (sie wandert mit dem Tab):

- **links:** wo der Cursor steht, „Zeile 12, Spalte 5“, gezählt ab 1 wie die Zeilennummern; ändert sich bei jeder
  Bewegung des Cursors.
- **rechts:** der Zoom (4.21): −, die Größe mit der Liste der Stufen, +. Er gilt weiter für alle Editoren.

Die Knöpfe nehmen dem Editor den Fokus nicht; die Tooltips nennen die Kürzel (4.13).

### 4.34 Ausschneiden, Kopieren, Einfügen

**Bearbeiten** hat Ausschneiden (Strg+X), Kopieren (Strg+C) und Einfügen (Strg+V), über die Zwischenablage des
Systems. Sie wirken auf das, was den Fokus hat: ein Textfeld (Suchleiste, Filter, Dialoge), sonst den Editor vorne.
Die Kürzel sind fest (sie sind in 4.13 reserviert).

### 4.35 Figuren bearbeiten

In der Ansicht „Figuren“ (4.26) steht vor jeder Figur ein kleiner Pfeil (▸), wie bei den Szenen (4.28). Ein Klick
darauf **klappt die Figur auf** (▾); darunter stehen Eingabefelder:

| Feld | Art | |
|---|---|---|
| **Name** | einzeilig | wie er über den Dialogen steht; ändert ihn im ganzen Skript (unten) |
| **Geschlecht** | Auswahl mit freiem Text | männlich, weiblich, divers, unbekannt; man kann auch selbst etwas eintippen |
| **Eigenschaften** | einzeilig | z. B. „mürrisch, loyal, Mitte 50“ |
| **Hintergrund** | mehrzeilig, wächst mit | die Hintergrundgeschichte |

- Der Klick auf den Pfeil springt nicht zur Figur; der Klick auf den Rest des Eintrags schon, wie bisher (4.26).
  Mehrere Figuren können offen sein; sie bleiben offen, solange man im selben Skript schreibt.
- **Gespeichert** wird im Skript selbst, in einem Block ganz am Ende der Datei (6.11): Er reist mit der Datei, wird
  nicht gedruckt und bleibt gültiges Fountain. **Im Editor ist der Block nicht zu sehen:** Beim Öffnen nimmt der
  Editor ihn aus dem Text und hält die Angaben selbst; beim Speichern (auch in Sicherungen und Versionen, 4.7) und
  für Vorschau und Druck hängt er ihn wieder an. Die Angaben bearbeitet man nur hier.
- Eine Änderung (außer beim Namen, unten) wird übernommen, wenn man das Feld verlässt oder (einzeilig) Enter drückt;
  das Skript gilt dann als geändert. Escape stellt den Wert vor der Änderung wieder her. Strg+Z im Text macht
  Änderungen der Angaben nicht rückgängig, sie stehen ja nicht im Text.
- Ein leeres Feld steht nicht im Block. Ist alles leer, verschwindet die Figur aus dem Block, ist er leer, der Block.
- Der **Filter** (4.27) findet Figuren auch nach ihren Eigenschaften.

**Umbenennen:** Der Name ist **gesperrt**: Das Feld ist grau, daneben steht ein geschlossenes Schloss.

- Ein Klick auf das Schloss **entsperrt** ihn: Das Schloss geht auf, der Cursor steht im Feld, der Name ist markiert.
  Jeder getippte Name steht **sofort im ganzen Skript**: in den Figurenzeilen unten, im Editor, in der Vorschau und
  bei den Takes. Die Liste der Figuren bleibt dabei, wie sie ist, damit das Feld bei seiner Figur bleibt.
- Geändert werden dabei genau die Zeilen dieser Figur, wie sie beim Entsperren waren: Heißt ein Name unterwegs wie
  eine andere Figur (BOB auf dem Weg von JIM zu BOBBY), bleiben deren Zeilen, wie sie sind. Ist das Feld leer, bleibt
  im Skript der letzte Name stehen.
- **Schloss zu oder Enter** übernimmt den Namen, als ein Schritt zum Rückgängigmachen (unten). Das Feld wird wieder
  grau.
- **Esc oder ein Klick woanders** (im Editor, in der Liste, in einem anderen Bereich) stellt alles wieder her, wie es
  vor dem Entsperren war, im Skript und im Feld, und sperrt den Namen. Ein Wechsel in ein anderes Fenster oder
  Programm zählt nicht als Klick woanders. Ebenso, wenn sich der Text unterwegs anders ändert (ein Plugin, Rückgängig
  über das Menü).
- Solange der Name entsperrt ist, ist nichts davon ein Schritt zum Rückgängigmachen; ist er wiederhergestellt, ist auch
  der Verlauf wie vorher, Wiederholen eingeschlossen.
- Kann das Skript nur gelesen werden, lässt sich das Schloss nicht öffnen.

Übernommen wird der neue Name im ganzen Skript, als ein Schritt zum Rückgängigmachen:

- Geändert werden nur **Figurenzeilen**: der Name über jedem Dialog dieser Figur, mit Zusatz („ROBERT (V.O.)“ wird
  „BOB (V.O.)“), in Gruppen („ROBERT + ALICE“), mit `@` oder `^` (Doppeldialog), und der volle Name in Zeilen mit
  Kurznamen („ROBERT = ROB“ wird „BOB = ROB“; Takes, die mit dem Kurznamen stehen, bleiben). Der Name im Fließtext
  (Action, Dialog) bleibt, wie er ist.
- Die Angaben der Figur gehen mit auf den neuen Namen, ebenso ein „hervorheben …“ in den Optionen des Skripts (6.6), wenn es
  diese Figur nennt.
- Der Name wird geschrieben, wie er getippt ist. Hat er einen Kleinbuchstaben („McClane“), bekommt er in den
  Figurenzeilen ein `@` davor („@McClane“), sonst erkennt Fountain dort keine Figur; steht schon eines da, bleibt
  es. Ist der neue Name ganz in Großbuchstaben, fällt ein `@` davor weg, er braucht keines. In den Optionen des Skripts steht er ohne `@`. Ein getipptes `@` am Anfang zählt nicht zum Namen.
- **Leer** geht nicht: das Feld zeigt wieder den alten Namen.
- Heißt schon eine **andere Figur** so, fragt der Editor: „EDWARD gibt es schon. Zusammenführen?“ – Ja führt die
  beiden zusammen (4.36, mit der vorhandenen Figur als Ziel), Nein stellt den alten Namen wieder her.

### 4.36 Figuren zusammenführen

Wer dieselbe Figur unter zwei Namen geschrieben hat („ED“ und „EDWARD“, ein Tippfehler), führt sie zusammen.

- **Mehrere auswählen:** In der Figurenliste wählt Strg+Klick weitere Figuren dazu oder nimmt sie heraus,
  Umschalt+Klick einen Bereich. Dabei springt der Editor nicht. Ein einfacher Klick wählt wieder nur eine Figur und
  springt zu ihrem Take, wie bisher (4.26). Auswählen ist nicht Aufklappen.
- Sind **zwei oder mehr** Figuren ausgewählt, erscheint über der Liste der Knopf **„Zusammenführen…“**.
- Er fragt in einem kleinen Dialog: „Zu welcher Figur zusammenführen?“ – die ausgewählten Figuren zur Wahl, mit
  ihren Takes; vorgewählt ist die mit den meisten Takes. „Zusammenführen“ führt aus, „Abbrechen“ lässt alles, wie es
  ist.
- **Was geschieht:** Die Figurenzeilen der anderen Figuren bekommen den Namen der gewählten, wie beim Umbenennen
  (4.35). Ihre Angaben gehen in die gewählte Figur auf: ihr Geschlecht bleibt, ist es leer, kommt das erste
  vorhandene dazu; Eigenschaften und Hintergrund werden angehängt (durch eine Leerzeile getrennt). Die Einträge der
  anderen verschwinden aus dem Block. Alles zusammen ist ein Schritt zum Rückgängigmachen.
- **Rückgängig heißt ganz:** Strg+Z nach dem Zusammenführen (und ebenso nach dem Umbenennen, 4.35) stellt nicht nur
  den Text wieder her, sondern auch die Angaben aller beteiligten Figuren, genau wie vorher; Wiederholen führt
  wieder zusammen. Das ist die Ausnahme von „Strg+Z macht Änderungen der Angaben nicht rückgängig“ (4.35): Die
  Angaben gehen hier mit dem Text, also auch mit seinem Rückgängigmachen. (Bis Schritt 31 stellte Strg+Z nur den
  Text wieder her; die Angaben blieben bei der Zielfigur.)
- Danach ist die gewählte Figur ausgewählt; ihre Takes zählen alle zusammen.

### 4.37 Mit Strg+Klick zu Szene oder Figur

Ein Klick mit gedrückter **Strg**-Taste in den Text zeigt, was dort steht, in den Skript-Details (4.20):

- auf einer **Szenenüberschrift:** die Ansicht „Szenen“ mit dieser Szene ausgewählt, aufgeklappt (4.28) und in die
  Liste gescrollt;
- auf einer **Figurenzeile:** die Ansicht „Figuren“ mit dieser Figur ausgewählt, aufgeklappt mit ihren Feldern
  (4.35) und in die Liste gescrollt. In einer Gruppe („ROBERT + ALICE“) die Figur, auf die geklickt wurde;
- sonst geschieht nichts Besonderes. Der Cursor geht wie bei jedem Klick an die Stelle.

Versteckt der Filter den Eintrag, wird er geleert. Ist der Bereich Skript-Details eingeklappt, klappt er auf.

**Erkennbar:** Hält man Strg und fährt mit der Maus über eine solche Zeile, wird der Mauszeiger zur Hand und die
Zeile unterstrichen; lässt man Strg los oder geht weiter, ist es wieder wie vorher.

**Mit der Tastatur:** **Strg+Enter** zeigt, was an der Stelle des Cursors steht, wie ein Strg+Klick dort. Das Kürzel
ist einstellbar (4.13, „Szene/Figur in den Skript-Details zeigen“).

### 4.38 Enter beginnt ein neues Element

In Fountain trennt eine Leerzeile die Elemente (Szene, Action, Figur mit Dialog …). Deshalb macht **Enter zwei
Zeilenumbrüche**: Der Cursor steht danach am Anfang eines neuen Elements, mit einer Leerzeile darüber.

- **Ein Umbruch,** wo das nächste Element direkt darunter gehört:
  - am Ende einer **Figurenzeile** und einer **Regieanweisung** im Dialog (`(leise)`): Dort folgt der Dialog ohne
    Leerzeile;
  - am Ende einer **Action**: Oft geht sie in der nächsten Zeile weiter. Ein zweites Enter, in der dann leeren
    Zeile, beginnt das neue Element;
  - auf der **Titelseite** (4.17): Die Angaben stehen Zeile an Zeile;
  - in einer Leerzeile: Dort steht schon eine, eine zweite würde nur Platz machen.
- **Umschalt+Enter** macht immer genau einen Umbruch, z. B. für einen Dialog über mehrere Zeilen oder eine Action
  mit Zeilenwechsel.
- Enter mitten in einer Zeile teilt sie wie bisher, nur eben mit einer Leerzeile dazwischen.
- Das Autocomplete (4.9) behält Enter: Ist die Liste offen, übernimmt Enter den Namen und setzt den Cursor in die
  Zeile darunter, wo der Dialog hingehört.
- **Beginnt Enter einen neuen Absatz** (der Cursor steht danach in einer leeren Zeile unter einer Leerzeile: nach
  Dialog, einer Szenenüberschrift oder Enter in einer leeren Zeile), öffnet sich dort die Liste der Figuren (4.9).
  Abschaltbar in Einstellungen > Allgemein: „Figuren in einem neuen Absatz vorschlagen“ (`editor.suggestCharacters`,
  Standard an).
- **Sofort eingerückt:** Mit dem Drehbuch-Layout steht die Zeile unter einer Figur sofort an der Stelle des Dialogs,
  und eine gerade getippte Figur (`FELIX` nach einer Leerzeile, noch ohne Dialog) schon an der Stelle der Figur. Der
  Parser macht sie erst mit der ersten Zeile Dialog zur Figur; ohne das spränge beides beim ersten Buchstaben. Gilt
  für die Zeile des Cursors; die übrigen Zeilen zeigen, was der Parser sagt.
- Ein Schritt zum Rückgängigmachen.

### 4.39 Zeilen und Takes verschieben

**Strg+Umschalt+Pfeil hoch/runter** verschiebt, wo der Cursor steht:

- **in einer Figurenzeile:** den ganzen **Take**, also Figurenzeile, Regieanweisungen und Dialog bis zur nächsten
  Leerzeile. Er tauscht den Platz mit dem Block davor bzw. danach (Take, Action, Szene …); die Leerzeilen dazwischen
  bleiben, wo sie sind;
- **sonst:** die **Zeile** (bei einer Auswahl über mehrere Zeilen: alle ausgewählten Zeilen) um eine Zeile nach oben
  bzw. unten.

Der Cursor und eine Auswahl wandern mit. Am Anfang bzw. Ende des Textes geschieht nichts. Jedes Verschieben ist ein
Schritt zum Rückgängigmachen. Die Kürzel sind einstellbar (4.13, Gruppe Editor).

Umsetzung (Schritt 30, auch 4.38): `LineEdits` rechnet Enter und das Verschieben auf dem Text; eine Figurenzeile
erkennt es am letzten Parse oder, frisch getippt, an der Form (Großbuchstaben nach einer Leerzeile, keine Szene, kein
Übergang; `@Name`). Der Editor fängt die Tasten nach dem Autocomplete ab.

### 4.40 Zeilenweise scrollen

**Strg+Pfeil hoch/runter** scrollt den Editor um eine Zeile, ohne den Cursor zu bewegen; der Cursor darf dabei
aus dem Bild laufen. Die nächste Bewegung des Cursors holt ihn zurück ins Bild. Die Kürzel sind einstellbar (4.13).

Alle neuen Tastenkürzel (4.37, 4.39, 4.40) stehen in Einstellungen > Tastenkürzel, Gruppe Editor, und lassen sich
dort ändern oder entfernen. Seit 4.45 auch Enter und Umschalt+Enter.

### 4.41 Abstand auch zum oberen Rand

Wie zum unteren Rand (4.15) hält der Editor auch zum **oberen Rand** Abstand: Kommt der Cursor beim Tippen oder mit
den Pfeiltasten näher als N Zeilen an den oberen Rand, scrollt der Editor mit, sodass N Zeilen darüber sichtbar
bleiben. Es gilt dieselbe Einstellung N (Standard 10, 0 schaltet beides ab, im niedrigen Fenster höchstens die
halbe Höhe). Ganz am Anfang des Textes steht die erste Zeile weiterhin oben; darüber ist kein leerer Platz.

### 4.42 Editor und Vorschau gemeinsam scrollen

Scrollt man den Editor, scrollt die HTML-Vorschau mit, und umgekehrt: Oben steht in beiden dieselbe Stelle des
Skripts. Grundlage ist die Zeilenzuordnung (`data-line`, 4.3, 6.1); zwischen zwei zugeordneten Zeilen wird
anteilig gerechnet, damit es gleichmäßig läuft.

- **Einschaltbar** unter Einstellungen > Allgemein > Editor: „Editor und Vorschau gemeinsam scrollen“, Standard an.
- Ist es aus, folgt die Vorschau wie bisher nur dem Cursor (4.2).
- Gilt für die HTML-Vorschau; die PDF-Vorschau hat keine Zeilenzuordnung und scrollt weiter für sich.
- Titel- und Figurenseite der Vorschau gehören keiner Editorzeile: Steht die Vorschau dort, bleibt der Editor oben.

Umsetzung: Die Seite rechnet in `preview.js` Zeile ↔ Position (`fountainizerScrollToLine`, `fountainizerTopLine`);
der Editor meldet seine oberste Zeile nach jedem Layout, die Vorschau nach Mausrad, Ziehen am Scrollbalken und
Tasten. Was der eine beim anderen auslöst, meldet dieser nicht zurück. Gespeichert als `editor.scrollWithPreview`.

### 4.43 Klick in die Vorschau springt in den Editor

Ein Klick in die **HTML-Vorschau** setzt den Cursor im Editor an den Anfang der Zeile, aus der das angeklickte
Element stammt, scrollt den Editor dorthin und gibt ihm den Fokus, sodass man sofort weiterschreiben kann.

- Ein Klick auf Titel- oder Figurenseite springt nicht.
- Zieht man mit der Maus (z. B. um Text zu markieren), springt nichts.
- Die Vorschau scrollt dabei nicht weg: Die angeklickte Stelle bleibt, wo sie ist.

### 4.44 Tippfehler in Figurennamen

Steht eine Figur unter einem Namen, der fast genauso heißt wie eine häufigere Figur („EDWRAD“ neben „EDWARD“), ist
das meist ein Tippfehler. Die Figurenliste (4.26) weist darauf hin und bietet an, die beiden zusammenzuführen.

**Wann zwei Namen ähnlich sind:**

- Verglichen werden die Namen, wie die Liste sie zeigt: ohne `@`, ohne Zusatz („(V.O.)“), ohne auf Groß- und
  Kleinschreibung zu achten. In Gruppen („ROBERT + ALICE“) zählt jeder Name für sich. Ein Kurzname (`ROBERT = ROB`)
  gehört schon zu seiner Figur (4.26) und wird nicht verglichen.
- Maß ist die **Damerau-Levenshtein-Distanz**: wie viele Buchstaben man ändern, einfügen, löschen oder mit dem
  Nachbarn vertauschen muss, damit aus dem einen Namen der andere wird. Ähnlich sind Namen mit einer Distanz von
  höchstens **1** bei bis zu 7 Buchstaben, höchstens **2** ab 8 Buchstaben (gezählt beim kürzeren Namen). Leerzeichen
  zählen als Buchstaben.
- **Umlaute:** Ä, Ö, Ü gelten auch ausgeschrieben als AE, OE, UE (ß ist in Großbuchstaben ohnehin SS). Die Namen werden
  so ein zweites Mal verglichen, es zählt die kleinere Distanz: KÖNIG und KOENIG sind derselbe Name (Distanz 0),
  MÜLLER und MUELER eine Änderung auseinander.
- **Nummern:** Unterscheiden sich die Namen in einer Ziffer („POLIZIST 1“, „POLIZIST 2“, „MANN“ und „MANN 2“), sind sie
  nie ähnlich: Es sind verschiedene Figuren.
- **Kurze Namen** (bis 4 Buchstaben) sind ähnlich nur, wenn zusätzlich der seltenere höchstens **2 Takes** hat und der
  häufigere mindestens **dreimal so viele**. Bei kurzen Namen ist ein Buchstabe oft eine andere Figur (TOM und TIM);
  ein Tippfehler dagegen passiert selten.
- Den Hinweis bekommt die Figur mit **weniger Takes**; die häufigere gilt als richtig geschrieben. Haben beide gleich
  viele Takes, gibt es keinen Hinweis (zusammenführen kann man dann von Hand, 4.36).
- Passt eine Figur zu mehreren, nennt der Hinweis nur eine: die mit der kleinsten Distanz, dann die mit den meisten
  Takes, dann die zuerst im Skript.
- **Ignoriert** ist ein Paar, wenn eine der beiden Figuren die andere unter „Kein Tippfehler von“ nennt (unten, 6.12);
  dann gibt es dafür keinen Hinweis, und ein anderer passender Name kann an seine Stelle treten.

**Hinweis in der Liste:** Unter „84 Takes · 1–312“ steht eine weitere Zeile in der gedämpften Farbe der Palette (4.10):

> Ähnlichkeit zu **EDWARD** gefunden. Zusammenführen? [Symbol Zusammenführen] [Symbol Ignorieren]

(englisch: „Similar to **EDWARD**. Merge?“). Der Hinweis folgt dem Text wie die Liste: Er wird nach jedem Parsen neu
berechnet. Der Filter (4.27) sieht ihn nicht.

- **Name im Hinweis:** Ein Klick wählt diese Figur in der Liste aus und springt zu ihrem ersten Take, wie ein Klick auf
  ihren Eintrag (4.26).
- **Zusammenführen** (Symbol: zwei Pfeile, die zu einem zusammenlaufen; Tooltip „In EDWARD zusammenführen“): führt die
  Figur sofort in die genannte zusammen, nach den Regeln von 4.36, ohne Dialog. Alles zusammen ist ein Schritt zum
  Rückgängigmachen, auch für die Angaben der Figuren (4.36). Danach ist die genannte Figur ausgewählt.
- **Ignorieren** (Symbol: ×; Tooltip „Kein Tippfehler – nicht mehr fragen“): trägt die genannte Figur bei dieser unter
  „Kein Tippfehler von“ ein (6.12). Der Hinweis verschwindet; das Skript gilt als geändert. Wie alle Angaben der
  Figuren macht Strg+Z es nicht rückgängig (4.35); dafür gibt es das Feld unten.
- Beide Symbole erreicht man mit Tab und löst sie mit Enter oder Leertaste aus. Sie sind gezeichnet wie die übrigen
  Symbole (`DockIcons`), in der Farbe des Textes.

**Feld „Kein Tippfehler von“:** Die aufgeklappte Figur (4.35) bekommt unter „Hintergrund“ ein einzeiliges Feld mit den
ignorierten Namen, durch Komma getrennt. Es erscheint nur, wenn etwas eingetragen ist. Wer einen Namen dort löscht,
bekommt den Hinweis wieder. Übernommen wird wie bei den anderen Feldern beim Verlassen oder mit Enter.

**Umbenennen und Zusammenführen** (4.35, 4.36) ändern die Namen auch in diesen Listen: Heißt MARIA jetzt MARIEKE,
steht bei MARIE „Kein Tippfehler von: MARIEKE“. Beim Zusammenführen werden die Listen vereinigt; ein Name, der danach
die Figur selbst meint, fällt heraus.

Umsetzung (Schritt 31): `CharacterTypos` rechnet aus dem `ScriptOutline` und den Angaben der Figuren die Hinweise
(Distanz mit `DamerauLevenshteinDistance` aus Apache Commons Text); `CharactersView` zeigt sie und führt die
Aktionen aus, das Zusammenführen über denselben Weg wie 4.36. `ScriptDocument.renameCharacters` merkt sich die
Angaben vor und nach der Änderung zusammen mit dem Schritt im Text; wird dieser Schritt rückgängig gemacht oder
wiederholt, setzt es die passenden Angaben ein (gilt damit für 4.35, 4.36 und 4.44). Neue Abhängigkeit nur in editorUI:
`org.apache.commons:commons-text:1.15.0`, in `module-info` `requires org.apache.commons.text;`.

### 4.45 Zeilenumbrüche und Ansicht über Tastenkürzel

**Zeilenumbrüche:** Was Enter und Umschalt+Enter tun (4.38), sind zwei Aktionen in Einstellungen > Tastenkürzel,
Gruppe Editor:

| Aktion | Standard | tut |
|---|---|---|
| **Neues Element** | Enter | zwei Zeilenumbrüche, bzw. einer, wo das nächste Element direkt darunter gehört (4.38) |
| **Neue Zeile** | Umschalt+Enter | genau einen Zeilenumbruch |

- Beim Aufnehmen nehmen diese beiden Aktionen auch **Enter und Umschalt+Enter allein**, außerdem jede Kombination
  mit Strg, Alt oder Meta wie die übrigen Aktionen. Andere Aktionen bekommen Enter weiterhin nur mit Strg, Alt oder
  Meta (sonst löste die Aktion beim Tippen aus).
- Man kann die beiden **tauschen** (Enter für „Neue Zeile“, Umschalt+Enter für „Neues Element“); ist eine Taste schon
  vergeben, fragt der Reiter wie immer, ob sie umgehängt werden soll.
- **Ohne Kürzel:** Hat „Neues Element“ keines, macht Enter einen gewöhnlichen Zeilenumbruch, wie jeder Texteditor;
  so lässt sich der doppelte Umbruch abschalten. Ebenso Umschalt+Enter ohne „Neue Zeile“.
- Das Autocomplete (4.9) behält Enter: Ist seine Liste offen, übernimmt Enter den Namen, welche Aktion auch immer
  auf Enter liegt.

**Ansicht:** Die Einträge des Menüs **Ansicht** bekommen Kürzel, in einer neuen Gruppe „Ansicht“, alle ohne Standard:
Toolbar, Suchleiste, Vorschau, Skript-Details (je ein- und ausblenden, wie der Haken im Menü) und Anordnung
zurücksetzen. Das Menü zeigt das Kürzel.

**Bleiben fest** (nicht einstellbar): Strg+Z, Y, Umschalt+Z, X, C, V, A (4.13); Strg mit +, − und 0 des Ziffernblocks
als zweiter Weg zum Zoomen (4.21); die Tasten in Feldern, Listen und kleinen Dialogen (Suchleiste, Suchen/Ersetzen,
Filter, Autocomplete-Liste, Felder der Figuren: Enter, Umschalt+Enter, Esc, Pfeile, Tab), wie man sie dort überall
erwartet; Strg+Klick und Strg+Mausrad.

Umsetzung (Schritt 32): `EditorAction.NEW_ELEMENT` und `NEW_LINE` gehören zu `IN_EDITOR`; `ScriptEditor.lineKeys`
fragt nach ihren Kürzeln statt fest nach Enter. `Shortcuts.recorded` nimmt für sie Enter ohne Strg, Alt oder Meta.
Die Gruppe `VIEW` mit `TOOLBAR`, `SEARCH`, `PREVIEW`, `DETAILS`, `RESET_LAYOUT`; ihre Namen sind die des Menüs
(`menu.view.*`), `EditorWindow` gibt den Menüeinträgen die Kürzel.

### 4.46 Hinweis auf eine neue Version

Der Editor schaut nach, ob es eine neuere Version gibt, und sagt es. **Laden und installieren tut der Nutzer
selbst**, über den Browser, wie bei der ersten Installation; der Editor ersetzt nichts an sich selbst.

**Nachschauen:**

- Beim Start, im Hintergrund, und danach höchstens **einmal am Tag** (der Zeitpunkt der letzten Abfrage steht in den
  Einstellungen). Der Start wartet nicht darauf.
- Gefragt wird das öffentliche Repository: `https://nx.felixb.at/repository/fountainizer/`, die Datei
  `at/felixb/fountainizer-editor/maven-metadata.xml`. Darin steht die neueste Version (`release`).
- **Neuer** ist eine Version mit höherer Nummer (1.0.1 nach 1.0.0, 1.10.0 nach 1.9.0).
- **Entwicklungsversionen** (Einstellung, unten): Dann zählt auch der neueste Snapshot. Er ist neuer, wenn er nach
  dem Bau der laufenden Version veröffentlicht wurde (der Zeitstempel im Snapshot gegen die Bauzeit, die der Editor
  kennt).
- Klappt die Abfrage nicht (offline, Server nicht da, Zeitüberschreitung nach 10 Sekunden), passiert nichts; beim
  nächsten Mal wird wieder gefragt. Keine Fehlermeldung.
- **Nicht nachgeschaut** wird, wenn der Editor nicht aus einem Download läuft (`gradle run`, `runFountainizer`
  beim Entwickeln von Plugins).

**Hinweis:** Gibt es eine neuere Version, fragt ein **Dialog**, über dem ersten Fenster, sobald die Antwort da ist
(der Editor ist dann schon offen und benutzbar):

> **Fountainizer 1.0.1 ist da.**
> Du hast 1.0.0. Lade die neue Version herunter und installiere sie wie beim ersten Mal; deine Skripte,
> Einstellungen und Plugins bleiben.
>
> **Herunterladen** · Später · Diese Version überspringen

- **Herunterladen** öffnet im Browser den Download des Pakets, das zu diesem Editor passt (unten); der Browser lädt
  es. Der Dialog schließt sich.
- **Später** (auch Esc und das Schließen des Dialogs) fragt beim nächsten Start wieder.
- **Diese Version überspringen** fragt erst wieder, wenn es eine noch neuere gibt.
- Der Dialog kommt höchstens einmal je Start. Findet die tägliche Abfrage bei langer Laufzeit eine neue Version,
  kommt er, wenn er bei diesem Start noch nicht da war.
- Bei einer Entwicklungsversion heißt es „Eine neue Entwicklungsversion ist da (1.0.1-SNAPSHOT vom 13. 12. 2026).“

**Das passende Paket:** Jeder Starter sagt dem Editor, wie er installiert ist; „Herunterladen“ öffnet den Link, der
im Repository nach der neuesten Datei dieser Art sucht (wie auf der Website):

| installiert als | Download |
|---|---|
| Windows, Installer | Installer (`windows-x64-setup.exe`) |
| Windows, portabel | portable ZIP (`windows-x64-portable.zip`) |
| Linux, AppImage | AppImage (`linux-x86_64.AppImage`) |
| macOS, App | App für den Prozessor des Macs: bei einem Release das Disk-Image (`mac-arm64.dmg` oder `mac-x64.dmg`), bei einem Snapshot die ZIP (`mac-arm64.zip` oder `mac-x64.zip`) |
| ohne Java (Minimal-ZIP) | Minimal-ZIP für das System (`…-minimal.zip`) |

Bei einer Entwicklungsversion ist es derselbe Link mit `prerelease=true`. Ist die Art nicht bekannt, öffnet sich die
Download-Seite der Website, in der Sprache des Editors (deutsch: `…/fountainizer/de/`, sonst die englische).

**Einstellungen** (Reiter Allgemein, Gruppe „Updates“):

- **Nach neuen Versionen suchen** – an (Standard) oder aus. Darunter ein Satz, was dabei geschieht: „Fragt einmal am
  Tag nx.felixb.at nach der neuesten Version. Dabei wird nichts über dich oder deine Skripte übertragen.“
- **Auch Entwicklungsversionen anbieten** – aus (Standard).
- **Jetzt suchen** – fragt sofort, auch wenn heute schon gefragt wurde, und sagt das Ergebnis neben dem Knopf:
  „Du hast die neueste Version (1.0.0).“, „1.0.1 ist da.“ (mit dem Knopf „Herunterladen“) oder „Konnte nicht
  nachschauen.“

**Woher der Editor sich selbst kennt:**

- **Version und Bauzeit** schreibt der Build in die JAR des Editors; der Editor liest sie beim Start. Dieselbe
  Version zeigt der Reiter Allgemein unten an.
- **Wie er installiert ist** geben die Starter beim Start mit, als Systemeigenschaft
  `fountainizer.install` = `setup`, `portable`, `appimage`, `mac` oder `minimal`; fehlt sie, wird nicht
  nachgeschaut. Der Prozessor (für macOS) und das System (für die Minimal-ZIPs) kommen aus `os.arch` und `os.name`.

## 5. Offene Fragen

- Zurzeit keine.

## 6. Nötige Änderungen am Core

Nach `CLAUDE.md` ändern diese Punkte den Core und brauchen vorher eine Freigabe.

### 6.1 Zeilennummern im HTML (`fountainizer-printer-html`) – umgesetzt

Damit die Vorschau dem Cursor folgen kann, muss sie zu einer Editorzeile das passende HTML-Element finden.

Jedes Element einer Skriptzeile und jede Zeile der Titelseite trägt das Attribut `data-line="<getLineNr()>"`;
Leerzeilen (`<br>`) nicht. Die Vorschau sucht damit das Element zur Cursorzeile (oder zur nächsten Zeile davor,
die eines hat) und scrollt dorthin. Die Darstellung des HTML ändert sich dadurch nicht.
Getestet in `HtmlLineNrTest`.

### 6.2 Figurenseite im HTML (`fountainizer-printer-html`) – umgesetzt

Die Vorschau soll immer die Figurenseite zeigen (4.2). Vorher gab `HtmlPrinter` nur Titelseite und Skript aus
und wertete die `Options` nicht aus.

Jetzt gibt `HtmlPrinter` wie das PDF aus:
- die **Titelseite** nur, wenn `printTitlePage()` gesetzt ist,
- danach die **Figurenseite** („Character Index“ mit Name und Takes, wie `CharacterPager` im PDF, Sortierung aus
  den Metadaten), wenn `printCharacterPage()` gesetzt ist und das Skript Figuren hat.

Im Browser stehen beide auf eigenen Seiten ohne Seitennummer; eine lange Figurenliste läuft auf Folgeseiten
weiter, mit wiederholtem Spaltenkopf. Getestet in `HtmlPagesTest`, geprüft mit `samples/bigfish.txt` in Firefox.

Auswirkung: Der HTML-Export von simplegui beachtet jetzt die Häkchen für Titelseite und Figurenseite.

### 6.3 Schrift Courier Prime für den Editor (`fountainizer-printer-pdf`) – umgesetzt

Der Editor zeigt das Skript in Courier Prime, der Schrift der gedruckten Skripte, damit er auf jedem System gleich
aussieht und Fett/Kursiv richtig darstellt. Die Schriftdateien liegen nur einmal im Repository, in
`fountainizer-printer-pdf`, im Ordner `courier-prime`. Sein Name ist kein Package-Name, deshalb sind die Dateien
nicht gekapselt und andere Module dürfen sie lesen, ohne `opens`; editorUI lädt die Schriften beim Start
(`EditorFonts`). *Geändert 2026-12-16:* vorher im Package `at.felixb.fountainizer.printer.pdf.fonts`, das ein
leeres Enum nur brauchte, damit es beim Start aus dem Build-Ordner existiert.

### 6.4 Hervorhebungen im HTML (`fountainizer-printer-html`) – umgesetzt

Der HTML-Printer gab bei jeder Zeile den Rohtext aus, mit den Markup-Zeichen (`**Das Urteil**`, `_**IM WALD**_`).
Jetzt setzt er jede Zeile wie das PDF aus `Line.getRichString()` zusammen: fett als `<strong>`, kursiv als `<em>`,
unterstrichen als `<u>`; Kommentarteile werden nicht ausgegeben. Gilt für alle Zeilentypen und die Titelseite,
also auch für den HTML-Export von simplegui. Getestet in `HtmlEmphasisTest`.

### 6.5 Seitenlayout (`fountainizer-api`, `fountainizer-printer-pdf`, `fountainizer-printer-html`) – umgesetzt

Für 4.14 müssen Papierformat und Abstände von außen kommen; bisher sind sie Konstanten in printer-pdf
(`PdfPrinter`, `LineTypeMarginDecorator`) und eigene, andere Werte im CSS von printer-html.

- **API:** neuer Typ `PageLayout` (Package `types`): Papierformat (`Paper`: Letter, A4, Legal, A5, Größe in pt),
  Seitenränder, und je Element des Skripts Einrückung links und rechts, Abstand davor und danach und Ausrichtung
  (`Alignment`); Werte in pt. Dazu die Vorlagen (`Template`: Fountainizer, Hollywood) als
  `PageLayout.of(template, paper)`.
- **`Options`** bekommt `pageLayout()` und `setPageLayout(...)`. Standard: Fountainizer auf Letter, also genau das
  bisherige PDF. simplegui ändert sich dadurch nicht.
- **printer-pdf:** Seitengröße, Seitenränder und Abstände der Elemente kommen aus `options.pageLayout()`; Titel-
  und Figurenseite richten sich nach Seitengröße und Rändern. `PdfLayout` behält nur die Werte der Schrift
  (Größe, Zeichenbreite); die Abstände liest der Editor aus `PageLayout`.
- **printer-html:** Seitengröße, Ränder und Abstände der Elemente aus `options.pageLayout()`, umgerechnet in px
  (96 dpi); die Seitenaufteilung nimmt die Seitenhöhe daraus. Damit gleicht die Vorschau dem PDF. Auch ohne
  Einstellung ändert sich das HTML leicht: Es übernimmt die Werte des PDFs statt eigener, die bisher etwas
  davon abwichen.

### 6.6 Optionen im Skript (`fountainizer-parser-fountain`, `fountainizer-printer-html`) – umgesetzt

Für 4.17:

- **Parser:** Die Angabe `Fountainizer:` auf der Titelseite ist bekannt und wird nicht gedruckt (wie `Revision:`).
  Bisher erkennt der Parser eine Titelseite nur, wenn ihre erste Zeile eine bekannte Angabe ist; ein Skript mit nur
  `Fountainizer: …` hätte die Zeile sonst als Handlung im Text. Seit die Optionen im Block am Ende stehen (6.11),
  schreibt der Editor die Zeile nicht mehr; der Parser kennt sie weiter, damit ältere Skripte richtig drucken.
- **printer-html:** Die Vorschau soll alle Optionen zeigen, die das PDF kennt. Neu im HTML:
  - Take-Nummern vor dem Figurennamen, wenn `printTakeNumber()` gesetzt ist (wie im PDF),
  - keine Seitenzahlen, wenn `printPageNumber()` nicht gesetzt ist,
  - die hervorgehobene Figur (`customCharacterScript()`, `getCustomCharacter()`) rot wie im PDF.
  Take-Nummern sind in den Standard-Optionen an: Das HTML zeigt sie dann wie das PDF, auch beim HTML-Export von
  simplegui.

### 6.7 Notizen in den MetaData (`fountainizer-api`, `fountainizer-parser-fountain`) – umgesetzt

Für 4.19 muss der Parser die Notizen mit ihrer Position herausgeben. Bisher legt der `CommentParser` für jede Notiz
und jeden Boneyard ein `CommentInfo` an, das nur den Text kennt: weder die Art noch die Stelle. Die Kommentare
liegen intern in `ParserContent` und sind von außen nicht zu erreichen.

- **Art:** `CommentInfo` bekommt die Art, Notiz oder Boneyard. Der `CommentParser` erkennt sie an der Gruppe im
  Muster, die getroffen hat.
- **Position:** Der `CommentParser` bestimmt aus `m.start()` und `m.end()` Zeile und Spalte von Anfang und Ende.
  Die Zeile zählt wie `Line.getLineNr()` (4.3), auch mit den Leerzeilen am Anfang, die `PreProcessing` abschneidet.
  Die Spalte zählt Zeichen wie der Editor, ab 0. Damit setzt der Editor den Cursor direkt dorthin, ohne selbst zu
  suchen.
- **Ablage:** Die Kommentare ziehen von `ParserContent` nach `ParserMetaData` um; Notizen sind Wissen über das
  Skript, wie die Figuren.
- **API:** neues Interface `Note` mit `getText()`, `getLine()`, `getColumn()`, `getEndLine()`, `getEndColumn()`.
  `MetaData` bekommt `default List<? extends Note> getNotes()` (Standard: leer), damit andere Implementierungen
  nicht brechen.
- **Nur Notizen im Text:** `getNotes()` gibt nur Notizen zurück, die im Text nach der Titelseite stehen, in ihrer
  Reihenfolge. Der Boneyard bleibt intern.
- Bekannte Ausnahme, bewusst nicht behandelt: Steht eine Notiz eingerückt in der allerersten Zeile eines Skripts
  ohne Titelseite, ist ihre Spalte um die Einrückung verschoben (`PreProcessing` schneidet sie mit `trim()` ab).
- Druck und Ausgabe ändern sich nicht.

Umsetzung:

- `CommentInfo` ist ein Record mit Art (`Kind.NOTE`, `Kind.BONEYARD`), Text und Position; die Position endet nach
  dem schließenden `]]` bzw. `*/`. Die Nummer im Marker ist der Platz in der Liste der `ParserMetaData`.
- `ParserMetaData.getNotes()` gibt die Notizen ab der ersten Zeile des Körpers zurück (`ParserContent.bodyStartLineNr()`,
  vom `BodyParser` übergeben).
- Getestet in `NoteTest` (Position in einer und über zwei Zeilen, Leerzeilen am Anfang, Boneyard, Titelseite).

### 6.8 Titelseite nach Standard (`fountainizer-parser-fountain`, `fountainizer-printer-pdf`, `fountainizer-printer-html`)

Die gedruckte Titelseite folgt dem üblichen Aufbau einer Drehbuch-Titelseite (wie fountain.io ihn empfiehlt und
Drehbuchprogramme ihn drucken). Gleich im PDF und in der HTML-Vorschau, mit jedem Seitenlayout (4.14): Alles richtet
sich nach dessen Rändern.

- **Titel:** zentriert, die erste Zeile auf einem Drittel der Seitenhöhe; in Großbuchstaben (beim Drucken, im Skript
  bleibt er, wie er ist), fett, so groß wie der Text (Courier Prime 12 pt). Ein Titel über mehrere Zeilen steht
  zeilenweise zentriert.
- **Darunter zentriert:** Credit („written by“, „von“), Autor(en) und Vorlage (Source, „based on …“), jeweils durch
  eine Leerzeile getrennt. Fehlt eine Angabe, rückt die nächste nach.
- **Unten links:** Kontakt, Notizen und Copyright, in der Reihenfolge im Skript, durch je eine Leerzeile getrennt;
  bündig am linken Rand, die letzte Zeile am unteren Rand. Ein langer Block wächst nach oben, nie in den Rand.
- **Unten rechts:** Fassung und Datum (`Draft date`, `Date`), rechtsbündig am rechten Rand, die letzte Zeile am
  unteren Rand.
- Mehrzeilige Angaben (eingerückte Zeilen unter dem Schlüssel) stehen mit einfachem Zeilenabstand; Hervorhebungen
  (fett, kursiv, unterstrichen) bleiben.
- Keine Seitenzahl auf der Titelseite.

Umsetzung (Schritt 22): Der Parser ordnet `Draft date` und `Date` der rechten unteren Ecke zu (`TITLEPAGE_RIGHT`),
statt wie bisher links. Die Zeilen eines Schlüssels haben dieselbe `getLineTypeNumber()` (die Einträge je Stelle
gezählt, 1, 2, …), daran trennen die Printer die Einträge. `TitlePager` (PDF) und `HtmlPrinter` ordnen die Blöcke wie
oben an; `PdfTitlePageWrapper` fiel weg.

### 6.9 Figurenseite neu gesetzt (`fountainizer-printer-pdf`, `fountainizer-printer-html`)

Die Figurenseite wird schlicht gesetzt wie die Titelseite (6.8), im PDF und in der HTML-Vorschau gleich, mit den
Rändern des Seitenlayouts (4.14). Parser und API bleiben, wie sie sind.

- **Überschrift:** zentriert, fett, Großbuchstaben, 12 pt; in der Sprache des Systems („FIGUREN“, „CHARACTERS“).
- **Liste:** jede Figur ein Block. Oben der Name fett am linken Rand, in derselben Zeile rechtsbündig die Takes
  („84 Takes“, „1 Take“). Darunter die Angaben, die in den Optionen des Skripts gewählt (4.17) und bei der Figur
  eingetragen sind (4.35, 6.11), in der Reihenfolge Geschlecht, Eigenschaften, Hintergrund: die Bezeichnung kursiv
  („Geschlecht:“), der Text daneben, über die ganze Breite umbrochen und unter sich eingerückt; Absätze des
  Hintergrunds bleiben. Das Geschlecht steht in der Sprache des Systems („männlich“), eigene Wörter wie getippt.

      EDWARD                                          84 Takes
      Geschlecht:     männlich
      Eigenschaften:  Geschichtenerzähler, charmant

      SANDRA                                          31 Takes

  Standardmäßig sind alle Angaben gewählt; man kann einzelne abwählen. Wird bei irgendeiner Figur eine Angabe
  gedruckt, steht zwischen zwei Figuren eine Leerzeile; sonst (nichts gewählt oder nichts eingetragen) ist die Liste
  kompakt, Zeile an Zeile (Name und Takes). Ein Block wird nicht über zwei Seiten geteilt; nur einer, der länger ist als eine
  Seite, läuft auf der nächsten weiter. (Bis Schritt 29 war die Seite eine Tabelle aus Name und Takes.)
- **Keine Seitenzahlen** auf der Figurenseite; die Zählung beginnt mit dem Skript.
- Sortierung wie bisher aus den Optionen (nach Name oder Takes).

Umsetzung (Schritt 23): `CharacterPager` (PDF) und `HtmlPrinter.createCharacterPage` setzen die Seite; die Sprache
kommt aus `Locale.getDefault()` (Deutsch, sonst Englisch). `AbstractPager.nextPage()` nummeriert nur noch die Seiten
des Skripts.

Umsetzung der Liste (Schritt 29, Core-Änderung, zugestimmt am 2026-12-08): neues Enum `CharacterPageDetail`
(`GENDER`, `TRAITS`, `BACKGROUND`; Bezeichnung und Text je Sprache) in `fountainizer-api`; `Options` bekommt
`characterPageDetails()`/`setCharacterPageDetails(Set)`, Standard alle. Die Auswahl gilt pro Skript (Eintrag
`Options:` im Block am Ende), nicht global.

### 6.10 HTML-Seiten in Java gesetzt (`fountainizer-printer-html`)

Bisher teilte ein Skript in der HTML-Seite (`script.js`) die Elemente im Browser auf Seiten auf: es maß jedes
Element und füllte die Seiten, nach dem Laden und bei jeder Änderung der Fenstergröße neu. In der Vorschau lief das auf
dem Thread, der das Fenster zeichnet: bei einem langen Skript eine Viertelsekunde, in der das ganze Fenster schwarz
wurde (z. B. beim Entmaximieren).

Jetzt setzt `HtmlPrinter` die Seiten selbst; die HTML-Seite enthält fertige Seiten und kein Skript mehr:

- **Zeilenumbruch in Java:** Text 12 pt in Festbreitenschrift, jedes Zeichen 0,6 em breit, jede Zeile 1,3 em hoch.
  Umbrochen wird zwischen Wörtern, ein zu langes Wort wird geteilt; die Zeilen werden mit `<br>` getrennt, der
  Browser bricht nicht noch einmal um (`white-space: pre`). Überschriften und Übergänge werden in Großbuchstaben
  umbrochen.
- **Seiten füllen wie bisher:** ein Dialog (Figur mit Dialog, Regieanweisung und gesungenen Lyrics) bleibt zusammen,
  jedes andere Element ist ein Block für sich; passt ein Block nicht mehr, beginnt er die nächste Seite. Ränder
  benachbarter Elemente fallen zusammen wie in CSS. Ein Seitenumbruch (===) beendet seine Seite.
- **Leerzeilen** sind ein leeres Element von einer Zeile Höhe (statt `<br>`).
- **Figurenseiten:** Zeilen, die nicht mehr passen, gehen auf die nächste Seite, unter den wiederholten Kopf.
- **Seitenzahlen** stehen wie im PDF zentriert im unteren Rand (vorher ohne Stil unter dem Text).

Umsetzung: `HtmlPages` (Umbruch, Seiten), `HtmlPrinter.createPages`; `script.js` entfällt. Die Vorschau des Editors
braucht ihren eigenen Handler für die Fenstergröße nicht mehr (`preview.js`).

### 6.11 Der Block am Ende: Optionen, Plugins und Angaben zu Figuren (`fountainizer-api`, `fountainizer-parser-fountain`)

Alles, was nur Fountainizer braucht, steht im Skript in einem **Boneyard-Block** am Ende: die Optionen des Drucks
(4.17), die Plugins, deren Syntax das Skript verwendet (Plugin-Spezifikation 9.6), und die Angaben aus 4.35. Fountain
druckt Boneyard nicht und andere Programme lassen ihn stehen; der Block bleibt also gültiges Fountain und reist mit
der Datei.

```
/* Fountainizer
Options: no character page, characters by takes
Plugins: at.example.sounds

Characters:

EDWARD
Gender: male
Traits: storyteller, charming
Background:
   Grew up in Ashton. Has told the same stories
   since Will was born.

SANDRA
Gender: female
*/
```

- Der Block ist **englisch**, unabhängig von der Sprache des Editors, und folgt den Ausdrücken von Fountain: die
  Figuren heißen dort *Characters*, und die Angaben stehen als `Key: Wert` wie auf der Titelseite.
- Die erste Zeile `/* Fountainizer` kennzeichnet den Block; andere Boneyards bleiben unberührt. Zuerst kommen die
  Einträge (`Options:`, `Plugins:`), dann nach einer Leerzeile `Characters:` und die Figuren. Einträge, die der
  Editor nicht kennt, bleiben erhalten, wenn er den Block neu schreibt. Ältere Skripte haben einen Block, der mit
  `/* Fountainizer: Characters` beginnt und nur Figuren enthält; er wird weiter gelesen und beim Speichern in der
  neuen Form geschrieben. Es gibt
  höchstens einen, und er steht **ganz am Ende der Datei**, nach dem Skript (nicht auf der Titelseite; nur die
  Schreibweise der Angaben ist die der Titelseite). Nach ihm kommt nichts mehr außer Leerzeilen. Ein Block
  anderswo im Skript gilt als gewöhnlicher Boneyard.
- Je Figur ihr Name (wie über den Dialogen, ohne Zusatz), darunter `Gender:`, `Traits:`, `Background:`. Ein
  mehrzeiliger Wert beginnt wie auf der Titelseite in der Zeile danach, jede seiner Zeilen um drei Leerzeichen
  eingerückt. Zwischen den Figuren eine Leerzeile. Unbekannte Zeilen bleiben erhalten, wenn der Editor den Block neu
  schreibt.
- Das Geschlecht steht englisch im Block (`male`, `female`, `diverse`, `unknown`) und wird im Editor in seiner
  Sprache gezeigt (männlich, weiblich, divers, unbekannt); selbst Getipptes steht, wie es getippt wurde.
- Einträge zu Figuren, die im Skript nicht mehr sprechen, bleiben im Block (nichts geht verloren), werden aber nicht
  angezeigt.
- `*/` am Zeilenanfang im Hintergrund würde den Block beenden: der Editor schreibt es als `* /`.

**Lesen und Schreiben** des Blocks steht an einer Stelle in der API, `CharacterDetails` (die Angaben einer Figur)
und `FountainizerBlock` (Block aus dem Text lösen, Einträge und Figuren lesen, schreiben; früher
`CharacterDetailsBlock`), damit Parser und Editor dasselbe Format
verwenden.

**Parser und API:** Der Parser liest den Block und gibt die Angaben mit den Figuren heraus:
`CharacterInfo` bekommt `getGenderText()`, `getTraits()` und `getBackground()` (leer, wenn nichts angegeben ist;
als `default`-Methoden, damit andere Umsetzungen weiter gehen). `getGender()` liefert aus dem Text die bekannten
Werte (`male`, `female`, sonst unbekannt). Gedruckt wird davon vorerst nichts; die Figurenseite kann es
später als Spalten zeigen (6.9).

**Freigabe:** Änderung im Core (öffentliche Schnittstelle `CharacterInfo`, neue Klassen in der API, Verhalten des
Parsers), zugestimmt am 2026-12-08.

### 6.12 Ignorierte Tippfehler im Block der Figuren (`fountainizer-api`)

Der Block der Figuren (6.11) bekommt einen weiteren Schlüssel für die ignorierten Hinweise auf Tippfehler (4.44):

```
MARIE
Gender: female
Not a typo of: MARIA, MARIO
```

- `Not a typo of:` steht nach `Background`, die Namen durch Komma und Leerzeichen getrennt, in einer Zeile, wie sie
  über den Dialogen stehen (ohne `@` und Zusatz). Ohne Eintrag fehlt die Zeile.
- Eine Figur, die nur diese Angabe hat, steht trotzdem im Block; ist die Liste leer und sonst nichts angegeben,
  fällt die Figur heraus (wie in 4.35).
- Ältere Blöcke ohne den Schlüssel bleiben gültig. Ältere Versionen von Fountainizer behalten die Zeile als
  unbekannte Zeile (6.11).

**API:** `CharacterDetails` bekommt die Komponente `notTypoOf` (`List<String>`, nie `null`, unveränderlich), dazu
`withNotTypoOf(List<String>)`. `isEmpty()` berücksichtigt sie, `mergedWith` vereinigt die Listen (ohne Doppelte und
ohne den eigenen Namen). `FountainizerBlock` liest und schreibt den Schlüssel. Da `CharacterDetails` ein Record
ist, ändert sich sein Konstruktor; die Aufrufer im Projekt werden angepasst.

**Parser und Druck:** unverändert. Der Parser reicht die Angabe nicht weiter; `CharacterInfo` bleibt, wie es ist.

**Freigabe:** Änderung im Core (öffentlicher Record `CharacterDetails`, Format des Blocks), zugestimmt am 2026-12-09.
