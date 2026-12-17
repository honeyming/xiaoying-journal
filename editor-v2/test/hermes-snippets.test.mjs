import assert from "node:assert/strict";
import fs from "node:fs";
import test from "node:test";

import {
  INLINE_SNIPPETS,
  STRUCTURE_SNIPPETS,
  findSnippet,
  snippetCategories,
} from "../src/hermes-snippets.mjs";
import { SVG_ACCESSORIES } from "../src/svg-accessories.mjs";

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
const svgData = JSON.parse(
  fs.readFileSync(
    new URL("../data/sakura_svg_accessories.json", import.meta.url),
    "utf8",
  ),
);
const expectedInline = inlineData.categories.reduce(
  (total, category) => total + category.snippets.length,
  0,
);
const suppliedStructure = structureData.categories.reduce(
  (total, category) => total + category.variants.length,
  0,
);
const expectedStructure = suppliedStructure + SVG_ACCESSORIES.length;

test("loads every supplied snippet", () => {
  assert.equal(INLINE_SNIPPETS.length, expectedInline);
  assert.equal(STRUCTURE_SNIPPETS.length, expectedStructure);
  assert.equal(
    new Set(STRUCTURE_SNIPPETS.map((item) => item.key)).size,
    expectedStructure,
  );
  assert.equal(
    new Set(
      [...INLINE_SNIPPETS, ...STRUCTURE_SNIPPETS].map((item) => item.key),
    ).size,
    expectedInline + expectedStructure,
  );
});

test("keeps supplied snippet content and categories stable", () => {
  const divider = findSnippet("inline:divider/dot");
  assert.equal(divider.mode, "inline");
  assert.equal(divider.category, "分隔线");
  assert.match(divider.html, /● ● ●/);

  const columns = findSnippet("structure:columns:two");
  assert.equal(columns.mode, "structure");
  assert.match(columns.html, /sp-col-two/);
  assert.match(columns.css, /\.sp-col-two/);
  assert.equal(findSnippet("missing"), null);
});

test("groups categories in source order", () => {
  const inline = snippetCategories("inline");
  const structure = snippetCategories("structure");
  assert.deepEqual(
    inline.map((item) => item.name),
    [...new Set(inlineData.categories.map((category) => category.name))],
  );
  assert.equal(structure.length, 64);
  assert.equal(structure[0].name, "分隔线");
  assert.equal(structure[20].name, "SVG");
  for (const name of [
    "标题字牌",
    "欧式楣饰",
    "欧式缎带",
    "欧式徽章",
    "铜版排线",
  ]) {
    assert.ok(structure.some((item) => item.name === name));
  }
});

test("ships a useful SVG decoration set sized for journal posts", () => {
  const svgItems = STRUCTURE_SNIPPETS.filter((item) =>
    /<svg\b/i.test(item.html),
  );
  assert.equal(
    svgItems.length,
    13 + svgData.items.filter((item) => /<svg\b/.test(item.html)).length,
  );
  assert.ok(svgItems.every(
    (item) => /width:/.test(item.css || item.html),
  ));
  assert.ok(
    SVG_ACCESSORIES.filter((item) => item.category === "SVG").every((item) =>
      /--svg-ornament-width:\d+px/.test(item.css),
    ),
  );
});

test("loads all 326 supplied SVG decorations into component groups", () => {
  assert.equal(svgData.items.length, 326);
  assert.equal(SVG_ACCESSORIES.length, 338);
  const keys = new Set(svgData.items.map((item) => item.id));
  assert.equal(keys.size, 326);
  const european = STRUCTURE_SNIPPETS.filter((item) =>
    keys.has(item.key.replace("structure:svg:", "")),
  );
  assert.equal(european.length, 326);
  assert.equal(new Set(european.map((item) => item.category)).size, 43);
  assert.ok(european.every((item) => String(item.html || "").length > 20));
});
