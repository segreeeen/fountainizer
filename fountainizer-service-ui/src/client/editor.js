// Browser editor for a shared Fountain document.
// Bundled with `npm run build` into src/main/resources/static/app/editor.js.
//
// Sync follows @codemirror/collab (server: CollabSocketHandler):
//   - local changes are pushed with the server version they are based on
//   - the server only accepts pushes based on its current version, otherwise it rejects them
//   - accepted updates are broadcast to everyone; collab rebases our unconfirmed changes onto them
//   - after a reconnect we say which version we have, the server sends what we missed and our
//     unconfirmed changes are pushed again, so nothing typed while offline is lost

import { EditorState, ChangeSet, RangeSetBuilder } from "@codemirror/state";
import {
    EditorView, Decoration, ViewPlugin, WidgetType, keymap,
    lineNumbers, highlightActiveLine, highlightActiveLineGutter, drawSelection
} from "@codemirror/view";
import { defaultKeymap, history, historyKeymap } from "@codemirror/commands";
import { collab, receiveUpdates, sendableUpdates, getSyncedVersion } from "@codemirror/collab";

const host = document.getElementById("editor");
const docId = host.dataset.docId;

const ui = {
    status: document.getElementById("status"),
    viewers: document.getElementById("viewers"),
    people: document.getElementById("people"),
    name: document.getElementById("name"),
};

// ---------------------------------------------------------------- identity

const NAME_KEY = "fountainizer.name"; // also written by the landing page
const guestName = "Guest " + Math.floor(100 + Math.random() * 900);
ui.name.value = localStorage.getItem(NAME_KEY) || "";
ui.name.placeholder = guestName;
ui.name.addEventListener("input", () => {
    localStorage.setItem(NAME_KEY, ui.name.value.trim());
    schedulePresence();
});
const myName = () => ui.name.value.trim() || guestName;

// Identifies our own updates in the collab protocol; unique per tab.
const clientID = (crypto.randomUUID ? crypto.randomUUID() : String(Math.random()).slice(2) + Date.now());

// ---------------------------------------------------------------- Fountain highlighting (line based)

const SCENE = /^(?:\.(?!\.)|(?:INT|EXT|EST|INT\.?\/EXT|I\/E)[ .])/i;
const TRANSITION = /^(?:[A-Z ]+TO:|>[^<]*)$/;
const CENTERED = /^>.*<$/;

function isCharacterLine(text) {
    const t = text.trim();
    if (t.startsWith("@")) return true;
    const name = t.replace(/\s*\(.*\)\s*\^?$/, ""); // "BOB (V.O.)"
    return /[A-Z]/.test(name) && name === name.toUpperCase() && !SCENE.test(t) && !TRANSITION.test(t);
}

const lineDeco = (cls) => Decoration.line({ class: cls });

function fountainDecorations(view) {
    const builder = new RangeSetBuilder();
    const doc = view.state.doc;
    let lastAdded = -1; // RangeSetBuilder needs strictly increasing positions

    for (const { from, to } of view.visibleRanges) {
        let line = doc.lineAt(from);
        // start at the beginning of the paragraph so dialogue is recognised
        for (let n = 0; line.number > 1 && n < 60; n++) {
            const prev = doc.line(line.number - 1);
            if (!prev.text.trim()) break;
            line = prev;
        }

        let inDialogue = false;
        let prevBlank = line.number === 1 || !doc.line(line.number - 1).text.trim();

        while (true) {
            const text = line.text;
            const blank = !text.trim();
            let cls = null;

            if (blank) {
                inDialogue = false;
            } else if (inDialogue) {
                cls = /^\s*\(.*\)\s*$/.test(text) ? "ftn-paren" : "ftn-dialogue";
            } else if (prevBlank) {
                const next = line.number < doc.lines ? doc.line(line.number + 1).text : "";
                if (text.startsWith("#")) cls = "ftn-section";
                else if (/^=(?!==)/.test(text)) cls = "ftn-synopsis";
                else if (SCENE.test(text)) cls = "ftn-scene";
                else if (CENTERED.test(text.trim())) cls = "ftn-centered";
                else if (TRANSITION.test(text.trim())) cls = "ftn-transition";
                else if (next.trim() && isCharacterLine(text)) { cls = "ftn-character"; inDialogue = true; }
            }

            if (cls && line.to >= from && line.from > lastAdded) {
                builder.add(line.from, line.from, lineDeco(cls));
                lastAdded = line.from;
            }
            prevBlank = blank;
            if (line.to >= to || line.number === doc.lines) break;
            line = doc.line(line.number + 1);
        }
    }
    return builder.finish();
}

const fountainHighlighting = ViewPlugin.fromClass(class {
    constructor(view) { this.decorations = fountainDecorations(view); }
    update(u) { if (u.docChanged || u.viewportChanged) this.decorations = fountainDecorations(u.view); }
}, { decorations: (v) => v.decorations });

// ---------------------------------------------------------------- remote carets & selections

let mySessionId = null;
let presence = { version: -1, sessions: {} }; // positions in server coordinates at presence.version

function hue(str) {
    let h = 0;
    for (let i = 0; i < str.length; i++) h = (h * 31 + str.charCodeAt(i)) >>> 0;
    return h % 360;
}
const colorOf = (sessionId) => `hsl(${hue(sessionId)} 65% 42%)`;

// Changes of recently received updates, so that presence from an older version can be mapped
// forward instead of flickering until the next presence message arrives.
const recent = []; // {version, desc}

function presenceToSyncedDesc(state) {
    const synced = getSyncedVersion(state);
    if (presence.version === synced) return { ok: true, desc: null };
    if (presence.version > synced) return { ok: false };
    const steps = recent.filter((r) => r.version >= presence.version && r.version < synced);
    if (steps.length !== synced - presence.version) return { ok: false };
    return { ok: true, desc: steps.map((r) => r.desc).reduce((a, b) => a.composeDesc(b)) };
}

// Our unconfirmed changes are not on the server yet; map positions through them.
function pendingDesc(state) {
    const pending = sendableUpdates(state);
    if (!pending.length) return null;
    return pending.map((u) => u.changes.desc).reduce((a, b) => a.composeDesc(b));
}
const serverToLocal = (state, pos) => { const d = pendingDesc(state); return d ? d.mapPos(pos, 1) : pos; };
const localToServer = (state, pos) => { const d = pendingDesc(state); return d ? d.invertedDesc.mapPos(pos, 1) : pos; };

class CaretWidget extends WidgetType {
    constructor(color, name) { super(); this.color = color; this.name = name; }
    eq(other) { return other.color === this.color && other.name === this.name; }
    toDOM() {
        const caret = document.createElement("span");
        caret.className = "remote-caret";
        caret.style.borderColor = this.color;
        const label = document.createElement("span");
        label.className = "remote-caret-label";
        label.style.background = this.color;
        label.textContent = this.name;
        caret.appendChild(label);
        return caret;
    }
    ignoreEvent() { return true; }
}

function remoteDecorations(state) {
    const toSynced = presenceToSyncedDesc(state);
    if (!toSynced.ok) return Decoration.none;

    const len = state.doc.length;
    const clamp = (p) => {
        const synced = toSynced.desc ? toSynced.desc.mapPos(p, 1) : p;
        return Math.max(0, Math.min(serverToLocal(state, synced), len));
    };
    const ranges = [];

    for (const [sessionId, p] of Object.entries(presence.sessions)) {
        if (sessionId === mySessionId || typeof p.caret !== "number") continue;
        const color = colorOf(sessionId);
        if (typeof p.from === "number" && typeof p.to === "number") {
            const from = clamp(p.from), to = clamp(p.to);
            if (from < to) {
                ranges.push(Decoration.mark({ class: "remote-selection", attributes: { style: `background:${color}33` } })
                    .range(from, to));
            }
        }
        ranges.push(Decoration.widget({ widget: new CaretWidget(color, p.name || "?"), side: 1 }).range(clamp(p.caret)));
    }
    return Decoration.set(ranges, true);
}

function renderPeople() {
    ui.people.replaceChildren(...Object.entries(presence.sessions)
        .filter(([id]) => id !== mySessionId)
        .map(([id, p]) => {
            const chip = document.createElement("span");
            chip.className = "person";
            chip.style.setProperty("--c", colorOf(id));
            chip.textContent = p.name || "?";
            return chip;
        }));
}

// ---------------------------------------------------------------- editor

let view = null;

function createState(content, version) {
    return EditorState.create({
        doc: content,
        extensions: [
            lineNumbers(),
            highlightActiveLineGutter(),
            highlightActiveLine(),
            drawSelection(),
            history(),
            keymap.of([...defaultKeymap, ...historyKeymap]),
            EditorView.lineWrapping,
            fountainHighlighting,
            collab({ startVersion: version, clientID }),
            EditorView.decorations.of((v) => remoteDecorations(v.state)),
            EditorView.updateListener.of((u) => {
                if (u.docChanged) { push(); updateStatus(); }
                if (u.docChanged || u.selectionSet) schedulePresence();
            }),
        ],
    });
}

// ---------------------------------------------------------------- connection

let ws = null;
let joined = false;      // server has answered our HELLO
let pushInFlight = false;
let retryDelay = 500;
let presenceSeq = 0;
let presenceTimer = null;

function send(msg) {
    if (ws && ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify(msg));
}

function connect() {
    const scheme = location.protocol === "https:" ? "wss" : "ws";
    ws = new WebSocket(`${scheme}://${location.host}/ws?doc=${encodeURIComponent(docId)}`);
    joined = false;
    pushInFlight = false;
    updateStatus();

    ws.onopen = () => {
        retryDelay = 500;
        send({ type: "HELLO", version: view ? getSyncedVersion(view.state) : null, name: myName() });
    };
    ws.onmessage = (ev) => {
        let msg;
        try { msg = JSON.parse(ev.data); } catch { return; }
        handle(msg);
    };
    ws.onclose = (ev) => {
        joined = false;
        if (ev.code === 4404) { setStatus("Document not found", "error"); return; }
        updateStatus();
        setTimeout(connect, retryDelay);
        retryDelay = Math.min(retryDelay * 2, 10_000);
    };
}

function handle(msg) {
    switch (msg.type) {
        case "WELCOME":
            mySessionId = msg.sessionId;
            break;

        case "FULL": {
            recent.length = 0;
            const state = createState(msg.content, msg.version);
            if (view) view.setState(state);
            else view = new EditorView({ state, parent: host });
            break;
        }

        case "JOINED":
            joined = true;
            pushInFlight = false;
            push();
            schedulePresence();
            updateStatus();
            break;

        case "UPDATES":
            receive(msg);
            break;

        case "PUSH_REJECTED":
            pushInFlight = false;
            if (!msg.invalid && view && getSyncedVersion(view.state) === msg.version) push();
            else resync();
            break;

        case "PRESENCE_STATE":
            presence = { version: msg.version, sessions: msg.sessions || {} };
            renderPeople();
            if (view) view.dispatch({}); // redraw remote carets
            break;

        case "VIEWERS":
            ui.viewers.textContent = String(msg.count);
            break;
    }
}

function receive(msg) {
    if (!view) return;
    const synced = getSyncedVersion(view.state);
    let updates = msg.updates;
    if (msg.version > synced) { resync(); return; }      // we missed something
    if (msg.version < synced) updates = updates.slice(synced - msg.version); // already have these
    if (!updates.length) return;

    let parsed;
    try {
        parsed = updates.map((u) => ({ clientID: u.clientID, changes: ChangeSet.fromJSON(u.changes) }));
    } catch (e) {
        console.warn("Invalid update from server", e);
        resync();
        return;
    }

    parsed.forEach((u, i) => recent.push({ version: synced + i, desc: u.changes.desc }));
    if (recent.length > 500) recent.splice(0, recent.length - 500);

    if (parsed.some((u) => u.clientID === clientID)) pushInFlight = false; // our push was accepted
    view.dispatch(receiveUpdates(view.state, parsed));
    push();
    updateStatus();
}

function push() {
    if (!view || !joined || pushInFlight) return;
    const updates = sendableUpdates(view.state);
    if (!updates.length) return;
    pushInFlight = true;
    send({
        type: "PUSH",
        version: getSyncedVersion(view.state),
        updates: updates.map((u) => ({ clientID: u.clientID, changes: u.changes.toJSON() })),
    });
}

/** Last resort: drop local state and load the server's document. */
function resync() {
    console.warn("Resyncing document from server");
    pushInFlight = false;
    send({ type: "HELLO", version: null, name: myName() });
}

function schedulePresence() {
    clearTimeout(presenceTimer);
    presenceTimer = setTimeout(sendPresence, 50);
}

function sendPresence() {
    if (!view || !joined) return;
    const state = view.state;
    const sel = state.selection.main;
    send({
        type: "PRESENCE",
        seq: ++presenceSeq,
        version: getSyncedVersion(state),
        name: myName(),
        anchor: localToServer(state, sel.anchor),
        head: localToServer(state, sel.head),
    });
}

// ---------------------------------------------------------------- PDF export

// Following the link would start a navigation, and browsers abort open WebSockets when that happens
// (even if it ends up as a download). So the PDF is fetched in the background and saved from a blob.
const pdfButton = document.getElementById("pdf");
pdfButton.addEventListener("click", async (ev) => {
    ev.preventDefault();
    if (pdfButton.dataset.busy) return;
    pdfButton.dataset.busy = "1";
    const label = pdfButton.textContent;
    pdfButton.textContent = "PDF…";
    try {
        const res = await fetch(pdfButton.href);
        if (!res.ok || !(res.headers.get("content-type") || "").includes("pdf")) {
            throw new Error(`HTTP ${res.status}`);
        }
        const url = URL.createObjectURL(await res.blob());
        const a = document.createElement("a");
        a.href = url;
        a.download = pdfButton.dataset.filename || "script.pdf";
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(url), 60_000);
    } catch (e) {
        console.error("PDF export failed", e);
        alert("Could not create the PDF. Please try again.");
    } finally {
        pdfButton.textContent = label;
        delete pdfButton.dataset.busy;
    }
});

// ---------------------------------------------------------------- status

function setStatus(text, kind) {
    ui.status.textContent = text;
    ui.status.dataset.kind = kind;
}

function updateStatus() {
    const pending = view ? sendableUpdates(view.state).length : 0;
    if (!ws || ws.readyState !== WebSocket.OPEN || !joined) {
        setStatus(pending ? "Offline – changes will be sent on reconnect" : "Connecting…", "offline");
    } else {
        setStatus(pending ? "Saving…" : "Saved", pending ? "busy" : "ok");
    }
}

connect();
