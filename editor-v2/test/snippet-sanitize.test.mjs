import assert from "node:assert/strict";
import test from "node:test";
import fs from "node:fs";

import { sanitizeSnippetInnerHtml } from "../src/editor.mjs";

const inlineData = JSON.parse(
  fs.readFileSync(
    new URL("../data/inline_snippets.json", import.meta.url),
    "utf8",
  ),
);
const structureData = JSON.parse(
  fs.readFileSync(
    new URL("../data/structure_snippets.json", import.meta.url),
    "utf8",
  ),
);

const countStyles = (html) => (html.match(/style="/g) || []).length;
const countPaths = (html) => (html.match(/<path/g) || []).length;

function everySnippet() {
  const out = [];
  for (const category of inlineData.categories) {
    for (const snippet of category.snippets) {
      out.push({ id: `inline:${snippet.id}`, html: snippet.html });
    }
  }
  for (const category of structureData.categories) {
    for (const variant of category.variants) {
      out.push({
        id: `structure:${category.key}:${variant.id}`,
        html: variant.html,
      });
    }
  }
  return out;
}

test("every snippet keeps all inline styles through sanitizing", () => {
  const broken = [];
  for (const snippet of everySnippet()) {
    const clean = sanitizeSnippetInnerHtml(snippet.html);
    if (countStyles(clean) !== countStyles(snippet.html)) {
      broken.push(snippet.id);
    }
  }
  assert.deepEqual(broken, [], `样式被丢弃的片段: ${broken.join(", ")}`);
});

test("every snippet keeps all SVG paths through sanitizing", () => {
  const broken = [];
  for (const snippet of everySnippet()) {
    const clean = sanitizeSnippetInnerHtml(snippet.html);
    if (countPaths(clean) !== countPaths(snippet.html)) {
      broken.push(snippet.id);
    }
  }
  assert.deepEqual(broken, [], `SVG 被剥离的片段: ${broken.join(", ")}`);
});

test("no snippet relies on forbidden CSS values", () => {
  const bad = [];
  for (const snippet of everySnippet()) {
    if (/url\s*\(/i.test(snippet.html)) bad.push(`${snippet.id}: url()`);
    if (/!important/i.test(snippet.html)) {
      bad.push(`${snippet.id}: !important`);
    }
    if (/position\s*:\s*(fixed|sticky)/i.test(snippet.html)) {
      bad.push(`${snippet.id}: position fixed/sticky`);
    }
  }
  assert.deepEqual(bad, []);
});
