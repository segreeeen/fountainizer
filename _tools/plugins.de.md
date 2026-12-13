# Plugins für Fountainizer schreiben

Diese Anleitung zeigt, wie man ein Plugin für den Fountainizer-Editor baut. Sie setzt Java voraus, aber weder
JavaFX noch Kenntnisse über den Editor. Zwei Beispiele tragen sie: eine kleine **Wortzahl**, die ganz hier steht,
und das Beispiel-Plugin **„Geräusche“** in `fountainizer-plugin-example`, das man als Vorlage kopieren kann.

Die Einzelheiten jeder Klasse stehen in der Javadoc der Plugin-API; jedes Paket beginnt dort mit einer kurzen
Einführung und einem Beispiel.

## 1. Was ein Plugin kann

Ein Plugin ist eine JAR-Datei, die man im Editor unter *Einstellungen → Plugins* installiert. Es kann:

- **Aktionen** anbieten: Einträge in Menüs, Knöpfe in der Symbolleiste, Tastenkürzel.
- **Ansichten** zeigen: als Tab in den Skript-Details (neben Szenen, Figuren, Notizen) oder als eigenen Bereich.
- Einen kurzen Text in der **Leiste unter dem Editor** zeigen.
- Einen **Tab in den Einstellungen** haben und Einstellungen speichern, auch Passwörter und Schlüssel.
- Das Fountain-Format **erweitern**: eigene Zeilenarten, eigene Angaben auf der Titelseite.
- Stellen im Text **markieren**, z. B. mit einer Wellenlinie und einem Tooltip.
- Skripte **lesen und ändern**, auf eine Weise, die das Tippen des Benutzers nie durcheinanderbringt.
- Eigene **Exportformate** anbieten.
- **Dialoge**, Fragen, Hinweise und Fortschritt zeigen.

Die Oberfläche baut ein Plugin aus **Bausteinen** (Texte, Felder, Listen, Tabellen, eine Zeichenfläche …), nicht mit
JavaFX. Der Editor baut daraus die Oberfläche in jedem Fenster, in seinem Aussehen und in jeder Farbpalette, und
hält sie aktuell. Ein Plugin kommt nicht an die Innereien des Editors heran; dadurch kann es ihn auch nicht
kaputtmachen.

### Berechtigungen

Was über das Übliche hinausgeht, nennt ein Plugin in seinen Berechtigungen. Der Editor zeigt sie beim Installieren,
und der Benutzer muss zustimmen.

| Berechtigung | Wofür | Wird durchgesetzt? |
|---|---|---|
| `native` | nativen Code laden, z. B. eine Spracherkennung | ja |
| `javafx` | eigene JavaFX-Oberfläche in Steckplätzen | ja |
| `web` | eigene Webseiten mit HTML und JavaScript (Baustein `Web`) | ja |
| `network` | Verbindungen ins Netz | nein, nur angezeigt |
| `microphone` | Ton aufnehmen | nein, nur angezeigt |
| `files` | Dateien außerhalb des eigenen Datenordners lesen oder schreiben | nein, nur angezeigt |
| `edit` | den Text von Skripten ändern | nein, nur angezeigt |

„Nur angezeigt“ heißt: Der Benutzer sieht, was das Plugin vorhat. Ein ehrliches Plugin nennt alles, was es tut.

## 2. Einrichten

### Was man braucht

- Java 25 und Gradle.
- Sonst nichts: Das Gradle-Plugin für Fountainizer-Plugins, die Plugin-API und den Editor gibt es im
  Fountainizer-Repository unter `https://nx.felixb.at/repository/fountainizer/`, das jeder lesen kann.

### Das Projekt

Ein Plugin ist ein gewöhnliches Gradle-Projekt mit drei Dateien, die zählen.

**`settings.gradle`** holt das Gradle-Plugin und die API aus dem Fountainizer-Repository:

```groovy
pluginManagement {
    repositories {
        maven { url = uri('https://nx.felixb.at/repository/fountainizer/') }
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        maven { url = uri('https://nx.felixb.at/repository/fountainizer/') }
        mavenCentral()
    }
}

rootProject.name = 'words'
```

**`build.gradle`** sagt, was das Plugin über sich selbst sagt:

```groovy
plugins {
    id 'at.felixb.fountainizer.plugin' version '1.0.0'
}

version = '1.0.0'

fountainizerPlugin {
    id = 'at.example.words'          // eindeutig: Kleinbuchstaben, Ziffern, Punkte, Bindestriche
    name = 'Wortzahl'                // so heißt es im Editor
    author = 'Erika Muster'
    description = 'Zeigt die Wörter des Skripts unter dem Editor'
    website = 'https://example.org'  // freiwillig
    permissions = []                 // z. B. ['network', 'edit']
}
```

Das Gradle-Plugin bindet die Plugin-API ein (`compileOnly`, denn der Editor bringt sie mit), schreibt die Angaben in
die JAR und prüft die JAR so, wie der Editor sie prüft.

**`src/main/java/module-info.java`**: Ein Plugin ist ein Java-Modul, und der Editor findet es als Dienst:

```java
module at.example.words {
    requires fountainizer.plugin.api; // bringt fountainizer.api mit den Typen des Parsers mit

    provides at.felixb.fountainizer.plugin.Plugin with at.example.words.WordCountPlugin;
}
```

### Bauen und ausprobieren

```
gradle build            # build/libs/words-1.0.0.jar, geprüft wie im Editor
gradle runFountainizer  # startet den Editor mit dem Plugin
```

`gradle build` schlägt mit einer verständlichen Meldung fehl, wenn etwas nicht stimmt: eine ungültige Id, eine
unbekannte Berechtigung, ein fehlendes `provides`, Klassen der API in der JAR, ein Modul, das der Editor nicht hat,
oder JavaFX ohne die Berechtigung `javafx`. Braucht ein Plugin eine Bibliothek, gehört sie in die Abhängigkeiten
(`implementation`); sie kommt dann in der JAR mit.

`gradle runFountainizer` startet den Editor mit dem Plugin, ohne es zu installieren. Der Editor hat dabei seine
Einstellungen in einem eigenen Ordner; die eigene Installation bleibt unberührt.

Zum Installieren: *Einstellungen → Plugins → „Installieren …“* und die JAR wählen.

## 3. Das erste Plugin: Wortzahl

Die Wortzahl zeigt unter dem Editor, wie viele Wörter Dialog und Handlung des ausgewählten Skripts haben. Wechselt
man den Tab oder tippt man, folgt die Zahl.

```java
package at.example.words;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.plugin.Plugin;
import at.felixb.fountainizer.plugin.PluginContext;
import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.ui.StatusItem;

public final class WordCountPlugin implements Plugin {

    @Override
    public void start(PluginContext context) {
        // Quelle: das Ergebnis des Parsers für das ausgewählte Skript; leer, wenn kein Skript offen ist
        // Umrechnung: daraus der Text „1234 Wörter“
        Value<String> words = context.scripts().selectedParserResult()
                .map(result -> result.map(parsed -> count(parsed) + " Wörter").orElse(""));

        // Anzeige: die Leiste unter dem Editor zeigt den Text und folgt ihm
        context.ui().addStatusItem(StatusItem.builder("words")
                .showText(words)
                .visibleWhen(words.map(text -> !text.isEmpty()))
                .build());
    }

    /** Die Wörter in Dialog und Handlung. */
    static int count(ParserResult parsed) {
        int words = 0;
        for (Line line : parsed.content()) {
            if (line.getLineType() == LineType.DIALOGUE || line.getLineType() == LineType.ACTION) {
                String text = line.getText().strip();
                if (!text.isEmpty()) {
                    words += text.split("\\s+").length;
                }
            }
        }
        return words;
    }
}
```

Das ist das ganze Plugin. Drei Dinge daran gelten für jedes Plugin.

**`start` registriert alles.** Der Editor ruft `start` einmal auf und gibt den `PluginContext` mit. Darüber geht
alles: `actions()`, `ui()`, `scripts()`, `parsing()`, `exports()`, `settings()`, `messages()` und mehr. Danach muss
das Plugin nichts mehr tun: Der Editor kümmert sich darum, dass die Leiste in jedem Fenster steht, auch in Fenstern,
die später aufgehen.

**Quelle, Umrechnung, Anzeige.** Ein Plugin schreibt nie selbst in die Oberfläche. Es beschreibt, *woher* ein Wert
kommt (eine Quelle wie `selectedParserResult()`), *was daraus wird* (`map`) und *wo er erscheint* (ein Baustein wie
`StatusItem`). Ändert sich die Quelle, rechnet der Editor neu und zeigt das Ergebnis überall. Ein solcher Wert ist
ein `Value`; mehr dazu in Abschnitt 4.

**Alles läuft auf dem Thread des Plugins.** `start` und die Umrechnung in `map` laufen auf dem eigenen Thread des
Plugins, nie auf dem Thread der Oberfläche. Auch eine langsame Umrechnung hält den Editor nicht an.

Was ein Plugin registriert, gibt eine `Registration` zurück. `close()` nimmt es wieder weg. Ein Plugin, das wie die
Wortzahl alles beim Start registriert und behält, braucht das nicht.

## 4. Grundbegriffe

### Der Thread des Plugins

Jedes Plugin hat einen eigenen Thread. Alle Aufrufe vom Editor in das Plugin kommen dort an, einer nach dem anderen:
`start`, Aktionen, Ereignisse, Umrechnungen. Ein Plugin braucht darum keine Synchronisierung, solange es keine
eigenen Threads startet.

- **Lange Arbeit** (Netz, Dateien, Erkennung) gehört nach `context.background()`. Sonst warten die Aktionen des
  Plugins, bis sie fertig ist.
- **Zurück auf den eigenen Thread** kommt man mit `context.pluginThread()`, z. B. mit Nachrichten, die eine
  Bibliothek auf ihrem eigenen Thread liefert.
- **Aufrufe in den Editor** gehen von jedem Thread aus. Was eine Antwort braucht, etwa ein Dialog, gibt ein
  `CompletableFuture` zurück, das auf dem Thread des Plugins erfüllt wird.
- **Ausnahme:** Parser-Erweiterungen und Markierer laufen dort, wo geparst wird, im Hintergrund. Sie dürfen nur
  unveränderliche Daten verwenden.

```java
context.background().execute(() -> {
    String answer = download();                      // dauert, blockiert aber nur den Hintergrund
    context.pluginThread().execute(() -> result.set(answer));
});
```

### Werte: `Value` und `Variable`

Ein `Value<T>` ist ein Wert, der sich ändern kann, und Bausteine folgen ihm. Es gibt drei Sorten:

- **Quellen des Editors**, z. B. `scripts().selectedScript()` und `scripts().selectedParserResult()`.
- **Einstellungen**: `settings().booleanSetting("visible", true)` gibt eine `Variable<Boolean>`, die der Editor
  speichert.
- **Eigene Variablen**: `context.createVariable(anfang)`. Mit `set` ändert das Plugin sie, die Anzeige folgt.

Aus einem Wert macht `map` einen anderen. `flatMap` folgt einem Wert, den ein anderer auswählt. Mit `onChange`
erfährt das Plugin selbst von Änderungen.

```java
Variable<Boolean> loud = context.createVariable(false);
Value<String> label = loud.map(on -> on ? "Laut" : "Leise");
```

Bausteine *zeigen* Werte. Was der Benutzer eingibt, schreibt der Baustein in eine `Variable`: ein `TextField` in eine
`Variable<String>`, ein `Checkbox` in eine `Variable<Boolean>`.

### Skripte lesen und ändern

`context.scripts()` kennt die offenen Skripte: `all()`, `focused()`, `selectedScript()`. Ein `ScriptHandle` liest
von jedem Thread aus: `text()`, `parsed()`, `outline()` (Szenen und Figuren als fertige Daten), `cursor()`,
`selection()`, `characterDetails()`, `scriptOptions()`.

Wer ändert, nennt die **Version** des Textes, auf die sich seine Positionen beziehen. Hat der Benutzer inzwischen
getippt, lehnt der Editor die Änderung ab, statt sie an die falsche Stelle zu setzen. Das Plugin erfährt das und
kann neu rechnen.

```java
context.scripts().focused().ifPresent(script -> {
    Snapshot now = script.snapshot();                // Text, Version und Cursor, die zusammenpassen
    script.edit(now.version(), TextEdit.insert(now.cursor(), "(Pause) "))
            .thenAccept(done -> {
                if (!done) {
                    // der Text hat sich inzwischen geändert; nichts ist passiert
                }
            });
});
```

Jede Änderung ist ein Schritt für *Rückgängig*, wie das Tippen des Benutzers. Für Einfügen an der Stelle des
Cursors gibt es kurz `insertAtCursor(text)`. Ein Plugin, das Text ändert, nennt die Berechtigung `edit`.

### Texte in mehreren Sprachen

Die Texte eines Plugins stehen in `src/main/resources/messages.properties` (Englisch) und daneben z. B. in
`messages_de.properties` (Deutsch). Der Editor wählt nach seiner Sprache, das Plugin liest mit
`context.messages().getString("schluessel")`.

### Wenn etwas schiefgeht

Jeder Aufruf in ein Plugin ist abgesichert. Eine Ausnahme zeigt einen Hinweis („Das Plugin ‚X‘ hatte einen
Fehler: …“), der Editor läuft weiter. Scheitert `start`, bleibt das Plugin für diese Sitzung aus. Eine
Parser-Erweiterung, die eine Ausnahme wirft, wird für die Sitzung abgeschaltet.

## 5. Das Beispiel „Geräusche“

Das Beispiel-Plugin in `fountainizer-plugin-example` ist für Hörspiele gedacht:

- Zeilen, die mit `GERÄUSCH:` oder `MUSIK:` beginnen, sind Geräusche und Musik: eingerückt und kursiv gedruckt.
- Die Titelseite kennt die Angabe `Sprecher:`.
- Die Skript-Details haben eine Liste aller Geräusche, ein Klick springt zur Zeile.
- „Geräusch einfügen“ (Strg+Alt+G) fügt eine Zeile ein.
- Ein Geräusch ohne Beschreibung bekommt eine Wellenlinie.
- Ein Tab in den Einstellungen ändert die Präfixe.

Jeder Teil steht in einer eigenen Klasse. Die Auszüge hier sind gekürzt.

### Der Einstieg: `SoundsPlugin`

```java
@Override
public void start(PluginContext context) {
    this.context = context;
    SoundSettings settings = new SoundSettings(context);
    useLines(settings.lines());
    settings.start(this::useLines);                  // neue Präfixe: neue Parser-Erweiterung

    context.parsing().addMarker(new EmptySounds(context.messages()));
    new SoundList(context).start();
    Place menu = context.ui().addMenu("sounds", context.messages().getString("menu.sounds"));
    new InsertSound(context, () -> lines).start(menu);
}
```

### Eigene Zeilenarten: `SoundLines`

Eine Parser-Erweiterung bringt dem Parser neue Zeilenarten bei. Eine **Zeilenart** (`CustomLineType`) sagt, wie die
Zeile gedruckt wird. Ihre Id beginnt mit der Id des Plugins, damit sie sich nicht mit anderen Plugins überschneidet.
Eine **Regel** (`lineRule`) sagt, welche Zeile dazugehört.

```java
static final CustomLineType SOUND = CustomLineType.builder("at.example.sounds.sound", "Geräusch")
        .spacing(INDENTED)
        .italic()
        .build();

ParserExtension extension() {
    return ParserExtension.builder("at.example.sounds")
            .lineType(SOUND)
            .lineType(MUSIC)
            // vor den eingebauten Arten gefragt: „MUSIK:“ allein wäre sonst ein Übergang
            .lineRule(LineRule.Place.BEFORE_BUILTIN, this::test)
            .titlePageField("Sprecher", TitlePageField.Place.CENTERED)
            .build();
}

Optional<Match> test(LineContext line) {
    if (line.text().startsWith(soundPrefix)) {
        return Optional.of(Match.of(SOUND, soundPrefix.length())); // das Präfix wird nicht gedruckt
    }
    // … ebenso für Musik
    return Optional.empty();
}
```

Registriert wird die Erweiterung mit den Farben, in denen der Editor die Zeilen zeigt. Farben der Palette wie
`Color.TRANSITION` passen zu jeder Palette:

```java
extension = context.parsing().addExtension(newLines.extension(),
        Map.of(SOUND.id(), Color.TRANSITION, MUSIC.id(), Color.CHARACTER));
```

Die Regel läuft im Hintergrund, wo geparst wird. Darum ist `SoundLines` ein unveränderlicher Record. Ändern sich
die Präfixe, schließt das Plugin die alte Registrierung und meldet eine neue Erweiterung an. Der Editor parst dann
alle offenen Skripte neu.

Sobald die Erweiterung in einem Skript etwas erkennt, trägt der Editor das Plugin im Block `/* Fountainizer */` am
Ende des Skripts ein. Öffnet jemand das Skript ohne das Plugin, steht über dem Editor ein Hinweis. Die Zeilen
erscheinen dann als Handlung, der Text bleibt unverändert; mit dem Plugin sieht das Skript wieder aus wie vorher.

### Eine Liste in den Skript-Details: `SoundList`

Die Liste folgt dem Ergebnis des Parsers für das ausgewählte Skript, wie die Wortzahl. Jeder Eintrag springt mit
`withLine` zu seiner Zeile:

```java
Value<List<Item>> items = context.scripts().selectedParserResult()
        .map(result -> result.map(this::items).orElse(List.of()));
context.ui().addDetailsView(View.builder("sounds")
        .setName(messages.getString("view.sounds"))
        .setIcon(SoundsPlugin.ICON)
        .showComponent(ItemList.of(items).withPlaceholder(messages.getString("view.empty")))
        .build());

// in items(…), für jede Zeile, die ein Geräusch ist:
items.add(Item.of(text)
        .withDetail(kind + " · " + scene)
        .withColor(Color.TRANSITION)
        .withLine(line.getLineNr()));
```

Eine `ItemList` sieht aus wie die Liste der Szenen, mit Filterfeld und Tastatur. Ein Symbol (`Icon`) besteht aus
wenigen SVG-Pfaden auf 16 × 16 Pixeln, jeder in einer Rolle, die der Editor einfärbt:

```java
static final Icon ICON = Icon.of(
        Icon.frame("M2.5 6h3l4-3v10l-4-3h-3z"),      // Umriss in der Farbe des Textes
        Icon.accent("M11.5 5.5c1.3 1.4 1.3 3.6 0 5"), // hervorgehoben in der Akzentfarbe
        Icon.line("M13 3.5c2.3 2.5 2.3 6.5 0 9"));   // Striche in der Farbe des Textes
```

### Eine Aktion: `InsertSound`

```java
context.actions().register(Action.builder("insert-sound")
        .setName(context.messages().getString("action.insert"))
        .setIcon(SoundsPlugin.ICON)
        .setDefaultShortcut(Shortcut.of(Key.G, Modifier.SHORTCUT, Modifier.ALT))
        .showIn(menu, Place.TOOLBAR, Place.EDITOR_CONTEXT_MENU)
        .enabledWhen(action -> action.hasScript())
        .onRun(action -> context.scripts().focused().ifPresent(this::insert))
        .build());
```

- `Modifier.SHORTCUT` ist Strg, auf dem Mac Cmd. Ein Kürzel mit Buchstabe oder Ziffer braucht `SHORTCUT` oder `ALT`,
  damit es das Tippen nicht stört; nur Funktionstasten dürfen allein stehen.
- Der Benutzer kann das Kürzel in den Einstellungen ändern. Ist das vorgegebene Kürzel schon vergeben,
  bekommt die Aktion keines, und der Editor zeigt einen Hinweis.
- Eine Aktion steht immer auch in einem Menü der Menüleiste; nennt man keines, kommt sie ins Menü „Plugins“.

`insert` ändert den Text mit Version, wie in Abschnitt 4 gezeigt, und setzt danach den Cursor mit `select`.

### Markierungen: `EmptySounds`

Ein `Marker` bekommt nach jedem Parsen den Text und das Ergebnis und gibt Markierungen zurück. Sie ersetzen die, die
er für dieses Skript zuvor gegeben hat:

```java
private static final MarkStyle STYLE = MarkStyle.wavy(Color.hex("#e08a00"));

@Override
public List<Mark> marks(String text, ParserResult parsed) {
    List<Mark> marks = new ArrayList<>();
    for (Line line : parsed.content()) {
        if (SoundLines.isSound(line) && line.getText().isBlank()) {
            int from = /* Anfang der Zeile im Text */;
            int to = /* Ende der Zeile */;
            marks.add(Mark.of(from, to, STYLE, messages.getString("mark.emptySound")));
        }
    }
    return marks;
}
```

Wie Parser-Erweiterungen laufen Marker im Hintergrund.

### Einstellungen: `SoundSettings`

Eine Einstellung ist eine `Variable`, die der Editor speichert. Ein `Form` zeigt sie mit Beschriftung, wie die Tabs
des Editors. Eingaben gelten erst, wenn der Benutzer OK drückt; Abbrechen lässt alles, wie es war.

```java
Variable<String> soundPrefix = context.settings().stringSetting("prefix.sound", "GERÄUSCH:");

context.ui().addSettingsTab(messages.getString("settings.tab"), Form.builder()
        .addHeading(messages.getString("settings.heading"))
        .addExplanation(messages.getString("settings.explanation"))
        .add(messages.getString("settings.sound"), TextField.of(soundPrefix).withPrompt("GERÄUSCH:"))
        .build());

soundPrefix.onChange(prefix -> changed.accept(lines()));
```

Passwörter und Schlüssel gehören nicht in die Einstellungen, sondern in `context.secrets()`. Ein `SecretField` im
Formular schreibt dorthin.

## 6. Bausteine im Überblick

Jeder Baustein ist unveränderlich; Methoden mit `with…` geben eine geänderte Kopie.

| Baustein | Wofür |
|---|---|
| `Column`, `Row`, `Grid` | untereinander, nebeneinander, in einem Raster anordnen |
| `Scroll`, `Tabs`, `Section`, `Split` | scrollen, Tabs, aufklappbar, zwei Teile mit verschiebbarer Grenze |
| `Text` | Text, auch als Überschrift, blass, Warnung oder Fehler |
| `Icon`, `Dot`, `Image` | Symbol, farbiger Punkt, Bild |
| `Level`, `Progress` | Pegel (z. B. Lautstärke), Fortschritt |
| `Separator`, `Link` | Trennlinie, Verweis, der im Browser öffnet |
| `Button` | Knopf, der Code ausführt oder eine Aktion startet |
| `TextField`, `TextArea`, `NumberField`, `Slider` | Eingabe von Text und Zahlen |
| `Checkbox`, `Toggle`, `ChoiceField` | ein/aus, Auswahl aus einer Liste |
| `FileField`, `FolderField`, `SecretField` | Datei, Ordner, geheimer Wert |
| `Form` | Einstellungen mit Beschriftung, wie die Tabs des Editors |
| `ItemList` | Liste wie die Szenen, mit Filter und Aktionen per Rechtsklick |
| `Table` | Tabelle mit Spalten |
| `Canvas` | Zeichenfläche für Eigenes, mit Maus und Tastatur |
| `Web` | Webseite mit HTML und JavaScript (Berechtigung `web`) |

Wo Bausteine erscheinen:

- `ui().addDetailsView(view)`: als Tab in den Skript-Details.
- `ui().addPane(view)`: als eigener Bereich.
- `ui().addSettingsTab(name, component)`: als Tab in den Einstellungen.
- `ui().showDialog(title, component)`: in einem Dialog.

Fragen und Hinweise gehen ohne Bausteine: `confirm`, `askForText`, `chooseFile`, `showNotice`, `showProgress`.

## 7. Testen und veröffentlichen

**Die Logik ohne Editor testen.** Was ein Plugin rechnet, lässt sich mit gewöhnlichen JUnit-Tests prüfen, nur mit der
Plugin-API. `SoundLinesTest` im Beispiel prüft die Regel der Geräusche mit einzelnen Zeilen:

```java
private static Optional<Match> test(SoundLines lines, String text) {
    return lines.test(new LineContext(text, Optional.empty(), "", "", true, true));
}

@Test
void linesWithAPrefixAreSoundsOrMusic() {
    SoundLines lines = SoundLines.defaults();
    assertEquals(Optional.of(Match.of(SoundLines.SOUND, 9)), test(lines, "GERÄUSCH: Tür knarrt"));
    assertEquals(Optional.empty(), test(lines, "Die Tür knarrt."));
}
```

Ob das Plugin im Editor tut, was es soll, zeigt `gradle runFountainizer`.

**Versionen.** Die Plugin-API hat eine eigene Version, unabhängig vom Editor. Innerhalb einer Hauptversion bleibt sie
abwärtskompatibel: Ein Plugin, das gegen API 1.0 gebaut ist, läuft auf jedem Editor mit API 1.x. Ein Plugin, das
eine neuere Nebenversion braucht, lädt ein älterer Editor nicht und zeigt es als „nicht kompatibel“.

**Neue Versionen des Plugins** bekommen eine höhere `version` in `build.gradle`. Kommen Berechtigungen dazu, fragt
der Editor beim Update erneut.

## 8. Häufige Fehler

- **Lange Arbeit auf dem Thread des Plugins.** Netz oder Dateien direkt in einer Aktion lassen alle weiteren Aufrufe
  des Plugins warten. Das gehört nach `background()`.
- **Eine Änderung mit alter Version.** Wer erst rechnet und dann `snapshot()` liest, ändert mit einer Version, die
  nicht zu seinen Positionen passt. Zuerst `snapshot()`, dann rechnen, dann `edit` mit `snapshot.version()`.
- **Veränderliche Daten in Parser-Erweiterungen und Markierern.** Sie laufen im Hintergrund. Was sie brauchen, muss
  unveränderlich sein; ändert es sich, meldet man eine neue Erweiterung an.
- **Registrierungen, die nicht geschlossen werden.** Wer eine Erweiterung oder Ansicht austauscht, schließt die
  alte `Registration` zuerst, sonst gibt es sie doppelt.
- **Ein Kürzel ohne Strg oder Alt.** `Shortcut.of(Key.G)` würfe eine Ausnahme: Es würde das Tippen stören.
- **Klassen der API in der JAR.** Die API ist `compileOnly`; das Gradle-Plugin richtet das ein. Wer sie selbst als
  `implementation` einträgt, bekommt beim Bauen eine Meldung.
