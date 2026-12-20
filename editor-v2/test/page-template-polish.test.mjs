import assert from "node:assert/strict";
import { createRequire } from "node:module";
import test from "node:test";

const require = createRequire(import.meta.url);
const domino = require("@mixmark-io/domino");
const window = domino.createWindow();

globalThis.Node = window.Node;
globalThis.DOMParser = class {
  parseFromString(source) {
    return domino.createDocument(source);
  }
};

const {
  sanitizeContentUrl,
  sanitizeHtml,
  sanitizeSnippetInnerHtml,
} = await import("../src/editor.mjs");
const {
  alignPortraitAccessoryHtml,
  expandPortraitSnippets,
  wrapPortraitSnippets,
} = await import("../src/journal-accessories.mjs");

const syntheticPortrait =
  '<div data-journal-accessory="portrait" ' +
  'data-accessory-variant="custom-avatar" data-accessory-size="medium" ' +
  'data-accessory-align="center" class="journal-app-accessory xy-app-accessory">' +
  '<svg viewBox="0 0 384 384" style="display:block;width:100%;height:auto;margin:0 auto">' +
  '<path d="M24 24L360 360"></path><path d="M360 24L24 360"></path></svg></div>';

test("page template editing keeps Polish targets attached", () => {
  const source = [
    '<div class="xy-littleh-page xy-fused-page" data-fused-page="true">',
    '<div data-fused-block="body" data-fused-role="body">',
    '<p data-block-id="page-body-1" data-polish="block" data-polish-id="xy-abc">',
    '<span data-polish="inline" data-polish-id="xy-def">Styled</span>',
    "</p>",
    "</div>",
    "</div>",
  ].join("");

  const clean = sanitizeSnippetInnerHtml(source);

  assert.match(clean, /data-polish="block" data-polish-id="xy-abc"/);
  assert.match(clean, /data-polish="inline" data-polish-id="xy-def"/);
  assert.match(clean, /data-block-id="page-body-1"/);
});

test("page template editing restores a compact SVG intrinsic size", () => {
  const source = [
    '<div class="xy-littleh-page xy-fused-page" data-fused-page="true">',
    '<div data-fused-block="body">',
    '<svg viewBox="0 0 144 44">',
    '<path d="M0 0L1 1"></path>',
    "</svg>",
    "</div>",
    "</div>",
  ].join("");

  const clean = sanitizeSnippetInnerHtml(source);

  assert.match(
    clean,
    /<svg viewBox="0 0 144 44" width="144" height="44">/,
  );
});

test("browser sanitizer keeps portrait wrapper metadata and classes", () => {
  const clean = sanitizeSnippetInnerHtml(syntheticPortrait);

  assert.match(clean, /\bdata-journal-accessory="portrait"/);
  assert.match(clean, /\bdata-accessory-variant="custom-avatar"/);
  assert.match(clean, /\bdata-accessory-size="medium"/);
  assert.match(clean, /\bdata-accessory-align="center"/);
  assert.match(
    clean,
    /class="journal-app-accessory xy-app-accessory"/,
  );
  assert.equal(
    (clean.match(/<path\b/g) || []).length,
    (syntheticPortrait.match(/<path\b/g) || []).length,
  );

  const unsafeClass = sanitizeSnippetInnerHtml(
    '<div class="journal-app-accessory attacker" data-journal-accessory="portrait">' +
      "<svg viewBox=\"0 0 384 384\"><path d=\"M0 0\"></path></svg></div>",
  );
  assert.doesNotMatch(unsafeClass, /\battacker\b/);
});

test("browser sanitizers keep semantic TIME labels in app templates", () => {
  const source =
    '<div class="xy-littleh-page app-page app-roadbook">' +
    '<div class="rb-log"><time datetime="08:30">08:30</time>' +
    "<p>桥头停靠</p></div></div>";
  const snippet = sanitizeSnippetInnerHtml(source);
  const timeline = sanitizeHtml(
    '<p><time datetime="08:30">08:30</time> 桥头停靠</p>',
  );
  assert.match(
    snippet,
    /<time datetime="08:30">08:30<\/time>/,
  );
  assert.match(
    timeline,
    /<time datetime="08:30">08:30<\/time>/,
  );
});

test("sanitizers keep inline cartoon portraits with their cursor alignment", () => {
  const inline = alignPortraitAccessoryHtml(syntheticPortrait, "inline");
  const clean = sanitizeSnippetInnerHtml(inline);
  const timeline = sanitizeHtml(inline);

  for (const output of [clean, timeline]) {
    assert.match(output, /^<span\b/);
    assert.match(output, /\bdata-journal-accessory="portrait"/);
    assert.match(output, /\bdata-accessory-variant="custom-avatar"/);
    assert.match(output, /\bdata-accessory-align="inline"/);
    assert.match(
      output,
      /class="journal-app-accessory xy-app-accessory"/,
    );
    assert.equal(
      (output.match(/<path\b/g) || []).length,
      (syntheticPortrait.match(/<path\b/g) || []).length,
    );
  }

  const document = `<p>这里${inline}接着写。</p>`;
  const wrapped = wrapPortraitSnippets(document);
  assert.match(wrapped, /<span class="journal-inline-snippet"/);
  const sanitizedWrapper = sanitizeHtml(wrapped);
  assert.match(sanitizedWrapper, /\bdata-inline-snippet="true"/);
  assert.equal(expandPortraitSnippets(sanitizedWrapper), document);
});

test("timeline sanitizer keeps the complete portrait vector", () => {
  const rendered = sanitizeHtml(syntheticPortrait);

  assert.match(rendered, /\bdata-journal-accessory="portrait"/);
  assert.match(rendered, /\bdata-accessory-variant="custom-avatar"/);
  assert.match(rendered, /\bdata-accessory-size="medium"/);
  assert.match(rendered, /class="journal-app-accessory xy-app-accessory"/);
  assert.match(rendered, /viewBox="0 0 384 384"/);
  assert.match(rendered, /width: 100%; height: auto; margin: 0 auto/);
  assert.equal(
    (rendered.match(/<path\b/g) || []).length,
    (syntheticPortrait.match(/<path\b/g) || []).length,
  );
});

test("document sanitizer removes executable links and event handlers", () => {
  const clean = sanitizeHtml(
    '<p onclick="run()">Hello<script>alert(1)</script></p>' +
      '<a href="javascript:alert(1)" target="_blank">bad</a>' +
      '<a href="https://example.com/path" target="_blank">good</a>' +
      '<a href="xiaoying://journal/entry-1">note</a>' +
      '<img src="file://evil/share/photo.jpg">' +
      '<img src="file:///storage/emulated/0/DCIM/photo.jpg">' +
      '<img src="http://example.com/insecure.jpg">' +
      '<iframe src="https://example.com"></iframe>',
  );

  assert.doesNotMatch(clean, /\sonclick\s*=/i);
  assert.doesNotMatch(clean, /<script\b/i);
  assert.doesNotMatch(clean, /javascript:/i);
  assert.doesNotMatch(clean, /file:\/\/evil\//i);
  assert.doesNotMatch(clean, /insecure\.jpg/i);
  assert.doesNotMatch(clean, /<iframe\b/i);
  assert.match(clean, /href="https:\/\/example\.com\/path"/);
  assert.match(clean, /href="xiaoying:\/\/journal\/entry-1"/);
  assert.match(
    clean,
    /src="file:\/\/\/storage\/emulated\/0\/DCIM\/photo\.jpg"/,
  );
});

test("content URL helper accepts only explicit safe schemes", () => {
  assert.equal(
    sanitizeContentUrl("https://example.com/note"),
    "https://example.com/note",
  );
  assert.equal(
    sanitizeContentUrl("file:///storage/photo.jpg", { allowFile: true }),
    "file:///storage/photo.jpg",
  );
  assert.equal(
    sanitizeContentUrl("#section-1", { allowFragment: true }),
    "#section-1",
  );
  assert.equal(sanitizeContentUrl("file:///storage/photo.jpg"), "");
  assert.equal(sanitizeContentUrl("javascript:alert(1)"), "");
  assert.equal(sanitizeContentUrl("https://user@example.com/"), "");
  assert.equal(sanitizeContentUrl("data:image/svg+xml,<svg/>"), "");
});
