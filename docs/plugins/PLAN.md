# Plugin-Framework – Projektplan

Status: Entwurf (2026-12-10). Grundlage ist die Spezifikation `docs/plugins/SPEC.md`; Abschnittsnummern wie „12.1“
beziehen sich auf sie. Der Plan legt fest, **in welcher Reihenfolge** gebaut wird, was am Ende jeder Phase
funktioniert und woran wir es prüfen. Er ersetzt die grobe Reihenfolge in Abschnitt 14 der Spezifikation.

## 1. Leitlinien für den Ablauf

- **Früh ein echtes Plugin im Editor.** Statt erst alle Voraussetzungen fertig zu bauen, läuft das kleinste
  sinnvolle Plugin (die Wortzahl aus dem Dummy) so früh wie möglich im echten Editor (Phase 2). Ab dann prüft jede
  Phase ihre Teile an einem Plugin, das wirklich geladen wird, und Fehler im Entwurf der API fallen auf, solange
  sie noch billig zu ändern sind.
- **Das Riskanteste nicht zuletzt.** Der eigene Verlauf zum Rückgängigmachen (12.2) ist der größte und
  heikelste Umbau. Er kommt, sobald die Plugin-Grundlagen stehen (Phase 4), und nicht erst am Ende.
- **Jede Phase lässt den Editor ohne Plugins unverändert.** Wer keine Plugins hat, merkt von keiner Phase etwas.
  Das ist das wichtigste Abnahmekriterium jeder Phase.
- **Jede Phase ist ein eigener Branch** von `master` (`feature/plugin-<thema>`, siehe `CLAUDE.md`), endet mit
  Tests, einem Test durch Felix in der Oberfläche und dem Merge nach `master`. Phasen, die einander nicht brauchen,
  können sich überlappen.
- **Core nur mit Freigabe.** Die Änderungen am Core (13) sind grundsätzlich freigegeben; jeder Punkt wird trotzdem
  vor dem Commit gezeigt (`CLAUDE.md`).
- **Die API ist erst mit Phase 9 eingefroren.** Bis dahin darf sie sich ändern, wenn ein Plugin zeigt, dass etwas
  nicht passt. Ab 1.0 gilt das Versprechen aus 5.3.

## 2. Phasen im Überblick

| Phase | Inhalt | Spezifikation | Ergebnis | Größe |
|---|---|---|---|---|
| 0 | Vorbereitung | – | Spezifikation und Plan auf `master` | klein |
| 1 | editorUI offen machen: Register | 12.1 | Menüs, Toolbar, Leisten, Ansichten aus Registern; neues Kontextmenü | mittel |
| 2 | Durchstich: API-Grundgerüst, Laden, Gradle-Plugin | 4, 5, 6, 7.1, 7.4, 8.8 | **Die Wortzahl läuft im Editor** | groß |
| 3 | Bausteine der Oberfläche | 7.2–7.8 (ohne Zeichenfläche) | Ansichten, Bereiche, Formulare, Einstellungstabs, Dialoge, Baukasten | groß |
| 4 | Änderungsmodell und eigener Verlauf | 12.2, 8.1–8.4 | Plugins ändern Text sicher; Rückgängig nur eigener Änderungen | sehr groß |
| 5 | Core: Parser-Erweiterungen | 13 | Parser und Drucker kennen eigene Zeilentypen, Titelseite, Markup | groß |
| 6 | Parser-Erweiterungen im Editor | 9, 8.5–8.7, 8.9 | Highlighting, Seitenlayout, Suche, Markierungen, Exporte | groß |
| 7 | Zeichenfläche, Webseiten, Steckplätze | 7.8, 7.9, 6.5 | eigene Darstellung mit und ohne JavaFX | mittel |
| 8 | Beispiel-Plugin „Geräusche“ | 11 | Vorlage für Autoren, Test des Gradle-Plugins | mittel |
| 9 | Prüfung und API 1.0 | 10, 5.3 | Lücken geschlossen, API eingefroren, Doku für Autoren | mittel |

Abhängigkeiten:

```
0 ─▶ 1 ─▶ 2 ─▶ 3 ─▶ 7 ─┐
          │    │        ├─▶ 8 ─▶ 9
          │    └─▶ 4 ───┤
          │             │
     5 ───┴────▶ 6 ─────┘        (5 läuft früh nebenher: ab 0, gleichzeitig mit 1 und 2)
```

## 3. Die Phasen im Einzelnen

### Phase 0 – Vorbereitung

- Spezifikation und Plan nach `master` mergen (nur `docs/`).
- Der Dummy mit der Wortzahl bleibt ein **eigenes Repository** (`fountainizer-plugin-dummy`), wie ein Plugin eines
  fremden Autors. In Phase 2 wird er auf die echten Module umgestellt (aus `mavenLocal()`); die Attrappen
  (`stub-api/`, `buildSrc/`) fallen dann weg.

**Fertig, wenn:** `master` enthält Spezifikation und Plan.

### Phase 1 – editorUI offen machen (12.1)

Ohne Plugins, reiner Umbau von editorUI. Heute sind Menüs, Toolbar, Leiste unter dem Editor (editorUI 4.33) und
Skript-Details fest verdrahtet (`EditorWindow`, `EditorAction`, `ScriptDetailsPane`).

1. Gemeinsame Schnittstelle für Aktionen; `EditorAction` bleibt das Enum der eingebauten. `Shortcuts` speichert nach
   Kennung, die Einstellungsdatei bleibt gleich (`ShortcutsTest`, `EditorSettingsTest` bleiben grün).
2. Register für Menüs (mit Untermenüs und Blöcken je Herkunft), Toolbar, Leiste unter dem Editor, Skript-Details
   und Bereiche. Die eingebauten Teile tragen sich selbst ein; Reihenfolge und Aussehen bleiben genau wie heute.
3. Neues Kontextmenü im Editor (Ausschneiden, Kopieren, Einfügen) und ein erweiterbares Kontextmenü der Tabs.

**Fertig, wenn:** Der Editor sieht aus und verhält sich wie vorher (Test durch Felix: alle Menüs, Kürzel,
Toolbar, Leisten, Ansichten); neue Tests für die Register; das Kontextmenü im Editor ist da.

### Phase 2 – Durchstich: das erste Plugin im Editor

Ziel: Die Wortzahl aus dem Dummy läuft unverändert im echten Editor. Gebaut wird nur, was sie braucht, aber
vollständig und so, wie es bleiben soll.

1. Modul `fountainizer-plugin-api` mit den Grundlagen: `Plugin`, `PluginContext`, `Registration`, `Value`,
   `Variable` mit `map` (6.4), `PluginSettings` (8.8), `messages()`, `Actions` mit `Action`, `Place`, `Shortcut`
   (7.1), `StatusItem` (7.4), `ui().showNotice` (7.7), `Scripts.selectedParserResult()` (8.1).
2. **Thread je Plugin** (6.2): Aufrufe ins Plugin auf seinem Thread, Aufrufe in den Editor von jedem Thread,
   `pluginThread()` und `background()`.
   Das ist die Grundlage für alles Weitere und wird gleich hier richtig gebaut, mit Tests.
3. **Laden** (5): Plugins aus `~/.fountainizer/plugins/`, je Plugin ein `ModuleLayer`, Prüfung der `requires`
   (kein Modul des Editors, JavaFX nur mit `javafx`), Fehler in Plugins abfangen (5.4).
4. **Verwaltung** (4.3, 4.4): Tab „Plugins“, Installieren aus Datei mit Prüfsumme, Berechtigungen, Ein/Aus,
   Entfernen, „Jetzt neu starten“.
5. **Gradle-Plugin** (4.2) als eingebundener Build `fountainizer-gradle-plugin`, mit `checkFountainizerPlugin` und
   `runFountainizer`; `publishToMavenLocal` für API, `fountainizer-api`, Editor und Gradle-Plugin.
6. japicmp im Build vorbereiten (greift erst ab 1.0, 5.3).

**Fertig, wenn:** Die Wortzahl wird mit `./gradlew build` gebaut, über die Verwaltung installiert, zeigt die Zahl
unter dem Editor, folgt dem Tab und dem Tippen, lässt sich mit Strg+Alt+W und im Menü „Ansicht“ umschalten, merkt
sich das über einen Neustart, und „Wortzahl im Detail“ zeigt den Hinweis. Ein Plugin mit `requires javafx.controls`
ohne Berechtigung wird abgewiesen. Ein Plugin, das in `start` eine Ausnahme wirft, legt den Editor nicht lahm.

**Risiken:** `ModuleLayer` mit JavaFX im Eltern-Layer; Klassenladen der Plugin-Bibliotheken (`META-INF/lib/`);
Thread je Plugin und das Nachführen der Werte ohne Flackern. Darum zuerst ein Durchstich ohne Verwaltung (Plugin
von Hand in den Ordner legen), dann der Rest.

### Phase 3 – Bausteine der Oberfläche (7)

1. Menüs und Stellen vollständig (7.1, 7.2): eigene Menüs und Untermenüs, Kontextmenüs, Symbole (`Icon`),
   `onPress`/`onRelease`, eingebaute Aktionen auslösen (`BuiltInAction`).
2. Baukasten (7.8) ohne Zeichenfläche: Anordnen, Anzeigen, Eingeben, `ItemList`, `Table`, `Dynamic`; der Editor
   baut daraus JavaFX im Aussehen des Editors.
3. Ansichten in den Skript-Details und eigene Bereiche (7.3), Formulare und Einstellungstabs mit OK/Abbrechen
   (7.5), Dialoge (7.7), Fortschritt (7.7), Geheimnisse und Datenordner (8.8).

**Fertig, wenn:** Ein Test-Plugin zeigt jede Art von Baustein einmal (eine „Galerie“; ein Werkzeug für die
Entwicklung, nicht im Repository), in heller und dunkler Palette und bei Zoom; Felix hat sie
durchgesehen. Die Wortzahl bekommt testweise einen Einstellungstab.

### Phase 4 – Änderungsmodell und eigener Verlauf (12.2, 8.1–8.4)

Der größte Umbau. Heute ändert jede Stelle `CodeArea` direkt, und Rückgängig macht der `UndoManager` von
RichTextFX (mit `UndoHooks`). In Schritten, jeder für sich getestet und ohne Plugins unverändert im Verhalten:

1. **Änderungsmodell:** Jede Änderung läuft über eine Stelle, mit Herkunft (`TYPED`, `UNDO`, `PLUGIN` …) und
   Version (8.2, 8.3); `onChange` meldet jede genau einmal, mit der Version danach. Der Editor hebt je Plugin die
   Änderungen ab dessen zuletzt gemeldeter Version auf, um Positionen mit älterer Version umzurechnen.
2. **Anker** (8.3), die mit dem Text wandern.
3. **Eigener Verlauf** statt des `UndoManager`: Zusammenfassen beim Tippen, eigene Schritte für Toolbar und
   Umbenennen, `UndoHooks` – alles wie heute. Das ist der heikelste Schritt; vorher werden die heutigen Abläufe
   (Tippen, Einfügen, Toolbar, Umbenennen von Figuren, Suchen und Ersetzen) als Tests festgehalten.
4. **Fremde Änderungen** (`applyRemote` mit Version): Verlauf, Cursor, Auswahl und Anker werden hindurch
   verschoben; Rückgängig nimmt nur eigene Änderungen zurück.
5. **Text ändern aus Plugins** (`edit` mit Version, `insertAtCursor`, `snapshot`), **vorläufiger Text** (8.4) und
   **Cursor anderer Personen** (7.6).

**Fertig, wenn:** Ohne Plugins verhält sich Rückgängig/Wiederholen genau wie vorher (Felix testet gezielt die
Abläufe aus Schritt 3); ein Test-Plugin spielt fremde Änderungen ein, während getippt wird, und Rückgängig nimmt
nur die eigenen zurück; ein Test-Plugin schreibt vorläufigen Text, der beim Tippen davor mitwandert.

**Risiken:** Abweichungen im Zusammenfassen beim Tippen, die man erst beim Arbeiten merkt; Zusammenspiel mit
RichTextFX (Stile, Faltungen, Cursor). Darum die Tests vor dem Umbau.

### Phase 5 – Core: Parser-Erweiterungen (13)

Unabhängig von den Phasen 1–4 und darum **früh, nebenher**: Sie beginnt nach Phase 0, auf eigenem Branch,
gleichzeitig mit den Phasen 1 und 2, und ist vor Phase 6 fertig. So fallen Probleme im Core früh auf, und Phase 6
muss nicht warten. Ein Commit je Punkt, jeder vorher gezeigt:
13.1 Parser mit Erweiterungen erzeugen, 13.2 eigene Zeilentypen, 13.3 Titelseite, 13.4 Markup, 13.5 Nachbearbeiten,
13.6 Drucken eigener Typen.

**Fertig, wenn:** Alle bestehenden Tests von Parser und Druckern sind unverändert grün (die Golden-Tests ohne
neuen Diff); eine Test-Erweiterung im Parser deckt jeden Punkt ab; simplegui und service-ui sind unverändert.

### Phase 6 – Parser-Erweiterungen im Editor (9, 8.5–8.7, 8.9)

1. Parser-Erweiterungen aus Plugins sammeln und beim Parsen im Editor, in der Vorschau und beim Export verwenden.
2. Eigene Zeilentypen im Editor: Highlighting, Bildschirm-Layout, Seitenlayout im Tab „Seite“, Suche nach
   Elementen (9.2); Titelseite im Dialog der Skript-Eigenschaften (9.3); Markup (9.4).
3. Fehlende Plugins: Eintrag `plugins …` im Skript und Hinweis (9.6).
4. Markierer und Markierungen (8.5), Exportformate (8.7), Dokumente aus Plugins (8.9).

**Fertig, wenn:** Ein Test-Plugin mit eigenem Zeilentyp wirkt im Editor, in der Vorschau, im PDF und im HTML; ohne
das Plugin öffnet sich dasselbe Skript mit Hinweis und unverändertem Text.

### Phase 7 – Zeichenfläche, Webseiten, Steckplätze (7.8, 7.9, 6.5)

1. Zeichenfläche (`Canvas`, `Drawing`, Maus und Tastatur).
2. Webseiten (`Web`) mit Nachrichten-Brücke, Palette als CSS-Variablen, Berechtigung `web`.
3. Modul `fountainizer-plugin-api-fx` mit `FxSlot`, Fehler je Steckplatz und dem Wächter für den JavaFX-Thread.

**Fertig, wenn:** Die Galerie aus Phase 3 hat eine Wellenform auf der Zeichenfläche, eine Webseite und einen
Steckplatz; eine Endlosschleife im Steckplatz und im JavaScript wird erkannt und dem Plugin zugeordnet.

### Phase 8 – Beispiel-Plugin „Geräusche“ (11)

Gebaut mit dem Gradle-Plugin wie ein Plugin außerhalb des Repositorys; es nutzt eigenen Zeilentyp, Titelseite,
eine Liste in den Skript-Details, eine Aktion mit Kürzel, einen Markierer und einen Einstellungstab.

**Fertig, wenn:** Es baut, installiert sich über die Verwaltung und funktioniert; Tests installieren die JAR und
prüfen das Ergebnis im Editor. Es ist so kommentiert, dass ein Autor es als Vorlage nimmt.

### Phase 9 – Prüfung und API 1.0 (10, 5.3)

1. Spracheingabe (10.1) und gemeinsames Bearbeiten (10.2) Zeile für Zeile gegen die fertige API durchgehen, am
   besten mit je einem kleinen Prototyp-Plugin für die heiklen Teile (Mikrofon und vorläufiger Text; fremde
   Änderungen und Cursor anderer Personen). Was fehlt, kommt jetzt dazu.
2. Durchsicht der ganzen API auf Namen (6.6), Javadoc und Beispiele.
3. Eine Anleitung für Plugin-Autoren (`docs/plugins/`), auf Deutsch, mit der Wortzahl und den Geräuschen als
   Beispiele.
4. API 1.0 veröffentlichen (im Nexus, `https://nx.felixb.at/repository/fountainizer/`); ab jetzt prüft japicmp: `pluginApiBaseline=1.0.0` in
   `gradle.properties` setzen. Dann prüft `check` mit `checkApiBinaryCompatibility` die ganze API (ohne
   `internal`) und mit `checkApiForPlugins` die Schnittstellen, die Plugins selbst implementieren (`Plugin`,
   `Registration`; kommt eine dazu, gehört sie in `classIncludes`).

**Fertig, wenn:** Jede Zeile in 10.1 und 10.2 ist abgedeckt, die Anleitung ist da, die API trägt die Version 1.0.

**Abgeschlossen** am 13. 12. 2026: Version 1.0.0 von API, Plugin-API, Editor und Gradle-Plugin liegt im Nexus,
`pluginApiBaseline=1.0.0` ist gesetzt, weiter geht es mit 1.1.0-SNAPSHOT. Damit sind alle Phasen fertig.

## 4. Danach

Spracheingabe und gemeinsames Bearbeiten werden eigene Projekte mit eigener Spezifikation (Abschnitt 2 der
Spezifikation). Maven Central kann später dazukommen, ohne dass sich an Plugins etwas ändert (4.2).

## 5. Offene Entscheidungen

- **Protokoll für gemeinsames Bearbeiten** (CodeMirror oder energa): erst im eigenen Projekt, siehe Spezifikation 15.
  Für den Plan heißt das nur: Phase 9 prüft beide Wege gegen die API.

Entschieden (2026-12-10): Der Dummy bleibt ein eigenes Repository; die Galerie ist ein Werkzeug für die Entwicklung,
nicht im Repository; der Core-Teil (Phase 5) läuft früh nebenher.
