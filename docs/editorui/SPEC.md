# editorUI – Spezifikation

Status: Entwurf, wird gemeinsam verfeinert.
Branch: `feature/editorUI`

## 1. Ziel

editorUI ist ein Desktop-Editor für Fountain-Skripte (Drehbuch und Hörspiel). Man schreibt das Skript direkt
im Programm und sieht beim Schreiben, wie Fountainizer den Text versteht und wie das Ergebnis aussieht.

## 2. Abgrenzung

- editorUI ist eine **eigenständige Anwendung** in einem neuen Modul (Vorschlag: `fountainizer-gui-editorui`).
- Sie steht vorerst **neben** `fountainizer-gui-simplegui`. Ab einem noch festzulegenden Punkt **ersetzt** sie
  simplegui. Bis dahin werden beide gepflegt.
- editorUI nutzt Parser und Printer nur über ihre öffentliche API (`fountainizer-api`, die Factories).
  Nötige Änderungen am Core (API, Parser, Printer) werden einzeln beschrieben und abgestimmt, siehe Abschnitt 6.
- simplegui wird ersetzt, **sobald editorUI gut genug ist**. Das entscheidet Felix.
- Der Editor ist **kein WYSIWYG-Editor**. Der Text bleibt reiner Fountain-Text, alle Markup-Zeichen
  (`@`, `>`, `~`, `*`, `_`, `/* */` …) bleiben sichtbar.

## 3. Plattform

- JavaFX-Desktop-Anwendung, Java 21, JPMS-Modul wie die übrigen Module.
- Editor-Komponente: **RichTextFX** (`CodeArea`).
- Vorschau: **JavaFX `WebView`** (Modul `javafx.web`).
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
- **Farbschema:** vorerst nur **hell**.

### 4.2 Live-Vorschau

Neben dem Editor zeigt eine Vorschau das formatierte Skript als **HTML** (erzeugt mit `fountainizer-printer-html`).
Sie aktualisiert sich bei jeder Änderung, zusammen mit dem Highlighting.

- Die Vorschau zeigt **immer Titelseite und Figurenseite**, unabhängig von den Export-Optionen. Das ist der
  angestrebte Normalzustand eines Skripts, so wie es exportiert werden sollte. (Die Figurenseite gibt es im
  HTML noch nicht, siehe 6.2.)

- Die Vorschau **folgt dem Cursor**: Die Zeile, in der der Cursor steht, wird in der Vorschau sichtbar
  gescrollt (und markiert).
- Eine PDF-Vorschau gibt es vorerst nicht. PDF entsteht über den Export (4.4).

### 4.3 Zeilenzuordnung

`Line.getLineNr()` ist die Zeile im Originaltext, gezählt ab 0. Die im Editor angezeigte Zeilennummer ist
`getLineNr() + 1`. (Der Absatzindex in RichTextFX zählt wie `getLineNr()` ab 0.)

Diese Zuordnung wird von Highlighting (4.1) und Cursor-Synchronisation (4.2) gemeinsam genutzt.

### 4.4 Export

Ein **Export-Dialog** erzeugt PDF und/oder HTML. Dort sind alle Optionen wählbar, die simplegui heute anbietet
(Take-Nummern, Seitennummern, Titelseite, Figurenseite, Sortierung der Figuren, hervorgehobene Figur).

### 4.5 Datei-Handling

- Neu, Öffnen, Speichern, Speichern unter.
- Liste der zuletzt geöffneten Dateien.
- **Keine Warnung** bei ungespeicherten Änderungen, weder beim Schließen eines Tabs noch eines Fensters oder
  der Anwendung. Grund: In editorUI kann nichts verloren gehen (siehe 4.7).

### 4.6 Tabs und Fenster

- Mehrere Fountain-Dateien können **gleichzeitig in Tabs** geöffnet sein. Jeder Tab hat seinen eigenen Editor
  und seine eigene Vorschau.
- Tabs lassen sich **abdocken** und in ein **eigenes Fenster** ziehen (und wieder zurück in ein anderes Fenster).
- Schließen eines Fensters schließt seine Tabs ohne Rückfrage.

### 4.7 Backups

In editorUI kann nichts verloren gehen.

- **Alle 5 Sekunden** wird von jeder geöffneten Datei mit Änderungen der aktuelle Stand gesichert.
- Gesichert wird standardmäßig **nur ins Backup**, die eigentliche Datei bleibt unberührt: Ob sie überschrieben
  wird, entscheidet der Nutzer, indem er speichert. In den Einstellungen kann man zusätzlich **Autosave**
  einschalten, dann wird im selben Takt auch die Datei gespeichert.
- Zusätzlich werden **Backup-Stände** aufbewahrt. In den Einstellungen wählbar:
  - **wie oft** ein neuer Stand aufbewahrt wird, z. B. alle 1000 Edits (oder ein ähnliches Maß),
  - **wie lange** Stände aufbewahrt werden. Ältere werden gelöscht.
- **Ort:** standardmäßig im Benutzerverzeichnis (Vorschlag: `~/.fountainizer/backups/`), in den Einstellungen
  änderbar.
- **Versionsliste:** Im Editor gibt es pro Datei eine Liste der aufbewahrten Stände. Daraus lässt sich ein Stand
  ansehen und wiederherstellen.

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

## 5. Offene Fragen

Derzeit keine.

## 6. Nötige Änderungen am Core

Nach `CLAUDE.md` ändern diese Punkte den Core und brauchen vorher eine Freigabe.

### 6.1 Zeilennummern im HTML (`fountainizer-printer-html`) – nicht freigegeben

Damit die Vorschau dem Cursor folgen kann, muss sie zu einer Editorzeile das passende HTML-Element finden.
Heute tragen die Elemente, die `HtmlPrinter` erzeugt, nur CSS-Klassen (`.action`, `.character` …), aber
keine Zeilennummer.

Vorschlag: Jedes Element einer Skriptzeile bekommt ein Attribut `data-line="<getLineNr()>"`. Die Vorschau
sucht damit das Element zur Cursorzeile (oder zur nächsten Zeile davor, die eines hat) und scrollt dorthin.
Die Darstellung des HTML ändert sich dadurch nicht.

**Freigegeben und umgesetzt:** Skriptzeilen und Titelseitenzeilen tragen `data-line`; Leerzeilen (`<br>`)
nicht. Getestet in `HtmlLineNrTest`.

### 6.2 Figurenseite im HTML (`fountainizer-printer-html`) – freigegeben

Die Vorschau soll immer die Figurenseite zeigen (4.2). `HtmlPrinter` gibt bisher nur Titelseite und Skript aus;
eine Figurenseite wie im PDF (`CharacterPager`: Name, Takes, erster/letzter Take) gibt es im HTML nicht.
Außerdem wertet `HtmlPrinter` die `Options` nicht aus.

Vorschlag: `HtmlPrinter` gibt nach der Titelseite eine Figurenseite aus, wenn `printCharacterPage()` gesetzt
ist, mit denselben Angaben und derselben Sortierung wie das PDF. Titelseite entsprechend nur, wenn
`printTitlePage()` gesetzt ist. Die Vorschau setzt beide Optionen immer.
Achtung: Das ändert die HTML-Ausgabe auch für bestehende Nutzer (simplegui-Export), weil `printTitlePage()`
dort heute keine Wirkung hat.

**Umgesetzt:** Titelseite nur mit `printTitlePage()`, danach die Figurenseite („Character Index“, Name und Takes,
Sortierung aus den Metadaten) mit `printCharacterPage()`, wenn das Skript Figuren hat. Im Browser stehen beide
auf eigenen Seiten ohne Seitennummer; eine lange Figurenliste läuft auf Folgeseiten weiter, mit wiederholtem
Spaltenkopf. Getestet in `HtmlPagesTest`, geprüft mit `samples/bigfish.txt` in Firefox.
