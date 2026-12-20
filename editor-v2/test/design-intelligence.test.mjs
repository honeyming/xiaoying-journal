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
      "coffee-notes",
      "daily-leaf",
      "fused-journal",
      "long-journal",
      "moto-tour",
      "roadbook",
      "sakura-daybook",
      "sakura-fusion-v2",
      "travel-story",
    ],
  );
  assert.equal(intelligence.guides().length, 9);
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

test("ranks real motorcycle and coffee posts into their native scenes", () => {
  const { intelligence } = loadIntelligence();
  const ids = Object.keys(intelligence.profiles);
  const moto = intelligence.recommendations(
    ids,
    [
      { type: "heading", headingLevel: 1, text: "翻过垭口" },
      {
        type: "paragraph",
        text: "清晨骑摩托从县城出发，油箱加满沿 G318 爬坡，08:30 在山口停靠，里程 126 公里。",
      },
      { type: "mediaGallery", mediaCount: 3 },
    ],
  );
  const coffee = intelligence.recommendations(
    ids,
    [
      { type: "heading", headingLevel: 1, text: "手冲耶加" },
      {
        type: "paragraph",
        text: "下午在咖啡店点了一杯手冲耶加雪菲，92℃、粉水比 1:16，柑橘和茉莉的香气很清楚。",
      },
      { type: "mediaGallery", mediaCount: 1 },
    ],
  );

  assert.equal(moto[0].templateId, "moto-tour");
  assert.ok(moto[0].reasons.includes("motorcycle ride record"));
  assert.equal(coffee[0].templateId, "coffee-notes");
  assert.ok(coffee[0].reasons.includes("coffee tasting evidence"));
});

test("exposes one shared TemplateSkill contract for every page template", () => {
  const { intelligence } = loadIntelligence();
  const skills = intelligence.skills();
  assert.equal(skills.length, 9);
  for (const skill of skills) {
    assert.equal(skill.version, 1);
    assert.ok(skill.when.use);
    assert.ok(skill.when.avoid);
    assert.ok(skill.grammar.order.length >= 8);
    assert.ok(Array.isArray(skill.grammar.mixableModules));
    assert.ok(skill.elements.length >= 5);
    assert.ok(skill.mobile.maxWidth);
    assert.equal(skill.css.typography.fontSize.includes("--reading-base-font-size"), true);
    assert.ok(skill.intents.includes("restrained"));
    assert.ok(skill.intents.includes("compact"));
    assert.ok(skill.intents.includes("photo-first"));
    assert.ok(skill.intents.includes("text-first"));
    assert.ok(skill.polish.keep.length >= 3);
    assert.ok(skill.nativeDecor.length >= 1);
  }
  assert.equal(intelligence.skill("fused-journal").grammar.freeMix, true);
  assert.equal(intelligence.skill("roadbook").grammar.freeMix, false);
  assert.ok(
    intelligence.skill("roadbook").grammar.mixableModules.includes("route"),
  );
  assert.ok(
    intelligence.skill("moto-tour").grammar.mixableModules.includes("timeline"),
  );
  assert.ok(
    intelligence.skill("coffee-notes").grammar.mixableModules.includes("quote"),
  );
  assert.ok(
    intelligence.skill("coffee-notes").nativeDecor.includes("cn-pour"),
  );
  assert.ok(
    intelligence.skill("moto-tour").nativeDecor.includes("mt-route"),
  );
  assert.ok(
    intelligence.skill("roadbook").rules.some((rule) =>
      rule.includes("three-blossom divider"),
    ),
  );
});

test("evaluates real rendered layout signals before apply", () => {
  const { intelligence } = loadIntelligence();
  const good = intelligence.evaluateRenderedMetrics({
    overflow: 0,
    missingMediaCount: 0,
    bodyFontPx: 20,
    lineHeightRatio: 1.68,
    titleFontPx: 25,
    paragraphGapPx: 10,
    mediaStretched: [],
    stripRows: [],
    overlapPairs: [],
    bottomGapPx: 18,
    ornamentCount: 1,
    ornamentRatio: 0.03,
  });
  assert.equal(good.ok, true);
  assert.equal(good.checks.length, 11);

  const bad = intelligence.evaluateRenderedMetrics({
    overflow: 18,
    missingMediaCount: 1,
    bodyFontPx: 12,
    lineHeightRatio: 1.2,
    titleFontPx: 11,
    paragraphGapPx: 1,
    mediaStretched: [{ id: "photo-1", distortion: 0.4 }],
    stripRows: [{ kind: "wrapped-strip", count: 9, rows: 3 }],
    overlapPairs: [{ previous: "quote", current: "photos" }],
    bottomGapPx: 90,
    ornamentCount: 4,
    ornamentRatio: 0.38,
  });
  assert.equal(bad.ok, false);
  const failed = bad.checks
    .filter((check) => !check.ok)
    .map((check) => check.id);
  for (const id of [
    "no_horizontal_overflow",
    "media_complete",
    "media_aspect",
    "media_single_row",
    "title_hierarchy",
    "body_font_size",
    "line_height",
    "paragraph_rhythm",
    "component_overlap",
    "bottom_whitespace",
    "ornament_restrained",
  ]) {
    assert.ok(failed.includes(id), id);
  }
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

test("learns module, media-layout and intent preferences with undo and reset", () => {
  const { intelligence } = loadIntelligence();
  intelligence.forgetDesignPreferences();
  intelligence.rememberOperations(
    [
      { op: "insert_component", component: "timeline" },
      { op: "insert_component", component: "timeline" },
      { op: "set_gallery_layout", layout: "filmstrip" },
    ],
    "accepted",
  );
  intelligence.rememberIntent("compact");
  intelligence.rememberModule("quote", "removed", "roadbook");
  intelligence.rememberAdjustment(
    "roadbook",
    '<div data-roadbook-block="gear"></div><div data-roadbook-block="gear"></div>',
    '<div data-roadbook-block="gear"></div>',
  );

  let state = intelligence.preferences();
  assert.ok(intelligence.modulePreferenceBias("timeline", state) > 0);
  assert.ok(intelligence.mediaLayoutPreferenceBias("filmstrip", state) > 0);
  assert.ok(intelligence.intentPreferenceScore("compact", state) > 0);
  assert.equal(intelligence.preferredIntent(state), "compact");
  assert.deepEqual(
    Array.from(intelligence.preferredMediaLayouts(state)),
    ["filmstrip"],
  );
  assert.ok(intelligence.modulePreferenceBias("quote", state) < 0);

  const beforeUndo = state.events.length;
  intelligence.undoLastPreference();
  state = intelligence.preferences();
  assert.equal(state.events.length, beforeUndo - 1);

  const withItems = intelligence.rememberModule("route", "accepted", "roadbook");
  assert.ok(withItems.modules.route.accepted > 0);
  intelligence.undoLastPreference();
  assert.equal(
    Number(intelligence.preferences().modules.route.accepted || 0),
    0,
  );

  const cleared = intelligence.forgetDesignPreferences();
  assert.equal(Object.keys(cleared.modules).length, 0);
  assert.equal(Object.keys(cleared.mediaLayouts).length, 0);
  assert.equal(cleared.events.length, 0);
});

test("decays old design preferences instead of treating one choice as permanent", () => {
  const { intelligence, storage } = loadIntelligence();
  const now = Date.now();
  const day = 24 * 60 * 60 * 1000;
  storage.values.set(
    "xiaoying-design-preferences-v1",
    JSON.stringify({
      version: 1,
      templates: {},
      modules: {
        timeline: { accepted: 4, rejected: 0, kept: 0, removed: 0, lastAt: now },
        route: { accepted: 4, rejected: 0, kept: 0, removed: 0, lastAt: now - 180 * day },
      },
      mediaLayouts: {},
      intents: {},
      events: [],
    }),
  );
  const state = intelligence.preferences();
  const fresh = intelligence.modulePreferenceBias("timeline", state);
  const old = intelligence.modulePreferenceBias("route", state);
  assert.ok(fresh > old);
  assert.ok(old < fresh * 0.2);
});

test("learns manual gallery layout switches and template module removals", () => {
  const { intelligence } = loadIntelligence();
  intelligence.forgetDesignPreferences();
  intelligence.rememberAdjustment(
    "fused-journal",
    '<figure data-media-layout="polaroid"></figure>' +
      '<section data-fusion-block="quote"></section>' +
      '<section data-fusion-block="timeline"></section>',
    '<figure data-media-layout="grid"></figure>' +
      '<section data-fusion-block="timeline"></section>',
  );
  const state = intelligence.preferences();
  assert.ok(intelligence.mediaLayoutPreferenceBias("grid", state) > 0);
  assert.ok(intelligence.mediaLayoutPreferenceBias("polaroid", state) < 0);
  assert.ok(intelligence.modulePreferenceBias("quote", state) < 0);
  assert.equal(state.modules.timeline.kept, 1);
  const batchSize = state.events.length;
  assert.ok(batchSize >= 4);
  intelligence.undoLastPreference();
  const undone = intelligence.preferences();
  assert.equal(undone.events.length, 0);
  assert.equal(Number(undone.modules.quote?.removed || 0), 0);
  assert.equal(Number(undone.modules.timeline?.kept || 0), 0);
  assert.equal(Number(undone.mediaLayouts.grid?.accepted || 0), 0);
  assert.equal(Number(undone.mediaLayouts.polaroid?.rejected || 0), 0);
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

test("extracts an editorial brief with grounded quotes, time, route and gear evidence", () => {
  const { intelligence } = loadIntelligence();
  const brief = intelligence.editorialBrief([
    {
      id: "lead",
      type: "paragraph",
      role: "lead",
      text: "从渠阳新苑出发，沿宝平公路一路向北，到田家峪检查口折返，再穿北外环回城。",
    },
    {
      id: "body-1",
      type: "paragraph",
      role: "body",
      text: "12:30 左右，开始穿戴准备。今天特意穿上脚趾套和两双袜子，又增加了护甲，带上摩旅神雨裤备用。",
    },
    {
      id: "body-2",
      type: "paragraph",
      role: "body",
      text: "接近 13 点出发，沿宝平公路过焦山寺、牛道口，穿老高寨，到许家台环岛左转，到达田家峪检查口折返。",
    },
    {
      id: "body-3",
      type: "paragraph",
      role: "body",
      text: "后视镜里是余晖和雪野，高架上火车像百节虫一样蠕动爬过。",
    },
    {
      id: "body-4",
      type: "paragraph",
      role: "body",
      text: "一路无语，手指脚趾开始抗议，即使穿了两双袜子，仍有刺骨寒意。",
    },
    {
      id: "body-5",
      type: "paragraph",
      role: "body",
      text: "返程时天色慢慢暗下来，北外环的车灯一盏接一盏亮起，风从袖口钻进来，手指握把更紧了些。".repeat(4),
    },
    {
      id: "body-6",
      type: "paragraph",
      role: "body",
      text: "回到地下车库换回自己的车，回头看一眼安静停着的 368E，今天这一趟就算圆满收尾。".repeat(4),
    },
  ]);

  assert.equal(brief.contentType, "journey");
  assert.equal(brief.signals.time, true);
  assert.equal(brief.signals.route, true);
  assert.equal(brief.signals.gear, true);
  assert.ok(brief.candidateTimeline.length >= 2);
  assert.ok(
    brief.candidateTimeline.some((item) => item.time.includes("12:30")),
  );
  assert.ok(brief.candidateRouteClauses.length >= 2);
  assert.ok(brief.candidateQuotes.some((item) => item.text.includes("余晖")));
  assert.ok(brief.candidateChecklist.some((item) => item.includes("脚趾套")));
  const suggested = brief.suggestedModules.map((item) => item.component);
  for (const component of ["timeline", "route", "quote", "checklist"]) {
    assert.ok(suggested.includes(component), component);
  }
  assert.ok(brief.requiredModules.includes("timeline"));
  assert.ok(brief.requiredModules.includes("route"));
  assert.ok(brief.requiredModules.includes("quote"));
  assert.ok(
    brief.avoid.some((rule) => rule.includes("second summary")),
  );
});

test("marks existing semantic modules so Ying preserves them instead of duplicating", () => {
  const { intelligence } = loadIntelligence();
  const brief = intelligence.editorialBrief([
    {
      id: "lead",
      type: "paragraph",
      role: "lead",
      text: "出发前先整理装备，再沿宝平公路一路向北骑行，到田家峪检查口折返。",
    },
    {
      id: "t1",
      type: "bulletList",
      component: "timeline",
      text: "12:30 准备出发",
    },
    {
      id: "r1",
      type: "bulletList",
      component: "route",
      text: "宝平公路",
    },
    {
      id: "q1",
      type: "blockquote",
      role: "quote",
      text: "后视镜里是余晖和雪野。",
    },
  ]);
  assert.ok(brief.existingModules.includes("timeline"));
  assert.ok(brief.existingModules.includes("route"));
  assert.ok(brief.existingModules.includes("quote"));
  assert.ok(!brief.requiredModules.includes("timeline"));
  assert.ok(!brief.requiredModules.includes("route"));
  assert.ok(!brief.requiredModules.includes("quote"));
  assert.ok(
    brief.avoid.some((rule) => rule.includes("existing timeline, route, quote")),
  );
});
