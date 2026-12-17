import assert from "node:assert/strict";
import test from "node:test";

import {
  buildPolishStyleBlock,
  buildJournalThemeStyleBlock,
  parseJournalThemeStyleBlock,
  scopeJournalThemeCss,
} from "../src/editor.mjs";

test("scopes an imported stylesheet to one post theme", () => {
  const result = scopeJournalThemeCss(
    ".journal-document { --paper: #fff; } h1 { color: #222; }",
    "custom-a",
  );

  assert.equal(result.ok, true);
  assert.match(
    result.css,
    /\.journal-document\[data-theme="custom-a"\]\s*\{/,
  );
  assert.match(
    result.css,
    /\.journal-document\[data-theme="custom-a"\] h1\s*\{/,
  );
});

test("rejects external and document-wide CSS", () => {
  assert.equal(
    scopeJournalThemeCss("@import url(https://example.com/a.css);", "a").ok,
    false,
  );
  assert.equal(
    scopeJournalThemeCss("html, body { display: none; }", "a").ok,
    false,
  );
  assert.equal(
    scopeJournalThemeCss(".journal-document { background: url(x.png); }", "a")
      .ok,
    false,
  );
});

test("round-trips a per-post stylesheet block", () => {
  const block = buildJournalThemeStyleBlock(
    "custom-a",
    ".journal-document { --paper: #fff; }",
  );
  const parsed = parseJournalThemeStyleBlock(block);

  assert.equal(parsed.ok, true);
  assert.equal(parsed.themeId, "custom-a");
  assert.match(parsed.css, /--paper: #fff/);
});

test("allows complete post layout and decorative CSS", () => {
  const result = scopeJournalThemeCss(
    [
      ".journal-document { display: grid; column-count: 2;",
      "  background-image: linear-gradient(#fff, #eee); }",
      "h1::after { content: \"\"; display: block; width: 48px;",
      "  height: 3px; margin-top: 12px; background: #b24e63; }",
      "p:first-of-type { font-size: 18px; box-shadow: 0 8px 20px #0001; }",
    ].join("\n"),
    "custom-rich",
  );

  assert.equal(result.ok, true);
  assert.match(result.css, /h1::after/);
  assert.match(result.css, /linear-gradient/);
  assert.match(result.css, /column-count: 2/);
});

test("keeps every post rule inside the themed journal document", () => {
  const result = scopeJournalThemeCss(
    [
      "* { box-sizing: border-box; }",
      "p { margin: 0 0 1em; }",
      ".journal-tool { position: relative; }",
      ".journal-capture-card { color: red; }",
    ].join("\n"),
    "isolated-post",
  );

  assert.equal(result.ok, true);
  assert.match(
    result.css,
    /^\.journal-document\[data-theme="isolated-post"\] \* \{/,
  );
  assert.match(
    result.css,
    /\.journal-document\[data-theme="isolated-post"\] p \{/,
  );
  assert.match(
    result.css,
    /\.journal-document\[data-theme="isolated-post"\] \.journal-tool \{/,
  );
  assert.doesNotMatch(result.css, /(^|\n)(?:html|body|\.capture-card)\b/);
  assert.equal(
    scopeJournalThemeCss(".capture-card { display: none; }", "isolated-post")
      .ok,
    false,
  );
  assert.equal(
    scopeJournalThemeCss(
      "@media (min-width: 700px) { p { color: red; } }",
      "isolated-post",
    ).ok,
    false,
  );
});

test("scopes every generated polish rule to one post element", () => {
  const block = buildPolishStyleBlock({
    "block-a": "color: red;",
    "block-b": "margin-top: 12px;",
  });

  assert.match(
    block,
    /\.journal-document \[data-polish-id="block-a"\] \{ color: red;? \}/,
  );
  assert.match(
    block,
    /\.journal-document \[data-polish-id="block-b"\] \{ margin-top: 12px;? \}/,
  );
  assert.doesNotMatch(block, /(^|\n)(?:html|body|\.journal-tool)\b/);
});
