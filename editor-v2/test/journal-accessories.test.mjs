import assert from "node:assert/strict";
import test from "node:test";

import {
  APP_ACCESSORIES,
  APP_ACCESSORY_CSS,
  alignPortraitAccessoryHtml,
  accessoryRecommendations,
  expandPortraitSnippets,
  findAccessory,
  normalizeAccessoryContext,
  resizePortraitAccessoryHtml,
  wrapPortraitSnippets,
} from "../src/journal-accessories.mjs";
import { wrapSnippetHtml } from "../src/snippet-code.mjs";

test("ships six generic accessory types without private portrait likenesses", () => {
  const types = new Set(APP_ACCESSORIES.map((item) => item.type));
  assert.equal(types.size, 6);
  assert.equal(APP_ACCESSORIES.length, 18);
  for (const type of types) {
    assert.equal(
      APP_ACCESSORIES.filter((item) => item.type === type).length,
      3,
    );
  }
  assert.equal(types.has("portrait"), false);
  assert.equal(
    new Set(APP_ACCESSORIES.map((item) => item.key)).size,
    APP_ACCESSORIES.length,
  );
  assert.ok(APP_ACCESSORIES.every((item) => item.html.includes(
    "data-journal-accessory",
  )));
  assert.match(APP_ACCESSORY_CSS, /data-journal-accessory="recall-card"/);
  assert.match(APP_ACCESSORY_CSS, /data-journal-accessory="photo-note"/);
  assert.match(APP_ACCESSORY_CSS, /data-journal-accessory="portrait"/);
  assert.match(APP_ACCESSORY_CSS, /\.journal-app-accessory/);
});

const syntheticPortrait =
  '<div data-journal-accessory="portrait" ' +
  'data-accessory-variant="custom-avatar" data-accessory-size="medium" ' +
  'data-accessory-align="center" class="journal-app-accessory xy-app-accessory">' +
  '<svg viewBox="0 0 384 384" style="display:block;width:100%;height:auto;margin:0 auto">' +
  '<path d="M24 24L360 360"></path><path d="M360 24L24 360"></path></svg></div>';

test("offers a signature portrait size and resizes without losing vectors", () => {
  assert.match(APP_ACCESSORY_CSS, /\[data-accessory-size="signature"\].*48px/);
  assert.match(APP_ACCESSORY_CSS, /\[data-accessory-size="small"\].*84px/);
  assert.match(APP_ACCESSORY_CSS, /\[data-accessory-size="large"\].*168px/);
  assert.match(APP_ACCESSORY_CSS, /\[data-accessory-size="xlarge"\].*216px/);

  for (const size of ["signature", "small", "medium", "large", "xlarge"]) {
    const resized = resizePortraitAccessoryHtml(syntheticPortrait, size);
    assert.match(
      resized,
      new RegExp(`data-accessory-size="${size}"`),
    );
    assert.equal(
      (resized.match(/<path\b/g) || []).length,
      (syntheticPortrait.match(/<path\b/g) || []).length,
    );
  }
  assert.match(
    resizePortraitAccessoryHtml(syntheticPortrait, "unknown"),
    /data-accessory-size="medium"/,
  );
});

test("aligns portraits left center right or inline with the cursor", () => {
  const right = alignPortraitAccessoryHtml(syntheticPortrait, "right");
  assert.match(right, /^<div\b/);
  assert.match(right, /data-accessory-align="right"/);
  assert.equal(
    (right.match(/<path\b/g) || []).length,
    (syntheticPortrait.match(/<path\b/g) || []).length,
  );
  const inline = alignPortraitAccessoryHtml(syntheticPortrait, "inline");
  assert.match(inline, /^<span\b/);
  assert.match(inline, /data-accessory-align="inline"/);
  assert.match(inline, /<\/span>$/);
  assert.equal(
    (inline.match(/<path\b/g) || []).length,
    (syntheticPortrait.match(/<path\b/g) || []).length,
  );
  assert.match(APP_ACCESSORY_CSS, /data-accessory-align="right"/);
  assert.match(APP_ACCESSORY_CSS, /data-accessory-align="inline"/);
});

test("finds every accessory by its stable key", () => {
  for (const item of APP_ACCESSORIES) {
    assert.equal(findAccessory(item.key), item);
  }
  assert.equal(findAccessory("app:missing:item"), null);
});

test("round-trips portraits through the raw HTML snippet wrapper", () => {
  const source = `<p>Before</p>${syntheticPortrait}<p>After</p>`;
  const wrapped = wrapPortraitSnippets(source);
  assert.match(
    wrapped,
    /data-snippet-id="app:portrait:custom-avatar"/,
  );
  assert.doesNotMatch(wrapped, /<svg\b/);
  assert.equal(expandPortraitSnippets(wrapped), source);
  const inline = alignPortraitAccessoryHtml(syntheticPortrait, "inline");
  const inlineWrapped = wrapPortraitSnippets(`<p>Text ${inline} tail</p>`);
  assert.match(inlineWrapped, /data-snippet-id="app:portrait:custom-avatar"/);
  assert.equal(
    expandPortraitSnippets(inlineWrapped),
    `<p>Text ${inline} tail</p>`,
  );

  const other = wrapSnippetHtml({
    key: "app:word-card:margin",
    html: "<p>Other accessory</p>",
  });
  assert.equal(expandPortraitSnippets(other), other);
});

test("recommends at most four context-specific accessories", () => {
  const context = normalizeAccessoryContext({
    hasPhoto: true,
    hasVoice: true,
    hasPlace: true,
    hasRoute: true,
    selectedWord: "青岚湖",
    hasRelatedPost: true,
  });
  const result = accessoryRecommendations(context);
  assert.equal(result.length, 4);
  assert.deepEqual(
    result.map((item) => item.type),
    ["photo-note", "voice-excerpt", "info-strip", "route-summary"],
  );
});

test("returns only the recommendations supported by the post", () => {
  assert.deepEqual(
    accessoryRecommendations(normalizeAccessoryContext({
      selectedWord: "青岚湖",
      hasRelatedPost: true,
    })).map((item) => item.type),
    ["word-card", "recall-card"],
  );
  assert.deepEqual(accessoryRecommendations({}), []);
});
