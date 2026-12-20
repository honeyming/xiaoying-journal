import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL(
    "../../src/main/assets/journal-design-intelligence.js",
    import.meta.url,
  ),
  "utf8",
);
const wechatSafeSource = await readFile(
  new URL(
    "../../src/main/assets/journal-wechat-safe.js",
    import.meta.url,
  ),
  "utf8",
);

function loadIntelligence(overrides = {}) {
  const context = {
    console,
    Date,
    JSON,
    Math,
    localStorage: {
      values: new Map(),
      getItem(key) {
        return this.values.get(key) || null;
      },
      setItem(key, value) {
        this.values.set(key, value);
      },
    },
    ...overrides,
  };
  context.globalThis = context;
  runInNewContext(wechatSafeSource, context);
  runInNewContext(source, context);
  return {
    intelligence: context.XiaoyingDesignIntelligence,
    storage: context.localStorage,
  };
}

test("registers one DesignProfile for every page template", () => {
  const { intelligence } = loadIntelligence();
  assert.deepEqual(
    Object.keys(intelligence.profiles).sort(),
    [
      "daily-leaf",
      "fused-journal",
      "long-journal",
      "roadbook",
      "sakura-daybook",
      "sakura-fusion-v2",
      "travel-story",
    ],
  );
  assert.equal(intelligence.guides().length, 7);
  assert.equal(
    intelligence.guide("fused-journal").family,
    "Sakura Fusion",
  );
  assert.equal(
    intelligence.guide("sakura-fusion-v2").density,
    "compact",
  );
});

test("ranks a mixed long post toward Sakura Fusion", () => {
  const { intelligence } = loadIntelligence();
  const html = [
    "<h1>青岚湖半日游</h1>",
    "<p>" + "深冬骑行，沿途看到白雪和绿皮火车。".repeat(16) + "</p>",
    "<h2>出发</h2><p>从柳岸小区出发，骑往青岚湖。</p>",
    "<h2>回程</h2><p>回程时天色渐暖。</p>",
    '<blockquote><p>风从耳边过去，冬天像被骑到了身后。</p></blockquote>',
    '<img data-attachment-id="a1">',
    '<img data-attachment-id="a2">',
  ].join("");

  const ranked = intelligence.recommendations(
    Object.keys(intelligence.profiles),
    html,
  );

  assert.equal(ranked[0].templateId, "fused-journal");
  assert.ok(ranked[0].score >= 70);
  assert.ok(ranked[0].reasons.includes("long mixed prose"));
});

test("ranks editable snapshot block arrays with real content metrics", () => {
  const { intelligence } = loadIntelligence();
  const blocks = [
    { type: "heading", headingLevel: 1, text: "潮白河半日游" },
    {
      type: "paragraph",
      text: "深冬骑行，沿途看到白雪和绿皮火车。".repeat(16),
    },
    { type: "heading", headingLevel: 2, text: "出发" },
    { type: "paragraph", text: "从渠阳新苑出发，骑往潮白河。" },
    { type: "heading", headingLevel: 2, text: "回程" },
    { type: "paragraph", text: "回程时天色渐暖。" },
    { type: "blockquote", text: "风从耳边过去，冬天像被骑到了身后。" },
    { type: "mediaGallery", mediaCount: 2 },
  ];

  const ranked = intelligence.recommendations(
    Object.keys(intelligence.profiles),
    blocks,
  );

  assert.equal(ranked[0].templateId, "fused-journal");
  assert.ok(ranked[0].score >= 70);
  assert.equal(intelligence.analyzeBlocks(blocks).headings, 3);
});

test("scales finish guidance from minimal to full without forcing structure", () => {
  const { intelligence } = loadIntelligence();
  const minimal = intelligence.finishGuidance([
    { type: "heading", headingLevel: 1, text: "清晨" },
    { type: "paragraph", text: "今天早起。" },
  ]);
  assert.equal(minimal.structureLevel, "minimal");
  assert.equal(minimal.allowSummary, false);
  assert.equal(minimal.allowContents, false);
  assert.equal(minimal.outlineMode, "none");

  const gentle = intelligence.finishGuidance([
    {
      type: "paragraph",
      text: "第一段完整叙述清晨从小区出发时看到的街景和天气变化。".repeat(2),
    },
    {
      type: "paragraph",
      text: "第二段写沿河骑行时看到的芦苇、白鹭和慢慢流动的河水。".repeat(2),
    },
    {
      type: "paragraph",
      text: "第三段写回程绕进小巷买早餐以及这一趟留下的感受。".repeat(2),
    },
  ]);
  assert.equal(gentle.structureLevel, "gentle");
  assert.equal(gentle.allowSummary, true);
  assert.equal(gentle.allowContents, false);

  const full = intelligence.finishGuidance(
    Array.from({ length: 7 }, (_, index) => ({
      id: "p" + index,
      type: "paragraph",
      text: "第" + (index + 1) + "段沿着时间顺序记录一段完整而具体的经历。",
    })),
  );
  assert.equal(full.structureLevel, "full");
  assert.equal(full.allowSummary, true);
  assert.equal(full.allowContents, true);
  assert.equal(full.allowNewHeadings, true);
  assert.equal(full.outlineMode, "contents-and-headings");

  const existing = intelligence.finishGuidance([
    { type: "paragraph", role: "summary", text: "一段已经存在的摘要卡。" },
    { type: "list", role: "contents", items: ["一", "二"] },
    { type: "heading", headingLevel: 2, text: "一" },
    { type: "heading", headingLevel: 2, text: "二" },
    ...Array.from({ length: 6 }, (_, index) => ({
      type: "paragraph",
      text: "第" + (index + 1) + "段正文内容继续保持原样而不重复添加结构。",
    })),
  ]);
  assert.equal(existing.hasSummary, true);
  assert.equal(existing.hasContents, true);
  assert.equal(existing.allowSummary, false);
  assert.equal(existing.allowContents, false);
  assert.equal(existing.outlineMode, "preserve-existing");
});

test("weights selected and rejected templates", () => {
  const { intelligence } = loadIntelligence();
  intelligence.remember("travel-story", "rejected");
  intelligence.remember("travel-story", "rejected");
  intelligence.remember("daily-leaf", "selected");
  const ranked = intelligence.recommendations(
    ["travel-story", "daily-leaf"],
    "<p>今天去骑车，路线从家到河边。</p>",
  );

  assert.equal(ranked[0].templateId, "daily-leaf");
});

test("records design intent and reports missing media", () => {
  const { intelligence } = loadIntelligence();
  const before =
    '<p>正文</p><img data-attachment-id="photo-1">';
  const after =
    '<div class="xy-littleh-page"><div class="wrap">' +
    "<p>正文</p></div></div>";
  const intent = intelligence.applyIntent(
    after,
    "fused-journal",
    "compact",
  );

  assert.match(intent, /data-design-intent="compact"/);
  const review = intelligence.review(
    before,
    intent,
    "fused-journal",
    "compact",
  );
  assert.equal(review.ok, false);
  assert.deepEqual(
    Array.from(review.missingMedia),
    ["photo-1"],
  );
});

test("routes close scores through the optional model gate", () => {
  const { intelligence } = loadIntelligence();
  const gate = intelligence.gate([
    { templateId: "fused-journal", score: 80 },
    { templateId: "long-journal", score: 76 },
  ]);

  assert.equal(gate.requiresModelChoice, true);
  assert.equal(gate.reason, "top profiles are close");
});

test("runs a structured Design Jury without exposing a long debate", () => {
  const { intelligence } = loadIntelligence({
    XiaoyingNoteCanvas: {
      adaptPageTemplate(source, templateId) {
        return (
          '<div class="xy-littleh-page" data-template="' +
          templateId +
          '">' +
          source +
          "</div>"
        );
      },
    },
  });
  const source = [
    "<h1>山路</h1><p>从家出发，经过河边和旧桥，回程时天色已经暗了。</p>",
    "<h2>路上</h2><p>路很安静，照片留在同一个位置。</p>",
    '<img data-attachment-id="photo-1">',
  ].join("");

  const result = intelligence.jury(
    source,
    Object.keys(intelligence.profiles),
    "fused-journal",
  );

  assert.ok(result.winner);
  assert.ok(result.roles.layoutDirector.choice);
  assert.ok(result.roles.visualCritic.score > 0);
  assert.equal(result.roles.integrityGuard.ok, true);
  assert.ok(result.alternatives.length >= 2);
});

test("exposes the WXLayout WeChat guide through Design Intelligence", () => {
  const { intelligence } = loadIntelligence();
  const guide = intelligence.wechatGuide(
    "<h1>山路</h1><p>" +
      "沿途的树影落在路面上，风从耳边慢慢过去。".repeat(8) +
      "</p>",
    "fused-journal",
  );

  assert.equal(guide.theme.colors.surface, "#FAFAFA");
  assert.equal(guide.theme.colors.soft, "#F4ECD7");
  assert.equal(guide.theme.highlight.id, "H1");
  assert.deepEqual(
    Array.from(guide.templates.map((item) => item.id)),
    ["T00", "T01", "T08"],
  );
  assert.ok(guide.rules.some((rule) => rule.includes("two dark cards")));
});
