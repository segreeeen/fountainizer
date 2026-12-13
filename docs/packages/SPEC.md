# Linux-Pakete: rpm und deb aus eigenen Paketquellen

Fountainizer gibt es für Linux zusätzlich als Paket für die Paketverwaltung: als `.rpm` für Fedora, RHEL und
verwandte Systeme und als `.deb` für Debian, Ubuntu und verwandte Systeme. Die Pakete liegen in zwei Paketquellen
auf dem Nexus (`nx.felixb.at`). Wer sie einmal eingerichtet hat, bekommt neue Versionen mit den übrigen
Systemupdates (`dnf upgrade`, `apt upgrade`).

Das AppImage und das Minimal-ZIP bleiben wie sie sind.

## 1. Was angeboten wird

- **Nur Releases.** Snapshots kommen nicht in die Paketquellen; wer Entwicklungsversionen will, nimmt das AppImage
  oder das ZIP.
- **Nur x86_64** (rpm: `x86_64`, deb: `amd64`), wie das AppImage.
- Name des Pakets in beiden Fällen: **`fountainizer-editor`**.
- Version: die des Releases (`1.0.2`); rpm mit Release `1` (`1.0.2-1`), deb mit Revision `1` (`1.0.2-1`). Ein
  Snapshot, lokal gebaut, bekommt `~` statt `-` (`1.0.2~SNAPSHOT`), so dass er vor seinem Release einsortiert wird.

## 2. Inhalt der Pakete

Die Pakete bringen ihr **eigenes Java** mit, dasselbe wie das AppImage (jlink, alle Module von Java SE und die von
JavaFX Web). Sie hängen damit nicht vom Java der Distribution ab.

| Pfad | Inhalt |
|---|---|
| `/opt/fountainizer-editor/runtime/` | die Java-Laufzeit |
| `/opt/fountainizer-editor/lib/` | der Editor und seine Bibliotheken |
| `/usr/bin/fountainizer-editor` | Startskript: startet die Laufzeit mit dem Modulpfad `lib`, mit denselben Java-Optionen wie die anderen Starter und `-Dfountainizer.install=rpm` bzw. `deb` |
| `/usr/share/applications/fountainizer-editor.desktop` | Eintrag im Anwendungsmenü, mit `StartupWMClass` wie beim AppImage, `Categories=Office;`, öffnet `.fountain`-Dateien |
| `/usr/share/icons/hicolor/<größe>/apps/fountainizer-editor.png` | das Icon in 64, 128, 256 und 512 px |
| `/usr/share/mime/packages/fountainizer-editor.xml` | der Dateityp `text/x-fountain` für `*.fountain` |

Nach dem Installieren und Entfernen frischen die Pakete Menü, Icons und Dateitypen des Systems auf.

**Abhängigkeiten:** nur die Systembibliotheken, die der native Code von Java und JavaFX verlangt:

| | rpm (`Requires`, als Bibliothek, gilt für Fedora, RHEL, openSUSE) | deb (`Depends`) |
|---|---|---|
| GTK 3 | `libgtk-3.so.0()(64bit)` | `libgtk-3-0t64 \| libgtk-3-0` |
| X11 | `libXtst.so.6()(64bit)`, `libXxf86vm.so.1()(64bit)` | `libxtst6`, `libxxf86vm1` |
| OpenGL | `libGL.so.1()(64bit)` | `libgl1` |
| Ton | `libasound.so.2()(64bit)` | `libasound2t64 \| libasound2` |
| Schriften | `libfontconfig.so.1()(64bit)`, `libfreetype.so.6()(64bit)` | `libfontconfig1`, `libfreetype6` |

Die Plugins von JavaFX Media für das FFmpeg des Systems sind keine Abhängigkeit: JavaFX nimmt eines, das passt, und
spielt sonst ohne. rpm sucht keine weiteren Abhängigkeiten selbst (`AutoReqProv: no`), sonst hielte es die
Bibliotheken der mitgebrachten Laufzeit für fremde.

Einstellungen, Backups und Plugins liegen wie immer in `~/.fountainizer`; das Paket schreibt nichts außerhalb seiner
eigenen Pfade. Ein Update oder Entfernen des Pakets lässt sie unberührt.

## 3. Signieren

Ein eigener **GPG-Schlüssel für die Paketquellen** (nur dafür, nicht für anderes):

- **rpm:** Jedes Paket wird beim Bauen mit `rpmsign` signiert. dnf prüft die Signatur (`gpgcheck=1`).
- **deb:** Der Nexus signiert die Paketliste der Quelle (`Release`) mit dem Schlüssel; apt prüft sie.
- Der **öffentliche** Schlüssel steht auf der Website: `https://segreeeen.github.io/fountainizer/fountainizer.asc`.
- Der **private** Schlüssel und seine Passphrase liegen nur im Nexus (für apt) und als Secrets im
  GitHub-Environment `nexus-releases` (für rpm): `PACKAGES_GPG_KEY`, `PACKAGES_GPG_PASSPHRASE`.

## 4. Die Paketquellen im Nexus

| Repository | Format | Einstellungen |
|---|---|---|
| `fountainizer-yum` | Yum (hosted) | Repodata depth 0, Deploy policy: kein Überschreiben |
| `fountainizer-apt` | Apt (hosted) | Distribution `stable`, der GPG-Schlüssel samt Passphrase |

Beide sind **anonym lesbar**. Schreiben darf nur der Benutzer, mit dem Releases hochgeladen werden.

## 5. Einrichten auf dem Rechner der Nutzer

Die Website hat unter Download einen Abschnitt „Linux-Paketquellen“ mit den Befehlen zum Kopieren.

**Fedora und verwandte:** Die Website stellt `fountainizer.repo` bereit:

```
[fountainizer]
name=Fountainizer
baseurl=https://nx.felixb.at/repository/fountainizer-yum/
enabled=1
gpgcheck=1
gpgkey=https://segreeeen.github.io/fountainizer/fountainizer.asc
```

```
sudo dnf config-manager addrepo --from-repofile=https://segreeeen.github.io/fountainizer/fountainizer.repo
sudo dnf install fountainizer-editor
```

**Debian, Ubuntu und verwandte:**

```
sudo install -d /etc/apt/keyrings
curl -fsSL https://segreeeen.github.io/fountainizer/fountainizer.asc | sudo tee /etc/apt/keyrings/fountainizer.asc >/dev/null
echo "deb [signed-by=/etc/apt/keyrings/fountainizer.asc] https://nx.felixb.at/repository/fountainizer-apt/ stable main" | sudo tee /etc/apt/sources.list.d/fountainizer.list
sudo apt update && sudo apt install fountainizer-editor
```

Die einzelnen Pakete lassen sich auch direkt herunterladen und mit `sudo dnf install ./…rpm` bzw.
`sudo apt install ./…deb` installieren; dann kommen Updates aber nicht über die Paketverwaltung.

## 6. Bauen und hochladen mit GitHub Actions

- **Gradle:** zwei neue Aufgaben, `exportRpm` und `exportDeb`, die aus derselben Laufzeit und denselben
  Bibliotheken wie das AppImage die Pakete bauen: das rpm mit `rpmbuild`, das deb mit `tar` und `ar` (ein deb ist ein
  ar-Archiv aus `debian-binary`, `control.tar.gz` und `data.tar.gz`), so dass es auch auf Fedora ohne dpkg entsteht. Sie gehören nicht zu `export` und nicht
  zu `publish`: Snapshots bekommen keine Pakete.
- **Release-Workflow:** Im Job `upload` (Environment `nexus-releases`, mit deiner Freigabe) zusätzlich:
  1. `rpm` installieren (bringt `rpmbuild` und `rpmsign`).
  2. `./gradlew exportRpm exportDeb`.
  3. Den GPG-Schlüssel aus dem Secret in einen eigenen, danach gelöschten GnuPG-Ordner importieren, das rpm mit
     `rpmsign` signieren und die Signatur mit dem öffentlichen Schlüssel gleich prüfen.
  4. Das rpm in `fountainizer-yum` laden (HTTP PUT), das deb in `fountainizer-apt` (HTTP POST). Gibt es die Version
     dort schon, bricht der Job ab, ohne etwas zu ersetzen.
- **Nightly** und **Check** ändern sich nicht.

## 7. Der Editor

Die Starter der Pakete geben `-Dfountainizer.install=rpm` bzw. `deb` mit. Für diese beiden Arten gilt beim Hinweis
auf eine neue Version (Editor-Spec, Abschnitt „Hinweis auf eine neue Version“):

- Der Dialog sagt statt „Lade die neue Version herunter…“: „Aktualisiere über die Paketverwaltung, mit den übrigen
  Updates oder mit diesem Befehl:“, darunter der Befehl in einem Feld zum Kopieren:
  `sudo dnf upgrade fountainizer-editor` bzw. `sudo apt update && sudo apt install --only-upgrade fountainizer-editor`.
  Knöpfe: **Später** (fragt beim nächsten Start wieder) und **Diese Version überspringen**; kein „Herunterladen“.
- **Entwicklungsversionen** gibt es für diese Arten nicht: Das Häkchen in den Einstellungen ist ausgegraut, mit dem
  Hinweis „Dieser Editor ist als Paket installiert, das nur Releases bekommt. Entwicklungsversionen gibt es auf der
  Website, als AppImage.“
- „Jetzt suchen“ in den Einstellungen sagt dasselbe wie der Dialog, ohne Knopf „Herunterladen“.

## 8. Website

- Abschnitt „Linux-Paketquellen“ unter Download, mit den Befehlen aus Abschnitt 5, auf Deutsch und Englisch.
- `fountainizer.asc` und `fountainizer.repo` im Wurzelverzeichnis der Website.
- In der Download-Tabelle bei Linux zusätzlich „.rpm“ und „.deb“: Links, die in der Paketquelle nach dem neuesten
  Paket suchen.

## 9. Was dafür eingerichtet werden muss (einmal, von Hand)

1. Den GPG-Schlüssel erzeugen (Befehle kommen mit der Umsetzung), den öffentlichen Teil auf die Website.
2. Im Nexus die beiden Repositories aus Abschnitt 4, anonym lesbar, und dem Release-Benutzer Schreibrechte darauf
   (add, edit, read).
3. Im GitHub-Environment `nexus-releases` die Secrets `PACKAGES_GPG_KEY` (privater Schlüssel, ASCII) und
   `PACKAGES_GPG_PASSPHRASE`.
