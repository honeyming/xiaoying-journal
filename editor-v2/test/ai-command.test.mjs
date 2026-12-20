import assert from "node:assert/strict";
import test from "node:test";

import {
  localEditorCommandPlan,
  normalizeCommandPlan,
} from "../src/ai-command.mjs";

const snapshot = {
  documentId: "draft-1",
  documentHash: "hash-1",
  selectedText: "",
  selection: {
    blockId: "blk-body",
    from: 0,
    to: 0,
    text: "",
  },
  blocks: [
    {
      id: "blk-title",
      type: "heading",
      headingLevel: 1,
      text: "Title",
      galleryLayout: "",
      mediaCount: 0,
    },
    {
      id: "blk-body",
      type: "paragraph",
      text: "Body text",
      galleryLayout: "",
      mediaCount: 0,
    },
    {
      id: "blk-gallery",
      type: "mediaGallery",
      text: "",
      galleryLayout: "grid",
      mediaCount: 3,
      galleryItems: [
        { index: 1, attachmentId: "photo-1", alt: "One" },
        { index: 2, attachmentId: "photo-2", alt: "Two" },
        { index: 3, attachmentId: "photo-3", alt: "Three" },
      ],
    },
  ],
  availableMedia: [
    { attachmentId: "photo-1", kind: "image", title: "One" },
    { attachmentId: "music-1", kind: "music", title: "Evening.mp3" },
  ],
  availableThemes: ["plain", "quiet-rose"],
  availableStylePresets: ["magazine-ink", "soft-paper"],
};

test("normalizes a valid multi-operation command plan", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      summary: "Use a softer layout.",
      operations: [
        { op: "set_theme", themeId: "quiet-rose" },
        {
          op: "set_gallery_layout",
          blockId: "blk-gallery",
          layout: "carousel",
        },
        {
          op: "set_component_role",
          blockId: "blk-body",
          role: "lead",
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, true);
  assert.equal(result.plan.operations.length, 3);
  assert.deepEqual(result.warnings, []);
});

test("rejects an unknown operation", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [{ op: "run_javascript", code: "alert(1)" }],
    },
    snapshot,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /not supported/i);
});

test("rejects a block that is not in the current snapshot", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        { op: "set_block_type", blockId: "blk-missing", type: "heading2" },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /not part of this post/i);
});

test("normalizes insertion of media already present in the post", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_media",
          afterBlockId: "blk-body",
          attachmentId: "photo-1",
          kind: "image",
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, true);
  assert.deepEqual(result.plan.operations, [
    {
      op: "insert_media",
      afterBlockId: "blk-body",
      attachmentId: "photo-1",
      kind: "image",
    },
  ]);
});

test("rejects media that is not in the current editor snapshot", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "insert_media",
          afterBlockId: "blk-body",
          attachmentId: "https://example.com/untrusted.jpg",
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /not available in this post/i);
});

test("normalizes block movement between existing anchors", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "move_block",
          blockId: "blk-title",
          afterBlockId: "blk-body",
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, true);
  assert.deepEqual(result.plan.operations, [
    {
      op: "move_block",
      blockId: "blk-title",
      afterBlockId: "blk-body",
    },
  ]);
});

test("rejects moving a block after itself", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "move_block",
          blockId: "blk-body",
          afterBlockId: "blk-body",
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /cannot be moved after itself/i);
});

test("normalizes a lossless merge of adjacent paragraphs", () => {
  const flowSnapshot = {
    ...snapshot,
    blocks: [
      { id: "blk-first", type: "paragraph", text: "First half." },
      { id: "blk-next", type: "paragraph", text: "Second half." },
      { id: "blk-later", type: "paragraph", text: "Later." },
    ],
  };
  const merged = normalizeCommandPlan(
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
    flowSnapshot,
  );

  assert.equal(merged.ok, true);
  assert.deepEqual(merged.plan.operations, [
    {
      op: "merge_blocks",
      blockId: "blk-first",
      nextBlockId: "blk-next",
      separator: " ",
    },
  ]);

  const nonAdjacent = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "merge_blocks",
          blockId: "blk-first",
          nextBlockId: "blk-later",
        },
      ],
    },
    flowSnapshot,
  );
  assert.equal(nonAdjacent.ok, false);
  assert.match(nonAdjacent.error, /immediately after/i);

  const markup = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "merge_blocks",
          blockId: "blk-first",
          nextBlockId: "blk-next",
          separator: "<br>",
        },
      ],
    },
    flowSnapshot,
  );
  assert.equal(markup.ok, false);
  assert.match(markup.error, /plain text/i);
});

test("normalizes read-only proofreading findings with real source blocks", () => {
  const finding = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "suggest_proofreading",
          category: "time",
          severity: "error",
          message: "Block 1 says morning departure at 08:30, but Block 2 says 9:10 is still morning; no conflict.",
          blockIds: ["blk-body", "blk-body"],
        },
      ],
    },
    snapshot,
  );
  assert.equal(finding.ok, true);
  assert.deepEqual(finding.plan.operations, [
    {
      op: "suggest_proofreading",
      category: "time",
      severity: "error",
      message: "Block 1 says morning departure at 08:30, but Block 2 says 9:10 is still morning; no conflict.",
      blockIds: ["blk-body"],
    },
  ]);

  const badCategory = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "suggest_proofreading",
          category: "vibe",
          severity: "warning",
          message: "Unsupported finding.",
          blockIds: ["blk-body"],
        },
      ],
    },
    snapshot,
  );
  assert.equal(badCategory.ok, false);
  assert.match(badCategory.error, /category/i);

  const missingSource = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "suggest_proofreading",
          category: "number",
          message: "Conflicting distance.",
          blockIds: [],
        },
      ],
    },
    snapshot,
  );
  assert.equal(missingSource.ok, false);
  assert.match(missingSource.error, /blockIds/i);
});

test("normalizes media captions and read-only media review findings", () => {
  const mediaSnapshot = {
    ...snapshot,
    blocks: [
      { id: "blk-body", type: "paragraph", text: "河面很亮。" },
      {
        id: "blk-gallery",
        type: "mediaGallery",
        text: "",
        galleryLayout: "carousel",
        mediaCount: 2,
        galleryItems: [
          { index: 1, attachmentId: "photo-1", alt: "河面" },
          { index: 2, attachmentId: "photo-1", alt: "河面" },
        ],
      },
    ],
  };
  const caption = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "set_gallery_item_caption",
          blockId: "blk-gallery",
          itemIndex: 1,
          caption: "风把河面吹亮",
        },
      ],
    },
    mediaSnapshot,
  );
  assert.equal(caption.ok, true);
  assert.deepEqual(caption.plan.operations, [
    {
      op: "set_gallery_item_caption",
      blockId: "blk-gallery",
      itemIndex: 1,
      caption: "风把河面吹亮",
    },
  ]);

  const badIndex = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "set_gallery_item_caption",
          blockId: "blk-gallery",
          itemIndex: 3,
          caption: "No item",
        },
      ],
    },
    mediaSnapshot,
  );
  assert.equal(badIndex.ok, false);
  assert.match(badIndex.error, /not available/i);

  const review = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "suggest_media_review",
          issue: "duplicate",
          severity: "warning",
          message: "同一张照片在画廊中出现两次，请确认是否保留一张。",
          blockIds: ["blk-gallery"],
        },
      ],
    },
    mediaSnapshot,
  );
  assert.equal(review.ok, true);
  assert.equal(review.plan.operations[0].issue, "duplicate");
});

test("normalizes review-only metadata suggestions with source blocks", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "suggest_metadata",
          kind: "tag",
          value: "骑行",
          sourceBlockIds: ["blk-body", "blk-body"],
        },
        {
          op: "suggest_metadata",
          kind: "place",
          value: "River",
          sourceBlockIds: ["blk-body"],
        },
        {
          op: "suggest_metadata",
          kind: "route",
          value: "家 → 河边 → 家",
          sourceBlockIds: ["blk-body"],
        },
      ],
    },
    snapshot,
  );
  assert.equal(result.ok, true);
  assert.deepEqual(
    result.plan.operations.map((operation) => [
      operation.kind,
      operation.value,
    ]),
    [
      ["tag", "骑行"],
      ["place", "River"],
      ["route", "家 → 河边 → 家"],
    ],
  );
  assert.deepEqual(
    result.plan.operations[0].sourceBlockIds,
    ["blk-body"],
  );

  const badKind = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "suggest_metadata",
          kind: "diagnosis",
          value: "焦虑",
          sourceBlockIds: ["blk-body"],
        },
      ],
    },
    snapshot,
  );
  assert.equal(badKind.ok, false);
  assert.match(badKind.error, /kind/i);

  const uncited = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "suggest_metadata",
          kind: "tag",
          value: "骑行",
          sourceBlockIds: [],
        },
      ],
    },
    snapshot,
  );
  assert.equal(uncited.ok, false);
  assert.match(uncited.error, /sourceBlockIds/i);
});

test("normalizes six independent version outputs without accepting original", () => {
  const variants = [
    "concise",
    "gentle",
    "moments",
    "wechat",
    "english",
    "bilingual",
  ];
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: variants.map((variant) => ({
        op: "suggest_version",
        variant,
        text: "Version body for " + variant,
      })),
    },
    snapshot,
  );
  assert.equal(result.ok, true);
  assert.deepEqual(
    result.plan.operations.map((operation) => operation.variant),
    variants,
  );
  assert.equal(
    result.plan.operations.every(
      (operation) => operation.op === "suggest_version",
    ),
    true,
  );

  const original = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "suggest_version",
          variant: "original",
          text: "Original",
        },
      ],
    },
    snapshot,
  );
  assert.equal(original.ok, false);
  assert.match(original.error, /variant/i);

  const empty = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "suggest_version",
          variant: "concise",
          text: "  ",
        },
      ],
    },
    snapshot,
  );
  assert.equal(empty.ok, false);
  assert.match(empty.error, /require text/i);
});

test("rejects invalid block and gallery enums", () => {
  const badHeading = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        { op: "set_block_type", blockId: "blk-body", type: "h9" },
      ],
    },
    snapshot,
  );
  const badGallery = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "set_gallery_layout",
          blockId: "blk-gallery",
          layout: "masonry",
        },
      ],
    },
    snapshot,
  );

  assert.equal(badHeading.ok, false);
  assert.equal(badGallery.ok, false);
});

test("accepts every gallery layout exposed by unified Polish", () => {
  for (const layout of [
    "single",
    "carousel",
    "grid",
    "duo",
    "filmstrip",
    "polaroid",
  ]) {
    const result = normalizeCommandPlan(
      {
        version: 1,
        operations: [
          {
            op: "set_gallery_layout",
            blockId: "blk-gallery",
            layout,
          },
        ],
      },
      snapshot,
    );
    assert.equal(result.ok, true, layout);
  }
});

test("rejects conflicting whole-document style operations", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        { op: "set_theme", themeId: "quiet-rose" },
        { op: "run_smart_layout" },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /more than one whole-post style/i);
});

test("accepts an available Little H page template as a whole-post operation", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      summary: "Use the long journal design",
      operations: [
        {
          op: "apply_page_template",
          templateId: "long-journal",
          colorMode: "light",
          designIntent: "restrained",
        },
      ],
    },
    {
      blocks: [{ id: "blk-1", type: "paragraph", text: "Body" }],
      availablePageTemplates: ["long-journal", "travel-story"],
    },
  );

  assert.equal(result.ok, true);
  assert.deepEqual(result.plan.operations[0], {
    op: "apply_page_template",
    templateId: "long-journal",
    colorMode: "light",
    designIntent: "restrained",
  });
});

test("accepts a whole-page plain operation", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      summary: "Remove page formatting",
      operations: [{ op: "remove_page_format" }],
    },
    {
      blocks: [{ id: "blk-1", type: "paragraph", text: "Body" }],
      availablePageTemplates: ["long-journal"],
    },
  );

  assert.equal(result.ok, true);
  assert.deepEqual(result.plan.operations[0], {
    op: "remove_page_format",
  });
});

test("rejects extra HTML and script fields", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "set_theme",
          themeId: "quiet-rose",
          html: "<script>alert(1)</script>",
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /html is not allowed/i);
});

test("rejects unsafe polish declarations", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "apply_safe_polish",
          scope: "block",
          blockId: "blk-body",
          css: "display: none",
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /not available/i);
});

test("normalizes one gallery image polish target", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "apply_gallery_item_polish",
          blockId: "blk-gallery",
          itemIndex: 3,
          css: "border-radius: 18px",
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, true);
  assert.deepEqual(result.plan.operations, [
    {
      op: "apply_gallery_item_polish",
      blockId: "blk-gallery",
      itemIndex: 3,
      css: "border-radius: 18px",
    },
  ]);
});

test("rejects a gallery image index outside the current group", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "apply_gallery_item_polish",
          blockId: "blk-gallery",
          itemIndex: 4,
          css: "border-radius: 18px",
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /gallery image/i);
});

test("normalizes semantic component insertion and replacement", () => {
  const result = normalizeCommandPlan(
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
        {
          op: "replace_with_component",
          blockId: "blk-body",
          component: "steps",
          items: ["First", "Second"],
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, true);
  assert.equal(result.plan.operations[0].component, "tip");
  assert.deepEqual(result.plan.operations[1].items, ["First", "Second"]);
});

test("normalizes reusable elements extracted from cited source blocks", () => {
  const extractionSnapshot = {
    ...snapshot,
    blocks: [
      {
        id: "blk-day",
        type: "paragraph",
        text: "08:30 出发，12:10 到达河边，花了 18 元喝咖啡。当时觉得太慢，后来才发现刚刚好。",
      },
      {
        id: "blk-note",
        type: "paragraph",
        text: "下次记得带手套。",
      },
    ],
  };
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-day",
          component: "timeline",
          items: ["08:30 出发", "12:10 到达河边"],
          sourceBlockIds: ["blk-day"],
        },
        {
          op: "insert_component",
          afterBlockId: "blk-day",
          component: "before-after",
          items: ["当时觉得太慢", "后来才发现刚刚好"],
          sourceBlockIds: ["blk-day"],
        },
        {
          op: "insert_component",
          afterBlockId: "blk-day",
          component: "budget",
          items: ["咖啡：18 元"],
          sourceBlockIds: ["blk-day"],
        },
        {
          op: "insert_component",
          afterBlockId: "blk-day",
          component: "fold",
          text: "补充\n咖啡 18 元。",
          sourceBlockIds: ["blk-day"],
        },
        {
          op: "insert_component",
          afterBlockId: "blk-note",
          component: "warning",
          text: "下次记得带手套。",
          sourceBlockIds: ["blk-note"],
        },
      ],
    },
    extractionSnapshot,
  );

  assert.equal(result.ok, true);
  assert.deepEqual(
    result.plan.operations.map((operation) => operation.component),
    ["timeline", "before-after", "budget", "fold", "warning"],
  );
  assert.equal(result.plan.operations[1].items.length, 2);
  assert.equal(result.plan.operations[3].text, "补充\n咖啡 18 元。");

  const incompletePair = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-day",
          component: "before-after",
          items: ["只有一个片段"],
          sourceBlockIds: ["blk-day"],
        },
      ],
    },
    extractionSnapshot,
  );
  assert.equal(incompletePair.ok, false);
  assert.match(incompletePair.error, /between 2 and 2/i);

  const flatFold = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-day",
          component: "fold",
          text: "没有正文的标题",
          sourceBlockIds: ["blk-day"],
        },
      ],
    },
    extractionSnapshot,
  );
  assert.equal(flatFold.ok, false);
  assert.match(flatFold.error, /summary line/i);
});

test("normalizes grounded summary, contents and inserted subheadings", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-title",
          component: "summary",
          text: "A short summary grounded in the post.",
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
    snapshot,
  );

  assert.equal(result.ok, true);
  assert.equal(result.plan.operations[0].component, "summary");
  assert.equal(result.plan.operations[1].component, "contents");
  assert.deepEqual(result.plan.operations[1].items, ["Morning", "Afternoon"]);
  assert.equal(result.plan.operations[2].op, "insert_heading");
  assert.equal(result.plan.operations[2].level, 2);
});

test("accepts type as a compatibility alias for an operation name", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [
        {
          type: "insert_heading",
          afterBlockId: "blk-title",
          text: "Morning",
          level: 2,
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, true);
  assert.equal(result.plan.operations[0].op, "insert_heading");
  assert.equal(result.plan.operations[0].text, "Morning");
});

test("rejects invalid subheading levels and empty contents", () => {
  const badLevel = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "insert_heading",
          afterBlockId: "blk-title",
          text: "Morning",
          level: 5,
        },
      ],
    },
    snapshot,
  );
  const badContents = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-title",
          component: "contents",
          items: [],
        },
      ],
    },
    snapshot,
  );
  assert.equal(badLevel.ok, false);
  assert.match(badLevel.error, /level must be 2 or 3/);
  assert.equal(badContents.ok, false);
  assert.match(badContents.error, /Contents require/);
});

test("rejects inserting a photo pair without existing media", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-body",
          component: "photo-pair",
        },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /existing two-image group/i);
});

test("accepts safe ornamental and media-slot inserts", () => {
  const result = normalizeCommandPlan(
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
    snapshot,
  );

  assert.equal(result.ok, true);
  assert.deepEqual(
    result.plan.operations.map((operation) => operation.component),
    ["ornament", "media-slot"],
  );
});

test("accepts curated SVG ornament variants and rejects unknown ones", () => {
  const accepted = normalizeCommandPlan(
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
    snapshot,
  );
  assert.equal(accepted.ok, true);
  assert.equal(accepted.plan.operations[0].variant, "petals");

  const rejected = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-body",
          component: "ornament",
          variant: "unknown-ornament",
        },
      ],
    },
    snapshot,
  );
  assert.equal(rejected.ok, false);
  assert.match(rejected.error, /not an available ornament variant/);
});

test("normalizes review-only title, summary and draft suggestions", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [
        { op: "suggest_title", text: "A Better Title" },
        { op: "suggest_summary", text: "A concise summary." },
        { op: "suggest_draft", text: "A calm opening paragraph." },
      ],
    },
    snapshot,
  );

  assert.equal(result.ok, true);
  assert.deepEqual(
    result.plan.operations.map((operation) => operation.op),
    ["suggest_title", "suggest_summary", "suggest_draft"],
  );
});

test("normalizes five grounded summary variants with cited blocks", () => {
  const summarySnapshot = {
    ...snapshot,
    blocks: [
      {
        id: "blk-time",
        type: "paragraph",
        text: "Today at 08:30 we rode 16 km along the river.",
      },
      {
        id: "blk-feeling",
        type: "paragraph",
        text: "Wind stayed with me all the way home.",
      },
    ],
  };
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [
        {
          op: "suggest_summary",
          variant: "one_line",
          text: "At 08:30 we rode 16 km and brought the wind home.",
          sourceBlockIds: ["blk-time", "blk-feeling"],
        },
        {
          op: "suggest_summary",
          variant: "three_line",
          text: "08:30\nRode 16 km along the river\nCarried the wind home",
          sourceBlockIds: ["blk-time", "blk-feeling"],
        },
        {
          op: "suggest_summary",
          variant: "key_points",
          items: [
            "Started at 08:30.",
            "Rode 16 km along the river.",
            "The wind stayed through the ride home.",
          ],
          sourceBlockIds: ["blk-time", "blk-feeling"],
        },
        {
          op: "suggest_summary",
          variant: "share_copy",
          text: "A 16 km ride and a wind that stayed all the way home.",
          sourceBlockIds: ["blk-time", "blk-feeling"],
        },
        {
          op: "suggest_summary",
          variant: "original_sentence",
          text: "Wind stayed with me all the way home.",
          sourceBlockIds: ["blk-feeling"],
        },
      ],
    },
    summarySnapshot,
  );

  assert.equal(result.ok, true);
  assert.deepEqual(
    result.plan.operations.map((operation) => operation.variant),
    [
      "one_line",
      "three_line",
      "key_points",
      "share_copy",
      "original_sentence",
    ],
  );
  assert.deepEqual(
    result.plan.operations[2].items,
    [
      "Started at 08:30.",
      "Rode 16 km along the river.",
      "The wind stayed through the ride home.",
    ],
  );
  assert.deepEqual(
    result.plan.operations[4].sourceBlockIds,
    ["blk-feeling"],
  );
});

test("rejects ungrounded or malformed typed summary candidates", () => {
  const summarySnapshot = {
    ...snapshot,
    blocks: [
      {
        id: "blk-time",
        type: "paragraph",
        text: "Today at 08:30 we rode 16 km.",
      },
    ],
  };
  assert.equal(
    normalizeCommandPlan(
      {
        version: 1,
        operations: [
          {
            op: "suggest_summary",
            variant: "one_line",
            text: "A short ride.",
          },
        ],
      },
      summarySnapshot,
    ).ok,
    false,
  );
  assert.match(
    normalizeCommandPlan(
      {
        version: 1,
        operations: [
          {
            op: "suggest_summary",
            variant: "original_sentence",
            text: "A sentence that is not in the post.",
            sourceBlockIds: ["blk-time"],
          },
        ],
      },
      summarySnapshot,
    ).error,
    /verbatim/i,
  );
  assert.match(
    normalizeCommandPlan(
      {
        version: 1,
        operations: [
          {
            op: "suggest_summary",
            variant: "key_points",
            items: ["Only one point."],
            sourceBlockIds: ["blk-time"],
          },
        ],
      },
      summarySnapshot,
    ).error,
    /3 and 5/i,
  );
  assert.match(
    normalizeCommandPlan(
      {
        version: 1,
        operations: [
          {
            op: "suggest_summary",
            variant: "share_copy",
            text: "A ride at 19:45.",
            sourceBlockIds: ["blk-time"],
          },
        ],
      },
      summarySnapshot,
    ).error,
    /unsupported facts/i,
  );
});

test("allows one explicit no_change result and rejects mixing it with edits", () => {
  const alone = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "no_change",
          reason: "Plain already fits this short post.",
        },
      ],
    },
    snapshot,
  );
  assert.equal(alone.ok, true);
  assert.equal(alone.plan.operations[0].op, "no_change");
  assert.match(alone.plan.operations[0].reason, /Plain already fits/);

  const mixed = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        { op: "no_change", reason: "Nothing to do." },
        { op: "insert_heading", afterBlockId: "blk-body", text: "Extra" },
      ],
    },
    snapshot,
  );
  assert.equal(mixed.ok, false);
  assert.match(mixed.error, /cannot be combined/);
});

test("normalizes a lossless paragraph split with grounded headings", () => {
  const splitSnapshot = {
    ...snapshot,
    blocks: [
      {
        id: "blk-long",
        type: "paragraph",
        text: "We left at eight. The wind grew strong by the river. We rode home slowly.",
      },
    ],
  };
  const result = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "split_paragraph",
          blockId: "blk-long",
          segments: [
            { text: "We left at eight." },
            {
              heading: "The river",
              headingLevel: 2,
              text: "The wind grew strong by the river.",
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
    splitSnapshot,
  );

  assert.equal(result.ok, true);
  assert.equal(result.plan.operations[0].segments.length, 3);
  assert.equal(result.plan.operations[0].segments[1].heading, "The river");
  assert.equal(result.plan.operations[0].segments[2].headingLevel, 3);
});

test("rejects a paragraph split that rewrites or loses source words", () => {
  const splitSnapshot = {
    ...snapshot,
    blocks: [
      {
        id: "blk-long",
        type: "paragraph",
        text: "We left at eight and rode home.",
      },
    ],
  };
  const changed = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "split_paragraph",
          blockId: "blk-long",
          segments: [
            { text: "We left at nine." },
            { text: "We rode home." },
          ],
        },
      ],
    },
    splitSnapshot,
  );
  assert.equal(changed.ok, false);
  assert.match(changed.error, /without adding or removing words/i);

  const lost = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "split_paragraph",
          blockId: "blk-long",
          segments: [
            { text: "We left at eight." },
            { text: "We went home." },
          ],
        },
      ],
    },
    splitSnapshot,
  );
  assert.equal(lost.ok, false);
});

test("grounds semantic evidence modules in cited source blocks", () => {
  const evidenceSnapshot = {
    ...snapshot,
    blocks: [
      {
        id: "blk-body",
        type: "paragraph",
        text: "At 08:30 the road was icy near the river bridge.",
      },
    ],
  };
  const valid = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-body",
          component: "tip",
          text: "Watch for ice near the river bridge at 08:30.",
          sourceBlockIds: ["blk-body"],
        },
      ],
    },
    evidenceSnapshot,
  );
  assert.equal(valid.ok, true);
  assert.deepEqual(
    valid.plan.operations[0].sourceBlockIds,
    ["blk-body"],
  );

  const invented = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-body",
          component: "tip",
          text: "Watch for ice at 09:45.",
          sourceBlockIds: ["blk-body"],
        },
      ],
    },
    evidenceSnapshot,
  );
  assert.equal(invented.ok, false);
  assert.match(invented.error, /unsupported facts/i);

  const missing = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "insert_component",
          afterBlockId: "blk-body",
          component: "tip",
          text: "Grounded tip.",
          sourceBlockIds: ["blk-missing"],
        },
      ],
    },
    evidenceSnapshot,
  );
  assert.equal(missing.ok, false);
});

test("normalizes title and draft insertion only as explicit operations", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "document",
      operations: [
        { op: "insert_title", text: "A New Title" },
        { op: "insert_draft", text: "First paragraph.\n\nSecond paragraph." },
      ],
    },
    {
      ...snapshot,
      blocks: [],
    },
  );

  assert.equal(result.ok, true);
  assert.equal(result.plan.operations[0].text, "A New Title");
  assert.equal(
    result.plan.operations[1].text,
    "First paragraph.\n\nSecond paragraph.",
  );
});

test("blocks a rewrite that silently changes dates or numbers", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          text: "Changed facts.",
        },
      ],
    },
    {
      ...snapshot,
      blocks: [
        {
          id: "blk-body",
          type: "paragraph",
          text: "Met 2 friends on 2026-11-30 at 10:30.",
          galleryLayout: "",
          mediaCount: 0,
        },
      ],
    },
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /2026-11-30/);
  assert.match(result.error, /10:30/);
});

test("normalizes an exact unique find patch for one block", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "坐了很久",
          text: "吹了会儿风",
        },
      ],
    },
    {
      ...snapshot,
      blocks: [
        {
          id: "blk-body",
          type: "paragraph",
          text: "下午在青岚湖边坐了很久。",
          galleryLayout: "",
          mediaCount: 0,
        },
      ],
    },
  );

  assert.equal(result.ok, true);
  assert.equal(result.plan.operations[0].find, "坐了很久");
  assert.equal(result.plan.operations[0].from, 7);
  assert.equal(result.plan.operations[0].to, 11);
  assert.equal(result.plan.operations[0].text, "吹了会儿风");
});

test("rejects ambiguous missing or conflicting exact text patches", () => {
  const blocks = [
    {
      id: "blk-body",
      type: "paragraph",
      text: "风很轻，风很轻。",
      galleryLayout: "",
      mediaCount: 0,
    },
  ];
  const ambiguous = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "风很轻",
          text: "晚风轻",
        },
      ],
    },
    { ...snapshot, blocks },
  );
  const missing = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "大海",
          text: "远方",
        },
      ],
    },
    { ...snapshot, blocks },
  );
  const conflicting = normalizeCommandPlan(
    {
      version: 1,
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          find: "风很轻",
          from: 0,
          to: 3,
          text: "晚风轻",
        },
      ],
    },
    { ...snapshot, blocks },
  );

  assert.equal(ambiguous.ok, false);
  assert.match(ambiguous.error, /more than once/i);
  assert.equal(missing.ok, false);
  assert.match(missing.error, /not found/i);
  assert.equal(conflicting.ok, false);
  assert.match(conflicting.error, /not both/i);
});

test("allows a declared fact-changing rewrite", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          text: "The appointment moved to tomorrow.",
          allowFactChanges: true,
        },
      ],
    },
    {
      ...snapshot,
      blocks: [
        {
          id: "blk-body",
          type: "paragraph",
          text: "The appointment is on 2026-11-30.",
          galleryLayout: "",
          mediaCount: 0,
        },
      ],
    },
  );

  assert.equal(result.ok, true);
});

test("rejects more than twenty-four operations", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      operations: Array.from({ length: 25 }, () => ({
        op: "run_smart_layout",
      })),
    },
    snapshot,
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /at most 24/i);
});

test("builds a local plan for a three-row two-column table", () => {
  const plan = localEditorCommandPlan(
    "在光标后边加入一个三行两列的列表",
    snapshot,
  );

  assert.equal(plan.ok, true);
  assert.deepEqual(plan.plan.operations, [
    {
      op: "insert_table",
      afterBlockId: "blk-body",
      rows: 3,
      columns: 2,
    },
  ]);
});

test("accepts column-first local table dimensions", () => {
  const plan = localEditorCommandPlan(
    "在光标后加一个三列两行的表",
    snapshot,
  );

  assert.equal(plan.ok, true);
  assert.deepEqual(plan.plan.operations, [
    {
      op: "insert_table",
      afterBlockId: "blk-body",
      rows: 2,
      columns: 3,
    },
  ]);
});

test("blocks a rewrite that invents a new date or number", () => {
  const result = normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      operations: [
        {
          op: "replace_text",
          blockId: "blk-body",
          text: "2026年12月16日，我们在河边坐了一会儿。",
        },
      ],
    },
    {
      ...snapshot,
      blocks: [
        {
          id: "blk-body",
          type: "paragraph",
          text: "我们在河边坐了一会儿。",
          galleryLayout: "",
          mediaCount: 0,
        },
      ],
    },
  );

  assert.equal(result.ok, false);
  assert.match(result.error, /2026年12月16日/);
  assert.match(result.error, /added/i);
});
