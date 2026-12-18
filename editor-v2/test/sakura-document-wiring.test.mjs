import assert from "node:assert/strict";
import test from "node:test";
import { readFileSync } from "node:fs";

const html = readFileSync(
  new URL("../../src/main/assets/journal.html", import.meta.url),
  "utf8",
);
const activity = readFileSync(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalMainActivity.kt",
    import.meta.url,
  ),
  "utf8",
);
const bundle = readFileSync(
  new URL("../../src/main/assets/editor-v2.js", import.meta.url),
  "utf8",
);
const editorSource = readFileSync(
  new URL("../src/editor.mjs", import.meta.url),
  "utf8",
);

test("mounts the editor from the stored canonical document and saves drafts with it", () => {
  assert.match(
    html,
    /document:editorV2State\.document[\s\S]*?onChange:function\(htmlValue,markdownValue\)/,
  );
  assert.match(
    html,
    /document:editorV2CurrentDocument\(\)[\s\S]*?body:editorV2State\.markdown/,
  );
  assert.match(
    html,
    /editorV2HydrateStoredDocument\(\s*entry&&entry\.body_document/,
  );
  assert.match(
    html,
    /editorV2State\.document=editorV2CurrentDocument\(\)/,
  );
});

test("uses the document-aware Android bridge and keeps legacy fallback", () => {
  assert.match(
    html,
    /native\.editJournalEntryHtmlDocument\([\s\S]*?documentJson/,
  );
  assert.match(
    html,
    /native\.submitEditorEntryHtmlDocument\([\s\S]*?documentJson/,
  );
  assert.match(
    html,
    /else if\(editorV2State\.entryId&&native\.editJournalEntryHtml\)/,
  );
  assert.match(
    activity,
    /fun editJournalEntryHtmlDocument\(/,
  );
  assert.match(
    activity,
    /fun submitEditorEntryHtmlDocument\(/,
  );
  assert.match(activity, /localMetadataStore\.setBodyDocument\(/);
  assert.match(activity, /JournalDocumentDraftNormalizer\.normalize\(/);
});

test("ships SakuraDocument helpers in the rebuilt editor bundle", () => {
  assert.match(bundle, /xiaoying\.sakura-document/);
  assert.match(bundle, /migrateSakuraDocument/);
  assert.match(bundle, /hydrateSakuraDocumentMedia/);
  assert.match(bundle, /setDocument\(/);
});

test("only replaces HTML when a real SakuraDocument was supplied", () => {
  assert.match(
    editorSource,
    /const hasSuppliedDocument =[\s\S]*?suppliedDocument !== undefined[\s\S]*?suppliedDocument !== null/,
  );
  assert.match(
    editorSource,
    /const initialDocument = hasSuppliedDocument[\s\S]*?: \{ ok: false \}/,
  );
});
