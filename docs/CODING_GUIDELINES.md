# Fountainizer – Coding Guidelines

Status: abgestimmt (2026-12-06), ergänzt um 4.1, 4.2 und 8.1 (2026-12-09). Änderungen gemeinsam.

Diese Regeln beschreiben, wie im Projekt gearbeitet wird. Sie sind aus dem bestehenden Code abgeleitet; wo der
Code noch uneinheitlich ist, legen sie fest, wie es **ab jetzt** gemacht wird.

## 0. Grundsätze

Diese drei Grundsätze gehen allen anderen Regeln vor.

### 0.1 Selbsterklärender Code

Der Code soll so geschrieben sein, dass ein **menschlicher Leser ihn ohne Vorwissen nachvollziehen und warten
kann**.

- Namen sagen, was etwas ist oder tut (`previousSpeaker`, `placeholderName`), keine Abkürzungen wie `pObj`,
  `cPager`, `l`. Ausnahme: kurze Lambdas und Schleifenvariablen.
- Kleine Methoden mit einer Aufgabe. Wird eine Methode lang, werden Teile zu Methoden mit sprechendem Namen.
- Bedingungen mit Bedeutung bekommen einen Namen: `boolean textFollows = …` statt eines langen Ausdrucks im `if`.
- Keine magischen Zahlen: `BACKUP_INTERVAL = Duration.ofSeconds(5)` statt `5000` mitten im Code.
- Lieber geradlinig als clever. Ein Leser soll den Ablauf von oben nach unten verfolgen können.

### 0.2 Kein doppelter Code

Was zusammengelegt werden kann, wird zusammengelegt.

- Gleiche oder fast gleiche Abläufe werden zu einer Methode oder Komponente. Beispiel aus dem Bestand:
  `PdfPrinter.printToBytes` und `printToFile` bauen das Dokument identisch auf; der gemeinsame Teil gehört in
  eine Methode.
- Gleiche Konstanten, Patterns und Texte gibt es nur an einer Stelle.
- Findet man beim Arbeiten Duplikate, werden sie zusammengelegt. Im Core vorher fragen (siehe `CLAUDE.md`),
  und als eigener Commit, getrennt von der eigentlichen Änderung.

### 0.3 Komponenten statt Vererbung

Lieber eine **Komponente** als eine Subklasse (Komposition vor Vererbung).

- Verhalten wird geteilt, indem eine Klasse eine andere **benutzt** (als Feld, über den Konstruktor übergeben),
  nicht indem sie von ihr erbt.
- Für austauschbares Verhalten ein kleines **Interface** mit einer Aufgabe, keine abstrakte Basisklasse.
- Keine Klassenhierarchien, nur um Code zu teilen. Vererbung nur, wo ein Framework sie verlangt
  (z. B. JavaFX-Controls, `TextWebSocketHandler`).
- Beispiel editorUI: Ein Tab *besteht aus* Editor, Vorschau und Backup-Komponente; er erbt von keinem davon.
- Bestehende Hierarchien (`AbstractPager`, `Options` mit `PdfOptions`/`HtmlOptions`, `Pass`) bleiben vorerst.
  Sie werden nicht nebenbei umgebaut; im Core nur nach Absprache.

## 1. Sprache

- **Code auf Englisch:** Bezeichner, Kommentare, Javadoc, Log- und Fehlermeldungen im Code.
- **Deutsch:** Commit-Messages, Specs und Projektdokumentation (`docs/`).
- **Texte in der Oberfläche: Deutsch oder Englisch, je nach Sprache des Betriebssystems** (`Locale.getDefault()`).
  Deutsch bei deutscher Systemsprache, sonst Englisch.
  - Alle sichtbaren Texte stehen in `ResourceBundle`-Dateien (`messages.properties` für Englisch,
    `messages_de.properties` für Deutsch), nie als String im Code.
  - Ein neuer Text kommt immer in beide Dateien.
  - Gedruckte Wörter (Figurenseite, „Seite 12“ in Kopf- und Fußzeile) stehen ebenso dort. Die Drucker haben keine
    eigenen Wörter und fragen nicht nach der Systemsprache: Sie drucken, was der Editor ihnen gibt.

## 2. Formatierung

- Einrückung mit **4 Leerzeichen**. 17 ältere Dateien nutzen noch Tabs; sie bleiben vorerst so. Wer eine davon
  ändert, behält die Tabs der Datei bei.
- Zeilen höchstens **120 Zeichen**.
- Bestehenden Code **nicht nebenbei umformatieren**. Eine Umstellung (z. B. Tabs → Leerzeichen) ist ein
  eigener Commit ohne inhaltliche Änderungen, damit Diffs lesbar bleiben.
- Imports einzeln, keine Wildcards. Ausnahme: statische Imports von DSLs wie `j2html.TagCreator.*`.

## 3. Aufbau

- Jedes Modul ist ein **JPMS-Modul** mit `module-info.java`. Exportiert wird nur, was andere Module brauchen.
- Packages unter `at.felixb.fountainizer.<bereich>`.
- **API und Implementierung trennen:** Andere Module kennen nur die Interfaces aus `fountainizer-api` und die
  öffentlichen **Factories** (`FountainParserFactory`, `PdfPrinterFactory` …). Implementierungsklassen und ihre
  Konstruktoren sind package-private.
- Eine neue Ausgabe ist ein neues Printer-Modul, das die Printer-Interfaces der API implementiert.
- Der Parser arbeitet als **Pipeline aus `Pass`-Schritten**. Neue Verarbeitungsschritte werden ein eigener `Pass`,
  nicht in einen bestehenden eingebaut.
- Änderungen am Core (`fountainizer-api`, `-parser-fountain`, `-printer-pdf`, `-printer-html`) nur nach Absprache,
  siehe `CLAUDE.md`.

## 4. Java

- **Java 25** nutzen: `record` für reine Datenträger, `switch`-Ausdrücke und Pattern Matching, `List.of`/`Map.of`,
  Text Blocks.
- Felder `final`, wo möglich. Veränderlicher Zustand bleibt in einer Klasse gekapselt.
- **Regex-Patterns vorkompilieren** (`private static final Pattern`), nie `String.matches`/`replaceAll` in Schleifen.
- Keine stillen `catch`-Blöcke. Eine Exception wird behandelt, weitergeworfen oder mit Grund kommentiert.
- Ressourcen mit `try-with-resources` schließen.
- Kein auskommentierter Code und kein toter Code. Was nicht mehr gebraucht wird, wird gelöscht; Git hat die
  Geschichte.

### 4.1 Streams statt Schleifen

Sammlungen werden **mit Streams** verarbeitet, wo immer es geht: `filter`, `map`, `flatMap`, `anyMatch`,
`allMatch`, `findFirst`, `min`/`max`, `collect`/`toList`, `forEach` auf der Sammlung selbst.

```java
// so
return characters.stream().filter(c -> c.takes() > 0).map(Character::name).toList();

// nicht so
List<String> names = new ArrayList<>();
for (Character c : characters) {
    if (c.takes() > 0) {
        names.add(c.name());
    }
}
return names;
```

Eine Schleife bleibt nur, wo ein Stream den Ablauf **schwerer lesbar** machen würde, und dann mit kurzem Kommentar,
warum. Das sind vor allem:

- Arbeit mit **Positionen** im Text oder in einer Liste, bei der der Index selbst gebraucht wird (Zeichen für
  Zeichen durch eine Zeile, von hinten nach vorn ändern, damit frühere Positionen gültig bleiben);
- Abläufe, die **mehrere Zustände** gleichzeitig mitführen (Parser-Zustand, „vorige Zeile“);
- Code, der **geprüfte Exceptions** wirft (Dateizugriff).

### 4.2 Optional statt `null`

- Eine Methode, die etwas **nicht finden oder nicht liefern** kann, gibt `Optional` zurück, nicht `null`.
- Ein `Optional` wird mit `map`, `filter`, `flatMap`, `ifPresent`, `ifPresentOrElse`, `orElse`, `orElseGet`
  weiterverarbeitet, nicht mit `isPresent()` und `get()`.
- Wo heute `null` geliefert und geprüft wird, wird es beim Überarbeiten auf `Optional` umgestellt (im Core nur nach
  Absprache, siehe `CLAUDE.md`; Methoden der öffentlichen API bleiben dort, wie sie sind).
- **Nicht als Feld und nicht als Parameter:** Felder dürfen `null` sein (dokumentiert, z. B. `// null: none`),
  ein Getter darauf gibt `Optional.ofNullable(feld)` zurück. Ein optionaler Parameter wird eine zweite Methode.
- Sammlungen sind nie `null` und nie `Optional`: „nichts“ ist eine leere Sammlung.

## 5. Kommentare und Javadoc

- Kommentare erklären **warum**, nicht was. Was der Code tut, soll der Code selbst zeigen.
- Javadoc für öffentliche Klassen und Methoden und für alles, dessen Verhalten nicht offensichtlich ist.
- **Mit Beispielen** aus Fountain, wo es hilft:
  `"ROBERT = ROB = R" becomes "ROBERT"`, `"INT./EXT." also matches INT`.
- Bei Fountain-Regeln auf die Spec verweisen (`https://fountain.io/syntax#…`).
- Bezüge auf Issues im Code nur, wenn das Issue den Grund erklärt (`// #13: the last scene ends with the last line`).

## 6. Öffentliche API

- Die API (`fountainizer-api`) ist stabil. Methoden werden nicht entfernt oder umbenannt, sondern
  **`@Deprecated`** markiert, mit Javadoc-Verweis auf den Ersatz (`@deprecated use {@link #getEmpty()}`).
  Wann Deprecated-Methoden wirklich entfernt werden, wird gemeinsam entschieden.
- Neue Methoden an Interfaces möglichst als `default`-Methode, damit bestehende Implementierungen weiter
  kompilieren.

## 7. Tests

- **JUnit 5** (`org.junit.jupiter`). Tests liegen im selben Package wie der getestete Code, damit sie
  package-private Klassen erreichen.
- **Jeder Bugfix bekommt einen Test**, der ohne den Fix fehlschlägt.
- Ein Test prüft **ein Verhalten**. Der Methodenname beschreibt es in camelCase (`lyricsInDialogue`,
  `pagesCanBeSwitchedOff`), die Testklasse hat einen Javadoc-Satz mit der Regel, die sie prüft.
- **Stubs statt Mocking-Frameworks:** kleine `record`s oder Klassen, die die API-Interfaces implementieren
  (siehe `HtmlLineNrTest`).
- **Golden-Tests des Parsers** (`src/test/resources/golden/`): Die erwarteten Dateien werden nur bewusst neu
  erzeugt, wenn sich das Parser-Verhalten absichtlich ändert. Der Diff gehört in denselben Commit und wird
  in der Commit-Message erklärt.
- Vor jedem Commit laufen die Tests der betroffenen Module. Gebaut wird mit **JDK 25**
  (`JAVA_HOME=/pfad/zu/jdk-25 ./gradlew test`, Gradle 9).

## 8. Oberfläche (JavaFX)

- **Logik ohne JavaFX:** Alles, was sich ohne Oberfläche testen lässt (Parsen, Export, Einstellungen, Backups,
  Autocomplete-Vorschläge, Platzhalternamen …), liegt in Klassen ohne JavaFX-Abhängigkeit und hat Tests.
  Vorbild: `Converter` und `SettingsStore` in simplegui.
- Die JavaFX-Klassen verbinden nur Oberfläche und Logik.
- **Nichts Langsames im FX-Thread:** Dateizugriffe, PDF-Erzeugung und Backups laufen im Hintergrund; Ergebnisse
  kommen über `Platform.runLater` zurück. Parsen und HTML-Erzeugung sind schnell genug für den FX-Thread
  (gemessen: ca. 10 ms und 3 ms für 155 Seiten).
- Styling über CSS-Dateien, nicht über `setStyle` im Code.

### 8.1 Formen und Symbole an einer Stelle

Gezeichnete Formen (Symbole aus `Line`, `Rectangle`, `Circle`, `Arc`, Pfaden …) werden **nicht im Code verstreut**
gebaut, mit Koordinaten mitten in einer Methode.

- Jede Form hat einen **Namen** und steht **an einer Stelle**: in einer Klasse für Symbole, die nach ihrem Bereich
  benannt ist (in editorUI: `Icon` für die gezeichneten Symbole, `Symbols` für Zeichen wie ▸ und ↑). Wer ein
  Symbol braucht, holt es dort über seinen Namen (`Icon.MERGE.node()`, `Symbols.arrow(opened)`), nie mit eigenen
  Koordinaten oder Zeichen.
- Die **Geometrie ist Daten, nicht Ablauf:** Ein Symbol wird als benannte Beschreibung abgelegt (z. B. eine
  Konstante mit den Strichen oder ein SVG-Pfad), und eine einzige Methode macht daraus die JavaFX-Knoten. So sieht man
  jedes Symbol auf einen Blick, und Größe, Strichstärke und Stil gelten für alle gleich.
- Gemeinsame Maße (Größe des Symbols, Ränder) sind benannte Konstanten der Klasse, keine Zahlen in den Formen.
- Farben und Strichstärken kommen aus CSS (Style-Klassen), wie für alles andere (siehe oben).
- Was für Symbole gilt, gilt für jede andere feste Geometrie (Maße von Leisten, Abstände): benannte Konstanten an
  einer Stelle, siehe 0.1 „Keine magischen Zahlen“.

## 9. Git

Die Regeln aus `CLAUDE.md` gelten (Feature-Branches von `master`, vor jedem Commit fragen). Dazu:

- **Commit-Message:** `<modul>: <was sich ändert>` auf Deutsch, aus Sicht des Verhaltens, nicht der Umsetzung.
  Issue-Nummer in Klammern, wenn es eins gibt.
  Beispiel: `parser: BY_TAKE_COUNT sortiert absteigend, bei Gleichstand nach Name (#16)`
- Modulnamen im Präfix: `api`, `parser`, `printer-pdf`, `printer-html`, `printer-json`, `simplegui`, `editorui`,
  `service-ui`, `build`, `repo`, `docs`.
- **Ein Thema pro Commit.** Formatierung, Refactoring und Verhaltensänderung nicht mischen.
- Kein `Co-Authored-By`-Trailer.
- Build-Ausgaben werden nicht versioniert. Ausnahme: die fertigen Programme in `export/` bleiben vorerst
  im Repository.
