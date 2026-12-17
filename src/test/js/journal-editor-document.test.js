const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");

const context = { window: {} };
vm.runInNewContext(
  fs.readFileSync(
    "src/main/assets/journal-editor.js",
    "utf8",
  ),
  context,
);
const codec = context.window.JournalEditorDocument;

const source = [
  "Morning walk.",
  "",
  "![River](attachment:image-a)",
  "",
  ':::gallery layout="carousel"',
  "![Tree](attachment:image-b)",
  "![Sky](attachment:image-c)",
  ":::",
  "",
  ":::callout",
  "Bring water.",
  ":::",
  "",
  "---",
  "",
  "Done.",
].join("\n");

const blocks = codec.parse(source);
assert.deepEqual(
  Array.from(blocks, (block) => block.type),
  ["text", "image", "gallery", "callout", "divider", "text"],
);
assert.equal(blocks[1].attachmentId, "image-a");
assert.equal(blocks[2].layout, "carousel");
assert.equal(blocks[2].items.length, 2);
assert.equal(blocks[3].type, "callout");
assert.equal(blocks[3].text, "Bring water.");
assert.equal(blocks[4].type, "divider");
assert.equal(codec.serialize(blocks), source);

const unknown = "## Existing heading\n\n- item one\n- item two";
assert.equal(codec.serialize(codec.parse(unknown)), unknown);

const journalHtml = fs.readFileSync("src/main/assets/journal.html", "utf8");
const compactBodyRule = journalHtml.match(
  /html\[data-card-density=compact\]\s+\.entry-body\s*\{([\s\S]*?)\}/,
)?.[1];
assert.ok(compactBodyRule, "compact card density body rule should exist");
assert.doesNotMatch(
  compactBodyRule,
  /font-size\s*:/,
  "compact card density must not shrink the journal font",
);

const themeCss = fs.readFileSync("src/main/assets/journal-theme.css", "utf8");
assert.doesNotMatch(
  themeCss,
  /font-size\s*:/i,
  "built-in post themes must preserve the shared reading font size",
);

assert.match(journalHtml, /--meta-accent:#8b5567/);
assert.match(
  journalHtml,
  /\.journal-tool\{[\s\S]*?min-height:44px/,
);
assert.match(
  journalHtml,
  /\.entry-filter\{[\s\S]*?height:44px/,
);
assert.match(
  journalHtml,
  /\.time::after\{[^}]*inset:-15px -4px/,
);
assert.match(
  journalHtml,
  /\.audio-play-button\{[\s\S]*?width:44px;height:44px/,
);
assert.match(
  journalHtml,
  /\.video-fullscreen-trigger::after\{[^}]*inset:-6px/,
);
assert.match(
  journalHtml,
  /\.icon-button\{[^}]*width:44px;height:44px/,
);
assert.match(
  journalHtml,
  /\.setup-card button\{min-height:44px\}/,
);
assert.match(
  journalHtml,
  /aria-label="Pairing invite from the other phone"/,
);
assert.match(
  journalHtml,
  /aria-label="MCP client name"/,
);
assert.match(
  journalHtml,
  /aria-label="Reading font size"/,
);
assert.match(journalHtml, /function rememberEditorV2Focus\(/);
assert.match(
  journalHtml,
  /function restoreEditorV2Focus\(/,
);
assert.match(
  journalHtml,
  /function closeEditorV2TopmostOverlay\(/,
);
assert.match(
  journalHtml,
  /if\(!closeEditorV2TopmostOverlay\(\)\)closeEditorV2\(\)/,
);
assert.match(
  journalHtml,
  /window\.handleAndroidBack&&window\.handleAndroidBack\(\)/,
);
assert.match(journalHtml, /closeEditorDraftRecovery\(\)/);
assert.match(journalHtml, /closeCalendarDateComposer\(\)/);
assert.match(journalHtml, /closePlacePicker\(\)/);
assert.match(journalHtml, /keyboardBottom>0&&native\.hideKeyboard/);
assert.match(journalHtml, /id="timelineMapTabMap"/);
assert.match(journalHtml, /id="timelineMapTabIndex"/);
assert.match(journalHtml, /data-timeline-map-filter="place"/);
assert.match(journalHtml, /data-timeline-map-filter="route"/);
assert.match(journalHtml, /function timelineMapIndexEntries\(mapped,routes\)/);
assert.match(
  journalHtml,
  /return entries\.map\(function\(entry\)\{[\s\S]*?item\.entry===entry/,
);
assert.match(
  journalHtml,
  /data-timeline-map-route=/,
  "route index details should offer the full route viewer",
);
assert.match(
  journalHtml,
  /\.timeline-map-filter\{[\s\S]*?min-height:44px/,
);
assert.match(
  journalHtml,
  /\.timeline-map-index-item\{[\s\S]*?min-height:64px/,
);
assert.match(journalHtml, /function renderYingDangerReview\(/);
assert.match(journalHtml, /data-confirm-armed/);
assert.match(journalHtml, /native\.applyYingDangerousMutation/);
assert.match(journalHtml, /Nothing changes until you confirm/);
assert.match(journalHtml, /id="modelHealthPanel"/);
assert.match(journalHtml, /function startModelHealthTest\(/);
assert.match(journalHtml, /native\.testYingModelHealth/);
assert.match(journalHtml, /native\.testGeminiNanoHealth/);
assert.match(journalHtml, /modelHealthResults\["gemini-nano"\]/);
assert.match(journalHtml, /onYingModelHealth:function/);
assert.match(journalHtml, /Ying ready/);

const mainScriptStart = journalHtml.lastIndexOf("<script>");
const mainScriptEnd = journalHtml.indexOf("</script>", mainScriptStart);
assert.ok(mainScriptStart >= 0 && mainScriptEnd > mainScriptStart);
assert.doesNotThrow(
  () => new Function(
    journalHtml.slice(mainScriptStart + "<script>".length, mainScriptEnd),
  ),
  "journal main script should parse",
);
