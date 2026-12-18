import assert from "node:assert/strict";
import test from "node:test";
import {
  CSS_QUICK_ACTIONS,
  HTML_INSERT_ACTIONS,
  HTML_WRAP_ACTIONS,
  cssQuickAction,
  htmlInsertAction,
  htmlWrapAction,
  mergeCssDeclarations,
} from "../src/snippets.mjs";

test("exposes the deduplicated HTML element library", () => {
  assert.deepEqual(
    HTML_INSERT_ACTIONS.map((item) => item.id),
    [
      "lead",
      "highlight",
      "closing",
      "section",
      "steps",
      "key-points",
      "checklist",
      "columns",
      "columns-3",
      "table",
      "table-3x3",
      "table-4x3",
      "mind-map",
      "divider",
      "quote-card",
      "callout",
      "tip",
      "caption",
      "article-starter",
    ],
  );
  assert.equal(
    new Set(HTML_INSERT_ACTIONS.map((item) => item.id)).size,
    HTML_INSERT_ACTIONS.length,
  );
  assert.deepEqual(
    [...new Set(HTML_INSERT_ACTIONS.map((item) => item.group))],
    ["Writing", "Structure", "Emphasis", "Template"],
  );
});

test("exposes four selection wrappers without arbitrary markup", () => {
  assert.deepEqual(
    HTML_WRAP_ACTIONS.map((item) => item.id),
    ["callout", "quote-card", "highlight", "link-card"],
  );
  assert.equal(htmlWrapAction("missing"), null);
});

test("keeps CSS quick actions scoped and validated", () => {
  assert.ok(CSS_QUICK_ACTIONS.selection.length >= 15);
  assert.equal(
    cssQuickAction("selection", "rose").css,
    "color: #9b4e67;",
  );
  assert.equal(cssQuickAction("block", "soft-card").scope, "block");
  assert.equal(cssQuickAction("selection", "missing"), null);
  assert.equal(cssQuickAction("whole-post", "rose"), null);
  assert.equal(CSS_QUICK_ACTIONS.wholePost, undefined);
});

test("looks up only declared HTML actions", () => {
  assert.equal(htmlInsertAction("divider").id, "divider");
  assert.equal(htmlInsertAction("unknown"), null);
});

test("merges quick text changes without dropping earlier declarations", () => {
  assert.equal(
    mergeCssDeclarations(
      "font-size: 1.14em;",
      "color: #9b4e67;",
    ),
    "font-size: 1.14em; color: #9b4e67;",
  );
  assert.equal(
    mergeCssDeclarations(
      "font-size: 1.14em; color: #332d2f;",
      "font-size: 1.2em;",
    ),
    "font-size: 1.2em; color: #332d2f;",
  );
});
