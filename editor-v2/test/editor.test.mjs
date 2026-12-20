import assert from "node:assert/strict";
import test from "node:test";
import { readFileSync } from "node:fs";
import { runInNewContext } from "node:vm";

import {
  applyGalleryItemPolishIdJson,
  applyGalleryItemPolishJson,
  buildPolishStyleBlock,
  buildMediaInsertionContent,
  createPolishId,
  galleryHtml,
  galleryMarkdown,
  htmlToMarkdown,
  insertPageTemplateImages,
  ensureBlockIdsInHtml,
  markdownToHtml,
  markdownToHtmlSync,
  mediaCardHtml,
  normalizeDraftAttachmentPayload,
  parsePolishStyleBlock,
  polishStyleAttributes,
  removeGalleryItemJson,
  validatePolishCss,
} from "../src/editor.mjs";
import {
  buildJournalThemeStyleBlock,
  default as editorApi,
  sanitizeHtml,
  sanitizeSnippetInnerHtml,
  parseJournalThemeStyleBlock,
  scopeJournalThemeCss,
} from "../src/editor.mjs";
import { APP_ACCESSORIES } from "../src/journal-accessories.mjs";
import { wrapSnippetHtml } from "../src/snippet-code.mjs";

test("exposes unified Polish helpers through the editor bridge", () => {
  assert.equal(editorApi.POLISH_TABS.length, 5);
  assert.equal(
    editorApi.defaultPolishTab(
      editorApi.normalizePolishContext({ hasBlockTarget: true }),
    ),
    "text",
  );
  assert.equal(editorApi.MEDIA_LAYOUTS.video.at(-1).id, "filmstrip");
  assert.equal(editorApi.APP_ACCESSORIES.length, 18);
  assert.equal(
    editorApi.APP_ACCESSORIES.some((item) => item.type === "portrait"),
    false,
  );
  assert.equal(editorApi.PORTRAIT_SIZES.length, 5);
  assert.equal(editorApi.PORTRAIT_ALIGNMENTS.length, 4);
  assert.equal(typeof editorApi.resizePortraitAccessoryHtml, "function");
  assert.equal(typeof editorApi.alignPortraitAccessoryHtml, "function");
  assert.match(editorApi.APP_ACCESSORY_CSS, /\.journal-app-accessory/);
  assert.equal(
    editorApi.scopeJournalThemeCss(
      editorApi.APP_ACCESSORY_CSS,
      "plain",
    ).ok,
    true,
  );
});

test("preserves editable journal accessory metadata through sanitizing", () => {
  const safe = sanitizeHtml(APP_ACCESSORIES[0].html);
  assert.match(safe, /data-journal-accessory="info-strip"/);
  assert.match(safe, /data-accessory-variant="capsule"/);
  assert.match(safe, /class="[^"]*\bxy-app-accessory\b/);
});

test("preserves custom portrait vectors in insert and thumbnail forms", () => {
  const samples = [
    {
      html:
        '<div data-journal-accessory="portrait" ' +
        'data-accessory-variant="custom-avatar" ' +
        'data-accessory-size="medium" data-accessory-align="center" ' +
        'class="journal-app-accessory xy-app-accessory">' +
        '<svg viewBox="0 0 384 384" ' +
        'style="display:block;width:100%;height:auto;margin:0 auto">' +
        '<path d="M24 24L360 360"></path>' +
        '<path d="M360 24L24 360"></path></svg></div>',
      width: /width:\s*100%;\s*height:\s*auto/,
    },
    {
      html:
        '<div data-journal-accessory="portrait" ' +
        'data-accessory-variant="custom-avatar" data-accessory-size="medium" ' +
        'class="journal-app-accessory xy-app-accessory">' +
        '<svg viewBox="0 0 384 384" ' +
        'style="display:block;width:100px;height:auto">' +
        '<path d="M24 24L360 360"></path></svg></div>',
      width: /width:\s*100px;\s*height:\s*auto/,
    },
  ];
  for (const sample of samples) {
    const safe = sanitizeSnippetInnerHtml(sample.html);
    assert.match(safe, /data-journal-accessory="portrait"/);
    assert.match(safe, /data-accessory-size="medium"/);
    assert.match(safe, /viewBox="0 0 384 384"/);
    assert.match(safe, sample.width);
    assert.equal(
      (safe.match(/<path\b/g) || []).length,
      (sample.html.match(/<path\b/g) || []).length,
    );
    assert.doesNotMatch(sample.html, /https?:|javascript:/i);
  }
});

test("exposes editable accessory and direct-edit commands", () => {
  const source = readFileSync(
    new URL("../src/editor.mjs", import.meta.url),
    "utf8",
  );
  assert.match(source, /name: "journalAccessory"/);
  assert.match(source, /content: "block\+"/);
  assert.match(source, /insertAccessory\(item\)/);
  assert.match(
    source,
    /String\(item\?\.key \|\| ""\)\.startsWith\("app:portrait:"\)/,
  );
  assert.match(source, /return api\.insertHtmlSnippet\(item\);/);
  assert.match(source, /name: "inlineHtmlSnippet"/);
  assert.match(source, /type: "inlineHtmlSnippet"/);
  assert.match(source, /data-accessory-align="inline"/);
  assert.match(source, /convertSelectionToList\(\)/);
  assert.match(source, /applyDropCap\(color = ""\)/);
  assert.match(source, /"float"/);
});

test("migrates legacy Markdown into editor HTML", async () => {
  const html = await markdownToHtml(
    "## Title\n\n**bold** and *italic*\n\n- one\n- two",
  );

  assert.match(html, /<h2>Title<\/h2>/);
  assert.match(html, /<strong>bold<\/strong>/);
  assert.match(html, /<em>italic<\/em>/);
  assert.match(html, /<ul>/);
  assert.match(html, /<li>one<\/li>/);
});

test("exports editor HTML as compatibility Markdown", () => {
  const markdown = htmlToMarkdown(
    "<h2>Title</h2><p><strong>bold</strong> text</p><blockquote><p>quote</p></blockquote>",
  );

  assert.match(markdown, /^## Title/m);
  assert.match(markdown, /\*\*bold\*\* text/);
  assert.match(markdown, /> quote/);
});

test("persists attachment IDs through HTML nodes", () => {
  const markdown = htmlToMarkdown(
    '<img src="file:///photo.jpg" alt="photo" data-attachment-id="image-a">',
  );

  assert.equal(markdown, "![photo](attachment:image-a)");
});

test("builds one insertion payload for every selected photo", () => {
  const content = buildMediaInsertionContent([
    {
      kind: "image",
      src: "file:///photo-a.jpg",
      attachmentId: "draft-0",
      alt: "Photo A",
    },
    {
      kind: "image",
      src: "file:///photo-b.jpg",
      attachmentId: "draft-1",
      alt: "Photo B",
    },
    {
      kind: "image",
      src: "file:///photo-c.jpg",
      attachmentId: "draft-2",
      alt: "Photo C",
    },
  ]);

  assert.deepEqual(
    content.map((node) => [node.type, node.attrs.attachmentId]),
    [
      ["image", "draft-0"],
      ["image", "draft-1"],
      ["image", "draft-2"],
    ],
  );
});

test("groups multiple selected videos into one editor carousel", () => {
  const content = buildMediaInsertionContent([
    {
      kind: "video",
      src: "file:///video-a.mp4",
      attachmentId: "draft-0",
      caption: "Video A",
    },
    {
      kind: "video",
      src: "file:///video-b.mp4",
      attachmentId: "draft-1",
      caption: "Video B",
    },
  ]);

  assert.equal(content.length, 1);
  assert.equal(content[0].type, "mediaGallery");
  assert.equal(content[0].attrs.layout, "carousel");
  const items = JSON.parse(decodeURIComponent(content[0].attrs.items));
  assert.deepEqual(
    items.map((item) => [item.kind, item.attachmentId]),
    [
      ["video", "draft-0"],
      ["video", "draft-1"],
    ],
  );
});

test("keeps one selected video as a singular video node", () => {
  const content = buildMediaInsertionContent([
    {
      kind: "video",
      src: "file:///video-a.mp4",
      attachmentId: "draft-0",
      caption: "Video A",
    },
  ]);

  assert.equal(content.length, 1);
  assert.equal(content[0].type, "videoAttachment");
  assert.equal(content[0].attrs.attachmentId, "draft-0");
});

test("renders and round-trips video items in a media gallery", async () => {
  const source = galleryHtml({
    layout: "carousel",
    items: [
      {
        kind: "video",
        src: "file:///video-a.mp4",
        attachmentId: "video-a",
        alt: "Video A",
      },
      {
        kind: "video",
        src: "file:///video-b.mp4",
        attachmentId: "video-b",
        alt: "Video B",
      },
    ],
  });

  assert.match(
    source,
    /<video[^>]*data-attachment-id="video-a"/,
  );
  assert.match(
    source,
    /<video[^>]*data-media-index="0"/,
  );
  assert.match(
    source,
    /<video[^>]*data-attachment-id="video-b"/,
  );
  assert.match(
    source,
    /<video[^>]*data-media-index="1"/,
  );
  const restored = await markdownToHtml(htmlToMarkdown(source));
  assert.match(
    restored,
    /<video[^>]*data-attachment-id="video-a"/,
  );
  assert.match(
    restored,
    /<video[^>]*data-attachment-id="video-b"/,
  );
});

test("removes only the selected gallery item", () => {
  const encoded = encodeURIComponent(JSON.stringify([
    { kind: "video", attachmentId: "video-a" },
    { kind: "video", attachmentId: "video-b" },
    { kind: "video", attachmentId: "video-c" },
  ]));
  const result = removeGalleryItemJson(encoded, 2);

  assert.equal(result.ok, true);
  assert.equal(result.attachmentId, undefined);
  assert.equal(result.removed.attachmentId, "video-c");
  assert.equal(result.remaining, 2);
  assert.deepEqual(
    JSON.parse(decodeURIComponent(result.items))
      .map((item) => item.attachmentId),
    ["video-a", "video-b"],
  );
});

test("keeps music and audio as semantic media cards", () => {
  const music = mediaCardHtml({
    attachmentId: "music-a",
    role: "music",
    title: "Just Might",
    durationMs: 214000,
  });
  const audio = mediaCardHtml({
    attachmentId: "audio-a",
    role: "audio",
    title: "Interview",
    durationMs: 92000,
  });

  assert.match(music, /data-media-role="music"/);
  assert.match(music, /data-attachment-id="music-a"/);
  assert.match(music, /Just Might/);
  assert.match(audio, /data-media-role="audio"/);
  assert.match(audio, /Interview/);
});

test("preserves every gallery photo and layout", () => {
  const gallery = {
    layout: "grid",
    items: [
      { attachmentId: "photo-a", src: "file:///a.jpg", alt: "A" },
      { attachmentId: "photo-b", src: "file:///b.jpg", alt: "B" },
    ],
  };
  const html = galleryHtml(gallery);

  assert.match(html, /data-media-layout="grid"/);
  assert.equal((html.match(/data-attachment-id=/g) || []).length, 2);
  assert.equal(
    galleryMarkdown(gallery),
    [
      ':::gallery layout="grid"',
      "![A](attachment:photo-a)",
      "![B](attachment:photo-b)",
      ":::",
    ].join("\n"),
  );
});

test("drops unreferenced draft files and rebases remaining photo ids", () => {
  const normalized = normalizeDraftAttachmentPayload(
    '<img data-attachment-id="draft-1">',
    "![Photo](attachment:draft-1)",
    [
      { path: "/cache/deleted.jpg" },
      { path: "/cache/kept.jpg" },
    ],
  );

  assert.equal(
    normalized.html,
    '<img data-attachment-id="draft-0">',
  );
  assert.equal(
    normalized.markdown,
    "![Photo](attachment:draft-0)",
  );
  assert.deepEqual(normalized.files, [{ path: "/cache/kept.jpg" }]);
});

test("converts gallery directives to attachment HTML synchronously", () => {
  const html = markdownToHtmlSync(
    [
      ':::gallery layout="carousel"',
      "![23968.jpg](attachment:local-entry-3)",
      ":::",
    ].join("\n"),
  );

  assert.match(html, /data-media-gallery="true"/);
  assert.match(html, /data-attachment-id="local-entry-3"/);
  assert.doesNotMatch(html, /:::gallery/);
});

test("accepts safe contextual CSS declarations", () => {
  assert.deepEqual(
    validatePolishCss("color: #8d4f65; font-weight: 600;"),
    {
      ok: true,
      value: "color: #8d4f65; font-weight: 600",
      error: "",
    },
  );
});

test("rejects selectors, URLs, and important overrides", () => {
  assert.equal(validatePolishCss("p { color: red }").ok, false);
  assert.equal(
    validatePolishCss("background: url(https://example.com/a.png)").ok,
    false,
  );
  assert.equal(validatePolishCss("color: red !important").ok, false);
});

test("rejects properties outside the polish allowlist", () => {
  const result = validatePolishCss("display: none");
  assert.equal(result.ok, false);
  assert.match(result.error, /not available/i);
});

test("normalizes a safe stored style attribute", () => {
  assert.deepEqual(
    polishStyleAttributes("inline", " color:#fff; font-size:18px "),
    {
      style: "color: #fff; font-size: 18px",
      "data-polish": "inline",
    },
  );
});

test("removes an unsafe stored style attribute", () => {
  assert.deepEqual(
    polishStyleAttributes("inline", "display:none"),
    {},
  );
});

test("applies and resets one gallery item style", () => {
  const encoded = encodeURIComponent(JSON.stringify([
    { attachmentId: "a", src: "file:///a.jpg", alt: "A" },
    { attachmentId: "b", src: "file:///b.jpg", alt: "B" },
  ]));
  const applied = applyGalleryItemPolishJson(
    encoded,
    1,
    "border-radius: 14px; opacity: .9",
  );
  assert.equal(applied.ok, true);
  const items = JSON.parse(decodeURIComponent(applied.items));
  assert.equal(items[0].style, undefined);
  assert.equal(items[1].style, "border-radius: 14px; opacity: .9");

  const reset = applyGalleryItemPolishJson(applied.items, 1, "");
  assert.equal(reset.ok, true);
  assert.equal(
    JSON.parse(decodeURIComponent(reset.items))[1].style,
    undefined,
  );
});

test("serializes central Polish rules", () => {
  const css = buildPolishStyleBlock({
    "xy-a": "line-height: 1.9; margin-bottom: 1em",
  });
  assert.equal(
    css,
    [
      "<style data-journal-polish>",
      '.journal-document [data-polish-id="xy-a"] { ' +
        "line-height: 1.9; margin-bottom: 1em }",
      "</style>",
    ].join("\n"),
  );
});

test("parses and validates central Polish rules", () => {
  const parsed = parsePolishStyleBlock(
    '<style data-journal-polish>' +
    '[data-polish-id="xy-a"] { color: #8d4f65 }' +
    "</style>",
  );
  assert.equal(parsed.ok, true);
  assert.equal(parsed.rules["xy-a"], "color: #8d4f65");
});

test("rejects arbitrary CSS in the central style block", () => {
  const parsed = parsePolishStyleBlock(
    "<style data-journal-polish>p{display:none}</style>",
  );
  assert.equal(parsed.ok, false);
});

test("new Polish IDs are safe CSS identifier suffixes", () => {
  assert.match(createPolishId(), /^xy-[a-f0-9]{16}$/);
});

test("stores gallery polish by stable id instead of inline style", () => {
  const encoded = encodeURIComponent(JSON.stringify([
    { attachmentId: "a", src: "file:///a.jpg", alt: "A" },
    { attachmentId: "b", src: "file:///b.jpg", alt: "B" },
  ]));
  const applied = applyGalleryItemPolishIdJson(encoded, 1, "xy-b");
  assert.equal(applied.ok, true);
  const items = JSON.parse(decodeURIComponent(applied.items));
  assert.equal(items[1].polishId, "xy-b");
  assert.equal(items[1].style, undefined);
});

test("assigns unique ids to top-level editor blocks", () => {
  let sequence = 0;
  const html = ensureBlockIdsInHtml(
    "<h2>Title</h2><p>Body</p>" +
      '<figure data-media-gallery="true"><img src="file:///a.jpg"></figure>',
    () => `blk-${++sequence}`,
  );

  assert.deepEqual(
    [...html.matchAll(/data-block-id="([^"]+)"/g)].map(
      (match) => match[1],
    ),
    ["blk-1", "blk-2", "blk-3"],
  );
  assert.match(html, /^<h2 data-block-id="blk-1">Title<\/h2>/);
  assert.match(html, /<p data-block-id="blk-2">Body<\/p>/);
  assert.match(
    html,
    /<figure data-media-gallery="true" data-block-id="blk-3">/,
  );
});

test("preserves existing block ids while adding only missing ids", () => {
  let sequence = 0;
  const html = ensureBlockIdsInHtml(
    '<p data-block-id="blk-existing">Existing</p><p>New</p>',
    () => `blk-new-${++sequence}`,
  );

  assert.match(html, /data-block-id="blk-existing"/);
  assert.match(html, /data-block-id="blk-new-1"/);
  assert.equal((html.match(/data-block-id=/g) || []).length, 2);
});

test("replaces duplicate block ids without changing nested block ids", () => {
  let sequence = 0;
  const html = ensureBlockIdsInHtml(
    '<p data-block-id="blk-duplicate">One</p>' +
      '<blockquote><p data-block-id="blk-inside">Nested</p></blockquote>' +
      '<p data-block-id="blk-duplicate">Two</p>',
    () => `blk-fixed-${++sequence}`,
  );

  assert.match(html, /data-block-id="blk-duplicate">One/);
  assert.match(html, /data-block-id="blk-inside">Nested/);
  assert.match(html, /data-block-id="blk-fixed-[12]"/);
  assert.match(html, /data-block-id="blk-fixed-[12]">Two/);
});


test("preserves a safe snippet wrapper through document sanitization", () => {
  const wrapper = ensureBlockIdsInHtml(
    sanitizeHtml(
      wrapSnippetHtml({
        key: "structure:divider:dot",
        html: '<div class="sp-divider-dot"><i></i></div>',
      }),
    ),
  );
  assert.match(wrapper, /data-html-snippet="true"/);
  assert.match(wrapper, /data-snippet-id="structure:divider:dot"/);
});

test("exposes the editor operations required by unified Polish", () => {
  const source = readFileSync(
    new URL("../src/editor.mjs", import.meta.url),
    "utf8",
  );
  assert.match(source, /currentPolishState\(\)/);
  assert.match(source, /applyPolish\(/);
  assert.match(source, /insertSnippetHtml\(/);
  assert.match(source, /wrapSelectionWithRole\(/);
  assert.match(source, /insertHtmlSnippet\(/);
});

test("exposes gallery layout updates required by unified Polish", () => {
  const source = readFileSync(
    new URL("../src/editor.mjs", import.meta.url),
    "utf8",
  );
  assert.match(source, /updateGalleryLayout\(layout\)/);
  assert.match(source, /"duo"/);
  assert.match(source, /"filmstrip"/);
  assert.match(source, /"polaroid"/);
});

test("recognizes selected photos, videos and galleries as media targets", () => {
  const source = readFileSync(
    new URL("../src/editor.mjs", import.meta.url),
    "utf8",
  );
  assert.match(source, /const selectedMedia = mediaContextForNode\(selection\.node\)/);
  assert.match(source, /hasSelection: !selection\.node && !selection\.empty/);
  assert.match(source, /node\.type\.name === "image"/);
  assert.match(source, /node\.type\.name === "videoAttachment"/);
});

test("converts selected standalone media into the requested gallery layout", () => {
  const source = readFileSync(
    new URL("../src/editor.mjs", import.meta.url),
    "utf8",
  );
  assert.match(source, /selectedNode\?\.type\.name === "image"/);
  assert.match(source, /\.deleteSelection\(\)[\s\S]*?type: "mediaGallery"/);
});

test("returns a stable failure for gallery layout outside a gallery", () => {
  const source = readFileSync(
    new URL("../src/editor.mjs", import.meta.url),
    "utf8",
  );
  assert.match(
    source,
    /return \{ ok: false, error: "Select a gallery first\." \}/,
  );
});

test("inserts selected photos into Little H image slots without flattening the page", () => {
  const source =
    '<div class="xy-littleh-page"><div class="wrap">' +
    '<div class="polaroids">' +
    '<figure class="polaroid"><div class="ph">📦</div><div class="cap">一</div></figure>' +
    '<figure class="polaroid"><div class="ph">📷</div><div class="cap">二</div></figure>' +
    "</div><footer class=\"sign\">署名</footer>" +
    "</div></div>";
  const images = [
    {
      kind: "image",
      src: "file:///data/user/0/app/files/a.jpg",
      attachmentId: "draft-0",
      alt: "第一张",
    },
    {
      kind: "image",
      src: "file:///data/user/0/app/files/b.jpg",
      attachmentId: "draft-1",
      alt: "第二张",
    },
    {
      kind: "image",
      src: "file:///data/user/0/app/files/c.jpg",
      attachmentId: "draft-2",
      alt: "第三张",
    },
  ];
  const result = insertPageTemplateImages(source, images);

  assert.equal(result.ok, true);
  assert.equal(result.inserted, 3);
  assert.match(result.html, /class="xy-littleh-page"/);
  assert.match(
    result.html,
    /<div class="ph"><img src="file:\/\/\/data[^"]+"[^>]*data-attachment-id="draft-0"[^>]*><\/div>/,
  );
  assert.match(result.html, /data-attachment-id="draft-1"/);
  assert.match(result.html, /data-attachment-id="draft-2"/);
  assert.equal((result.html.match(/data-attachment-id=/g) || []).length, 3);
  assert.match(result.html, /<div class="cap">一<\/div>/);
  assert.match(result.html, /<footer class="sign">署名<\/footer>/);
});

test("inserts a clicked photo into the exact Little H slot", () => {
  const source =
    '<div class="xy-littleh-page"><div class="wrap">' +
    '<figure class="polaroid"><div class="ph">①</div></figure>' +
    '<figure class="polaroid"><div class="ph">②</div></figure>' +
    "</div></div>";
  const result = insertPageTemplateImages(
    source,
    [{
      kind: "image",
      src: "file:///data/user/0/app/files/clicked.jpg",
      attachmentId: "draft-0",
      alt: "点选图片",
    }],
    1,
  );

  assert.equal(result.ok, true);
  assert.match(result.html, /<div class="ph">①<\/div>/);
  assert.match(
    result.html,
    /<div class="ph"><img[^>]+data-attachment-id="draft-0"[^>]*><\/div>/,
  );
});

test("inserts a chosen photo into a page-editor media slot", () => {
  const source =
    '<div class="xy-littleh-page"><div class="wrap">' +
    '<section class="block prose">' +
    '<p data-component-role="media-slot">+ Photo</p>' +
    "</section></div></div>";
  const result = insertPageTemplateImages(
    source,
    [{
      kind: "image",
      src: "file:///data/user/0/app/files/slot.jpg",
      attachmentId: "draft-0",
      alt: "编辑页照片",
    }],
    0,
  );

  assert.equal(result.ok, true);
  assert.equal(result.inserted, 1);
  assert.doesNotMatch(result.html, /data-component-role="media-slot"/);
  assert.match(
    result.html,
    /<figure class="photo-big"><img[^>]+data-attachment-id="draft-0"/,
  );
});

test("sanitizes editable snippet HTML without losing safe layout styles", () => {
  const html = sanitizeSnippetInnerHtml(
    '<div class="sp-grid" style="display:grid;gap:8px" onclick="evil()">' +
      "<script>evil()</script><p>Safe</p></div>",
  );
  assert.match(html, /class="sp-grid"/);
  assert.match(html, /display: grid/);
  assert.match(html, /gap: 8px/);
  assert.match(html, /Safe/);
  assert.doesNotMatch(html, /script|onclick|evil/);
});

test("preserves a complete Little H page through snippet sanitization", () => {
  const source = [
    '<div class="xy-littleh-page" data-littleh-theme="dark"',
    ' data-littleh-accent="pink">',
    '<header class="cover" id="top">',
    '<h1>写下今天的标题</h1>',
    '<section class="block reflect" id="m10">',
    '<figure class="polaroid"><div class="ph">照片</div></figure>',
    '<svg viewBox="0 0 120 26" style="display:block;width:120px">',
    '<path d="M 18 13 C 12 11 10 8 15 4 Z"',
    ' fill="var(--accent,#a5534f)"></path>',
    "</svg>",
    "<details><summary>展开</summary><p>正文</p></details>",
    "</section>",
    "</header>",
    '<script>evil()</script>',
    "</div>",
  ].join("");
  const html = sanitizeSnippetInnerHtml(source);

  assert.match(html, /class="xy-littleh-page"/);
  assert.match(html, /data-littleh-theme="dark"/);
  assert.match(html, /<header class="cover" id="top">/i);
  assert.match(html, /<section class="block reflect" id="m10">/i);
  assert.match(html, /<figure class="polaroid">/i);
  assert.match(html, /<svg viewBox="0 0 120 26"/i);
  assert.match(html, /fill="var\(--accent,#a5534f\)"/i);
  assert.match(html, /<details><summary>展开<\/summary>/i);
  assert.doesNotMatch(html, /<script\b|evil\(\)/i);
});

test("preserves fused template roles through both HTML sanitizers", () => {
  const source = [
    '<div class="xy-littleh-page xy-fused-page" data-fused-page="true">',
    '<div class="wrap">',
    '<div data-fused-block="body-1" data-fused-role="body"',
    ' data-fused-dropcap="true"><p>正文</p></div>',
    '<figure data-fused-block="media-1" data-fused-role="media"',
    ' data-media-preset="filmstrip" data-layout="side-left">',
    '<img data-attachment-id="photo-1" src="file:///photo.jpg">',
    "</figure></div></div>",
  ].join("");
  for (const html of [
    sanitizeSnippetInnerHtml(source),
    sanitizeHtml(source),
  ]) {
    assert.match(html, /data-fused-page="true"/);
    assert.match(html, /data-fused-block="body-1"/);
    assert.match(html, /data-fused-role="body"/);
    assert.match(html, /data-fused-dropcap="true"/);
    assert.match(html, /data-media-preset="filmstrip"/);
    assert.match(html, /data-layout="side-left"/);
    assert.match(html, /data-attachment-id="photo-1"/);
  }
});

test("preserves MA inline typography and divider roles", () => {
  const inline = sanitizeHtml(
    '<p><span data-fused-inline-style="true" ' +
      'data-polish-id="xy-inline" data-polish="inline" ' +
      'style="font-size:0.85em;color:rgb(160,60,60)">' +
      "选中文字</span></p>",
  );
  assert.match(inline, /data-fused-inline-style="true"/);
  assert.match(inline, /data-polish-id="xy-inline"/);
  assert.match(inline, /data-polish="inline"/);
  assert.match(inline, /font-size:\s*0\.85em/);

  const page = sanitizeSnippetInnerHtml(
    '<div class="xy-littleh-page"><div class="wrap">' +
      '<img data-attachment-id="photo-1">' +
      '<hr data-fused-role="divider">' +
      "</div></div>",
  );
  assert.match(page, /<hr data-fused-role="divider">/);
});

test("round-trips generated full-page CSS without re-scoping it", () => {
  const css = [
    ".journal-document[data-theme] .xy-littleh-page .cover{",
    "  padding:18px;",
    "}",
    "@media (max-width:560px){",
    "  .journal-document[data-theme] .xy-littleh-page .cover{padding:10px}",
    "}",
  ].join("\n");
  const block = buildJournalThemeStyleBlock(
    "littleh-long-journal",
    css,
    true,
  );
  assert.match(block, /data-journal-theme-scoped="true"/);
  const parsed = parseJournalThemeStyleBlock(block);
  assert.equal(parsed.ok, true);
  assert.equal(parsed.scoped, true);
  assert.equal(parsed.css, css);
  assert.equal(parsed.scopedCss, css);
});

test("retains Sakura Fusion v2 scoped full-page CSS", () => {
  const css = [
    ".xy-sakura-fusion-v2{--fs:20px}",
    "@scope (.xy-sakura-fusion-v2){",
    "  .sec{margin:0 0 18px}",
    "  @media (max-width:520px){.stats{gap:5px}}",
    "}",
  ].join("\n");
  const block = buildJournalThemeStyleBlock(
    "sakura-fusion-v2",
    css,
    true,
  );
  const parsed = parseJournalThemeStyleBlock(block);
  assert.equal(parsed.ok, true);
  assert.equal(parsed.themeId, "sakura-fusion-v2");
  assert.equal(parsed.scopedCss, css);
  const clean = sanitizeHtml(
    '<div class="xy-littleh-page xy-sakura-fusion-v2" ' +
      'data-fusion-v2-page="true" data-theme="light">' +
      '<div class="wrap"></div></div>' +
      block,
  );
  assert.match(clean, /data-journal-theme-css/);
  assert.match(clean, /data-theme="light"/);
  assert.match(clean, /@scope \(\.xy-sakura-fusion-v2\)/);
  assert.match(clean, /\.sec\{margin:0 0 18px\}/);
});

test("keeps dashed route paths and route nodes in page templates", () => {
  const clean = sanitizeSnippetInnerHtml(
    '<div class="xy-littleh-page xy-sakura-fusion-v2" ' +
      'data-fusion-v2-page="true"><svg viewBox="0 0 300 76">' +
      '<path d="M 16 58 L 284 34" fill="none" stroke="currentColor" ' +
      'stroke-width="1.7" stroke-dasharray="5 4.5"></path>' +
      '<circle cx="16" cy="58" r="3.4" fill="currentColor"></circle>' +
      '<circle cx="284" cy="34" r="3.4" fill="currentColor"></circle>' +
      "</svg></div>",
  );
  assert.match(clean, /stroke-dasharray="5 4\.5"/);
  assert.match(clean, /<circle\b[^>]*cx="16"/);
  assert.match(clean, /<circle\b[^>]*cx="284"/);
});

test("preserves Sakura Daybook block metadata and time labels", () => {
  const clean = sanitizeSnippetInnerHtml(
    '<div class="xy-littleh-page app-page xy-sakura-daybook" ' +
      'data-sakura-daybook-root="sakura-daybook">' +
      '<div data-sakura-daybook-block="scene">' +
      '<time class="sdb-time">09:10</time><p>阳台的风</p></div></div>',
  );
  assert.match(clean, /data-sakura-daybook-root="sakura-daybook"/);
  assert.match(clean, /data-sakura-daybook-block="scene"/);
  assert.match(clean, /<time class="sdb-time">09:10<\/time>/);
});

test("preserves Moto Tour and Coffee Notes block metadata", () => {
  const moto = sanitizeSnippetInnerHtml(
    '<div class="xy-littleh-page app-page app-moto-tour">' +
      '<section data-moto-block="bike"><p>座驾</p></section>' +
      '<details data-moto-block="details"><summary>补充</summary>' +
      '<p>路况</p></details>' +
      '<div data-moto-block="divider"><svg viewBox="0 0 84 20">' +
      '<path d="M0 0h10v10H0z" fill="#d98fa8"></path></svg></div></div>',
  );
  const coffee = sanitizeSnippetInnerHtml(
    '<div class="xy-littleh-page app-page app-coffee-notes">' +
      '<section data-coffee-block="pour"><p>手冲</p></section>' +
      '<section data-coffee-block="flavour"><p>柑橘</p></section>' +
      '<p data-coffee-block="closing">收尾</p></div>',
  );
  assert.match(moto, /data-moto-block="bike"/);
  assert.match(moto, /data-moto-block="details"/);
  assert.match(moto, /data-moto-block="divider"/);
  assert.match(moto, /<path d="M0 0h10v10H0z" fill="#d98fa8"><\/path>/);
  assert.match(coffee, /data-coffee-block="pour"/);
  assert.match(coffee, /data-coffee-block="flavour"/);
  assert.match(coffee, /data-coffee-block="closing"/);
});

test("validates Moto Tour and Coffee Notes scoped page CSS", () => {
  for (const [file, key, themeId] of [
    ["journal-moto-tour.js", "XiaoyingMotoTour", "app-moto-tour"],
    ["journal-coffee-notes.js", "XiaoyingCoffeeNotes", "app-coffee-notes"],
  ]) {
    const asset = readFileSync(
      new URL(`../../src/main/assets/${file}`, import.meta.url),
      "utf8",
    );
    const context = { window: {} };
    runInNewContext(asset, context);
    const css = context.window[key].css;
    const block = buildJournalThemeStyleBlock(themeId, css, true);
    const parsed = parseJournalThemeStyleBlock(block);
    assert.equal(parsed.ok, true, `${file}: ${parsed.error}`);
    assert.equal(parsed.themeId, themeId);
    assert.equal(parsed.scopedCss, css.trim());
  }
});

test("retains Sakura Daybook scoped full-page CSS", () => {
  const asset = readFileSync(
    new URL(
      "../../src/main/assets/journal-sakura-daybook-data.js",
      import.meta.url,
    ),
    "utf8",
  );
  const context = { window: {} };
  runInNewContext(asset, context);
  const css = context.window.XiaoyingSakuraDaybookData.css;
  const block = buildJournalThemeStyleBlock("sakura-daybook", css, true);
  const parsed = parseJournalThemeStyleBlock(block);
  assert.equal(parsed.ok, true);
  assert.equal(parsed.themeId, "sakura-daybook");
  assert.equal(parsed.scopedCss, css.trim());
});

test("scopes snippet component CSS inside one post", () => {
  const scoped = scopeJournalThemeCss(
    ".sp-divider-dot{display:flex;gap:9px}",
    "plain",
  );
  assert.equal(scoped.ok, true);
  assert.match(
    scoped.css,
    /\.journal-document\[data-theme="plain"\] \.sp-divider-dot/,
  );
});
