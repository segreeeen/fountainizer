# Dialekte: reines Fountain im Parser, Fountainizer als Dialekt im Editor – Spezifikation

Status: Entwurf; die Entscheidungen in Abschnitt 12 sind getroffen (2026-12-16). Wird Punkt für Punkt freigegeben.
Alles hier ändert den Kern (`fountainizer-api`, `fountainizer-parser-fountain`, die Drucker); mit der Freigabe eines
Punkts ist genau dieser Punkt freigegeben.

---

## 1. Ziel

Der Parser liest **reines Fountain**, so wie fountain.io es beschreibt. Alles, was Fountainizer dazu erfunden hat,
kommt aus dem Parser heraus in den **Fountainizer-Dialekt**, der im Editor liegt.

- Gelesen wird weiter **im Parser**, in einem einzigen Durchgang wie heute. Der Dialekt liest selbst nichts: An
  festen Stellen dieses Durchgangs fragt der Parser den Dialekt („Ist das eine bekannte Abkürzung?“, „Welche Nummer
  bekommt dieser Take?“), und der Dialekt füllt die Metadaten. Das Ergebnis kommt aus dem Parser, wie heute.
- Der Editor **reicht den Dialekt dem Parser** an der einen Stelle, an der er sich seinen Parser holt
  (`script/Parsers`).
- Ohne Dialekt liest derselbe Parser reines Fountain.

Damit gilt für den Parser dieselbe Regel wie für die API: Code liegt bei seinem Besitzer. Was Fountain bedeutet,
gehört dem Parser; was Fountainizer dazugibt, gehört dem Editor.

## 2. Zwei Begriffe: Erweiterung und Dialekt

Der Parser kennt danach zwei Arten, über Fountain hinauszugehen. Der Unterschied ist, **was sie anfassen dürfen**:

- **Eine Erweiterung bringt eigene, neue Dinge:** neue Arten von Zeilen (eine Geräuschzeile), neue Schlüssel der
  Titelseite, neues Markup. Sie darf Zeilen für diese neuen Dinge beanspruchen, aber nie an Fountains eigenen Dingen
  drehen: Sie kann nicht entscheiden, dass etwas eine Figur ist, keine Figur umbenennen, keine Takes zählen. Das sind
  die Erweiterungen von heute, unverändert.
- **Ein Dialekt ändert Fountains eigene Dinge:** wann eine Zeile eine Figur oder ein Übergang ist, wie eine Figur
  heißt, wie Takes und Szenen gezählt werden, was in den Metadaten steht.

Wie bei einer Sprache: Eine Erweiterung bringt neue Wörter, und jedes alte Wort behält seine Bedeutung. Ein Dialekt
ist dieselbe Sprache, in der manche Wörter etwas anderes bedeuten oder anderen Regeln folgen.

Dasselbe Skript, dreimal gelesen:

```
ROBERT = ROB
Hi.

ROB
Hallo.

SCHNITT ZU:

GERÄUSCH: Eine Tür knarrt.
```

| Zeile | Reines Fountain | mit dem Fountainizer-**Dialekt** | mit der **Erweiterung** „Geräusche“ |
|---|---|---|---|
| `ROBERT = ROB` | Figur „ROBERT = ROB“ | Figur ROBERT, die auch ROB heißen darf | unverändert |
| `ROB` | eine *zweite* Figur ROB | wieder ROBERT: eine Figur, zwei Takes | unverändert |
| `SCHNITT ZU:` | Handlung | Übergang | unverändert |
| `GERÄUSCH: …` | Handlung | Handlung | eine Geräuschzeile, eine eigene, neue Art |

Daraus folgt der Rest:

| | Erweiterung | Dialekt |
|---|---|---|
| Was sie anfasst | nur eigene, neue Dinge | Fountains eigene Dinge |
| Wer sie einschaltet | wer das Plugin einschaltet | das Programm; später das Skript selbst (Abschnitt 11) |
| Wirkung auf den Rest des Skripts | keine: Ohne sie bedeuten alle anderen Zeilen dasselbe | auf das ganze Skript: Alle Plugins, Drucker und Exporte sehen dieselbe Bedeutung |
| Wie viele | beliebig viele nebeneinander | einer je Skript |
| Beispiel | „Geräusche“ im Beispiel-Plugin | Fountainizer selbst (Abkürzungen, Block, Takes …) |

**Warum ein Plugin mit einer Erweiterung nicht mehr darf:** Jedes Plugin, jeder Drucker und jeder Export sieht
dieselbe Bedeutung eines Skripts. Könnte eine Erweiterung entscheiden, dass eine Zeile eine Figur ist, änderte sie
diese Bedeutung für alle anderen, auch für andere Plugins, nur weil sie eingeschaltet ist. Ein Dialekt darf das, weil
er nicht nebenbei mitläuft, sondern die Sprache des ganzen Skripts ist und ausdrücklich gewählt wird.

## 3. Was im Parser bleibt

1. **Die Syntax von Fountain:** Titelseite (Schlüssel und Werte), Szenenüberschriften (`INT.`, `EXT.`, erzwungen mit
   `.`) und ihre Nummern `#12A#`, Handlung, Figuren (in Großbuchstaben oder mit `@`) mit Zusätzen wie `(V.O.)`,
   Doppeldialog `^`, Dialog, Klammern, Liedtext `~`, Übergänge (`… TO:`, erzwungen mit `>`), zentrierter Text `>…<`,
   Hervorhebungen `*`, `**`, `_`, Notizen `[[…]]`, Boneyard `/*…*/`, Seitenumbrüche `===`.
2. **Die Lücken aus Spec 2.0.0, Punkt 3:** Abschnitte `#`, Synopsen `=` und erzwungene Handlung `!` gehören zu
   Fountain und kommen in den Parser, nach der Aufteilung in den reinen Parser.
3. **Die Erweiterungen, unverändert:** Zeilenregeln, Schlüssel der Titelseite, Markup in Zeilen,
   Ergebnisverarbeitung; `ParserExtensionBuilder`, `CustomLineTypeBuilder`, die Prüfungen in `Extensions`,
   `LineRules`, `ResultProcessing`. Plugins nutzen sie über den Editor wie bisher, mit denselben Grenzen.
4. **Neu: der Begriff Dialekt** (Abschnitt 6): die Schnittstelle, die ein Dialekt umsetzt, und die Stellen, an
   denen der Parser ihn fragt. Was der Fountainizer-Dialekt tut, setzt der Editor um.

## 4. Was in den Fountainizer-Dialekt kommt

| Funktion | Heute | Anmerkung |
|---|---|---|
| **Abkürzungen** `ROBERT = ROB = R`: eintragen, im Text durch den vollen Namen ersetzen, Anzeigename | `ParserMetaData` (`withoutDefinitions`, `displayText`, `resolveCharacterAbbreviation`), `BodyParser` | ändert den Text von Figurenzeilen |
| **Bekannter Name ist eine Figur**, auch ohne Fountains Bedingungen (Leerzeile davor, Dialog danach) | `LineClassifier.isCharacter` | wirkt beim Einordnen jeder Zeile |
| **Deutsche Übergänge** `… ZU:`, `… AUF:` | `ParserConstants.L_TRANSITION_DE`, `LineClassifier.isTransition` | wirkt beim Einordnen |
| **Fountainizer-Block** am Ende (Optionen, Plugins, Figurenangaben) | `block/FountainizerBlock`, `block/CharacterNotes` | der Editor liest und schreibt ihn schon heute; nur das Übertragen auf die Figuren macht der Parser |
| **Figurenangaben** auf die Figuren übertragen (Geschlecht, Eigenschaften, Hintergrund) | `FountainParser.parse` → `applyCharacterDetails` | braucht den ursprünglichen Text |
| Verborgener Titelschlüssel `fountainizer` | `TitleParser.KEYS` | ältere Skripte hatten die Optionen dort |
| **Aufbau der Titelseite:** welcher Schlüssel links, mittig oder rechts gedruckt wird und in welcher Reihenfolge | `TitleParser.KEYS`, `RANKS` | Fountain legt das nicht fest; der Parser liest nur `Schlüssel: Wert` |
| **Metadaten:** Zählung je Zeilenart, Figuren mit Takes, erstem und letztem Take, Szenen, Summe der Takes, Notizen | `ParserMetaData`, `SceneMetaData`, `SceneDescription`, `CharacterDescription` | die Notizen findet der Parser, der Dialekt gibt sie aus |
| **Nummern:** Takes, Szenen (wie geschrieben oder weitergezählt), Absätze von Handlung, Übergängen, zentriertem Text und Liedtext | `LineCounter`; `getLineTypeNumber` der Figurenzeilen | Fountain kennt nur die geschriebene Szenennummer |
| **Sortierung der Figuren** nach `Options.sortCharacters()` | `ParserMetaData.getCharacters` | eine Druckeinstellung im Parser; nur dafür bekommt der Parser `Options` |

## 5. Der Fountainizer-Dialekt im Editor

- Ein eigenes Paket im Editor: `at.felixb.fountainizer.ui.editorui.parser.dialect`.
- `script/Parsers` gibt ihn jedem Parser mit, den der Editor baut: für Highlighting, Vorschau, Export und die
  Skripte, die Plugins lesen. Plugins sehen deshalb dasselbe Ergebnis wie heute.
- Er ist der Dialekt jedes Skripts. Eine Wahl im Skript gibt es erst mit den Dialekten aus Plugins (Abschnitt 11);
  dann ist er der Dialekt, wenn das Skript keinen anderen nennt.
- Er hängt nur vom Parser und der API ab, nicht von JavaFX, damit er sich ohne Fenster testen lässt.

## 6. Die Schnittstelle eines Dialekts

1. **Wo sie liegt:** in der API, `at.felixb.fountainizer.core.api.parser.dialect`, neben den Erweiterungen und wie
   sie nur aus Schnittstellen (geändert 2026-12-16: Sie ist ein Vertrag zwischen Editor und Parser). Sie muss nicht versteckt werden: Wer sich selbst einen Parser mit einem
   Dialekt baut, ändert nur sein eigenes Lesen. Entscheidend ist, dass der Parser des Editors nur den Dialekt
   bekommt, den das Programm (später: das Skript) wählt.
2. **Gewählt beim Bauen des Parsers:** `FountainParserFactory.create(dialect, extensions)`; höchstens ein Dialekt.
   Ohne Dialekt: reines Fountain.
3. **Eine Sitzung je Lauf:** Der Dialekt merkt sich während eines Laufs, was er gelesen hat (welche Abkürzungen
   bekannt sind, welche Figuren schon sprachen). Der Parser holt sich für jeden Lauf eine neue Sitzung; so bleibt der
   Dialekt selbst unveränderlich und kann auf jedem Thread laufen, wie der Parser heute.
4. **Die Stellen, an denen der Parser fragt**, in dieser Reihenfolge:
   1. **Vor dem Lesen:** Die Sitzung bekommt den ursprünglichen Text (für den Fountainizer-Block).
   2. **Beim Einordnen einer Zeile:** Nach den Regeln der Erweiterungen (`BEFORE_BUILTIN`) und innerhalb der
      eingebauten Erkennung an genau den Stellen, an denen es heute geschieht: bei den Übergängen (deutsche
      Übergänge, mit denselben Bedingungen wie Fountains) und bei den Figuren (bekannter Name, vor Fountains eigener
      Regel). Die Sitzung darf dabei eingebaute Arten geben.
   3. **Nach jeder Zeile:** Die Sitzung zählt mit und darf den Text einer Figurenzeile ändern (Abkürzung → voller
      Name, Definition `= ROB` weg).
   4. **Nach dem Text, vor den Ergebnisverarbeitungen der Erweiterungen:** Die Sitzung überträgt die Figurenangaben
      aus dem Fountainizer-Block, so dass Plugins sie sehen, wie heute.
   5. **Ganz am Ende,** nach den Ergebnisverarbeitungen der Erweiterungen: Die Sitzung setzt die Nummern und gibt die
      Metadaten. Die Notizen findet der Parser (`[[…]]` ist Fountain) und gibt sie der Sitzung mit ihrer Stelle.
5. **Die Reihenfolge bleibt die von heute.** Eine Erweiterung, die heute vor einer bekannten Abkürzung greift,
   greift auch danach vorher. Die Golden-Dateien prüfen das.
6. **Das Ergebnis:** `ParserResult.metaData()` gibt, was der Dialekt gefüllt hat. Ohne Dialekt sind die Metadaten
   leer (Entscheidung 1).
7. **Ein Dialekt kann auf einem anderen aufbauen:** Die Schnittstelle wird so gebaut, dass ein späterer Dialekt den
   Fountainizer-Dialekt übernehmen und an einzelnen Stellen ändern kann (Abschnitt 11).

### 6.8 Die Schnittstelle in Java (freigegeben 2026-12-16)

Im Paket `at.felixb.fountainizer.core.api.parser.dialect`, nur Schnittstellen nach den Regeln der API:

- `Dialect`: `Session start(String text)`, mit dem ganzen Skript, wie es geschrieben ist. Unveränderlich.
- `Session`, ohne Standardmethoden:
  - `Optional<TitlePlace> titlePlace(String key)`: Platz und Rang eines Schlüssels der Titelseite; nicht für
    Schlüssel von Erweiterungen.
  - `boolean isTransition(Line line)`: gefragt, wo Fountain einen Übergang sucht und nein sagt.
  - `boolean isCharacter(Line line)`: gefragt vor Fountains eigener Regel für Figuren.
  - `void lineRead(Line line, CharacterEdit edit)`: jede Zeile des Texts mit Art und Text; nur der Text einer
    Figurenzeile lässt sich ändern.
  - `void bodyRead(Content content)`: nach dem Text, vor den Ergebnisverarbeitungen der Erweiterungen.
  - `MetaData finish(Content content, List<? extends Note> notes, Numbering numbering)`: ganz am Ende; setzt die
    Nummern und gibt die Metadaten.
- `CharacterEdit`: `setText(String)`, nur für Figurenzeilen.
- `Numbering`: `setTakeNumber(Line, int)` für Figurenzeilen, `setNumber(Line, String)` für Szenen, Figuren,
  Handlung, Übergänge, zentrierten Text und Liedtext; nur Zeilen des eigenen Ergebnisses.
- `TitlePlace`: `LineType place()`, `int rank()`; der Parser lehnt einen Platz außerhalb der Titelseite ab.

Im Parser liegt `NoDialect`: Sitzungen, die nichts ändern, mit leeren Metadaten. Ein Parser ohne Dialekt liest damit;
der leere Fountainizer-Dialekt nimmt dessen Sitzungen.

Die Sitzung sieht die Zeilen nur als `Line`, die sich nicht ändern lässt; ändern kann sie nur über `CharacterEdit`
und `Numbering`. Gebaut wird mit `FountainParserFactory.create(options, dialect, extensions)`.

## 7. Folgen für die API

1. `MetaData`, `CharacterInfo` und `Note` bleiben Schnittstellen in der API; `MetaData` und `CharacterInfo` setzt
   dann der Dialekt um statt des Parsers.
2. `Options` kommt aus dem Parser heraus: `FountainParserFactory.create` ohne `Options`. Die Figuren sortiert der
   Dialekt (Entscheidung 4).
3. `Line.getLineTypeNumber()` (Takenummer einer Figurenzeile) und `Line.getNumber()` setzt der Dialekt über die
   Schnittstelle.
4. **Alte Teile ohne Nutzen fallen weg:** `CharacterInfo.getGender()` und `getAge()` (Zahlen), `isEmpty()` und die
   leere Schnittstelle `Scene` (Entscheidung 3).
5. Für Plugins ändert sich nichts: Sie bekommen ihr Ergebnis vom Editor, und der liest immer mit dem
   Fountainizer-Dialekt.

## 8. Tests

1. **Im Parser:** die Tests für reines Fountain, und ein neuer Test: Ohne Dialekt kennt der Parser keine
   Abkürzungen, keine deutschen Übergänge, keinen Fountainizer-Block und zählt keine Takes.
2. **Im Editor:** die Tests der Funktionen aus Abschnitt 4 (heute im Parser) ziehen mit ihnen um, mit denselben
   Erwartungen.
3. **Golden-Dateien:** Sie ziehen in den Editor, weil sie mit dem Fountainizer-Dialekt lesen. Ihre Ausgabe bleibt bei
   jedem Schritt gleich; jede Abweichung ist ein Fehler, keine neue Erwartung. Einzige gewollte Änderung: Die Felder
   `gender`, `age` und `empty` der Figuren fallen weg (Schritt 2).

## 9. Schritte

Jeder Schritt auf einem eigenen Branch von `master`; nach jedem ist der Build grün und die Golden-Dateien sind
unverändert.

1. **simplegui löschen** (`fountainizer-gui-simplegui`): Sie ruft den Parser ohne Editor auf und würde nach der
   Aufteilung nur noch reines Fountain drucken. Mit ihr gehen ihre Einträge in `build.gradle`,
   `settings.gradle.kts`, README und den Dokumenten. Erledigt.
2. **Aufräumen vorab:** `getGender()`, `getAge()`, `isEmpty()` und `Scene` entfernen; die Golden-Dateien verlieren
   diese Felder, sonst ändert sich nichts. Erledigt.
3. *Entfällt (2026-12-16):* Sortierung und `Options` gehen mit dem Umschalten (Schritt 6) aus dem Parser. Vorher gäbe es keinen
   Dialekt, der die Optionen des Skripts kennt; der Parser könnte nur eine feste Reihenfolge liefern, und ein Skript
   mit „Figuren nach Takes“ gäbe Plugins und Exportformaten seine Figuren bis Schritt 6 nach Namen.
4. **Die Schnittstelle:** Der Parser fragt an den Stellen aus Abschnitt 6; der Fountainizer-Dialekt im Editor ist
   noch leer, alle Funktionen sind noch im Parser. Erledigt.
5. **Der Dialekt rechnet mit:** Der Fountainizer-Dialekt baut in seiner Sitzung alles, was Fountainizer zu Fountain
   hinzufügt: die Figuren mit Abkürzungen, bekannten Namen und Angaben aus dem Fountainizer-Block, die Zählungen,
   die Nummern von Szenen, Absätzen und Takes, den Aufbau der Titelseite und die Sortierung der Figuren. Was im
   Ergebnis steht, kommt noch vom Parser. Ein Test vergleicht für jedes Skript der Golden-Dateien, was der Dialekt
   ermittelt, mit dem, was der Parser liefert; beides muss gleich sein. Erledigt. Dabei hat sich gezeigt:
   - Die Sitzung muss eine Figurenzeile sehen, wie sie geschrieben ist, mit den Festlegungen der Abkürzungen. Der
     Parser sagt ihr eine Figurenzeile darum nach dem Zeichen `^` und vor dem Herausnehmen der Festlegungen
     (freigegeben 2026-12-16). Dadurch ist auch `ROBERT = ROB ^` die zweite Hälfte eines Doppeldialogs; vorher fiel
     das `^` dort weg.
   - Die Metadaten des Dialekts haben keine Extras: Was Erweiterungen in ein Ergebnis legen, muss der Parser beim
     Umschalten weiter selbst halten.
   - Haben mehrere Figuren dieselbe Abkürzung, nimmt der Dialekt die, die sie zuerst festgelegt hat; der Parser nimmt
     eine zufällige (Reihenfolge einer `HashMap`). Das ändert sich beim Umschalten; kein Golden-Skript hat das.
   - Der Dialekt zählt die Zeilen am Ende aus dem fertigen Ergebnis, nicht beim Lesen; so zählen Zeilen, deren Art
     eine Erweiterung danach ändert, gleich richtig.
6. **Umschalten:** Der Parser nimmt, was der Dialekt gibt: bekannte Namen, angezeigte Namen, deutsche Übergänge,
   Metadaten, Nummern und Plätze der Titelseite. Seine eigenen Fountainizer-Teile und `Options` werden entfernt. Die
   Golden-Dateien bleiben unverändert. Erledigt in zwei Teilen (2026-12-16):
   - **6a:** Der Editor liest mit der Fountainizer-Sitzung. Die Schnittstelle änderte sich dafür: `bodyRead` gibt die
     Metadaten und setzt die Takenummern, damit Erweiterungen sie wie bisher beim Verarbeiten des Ergebnisses sehen;
     `finish` setzt nur noch die Nummern neben den Zeilen. Was Erweiterungen ins Ergebnis legen (Extras), hält der
     Parser und gibt es zu den Metadaten des Dialekts. `TitlePlace` darf `TITLEPAGE` nennen: ein Schlüssel der
     Titelseite, der nicht gedruckt wird (die Optionen älterer Skripte).
   - **6b:** Der Parser hat keine Fountainizer-Teile und kein `Options` mehr. Ohne Dialekt druckt er die Titelseite,
     wie fountain.io es empfiehlt (Titel, Credit, Autor und Quelle in der Mitte, Kontakt und Entwurfsdatum unten
     links, in der Reihenfolge des Skripts); Notes, Copyright und Revision gehören zur Titelseite, werden ohne Dialekt
     aber nicht gedruckt. Eine Erweiterung kann keinen Schlüssel nehmen, den der Dialekt setzt. Der
     Fountainizer-Block liegt im Paket des Dialekts im Editor. Die Tests der Funktionen aus Abschnitt 4 und die
     Golden-Dateien liegen im Editor; die Golden-Dateien blieben Byte für Byte gleich. Die Druckertests, die Nummern
     brauchen, haben einen kleinen Dialekt, der nur zählt. Weggefallen ist der Test der Szenenenden
     (`SceneDescription`), die keiner außerhalb des Parsers sah.
7. **Aufräumen:** Entwicklerhandbuch (`docs/DEVELOPERS.md`) nachziehen: erledigt (2026-12-16), mit eigenen Abschnitten
   „Dialects and extensions“ und „Change the Fountainizer dialect“. Vorab entfernt (2026-12-16, freigegeben):
   `Options.sortCharacters()` mit `SortMode` aus der API und `Parsing.parse(String, Options)` aus der Plugin-API;
   beide änderten seit 6b nichts mehr. Die Reihenfolge der Figuren heißt im Editor und in der Plugin-API
   `CharacterOrder` (`BY_NAME`, `BY_TAKES`).

*Geändert 2026-12-16:* Die früheren Schritte 5 bis 7 (Block und Figurenangaben, dann Metadaten und Nummern, dann
Abkürzungen, bekannte Namen und Übergänge) sind zu den Schritten 5 und 6 geworden. Figurenangaben, Abkürzungen und
bekannte Namen hängen alle an der Liste der Figuren, die in den Metadaten steht, und `finish` gibt die Metadaten nur
als Ganzes; einzeln verschoben bräuchten sie Rückwege zwischen Parser und Dialekt, die danach wieder weg müssten.

## 10. Was diese Spec nicht tut

Keine neuen Funktionen für Benutzer: Jedes Skript wird danach gelesen und gedruckt wie heute. Keine Änderung an den
Erweiterungen und an der Plugin-API.

## 11. Später: Dialekte aus Plugins

Nicht Teil dieser Spec; ein eigener Punkt, der danach gebaut wird und eine neue Version der Plugin-API braucht.

1. Ein Plugin darf einen Dialekt **anbieten**, etwa für Bühnenstücke.
2. Er gilt nur, wenn das **Skript ihn nennt**, mit einem Eintrag im Fountainizer-Block (`Dialekt: at.example.buehne`),
   so wie heute `Plugins:`. Ein Plugin einzuschalten ändert die Bedeutung keines Skripts.
3. **Ein Dialekt je Skript.** Ein Dialekt aus einem Plugin baut auf dem Fountainizer-Dialekt auf und ändert oder
   ergänzt ihn; Abkürzungen, Takes und der Block gelten weiter, wenn er nichts anderes sagt.
4. **Fehler:** Fehlt das Plugin oder scheitert sein Dialekt, wird das Skript mit dem Fountainizer-Dialekt gelesen,
   und ein Hinweis sagt es, wie heute die Leiste über dem Editor für fehlende Plugins.
5. **Erlaubnis:** Der Benutzer erlaubt es wie die anderen Rechte eines Plugins, weil ein Dialekt die Bedeutung von
   Skripten ändert.

## 12. Entscheidungen (2026-12-16)

1. **Metadaten ohne Dialekt:** Alle Metadaten kommen aus dem Dialekt, auch die Notizen. Ohne Dialekt sind sie leer:
   keine Figuren, alle Zahlen null. Das kommt nur in den Tests des Parsers vor; der Editor liest immer mit dem
   Fountainizer-Dialekt.
2. **Aufbau der Titelseite:** in den Dialekt. Der Parser liest nur `Schlüssel: Wert`.
3. **Alte Teile ohne Nutzen:** werden entfernt (Schritt 2).
4. **Sortierung der Figuren:** der Dialekt; er kennt die Optionen des Skripts.
5. **Begriff und Paket:** Dialekt, nicht Erweiterung: Er ändert Fountains eigene Dinge. In der API
   `at.felixb.fountainizer.core.api.parser.dialect`, im Editor `at.felixb.fountainizer.ui.editorui.parser.dialect`.
6. **Dialekte aus Plugins:** erlaubt, aber nur vom Skript gewählt; ein eigener Punkt nach dieser Spec
   (Abschnitt 11).
7. **Reihenfolge zu Spec 2.0.0:** zuerst Punkt 7 (Figurenseite und Texte der Drucker), dann diese Aufteilung, dann Punkt 3
   (Abschnitte, Synopsen, `!`) im reinen Parser, dann Punkt 5 (Vereinfachungen im Editor), zuletzt Punkt 1
   (Auslieferung).
