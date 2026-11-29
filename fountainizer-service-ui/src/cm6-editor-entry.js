// This file is bundled by esbuild into:
// src/main/resources/static/assets/cm6-editor-bundle.js
//
// It must export exactly what your HTML imports.

export {
    EditorState,
    StateEffect,
    StateField,
    Compartment
} from "@codemirror/state";

export {
    EditorView,
    Decoration,
    WidgetType,
    keymap,
    lineNumbers,
    highlightActiveLineGutter
} from "@codemirror/view";

export {
    defaultKeymap,
    history,
    historyKeymap
} from "@codemirror/commands";

export { indentOnInput } from "@codemirror/language";
export { markdown } from "@codemirror/lang-markdown";