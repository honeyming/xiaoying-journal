import assert from "node:assert/strict";
import test from "node:test";

import {
  buildAiSnapshot,
  createAiCommandController,
  planCommand,
} from "../src/editor-command.mjs";
import {
  encodeMindMapTree,
  mindMapFromOutline,
  mindMapHtml,
} from "../src/mind-map.mjs";

const beforeState = {
  html:
    '<h2 data-block-id="blk-title">Title</h2>' +
    '<p data-block-id="blk-body">Body text</p>' +
    '<figure data-block-id="blk-gallery" data-media-gallery="true" ' +
    'data-media-layout="grid" data-media-items="%5B%7B%22attachmentId%22%3A%22a%22%7D%5D">' +
    '<img src="file:///a.jpg" data-attachment-id="a"></figure>',
  themeId: "plain",
  themeCss: "",
  polishRules: {},
};

const galleryItems = [
  { attachmentId: "a", src: "file:///a.jpg", alt: "A" },
  { attachmentId: "b", src: "file:///b.jpg", alt: "B" },
  { attachmentId: "c", src: "file:///c.jpg", alt: "C" },
];
const galleryState = {
  html:
    '<p data-block-id="blk-body">Body</p>' +
    '<figure data-block-id="blk-gallery" data-media-gallery="true" ' +
    'data-media-layout="carousel" data-media-items="' +
    encodeURIComponent(JSON.stringify(galleryItems)) +
    '"><img src="file:///a.jpg" data-attachment-id="a">' +
    '<img src="file:///b.jpg" data-attachment-id="b">' +
    '<img src="file:///c.jpg" data-attachment-id="c"></figure>',
  themeId: "plain",
  themeCss: "",
  polishRules: {},
};
const mediaState = {
  html:
    '<h2 data-block-id="blk-title">Title</h2>' +
    '<p data-block-id="blk-body">Body text</p>' +
    '<img data-block-id="blk-photo" src="file:///photo.jpg" ' +
    'alt="River" data-attachment-id="photo-a">' +
    '<div data-block-id="blk-music" data-attachment-id="music-a" ' +
    'data-media-role="music" data-title="Evening.mp3" ' +
    'data-duration-ms="180000"></div>',
  themeId: "plain",
  themeCss: "",
  polishRules: {},
};

test("builds an addressable snapshot from editor html", () => {
  const snapshot = buildAiSnapshot(beforeState.html, {
    documentId: "draft-1",
  });

  assert.deepEqual(
    snapshot.blocks.map((block) => [block.id, block.type]),
    [
      ["blk-title", "heading"],
      ["blk-body", "paragraph"],
      ["blk-gallery", "mediaGallery"],
    ],
  );
  assert.equal(snapshot.blocks[2].galleryLayout, "grid");
  assert.equal(snapshot.blocks[2].mediaCount, 1);
  assert.match(snapshot.documentHash, /^doc-[a-f0-9]{8}$/);
});

test("describes individual gallery images in the AI snapshot", () => {
  const snapshot = buildAiSnapshot(galleryState.html);
  const gallery = snapshot.blocks.find(
    (block) => block.id === "blk-gallery",
  );

  assert.deepEqual(gallery.galleryItems, [
    { index: 1, attachmentId: "a", alt: "A" },
    { index: 2, attachmentId: "b", alt: "B" },
    { index: 3, attachmentId: "c", alt: "C" },
  ]);
});

test("exposes only reusable media metadata from the current post", () => {
  const snapshot = buildAiSnapshot(mediaState.html);

  assert.deepEqual(snapshot.availableMedia, [
    {
      attachmentId: "photo-a",
      kind: "image",
      title: "River",
    },
    {
      attachmentId: "music-a",
      kind: "music",
      title: "Evening.mp3",
    },
  ]);
  assert.equal("source" in snapshot.availableMedia[0], false);
});

test("inserts one available image after the chosen block", () => {
  const result = planCommand(
    buildAiSnapshot(mediaState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_media",
          afterBlockId: "blk-body",
          attachmentId: "photo-a",
          kind: "image",
        },
      ],
    },
    mediaState,
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /data-block-id="blk-body">Body text<\/p><img data-block-id="blk-[^"]+" data-attachment-id="photo-a" src="file:\/\/\/photo.jpg" alt="River">/,
  );
  assert.deepEqual(result.changedSections, [
    {
      kind: "media",
      id: result.changedSections[0].id,
      afterBlockId: "blk-body",
      attachmentId: "photo-a",
      mediaKind: "image",
    },
  ]);
  assert.deepEqual(result.operationGroups, [
    {
      key: "media",
      label: "Media",
      labels: ["Media · image · River"],
    },
  ]);
});

test("inserts one available music card without inventing a file path", () => {
  const result = planCommand(
    buildAiSnapshot(mediaState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_media",
          afterBlockId: "blk-photo",
          attachmentId: "music-a",
          kind: "music",
        },
      ],
    },
    mediaState,
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /<div data-block-id="blk-[^"]+" data-attachment-id="music-a" data-media-role="music" data-title="Evening\.mp3" data-duration-ms="180000"><\/div>/,
  );
});

test("moves a block without changing its id or inner content", () => {
  const result = planCommand(
    buildAiSnapshot(mediaState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "move_block",
          blockId: "blk-title",
          afterBlockId: "blk-music",
        },
      ],
    },
    mediaState,
  );

  assert.equal(result.ok, true);
  assert.ok(
    result.nextHtml.indexOf('data-block-id="blk-title"') >
      result.nextHtml.indexOf('data-block-id="blk-music"'),
  );
  assert.match(
    result.nextHtml,
    /<h2 data-block-id="blk-title">Title<\/h2>/,
  );
  assert.deepEqual(result.operationGroups, [
    {
      key: "layout",
      label: "Layout",
      labels: ["Layout · Reorder block"],
    },
  ]);
});

test("keeps html unchanged for a whole-post theme operation", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "document",
      operations: [{ op: "set_theme", themeId: "quiet-rose" }],
    },
    beforeState,
  );

  assert.equal(result.ok, true);
  assert.equal(result.nextHtml, beforeState.html);
  assert.equal(result.nextThemeId, "quiet-rose");
  assert.equal(result.changedText, false);
});

test("reports a page template operation without replacing the post body", () => {
  const html =
    '<h1 data-block-id="blk-title">Title</h1>' +
    '<p data-block-id="blk-body">Original body</p>';
  const snapshot = buildAiSnapshot(html, {
    availablePageTemplates: ["long-journal", "travel-story"],
  });
  const result = planCommand(
    snapshot,
    {
      version: 1,
      scope: "document",
      summary: "Use a page template",
      operations: [
        {
          op: "apply_page_template",
          templateId: "travel-story",
          colorMode: "light",
          designIntent: "compact",
        },
      ],
    },
    { html },
  );

  assert.equal(result.ok, true);
  assert.equal(result.nextPageTemplateId, "travel-story");
  assert.equal(result.nextPageColorMode, "light");
  assert.equal(result.nextPageDesignIntent, "compact");
  assert.match(result.nextHtml, /Original body/);
  assert.match(result.operationLabels[0], /Travel story|travel-story/);
  assert.equal(result.changedSections[0].operationIndex, 0);
  assert.equal(result.changedSections[0].kind, "page-template");
});

test("reports a plain-page reset without replacing the post body", () => {
  const html =
    '<h1 data-block-id="blk-title">Title</h1>' +
    '<p data-block-id="blk-body">Original body</p>';
  const snapshot = buildAiSnapshot(html, {
    availablePageTemplates: ["long-journal"],
  });
  const result = planCommand(
    snapshot,
    {
      version: 1,
      scope: "document",
      summary: "Remove formatting",
      operations: [{ op: "remove_page_format" }],
    },
    { html },
  );

  assert.equal(result.ok, true);
  assert.equal(result.nextRemovePageFormat, true);
  assert.equal(result.nextHtml, html);
  assert.match(result.operationLabels[0], /Plain/);
});

test("passes template guidance to the language model snapshot", () => {
  const guides = [
    {
      id: "travel-story",
      bestFor: "routes and trips",
      elements: [
        { id: "route", useWhen: "the post names several places" },
        { id: "vlog", useWhen: "the post contains video" },
      ],
    },
  ];
  const snapshot = buildAiSnapshot(
    '<p data-block-id="blk-body">Body</p>',
    {
      availablePageTemplates: ["travel-story"],
      pageTemplateGuides: guides,
    },
  );

  assert.deepEqual(snapshot.availablePageTemplates, ["travel-story"]);
  assert.deepEqual(snapshot.pageTemplateGuides, guides);
});

test("changes only the selected block type", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "set_block_type",
          blockId: "blk-body",
          type: "heading2",
        },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /<h2 data-block-id="blk-body">Body text<\/h2>/,
  );
  assert.match(result.nextHtml, /<h2 data-block-id="blk-title">/);
});

test("changes one gallery layout without losing attachment ids", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "set_gallery_layout",
          blockId: "blk-gallery",
          layout: "carousel",
        },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, true);
  assert.match(result.nextHtml, /data-media-layout="carousel"/);
  assert.match(result.nextHtml, /data-attachment-id="a"/);
});

test("applies polish to one gallery image only", () => {
  const result = planCommand(
    buildAiSnapshot(galleryState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "apply_gallery_item_polish",
          blockId: "blk-gallery",
          itemIndex: 2,
          css: "border-radius: 18px",
        },
      ],
    },
    galleryState,
    { nextPolishId: () => "xy-gallery-item-1" },
  );

  assert.equal(result.ok, true);
  const figure = result.nextHtml.match(
    /<figure[^>]+data-block-id="blk-gallery"[^>]*>/,
  )[0];
  const encodedItems = figure.match(/data-media-items="([^"]+)"/)[1];
  const items = JSON.parse(decodeURIComponent(encodedItems));
  assert.equal(items[0].polishId, undefined);
  assert.equal(items[1].polishId, "xy-gallery-item-1");
  assert.equal(items[2].polishId, undefined);
  assert.deepEqual(result.nextPolishRules, {
    "xy-gallery-item-1": "border-radius: 18px",
  });
});

test("combines whole-post theme with a gallery layout change", () => {
  const result = planCommand(
    buildAiSnapshot(galleryState.html),
    {
      version: 1,
      scope: "document",
      operations: [
        { op: "set_theme", themeId: "quiet-rose" },
        {
          op: "set_gallery_layout",
          blockId: "blk-gallery",
          layout: "grid",
        },
      ],
    },
    galleryState,
  );

  assert.equal(result.ok, true);
  assert.equal(result.nextThemeId, "quiet-rose");
  assert.match(result.nextHtml, /data-media-layout="grid"/);
  assert.match(result.nextHtml, /data-attachment-id="c"/);
});

test("combines a local semantic role with local spacing polish", () => {
  let sequence = 0;
  const result = planCommand(
    buildAiSnapshot(galleryState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "set_component_role",
          blockId: "blk-body",
          role: "lead",
        },
        {
          op: "apply_safe_polish",
          scope: "block",
          blockId: "blk-body",
          css: "margin-bottom: .6em",
        },
      ],
    },
    galleryState,
    { nextPolishId: () => `xy-local-${++sequence}` },
  );

  assert.equal(result.ok, true);
  assert.match(result.nextHtml, /data-component-role="lead"/);
  assert.match(result.nextHtml, /data-polish-id="xy-local-1"/);
  assert.deepEqual(result.nextPolishRules, {
    "xy-local-1": "margin-bottom: .6em",
  });
});

test("inserts a safe ornament and a user media slot", () => {
  const result = planCommand(
    buildAiSnapshot(galleryState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-body",
          component: "ornament",
        },
        {
          op: "insert_component",
          afterBlockId: "blk-body",
          component: "media-slot",
          text: "Photo / video slot",
        },
      ],
    },
    galleryState,
  );

  assert.equal(result.ok, true);
  assert.match(result.nextHtml, /data-component-role="ornament"/);
  assert.match(result.nextHtml, /<svg\b/);
  assert.match(result.nextHtml, /data-component-role="media-slot"/);
});

test("inserts a curated SVG ornament variant from the library", () => {
  const result = planCommand(
    buildAiSnapshot(galleryState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-body",
          component: "ornament",
          variant: "petals",
        },
      ],
    },
    galleryState,
  );
  assert.equal(result.ok, true);
  assert.match(result.nextHtml, /data-ornament-variant="petals"/);
  assert.match(result.nextHtml, /data-svg-ornament="petals"/);
  assert.match(result.nextHtml, /class="sp-svg-ornament"/);
});

test("applies typography to every paragraph without changing text", () => {
  let sequence = 0;
  const html =
    '<p data-block-id="blk-one">One</p>' +
    '<h2 data-block-id="blk-title">Title</h2>' +
    '<p data-block-id="blk-two">Two</p>';
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "apply_safe_polish",
          scope: "type",
          blockType: "paragraph",
          css: "font-size: 19px",
        },
      ],
    },
    state,
    { nextPolishId: () => `xy-type-${++sequence}` },
  );

  assert.equal(result.ok, true);
  assert.deepEqual(result.nextPolishRules, {
    "xy-type-1": "font-size: 19px",
    "xy-type-2": "font-size: 19px",
  });
  assert.match(result.nextHtml, />One<\/p>/);
  assert.match(result.nextHtml, />Title<\/h2>/);
  assert.match(result.nextHtml, />Two<\/p>/);
});

test("plans one mixed command across document, block, gallery and image", () => {
  let sequence = 0;
  const result = planCommand(
    buildAiSnapshot(galleryState.html),
    {
      version: 1,
      scope: "document",
      operations: [
        { op: "set_theme", themeId: "quiet-rose" },
        {
          op: "set_block_type",
          blockId: "blk-body",
          type: "heading2",
        },
        {
          op: "set_component_role",
          blockId: "blk-body",
          role: "lead",
        },
        {
          op: "set_gallery_layout",
          blockId: "blk-gallery",
          layout: "carousel",
        },
        {
          op: "apply_gallery_item_polish",
          blockId: "blk-gallery",
          itemIndex: 3,
          css: "border-radius: 20px",
        },
      ],
    },
    galleryState,
    { nextPolishId: () => `xy-mixed-${++sequence}` },
  );

  assert.equal(result.ok, true);
  assert.equal(result.nextThemeId, "quiet-rose");
  assert.match(result.nextHtml, /<h2 data-block-id="blk-body"/);
  assert.match(result.nextHtml, /data-component-role="lead"/);
  assert.match(result.nextHtml, /data-media-layout="carousel"/);
  assert.deepEqual(result.nextPolishRules, {
    "xy-mixed-1": "border-radius: 20px",
  });
  const encoded = result.nextHtml.match(/data-media-items="([^"]+)"/)[1];
  const items = JSON.parse(decodeURIComponent(encoded));
  assert.equal(items[2].polishId, "xy-mixed-1");
});

test("rewrites only the named block", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          text: "A calmer sentence.",
        },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, true);
  assert.match(result.nextHtml, />A calmer sentence\.<\/p>/);
  assert.match(result.nextHtml, />Title<\/h2>/);
  assert.equal(result.changedText, true);
});

test("applies exact local patches without dropping inline links or bold", () => {
  const html =
    '<p data-block-id="blk-body">今天去了' +
    '<a href="https://example.com/old">青岚湖旧桥</a>，' +
    "<strong>风很轻</strong>，还拍了照。</p>";
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "旧桥",
          text: "石桥",
        },
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "风很轻",
          text: "晚风轻",
        },
      ],
    },
    state,
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /<a href="https:\/\/example\.com\/old">青岚湖石桥<\/a>/,
  );
  assert.match(result.nextHtml, /<strong>晚风轻<\/strong>/);
  assert.equal(
    result.operationLabels.filter((label) => label === "Text · Patch")
      .length,
    2,
  );

  const snapshot = buildAiSnapshot(html);
  const text = snapshot.blocks[0].text;
  const from = text.indexOf("旧桥");
  const offsetResult = planCommand(
    snapshot,
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          from,
          to: from + 2,
          text: "石桥",
        },
      ],
    },
    state,
  );
  assert.equal(offsetResult.ok, true);
  assert.match(
    offsetResult.nextHtml,
    /<a href="https:\/\/example\.com\/old">青岚湖石桥<\/a>/,
  );
});

test("rejects exact patches that cross formatting or overlap", () => {
  const formatted =
    '<p data-block-id="blk-body">前<strong>重点</strong>后</p>';
  const crossing = planCommand(
    buildAiSnapshot(formatted),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "前重点",
          text: "开头",
        },
      ],
    },
    {
      html: formatted,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );
  const plain = '<p data-block-id="blk-body">春风很轻</p>';
  const overlapping = planCommand(
    buildAiSnapshot(plain),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "春风",
          text: "北风",
        },
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "风很轻",
          text: "夜很静",
        },
      ],
    },
    {
      html: plain,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(crossing.ok, false);
  assert.match(crossing.error, /crosses inline formatting/i);
  assert.equal(overlapping.ok, false);
  assert.match(overlapping.error, /overlap/i);
});

test("matches punctuation and spacing loosely while keeping original style", () => {
  const html =
    '<p data-block-id="blk-body">前文：春风　很轻，后文' +
    "<strong>这段不要动</strong>。</p>";
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "前文:春风 很轻,后文",
          text: "前文:东风 慢行,后文",
        },
      ],
    },
    state,
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /前文：东风 慢行，后文<strong>这段不要动<\/strong>。/,
  );
  const ellipsisHtml =
    '<p data-block-id="blk-body">春风……很轻</p>';
  const ellipsis = planCommand(
    buildAiSnapshot(ellipsisHtml),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "春风...很轻",
          text: "东风...慢行",
        },
      ],
    },
    {
      html: ellipsisHtml,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );
  assert.equal(ellipsis.ok, true);
  assert.match(ellipsis.nextHtml, /东风……慢行/);

  const duplicate = planCommand(
    buildAiSnapshot(
      '<p data-block-id="blk-body">甲说：春风，乙也说：春风。</p>',
    ),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "说:春风",
          text: "说:夏风",
        },
      ],
    },
    {
      html: '<p data-block-id="blk-body">甲说：春风，乙也说：春风。</p>',
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );
  assert.equal(duplicate.ok, false);
  assert.match(duplicate.error, /more than once/i);
});

test("applies safe polish to one stable block target", () => {
  let sequence = 0;
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "apply_safe_polish",
          scope: "block",
          blockId: "blk-body",
          css: "font-size: 18px; line-height: 1.8",
        },
      ],
    },
    beforeState,
    { nextPolishId: () => `xy-test-${++sequence}` },
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /data-block-id="blk-body" data-polish-id="xy-test-1"/,
  );
  assert.deepEqual(result.nextPolishRules, {
    "xy-test-1": "font-size: 18px; line-height: 1.8",
  });
});

test("applies a document-wide color to every text block", () => {
  let sequence = 0;
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "apply_safe_polish",
          scope: "document",
          css: "color: #e7a4b7",
        },
      ],
    },
    beforeState,
    { nextPolishId: () => `xy-doc-${++sequence}` },
  );

  assert.equal(result.ok, true);
  assert.deepEqual(result.nextPolishRules, {
    "xy-doc-1": "color: #e7a4b7",
    "xy-doc-2": "color: #e7a4b7",
  });
  assert.match(
    result.nextHtml,
    /data-block-id="blk-title" data-polish-id="xy-doc-1"/,
  );
  assert.match(
    result.nextHtml,
    /data-block-id="blk-body" data-polish-id="xy-doc-2"/,
  );
  assert.doesNotMatch(
    result.nextHtml,
    /data-block-id="blk-gallery"[^>]*data-polish-id/,
  );
});

test("aborts instead of returning a partial plan", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          text: "Changed",
        },
        {
          op: "set_block_type",
          blockId: "blk-missing",
          type: "heading2",
        },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /not part of this post/i);
  assert.equal(result.nextHtml, "");
});

test("reports title and summary suggestions without changing html", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "document",
      operations: [
        { op: "suggest_title", text: "A Better Title" },
        { op: "suggest_summary", text: "A short summary." },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, true);
  assert.equal(result.nextHtml, beforeState.html);
  assert.deepEqual(result.suggestions, [
    { kind: "title", text: "A Better Title" },
    { kind: "summary", text: "A short summary." },
  ]);
});

test("accepts an explicit no_change finish result without producing edits", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      operations: [
        {
          op: "no_change",
          reason: "Plain already fits this note.",
        },
      ],
    },
    beforeState,
  );
  assert.equal(result.ok, true);
  assert.equal(result.nextHtml, beforeState.html);
  assert.equal(result.changedText, false);
  assert.deepEqual(result.operationGroups, []);
  assert.equal(result.nextPageTemplateId, "");
});

test("reports typed summary variants with visible source blocks", () => {
  const html =
    '<h1 data-block-id="blk-title">River Ride</h1>' +
    '<p data-block-id="blk-time">At 08:30 we rode 16 km along the river.</p>' +
    '<p data-block-id="blk-feeling">The wind stayed with me all the way home.</p>';
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "suggest_summary",
          variant: "three_line",
          text: "08:30\nA 16 km ride beside the river\nThe wind came home too",
          sourceBlockIds: ["blk-time", "blk-feeling"],
        },
        {
          op: "suggest_summary",
          variant: "original_sentence",
          text: "The wind stayed with me all the way home.",
          sourceBlockIds: ["blk-feeling"],
        },
      ],
    },
    state,
  );

  assert.equal(result.ok, true);
  assert.equal(result.nextHtml, html);
  assert.equal(result.suggestions.length, 2);
  assert.equal(result.suggestions[0].variant, "three_line");
  assert.deepEqual(
    result.suggestions[0].sourceBlockIds,
    ["blk-time", "blk-feeling"],
  );
  assert.deepEqual(
    result.suggestions[0].sourceBlocks.map((block) => block.label),
    ["Block 2", "Block 3"],
  );
  assert.match(result.suggestions[0].sourceBlocks[0].excerpt, /08:30/);
  assert.equal(result.suggestions[1].variant, "original_sentence");
});

test("inserts an edited multi-line summary with editable line breaks", () => {
  const html =
    '<h1 data-block-id="blk-title">River Ride</h1>' +
    '<p data-block-id="blk-body">At 08:30 we rode 16 km.</p>';
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-title",
          component: "summary",
          text: "08:30\n16 km ride\nWind in memory",
        },
      ],
    },
    state,
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /data-component-role="summary">08:30<br>16 km ride<br>Wind in memory<\/p>/,
  );
});

test("inserts a title only through an explicit operation", () => {
  const html =
    '<p data-block-id="blk-body">First paragraph.</p>';
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "document",
      operations: [
        { op: "insert_title", text: "A New Title" },
      ],
    },
    state,
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /^<h1 data-block-id="blk-[A-Za-z0-9_-]+">A New Title<\/h1>/,
  );
  assert.match(result.nextHtml, /data-block-id="blk-body"/);
  assert.equal(result.changedText, true);
});

test("inserts an AI draft only into an empty post", () => {
  const html = '<p data-block-id="blk-empty"><br></p>';
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "insert_draft",
          text: "First paragraph.\n\nSecond paragraph.",
        },
      ],
    },
    state,
  );

  assert.equal(result.ok, true);
  assert.equal(
    (result.nextHtml.match(/<p data-block-id=/g) || []).length,
    2,
  );
  assert.match(result.nextHtml, />First paragraph\.<\/p>/);
  assert.match(result.nextHtml, />Second paragraph\.<\/p>/);
  assert.equal(result.changedText, true);
});

test("rejects an AI draft that would overwrite an existing post", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "document",
      operations: [
        { op: "insert_draft", text: "Replacement draft." },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /empty post/i);
});

test("reports every block changed by a whole-post rewrite", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-title",
          text: "A clearer title",
        },
        {
          op: "replace_text",
          blockId: "blk-body",
          text: "A clearer body",
        },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, true);
  assert.deepEqual(
    result.changedSections
      .filter((section) => section.kind === "text")
      .map((section) => section.id),
    ["blk-title", "blk-body"],
  );
});

test("inserts a three-row two-column table after the cursor block", () => {
  const snapshot = buildAiSnapshot(beforeState.html);
  snapshot.selection.blockId = "blk-body";
  const result = planCommand(
    snapshot,
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_table",
          afterBlockId: "blk-body",
          rows: 3,
          columns: 2,
        },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, true);
  assert.equal((result.nextHtml.match(/<tr>/g) || []).length, 3);
  assert.equal((result.nextHtml.match(/<td>/g) || []).length, 6);
  assert.ok(
    result.nextHtml.indexOf("journal-simple-table") >
      result.nextHtml.indexOf('data-block-id="blk-body"'),
  );
  assert.ok(
    result.nextHtml.indexOf("journal-simple-table") <
      result.nextHtml.indexOf('data-block-id="blk-gallery"'),
  );
});

test("inserts a semantic tip after the named block", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-body",
          component: "tip",
          text: "Remember this.",
        },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /<p data-block-id="blk-[A-Za-z0-9_-]+" data-component-role="tip">Remember this\.<\/p>/,
  );
  assert.match(result.nextHtml, /data-block-id="blk-title"/);
  assert.match(result.nextHtml, /data-block-id="blk-body"/);
  assert.match(result.nextHtml, /data-block-id="blk-gallery"/);
  assert.ok(
    result.nextHtml.indexOf('data-component-role="tip"') >
      result.nextHtml.indexOf('data-block-id="blk-body"'),
  );
  assert.ok(
    result.nextHtml.indexOf('data-component-role="tip"') <
      result.nextHtml.indexOf('data-block-id="blk-gallery"'),
  );
  assert.equal(result.changedText, true);
});

test("renders reusable timeline, route, dialogue, checklist, budget, fold and compare elements", () => {
  const html =
    '<p data-block-id="blk-src">08:30 出发，从家到河边。' +
    "朋友说：「慢一点。」带了手套和相机。停车花了5元。" +
    "当时觉得太慢，后来发现刚刚好。下次记得带手套。" +
    "今日词语：松弛，不着急。</p>";
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const cases = [
    {
      component: "timeline",
      items: ["08:30 出发"],
      expected: /data-component-role="timeline"><li><p>08:30 出发<\/p><\/li><\/ol>/,
    },
    {
      component: "route",
      items: ["家", "河边"],
      expected: /data-component-role="route"><li><p>家<\/p><\/li><li><p>河边<\/p><\/li><\/ol>/,
    },
    {
      component: "dialogue",
      items: ["朋友：慢一点。"],
      expected: /data-component-role="dialogue"><li><p>朋友：慢一点。<\/p><\/li><\/ul>/,
    },
    {
      component: "checklist",
      items: ["手套", "相机"],
      expected: /data-component-role="checklist"><li><p>手套<\/p><\/li><li><p>相机<\/p><\/li><\/ul>/,
    },
    {
      component: "budget",
      items: ["停车：5元"],
      expected: /data-component-role="budget"><li><p>停车：5元<\/p><\/li><\/ul>/,
    },
    {
      component: "fold",
      text: "补充\n带了手套和相机。",
      expected: /<details[^>]*data-component-role="fold"[^>]*><summary>补充<\/summary><p>带了手套和相机。<\/p><\/details>/,
    },
    {
      component: "word-card",
      text: "松弛\n不着急",
      expected: /data-component-role="word-card"[^>]*><strong>松弛<\/strong><p>不着急<\/p><\/div>/,
    },
    {
      component: "before-after",
      items: ["当时觉得太慢", "后来发现刚刚好"],
      expected: /data-component-role="before-after"><li><p>当时觉得太慢<\/p><\/li><li><p>后来发现刚刚好<\/p><\/li><\/ul>/,
    },
    {
      component: "warning",
      text: "下次记得带手套。",
      expected: /data-component-role="warning">.*?<p>下次记得带手套。<\/p><\/blockquote>/,
    },
    {
      component: "quote",
      text: "下次记得带手套。",
      expected: /<blockquote[^>]*data-component-role="quote"[^>]*><p>下次记得带手套。<\/p><\/blockquote>/,
    },
  ];
  for (const item of cases) {
    const result = planCommand(
      buildAiSnapshot(html),
      {
        version: 1,
        scope: "block",
        operations: [
          {
            op: "insert_component",
            afterBlockId: "blk-src",
            component: item.component,
            ...(item.items ? { items: item.items } : { text: item.text }),
            sourceBlockIds: ["blk-src"],
          },
        ],
      },
      state,
    );
    assert.equal(result.ok, true, item.component + ": " + result.error);
    assert.match(result.nextHtml, item.expected, item.component);
  }
});

test("inserts a grounded summary, contents list and subheading without touching body", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-title",
          component: "summary",
          text: "A quiet morning ride.",
        },
        {
          op: "insert_component",
          afterBlockId: "blk-title",
          component: "contents",
          items: ["Morning", "Afternoon"],
        },
        {
          op: "insert_heading",
          afterBlockId: "blk-title",
          text: "Morning",
          level: 2,
        },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, true);
  assert.match(result.nextHtml, /data-component-role="summary">A quiet morning ride\.<\/p>/);
  assert.match(
    result.nextHtml,
    /<ul data-block-id="blk-[^"]+" data-component-role="contents"><li data-component-role="contents-item" data-toc-target="blk-[^"]+"><p>Morning<\/p><\/li><\/ul>/,
  );
  assert.doesNotMatch(result.nextHtml, /<p>Afternoon<\/p>/);
  assert.match(result.nextHtml, /<h2 data-block-id="blk-[^"]+">Morning<\/h2>/);
  assert.match(result.nextHtml, /<p data-block-id="blk-body">Body text<\/p>/);
  assert.ok(
    result.nextHtml.indexOf('data-component-role="summary"') <
      result.nextHtml.indexOf('data-component-role="contents"'),
  );
  assert.ok(
    result.nextHtml.indexOf('data-component-role="contents"') <
      result.nextHtml.indexOf(">Morning</h2>"),
  );
  assert.ok(
    result.nextHtml.indexOf(">Morning</h2>") <
      result.nextHtml.indexOf('<p data-block-id="blk-body">'),
  );
  const structural = result.changedSections.filter((section) =>
    ["heading", "component"].includes(section.kind),
  );
  assert.equal(structural.length, 3);
  assert.equal(structural.every((section) => section.action === "insert"), true);
  assert.deepEqual(
    structural.map((section) => section.operationIndex),
    [0, 1, 2],
  );
  assert.deepEqual(
    structural.map((section) => section.kind === "heading"
      ? "heading-" + section.level
      : section.component),
    ["summary", "contents", "heading-2"],
  );
  assert.equal(
    structural.every((section) =>
      result.nextHtml.includes(`data-block-id="${section.blockId}"`),
    ),
    true,
  );
  assert.equal(result.changedText, true);
});

test("splits one long paragraph into phases with headings and bound contents", () => {
  const html =
    '<h1 data-block-id="blk-title">River Ride</h1>' +
    '<p data-block-id="blk-long">' +
    "We left at eight. The wind grew strong by the river. We rode home slowly." +
    "</p>";
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-title",
          component: "contents",
          items: ["The river", "Home"],
        },
        {
          op: "split_paragraph",
          blockId: "blk-long",
          segments: [
            { text: "We left at eight. " },
            {
              heading: "The river",
              headingLevel: 2,
              text: "The wind grew strong by the river. ",
            },
            {
              heading: "Home",
              headingLevel: 3,
              text: "We rode home slowly.",
            },
          ],
        },
      ],
    },
    state,
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /<p data-block-id="blk-long">We left at eight\.<\/p>/,
  );
  const headings = [
    ...result.nextHtml.matchAll(
      /<h([23]) data-block-id="(blk-[^"]+)">([^<]+)<\/h\1>/g,
    ),
  ].map((match) => ({
    level: Number(match[1]),
    id: match[2],
    text: match[3],
  }));
  assert.deepEqual(
    headings.map((heading) => [heading.level, heading.text]),
    [[2, "The river"], [3, "Home"]],
  );
  const targets = [
    ...result.nextHtml.matchAll(/data-toc-target="([^"]+)"/g),
  ].map((match) => match[1]);
  assert.deepEqual(targets, headings.map((heading) => heading.id));
  assert.match(result.nextHtml, /The wind grew strong by the river\.<\/p>/);
  assert.match(result.nextHtml, /We rode home slowly\.<\/p>/);
});

test("allows a lossless paragraph split without headings through the quality gate", () => {
  const html =
    '<p data-block-id="blk-long">朋友说：「慢一点。」停车花了5元，喝咖啡18元。</p>';
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "split_paragraph",
          blockId: "blk-long",
          segments: [
            { text: "朋友说：「慢一点。」" },
            { text: "停车花了5元，喝咖啡18元。" },
          ],
        },
      ],
    },
    {
      html,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /<p data-block-id="blk-long">朋友说：「慢一点。」<\/p><p data-block-id="blk-[^"]+">停车花了5元，喝咖啡18元。<\/p>/,
  );
});

test("merges adjacent paragraphs without losing text or inline marks", () => {
  const html =
    '<h1 data-block-id="blk-title">River Ride</h1>' +
    '<p data-block-id="blk-first"><strong>First half.</strong></p>\n' +
    '<p data-block-id="blk-next"><em>Second half.</em></p>' +
    '<p data-block-id="blk-later">Later.</p>';
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "merge_blocks",
          blockId: "blk-first",
          nextBlockId: "blk-next",
          separator: " ",
        },
      ],
    },
    {
      html,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(result.ok, true);
  assert.equal(
    result.nextHtml,
    '<h1 data-block-id="blk-title">River Ride</h1>' +
      '<p data-block-id="blk-first"><strong>First half.</strong> ' +
      "<em>Second half.</em></p>" +
      '<p data-block-id="blk-later">Later.</p>',
  );
  assert.equal(result.changedText, true);
});

test("keeps factual proofreading findings read-only beside safe fixes", () => {
  const html =
    '<p data-block-id="blk-first">08:30 出发，骑行 16 公里。</p>' +
    '<p data-block-id="blk-next">上午 9:10 到达，路程 18 km。</p>';
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "document",
      summary: "Fix unit spacing; report the distance conflict.",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-first",
          find: "16 公里",
          text: "16公里",
        },
        {
          op: "suggest_proofreading",
          category: "number",
          severity: "error",
          message: "里程分别写了 16 公里和 18 km，请确认保留哪一个。",
          blockIds: ["blk-first", "blk-next"],
        },
      ],
    },
    {
      html,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(result.ok, true);
  assert.match(result.nextHtml, />08:30 出发，骑行 16公里。<\/p>/);
  assert.match(result.nextHtml, />上午 9:10 到达，路程 18 km。<\/p>/);
  assert.equal(result.suggestions.length, 1);
  assert.equal(result.suggestions[0].kind, "finding");
  assert.equal(result.suggestions[0].category, "number");
  assert.equal(result.suggestions[0].severity, "error");
  assert.deepEqual(
    result.suggestions[0].sourceBlockIds,
    ["blk-first", "blk-next"],
  );
  assert.deepEqual(
    result.suggestions[0].sourceBlocks.map((block) => block.id),
    ["blk-first", "blk-next"],
  );
  assert.equal(result.suggestions[0].text, "里程分别写了 16 公里和 18 km，请确认保留哪一个。");
});

test("reports source-grounded tags, mood, places, people and routes without writing", () => {
  const html =
    '<p data-block-id="blk-one">和阿沅从家骑车去潮白河，心里很 Calm。</p>' +
    '<p data-block-id="blk-two">傍晚沿右堤路返回家。</p>';
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "document",
      summary: "Suggest metadata only.",
      operations: [
        {
          op: "suggest_metadata",
          kind: "tag",
          value: "骑行",
          sourceBlockIds: ["blk-one"],
        },
        {
          op: "suggest_metadata",
          kind: "mood",
          value: "Calm",
          sourceBlockIds: ["blk-one"],
        },
        {
          op: "suggest_metadata",
          kind: "place",
          value: "潮白河",
          sourceBlockIds: ["blk-one"],
        },
        {
          op: "suggest_metadata",
          kind: "person",
          value: "阿沅",
          sourceBlockIds: ["blk-one"],
        },
        {
          op: "suggest_metadata",
          kind: "event",
          value: "傍晚骑行",
          sourceBlockIds: ["blk-one", "blk-two"],
        },
        {
          op: "suggest_metadata",
          kind: "route",
          value: "家 → 潮白河 → 右堤路 → 家",
          sourceBlockIds: ["blk-one", "blk-two"],
        },
      ],
    },
    {
      html,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(result.ok, true);
  assert.equal(result.nextHtml, html);
  assert.equal(result.changedText, false);
  assert.deepEqual(
    result.suggestions.map((item) => [
      item.kind,
      item.metadataKind,
      item.text,
    ]),
    [
      ["metadata", "tag", "骑行"],
      ["metadata", "mood", "Calm"],
      ["metadata", "place", "潮白河"],
      ["metadata", "person", "阿沅"],
      ["metadata", "event", "傍晚骑行"],
      ["metadata", "route", "家 → 潮白河 → 右堤路 → 家"],
    ],
  );
  assert.deepEqual(
    result.suggestions[0].sourceBlocks.map((block) => block.id),
    ["blk-one"],
  );
  assert.deepEqual(
    result.suggestions[5].sourceBlockIds,
    ["blk-one", "blk-two"],
  );
});

test("reports independent multi-version drafts without changing the source", () => {
  const html =
    '<h1 data-block-id="blk-title">河边的下午</h1>' +
    '<p data-block-id="blk-body">风停了，我们在河边坐到天黑。</p>';
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "document",
      summary: "Six independent versions.",
      operations: [
        {
          op: "suggest_version",
          variant: "concise",
          text: "# 河边的下午\n\n风停后，我们在河边坐到天黑。",
        },
        {
          op: "suggest_version",
          variant: "gentle",
          text: "# 河边的下午\n\n风慢慢停了，我们坐在河边，一直坐到天色暗下来。",
        },
        {
          op: "suggest_version",
          variant: "moments",
          text: "风停以后，河边安静得只剩黄昏。",
        },
        {
          op: "suggest_version",
          variant: "wechat",
          text: "# 河边的下午\n\n## 风停以后\n\n我们坐到天黑。",
        },
        {
          op: "suggest_version",
          variant: "english",
          text: "# An Afternoon by the River\n\nWhen the wind stopped, we sat by the river until dark.",
        },
        {
          op: "suggest_version",
          variant: "bilingual",
          text: "# 河边的下午 / An Afternoon by the River\n\n风停了，我们坐到天黑。\nWhen the wind stopped, we sat until dark.",
        },
      ],
    },
    {
      html,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(result.ok, true);
  assert.equal(result.nextHtml, html);
  assert.equal(result.changedText, false);
  assert.deepEqual(
    result.suggestions.map((item) => [item.kind, item.variant]),
    [
      ["version", "concise"],
      ["version", "gentle"],
      ["version", "moments"],
      ["version", "wechat"],
      ["version", "english"],
      ["version", "bilingual"],
    ],
  );
  assert.match(result.suggestions[4].text, /Afternoon by the River/);
  assert.match(result.suggestions[5].text, /风停了/);
});

test("plans phone-readable media layouts, captions and duplicate review", () => {
  const items = [
    { attachmentId: "a", kind: "image", src: "file:///a.jpg", alt: "河面" },
    { attachmentId: "a", kind: "image", src: "file:///a.jpg", alt: "河面" },
    { attachmentId: "b", kind: "image", src: "file:///b.jpg", alt: "" },
  ];
  const html =
    '<p data-block-id="blk-p1">周末去了潮白河。</p>' +
    '<p data-block-id="blk-p2">风很大，河面一直发亮。</p>' +
    '<p data-block-id="blk-p3">在岸边停了十二分钟。</p>' +
    '<p data-block-id="blk-p4">回家时天已经暗了。</p>' +
    '<figure data-block-id="blk-gallery" data-media-gallery="true" ' +
    'data-media-layout="carousel" data-media-items="' +
    encodeURIComponent(JSON.stringify(items)) + '">' +
    '<img src="file:///a.jpg" alt="河面" data-attachment-id="a" data-media-index="0">' +
    '<img src="file:///a.jpg" alt="河面" data-attachment-id="a" data-media-index="1">' +
    '<img src="file:///b.jpg" alt="" data-attachment-id="b" data-media-index="2">' +
    "</figure>";
  const snapshot = buildAiSnapshot(html);

  assert.equal(snapshot.mediaPlan.galleries.length, 1);
  assert.equal(snapshot.mediaPlan.uniquePhotosAndVideos, 2);
  assert.equal(snapshot.mediaPlan.totalGalleryItems, 3);
  assert.equal(snapshot.mediaPlan.galleries[0].recommendedLayout, "grid");
  assert.equal(snapshot.mediaPlan.galleries[0].items[0].kind, "image");
  assert.equal(snapshot.mediaPlan.duplicates.length, 1);
  assert.equal(snapshot.mediaPlan.duplicates[0].attachmentId, "a");
  assert.equal(snapshot.mediaPlan.duplicates[0].occurrences.length, 2);
  assert.equal(snapshot.mediaPlan.allAtEnd, true);
  assert.equal(snapshot.mediaPlan.visualSimilarityAvailable, false);

  const result = planCommand(
    snapshot,
    {
      version: 1,
      scope: "document",
      summary: "Use a visible grid and flag the duplicate.",
      operations: [
        {
          op: "set_gallery_layout",
          blockId: "blk-gallery",
          layout: "grid",
        },
        {
          op: "set_gallery_item_caption",
          blockId: "blk-gallery",
          itemIndex: 1,
          caption: "风把河面吹亮",
        },
        {
          op: "suggest_media_review",
          issue: "duplicate",
          severity: "warning",
          message: "同一张照片在画廊中出现两次，请确认是否保留一张。",
          blockIds: ["blk-gallery"],
        },
      ],
    },
    {
      html,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(result.ok, true);
  assert.match(result.nextHtml, /data-media-layout="grid"/);
  assert.match(
    result.nextHtml,
    /<img src="file:\/\/\/a\.jpg" data-attachment-id="a" data-media-index="0" alt="风把河面吹亮">/,
  );
  assert.match(
    result.nextHtml,
    /<img src="file:\/\/\/a\.jpg" alt="河面" data-attachment-id="a" data-media-index="1">/,
  );
  const encoded = result.nextHtml.match(/data-media-items="([^"]+)"/)[1];
  const updatedItems = JSON.parse(decodeURIComponent(encoded));
  assert.equal(updatedItems[0].alt, "风把河面吹亮");
  assert.equal(updatedItems[1].alt, "河面");
  assert.equal(updatedItems[0].attachmentId, "a");
  assert.equal(result.suggestions.length, 1);
  assert.equal(result.suggestions[0].kind, "finding");
  assert.equal(result.suggestions[0].category, "media-duplicate");
  assert.deepEqual(result.suggestions[0].sourceBlockIds, ["blk-gallery"]);
});

test("drops stale contents items and removes an unbound contents list", () => {
  const html =
    '<h1 data-block-id="blk-title">Title</h1>' +
    '<ul data-block-id="blk-toc" data-component-role="contents">' +
    '<li data-component-role="contents-item" data-toc-target="blk-gone"><p>Old</p></li>' +
    "</ul>" +
    '<p data-block-id="blk-body">Body remains.</p>';
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      operations: [
        {
          op: "insert_heading",
          afterBlockId: "blk-title",
          level: 2,
          text: "Fresh",
        },
      ],
    },
    {
      html,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(result.ok, true);
  assert.doesNotMatch(result.nextHtml, /data-component-role="contents"/);
  assert.doesNotMatch(result.nextHtml, />Old<\/p>/);
  assert.match(result.nextHtml, />Fresh<\/h2>/);
  assert.match(result.nextHtml, />Body remains\.<\/p>/);
});

test("replaces one paragraph with editable steps and keeps siblings", () => {
  const result = planCommand(
    buildAiSnapshot(beforeState.html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_with_component",
          blockId: "blk-body",
          component: "steps",
          items: ["First", "Second"],
        },
      ],
    },
    beforeState,
  );

  assert.equal(result.ok, true);
  assert.match(
    result.nextHtml,
    /<ol data-block-id="blk-body" data-component-role="steps"><li><p>First<\/p><\/li><li><p>Second<\/p><\/li><\/ol>/,
  );
  assert.match(result.nextHtml, /data-block-id="blk-title"/);
  assert.match(result.nextHtml, /data-block-id="blk-gallery"/);
  assert.equal(result.changedText, true);
});

test("clears a component role without changing the block text", () => {
  const html =
    '<p data-block-id="blk-body" data-component-role="lead">Body text</p>';
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "set_component_role",
          blockId: "blk-body",
          role: "",
        },
      ],
    },
    state,
  );

  assert.equal(result.ok, true);
  assert.equal(result.nextHtml, '<p data-block-id="blk-body">Body text</p>');
  assert.equal(result.changedText, false);
});

test("applies photo pair only to an existing two-image gallery", () => {
  const html =
    '<p data-block-id="blk-body">Body</p>' +
    '<figure data-block-id="blk-gallery" data-media-layout="carousel" ' +
    'data-media-items="' +
    encodeURIComponent(
      JSON.stringify(galleryItems.slice(0, 2)),
    ) +
    '"><img src="file:///a.jpg" data-attachment-id="a">' +
    '<img src="file:///b.jpg" data-attachment-id="b"></figure>';
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(html),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_with_component",
          blockId: "blk-gallery",
          component: "photo-pair",
        },
      ],
    },
    state,
  );

  assert.equal(result.ok, true);
  assert.match(result.nextHtml, /data-component-role="photo-pair"/);
  assert.match(result.nextHtml, /data-media-layout="grid"/);
  assert.match(result.nextHtml, /data-attachment-id="a"/);
  assert.match(result.nextHtml, /data-attachment-id="b"/);
  assert.equal(result.changedText, false);
});

test("previews without mutation, applies once, then undoes everything", () => {
  let state = {
    ...beforeState,
    polishRules: { "xy-existing": "opacity: .9" },
  };
  let transactions = 0;
  const controller = createAiCommandController({
    getHtml: () => state.html,
    setHtml: (html) => {
      transactions += 1;
      state = { ...state, html };
    },
    getState: () => ({ ...state }),
    commitState: (next) => {
      state = {
        ...state,
        themeId: next.nextThemeId,
        themeCss: next.nextThemeCss,
        polishRules: next.nextPolishRules,
      };
    },
  });
  const snapshot = buildAiSnapshot(state.html);
  const preview = controller.preview({
    version: 1,
    scope: "document",
    operations: [
      { op: "set_theme", themeId: "quiet-rose" },
      {
        op: "set_component_role",
        blockId: "blk-body",
        role: "lead",
      },
    ],
  }, snapshot);

  assert.equal(preview.ok, true);
  assert.equal(transactions, 0);
  assert.equal(state.themeId, "plain");

  const applied = controller.apply();
  assert.equal(applied.ok, true);
  assert.equal(transactions, 1);
  assert.equal(state.themeId, "quiet-rose");
  assert.match(state.html, /data-component-role="lead"/);

  const undone = controller.undo();
  assert.equal(undone, true);
  assert.equal(transactions, 2);
  assert.equal(state.html, beforeState.html);
  assert.equal(state.themeId, "plain");
  assert.deepEqual(state.polishRules, {
    "xy-existing": "opacity: .9",
  });
});

test("previews and undoes one mixed semantic component plan", () => {
  let state = {
    ...beforeState,
    polishRules: {},
  };
  let transactions = 0;
  const controller = createAiCommandController({
    getHtml: () => state.html,
    setHtml: (html) => {
      transactions += 1;
      state = { ...state, html };
    },
    getState: () => ({ ...state }),
    commitState: (next) => {
      state = {
        ...state,
        themeId: next.nextThemeId,
        themeCss: next.nextThemeCss,
        polishRules: next.nextPolishRules,
      };
    },
  });
  const preview = controller.preview(
    {
      version: 1,
      scope: "document",
      operations: [
        { op: "set_theme", themeId: "quiet-rose" },
        {
          op: "insert_component",
          afterBlockId: "blk-body",
          component: "highlight",
          text: "A calmer sentence.",
        },
        {
          op: "replace_with_component",
          blockId: "blk-title",
          component: "lead",
        },
      ],
    },
    buildAiSnapshot(state.html),
  );

  assert.equal(preview.ok, true);
  assert.equal(transactions, 0);

  assert.equal(controller.apply().ok, true);
  assert.equal(transactions, 1);
  assert.match(state.html, /data-component-role="highlight"/);
  assert.match(state.html, /data-component-role="lead"/);
  assert.equal(state.themeId, "quiet-rose");

  assert.equal(controller.undo(), true);
  assert.equal(transactions, 2);
  assert.equal(state.html, beforeState.html);
  assert.equal(state.themeId, "plain");
});

test("keeps AI undo from overwriting later manual edits", () => {
  let state = {
    ...beforeState,
    polishRules: {},
  };
  let transactions = 0;
  const controller = createAiCommandController({
    getHtml: () => state.html,
    setHtml: (html) => {
      transactions += 1;
      state = { ...state, html };
    },
    getState: () => ({ ...state }),
    commitState: (next) => {
      state = {
        ...state,
        themeId: next.nextThemeId,
        themeCss: next.nextThemeCss,
        polishRules: next.nextPolishRules,
      };
    },
  });
  const preview = controller.preview(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          text: "A calmer body.",
        },
      ],
    },
    buildAiSnapshot(state.html),
  );
  assert.equal(preview.ok, true);
  assert.equal(controller.apply().ok, true);
  assert.equal(controller.canUndo(), true);

  state = {
    ...state,
    html: state.html.replace("A calmer body.", "Manual follow-up"),
  };
  assert.equal(controller.canUndo(), false);
  assert.equal(controller.undo(), false);
  assert.match(state.html, /Manual follow-up/);
  assert.equal(transactions, 1);
});

test("groups text, media and movement while applying once and undoing once", () => {
  let state = { ...mediaState };
  let transactions = 0;
  const controller = createAiCommandController({
    getHtml: () => state.html,
    setHtml: (html) => {
      transactions += 1;
      state = { ...state, html };
    },
    getState: () => ({ ...state }),
    commitState: (next) => {
      state = {
        ...state,
        themeId: next.nextThemeId,
        themeCss: next.nextThemeCss,
        polishRules: next.nextPolishRules,
      };
    },
  });
  const preview = controller.preview(
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          text: "Body revised",
        },
        {
          op: "insert_media",
          afterBlockId: "blk-body",
          attachmentId: "music-a",
          kind: "music",
        },
        {
          op: "move_block",
          blockId: "blk-title",
          afterBlockId: "blk-music",
        },
      ],
    },
    buildAiSnapshot(state.html),
  );

  assert.equal(preview.ok, true);
  assert.deepEqual(
    preview.operationGroups.map((group) => [
      group.label,
      group.labels.length,
    ]),
    [
      ["Layout", 1],
      ["Media", 1],
      ["Content", 1],
    ],
  );
  assert.equal(transactions, 0);

  assert.equal(controller.apply().ok, true);
  assert.equal(transactions, 1);
  assert.match(state.html, /Body revised/);
  assert.equal(
    (state.html.match(/data-attachment-id="music-a"/g) || []).length,
    2,
  );
  assert.ok(
    state.html.indexOf('data-block-id="blk-title"') >
      state.html.indexOf('data-block-id="blk-music"'),
  );

  assert.equal(controller.undo(), true);
  assert.equal(transactions, 2);
  assert.equal(state.html, mediaState.html);
});

test("cancel clears a preview without dispatching a transaction", () => {
  let transactions = 0;
  const controller = createAiCommandController({
    getHtml: () => beforeState.html,
    setHtml: () => {
      transactions += 1;
    },
    getState: () => ({ ...beforeState }),
    commitState: () => {},
  });
  controller.preview(
    {
      version: 1,
      scope: "document",
      operations: [{ op: "set_theme", themeId: "quiet-rose" }],
    },
    buildAiSnapshot(beforeState.html),
  );

  assert.equal(controller.cancel(), true);
  assert.equal(controller.apply(), null);
  assert.equal(transactions, 0);
});

test("lets Ying expand and rebuild embedded mind maps as one plan", () => {
  const tree = mindMapFromOutline(
    "潮白河骑行",
    "- 出发\n  - 早晨\n- 路线\n  - 右堤路",
  );
  const html =
    '<p data-block-id="blk-body">今天骑车去了潮白河。</p>' +
    '<div data-block-id="blk-map" class="sakura-mind-map" ' +
    'data-mind-map="true" data-mind-map-tree="' +
    encodeMindMapTree(tree) +
    '">' +
    mindMapHtml(tree) +
    "</div>";
  const state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const snapshot = buildAiSnapshot(html);
  const mapBlock = snapshot.blocks.find(
    (block) => block.id === "blk-map",
  );
  assert.equal(mapBlock.type, "mindMap");
  assert.equal(mapBlock.mindMapTitle, "潮白河骑行");
  assert.match(mapBlock.text, /右堤路/);

  const expanded = planCommand(
    snapshot,
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "expand_mind_map",
          blockId: "blk-map",
          nodeId: "n2",
          items: ["桥边休息", "回家补给"],
        },
      ],
    },
    state,
  );
  assert.equal(expanded.ok, true);
  assert.equal(expanded.changedText, true);
  assert.match(expanded.nextHtml, /桥边休息/);
  assert.match(expanded.nextHtml, /回家补给/);
  assert.equal(
    expanded.operationGroups.some((group) => group.key === "mindmap"),
    true,
  );

  const rebuilt = planCommand(
    buildAiSnapshot(state.html),
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "replace_mind_map",
          blockId: "blk-map",
          title: "潮白河半日骑行",
          outline: "- 风\n- 河\n  - 右堤路",
        },
        {
          op: "insert_mind_map",
          afterBlockId: "blk-body",
          title: "摘要",
          outline: "- 冬日\n- 慢骑",
        },
      ],
    },
    state,
  );
  assert.equal(rebuilt.ok, true);
  assert.match(rebuilt.nextHtml, /潮白河半日骑行/);
  assert.match(rebuilt.nextHtml, /data-mind-map="true"/);
  assert.equal(
    (rebuilt.nextHtml.match(/data-mind-map="true"/g) || []).length,
    2,
  );
});

test("rejects mind-map AI edits with missing nodes or wrong targets", () => {
  const tree = mindMapFromOutline("Plan", "- One");
  const html =
    '<div data-block-id="blk-map" class="sakura-mind-map" ' +
    'data-mind-map="true" data-mind-map-tree="' +
    encodeMindMapTree(tree) +
    '">' +
    mindMapHtml(tree) +
    "</div>";
  const snapshot = buildAiSnapshot(html);
  assert.equal(
    planCommand(
      snapshot,
      {
        version: 1,
        scope: "block",
        operations: [
          {
            op: "expand_mind_map",
            blockId: "blk-map",
            nodeId: "missing",
            items: ["X"],
          },
        ],
      },
      { html, themeId: "plain", themeCss: "", polishRules: {} },
    ).ok,
    false,
  );
});

test("meets the AI command performance gates for fifty blocks", () => {
  const html = Array.from(
    { length: 50 },
    (_value, index) =>
      `<p data-block-id="blk-${index}">Paragraph ${index}</p>`,
  ).join("");
  const snapshotStarted = performance.now();
  const snapshot = buildAiSnapshot(html);
  const snapshotMs = performance.now() - snapshotStarted;
  assert.ok(snapshotMs <= 150, `snapshot took ${snapshotMs.toFixed(1)}ms`);

  let state = {
    html,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  let transactions = 0;
  const controller = createAiCommandController({
    getHtml: () => state.html,
    setHtml: (nextHtml) => {
      transactions += 1;
      state = { ...state, html: nextHtml };
    },
    getState: () => ({ ...state }),
    commitState: (next) => {
      state = {
        ...state,
        themeId: next.nextThemeId,
        themeCss: next.nextThemeCss,
        polishRules: next.nextPolishRules,
      };
    },
  });
  const operations = snapshot.blocks.slice(0, 12).map((block) => ({
    op: "set_component_role",
    blockId: block.id,
    role: "lead",
  }));
  const previewStarted = performance.now();
  assert.equal(
    controller.preview(
      {
        version: 1,
        scope: "block",
        operations,
      },
      snapshot,
    ).ok,
    true,
  );
  const previewMs = performance.now() - previewStarted;
  assert.ok(previewMs <= 250, `preview took ${previewMs.toFixed(1)}ms`);

  const applyStarted = performance.now();
  assert.equal(controller.apply().ok, true);
  const applyMs = performance.now() - applyStarted;
  assert.ok(applyMs <= 500, `apply took ${applyMs.toFixed(1)}ms`);
  assert.equal(transactions, 1);

  const undoStarted = performance.now();
  assert.equal(controller.undo(), true);
  const undoMs = performance.now() - undoStarted;
  assert.ok(undoMs <= 500, `undo took ${undoMs.toFixed(1)}ms`);
  assert.equal(transactions, 2);
  assert.equal(state.html, html);
});

test("attaches editorial quality to every AI plan preview", () => {
  const before =
    '<p data-block-id="blk-body">' +
    "今天下午骑车去了青岚湖。河边的风很大，我把车停在旧桥旁边，坐了一会儿。</p>";
  const state = {
    html: before,
    themeId: "plain",
    themeCss: "",
    polishRules: {},
  };
  const result = planCommand(
    buildAiSnapshot(before),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          text:
            "下午骑车去青岚湖，风从耳边过去。把车靠在旧桥旁，看暮色慢慢落下来。",
        },
      ],
    },
    state,
  );

  assert.equal(result.ok, true);
  assert.ok(result.quality);
  assert.ok(result.quality.rewrite);
  assert.ok(result.quality.layout);
  assert.equal(result.quality.gate.ready, true);
  assert.ok(result.quality.score >= 70);
  assert.ok(result.quality.rewrite.score >= 75);
});

test("blocks an unchanged rewrite in the quality gate", () => {
  const original =
    "今天去了青岚湖，风很轻，回来时天色已经暗了。";
  const before = `<p data-block-id="blk-body">${original}</p>`;
  const result = planCommand(
    buildAiSnapshot(before),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          text: original,
        },
      ],
    },
    {
      html: before,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /unchanged/i);
});

test("keeps a formulaic rewrite reviewable with a lower score and warning", () => {
  const before =
    "<p data-block-id=\"blk-body\">" +
    "下午去河边走了一圈。风很轻，桥下的水面慢慢亮起来。回家时天色暗了。</p>";
  const result = planCommand(
    buildAiSnapshot(before),
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          text:
            "在这个快节奏的时代，不禁让人放慢脚步。在这个快节奏的时代，不禁让人放慢脚步。风很轻，桥下的水面慢慢亮起来。值得一提的是，回家时天色暗了，让人流连忘返。",
        },
      ],
    },
    {
      html: before,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(result.ok, true);
  assert.ok(
    result.quality.issues.some(
      (item) => item.code === "formulaic_language",
    ),
  );
  assert.ok(result.quality.rewrite.score < 80);
});

test("blocks an over-decorated short layout in the quality gate", () => {
  const before =
    '<p data-block-id="blk-body">今天风很轻，河边很安静。</p>';
  const result = planCommand(
    buildAiSnapshot(before),
    {
      version: 1,
      scope: "block",
      operations: Array.from({ length: 7 }, () => ({
        op: "insert_component",
        afterBlockId: "blk-body",
        component: "ornament",
      })),
    },
    {
      html: before,
      themeId: "plain",
      themeCss: "",
      polishRules: {},
    },
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /too short|decoration/i);
});
