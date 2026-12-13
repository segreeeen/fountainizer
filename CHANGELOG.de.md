# Änderungen

## 1.0.2 – 13. Dezember 2026

**Neu**

- **Linux-Pakete:** Fountainizer als rpm für Fedora, RHEL und verwandte Systeme und als deb für Debian, Ubuntu und
  verwandte Systeme, aus signierten Paketquellen: Neue Versionen kommen mit den übrigen Systemupdates. Wie man sie
  einrichtet, steht auf der [Website](https://segreeeen.github.io/fountainizer/de/#packages).
- **Autocomplete:** Enter (oder ein Klick) übernimmt den Namen und setzt den Cursor in die Zeile darunter, wo der
  Dialog hingehört.
- **Figuren vorgeschlagen:** Beginnt Enter einen neuen Absatz, nach Dialog, einer Szenenüberschrift oder in einer
  leeren Zeile, öffnet sich dort von selbst die Liste der Figuren. Abschalten unter *Einstellungen → Allgemein →
  Editor*.
- **Dialog sofort an seinem Platz:** Mit dem Drehbuch-Layout steht die Zeile unter einer Figur sofort an der Stelle
  des Dialogs, sobald der Cursor darin steht, und die Figur an ihrer; beim ersten Buchstaben springt nichts mehr.

**Geändert**

- Enter am Ende einer Handlung macht einen Zeilenumbruch, weil sie oft in der nächsten Zeile weitergeht; ein zweites
  Enter beginnt das nächste Element.

## 1.0.1 – 13. Dezember 2026

**Neu**

- **Neue Versionen:** Der Editor sagt Bescheid, wenn es eine neuere Version gibt, und öffnet ihren Download im
  Browser. Er fragt beim Start und höchstens einmal am Tag; unter *Einstellungen → Allgemein → Updates* lässt sich
  das abschalten, auf Entwicklungsversionen erweitern oder sofort nachschauen.
- **Figuren live umbenennen:** In den Skript-Details den Namen mit dem Schloss daneben entsperren. Jeder getippte
  Name steht dann sofort im ganzen Skript. Enter oder das Schloss übernimmt ihn, als ein Schritt zum Rückgängigmachen;
  Esc oder ein Klick woanders stellt alles wieder her.

**Behoben**

- Zwei Zeilen mit demselben Namen untereinander (FELIX, dann FELIX) sind eine Figur und was sie sagt, ein Take,
  nicht zwei Figuren.
- Beim Umbenennen einer Figur, deren Name ein @ braucht (etwa McCLANE), wird das @ nach der ganzen Zeile gesetzt oder
  entfernt, auch in Zeilen mit mehreren Figuren oder Kurznamen.
- Das Autocomplete setzt bei Figurennamen mit Kleinbuchstaben (McCLANE) beim Übernehmen ein @ davor.

## 1.0.0 – 13. Dezember 2026

Das erste Release: der Editor für Drehbücher und Hörspiele in Fountain, mit dem formatierten Skript neben dem Text
beim Tippen, Export als PDF und HTML, Backups und Versionen, und Plugins. Downloads für Windows, Linux und macOS.

## Frühere Versionen

Der erste Fountainizer von 2015 (Versionen 0.5-001 bis 0.5-004), vor dem heutigen Editor: Fountain-Grundsyntax,
Dateien und Links per Drag and Drop, PDF-Druck mit Seiten- und Zeilennummern, Statistik der Takes je Figur, ein
Skript nur mit den Szenen einer Figur, Abkürzungen für Namen (`THE MAN = M`) und das Icon von Boris Baumann. Die
Einzelheiten stehen im [englischen Changelog](https://segreeeen.github.io/fountainizer/changes/#earlier-versions).
