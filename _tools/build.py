#!/usr/bin/env python3
"""
Builds the website from the files in this folder:

    home.en.html, home.de.html     the start pages (HTML without header and footer)
    plugins.en.md, plugins.de.md   the guide for plugin authors (Markdown)
    devs.en.md                     the handbook for developers of Fountainizer (Markdown; English only)
    changes.en.md, changes.de.md   what changed in each version (Markdown)
    guide.en.html, guide.de.html   the guide of the editor (menu Help), made from the editor by --changelog

and writes index.html, plugins/index.html, devs/index.html, changes/index.html and guide/index.html, and the same in de/.

    python3 _tools/build.py                     build
    python3 _tools/build.py --guide PATH        copy PATH (docs/plugins/GUIDE.md of the main branch) to plugins.en.md
                                                first
    python3 _tools/build.py --devs PATH         copy PATH (docs/DEVELOPERS.md of the main branch) to devs.en.md
    python3 _tools/build.py --changelog FOLDER  copy CHANGELOG.md and CHANGELOG.de.md of the main branch in FOLDER to
                                                changes.en.md and changes.de.md first (and docs/DEVELOPERS.md in it to
                                                devs.en.md), and make guide.en.html and
                                                guide.de.html from the guide of the editor in FOLDER, with the
                                                default shortcuts

The download links on the start pages search the repository for the newest file: {release:CLASSIFIER.EXTENSION} in
home.*.html stands for the link to the latest release of the editor, {snapshot:CLASSIFIER.EXTENSION} for the newest
snapshot. They need no new build of the site after a release.

The Markdown reader knows what the guide uses: headings, paragraphs, lists (also with code inside), tables, fenced
code, and inline code, bold, italics and links. Nothing else is needed, so nothing else has to be installed.
"""

import html
import re
import shutil
import sys
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
SITE = TOOLS.parent
GITHUB = "https://github.com/segreeeen/fountainizer"
SEARCH = "https://nx.felixb.at/service/rest/v1/search/assets/download"

TEXTS = {
    "en": {
        "home": "Fountainizer – a free editor for Fountain screenplays",
        "plugins": "Writing plugins – Fountainizer",
        "devs": "Developer handbook – Fountainizer",
        "changes": "Changes – Fountainizer",
        "guide": "Guide – Fountainizer",
        "description": "A free editor for screenplays and audio dramas written in Fountain, for Windows, Linux and macOS.",
        "nav_download": "Download",
        "nav_guide": "Guide",
        "nav_plugins": "Plugins",
        "nav_devs": "For developers",
        "nav_changes": "Changes",
        "nav_source": "Source",
        "other": "Deutsch",
        "contents": "Contents",
        "license": "Free software under the GNU General Public License, version 2.",
        "credits": "By Felix Batusic. Thanks to Thomas Sulzbacher for the user interface of the first versions, and to Boris Baumann for the icon.",
    },
    "de": {
        "home": "Fountainizer – ein freier Editor für Drehbücher in Fountain",
        "plugins": "Plugins schreiben – Fountainizer",
        "devs": "Entwicklerhandbuch – Fountainizer",
        "changes": "Änderungen – Fountainizer",
        "guide": "Anleitung – Fountainizer",
        "description": "Ein freier Editor für Drehbücher und Hörspiele in Fountain, für Windows, Linux und macOS.",
        "nav_download": "Download",
        "nav_guide": "Anleitung",
        "nav_plugins": "Plugins",
        "nav_devs": "Entwickler",
        "nav_changes": "Änderungen",
        "nav_source": "Quellcode",
        "other": "English",
        "contents": "Inhalt",
        "devs_note": "Dieses Handbuch gibt es nur auf Englisch.",
        "license": "Freie Software unter der GNU General Public License, Version 2.",
        "credits": "Von Felix Batusic. Danke an Thomas Sulzbacher für die Oberfläche der ersten Versionen und an Boris Baumann für das Icon.",
    },
}


# ---- the page around the content ----------------------------------------------------------------------------------

def page(lang, kind, body):
    """A whole page: kind is "home", "guide", "plugins", "devs" or "changes"; the paths are relative, so the site works in any folder."""
    t = TEXTS[lang]
    other = "de" if lang == "en" else "en"
    depth = (1 if lang == "de" else 0) + (0 if kind == "home" else 1)
    root = "../" * depth or "./"
    here = "" if kind == "home" else kind + "/"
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
    <a href="{home_link}guide/"{current if kind == 'guide' else ''}>{t['nav_guide']}</a>
    <a href="{home_link}plugins/"{current if kind == 'plugins' else ''}>{t['nav_plugins']}</a>
    <a href="{home_link}devs/"{current if kind == 'devs' else ''}>{t['nav_devs']}</a>
    <a href="{home_link}changes/"{current if kind == 'changes' else ''}>{t['nav_changes']}</a>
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
        elif re.match(r"^(- |\d+\. )", line):
            flush()
            ordered = not line.startswith("- ")
            marker = re.compile(r"^\d+\. " if ordered else r"^- ")
            start = int(line.split(".")[0]) if ordered else 1
            items = []  # (width of the marker, lines of the item without it)
            while i < len(lines):
                current = marker.match(lines[i])
                if current:
                    items.append((current.end(), [lines[i][current.end():]]))
                elif items and lines[i].startswith(" " * items[-1][0]) and lines[i].strip():
                    items[-1][1].append(lines[i][items[-1][0]:])
                elif (items and lines[i] == "" and i + 1 < len(lines)
                      and (lines[i + 1].startswith(" " * items[-1][0]) or marker.match(lines[i + 1]))):
                    items[-1][1].append("")  # a blank line inside the item, or between two items
                else:
                    break
                i += 1
            tag = "ol" if ordered else "ul"
            out.append(f'<ol start="{start}">' if ordered and start != 1 else f"<{tag}>")
            for _, item in items:
                while item and item[-1] == "":
                    item.pop()
                nested = any(l == "" or l.startswith("```") or re.match(r"^(- |\d+\. )", l) for l in item[1:])
                if nested:
                    inner, _ = blocks(item)
                    out.append("<li>" + inner + "</li>")
                else:
                    out.append("<li>" + inline(" ".join(l.strip() for l in item if l.strip())) + "</li>")
            out.append(f"</{tag}>")
        elif line.strip() == "":
            flush()
            i += 1
        else:
            paragraph.append(line.strip())
            i += 1
    flush()
    return "\n".join(out), toc


def document(lang, source):
    """A document with its contents: they go right after the introduction, before the first section."""
    body, toc = blocks(source)
    contents = (f'<nav class="toc"><strong>{TEXTS[lang]["contents"]}</strong><ol>'
                + "".join(f'<li><a href="#{a}">{t}</a></li>' for a, t in toc) + "</ol></nav>")
    first = body.find("<h2 ")
    return body[:first] + contents + "\n" + body[first:] if first >= 0 else body


def manual(lang):
    return document(lang, (TOOLS / f"plugins.{lang}.md").read_text(encoding="utf-8").splitlines())


def devs(lang):
    """The handbook for developers, in English for both languages; the German page says so."""
    source = (TOOLS / "devs.en.md").read_text(encoding="utf-8").replace("](plugins/GUIDE.md)", "](../plugins/)")
    body = document(lang, source.splitlines())
    if lang == "de":
        body = body.replace("</h1>", f"</h1>\n<p><em>{TEXTS[lang]['devs_note']}</em></p>", 1)
    return body


def changes(lang):
    """The changes of every version, newest first, as written in the changelog; each version has its number as
    anchor: changes/#1.0.1."""
    body = blocks((TOOLS / f"changes.{lang}.md").read_text(encoding="utf-8").splitlines())[0]
    return re.sub(r'<h2 id="[^"]*">(\d+(?:\.\d+)*)', r'<h2 id="\1">\1', body)


# ---- the guide of the editor -------------------------------------------------------------------------------------

EDITOR = "fountainizer-gui-editorui/src/main"
GUIDE_FOLDER = EDITOR + "/resources/at/felixb/fountainizer/ui/editorui/help"
ACTIONS = EDITOR + "/java/at/felixb/fountainizer/ui/editorui/settings/EditorAction.java"
MESSAGE_KEYS = EDITOR + "/java/at/felixb/fountainizer/ui/editorui/common/MessageKey.java"
MESSAGES = EDITOR + "/resources/at/felixb/fountainizer/ui/editorui/common/messages{}.properties"

# what the editor says above its list of shortcuts, and what the website says instead
SHORTCUTS_INTRO = {
    "en": "The shortcuts as the editor has them at first; on macOS ⌘ takes the place of Ctrl. They can be changed "
          "under <b>File › Settings… › Shortcuts</b>, and the guide in the editor lists them as they are set.",
    "de": "Die Tastenkürzel, wie der Editor sie anfangs hat; unter macOS steht ⌘ an der Stelle von Strg. Sie lassen "
          "sich unter <b>Datei › Einstellungen… › Tastenkürzel</b> ändern, und die Anleitung im Editor zeigt sie so, "
          "wie sie eingestellt sind.",
}
KEY_NAMES = {
    "en": {"Shortcut": "Ctrl", "Plus": "+", "Minus": "-", "Comma": ",", "Up": "↑", "Down": "↓"},
    "de": {"Shortcut": "Strg", "Ctrl": "Strg", "Shift": "Umschalt", "Space": "Leertaste", "Plus": "+", "Minus": "-",
           "Comma": ",", "Up": "↑", "Down": "↓"},
}


def messages(source, lang):
    """The texts of the editor in lang, by their key, the English ones where German has none."""
    texts = {}
    for suffix in ("", "_de") if lang == "de" else ("",):
        for line in (source / MESSAGES.format(suffix)).read_text(encoding="utf-8").splitlines():
            if "=" in line and not line.lstrip().startswith("#"):
                key, value = line.split("=", 1)
                texts[key.strip()] = value.strip().encode("latin-1", "backslashreplace").decode("unicode_escape")
    return texts


def default_shortcuts(source, lang):
    """The default shortcuts of the editor as tables, one per group, as the guide in the editor shows them."""
    keys = dict(re.findall(r"^\s+([A-Z_]+)\(\"([^\"]+)\"\)", (source / MESSAGE_KEYS).read_text(encoding="utf-8"),
                           re.M))
    text = messages(source, lang)
    java = (source / ACTIONS).read_text(encoding="utf-8")
    groups = dict(re.findall(r"^\s+([A-Z]+)\(MessageKey\.([A-Z_]+)\)", java, re.M))
    out = []
    group = None
    for name, grp, shortcut, key in re.findall(
            r"^\s+([A-Z_]+)\(Group\.([A-Z]+),\s*(null|\"[^\"]*\"),\s*MessageKey\.([A-Z_]+)", java, re.M):
        if shortcut == "null":
            continue
        if grp != group:
            if group is not None:
                out.append("</table>")
            group = grp
            out.append(f"<h3>{html.escape(text[keys[groups[grp]]])}</h3>\n<table class=\"keys\">")
        keys_text = "+".join(KEY_NAMES[lang].get(k, k) for k in shortcut.strip('"').split("+"))
        label = text[keys[key]].replace("…", "")
        out.append(f"<tr><td>{html.escape(label)}</td><td><kbd>{html.escape(keys_text)}</kbd></td></tr>")
    if group is not None:
        out.append("</table>")
    return "\n".join(out)


def make_guide(source, lang):
    """The body of the guide of the editor for the website: without its own style and script, with the default
    shortcuts."""
    page_html = (source / GUIDE_FOLDER / f"guide.{lang}.html").read_text(encoding="utf-8")
    body = page_html[page_html.index("<body>") + len("<body>"):]
    body = re.sub(r"<script>.*", "", body, flags=re.S).strip()
    body = re.sub(r'\s*onclick="[^"]*"', "", body)
    body = body.replace("<nav>", '<nav class="toc guide-toc">', 1)
    body = re.sub(r"<p>[^<]*(?:<b>[^<]*</b>[^<]*)*</p>\s*<!-- shortcuts -->",
                  f"<p>{SHORTCUTS_INTRO[lang]}</p>\n" + default_shortcuts(source, lang).replace("\\", "\\\\"), body)
    assert "<!-- shortcuts -->" not in body, "the list of shortcuts was not put into the guide"
    (TOOLS / f"guide.{lang}.html").write_text('<div class="guide">\n' + body + "\n</div>\n", encoding="utf-8")


# ---- build --------------------------------------------------------------------------------------------------------

def write(path, text):
    target = SITE / path
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(text, encoding="utf-8")
    print("wrote", path)


def download(match):
    """The link that downloads the newest file of the editor with that classifier and extension."""
    kind, classifier, extension = match.group(1), match.group(2), match.group(3)
    prerelease = "true" if kind == "snapshot" else "false"
    return (f"{SEARCH}?repository=fountainizer&amp;group=at.felixb&amp;name=fountainizer-editor&amp;sort=version"
            f"&amp;prerelease={prerelease}&amp;maven.classifier={classifier}&amp;maven.extension={extension}")


def with_downloads(home):
    """The start page with its download links."""
    return re.sub(r"\{(release|snapshot):([^.}]+)\.([^}]+)\}", download, home)


def main(args):
    if args[:1] == ["--guide"]:
        shutil.copyfile(args[1], TOOLS / "plugins.en.md")
    if args[:1] == ["--devs"]:
        shutil.copyfile(args[1], TOOLS / "devs.en.md")
    if args[:1] == ["--changelog"]:
        shutil.copyfile(Path(args[1]) / "docs" / "DEVELOPERS.md", TOOLS / "devs.en.md")
        shutil.copyfile(Path(args[1]) / "CHANGELOG.md", TOOLS / "changes.en.md")
        shutil.copyfile(Path(args[1]) / "CHANGELOG.de.md", TOOLS / "changes.de.md")
        for lang in ("en", "de"):
            make_guide(Path(args[1]), lang)
    for lang in ("en", "de"):
        prefix = "de/" if lang == "de" else ""
        home = with_downloads((TOOLS / f"home.{lang}.html").read_text(encoding="utf-8"))
        write(prefix + "index.html", page(lang, "home", home))
        write(prefix + "guide/index.html", page(lang, "guide", (TOOLS / f"guide.{lang}.html").read_text(encoding="utf-8")))
        write(prefix + "plugins/index.html", page(lang, "plugins", manual(lang)))
        write(prefix + "devs/index.html", page(lang, "devs", devs(lang)))
        write(prefix + "changes/index.html", page(lang, "changes", changes(lang)))


if __name__ == "__main__":
    main(sys.argv[1:])
