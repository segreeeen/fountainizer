# Plugin-Framework – Spezifikation

Status: Entwurf, wird gemeinsam verfeinert. Noch nichts davon ist umgesetzt.

## 1. Ziel

editorUI bekommt ein Plugin-Framework: Plugins erweitern die Fenster des Editors, lesen und ändern Skripte,
greifen auf den Parser zu und erweitern ihn um eigene Syntax. Plugins kann **jeder** schreiben; installiert werden
sie über eine Verwaltung in den Einstellungen.

Das Framework muss so vollständig sein, dass sich damit (ohne weitere Änderungen am Editor) unter anderem bauen
lässt:

- eine **Spracheingabe**: Diktat und Sprachbefehle, offline oder über einen Cloud-Dienst (Abschnitt 10.1),
- **gemeinsames Bearbeiten** über den Server von `fountainizer-service-ui`, gleichzeitig mit dem Browser
  (Abschnitt 10.2).

Diese beiden Plugins werden **nicht** jetzt gebaut. Sie sind der Maßstab, an dem das Framework geprüft wird.

## 2. Abgrenzung

- Gebaut wird **nur das Framework** und ein kleines Beispiel-Plugin (Abschnitt 11). Spracheingabe und gemeinsames
  Bearbeiten kommen danach, jeweils mit eigener Spezifikation.
- Plugins gibt es **nur für editorUI**. simplegui und service-ui laden keine Plugins.
- Plugins sind **Java**-Code (JPMS-Module oder einfache JARs). Keine Skriptsprachen.
- Plugins werden beim **Start** geladen. Installieren, Entfernen, Ein- und Ausschalten wirken nach einem Neustart.
- Plugins dürfen nicht voneinander abhängen.
- Plugins erweitern **alles außer der Vorschau**: Die Vorschau zeigt, was gedruckt wird; eigene Zeilentypen
  erscheinen dort über den Druck (Abschnitt 9.5), nicht über eigene Erweiterungen der Vorschau.
- **Keine Sandbox:** Ein Plugin ist Code mit allen Rechten des Editors. Java hat seit dem Wegfall des
  SecurityManagers keine Abschottung innerhalb der JVM mehr. Das Framework macht sichtbar, was ein Plugin tun will
  (Abschnitt 4.4), und fängt seine Fehler ab (Abschnitt 5.4); vor bösartigem Code schützt es nicht. Das steht auch
  so in der Verwaltung der Plugins.
- **Bausteine statt Zugriff:** Vor Versehen schützt das Framework dagegen sehr wohl. Plugins bauen mit den
  Bausteinen des Frameworks, bekommen keinen Zugriff auf JavaFX und die Klassen des Editors, und ihr Code läuft nie
  auf dem JavaFX-Thread (Abschnitt 6.3). Eigene JavaFX-Oberfläche gibt es nur in Steckplätzen, die das Framework
  einbindet, mit eigener Berechtigung (Abschnitt 6.5).

## 3. Begriffe

- **Plugin:** eine Erweiterung, eine JAR (Abschnitt 4.1).
- **Plugin-API:** das Modul `fountainizer-plugin-api`, das einzige, was ein Plugin vom Editor sieht. Dazu kommen
  die Typen von `fountainizer-api` (Parser-Ergebnis, Zeilentypen). JavaFX gehört nicht dazu (6.3).
- **Baustein:** ein Teil der Oberfläche, den ein Plugin beschreibt und der Editor baut, zeichnet und aktuell hält,
  z. B. eine Aktion, ein Text in der Leiste unter dem Editor, eine Liste, ein Formular (Abschnitt 7).
- **Komponente:** ein Stück Oberfläche, das ein Plugin aus den Bausteinen des Baukastens zusammensetzt (7.8).
- **Thread des Plugins:** der Thread, auf dem der Editor den Code eines Plugins aufruft (6.2).
- **Steckplatz:** eine Fläche, die das Framework einbindet und in der ein Plugin eigene JavaFX-Oberfläche baut
  (6.5).
- **Parser-Erweiterung:** der Teil eines Plugins, der den Parser erweitert (Abschnitt 9). Er wirkt überall, wo
  editorUI parst: Editor, Vorschau, Export.
- **Skript vorne:** das Skript im ausgewählten Tab des Fensters, das den Fokus hat.

## 4. Plugins installieren und verwalten

### 4.1 Ein Plugin ist eine JAR

Es gibt kein eigenes Paketformat. Ein Plugin ist **eine gewöhnliche JAR**, wie bei Mods für Minecraft Forge:
Man legt ein Gradle-Projekt an, bindet die Plugin-API ein, baut, und die JAR aus `build/libs/` ist das Plugin.

Die JAR ist ein **benanntes Modul** (`module-info.java`) und enthält:

- die Klassen des Plugins; genau eine Klasse bietet den Dienst an:
  `provides at.felixb.fountainizer.plugin.Plugin with …;`
- `META-INF/fountainizer-plugin.properties` – die Angaben zum Plugin:
  - `id` (eindeutig, z. B. `at.example.sounds`; nur Kleinbuchstaben, Ziffern, Punkt, Bindestrich),
  - `name`, `version` (z. B. `1.2.0`), `author`, `description`, optional `website`,
  - `api` – die Version der Plugin-API, gegen die es gebaut ist (z. B. `1.0`),
  - `permissions` – was es braucht (Abschnitt 4.4), mit Komma getrennt,
- optional `META-INF/lib/*.jar` – Bibliotheken, die das Plugin mitbringt (JAR in JAR, wie Forges „JarJar“).
  Sie werden beim Installieren ausgepackt und liegen mit dem Plugin im selben Layer (5.1). Das hält die Bibliotheken
  intakt (eigene `module-info`, Signaturen, `META-INF/services`), was beim Zusammenschmelzen zu einer „Fat-JAR“
  verloren ginge.

`fountainizer-plugin-api` und `fountainizer-api` bringt der Editor mit; sie gehören nicht in die JAR, ebenso
`fountainizer-plugin-api-fx` und JavaFX. Die Module des Editors darf ein Plugin nie verwenden, JavaFX nur in
Steckplätzen mit der Berechtigung `javafx` (6.5).

### 4.2 Plugins bauen: das Gradle-Plugin

Damit Autoren nichts davon von Hand schreiben, gibt es ein **Gradle-Plugin** `at.felixb.fountainizer.plugin` (wie
ForgeGradle). Ein Plugin-Projekt besteht damit aus `settings.gradle`, `build.gradle`, `module-info.java` und dem Code:

```groovy
plugins {
    id 'at.felixb.fountainizer.plugin' version '2.0.2'
}

fountainizerPlugin {
    id = 'at.example.sounds'
    name = 'Geräusche'
    author = 'Jemand'
    description = 'Geräusche und Musik für Hörspiele'
    permissions = ['network']
}

dependencies {
    bundle 'org.example:irgendwas:2.1'   // kommt nach META-INF/lib/
}
```

Das Gradle-Plugin

- stellt Java 25 ein und fügt `fountainizer-plugin-api` und `fountainizer-api` (in der passenden Version) als
  `compileOnly` hinzu, bei der Berechtigung `javafx` auch `fountainizer-plugin-api-fx` und JavaFX in der Version des
  Editors (6.5); `api` in den Angaben ergibt sich aus der Version des Gradle-Plugins,
- erzeugt `META-INF/fountainizer-plugin.properties` aus dem Block `fountainizerPlugin` (`version` kommt aus der
  `version` des Projekts),
- packt die Abhängigkeiten aus `bundle` (mit ihren eigenen Abhängigkeiten) nach `META-INF/lib/`,
- prüft beim Bauen (`checkFountainizerPlugin`): Modul vorhanden, genau ein `provides … Plugin`, gültige `id`,
  bekannte Berechtigungen, keine API-Klassen in der JAR, kein `requires` auf ein Modul des Editors und auf JavaFX
  nur mit der Berechtigung `javafx` (6.3, 6.5),
- startet mit **`./gradlew runFountainizer`** den Editor mit dem Plugin, ohne es zu installieren: eigener
  Einstellungsordner unter `run/`, Berechtigungen automatisch genehmigt, Debugger anschließbar (wie `runClient`
  bei Forge). Den Editor dafür holt es als Abhängigkeit.

Wer das Gradle-Plugin nicht will, baut die JAR mit jedem anderen Werkzeug; das Format oben ist alles, was zählt.

Das Gradle-Plugin liegt im Repository als eigener, eingebundener Build `fountainizer-gradle-plugin`. Plugin-API,
`fountainizer-api`, der Editor und das Gradle-Plugin liegen im Maven-Repository
`https://nx.felixb.at/repository/fountainizer/`, das jeder ohne Anmeldung lesen kann; Autoren tragen es in ihre
`settings.gradle` ein. `./gradlew publishToMavenLocal` veröffentlicht sie lokal, etwa um ein Plugin gegen eine
geänderte API zu bauen. Maven Central kann später dazukommen, ohne dass sich an Plugins etwas ändert.

### 4.3 Die Verwaltung

Neuer Tab **„Plugins“** in den Einstellungen:

- Liste der installierten Plugins: Name, Version, Autor, Beschreibung, Status (aktiv, aus, nicht kompatibel,
  Fehler beim Start), die genehmigten Berechtigungen.
- **Installieren …** wählt eine JAR. Installiert wird **nur aus einer Datei**, es gibt keinen
  Katalog und keine Suche nach Updates.
  - Die Verwaltung zeigt die **Prüfsumme** der Datei (SHA-256) und hat ein Feld, in das man die Prüfsumme
    einfügen kann, die der Autor veröffentlicht hat. Ist das Feld ausgefüllt und weicht ab, wird nicht installiert.
    Bleibt es leer, wird mit einem deutlichen Hinweis installiert, dass die Herkunft nicht geprüft ist.
  - Ist die JAR kein gültiges Plugin (4.1), wird nicht installiert, mit Begründung.
  - Vor dem Installieren werden die Berechtigungen gezeigt und erfragt (4.4).
  - Ein Plugin mit derselben `id` wird ersetzt (Update aus einer neueren Datei); eine ältere Version zu
    installieren, fragt nach.
  - Passt die `api`-Version nicht (5.3), wird nicht installiert, mit Begründung.
- **Ein/Aus** je Plugin, **Entfernen** (mit Rückfrage, ob seine Daten und Einstellungen auch weg sollen).
- Jede Änderung zeigt den Hinweis „Wirkt nach einem Neustart“ mit einer Schaltfläche **Jetzt neu starten**
  (die Sitzung bleibt erhalten, wie beim Beenden).

Installiert wird nach `~/.fountainizer/plugins/<id>/`: die JAR selbst und daneben `lib/` mit den ausgepackten
Bibliotheken aus `META-INF/lib/`. Daten der Plugins liegen getrennt in
`~/.fountainizer/plugin-data/<id>/`, damit ein Update sie behält.

### 4.4 Berechtigungen

Ein Plugin nennt in `permissions` (4.1), was es braucht. Bekannt sind:

| Berechtigung | Bedeutung | Durchgesetzt? |
|---|---|---|
| `native` | lädt nativen Code (z. B. eine Spracherkennung) | **ja**: ohne Genehmigung kein nativer Zugriff (5.2) |
| `javafx` | baut eigene Oberfläche mit JavaFX in Steckplätzen (6.5); ein Fehler darin kann den Editor verlangsamen oder anhalten | **ja**: ohne Genehmigung wird ein Plugin, das JavaFX verlangt, nicht geladen (5.1) |
| `web` | zeigt eigene Webseiten (HTML und JavaScript, 7.9); ein Fehler im JavaScript kann den Editor verlangsamen oder anhalten | **ja**: ohne Genehmigung zeigt der Editor keine Webseite des Plugins, sondern einen Hinweis |
| `network` | verbindet sich mit dem Netz | nein, nur angezeigt |
| `microphone` | nimmt Ton auf | nein, nur angezeigt |
| `files` | liest oder schreibt Dateien außerhalb seines Datenordners | nein, nur angezeigt |
| `edit` | ändert den Text von Skripten | nein, nur angezeigt |

Beim Installieren werden die Berechtigungen mit einem Satz Erklärung gezeigt; das Plugin wird nur installiert, wenn
man zustimmt. Bekommt ein Update neue Berechtigungen, wird erneut gefragt. Unbekannte Berechtigungen werden
angezeigt, aber nicht verweigert (ein neueres Plugin auf einem älteren Editor).

## 5. Laden

### 5.1 Ablauf beim Start

Nach dem Laden der Einstellungen und vor dem ersten Fenster:

1. Jedes eingeschaltete Plugin wird geprüft: JAR und Bibliotheken vorhanden, `api`-Version passt (5.3).
2. Jedes Plugin bekommt einen **eigenen `ModuleLayer`**, dessen Eltern-Layer der des Editors ist. Darin liegen die
   Plugin-JAR und die Bibliotheken aus `lib/`; Bibliotheken ohne `module-info` werden automatische Module.
3. Aus dem Layer wird das Plugin mit `ServiceLoader.load(layer, Plugin.class)` geholt und mit `start(context)`
   gestartet (6.1).
4. Parser-Erweiterungen werden gesammelt, bevor das erste Skript geparst wird.

Damit hat jedes Plugin seinen eigenen Class-Loader: Zwei Plugins können verschiedene Versionen derselben Bibliothek
mitbringen. Ein Plugin sieht vom Editor nur, was `fountainizer-plugin-api` und `fountainizer-api` exportieren; die
Packages von editorUI bleiben unsichtbar.

JavaFX und die Module des Editors liegen im Eltern-Layer und wären deshalb auflösbar. Der Editor prüft darum vor
dem Anlegen des Layers die Module des Plugins und seiner Bibliotheken: Verlangt eines davon (`requires`) ein Modul
des Editors, oder ein Modul `javafx.*` bzw. `fountainizer-plugin-api-fx` ohne genehmigte Berechtigung `javafx`, wird
das Plugin nicht geladen und in der Verwaltung als „nicht kompatibel“ gezeigt, mit Begründung (6.3, 6.5).

Bibliotheken für Plugin-Frameworks (PF4J, OSGi, Layrry) werden nicht verwendet: `ModuleLayer` und `ServiceLoader`
aus dem JDK passen zum JPMS-Aufbau des Projekts und erlauben nativen Zugriff je Plugin (5.2), was mit PF4J
(Classpath, unbenannte Module) nur für alle Plugins zugleich ginge.

### 5.2 Nativer Code

Seit Java 22 ist das Laden nativer Bibliotheken eingeschränkt. Für ein Plugin mit genehmigter Berechtigung
`native` schaltet der Editor beim Anlegen des Layers den nativen Zugriff für dessen Module frei
(`ModuleLayer.Controller.enableNativeAccess`). Ohne Genehmigung bleibt er gesperrt; versucht das Plugin es doch,
gilt das als Fehler des Plugins (5.4).

### 5.3 Versionen der Plugin-API

- Die Plugin-API hat eine eigene Version `MAJOR.MINOR`, unabhängig von der des Editors. Diese Spezifikation
  beschreibt **2.0**. 2.0 bricht mit 1.x: `fountainizer-api` enthält nur noch Schnittstellen; Parser-Erweiterungen
  und ihre Zeilentypen baut ein Plugin mit den Buildern, die `Parsing` gibt (9, 13). Plugins für 1.x lädt der
  Editor nicht mehr.
- **Versprochen ab der ersten Version:** Innerhalb einer Hauptversion (1.x) bleibt die API abwärtskompatibel. Neue
  Methoden in Schnittstellen, die Plugins implementieren, kommen nur als `default`-Methoden. Entfernt oder
  inkompatibel geändert wird nur mit einer neuen Hauptversion.
- Ein Plugin mit `api = 1.x` läuft auf jedem Editor mit API `1.y`, `y ≥ x`. Ein Plugin für eine neuere Nebenversion
  oder eine andere Hauptversion wird nicht geladen und in der Verwaltung als „nicht kompatibel“ gezeigt.
- Der Build prüft das mit **japicmp**: Er vergleicht die Plugin-API mit der zuletzt veröffentlichten Version und
  schlägt fehl, wenn eine Änderung inkompatibel ist. (Bis 1.0 veröffentlicht ist, gibt es noch nichts zu
  vergleichen.)
- Die API besteht aus Schnittstellen, Records und Enums und enthält keine JavaFX-Typen (6.3); das Versprechen gilt
  damit für die ganze API. Neue Bausteine kommen mit neuen Nebenversionen.
- `fountainizer-plugin-api-fx` (6.5) hat dieselbe Version und dasselbe Versprechen für seine eigenen Typen. Die
  JavaFX-Version folgt der des Editors; was ein Plugin darin von JavaFX selbst verwendet, ist nicht versprochen.

### 5.4 Fehler in Plugins

- Jeder Aufruf in ein Plugin (Start, Aktionen, Ereignisse, Parser-Erweiterungen …) ist abgesichert: Eine Ausnahme
  wird protokolliert und als Hinweis gezeigt („Das Plugin ‚X‘ hatte einen Fehler: …“), der Editor läuft weiter.
- Scheitert `start`, bleibt das Plugin für diese Sitzung aus; die Verwaltung zeigt „Fehler beim Start“ mit der
  Meldung.
- Eine Parser-Erweiterung, die eine Ausnahme wirft, wird für die Sitzung abgeschaltet; das Skript wird ohne sie
  geparst (wie ohne das Plugin, 9.6), mit Hinweis.
- Plugin-Code läuft nie auf dem JavaFX-Thread (6.2); ein langsames Plugin hält den Editor nicht an. Dauert ein
  Aufruf auf dem Thread eines Plugins auffällig lange (über 1 s), wird das protokolliert, mit dem Namen des
  Plugins; hängt er (über 10 s), zeigt die Verwaltung das beim Plugin.
- Fehler und Hänger in Steckplätzen (6.5) behandelt der Editor eigens: Eine Ausnahme ersetzt nur den Steckplatz,
  ein Hänger des JavaFX-Threads wird dem Plugin zugeordnet.

## 6. Die Plugin-API: Grundlagen

Neues Modul **`fountainizer-plugin-api`** (Packages unter `at.felixb.fountainizer.plugin`). editorUI implementiert
es; Plugins hängen nur davon und von `fountainizer-api` ab.

### 6.1 Lebenszyklus

```java
public interface Plugin {
    void start(PluginContext context);   // alles registrieren
    default void stop() { }              // beim Beenden des Editors: Mikrofon freigeben, Verbindungen schließen
}
```

`PluginContext` gibt Zugang zu allem Weiteren:

| Teil | Abschnitt |
|---|---|
| `info()` – die Angaben aus `fountainizer-plugin.properties` | 4.1 |
| `actions()` | 7.1 |
| `ui()` – Menüs, Toolbar, Kontextmenü, Ansichten, Statusleiste, Einstellungen, Hinweise | 7.2 |
| `scripts()` – die offenen Skripte, auch aus Plugins geöffnete | 8.1, 8.9 |
| `parsing()` – parsen und Parser-Erweiterungen | 8.6, 9 |
| `exports()` – eigene Exportformate | 8.7 |
| `settings()`, `dataDirectory()`, `secrets()` | 8.8 |
| `messages()` – die eigenen Texte des Plugins | 8.8 |
| `background()` – ein `Executor` für lange Arbeit | 6.2 |
| `pluginThread()` – ein `Executor` für den eigenen Thread des Plugins | 6.2 |
| `createVariable(anfang)` – ein eigener beobachtbarer Wert | 6.4 |

Alles, was ein Plugin registriert, gibt eine `Registration` zurück (`AutoCloseable`): Schließen nimmt es wieder
weg. Plugins, die sich nur beim Start registrieren, brauchen das nicht; es erlaubt aber, z. B. eine Ansicht nur bei
bestehender Verbindung zu zeigen.

### 6.2 Threads

- Jedes Plugin hat einen **eigenen Thread**. Alle Aufrufe **vom Editor in das Plugin** – `start`, Aktionen,
  Ereignisse, Umrechnungen von Werten (`map`, 6.4) – kommen dort an, einer nach dem anderen, in der
  Reihenfolge, in der sie entstanden sind. Ein Plugin braucht in sich daher keine Synchronisierung, solange es keine
  eigenen Threads startet. Ausnahme: Parser-Erweiterungen und Markierer (8.5) laufen im Hintergrund, wo geparst wird
  (9.1).
- Plugin-Code läuft **nie auf dem JavaFX-Thread**. Was ein Plugin tut, kann die Oberfläche nicht anhalten. Ist es
  beschäftigt, warten nur seine eigenen Aufrufe, und seine Bausteine zeigen so lange ihren letzten Stand.
- Alle Aufrufe **vom Plugin in den Editor** gehen von jedem Thread aus. Der Editor führt sie selbst auf dem
  JavaFX-Thread aus. Was ein Ergebnis braucht, das erst dort entsteht (z. B. die Antwort in einem Dialog, 7.7), gibt
  ein `CompletableFuture` zurück; der Editor erfüllt es auf dem Thread des Plugins.
- Lesen gibt den Stand, den der Editor zuletzt veröffentlicht hat (8.1). Ändern an Positionen nennt die Version des
  Textes, auf die es sich bezieht (8.2), damit Tippen dazwischen nichts durcheinanderbringt.
- Langes Arbeiten (Erkennung, Netz, Dateien) gehört in `background()` oder eigene Threads, damit der Thread des
  Plugins für Aktionen frei bleibt (z. B. das Loslassen beim Halten-zum-Sprechen).
- Umgekehrt holt `pluginThread()` Arbeit auf den Thread des Plugins, hinter alles, was dort schon wartet. So
  kommen z. B. Nachrichten, die eine Netzwerk-Bibliothek auf ihrem eigenen Thread liefert, der Reihe nach mit den
  Ereignissen des Editors an, und das Plugin braucht keine Sperren.

### 6.3 Grundsatz: Bausteine statt Zugriff auf den Editor

Ein Plugin erweitert den Editor mit den Bausteinen des Frameworks; es greift nicht in den Editor hinein. Das
Framework soll sich sicher anfühlen: Was ein Plugin damit baut, fügt sich in den Editor ein und kann ihn nicht
kaputt machen. Wer mehr will, als die Bausteine hergeben, schlägt einen neuen Baustein vor, der dann allen Plugins
zur Verfügung steht, oder forkt das Projekt.

- **Kein JavaFX im Normalfall.** Die Plugin-API enthält keine JavaFX-Typen. Ein Plugin bekommt keine `Node`, kein
  `Window`, keinen `Dialog`, kein Stylesheet und keinen Zugang zum JavaFX-Thread. Oberfläche beschreibt es mit
  Bausteinen (Texte, Symbole, Aktionen, Stellen, Listen, Formulare, Pegel, Markierungen, Dialoge) und setzt daraus
  eigene Komponenten zusammen, bis hin zu einer Zeichenfläche (7.8); gebaut, angeordnet, eingefärbt und aktuell
  gehalten wird sie vom Editor, im Aussehen des Editors (Palette, Schrift, Zoom). Der Baukasten soll so vollständig
  sein, dass die meisten Plugins damit auskommen.
- **Eigenes JavaFX** ist die Ausnahme: Reicht der Baukasten nicht, baut ein Plugin mit JavaFX in einem Steckplatz,
  den das Framework einbindet, mit der Berechtigung `javafx` (6.5).
- **Keine Klassen des Editors.** Ein Plugin sieht nur `fountainizer-plugin-api`, `fountainizer-api` und das JDK
  (5.1).
- **Durchgesetzt** beim Bauen (4.2) und beim Laden (5.1): Ein Plugin, das ein Modul des Editors verlangt, oder
  JavaFX ohne die Berechtigung `javafx`, wird nicht geladen. Wie in Abschnitt 2 gesagt, schützt das vor Versehen,
  nicht vor Absicht: Wer es ausnutzen will, findet einen Weg (z. B. über Reflection). Das Framework sorgt dafür,
  dass der ehrliche Weg der sichere ist.
- **Nativer Code** bleibt möglich, mit der Berechtigung `native` (4.4, 5.2); eine Spracherkennung ohne Netz braucht
  ihn. Er, eigene JavaFX-Oberfläche (6.5) und Webseiten (7.9) sind die Stellen, an denen sich das Framework nicht
  ganz selbst schützen kann; darum wird für jede vor dem Installieren gefragt.
- **Neue Bausteine** kommen mit neuen Nebenversionen der API (5.3). Fehlt einem Plugin etwas, ist die Antwort ein
  neuer Baustein, kein Zugang zu den Klassen darunter.

### 6.4 Beobachtbare Werte

Wo sich etwas ändern kann, verwendet die API eigene beobachtbare Werte statt JavaFX-Properties:

- `Value<T>`: `get()` und `onChange(listener)`. Der Listener läuft auf dem Thread des Plugins (6.2);
  `onChange` gibt eine `Registration` zurück.
- `Variable<T>`: ein `Value<T>` mit `set(wert)`, von jedem Thread aus. `context.createVariable(anfang)` macht eine
  eigene, z. B. für den Text „verbunden mit 3 Personen“ (7.4).
- Einstellungen (8.8) sind `Variable`n, die der Editor speichert.
- `value.map(wert -> neuerWert)` rechnet einen Wert in einen anderen um, z. B. ein Parser-Ergebnis in den Text
  „1234 Wörter“. Die Umrechnung läuft auf dem Thread des Plugins, jedes Mal, wenn sich der Wert ändert.
- `value.flatMap(wert -> andererValue)` folgt einem Wert, den dieser Wert auswählt, z. B.: Das ausgewählte Skript
  (`scripts().selectedScript()`, 8.1) bestimmt, die Teilnehmer welcher gemeinsamen Sitzung eine Ansicht zeigt.
  Das Ergebnis ändert sich, wenn sich die Auswahl ändert und wenn sich der ausgewählte Wert ändert.

**Drei getrennte Dinge.** Bausteine *zeigen* Werte (Häkchen eines Umschalters, Text, Sichtbarkeit, Einträge einer
Liste) und führen sie bei jeder Änderung selbst nach. Woher ein Wert kommt, ist eine *Quelle*: eine Einstellung,
eine eigene `Variable` oder eine Quelle des Editors wie `scripts().selectedParserResult()` (8.1). Was aus ihm wird,
ist eine *Umrechnung* mit `map`. Kein Baustein kennt Skripte; darum gibt es auch keine Bausteine „aus dem Skript“.

```java
// Quelle: das Parser-Ergebnis des ausgewählten Skripts
Value<Optional<ParserResult>> parsed = context.scripts().selectedParserResult();
// Umrechnung: daraus der Text „1234 Wörter“, ohne Skript leer
Value<String> words = parsed.map(result -> result
        .map(r -> messages.get(MessageKey.STATUS, WordCount.of(r).total()))
        .orElse(""));
// Anzeige: die Leiste unter dem Editor zeigt den Text und folgt ihm
context.ui().addStatusItem(StatusItem.builder("words").showText(words).build());
```

### 6.5 Eigene Komponenten: Steckplätze für JavaFX

Reicht der Baukasten (7.8) nicht, z. B. für ein fertiges JavaFX-Control aus einer Bibliothek (ein Diagramm, ein
Kalender) oder für Darstellung, die schneller sein muss, als die Zeichenfläche es erlaubt, baut ein Plugin eigene
Oberfläche mit JavaFX – aber nur in einem **Steckplatz**, den das Framework einbindet. Das Plugin bekommt kein
Fenster und keine Teile des Editors, nur seinen Steckplatz.

```java
context.ui().addPane(View.builder("waveform")
        .setName(messages.getString("pane.waveform"))
        .fx(slot -> slot.setContent(new WaveformView(slot)))   // FxSlot: Inhalt setzen, Werte verbinden, aufräumen
        .build());
```

- **Wo:** überall, wo eine Komponente stehen kann: Ansichten und Bereiche (7.3), Leiste unter dem Editor (7.4),
  Einstellungstabs (7.5), Dialoge (7.7), und als Teil einer Komponente (`FxComponent.of(slot -> …)`, 7.8).
  `.fx(...)` steht dort an Stelle der Komponente.
- **Voraussetzungen:** die Berechtigung `javafx` (4.4) und das Modul `fountainizer-plugin-api-fx`. Es enthält den
  Steckplatz (`FxSlot`) und die `fx`-Varianten der Builder und reicht `javafx.controls` weiter. Nur ein Plugin mit
  beidem darf JavaFX verlangen (5.1); die übrige Plugin-API bleibt ohne JavaFX.
- **Was das Framework absichert:**
  - *Einbinden:* Der Editor setzt den Steckplatz an seine Stelle. Dort verhält er sich wie ein Baustein: andocken,
    schweben, Platz merken, ausblenden.
  - *Aussehen:* Der Steckplatz hat die Stylesheets und die Palette des Editors. JavaFX-Controls darin sehen von
    selbst aus wie der Editor, auch nach einem Wechsel der Palette.
  - *Lebenszyklus:* je Fenster gebaut; `slot.onDispose(...)` beim Schließen des Fensters oder Ausschalten des
    Plugins, danach entfernt.
  - *Fehler:* Eine Ausnahme aus Code des Plugins (erkannt am Class-Loader seines Layers, 5.1) ersetzt nur diesen
    Steckplatz durch den Hinweis „Das Plugin ‚X‘ hatte einen Fehler“; der Editor läuft weiter.
  - *Hänger:* Ein Wächter merkt, wenn der JavaFX-Thread länger als 2 s steht und dabei Code des Plugins läuft
    (oder JavaScript einer seiner Webseiten, 7.9). Der
    Editor nennt dann das Plugin und bietet an, es auszuschalten: Seine Steckplätze verschwinden, sobald der Thread
    wieder frei ist, und es bleibt auch nach einem Neustart aus.
  - *Threads:* Code im Steckplatz läuft auf dem JavaFX-Thread, der übrige Code des Plugins auf seinem eigenen
    (6.2). Werte kommen über `Value`/`Variable` (6.4) herein: `slot.bind(value, consumer)` ruft den Consumer auf
    dem JavaFX-Thread auf, wenn sich der Wert ändert. Aufrufe in die Plugin-API gehen aus dem Steckplatz wie von
    jedem anderen Thread (6.2).
- **Was es nicht absichert:** Wer eine `Node` hat, kommt über `getScene()` an das ganze Fenster, und Code im
  Steckplatz kann den JavaFX-Thread anhalten; der Wächter erkennt den Schuldigen, stoppen kann er ihn nicht. Das ist
  bekannt und wird beim Installieren so gesagt (4.4).

### 6.6 Namen in der API

- Was etwas tut oder einstellt, heißt mit einem Verb: `setName`, `showText`, `showIn`, `toggleWith`, `addMenu`,
  `createAnchor`, `askForText`. Ereignisse heißen `on…` (`onRun`, `onChange`), Bedingungen `…When`
  (`enabledWhen`, `visibleWhen`).
- Was einen Wert liest, heißt wie der Wert, wie bei Records: `text()`, `settings()`, `selectedParserResult()`.
- Fabriken heißen `of` oder `builder`, oder wie das, was entsteht (`Text.heading`, `Shape.line`,
  `Split.sideBySide`); Kopien mit einer Änderung `with…` (`Item.withDetail`, `Item.withOnSelect`).
- Wahrheitswerte heißen `is…` oder `has…` (`isEditable()`, `hasScript()`), außer bei Records, deren Felder sie
  sind.

## 7. Die Plugin-API: Oberfläche

### 7.1 Aktionen

Eine Aktion ist etwas, das man auslösen kann: über Menü, Toolbar, Kontextmenü oder Tastenkürzel.

```java
Place sounds = context.ui().addMenu("sounds", messages.getString("menu.sounds")); // optional: eigenes Menü

context.actions().register(Action.builder("insertSound")
        .setName(messages.getString("insertSound"))       // Text in Menü und Einstellungen
        .setIcon(SOUND_ICON)                             // optional, für die Toolbar (Icon, siehe unten)
        .setDefaultShortcut(Shortcut.of(Key.G, Modifier.SHORTCUT, Modifier.ALT))   // optional
        .showIn(sounds, Place.TOOLBAR, Place.EDITOR_CONTEXT_MENU)   // ohne Menü: ins Menü „Plugins“
        .enabledWhen(ActionContext::hasScript)
        .onRun(ctx -> ...)
        .build());
```

- **Stellen:** `.showIn(...)` nennt, wo die Aktion erscheint: eingebaute Stellen (`Place.FILE_MENU`, `EDIT_MENU`,
  `VIEW_MENU`, `PLUGINS_MENU`, `TOOLBAR`, `EDITOR_CONTEXT_MENU`, `TAB_CONTEXT_MENU`) und eigene Menüs (7.2). Steht
  die Aktion danach in keinem Menü der Menüleiste, kommt sie ins Menü „Plugins“: Jede Aktion steht so in einem Menü,
  mit ihrem Tastenkürzel daneben.
- **Kennung:** `plugin.<plugin-id>.<action-id>`. Unter dieser Kennung steht das Tastenkürzel in den Einstellungen,
  wie die eingebauten (`saveAs` …).
- **Kürzel als Konstanten:** Ein Tastenkürzel ist kein Text, sondern `Shortcut.of(Key, Modifier...)` mit den
  Enums `Key` (Buchstaben, Ziffern, F1–F12, Eingabe, Escape, Pfeile usw.; nur Tasten, die auf jeder unterstützten
  Tastaturbelegung gleich sind) und `Modifier` (`SHORTCUT` – Strg, auf dem Mac Cmd –, `ALT`, `SHIFT`). Ein
  Tippfehler fällt so beim Kompilieren auf, nicht erst im Editor. Ein Kürzel darf das Tippen nicht stören:
  Buchstaben, Ziffern, Zeichen und Tasten wie Eingabe oder Pfeile brauchen `SHORTCUT` oder `ALT`; nur F1–F12 dürfen
  allein stehen. Sonst wirft `Shortcut.of` eine Ausnahme. In der Einstellungsdatei steht das Kürzel weiter als Text
  wie die eingebauten (`Shortcut+Alt+G`); das rechnet der Editor um.
- **Tastenkürzel** einstellbar im Tab „Tastenkürzel“ (4.13 der editorUI-Spezifikation), in einer eigenen Gruppe je
  Plugin. Kollidiert die Vorgabe eines Plugins mit einem vergebenen Kürzel, bekommt die Aktion keines und es gibt
  einen Hinweis.
- **Symbol:** ein `Icon` aus SVG-Pfaden in den drei Rollen, mit denen der Editor seine eigenen Symbole zeichnet:
  `Icon.of(frame("…"), accent("…"), line("…"))` – Rahmen in der Farbe des Textes, Hervorgehobenes in der Akzentfarbe
  der Palette, Striche als Linien, auf einem Quadrat von 16 px. So passt es zu jeder Palette.
- **Umschalter:** `.toggleWith(Variable<Boolean>)` (6.4) macht die Aktion zu einem Ein/Aus (Häkchen im Menü,
  gedrückter Knopf in der Toolbar), z. B. „Spracheingabe an“; meist eine Einstellung (8.8).
- **Drücken und Loslassen:** `.onPress(...)` und `.onRelease(...)` statt `onRun` für Halten-zum-Sprechen: Das
  Kürzel löst beim Drücken und beim Loslassen aus, Wiederholungen beim Halten nicht.
- **`ActionContext`:** das Skript vorne (falls eines offen ist, 8.1) und sein letztes Parser-Ergebnis
  (`parsedScript()`). Dialoge öffnet der Editor im Fenster vorne (7.7).
- **Eingebaute Aktionen** haben stabile Kennungen (`bold`, `newElement`, `save`, `undo`, `zoomIn` … – die Schlüssel
  der Tastenkürzel). `actions().run("bold")` löst sie im Skript vorne aus, wie ein Klick. Alle eingebauten Aktionen
  sind so erreichbar, auch Datei-Aktionen. Die Liste der Kennungen gehört zur API (ein Enum `BuiltInAction`).

### 7.2 Erweiterbare Stellen

| Stelle | Was ein Plugin hinzufügt |
|---|---|
| **Menüs „Datei“, „Bearbeiten“, „Ansicht“** | Aktionen und Untermenüs, am Ende des Menüs nach einer Trennlinie, in einem Block je Plugin. Die eingebauten Einträge bleiben, wo sie sind. |
| **Eigene Menüs** | `ui().addMenu(id, name)`: ein Menü in der Menüleiste, nach „Ansicht“ und vor „Plugins“. `ui().addSubmenu(id, name, inside)`: ein Untermenü in einem eingebauten oder eigenen Menü oder in einem Kontextmenü. Kennung `plugin.<plugin-id>.<id>`; ein Menü ohne Einträge ist nicht zu sehen. |
| **Menü „Plugins“** | Aktionen, die in keinem anderen Menü der Menüleiste stehen; je Plugin ein Untermenü, wenn es mehr als eine hat. Das Menü erscheint nur, wenn es Einträge hat. |
| **Toolbar** | Aktionen als Knöpfe, in einer eigenen Gruppe am Ende. |
| **Kontextmenü des Editors** | Aktionen. (Der Editor bekommt dafür ein Kontextmenü: Ausschneiden, Kopieren, Einfügen, danach die der Plugins.) |
| **Kontextmenü eines Tabs** | Aktionen, nach „In neues Fenster“ und „Schließen“. |
| **Skript-Details** | eigene Ansichten neben Szenen, Figuren, Notizen (7.3), mit eigenen Komponenten (7.8). |
| **Eigene Bereiche** | andockbar oder schwebend wie die Skript-Details (7.3). |
| **Leiste unter dem Editor** | kleine Anzeigen (7.4). |
| **Einstellungen** | ein eigener Tab (7.5). |
| **Im Text** | Cursor anderer Personen mit Namen (7.6), Markierungen (8.5). |
| **Hinweise und Fortschritt** | 7.7. |
| **Exportdialog** | eigene Formate (8.7). |

Die Vorschau ist nicht erweiterbar (Abschnitt 2).

### 7.3 Ansichten und Bereiche

```java
Value<List<Item>> sounds = context.scripts().selectedParserResult()
        .map(result -> result.map(Sounds::of).orElse(List.of()).stream()
                .map(sound -> Item.of(sound.text()).withDetail(sound.scene()).withLine(sound.line()))
                .toList());
context.ui().addDetailsView(View.builder("sounds")
        .setName(messages.getString("view.sounds"))
        .setIcon(SOUND_ICON)
        .showItems(sounds)
        .build());
context.ui().addPane(...)                            // eigener Bereich, gleiche Form
```

- Eine Ansicht zeigt eine Komponente (7.8), die der Editor in jedem Fenster baut und aktuell hält:
  - `showComponent(Component)` – eine beliebige Komponente aus dem Baukasten,
  - als Abkürzungen für das Häufigste: `showItems(Value<List<Item>>)` für eine Liste, `showForm(Form)` für Felder wie
    im Einstellungstab (7.5),
  - `fx(...)` – eigenes JavaFX in einem Steckplatz (6.5).
- Was vom Skript abhängt, kommt aus der Quelle `scripts().selectedParserResult()` mit `map` (6.4), wie im Beispiel;
  in jedem Fenster steht sie für dessen ausgewähltes Skript (8.1). Eine Liste, die nicht vom Skript abhängt (z. B.
  die Teilnehmer einer Sitzung), kommt aus einer eigenen `Variable`.
- Ein `Item` hat einen Text, optional eine zweite Zeile (`detail`), ein Symbol und eine Farbe (z. B. die einer
  Person): `withDetail`, `withIcon`, `withColor`. Ein Klick springt im Skript zu `withLine(zeile)` oder ruft
  `withOnSelect(...)` auf dem Thread des Plugins auf.
  Rechtsklick zeigt die Aktionen, die das Plugin der Liste gibt (`withItemActions(...)`, mit dem Eintrag im
  `ActionContext`). Aussehen, Filterfeld und Tastatur sind die der eingebauten Listen (Szenen, Figuren, Notizen).
- Eigene Bereiche verhalten sich wie die eingebauten: andocken an jede Seite, schweben, einklappen, Platz merken
  (die Kennung `plugin.<id>.<bereich>` steht im gespeicherten Layout). Fehlt das Plugin später, wird sein Platz im
  Layout übergangen.
- Ein Bereich kann sich zeigen oder verstecken lassen (`PaneHandle.show()`, `hide()`).

### 7.4 Leiste unter dem Editor

`ui().addStatusItem(StatusItem)`: ein kleines Element rechts in der Leiste unter dem Editor (editorUI 4.33), z. B.
„1234 Wörter“, „● hört zu“ mit Pegel oder „verbunden mit 3 Personen“. Der Editor zeigt es in jedem Fenster, hält es
aktuell und blendet es samt seinem Platz aus; das Plugin schreibt dafür keinen JavaFX-Code.

```java
Value<String> words = context.scripts().selectedParserResult()
        .map(result -> result.map(r -> messages.get(MessageKey.STATUS, WordCount.of(r).total())).orElse(""));
context.ui().addStatusItem(StatusItem.builder("words")
        .showText(words)
        .visibleWhen(context.settings().booleanSetting("visible", true))
        .build());
```

- `showText(Value<String>)`: ein Text, z. B. die Wortzahl aus dem ausgewählten Skript (wie oben) oder „verbunden mit
  3 Personen“ aus einer eigenen `Variable` (6.4).
- `showLevel(Value<Double>)`: ein Pegel von 0 bis 1, z. B. die Lautstärke beim Sprechen; zusammen mit einem Text
  ergibt das „● hört zu“ mit Pegel.
- `showComponent(Component)`: statt Text und Pegel eine kleine Komponente aus dem Baukasten (7.8), z. B. ein Symbol
  mit Knopf; `fx(...)` für eigenes JavaFX (6.5).
- `visibleWhen(Value<Boolean>)`: nur sichtbar, solange der Wert wahr ist, z. B. eine Einstellung (8.8).

### 7.5 Einstellungen

`ui().addSettingsTab(name, form)`: ein eigener Tab im Einstellungsdialog, als Formular aus Feldern, die mit
Einstellungen (8.8) verbunden sind.

```java
PluginSettings settings = context.settings();
Variable<Boolean> cloud = settings.booleanSetting("cloud", false);
// mics: ein Value<List<Choice>> mit den Mikrofonen, den das Plugin nachführt; downloadModel: eine Aktion (7.1)
context.ui().addSettingsTab(messages.getString("settings.tab"), Form.builder()
        .add(messages.getString("settings.language"),
                ChoiceField.of(settings.stringSetting("language", "de"), LANGUAGES))
        .add(messages.getString("settings.microphone"),
                ChoiceField.of(settings.stringSetting("microphone", ""), mics))
        .addCheckbox(messages.getString("settings.cloud"), cloud)
        .add(messages.getString("settings.apiKey"), SecretField.of("apiKey").enabledWhen(cloud))
        .add(Button.of(downloadModel))
        .build());
```

- Ein Formular hat Zeilen: `add(beschriftung, baustein)` (links die Beschriftung, rechts das Feld), `add(baustein)`
  (über die ganze Breite), `addCheckbox(text, variable)`, `addHeading(text)`, `addExplanation(text)` (erklärend). Jeder
  Baustein (7.8) kann ein Feld sein; `enabledWhen` und `visibleWhen` am Feld gelten für die ganze Zeile samt
  Beschriftung.

- Der Editor baut den Tab. Die Felder zeigen die Einstellungen und schreiben sie erst bei **OK**; bei **Abbrechen**
  bleibt alles, wie es war – wie bei den eingebauten Tabs.
- Felder: Ein/Aus, Zahl (mit Grenzen), Text, Auswahl (aus einer festen Liste oder einem `Value<List<Choice>>`, z. B.
  den Mikrofonen, die gerade angeschlossen sind), Ordner, Datei, Geheimnis (gespeichert in `secrets()`, 8.8), Knopf
  (löst eine Aktion aus, z. B. „Modell herunterladen“), erklärender Text, Überschrift. Jedes Feld kann von einem
  Wert abhängen (`enabledWhen`, `visibleWhen`), z. B. der API-Schlüssel nur bei einem Cloud-Dienst.
- Ein `Form` ist eine fertige Komponente (7.8). Statt seiner kann ein Tab jede Komponente zeigen
  (`addSettingsTab(name, component)`): Eingaben darin, die mit Einstellungen verbunden sind, hält der Editor
  ebenfalls bis **OK** zurück.
- Dieselben Formulare dienen für Ansichten (7.3) und Dialoge (7.7).

### 7.6 Cursor anderer Personen

`script.addCursor(version, position, name, color)` zeigt einen weiteren Cursor im Text, mit einem Namensschild in
seiner Farbe, z. B. für gemeinsames Bearbeiten (10.2). Die Position bezieht sich auf den Text der genannten Version
(8.3); danach wandert der Cursor beim Tippen, bei fremden Änderungen, beim Scrollen und Zoomen von selbst mit.
`move(version, position)` versetzt ihn, `close()` entfernt ihn. Die Auswahl einer anderen Person ist eine
Markierung an Ankern (8.5).

Eigene Zeichnungen über dem Text gibt es nicht (6.3).

### 7.7 Hinweise und Fortschritt

- `ui().showNotice(level, text)` – ein Hinweis im Fenster vorne (Info, Warnung, Fehler), verschwindet von selbst oder
  per Klick.
- `ui().showProgress(title)` bzw. `showProgress(title, onCancel)` – gibt ein `ProgressHandle` (Text, Anteil 0–1 oder
  unbestimmt, mit `onCancel` abbrechbar; `Progress` heißt schon der Baustein der Fortschrittsanzeige), angezeigt in der
  Leiste unter dem Editor; z. B. für das Herunterladen eines Sprachmodells.
- **Dialoge** baut der Editor aus Bausteinen, im Fenster vorne und in seinem Aussehen: `ui().confirm(text)`
  (Ja/Nein), `ui().askForText(frage, vorgabe)` (ein Text), `ui().showDialog(titel, component)` (eine beliebige
  Komponente, z. B. ein Formular wie in 7.5, mit OK und Abbrechen), `ui().chooseFile(...)` und
  `ui().chooseFolder(...)`. Sie geben ein `CompletableFuture` mit der Antwort zurück (6.2). Dialoge mit eigenem
  JavaFX gehen nur über einen Steckplatz (6.5).

### 7.8 Der Baukasten: eigene Komponenten

Aus den Bausteinen des Baukastens setzt ein Plugin eigene Komponenten zusammen, als gewöhnliche Java-Methoden oder
-Klassen, die eine `Component` zurückgeben. Komponenten lassen sich verschachteln und wiederverwenden. Der Editor
baut sie, zeichnet sie im Aussehen des Editors und hält sie aktuell; das Plugin schreibt keinen JavaFX-Code.

```java
Component participant(Person person) {
    return Row.of(
            Dot.of(person.color()),
            Text.of(person.name()),
            Text.dimmed(person.status()));
}

Component participants(Value<List<Person>> people) {
    return Column.of(
            Text.heading(messages.getString("participants")),
            Dynamic.of(people, list -> Column.of(list.stream().map(this::participant).toList())),
            Button.of(messages.getString("invite"), inviteAction));
}
```

- **Anordnen:** `Column` (untereinander), `Row` (nebeneinander), `Grid` (Raster mit Spalten), `Scroll`
  (scrollbar), `Tabs`, `Section` (aufklappbar, mit Überschrift), `Split` (zwei Teile mit verschiebbarer Grenze:
  `Split.sideBySide`, `Split.aboveEachOther`). Abstände und Ausrichtung in den Stufen des Editors (klein, mittel,
  groß), nicht in Pixeln; was wächst, sagt `grow()`.
- **Anzeigen:** `Text` (normal, Überschrift, gedämpft, Warnung, Fehler; fest oder aus einem `Value<String>`),
  `Icon` (7.1), `Dot` (Farbpunkt), `Image` (aus den Bytes einer Bilddatei, die das Plugin selbst aus seiner JAR
  liest: `Image.of(bytes)`), `Level` (Pegel 0–1), `Progress` (Anteil oder unbestimmt), `Separator`, `Link` (öffnet
  eine Adresse im Browser, mit Rückfrage).
- **Eingeben:** `Button` (mit einer Aktion, 7.1, oder einem Rückruf), `Toggle`, `Checkbox`, `TextField` und
  `TextArea`, `NumberField` (mit Grenzen), `Slider`, `ChoiceField` (fest oder aus einem `Value<List<Choice>>`;
  `Choice` ist ein Eintrag zur Auswahl), `FileField` und `FolderField`. Jedes Eingabefeld ist mit einer `Variable` verbunden (6.4): Es zeigt ihren Wert und
  schreibt jede Eingabe hinein; das Plugin erfährt es über `onChange`.
- **Listen und Tabellen:** `ItemList` (wie 7.3, mit Filterfeld, Klick und Rechtsklick) und `Table` (Spalten mit
  Überschrift, sortierbar, eine Zeile auswählbar), aus einem `Value<List<…>>`.
- **Webseite:** `Web` zeigt HTML mit CSS und JavaScript, z. B. ein Diagramm aus einer Web-Bibliothek oder eine
  vorhandene Weboberfläche (7.9).
- **Zeichenfläche:** `Canvas` für Eigenes, das sich nicht aus Bausteinen zusammensetzen lässt, z. B. eine
  Wellenform beim Diktat oder eine Zeitleiste für Geräusche. Das Plugin beschreibt, was zu sehen ist, als
  `Drawing`: Linien, Rechtecke, Kreise, Pfade (SVG), Text, in Farben der Palette (Rollen aus 4.10 der
  editorUI-Spezifikation) oder eigenen Farben; der Inhalt kommt aus einem `Value<Drawing>` und wird neu gezeichnet,
  wenn er sich ändert (höchstens einmal je Bild). Formen können eine Kennung haben. Maus und Tastatur
  (Klicken, Ziehen, Loslassen, Rad, Tasten, mit Koordinaten in Einheiten der Fläche und der Kennung der Form
  darunter) kommen als Ereignisse auf dem Thread des Plugins an.
- **Ändern:** Jede Eigenschaft (Text, Sichtbarkeit, `enabledWhen`, Farbe, Einträge) kann fest sein oder aus einem
  `Value` kommen; der Editor führt sie nach. Ändert sich der Aufbau selbst, baut
  `Dynamic.of(value, wert -> komponente)` den Teil neu, wenn sich der Wert ändert.
- **Was es nicht gibt:** eigene Stylesheets, Pixelmaße, eigene Schriften, Fenster. Fokus, Tastatur (Tab,
  Eingabetaste, Escape), Zoom der Oberfläche und Farben bei einem Wechsel der Palette erledigt der Editor.
- **Grenzen:** Ereignisse und Änderungen laufen über den Thread des Plugins (6.2); für Darstellung, die schneller
  folgen muss (z. B. Ziehen mit sofortiger Rückmeldung bei sehr vielen Formen), oder für fertige JavaFX-Controls
  gibt es den Steckplatz (6.5), auch als Teil einer Komponente (`FxComponent.of(slot -> …)`).
- Der Baukasten wächst mit neuen Nebenversionen der API (5.3). Was mehrere Plugins brauchen, kommt als neuer
  Baustein dazu.

### 7.9 Webseiten

Ein Plugin kann HTML einbinden, als Baustein `Web` im Baukasten (7.8): überall, wo eine Komponente stehen kann,
z. B. als eigener Bereich. Es braucht dafür die Berechtigung `web` (4.4), aber kein JavaFX.

```java
WebComponent chart = Web.builder("web/chart.html")               // eine Datei aus der JAR des Plugins
        .onMessage(message -> handle(message))                   // vom JavaScript, auf dem Thread des Plugins
        .build();
chart.post("{\"scenes\": 42}");                                  // ans JavaScript, von jedem Thread aus
context.ui().addPane(View.builder("chart").setName(...).showComponent(chart).build());
```

- **Quelle:** eine HTML-Datei aus der JAR des Plugins, mit den Dateien daneben (CSS, JavaScript, Bilder), oder HTML
  als Text. Seiten aus dem Netz (`Web.url(...)`) gehen nur mit der Berechtigung `network`.
- **Brücke:** nur Nachrichten als Text (JSON empfohlen). Im JavaScript `fountainizer.post(text)` und
  `fountainizer.onMessage(fn)`; im Plugin `onMessage(text -> …)` auf dem Thread des Plugins (6.2) und
  `post(text)` von jedem Thread. Java-Objekte kommen nie ins JavaScript.
- **Aussehen:** Der Editor gibt der Seite die Farben der Palette als CSS-Variablen (z. B. `--fz-text`,
  `--fz-background`, `--fz-accent`; die Rollen aus 4.10 der editorUI-Spezifikation) und seine Schrift, und
  aktualisiert sie bei einem Wechsel der Palette. So kann die Seite aussehen wie der Editor.
- **Navigation:** Die Seite bleibt bei den Dateien des Plugins (bzw. ihrer Adresse im Netz). Links woandershin
  öffnet der Editor im Browser, mit Rückfrage. Dateien des Rechners kann die Seite nicht lesen.
- **Grenzen:** Angezeigt wird mit der WebView von JavaFX (WebKit, wie die Vorschau), nicht mit einem aktuellen
  Browser; nicht jede neue Web-Funktion geht. JavaScript läuft dort auf dem JavaFX-Thread: Eine Endlosschleife hält
  den Editor an. Der Wächter (6.5) ordnet das dem Plugin zu; darum die Berechtigung.

## 8. Die Plugin-API: Skripte

### 8.1 Offene Skripte

`scripts()` gibt:

- `all()` – alle offenen Skripte, `focused()` – das Skript vorne (leer, wenn keines offen ist),
- `selectedParserResult()` – das Parser-Ergebnis des ausgewählten Skripts als Quelle für Bausteine (6.4): In einem
  Fenster gezeigt, steht es für das Skript im ausgewählten Tab **dieses** Fensters (jedes Fenster hat sein eigenes);
  mit `get()` außerhalb eines Fensters gelesen, für das Skript vorne. Leer, solange kein Skript offen oder noch nicht
  geparst ist; es ändert sich, wenn der Tab wechselt und wenn das Skript nach einer Änderung neu geparst ist,
- `selectedScript()` – das ausgewählte Skript als Quelle, Fenster für Fenster wie `selectedParserResult()`; mit
  `flatMap` (6.4) führt es zu Werten, die zu einem Skript gehören, z. B. den Teilnehmern seiner Sitzung,
- Ereignisse: geöffnet, geschlossen, Skript vorne gewechselt.

Ein Skript ist ein **`ScriptHandle`**:

| | |
|---|---|
| `id()` | bleibt gleich, solange das Skript offen ist |
| `snapshot()` | Text, Version, Cursor und Auswahl zu einem Zeitpunkt, zusammen gelesen, damit sie zueinander passen; die Version zählt jede Änderung des Textes (8.2) |
| `title()`, `file()` | Titel im Tab; die Datei, falls es eine hat |
| `text()` | der ganze Text, wie im Editor |
| `parsed()` | das letzte Ergebnis des Parsers (`ParserResult`), im Hintergrund geparst; Ereignis `onParsed` |
| `outline()` | Szenen und Figuren als fertige Daten (Name, Takes, Zeilen), wie die Skript-Details sie zeigen |
| `lineAt(position)` | die Zeile des letzten Parser-Ergebnisses an einer Stelle: ihr Typ, auch eigene Typen (9.2); leer, solange die Zeile noch nicht geparst ist |
| `cursor()`, `selection()` | Position des Cursors; Auswahl als `Selection(version, cursor, from, to)`, mit der Version, auf die sich die Positionen beziehen; Ereignis `onSelectionChange`; setzen mit `select(from, to)` |
| `characterDetails()` | die Angaben zu Figuren (Geschlecht, Eigenschaften, Hintergrund, ignorierte Tippfehler) als Daten; ändern mit `setCharacterDetails(...)`, wie im Editor ohne Schritt zum Rückgängigmachen; Ereignis `onCharacterDetailsChange` |
| `scriptOptions()` | die Optionen des Skripts aus dem Block am Ende (Druck, verwendete Plugins), nur lesend; Ereignis `onScriptOptionsChange` |
| `setEditable(boolean)` | nur lesen, z. B. für Zuschauer oder ohne Verbindung; im Tab sichtbar |
| `addCursor(version, position, name, color)` | ein Cursor einer anderen Person (7.6) |
| `isClosed()` | danach sind alle Aufrufe wirkungslos |

Gelesen wird von jedem Thread aus; man bekommt den Stand, den der Editor zuletzt veröffentlicht hat. Ereignisse
kommen auf dem Thread des Plugins (6.2), mit den Daten zum Zeitpunkt des Ereignisses.

### 8.2 Text ändern

- `edit(version, TextEdit...)` – Ersetzungen (von, bis, neuer Text), zusammen **ein Schritt** zum
  Rückgängigmachen, wie die Aktionen der Toolbar. Die Positionen beziehen sich auf den Text der genannten Version
  (aus `snapshot()`, 8.1). Hat sich der Text seitdem geändert, weil der Benutzer dazwischen getippt hat, wird nichts
  geändert und das Ergebnis (`CompletableFuture<Boolean>`) sagt es; das Plugin liest neu und versucht es wieder.
  Optional mit einem Rückruf für Rückgängig und Wiederholen (wie beim Umbenennen von Figuren, `UndoHooks`).
- `insertAtCursor(text)` – ersetzt die Auswahl oder fügt am Cursor ein; der Cursor steht danach dahinter.
- Ein Skript mit `setEditable(false)` (auch durch ein anderes Plugin) lehnt Änderungen ab.

### 8.3 Änderungen, Herkunft und Anker

Für gemeinsames Bearbeiten muss ein Plugin **jede** Änderung genau kennen und fremde Änderungen einspielen können.

- `onChange(listener)` meldet jede Änderung des Textes, in der Reihenfolge, jede genau einmal, als `Change(from,
  removedLength, inserted)` (Positionen im Text vor der Änderung). Die Änderungen eines Schritts kommen zusammen als
  `ChangeSet(version, changes, origin, pluginId)`; `version` ist die Version des Textes danach. Gemeldet wird auf der
  untersten Ebene: Tippen, Einfügen, Toolbar, Umbenennen, Rückgängig, Plugins – alles.
- **Herkunft** (`origin`): `TYPED` (Tastatur, Einfügen, Toolbar, Aktionen des Editors), `UNDO`, `REDO`,
  `PLUGIN` (mit der Kennung des Plugins), `REMOTE` (über `applyRemote`), `LOAD` (Text beim Öffnen ersetzt).
  Damit schickt ein Plugin für gemeinsames Bearbeiten fremde Änderungen nicht als eigene zurück.
- **Versionen bei jeder Position.** Ein Plugin bekommt Änderungen auf seinem eigenen Thread (6.2), also immer ein
  wenig nach dem Editor. Darum nennt jede Position, die ein Plugin dem Editor gibt, die Version, auf die sie sich
  bezieht: `edit` (8.2), `applyRemote`, `createAnchor`, `addCursor` (7.6). Der Editor rechnet sie durch alles,
  was seitdem geschehen ist.
- **Wie weit zurück:** Der Editor hebt seine Änderungen ab der Version auf, die er dem Plugin zuletzt mit `onChange`
  gemeldet hat. Eine ältere Version ist ein Fehler des Plugins und wird abgewiesen. Ruft das Plugin auf seinem
  eigenen Thread auf (z. B. mit Nachrichten aus dem Netz über `pluginThread()`, 6.2), ist die Version, die es kennt,
  immer gültig.
- `applyRemote(version, changes)` – spielt Änderungen von außen ein; gibt ein `CompletableFuture` zurück, das bei
  einer zu alten Version fehlschlägt:
  - sie sind **kein** Schritt zum Rückgängigmachen,
  - Cursor, Auswahl, vorläufiger Text (8.4), Anker, Markierungen und der Verlauf zum Rückgängigmachen werden durch
    sie hindurch verschoben (12.2),
  - sie gehen auch, wenn das Skript nur lesbar ist (`setEditable(false)` gilt für den Benutzer, nicht für das
    Einspielen).
- `replaceAll(text)` – ersetzt den ganzen Text ohne Verlauf (Herkunft `LOAD`), z. B. beim Beitreten zu einer
  gemeinsamen Sitzung.
- **Anker:** `createAnchor(version, position, Gravity)` gibt einen `Anchor`, der mit dem Text wandert; `position()`
  sagt, wo er jetzt steht. `Gravity.LEFT` bleibt vor Text, der genau an seiner Stelle eingefügt wird, `RIGHT` dahinter
  (wie in energa). Wird der Text um den Anker gelöscht, steht er an der Stelle der Löschung. Anker gelten, bis das
  Skript oder der Anker geschlossen wird (`close()`). Anker, Markierungen von Hand und Cursor anderer Personen sind
  `Registration`s: Sie enden mit `close()`, `isClosed()` sagt, ob sie geendet haben.

### 8.4 Vorläufiger Text

Für Diktat: Erkennungen liefern Vermutungen, die sich ändern, bevor ein Satz fertig ist.

```java
Composition c = script.compose();   // am Cursor; ersetzt die Auswahl erst beim Übernehmen
c.update("Anna geht zur");          // vorläufig: anders dargestellt, nicht im Verlauf
c.update("Anna geht zur Tür");
c.commit("Anna geht zur Tür.");     // ein Schritt zum Rückgängigmachen, Herkunft PLUGIN
```

- Vorläufiger Text steht im Editor an der Stelle (Stilklasse `composition`: unterstrichen, gedämpft), wird aber
  **nicht** geparst, nicht gespeichert, nicht gesichert, ist kein Schritt im Verlauf und wird nicht als Änderung
  gemeldet (8.3). Für andere Teile des Editors (Suche, Vorschau, Speichern) gibt es ihn nicht.
- Seine Stelle hängt an einem Anker: Tippt der Benutzer davor oder kommen fremde Änderungen, wandert er mit.
- Es gibt höchstens einen vorläufigen Text je Skript. `compose()` bei bestehendem bricht den alten ab.
- Abbruch: `cancel()`, sowie automatisch, wenn das Skript geschlossen wird oder der Benutzer die Auswahl ändert oder
  in den vorläufigen Text klickt; das Plugin erfährt es (`onCancelled`).

### 8.5 Markierungen

Ein **Markierer** zeichnet Hinweise in den Text, z. B. zu lange Reden oder Wiederholungen.

```java
context.parsing().addMarker((text, parsed) ->
        List.of(new Mark(from, to, MarkStyle.wavy(PaletteRole.WARNING), "Unbekanntes Geräusch")));
```

- Läuft im Hintergrund nach jedem Parsen, mit Text und Ergebnis dieses Parsens. Die Markierungen erscheinen über
  dem Highlighting, wie die Funde der Suche; der Text (`tooltip`) beim Darüberfahren mit der Maus.
- Wie eine Markierung aussieht, wählt das Plugin aus festen Arten (`MarkStyle`: Wellenlinie, Unterstrich,
  Hintergrund) mit einer Rolle der Palette (4.10 der editorUI-Spezifikation) oder einer eigenen Farbe. So passt sie
  zu jeder Palette. Eigene Stylesheets gibt es nicht (6.3).
- Für Markierungen, die nicht aus dem Parsen kommen (z. B. die Auswahl einer anderen Person):
  `script.marks()` – setzen und entfernen von Hand, an Ankern.

### 8.6 Parsen

- `parsing().parse(text)` parst beliebigen Text wie der Editor, im Fountainizer-Dialekt und mit allen aktiven
  Parser-Erweiterungen, z. B. um eine Änderung vorab zu prüfen. Was das Ergebnis außer dem Text bestimmt (etwa die
  Reihenfolge der Figuren), nennt das Skript im Block an seinem Ende. *Geändert 2026-12-16:* `parse(text, options)`
  ist weggefallen, weil der Parser keine `Options` mehr bekommt.
- Parser-Erweiterungen: Abschnitt 9.

### 8.7 Exportformate

```java
context.exports().register(ExportFormat.of("fdx", "Final Draft", "fdx",
        (parsed, options) -> bytes));
```

Erscheint im Exportdialog als weiteres Format mit eigenem Häkchen, wie PDF und HTML. Die vorhandenen Schnittstellen
der Printer (`ByteArrayPrinter`, `StringPrinter`) lassen sich direkt verwenden.

### 8.8 Einstellungen, Daten, Geheimnisse, Texte

- `settings()` – eigene Einstellungen; gespeichert in der Einstellungsdatei des Editors unter `plugin.<id>.`, also
  mit der Sitzung, den Tastenkürzeln usw. `booleanSetting(key, vorgabe)`, `integerSetting`, `stringSetting`
  geben
  eine `Variable` (6.4) mit dem gespeicherten Wert (sonst der Vorgabe), und jede Änderung wird gespeichert. Derselbe
  Schlüssel gibt immer dieselbe `Variable`, so sehen alle Teile des Plugins denselben Wert; ein Umschalter (7.1),
  eine Sichtbarkeit (7.4) oder ein Feld (7.5) bekommt sie direkt:
  `.toggleWith(context.settings().booleanSetting("visible", true))`.
- `dataDirectory()` – `~/.fountainizer/plugin-data/<id>/`, z. B. für Sprachmodelle; bleibt bei Updates.
- `secrets()` – Geheimnisse wie API-Schlüssel und Anmeldedaten, getrennt von den Einstellungen in
  `plugin-data/<id>/secrets.properties`, nur für den Benutzer lesbar (unter Linux und macOS Rechte 600; unter
  Windows im Benutzerprofil). Ein Schlüsselbund des Betriebssystems wird nicht verwendet.
- `messages()` – die Texte des Plugins (`ResourceBundle` aus `messages*.properties` im Wurzelverzeichnis der JAR),
  in der Sprache des Editors.

### 8.9 Dokumente aus Plugins

- `scripts().open(DocumentSource)` öffnet ein Skript, das nicht aus einer Datei kommt: mit Starttext, Titel und
  einem Merkmal im Tab (z. B. ein Symbol „geteilt“ mit Text beim Darüberfahren).
- **Speichern** (Strg+S) fragt die Quelle: Sie kann es selbst erledigen (z. B. „ist schon auf dem Server“) oder
  „Speichern unter“ anbieten lassen. Lokal gespeichert entsteht eine **unabhängige Kopie**: Der Tab bleibt das
  geteilte Skript, die Datei hat damit nichts mehr zu tun.
- Sicherungen (4.7 der editorUI-Spezifikation) laufen auch für solche Skripte, unter einem Schlüssel aus der Quelle.
- Beim Wiederherstellen der Sitzung (editorUI 4.8) fragt der Editor die Quelle, ob sie das Skript wieder öffnen kann
  (z. B. erneut beitreten); sonst wird die letzte Sicherung als ungespeichertes Skript geöffnet.

## 9. Parser-Erweiterungen

Plugins erweitern den Fountain-Parser. Eine Parser-Erweiterung wirkt beim Parsen für Editor, Vorschau und Export
von editorUI. Die Änderungen am Core dafür stehen in Abschnitt 13.

```java
Parsing parsing = context.parsing();
CustomLineType sound = parsing.lineType("sounds.sound", "Geräusch").italic().build();
parsing.addExtension(parsing.extension("sounds")
        .lineType(sound)      // 9.2
        .lineRule(...)        // 9.2, antwortet mit line.match(sound, länge)
        .titlePageField(...)  // 9.3
        .inlineMarkup(...)    // 9.4
        .postProcess(...)     // 9.5
        .build());
```

### 9.1 Reihenfolge und Grenzen

- Parser-Erweiterungen laufen in der Reihenfolge der Plugins (alphabetisch nach `id`), damit das Ergebnis immer
  gleich ist.
- Sie sehen nur Text und Ergebnis, keinen Zustand des Editors; sie laufen im Hintergrund (6.2) und müssen bei
  gleichem Text das gleiche Ergebnis liefern.

### 9.2 Eigene Zeilentypen

Eine Erweiterung erkennt eigene Elemente, z. B. `GERÄUSCH: Tür knarrt` in einem Hörspiel:

- **Erkennen:** eine Regel bekommt die Zeile und ihre Nachbarn (Text der Zeile, Typ und Text der Zeile davor,
  Text der Zeile danach – Kommentarzeilen übersprungen –, ob davor und danach eine Leerzeile steht) und sagt, ob es
  ihr Typ ist, und wie lang das Markup-Zeichen am Anfang ist (z. B. `GERÄUSCH:`). Regeln laufen **vor** den
  eingebauten (dann gewinnt die Regel) oder **statt Handlung** (nur Zeilen, die sonst Handlung wären). Die erste
  Regel, die passt, gewinnt (Reihenfolge 9.1).
- **Dialog:** Eine Zeile eines eigenen Typs **beendet einen Dialogblock**, wie eine Zeile Handlung. Was danach
  folgt, ist kein Dialog mehr, bis wieder eine Figur kommt.
- **Typ:** `CustomLineType` mit Kennung (`<plugin-id>.<name>`), Namen (für Einstellungen und Suche), und wie er
  gedruckt wird: Einrückung links und rechts, Abstand davor und danach, Ausrichtung (wie `PageLayout.Spacing`),
  Großbuchstaben ja/nein, fett/kursiv/unterstrichen, ob das Markup-Zeichen der Zeile (z. B. `GERÄUSCH:`) gedruckt
  wird.
- Im Ergebnis hat die Zeile den Typ `LineType.CUSTOM` und den eigenen Typ (`Line.getCustomType()`), Abschnitt 13.2.
- **Im Editor:** Highlighting (eine Farbe je eigenem Typ aus der Palette des Plugins oder eine vorgegebene
  Palettenrolle), Bildschirm-Layout wie gedruckt (4.11 der editorUI-Spezifikation), Suche nach Elementen (dort 4.30)
  kennt die eigenen Typen.
- **Seitenlayout:** Die Abstände des Typs sind Vorgaben; der Tab „Seite“ (editorUI 4.14) zeigt eigene Typen in einer
  eigenen Gruppe und erlaubt, sie zu ändern, wie die eingebauten.

### 9.3 Eigene Angaben auf der Titelseite

Eine Erweiterung meldet eigene Schlüssel der Titelseite an (z. B. `Sprecher:`), mit Platz auf der gedruckten
Titelseite (links, rechts, mittig – genau die Plätze der eingebauten, die Zeilen stehen also auch in
`Content.getTitlepageLines()` und werden ohne Änderung an den Druckern gedruckt) oder
„nicht drucken“. Der Parser erkennt die Titelseite dann auch, wenn sie mit einem solchen Schlüssel beginnt. Im
Ergebnis stehen sie in `Content.getCustomTitlePageFields()` (13.3). Der Dialog der Skript-Eigenschaften
(editorUI 4.17) zeigt sie als weitere Felder.

### 9.4 Eigenes Markup in der Zeile

Eine Erweiterung meldet ein Markup innerhalb von Zeilen an, durch Anfangs- und Endzeichen (z. B. `{{` und `}}`):

- wie es gedruckt wird: fett, kursiv, unterstrichen, Großbuchstaben, oder gar nicht (dann nur im Editor sichtbar,
  wie ein Kommentar),
- im Ergebnis als Teil des `StylizedText` mit der Kennung des Markups (13.4),
- im Editor eingefärbt; die Zeichen bleiben sichtbar wie alles Markup.

Eingebautes Markup (`*`, `_`, `[[ ]]`, `/* */`) geht vor; ein eigenes darf keines davon verwenden.

### 9.5 Ergebnis nachbearbeiten

Eine Erweiterung bekommt das fertige Ergebnis und darf es **mit wenigen, festen Änderungen** bearbeiten
(`ResultProcessor.process(ParserResult, ResultEditor)`), z. B. um Metadaten zu ergänzen oder Zeilen umzudeuten:

- eine Zeile einem eigenen Typ zuordnen oder zurück zu Handlung (die Zählungen in `MetaData` werden angepasst),
- den Text einer Zeile ändern,
- eigene Angaben ablegen (`putExtra(key, value)`, im Ergebnis unter `MetaData.getExtras()`).

Zeilen zu Figur oder Szenenüberschrift zu machen ist nicht möglich: Das bräuchte die ganze Buchführung über Figuren
und Szenen neu. Ein Ergebnis zu kopieren ist nicht vorgesehen; das Plugin muss die Implementierung des Parsers nicht
kennen. Nachbearbeiten läuft nach allen eingebauten Schritten und nach den Regeln aus 9.2–9.4.

### 9.6 Skripte, die ein fehlendes Plugin brauchen

- Ein Skript nennt die Plugins, deren Syntax es verwendet, im Block am Ende (6.11 der editorUI-Spezifikation):
  `Plugins: at.example.sounds`. Ältere Skripte hatten das als `Fountainizer: …, plugins at.example.sounds` auf der
  Titelseite; der Editor liest es dort und schreibt es beim Speichern in den Block. So wird der Eintrag auch
  gefunden, wenn die Titelseite mit einer Angabe eines fehlenden Plugins beginnt, die ohne das Plugin keine
  Titelseite ergibt. Der Editor trägt das selbst ein, sobald
  eine Parser-Erweiterung im Skript etwas erkannt hat, und nimmt es wieder heraus, wenn nichts mehr davon vorkommt.
- Fehlt beim Öffnen ein genanntes Plugin (nicht installiert oder aus), öffnet sich das Skript trotzdem: Zeilen
  eigener Typen sind dann **Handlung**, eigene Angaben der Titelseite werden nicht gedruckt, eigenes Markup bleibt
  als Text stehen. Über dem Editor steht ein Hinweis: „Dieses Skript verwendet das Plugin ‚at.example.sounds‘, das
  nicht installiert ist. Einige Zeilen werden anders dargestellt.“
- Der Text wird dabei nicht verändert; mit dem Plugin sieht das Skript wieder aus wie vorher.

## 10. Prüfung an zwei Plugins

Das Framework ist vollständig, wenn sich diese beiden Plugins damit bauen lassen. Hier steht, welche Teile sie
nutzen; jede Zeile muss in den Abschnitten 6–9 abgedeckt sein.

### 10.1 Spracheingabe

| Braucht | Durch |
|---|---|
| Mikrofon (`javax.sound.sampled`) | `java.desktop` in der Laufzeitumgebung (12.4); Berechtigung `microphone`; unter macOS `NSMicrophoneUsageDescription` im App-Paket (12.4) |
| Offline-Erkennung mit nativem Code (Vosk, whisper.cpp) | Berechtigung `native` (5.2) |
| Cloud-Dienst | `java.net.http` in der Laufzeitumgebung (12.4), Berechtigung `network`, API-Schlüssel in `secrets()` |
| Sprachmodelle herunterladen und ablegen | `dataDirectory()`, `ui().showProgress(...)` |
| Text erscheint beim Sprechen | vorläufiger Text (8.4) |
| am Cursor einfügen | `compose()` / `insertAtCursor` (8.2) |
| wissen, wo man ist | `lineTypeAt`, `outline()` (8.1) |
| Sprachbefehle („neue Szene“, „fett“, „rückgängig“) | eingebaute Aktionen mit Kennung (7.1) |
| Figurennamen als Hinweis für die Erkennung | `outline()`, `onParsed` |
| Halten zum Sprechen, Dauerzuhören | `onPress`/`onRelease`, Umschalter in der Toolbar (7.1) |
| „● hört zu“, Pegel | Leiste unter dem Editor: Text und Pegel (7.4) |
| Sprache, Mikrofon, Modell, Dienst wählen | eigener Tab in den Einstellungen als Formular, Mikrofone als sich ändernde Auswahl (7.5), `settings()` |
| Wechsel des Tabs beim Sprechen | Ereignis „Skript vorne gewechselt“ (8.1), vorläufiger Text bricht beim Schließen ab (8.4) |
| Erkennung im Hintergrund | `background()` oder eigene Threads; die API geht von jedem Thread aus, ohne den Editor anzuhalten (6.2) |
| Mikrofon freigeben | `stop()` (6.1) |

### 10.2 Gemeinsames Bearbeiten

Über den Server von `fountainizer-service-ui`, als weiterer Client mit dem Protokoll des Browsers, gleichzeitig mit
Browsern. Der Server ist der Master; eine Anmeldung kommt später, zunächst reichen Name und Link.

| Braucht | Durch |
|---|---|
| jede lokale Änderung genau, ohne Echo | `onChange` mit Herkunft (8.3) |
| fremde Änderungen einspielen | `applyRemote` mit Version (8.3); die Version kennt das Plugin aus `onChange` |
| Nachrichten aus dem Netz der Reihe nach, ohne Sperren | `pluginThread()` (6.2) |
| nur eigene Änderungen rückgängig machen | Verlauf nur lokaler Änderungen, durch fremde verschoben (12.2) |
| Startzustand beim Beitreten | `replaceAll` (8.3) |
| Cursor und Auswahl der anderen | Cursor anderer Personen mit Version (7.6), Markierungen an Ankern (8.3, 8.5) |
| eigener Cursor an die anderen | `onSelectionChange` mit Version (8.1) |
| gemeinsames Skript ohne lokale Datei | Dokumente aus Plugins (8.9) |
| Angaben zu Figuren teilen | `characterDetails()` mit Ereignis und Setzen (8.1) |
| lokal speichern = unabhängige Kopie | Dokumente aus Plugins: Speichern geht an das Plugin (8.9) |
| Zuschauer, Verbindung weg | `setEditable(false)` (8.1) |
| Verbindungsstatus | Leiste unter dem Editor (7.4), Hinweise (7.7) |
| Verbindung, Anmeldung | Berechtigung `network`, `java.net.http`, `secrets()` |
| Teilnehmerliste | Ansicht oder Bereich mit `showItems`, Farbe je Person (7.3); je Tab über `selectedScript().flatMap(...)` (6.4, 8.1) |
| Diktat während gemeinsamer Bearbeitung | vorläufiger Text wandert mit fremden Änderungen (8.4) und wird erst beim Übernehmen als Änderung gemeldet |
| Sitzung verlassen | Ereignis „geschlossen“ (8.1), `stop()` |

## 11. Beispiel-Plugin

Als Test der API und als Vorlage für Autoren: **„Geräusche“** für Hörspiele, als eigenes Gradle-Modul
`fountainizer-plugin-example`:

- eigener Zeilentyp: `GERÄUSCH: …` und `MUSIK: …`, eingerückt, kursiv gedruckt (9.2),
- eigene Angabe der Titelseite: `Sprecher:` (9.3),
- eine Ansicht in den Skript-Details: alle Geräusche und Musiken als Liste, mit Sprung zur Zeile (7.3),
- eine Aktion „Geräusch einfügen“ mit Tastenkürzel, in Menü und Toolbar (7.1),
- ein Markierer: Geräusch ohne Beschreibung (8.5),
- ein eigener Tab in den Einstellungen: Präfixe der Zeilen änderbar, als Formular (7.5).

Es wird mit dem Gradle-Plugin gebaut (4.2), genau wie ein Plugin außerhalb des Repositorys, und ist damit
zugleich der Test des Gradle-Plugins. Tests installieren die JAR und prüfen das Ergebnis im Editor.

Die Anleitung für Plugin-Autoren (`docs/plugins/GUIDE.md`, auf Englisch) erklärt das Beispiel Schritt für Schritt, zusammen
mit einer kleinen Wortzahl als erstem Plugin.

## 12. Nötige Änderungen in editorUI

Unabhängig von Plugins, aber Voraussetzung:

### 12.1 Aktionen und Ansichten offen machen

- `EditorAction` bleibt das Enum der eingebauten Aktionen; dazu eine gemeinsame Schnittstelle für eingebaute und
  Plugin-Aktionen. `Shortcuts` speichert nach Kennung; das Format der Einstellungsdatei bleibt gleich.
- Skript-Details, Bereiche, Menüs, Toolbar und Leiste unter dem Editor werden aus Registern aufgebaut; die
  eingebauten tragen sich dort selbst ein.
- Neues Kontextmenü im Editor (Ausschneiden, Kopieren, Einfügen).

### 12.2 Änderungsmodell und eigener Verlauf

- Jede Änderung des Textes läuft über ein Modell mit Herkunft (8.3) und Ankern.
- **Eigener Verlauf zum Rückgängigmachen** statt dem von RichTextFX: Er enthält nur lokale Änderungen und wird
  durch fremde Änderungen hindurch verschoben, wie in CodeMirror. Rückgängig nimmt also die letzte **eigene**
  Änderung zurück, auch wenn danach andere geschrieben haben. Ohne Plugins verhält er sich genau wie heute
  (Zusammenfassen beim Tippen, eigene Schritte für Toolbar und Umbenennen, `UndoHooks`).
- Vorläufiger Text (8.4) als Teil des Editors.

### 12.3 Weiteres

- Die Bausteine der Oberfläche (7): Symbole, Texte und Pegel in der Leiste unter dem Editor, Listen, Formulare,
  Dialoge, Cursor anderer Personen (7.6), Hinweise und Fortschritt (7.7), der Baukasten mit Zeichenfläche (7.8),
  Webseiten mit Nachrichten-Brücke und Palette als CSS-Variablen (7.9).
- Ein Thread je Plugin; Aufrufe in den Editor von jedem Thread aus, Versionen des Textes (6.2, 8.2).
- Steckplätze für JavaFX (6.5): Modul `fountainizer-plugin-api-fx`, Einbinden, Fehler je Steckplatz, Wächter für
  den JavaFX-Thread.
- Tab „Plugins“ in den Einstellungen (4.3), Laden beim Start (5).
- Exportdialog mit Formaten aus Plugins (8.7).
- Highlighting, Bildschirm-Layout, Seitenlayout und Suche für eigene Zeilentypen (9.2) und eigenes Markup (9.4).
- Skript-Eigenschaften mit eigenen Angaben der Titelseite (9.3).
- Hinweis auf fehlende Plugins (9.6).

### 12.4 Laufzeitumgebung und Verpackung

- Eine verpackte Laufzeit (jlink) enthält mindestens `java.desktop`, `java.net.http`, `javafx.web` (7.9) und die Module
  für HTTPS, damit Plugins sich darauf verlassen können. Das gehört zur API (dokumentiert in der API-Beschreibung).
- Das App-Paket für macOS deklariert den Zugriff aufs Mikrofon (`NSMicrophoneUsageDescription`), sonst bekommt kein
  Plugin Ton. Unterstützt werden Linux, Windows und macOS.

## 13. Nötige Änderungen am Core

Nach `CLAUDE.md` ändern diese Punkte den Core und brauchen vorher eine Freigabe. Alle sind abwärtskompatibel:
Ohne Parser-Erweiterungen bleibt jedes Ergebnis und jeder Druck wie heute; simplegui und service-ui ändern sich
nicht. Der Nachweis sind die bestehenden Tests von Parser und Druckern, die unverändert grün bleiben.

Alle Schnittstellen für Erweiterungen liegen in `fountainizer-api`, im neuen Package
`at.felixb.fountainizer.core.api.parser.extension`; `fountainizer-plugin-api` reicht sie mit `requires transitive`
an Plugins weiter. Dort stehen **nur Schnittstellen** und Enums: Builder, Prüfungen und die Ausnahme
`ParserExtensionException` gehören dem Parser (`at.felixb.fountainizer.parser.extension`), der jede Erweiterung
prüft, die er bekommt. Plugins bauen über `Parsing.extension(id)` und `Parsing.lineType(id, name)`; der Editor
setzt diese Builder mit denen des Parsers um. Jeder Punkt wird ein eigener Commit, mit Tests über eine Test-Erweiterung im Parser.

### 13.1 Parser mit Erweiterungen erzeugen (`fountainizer-api`, `fountainizer-parser-fountain`)

- API: `ParserExtension`, eine Schnittstelle: Kennung, Zeilenregeln (13.2), Angaben der Titelseite (13.3),
  Markup (13.4), Nachbearbeitungen (13.5). Den Builder hat der Parser (`ParserExtensionBuilder`).
- `FountainParserFactory` bekommt `create(Options options, List<ParserExtension> extensions)` neben dem
  bestehenden `create(Options)`. Kein `ServiceLoader`: editorUI hängt ohnehin direkt vom Parser ab.
- `FountainParser` hält die Liste (nach Kennung sortiert, 9.1) und gibt sie an die Schritte weiter, die sie
  brauchen. Weil der Parser sie nicht verändert, bleibt Parsen im Hintergrund sicher.

### 13.2 Eigene Zeilentypen (`fountainizer-api`, `fountainizer-parser-fountain`)

- API:
  - `LineType` bekommt den Wert **`CUSTOM`**. `LineType` bleibt ein Enum (`EnumMap`, `switch` und `PageLayout`
    hängen daran); ein zusätzlicher Wert bricht wenig, eine Schnittstelle statt des Enums sehr viel.
  - `Line` bekommt `default Optional<CustomLineType> getCustomType()` (leer für alle eingebauten Typen).
  - `CustomLineType` (Schnittstelle; gleich, wenn alle Werte gleich sind): Kennung, Name, Vorgabe-`Spacing`, Großbuchstaben, fett/kursiv/unterstrichen,
    Markup-Zeichen drucken ja/nein.
  - `LineRule`: `Optional<Match> test(LineContext)` und eine Stelle `BEFORE_BUILTIN` oder `INSTEAD_OF_ACTION`.
    `LineContext` enthält, was 9.2 nennt, und gibt mit `match(type, länge)` die Antwort; `Match` enthält den Typ und
    die Länge des Markup-Zeichens.
  - `MetaData` bekommt `default Map<String, Integer> getCustomCounts()` (Anzahl je eigenem Typ).
- Parser:
  - `LineClassifier.getType` fragt die Regeln `BEFORE_BUILTIN` gleich nach der Prüfung auf `EMPTY`, die Regeln
    `INSTEAD_OF_ACTION` unmittelbar vor `return LineType.ACTION`.
  - `ParserLine` bekommt das Feld für den eigenen Typ.
  - `Formatter` setzt den Druck des Typs gleich im Text um: Markup-Zeichen entfernen, Großbuchstaben, Hervorhebung
    in den Teilen des `StylizedText`. Drucker brauchen vom Typ dann nur noch Abstände und Ausrichtung.
  - `continuesDialogueBlock` bleibt, wie es ist: Eine eigene Zeile beendet den Dialogblock (9.2).
- `PageLayout`: Das Record bekommt eine vierte Komponente `Map<String, Spacing> customSpacings` (leer als Vorgabe);
  der bisherige Konstruktor mit drei Komponenten bleibt. Neu: `spacing(Line)` (eingebaut oder eigen, sonst die
  Vorgabe des Typs) und `withCustomSpacing(id, spacing)`.
- Bestehende `switch`-Anweisungen über `LineType` im Core bekommen einen Zweig für `CUSTOM`.

### 13.3 Eigene Angaben der Titelseite (`fountainizer-api`, `fountainizer-parser-fountain`)

- API: `TitlePageField` mit `key()` und `place()`, `Place` = `LEFT`, `RIGHT`, `CENTERED`, `HIDDEN`. Die drei sichtbaren Plätze
  entsprechen `TITLEPAGE_LEFT`, `TITLEPAGE_RIGHT` und `TITLEPAGE_CENTERED`.
- `TitleParser` nimmt die Schlüssel der Erweiterungen zu seinen festen hinzu, auch bei der Prüfung der ersten
  Zeile. Die Zeilen landen wie die eingebauten in `getTitlepageLines()`; **die Drucker ändern sich dafür nicht**.
- `Content` bekommt `default Map<String, List<Line>> getCustomTitlePageFields()` (leer ohne Erweiterungen), nach
  Schlüssel, für den Dialog im Editor.

### 13.4 Eigenes Markup in der Zeile (`fountainizer-api`, `fountainizer-parser-fountain`)

- API: `InlineMarkup` mit `id()`, `open()`, `close()`, `style()`, `style` = fett, kursiv, unterstrichen,
  Großbuchstaben, verborgen. Der Parser lehnt Zeichen ab, die mit `*`, `_`, `[[` oder `/*` kollidieren.
- `EmphasizedText.parse`: zuerst die eigenen Bereiche im Rohtext finden, dann Hervorhebungen wie bisher über den
  ganzen Text paaren, zuletzt die Teile an den Grenzen der eigenen Bereiche teilen. So geht beides:
  `*{{x}}*` und `{{*x*}}`.
- `StylizedTextPart` bekommt `default Optional<String> getMarkupId()`. Der Stil wird in die bestehenden Merkmale des
  Teils geschrieben; „verborgen“ wird `isComment() = true`, was die Drucker schon heute überspringen. **Die Drucker
  ändern sich dafür nicht.**

### 13.5 Ergebnis nachbearbeiten (`fountainizer-api`, `fountainizer-parser-fountain`)

- API: `ResultProcessor` mit `process(ParserResult, ResultEditor)`. `ResultEditor` bietet nur:
  `retype(line, CustomLineType, markerLength)` bzw. zurück zu `ACTION` (Zählungen werden angepasst), `setText(line, text)`,
  `putExtra(key, value)`.
- `MetaData` bekommt `default Map<String, Object> getExtras()` (leer ohne Erweiterungen).
- Kein Kopieren von Ergebnissen: Die Zeilen sind über `prev`/`next` verkettet und die Zählungen hängen an den Typen.
- Die Nachbearbeitungen laufen als letzter `Pass` der `Pipeline`, nach `BodyParser`.

### 13.6 Drucken eigener Typen (`fountainizer-printer-pdf`, `fountainizer-printer-html`)

Nur für eigene Zeilentypen; Titelseite (13.3) und Markup (13.4) brauchen nichts.

- PDF: `LineTypeMarginDecorator` bekommt einen Zweig für `CUSTOM` (der `switch` ist vollständig, der Compiler
  verlangt ihn). `PdfLineWrapper`/`Paragraph` nehmen Abstände und Ausrichtung für `CUSTOM` aus
  `pageLayout.spacing(line)`. `StandardPager` behandelt eigene Zeilen beim Umbrechen wie Handlung.
- HTML: Heute fällt ein unbekannter Typ auf `default -> null` und würde nicht gedruckt. Neu ist `case CUSTOM` mit
  `<p class="custom custom-<id>">` und Abständen aus dem Seitenlayout (`HtmlPageLayout`).
- Außerhalb des Core: Der JSON-Drucker gibt zusätzlich die Kennung des eigenen Typs aus.

### 13.7 Die Liste der Plugins im Skript

Keine Änderung am Core nötig: `TitleParser` kennt den Schlüssel `fountainizer` schon und druckt ihn nicht. Die
Option `plugins …` (9.6) liest und schreibt nur editorUI.

## 14. Reihenfolge der Umsetzung

Die Reihenfolge, die Phasen und was am Ende jeder Phase funktionieren muss, stehen im Projektplan
`docs/plugins/PLAN.md`.

## 15. Offene Fragen

- **Protokoll für gemeinsames Bearbeiten** (zu entscheiden im eigenen Projekt, 2): Spricht das Plugin wie die
  Browser das Protokoll von `@codemirror/collab`, oder schickt es CRDT-Operationen von energa?
  - *CodeMirror:* Keine Änderung an Server und energa. Das Plugin verschiebt seine unbestätigten Änderungen selbst
    über fremde hinweg; dafür bekäme `ChangeSet` Rechenhilfen (`mapThrough`, `compose`, `mapPosition`).
  - *energa:* Das Plugin hält eine energa-Kopie des Textes, gespeist aus `onChange`; Operationen sind kommutativ,
    es gibt kein Ablehnen und kein Umrechnen, Wiederverbinden ist einfach. Der Server bekommt ein zweites Protokoll
    neben dem der Browser und übersetzt. energa bräuchte dafür: Änderungsereignisse mit Stelle und Text (heute nur
    `INSERT`/`DELETE`), die Behebung des Fehlers in `findNodeByPosition` (zählt gelöschte Knoten mit), ein Format
    für einzelne Operationen, schnelleren Zugriff auf sichtbare Stellen (heute wird die Liste bei jedem Aufruf
    kopiert), besser Operationen für ganze Textstücke statt je Zeichen.
  - Die Plugin-API ist für beides gleich und kennt energa nicht; ein Plugin bringt energa als eigene Bibliothek
    mit.
