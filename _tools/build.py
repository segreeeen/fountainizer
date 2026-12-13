#!/usr/bin/env python3
"""
Builds the website from the files in this folder:

    home.en.html, home.de.html     the start pages (HTML without header and footer)
    plugins.en.md, plugins.de.md   the guide for plugin authors (Markdown)

and writes index.html, de/index.html, plugins/index.html and de/plugins/index.html.

    python3 _tools/build.py                 build
    python3 _tools/build.py --guide PATH    copy PATH (docs/plugins/GUIDE.md of the main branch) to plugins.en.md first

The download links on the start pages name the latest release of the editor, which is read from the Maven metadata
of the public repository group when the site is built: after a release, build the site again. In home.*.html,
{download} stands for the folder of that release and {version} for its version.

The development version is the snapshot published last, if its version is higher than the release; otherwise the part
of the page between <!--snapshot--> and <!--/snapshot--> is left out. Its files carry the time they were published in
their names, so the site must be built again after every snapshot that it should offer. In that part,
{snapshot:CLASSIFIER.EXTENSION} stands for the link to a file, {snapshot-version} and {snapshot-date} for the
snapshot's version and the day it was published.

The Markdown reader knows what the guide uses: headings, paragraphs, lists (also with code inside), tables, fenced
code, and inline code, bold, italics and links. Nothing else is needed, so nothing else has to be installed.
"""

import html
import re
import shutil
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
SITE = TOOLS.parent
GITHUB = "https://github.com/segreeeen/fountainizer"
EDITOR = "https://nx.felixb.at/repository/fountainizer/at/felixb/fountainizer-editor"

TEXTS = {
    "en": {
        "home": "Fountainizer – a free editor for Fountain screenplays",
        "plugins": "Writing plugins – Fountainizer",
        "description": "A free editor for screenplays and audio dramas written in Fountain, for Windows, Linux and macOS.",
        "nav_download": "Download",
        "nav_plugins": "Plugins",
        "nav_source": "Source",
        "other": "Deutsch",
        "contents": "Contents",
        "license": "Free software under the GNU General Public License, version 2.",
        "credits": "By Felix Batusic. Thanks to Thomas Sulzbacher for the user interface of the first versions, and to Boris Baumann for the icon.",
    },
    "de": {
        "home": "Fountainizer – ein freier Editor für Drehbücher in Fountain",
        "plugins": "Plugins schreiben – Fountainizer",
        "description": "Ein freier Editor für Drehbücher und Hörspiele in Fountain, für Windows, Linux und macOS.",
        "nav_download": "Download",
        "nav_plugins": "Plugins",
        "nav_source": "Quellcode",
        "other": "English",
        "contents": "Inhalt",
        "license": "Freie Software unter der GNU General Public License, Version 2.",
        "credits": "Von Felix Batusic. Danke an Thomas Sulzbacher für die Oberfläche der ersten Versionen und an Boris Baumann für das Icon.",
    },
}


# ---- the page around the content ----------------------------------------------------------------------------------

def page(lang, kind, body):
    """A whole page: kind is "home" or "plugins"; the paths are relative, so the site works in any folder."""
    t = TEXTS[lang]
    other = "de" if lang == "en" else "en"
    depth = (1 if lang == "de" else 0) + (1 if kind == "plugins" else 0)
    root = "../" * depth or "./"
    here = "" if kind == "home" else "plugins/"
    home_link = root + ("de/" if lang == "de" else "")
    other_link = root + ("de/" if other == "de" else "") + here
    current = ' aria-current="page"'
    return f"""<!DOCTYPE html>
<html lang="{lang}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{t[kind]}</title>
<meta name="description" content="{t['description']}">
<link rel="alternate" hreflang="{other}" href="{other_link}">
<link rel="icon" href="{root}favicon.ico" sizes="any">
<link rel="icon" href="{root}assets/icon.png" type="image/png">
<link rel="stylesheet" href="{root}assets/style.css">
</head>
<body>
<div class="page">
<header class="top">
  <a class="brand" href="{home_link}"><img src="{root}assets/icon.png" alt="">Fountainizer</a>
  <nav>
    <a href="{home_link}#download"{current if kind == 'home' else ''}>{t['nav_download']}</a>
    <a href="{home_link}plugins/"{current if kind == 'plugins' else ''}>{t['nav_plugins']}</a>
    <a href="{GITHUB}">{t['nav_source']}</a>
    <a class="lang" href="{other_link}" hreflang="{other}" lang="{other}">{t['other']}</a>
  </nav>
</header>
<main>
{body}
</main>
<footer>
  <p>{t['license']} <a href="{GITHUB}">GitHub</a></p>
  <p>{t['credits']}</p>
</footer>
</div>
</body>
</html>
"""


# ---- Markdown -----------------------------------------------------------------------------------------------------

def slug(text):
    text = re.sub(r"<[^>]+>", "", text)
    text = re.sub(r"^\d+\.\s*", "", text)
    text = text.lower().replace("ä", "ae").replace("ö", "oe").replace("ü", "ue").replace("ß", "ss")
    return re.sub(r"[^a-z0-9]+", "-", text).strip("-")


def inline(text):
    """Inline code, links, bold and italics; everything else is escaped."""
    # code first, set aside, so that what is inside it stays as it is and bold may enclose it
    codes = []

    def keep(match):
        codes.append("<code>" + html.escape(match.group(1), quote=False) + "</code>")
        return f"\x00{len(codes) - 1}\x00"

    s = re.sub(r"`([^`]+)`", keep, text)
    s = html.escape(s, quote=False)
    s = re.sub(r"\[([^\]]+)\]\(([^)\s]+)\)", lambda m: f'<a href="{m.group(2)}">{m.group(1)}</a>', s)
    s = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", s)
    s = re.sub(r"(?<![\w*])\*(?!\s)(.+?)(?<!\s)\*(?![\w*])", r"<em>\1</em>", s)
    return re.sub(r"\x00(\d+)\x00", lambda m: codes[int(m.group(1))], s)


def code_block(lines, language):
    cls = f' class="language-{language}"' if language else ""
    return f"<pre><code{cls}>" + html.escape("\n".join(lines), quote=False) + "</code></pre>"


def table(rows):
    def cells(row):
        return [c.strip() for c in row.strip().strip("|").split("|")]
    head = cells(rows[0])
    out = ["<table>", "<thead><tr>" + "".join(f"<th>{inline(c)}</th>" for c in head) + "</tr></thead>", "<tbody>"]
    for row in rows[2:]:
        out.append("<tr>" + "".join(f"<td>{inline(c)}</td>" for c in cells(row)) + "</tr>")
    out.append("</tbody></table>")
    return "\n".join(out)


def blocks(lines):
    """Turns Markdown lines into HTML; returns the HTML and the second-level headings for the contents."""
    out = []
    toc = []
    i = 0
    paragraph = []

    def flush():
        if paragraph:
            out.append("<p>" + inline(" ".join(paragraph)) + "</p>")
            paragraph.clear()

    while i < len(lines):
        line = lines[i]
        fence = re.match(r"^```(\w*)\s*$", line)
        heading = re.match(r"^(#{1,4})\s+(.*)$", line)
        if fence:
            flush()
            j = i + 1
            while j < len(lines) and not lines[j].startswith("```"):
                j += 1
            out.append(code_block(lines[i + 1:j], fence.group(1)))
            i = j + 1
        elif heading:
            flush()
            level = len(heading.group(1))
            text = inline(heading.group(2))
            if level == 1:
                out.append(f"<h1>{text}</h1>")
            else:
                anchor = slug(heading.group(2))
                out.append(f'<h{level} id="{anchor}">{text}</h{level}>')
                if level == 2:
                    toc.append((anchor, re.sub(r"^\d+\.\s*", "", text)))
            i += 1
        elif line.startswith("|") and i + 1 < len(lines) and re.match(r"^\|[\s:|-]+\|\s*$", lines[i + 1]):
            flush()
            j = i
            while j < len(lines) and lines[j].startswith("|"):
                j += 1
            out.append(table(lines[i:j]))
            i = j
        elif re.match(r"^- ", line):
            flush()
            items = []
            while i < len(lines) and (lines[i].startswith("- ") or lines[i].startswith("  ") or
                                      (lines[i] == "" and i + 1 < len(lines) and lines[i + 1].startswith("  "))):
                if lines[i].startswith("- "):
                    items.append([lines[i][2:]])
                else:
                    items[-1].append(lines[i][2:] if lines[i].startswith("  ") else "")
                i += 1
            out.append("<ul>")
            for item in items:
                if any(l.startswith("```") for l in item):
                    inner, _ = blocks(item)
                    out.append("<li>" + inner + "</li>")
                else:
                    out.append("<li>" + inline(" ".join(l.strip() for l in item if l.strip())) + "</li>")
            out.append("</ul>")
        elif line.strip() == "":
            flush()
            i += 1
        else:
            paragraph.append(line.strip())
            i += 1
    flush()
    return "\n".join(out), toc


def manual(lang):
    source = (TOOLS / f"plugins.{lang}.md").read_text(encoding="utf-8").splitlines()
    body, toc = blocks(source)
    # the contents go right after the introduction, before the first numbered section
    contents = (f'<nav class="toc"><strong>{TEXTS[lang]["contents"]}</strong><ol>'
                + "".join(f'<li><a href="#{a}">{t}</a></li>' for a, t in toc) + "</ol></nav>")
    first = body.find("<h2 ")
    return body[:first] + contents + "\n" + body[first:] if first >= 0 else body


# ---- build --------------------------------------------------------------------------------------------------------

def write(path, text):
    target = SITE / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(text, encoding="utf-8")
    print("wrote", path)


def latest_release():
    """The version of the editor's latest release, from the Maven metadata of the repository group."""
    with urllib.request.urlopen(EDITOR + "/maven-metadata.xml", timeout=30) as response:
        release = ET.parse(response).findtext("versioning/release")
    if not release:
        sys.exit("The repository names no release of the editor.")
    return release


def metadata(path):
    """The Maven metadata of the editor (path "") or of one of its versions, from the repository group."""
    with urllib.request.urlopen(f"{EDITOR}/{path}maven-metadata.xml", timeout=30) as response:
        return ET.parse(response)


def version_key(version):
    """Sorts versions by their numbers: 1.10.0 after 1.9.0."""
    return [int(part) if part.isdigit() else 0 for part in version.removesuffix("-SNAPSHOT").split(".")]


def latest_snapshot(release):
    """
    The snapshot published last if its version is higher than the release: its version, the day it was published
    and the links to its files by "classifier.extension". None if there is none.
    """
    versions = [v.text for v in metadata("").iterfind("versioning/versions/version")]
    snapshots = {v: metadata(v + "/") for v in versions if v.endswith("-SNAPSHOT")}
    if not snapshots:
        return None
    # the one published last, which need not have the highest number (1.0.1-SNAPSHOT after 1.1.0-SNAPSHOT)
    # (the time of the files, not lastUpdated: the repository group gives every version the same lastUpdated)
    version, tree = max(snapshots.items(), key=lambda item: item[1].findtext("versioning/snapshot/timestamp") or "")
    if version_key(version) <= version_key(release):
        return None
    files = {}
    for entry in tree.iterfind("versioning/snapshotVersions/snapshotVersion"):
        classifier = entry.findtext("classifier")
        if classifier:
            extension = entry.findtext("extension")
            files[f"{classifier}.{extension}"] = (
                f"{EDITOR}/{version}/fountainizer-editor-{entry.findtext('value')}-{classifier}.{extension}")
    updated = tree.findtext("versioning/snapshot/timestamp") or ""
    return version, (updated[0:4], updated[4:6], updated[6:8]), files


def with_snapshot(home, snapshot, lang):
    """The start page with the development version filled in, or without it if there is none."""
    if snapshot is None:
        return re.sub(r"\n?<!--snapshot-->.*?<!--/snapshot-->\n?", "\n", home, flags=re.S)
    version, date, files = snapshot

    def link(match):
        if match.group(1) not in files:
            sys.exit(f"The snapshot {version} has no file {match.group(1)}.")
        return files[match.group(1)]

    home = re.sub(r"\{snapshot:([^}]+)\}", link, home)
    year, month, day = date
    day_text = f"{int(day)}. {int(month)}. {year}" if lang == "de" else f"{year}-{month}-{day}"
    home = home.replace("{snapshot-version}", version).replace("{snapshot-date}", day_text)
    return home.replace("<!--snapshot-->\n", "").replace("<!--/snapshot-->\n", "")


def main(args):
    if args[:1] == ["--guide"]:
        shutil.copyfile(args[1], TOOLS / "plugins.en.md")
    version = latest_release()
    snapshot = latest_snapshot(version)
    print("latest release:", version, "| development version:", snapshot[0] if snapshot else "none newer")
    for lang in ("en", "de"):
        prefix = "de/" if lang == "de" else ""
        home = (TOOLS / f"home.{lang}.html").read_text(encoding="utf-8")
        home = home.replace("{download}", f"{EDITOR}/{version}").replace("{version}", version)
        home = with_snapshot(home, snapshot, lang)
        write(prefix + "index.html", page(lang, "home", home))
        write(prefix + "plugins/index.html", page(lang, "plugins", manual(lang)))


if __name__ == "__main__":
    main(sys.argv[1:])
