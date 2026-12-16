# Fountainizer 1.1.0 – Spezifikation

Was in die Version 1.1.0 kommt: zwei Fehler im Druck, sechs Erweiterungen und zwei Teile von Fountain, die
heute fehlen (9, 10). Jeder Abschnitt beschreibt das Verhalten und die Grenzfälle.

**Kern-Code:** Mehrere Punkte ändern den Druck (`fountainizer-printer-pdf`, `fountainizer-printer-html`) und die
`Options` in `fountainizer-api`. Diese Änderungen sind in jedem Abschnitt unter **Kern** aufgeführt; mit der Freigabe
dieser Spec sind genau sie freigegeben, nicht mehr.

**Wie heute:** Eine Option des Drucks gilt für PDF, HTML und die Vorschau gleichermaßen. Was im Export-Dialog
gewählt wird, merkt sich der Editor für den nächsten Export (`export.*` in `settings.properties`); was zum Skript
gehört, steht in seinen Eigenschaften und im Block am Ende der Datei (4.17, 6.11 der Editor-Spec).

---

## 1. Fehler: Lyrics kursiv in Export und Vorschau

**Heute:** Der Editor zeigt Lyrics (`~Text`) kursiv. PDF, HTML und die Vorschau setzen sie in normaler Schrift;
das HTML hat für `p.lyrics` keine Kursivschrift, das PDF setzt sie mit der normalen Schrift.

**Neu:** Lyrics werden überall kursiv gesetzt, als ganze Zeile:

- **PDF:** mit `CourierPrimeItalic`, die schon für die Figurenseite geladen ist. Fett in einer Lyrics-Zeile
  (`**…**`) wird fett kursiv, mit `CourierPrimeBoldItalic`, die schon mitgeliefert wird. Unterstrichen bleibt
  möglich.
- **HTML und Vorschau:** `p.lyrics { font-style: italic; }`.
- Steht in einer Lyrics-Zeile `*kursiv*`, bleibt sie kursiv (kursiv in kursiv wird nicht aufrecht).

**Kern:** `fountainizer-printer-pdf` (Schrift für `LineType.LYRICS`), `fountainizer-printer-html` (CSS).

**Test:** Ein Skript mit Lyrics allein und im Dialog; im PDF ist die Schrift der Zeile kursiv, im HTML trägt sie
den Stil.

## 2. Fehler: Dual Dialogue im HTML

**Heute:** Das PDF setzt Dual Dialogue (`^` hinter der zweiten Figur) in zwei Spalten nebeneinander. Das HTML und
damit die Vorschau kennen Dual Dialogue nicht: Beide Dialoge stehen untereinander, der zweite mit dem `^` im Namen
oder ohne Kennzeichen.

**Neu:** Das HTML setzt die beiden Dialoge wie das PDF nebeneinander:

- Die beiden Blöcke (Figur, Dialog, Regieanweisungen, gesungene Lyrics) kommen in ein
  `<div class="dual">` mit zwei Spalten (`<div class="dual-left">`, `<div class="dual-right">`), je halb so breit
  wie der Satzspiegel, mit den Einzügen des PDF.
- Das `^` erscheint nicht im Namen.
- Der Seitenumbruch im HTML hält ein Dual-Paar zusammen, wie einen einzelnen Dialog.
- Take-Nummern und die hervorgehobene Figur funktionieren in beiden Spalten.
- Die Vorschau folgt dem Cursor auch in die rechte Spalte (`data-line` bleibt an jedem Element).

**Kern:** `fountainizer-printer-html` (`HtmlPrinter`, `HtmlPages`, CSS).

**Test:** Ein Skript mit Dual Dialogue; im HTML stehen beide Blöcke in einem `div.dual`, links und rechts, ohne `^`.

---

## 3. Export-Optionen

Die Einstellungen, was der Druck enthält und wie er aussieht, stehen an **einer** Stelle: im Dialog
**„Export-Einstellungen“**, gegliedert in Abschnitte mit Überschrift: **Seiten** (Titelseite, Figurenseite mit
Sortierung und Angaben), **Nummern** (3.3), **Darstellung** (Figurennamen 3.2, Leerzeilen 3.1) und **Figuren**
(„Figuren markieren“, 4).

Geöffnet wird er über den Knopf **„Export-Einstellungen…“** an drei Orten: im Export-Dialog, in den
Skript-Eigenschaften und im Dialog „Neues Skript“. Neben dem Knopf steht kurz, was gewählt ist, z. B.
„Titelseite · Figurenseite · Nummern: Seiten, Takes“. Die Felder selbst gibt es nur noch im Dialog, nicht mehr
doppelt in Export und Eigenschaften.

Die Einstellungen gehören zum Skript (Block am Ende); Vorschau und Export richten sich danach. Im Export-Dialog gelten
sie mit „Exportieren“, in den Eigenschaften mit „Übernehmen“.

### 3.1 Leerzeilen bereinigen

- Neues Kästchen in den Export-Einstellungen: **„Mehrfache Leerzeilen zusammenfassen“**, Standard aus.
- Wirkung: Wo im Skript mehr als eine Leerzeile hintereinander steht, kommt im Export nur eine an. Leerzeilen mit
  Leerzeichen oder Tabs zählen als leer.
- **Ausnahmen**, damit Fountain gleich bleibt:
  - Ein Dialog mit einer absichtlichen Leerzeile (eine Zeile mit genau zwei Leerzeichen) bleibt unberührt.
  - Die Titelseite bleibt unberührt.
  - Leerzeilen in einem Kommentar (`[[ … ]]`) oder Boneyard (`/* … */`) bleiben, wie sie sind.
- Umgesetzt im Editor: Der Text wird vor dem Export bereinigt, dann an den Parser gegeben. Die Datei und der Text im
  Editor ändern sich nicht. **Kein Kern.**
- Gilt für alle Formate, auch die von Plugins.

### 3.2 Figurennamen hervorgehoben

- In den Export-Einstellungen drei Kästchen in einer Zeile: **„Figurennamen: fett · kursiv · unterstrichen“**, einzeln oder
  zusammen, Standard alle aus.
- Gilt für die Figurenzeile über dem Dialog (mit Erweiterung wie `(V.O.)`), nicht für die Namen in der Handlung und
  nicht für die Figurenseite.
- **Kern:** `Options` bekommt `characterStyle` (eine Menge aus `BOLD`, `ITALIC`, `UNDERLINE`), PDF und HTML setzen
  die Figurenzeile damit.

### 3.3 Nummerierung

Abschnitt **„Nummern“** in den Export-Einstellungen, mit einem Kästchen je Art, vier in einer Reihe:

| Art | Was | Wo | heute |
|---|---|---|---|
| **Seiten** | Seitenzahl | wie heute unten in der Mitte, oder in Kopf- oder Fußzeile (6) | ja |
| **Szenen** | Szenennummer | links und rechts neben der Szenenüberschrift, wie im Drehbuch üblich | neu |
| **Takes** | Take-Nummer | links neben der Figur, wie heute | ja |
| **Handlung** | Nummer je Absatz der Handlung | links am Rand | neu |
| **Übergänge** | Nummer je Übergang (`CUT TO:`) | links am Rand | neu |
| **Zentriert** | Nummer je zentrierter Zeile (`>Text<`) | links am Rand | neu |
| **Lyrics** | Nummer je Lied außerhalb eines Dialogs | links am Rand | neu |

- **Szenen:** gezählt 1, 2, 3 … in der Reihenfolge des Skripts; eigene Nummern nach Fountain (`#12A#`) gehen vor,
  siehe 10.
- **Alle Arten von Zeilen außer dem Dialog:** Was zu einer Figur gehört (Dialog, Regieanweisung, gesungene Lyrics),
  ist Teil ihres Takes und wird nicht eigens gezählt. Titelseite, Notizen, Abschnitte und Synopsen werden nicht
  gedruckt und daher nicht gezählt.
- **Jede Art zählt für sich,** ab 1: die dritte Handlung hat die 3, egal wie viele Szenen davor stehen.
- **Ein Absatz zählt einmal,** egal wie viele Zeilen er hat; die Nummer steht neben seiner ersten Zeile.
- Mehrere Zeilen hintereinander (eine Handlung über zwei Absätze ohne Leerzeile) sind ein Absatz.
- Erste Seite mit Nummer: Wie heute zählen nur die Seiten des Skripts, nicht Titelseite und Figurenseite.
- **Kern:** `Options` bekommt die Menge der nummerierten Arten (`numbered`, aus `LineType`); `printTakeNumbers` und
  `printPageNumbers` bleiben für Plugins und ältere Aufrufer erhalten. PDF und HTML setzen die Nummern.
- **Platz der Nummern:** In **Einstellungen → Seite** hat jedes Element, das nummeriert werden kann (Szenenüberschrift,
  Handlung, Figur für den Take, Übergang, Zentriert, Lyrics), zwei weitere Spalten: **„Nummer“** (links, rechts,
  beide) und **„Abstand“** (mm zwischen einer Nummer links und dem Textbereich; rechts steht sie spiegelbildlich, so
  weit von der rechten Papierkante wie links von der linken, damit sie auch bei schmalem rechtem Rand nicht an die
  Kante rückt). Standard: Szenen beide, sonst links, 8,5 mm (24 pt);
  die Take-Nummer rückt damit von 10 pt auf denselben Abstand wie die anderen. Die Vorlagen bringen diese Werte mit;
  wer sie ändert, hat eigene Werte. Gespeichert als `page.<element>.number` und `page.<element>.numberGap`.
  **Kern:** `PageLayout` bekommt `numberPlaces` (`NumberPlace(side, gap)`, `NumberSide` LEFT/RIGHT/BOTH); PDF und
  HTML setzen alle Nummern danach.

## 4. Figuren markieren

Heute: Eine Figur lässt sich hervorheben; ihr Name steht dann rot im Druck.

**Neu: Der Name wird hinterlegt statt gefärbt.** Wie mit einem Textmarker: Der Name in der Figurenzeile bekommt
einen farbigen Hintergrund, die Schrift bleibt schwarz. Das ist gedruckt besser lesbar, auch in Schwarz-Weiß, und
ersetzt die rote Schrift von heute, auch für eine einzelne Figur.

Abschnitt **„Figuren markieren (nur beim Export)“** in den Export-Einstellungen (3), direkt im Dialog. Die
Vorschau zeigt keine Markierung: Bei „Ein Skript je Figur“ wäre sie ohnehin nicht die einer Datei; markiert wird
nur beim Export.

- Eine Liste aller Figuren des Skripts mit je einem **Kästchen** und einem **Farbfeld**. Das Kästchen wählt die
  Figur, das Farbfeld ihre Farbe.
- **Farben:** helle Farben wie bei Textmarkern, die schwarze Schrift gut lesbar lassen: Gelb für die erste gewählte
  Figur, dann der Reihe nach Grün, Blau, Rosa, Orange, Violett … Jede ist änderbar, mit dem Farbwähler von JavaFX.
  Der Editor merkt sich die Farbe einer Figur je Skript.
- **Darunter die Art, als Auswahl, die sich ausschließt:**
  - **a) Alle in einem Skript:** Eine Datei; jede gewählte Figur in ihrer Farbe.
  - **b) Ein Skript je Figur:** Eine Datei für jede gewählte Figur; in jeder ist nur diese Figur markiert, in ihrer
    Farbe. Gut, um jedem Sprecher sein eigenes Skript zu geben.
- Schaltflächen „Alle“ und „Keine“ über der Liste; ein Suchfeld, wenn das Skript mehr als 15 Figuren hat.

**Was markiert wird:** der Name in der Figurenzeile, mit Erweiterung (`(V.O.)`), nicht der Dialog. Bei einer
Gruppenzeile (`ALICE + BOB`) bekommt jeder gewählte Name seine eigene Farbe.

**Dateinamen** (nur Art b): Der Name der Figur kommt in Klammern hinten an den Namen, vor die Endung:

- `bigfish.pdf` → `bigfish (EDWARD).pdf`, `bigfish (YOUNG_EDWARD).pdf`
- Zeichen, die in Dateinamen nicht gehen (`/ \ : * ? " < > |`), werden zu `_`.
- Leerzeichen im Namen der Figur werden zu `_`: `bigfish (YOUNG_EDWARD).pdf`.
- Die Liste der Dateien im Export-Dialog zeigt alle Namen, die entstehen. Gibt es welche schon, wird einmal für alle
  gefragt, ob sie überschrieben werden.
- „Dateien danach öffnen“ öffnet bei Art b den Ordner statt jeder einzelnen Datei.

**Kern:** `Options` bekommt statt einer Figur eine Zuordnung Figur → Farbe (`highlightedCharacters`, Farbe als
neuer Typ `Rgb`), PDF und HTML setzen jede Figur in ihrer Farbe. Die Namen einer Figurenzeile zerlegt die neue
Klasse `CharacterLine` in der API, gemeinsam für PDF und HTML. Das bisherige `customCharacter` bleibt für Plugins und ältere Aufrufer erhalten und
bedeutet: diese eine Figur in Rot. Die Dateien bei Art b erzeugt der Editor, indem er einmal je Figur exportiert;
dafür braucht der Kern nichts.

**Im Skript gespeichert:** Die gewählten Figuren mit Farbe und die Art stehen in den Eigenschaften des Skripts
(Block am Ende): `mark KÖNIG #fff59d, mark ANNA #c5e1a5, one script per character`. Ein altes `highlight KÖNIG`
wird als KÖNIG in Gelb gelesen. Die Farbe einer Figur, deren Häkchen man wegnimmt, bleibt nur, solange der Dialog
offen ist. `settings.properties` merkt sich nur noch Formate und „Dateien danach öffnen“, nicht mehr die
Optionen des Skripts.

## 5. Die Auslieferung verkleinern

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

## 6. Kopf- und Fußzeile (Seiteneinstellungen)

Im Seitenlayout (4.14 der Editor-Spec) ein neuer Bereich **„Kopf- und Fußzeile“**:

- **Kopf- und Fußzeile drucken** (Standard aus).
- **Zwei Leisten:** die Kopfzeile im oberen Rand, 12 pt über dem Satzspiegel, und die Fußzeile im unteren Rand,
  12 pt darunter. Beide sind so breit wie der Satzspiegel, einzeilig (20 pt hoch) und nehmen dem Text keinen Platz
  weg. Ist ein Rand zu klein für seine Leiste, sagt das der Dialog mit der nötigen Größe in mm.
- **Je drei Plätze:** links, Mitte, rechts; im Dialog ein Raster aus 2 × 3 Auswahlfeldern (Zeilen „Kopfzeile“ und
  „Fußzeile“). Jeder Platz hält eines von: –, Titel (ohne Titel der Dateiname), Autor (mehrere durch Komma), Vorlage
  (`Source:`), Datum (`Draft date:` oder `Date:`), Fassung (`Revision:`), Copyright, Dateiname (ohne Endung),
  Seitenzahl („Seite 12“ / „Page 12“, nach der Sprache des Systems). Credit, Kontakt und Notizen gibt es nicht (allein
  sinnlos bzw. mehrzeilig). Markup und Notizen fallen weg. Fehlt eine Angabe im Skript, bleibt der Platz leer.
- **Standard beim Einschalten:** Kopfzeile links der Titel, rechts die Seitenzahl; Fußzeile leer.
- **Eine Leiste wird nur gedruckt, wenn einer ihrer Plätze belegt ist.**
- **Seitenzahl:** Die bisherige Seitenzahl unten in der Mitte entfällt, wenn ein Platz die Seitenzahl zeigt oder die
  Fußzeile gedruckt wird (sie stünde an derselben Stelle). Ohne nummerierte Seiten bleibt der Platz der Seitenzahl
  leer.
- **Zu lange Texte:** Links und rechts bekommen ihren Platz zuerst, die Mitte bleibt zentriert und bekommt den Rest
  dazwischen. Was nicht passt, wird mit „…“ gekürzt, die Seitenzahl nie. PDF und HTML kürzen gleich.
- **Linie darüber** und **Linie darunter**: je eine Stärke in Punkt (0 = keine; Standard 0,5 pt), schwarz, für beide
  Leisten.
- **Hintergrund** der Leisten: eine Farbe oder keine (Standard keine), mit dem Farbwähler.
- **Nur auf den Seiten des Skripts,** nicht auf Titelseite und Figurenseite.
- Gespeichert wie das übrige Seitenlayout (`page.headerFooter*`, `page.header.left` … `page.footer.right`); bleibt
  beim Wechsel von Vorlage oder Papier und macht die Werte nicht zu „Eigene“.

**Kern:** `PageLayout.HeaderFooter` (Plätze, Inhalte, Kürzen), PDF und HTML setzen die Leisten;
`Options.setScriptName` für den Dateinamen; `Content.getTitlePageFields()` gibt alle Angaben der Titelseite nach
ihrem Schlüssel, auch nicht gedruckte wie `Revision:`.

## 7. Menü auf dem Mac

- Auf macOS kommt das Menü in die **Menüleiste des Systems** oben am Bildschirm
  (`MenuBar.setUseSystemMenuBar(true)`), nicht ins Fenster. Auf Windows und Linux bleibt es im Fenster.
- Tastenkürzel verwenden auf dem Mac **⌘** statt Strg; das tun sie schon (`Shortcut+`). Nur „Namen vervollständigen“
  bleibt bei ⌃+Leertaste, weil ⌘+Leertaste auf dem Mac die Suche öffnet. Die beiden Texte, die eine Taste nennen
  (Zoom mit dem Mausrad, „Ein Kürzel braucht …“), nennen auf dem Mac ⌘, ⌥ und ⌃.
- Auf dem Mac steht kein Symbol der App in der Titelleiste des Fensters, wie bei Mac-Programmen üblich.
- Das Programm-Menü (das erste, mit dem Namen der App) füllt JavaFX selbst nicht mit „Über“, „Einstellungen“ und
  „Beenden“. Diese Einträge stehen daher wie auf den anderen Systemen in „Hilfe“, „Bearbeiten“ und „Datei“. Ob eine
  kleine Bibliothek (NSMenuFX) das Programm-Menü füllen soll, entscheiden wir nach dem ersten Test auf dem Mac.
- Mehrere Fenster: Die Leiste zeigt immer das Menü des Fensters im Vordergrund.

**Kein Kern.**

## 8. Menü „Hilfe“

Neues Menü ganz rechts, **„Hilfe“** / „Help“:

| Eintrag | Was |
|---|---|
| **Fountainizer-Anleitung** | Öffnet die Anleitung (8.2) |
| **Beispielskript öffnen** | Öffnet das Beispielskript (8.3) |
| **Was ist neu** | Öffnet die Seite „Änderungen“ der Website in der Sprache des Editors |
| — | |
| **Fehler melden…** | 8.1 |
| **Log-Ordner öffnen** | Öffnet den Ordner mit `fountainizer.log` im Dateimanager |
| — | |
| **Nach Updates suchen** | wie „Jetzt suchen“ in den Einstellungen |
| **Über Fountainizer** | Version, Art der Installation, Java-Version, Lizenz (GPL v2), Link zur Website |

### 8.1 Log-Datei und Fehler melden

**Log-Datei:**

- `~/.fountainizer/logs/fountainizer.log`; bei der portablen Version in `data\logs\`.
- Rotierend: höchstens 5 Dateien zu je 1 MB.
- Jede Zeile: Zeit, Stufe, Klasse, Meldung; bei Fehlern der Stacktrace.
- Am Anfang jedes Starts: Version, Art der Installation, Betriebssystem, Java-Version, Sprache, geladene Plugins mit
  Version.
- Die Meldungen über `System.Logger` (Editor und Plugins) gehen in die Datei; INFO und höher.
- **Nie** steht Text aus Skripten im Log. Dateipfade können vorkommen.

**Unerwartete Fehler:** Jede Exception, die sonst verloren ginge (JavaFX-Thread, andere Threads), kommt als
Fehler ins Log. Beim ersten solchen Fehler eines Starts erscheint unten im Fenster ein Hinweis:
„Es ist ein Fehler aufgetreten. Deine Arbeit ist gesichert. **Fehler melden** · Schließen“.

**Fehler melden…:**

- Ein Dialog erklärt: Was ist passiert? Bitte die Log-Datei anhängen. Darin stehen keine Skripte, aber
  möglicherweise Dateipfade.
- **„Auf GitHub melden“** öffnet im Browser ein neues Issue, vorausgefüllt mit Version, System, Art der
  Installation und den Plugins; den Text schreibt der Nutzer. Dafür braucht man ein GitHub-Konto.
- **„Log-Ordner öffnen“** zeigt die Datei zum Anhängen.
- **„Log kopieren“** legt die letzten 200 Zeilen in die Zwischenablage.

### 8.2 Fountainizer-Anleitung

- Eine kurze Anleitung in Deutsch und Englisch: Fountain in fünf Minuten, dann die Funktionen des Editors
  (Autocomplete, Takes, Figuren, Vorschau, Export, Sicherungen, Plugins, Tastenkürzel).
- Liegt als HTML im Editor und öffnet sich in einem eigenen Fenster (WebView), auch ohne Internet. Dieselbe Seite
  steht auf der Website.

### 8.3 Beispielskript

- Ein kurzes, eigenes Beispielskript (keine fremden Drehbücher, wegen der Rechte), in Deutsch und Englisch nach
  Sprache des Editors. Es zeigt jedes Element von Fountain: Titelseite, Szenen, Handlung, Dialog, Regieanweisung,
  Dual Dialogue, Lyrics, Übergänge, Notizen, Abschnitte.
- Öffnet sich als **neuer, ungespeicherter Tab** mit dem Namen „Beispiel“. Wer es speichert, wird nach dem Ort
  gefragt.

**Kein Kern.**

## 9. Fountain: Hervorhebung mit `\` aufheben

**Heute:** `*`, `**`, `***` und `_` wirken immer als Hervorhebung, wenn sie ein Paar bilden. Ein Sternchen, das im
Text stehen soll (`Er sagt *seufz* und geht`), lässt sich nicht schützen. Ein `\` davor bleibt im Druck stehen und
hebt nichts auf.

**Neu, wie in Fountain vorgesehen:**

- Ein `\` direkt vor `*` oder `_` macht das Zeichen zu normalem Text: `\*seufz\*` druckt `*seufz*`, kursiv wird
  nichts.
- Das `\` selbst erscheint im Druck nicht.
- `\\` vor `*` oder `_` ergibt ein `\` im Druck, und das Zeichen danach wirkt wieder als Hervorhebung.
- Ein `\` vor jedem anderen Zeichen bleibt, wie es ist. So ändern sich bestehende Skripte nicht.
- Gilt überall, wo Hervorhebung gilt: Handlung, Dialog, Lyrics, Überschriften, Titelseite.
- **Editor:** Die Hervorhebung im Editor kennt `\*` und `\_` schon; sie folgt jetzt auch bei `\\` derselben Regel.
- Plugins bekommen den Text ohne die `\`, wie den übrigen Text ohne die Zeichen der Hervorhebung.

**Kern:** `fountainizer-parser-fountain` (`EmphasizedText`): eine Änderung am Parsen.

**Test:** `\*a\*` ergibt den Text `*a*` ohne Hervorhebung; `\_a_` ergibt `_a_`; `C:\Pfad` bleibt; `\\*a*`
ergibt `\` und ein kursives `a`.

## 10. Fountain: Szenennummern

**Heute:** Eine Szenenüberschrift mit Nummer (`INT. KÜCHE - TAG #12A#`) wird nicht erkannt: `#12A#` steht im Druck
als Teil der Überschrift.

**Neu, wie in Fountain vorgesehen:**

- Am Ende einer Szenenüberschrift steht die Nummer zwischen zwei `#`: `#1#`, `#12A#`, `#I-1-A#`, `#110#`. Erlaubt
  sind Buchstaben, Ziffern, `-` und `.`. Leerzeichen vor dem ersten `#` sind erlaubt.
- Die Nummer wird aus dem Text der Überschrift genommen und gehört zur Szene.
- **Druck:** Wenn Szenen nummeriert werden (3.3), steht die Nummer links und rechts neben der Überschrift, wie im
  Drehbuch üblich. Szenen ohne eigene Nummer bekommen die gezählte; gezählt wird ab der letzten eigenen Zahl weiter
  (nach `#12#` kommt 13; nach `#12A#` kommt 13).
  Ohne Nummerierung der Szenen erscheinen nur die eigenen Nummern, denn sie gehören zum Text des Skripts; Szenen ohne
  eigene Nummer bleiben dann ohne.
- **Editor:** `#12A#` wird in der Überschrift gedämpft gezeigt, wie andere Zeichen von Fountain. Die Szenenliste
  (Navigation, Strg+Klick) zeigt die Nummer vor dem Namen.
- **Szenennummern festschreiben:** Ein Button in der Toolbar (4.12 der Editor-Spec) und ein Eintrag im Menü
  Bearbeiten schreiben jeder Szene ohne eigene Nummer ihre gezählte Nummer als `#n#` in den Text, ein Schritt zum
  Rückgängigmachen. Der Tooltip des Buttons erklärt es: „Szenennummern festschreiben: Jede Szene ohne Nummer bekommt
  ihre jetzige Nummer fest in den Text (#12#), damit sie gleich bleibt, wenn Szenen dazukommen.“ Wie alle Aktionen
  mit einstellbarem Kürzel. So bleiben die Nummern fest, wenn später Szenen dazukommen; das ist der übliche Weg bei
  Drehbüchern in Produktion.
- Plugins sehen die Nummer an der Szene.

**Kern:** `fountainizer-parser-fountain` (Überschrift ohne Nummer, Nummer an der Zeile), `fountainizer-api` (die
Nummer an der Zeile oder Szene), PDF und HTML (Druck). Eine Änderung am Parsen und an der öffentlichen API.

**Test:** `INT. KÜCHE - TAG #12A#` ergibt die Überschrift `INT. KÜCHE - TAG` mit der Nummer `12A`; `#` mitten in der
Überschrift bleibt Text; die Zählung nach `#12A#` geht mit 13 weiter.

---

## 11. Reihenfolge des Baus

1. Fehler 1 und 2 (Kern, klein und abgegrenzt), und `\` vor Hervorhebung (9)
2. Menü „Hilfe“ mit Log, Fehler melden, Über (8)
3. Menü auf dem Mac (7), mit dem Tester
4. Szenennummern (10), dann Export: Dialoge Nummerierung und Figuren markieren, Leerzeilen, Figurennamen (3, 4)
5. Kopf- und Fußzeile (6)
6. Anleitung und Beispielskript (8.2, 8.3)
7. Auslieferung verkleinern (5): verschoben nach 1.1.1, heute 2.0.0 (`docs/2.0.0/SPEC.md`), mit dem, was aus dem Review
   von 1.1.0 offen ist

Jeder Punkt auf einem eigenen Branch von `master`, wie bisher.
