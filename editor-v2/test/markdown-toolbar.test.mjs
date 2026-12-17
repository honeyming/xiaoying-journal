import assert from "node:assert/strict";
import test from "node:test";

import * as editor from "../src/editor.mjs";

test("wraps selected Markdown text for bold", () => {
  const result = editor.applyMarkdownEdit("hello world", 6, 11, "bold");

  assert.equal(result.value, "hello **world**");
  assert.deepEqual([result.selectionStart, result.selectionEnd], [8, 13]);
});

test("prefixes every selected Markdown line as a list", () => {
  const result = editor.applyMarkdownEdit("one\ntwo", 0, 7, "bullet-list");

  assert.equal(result.value, "- one\n- two");
});

test("inserts a Markdown divider on its own paragraph", () => {
  const result = editor.applyMarkdownEdit("before", 6, 6, "divider");

  assert.equal(result.value, "before\n\n---\n\n");
});

test("wraps selected Markdown text in a fenced code block", () => {
  const result = editor.applyMarkdownEdit(
    "alpha\nbeta",
    0,
    10,
    "code-block",
  );

  assert.equal(result.value, "```\nalpha\nbeta\n```");
  assert.deepEqual([result.selectionStart, result.selectionEnd], [4, 14]);
});

test("inserts a Markdown image and selects its URL", () => {
  const result = editor.applyMarkdownEdit("cover", 0, 5, "image");

  assert.equal(result.value, "![cover](https://)");
  assert.deepEqual([result.selectionStart, result.selectionEnd], [9, 17]);
});

test("inserts a Markdown table template", () => {
  const result = editor.applyMarkdownEdit("", 0, 0, "table");

  assert.match(result.value, /\| Column 1 \| Column 2 \|/);
  assert.match(result.value, /\| --- \| --- \|/);
  assert.match(result.value, /\| Text \| Text \|/);
});
