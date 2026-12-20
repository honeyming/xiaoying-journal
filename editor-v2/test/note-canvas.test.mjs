import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL("../../src/main/assets/journal-note-canvas.js", import.meta.url),
  "utf8",
);
const pageSource = await readFile(
  new URL(
    "../../src/main/assets/journal-littleh-page-templates.js",
    import.meta.url,
  ),
  "utf8",
);
const appPageSource = await readFile(
  new URL(
    "../../src/main/assets/journal-app-page-templates.js",
    import.meta.url,
  ),
  "utf8",
);
const daybookSource = await readFile(
  new URL(
    "../../src/main/assets/journal-sakura-daybook-data.js",
    import.meta.url,
  ),
  "utf8",
);
const motoSource = await readFile(
  new URL(
    "../../src/main/assets/journal-moto-tour.js",
    import.meta.url,
  ),
  "utf8",
);
const coffeeSource = await readFile(
  new URL(
    "../../src/main/assets/journal-coffee-notes.js",
    import.meta.url,
  ),
  "utf8",
);
const fusedSource = await readFile(
  new URL(
    "../../src/main/assets/journal-fused-template.js",
    import.meta.url,
  ),
  "utf8",
);
const fusionV2DataSource = await readFile(
  new URL(
    "../../src/main/assets/journal-sakura-fusion-v2-data.js",
    import.meta.url,
  ),
  "utf8",
);
const fusionV2Source = await readFile(
  new URL(
    "../../src/main/assets/journal-sakura-fusion-v2.js",
    import.meta.url,
  ),
  "utf8",
);
const browser = {};
runInNewContext(pageSource, { window: browser });
runInNewContext(daybookSource, { window: browser });
runInNewContext(motoSource, { window: browser });
runInNewContext(coffeeSource, { window: browser });
runInNewContext(appPageSource, { window: browser });
runInNewContext(fusedSource, { window: browser });
runInNewContext(fusionV2DataSource, { window: browser });
runInNewContext(fusionV2Source, { window: browser });
runInNewContext(source, { window: browser });
const canvas = browser.XiaoyingNoteCanvas;

function classPattern(name) {
  return new RegExp(`class="[^"]*\\b${name}\\b[^"]*"`);
}

test("offers a broad modular library grouped for quick subtraction", () => {
  assert.ok(canvas.groups.length >= 6);
  assert.ok(canvas.modules().length >= 30);
  assert.ok(canvas.groups.every((group) => group.icon));
  assert.ok(canvas.modules().every((item) => canvas.iconForModule(item.id)));
  assert.equal(
    new Set(canvas.modules().map((item) => item.id)).size,
    canvas.modules().length,
  );
  for (const group of canvas.groups) {
    assert.ok(group.label);
    assert.ok(group.items.length > 0);
  }
});

test("ships structurally different writing templates", () => {
  assert.deepEqual(
    Array.from(canvas.templates, (template) => template.id),
    [
      "diary",
      "long-journal",
      "note",
      "essay",
      "academic",
      "report",
      "reading",
      "travel",
      "travel-story",
      "daily-leaf",
      "roadbook",
      "moto-tour",
      "coffee-notes",
      "fused-journal",
      "sakura-fusion-v2",
      "sakura-daybook",
    ],
  );
  const academic = canvas.templateById("academic").html;
  const report = canvas.templateById("report").html;
  const diary = canvas.templateById("diary").html;
  assert.match(academic, /摘要/);
  assert.match(academic, /方法/);
  assert.match(report, /执行摘要/);
  assert.match(report, /建议/);
  assert.match(diary, /清晨/);
  assert.notEqual(academic, report);
  assert.notEqual(report, diary);
  for (const template of canvas.templates) {
    if (
      template.id === "fused-journal" ||
      template.id === "sakura-fusion-v2"
    ) continue;
    assert.ok(template.html.split("\n").length >= 18);
    if (template.pageTemplate) {
      const appModules =
        template.html.match(
          /<(?:section|figure|div|details|blockquote|header)[^>]*data-(?:sakura-daybook|daily-leaf|roadbook|moto|coffee)-block=/g,
        ) || [];
      const pageModules =
        template.html.match(
          /class="(?:cover|polaroid|route-card|stats|timeline|vlog|reflect|capsule|relics|gear)"/g,
        ) || [];
      assert.ok(
        appModules.length >= 2 || pageModules.length >= 2,
      );
    } else {
      assert.ok(
        (template.html.match(/<h2|<ul|<ol|<table|<blockquote|data-canvas-block/g) || [])
          .length >= 5,
      );
    }
  }
});

test("registers Long Story and delegates fused adaptation", () => {
  const fused = canvas.templateById("fused-journal");
  assert.equal(fused.label, "Long Story");
  assert.equal(fused.pageStyleId, "fused-journal");
  assert.match(fused.html, /data-fused-page="true"/);
});

test("registers Sakura Fusion v2 with its 31-block page system", () => {
  const fusion = canvas.templateById("sakura-fusion-v2");
  assert.equal(fusion.label, "Sakura Fusion v2");
  assert.equal(fusion.pageStyleId, "sakura-fusion-v2");
  assert.match(fusion.html, /data-fusion-v2-page="true"/);
  assert.match(fusion.fullPageCss, /@scope \(\.xy-sakura-fusion-v2\)/);
  assert.match(source, /templateId==="sakura-fusion-v2"/);
});

test("maps Little H long journal and travel modules into native blocks", () => {
  const longTemplate = canvas.templateById("long-journal");
  const travelTemplate = canvas.templateById("travel-story");
  const longJournal = longTemplate.html;
  const travel = travelTemplate.html;

  assert.match(longJournal, classPattern("reflect"));
  assert.match(longJournal, classPattern("dialog"));
  assert.match(longJournal, classPattern("capsule"));
  assert.match(longJournal, classPattern("relics"));
  assert.match(longJournal, classPattern("points"));
  assert.match(longJournal, /<details/);
  assert.doesNotMatch(longJournal, /class="(?:sign|foot|divider)"/);

  assert.match(travel, classPattern("route-card"));
  assert.match(travel, classPattern("stats"));
  assert.match(travel, classPattern("timeline"));
  assert.match(travel, classPattern("gear"));
  assert.match(travel, classPattern("vlog"));
  assert.match(travel, classPattern("polaroids"));
  assert.doesNotMatch(travel, /class="(?:sign|foot|divider)"/);
  assert.notEqual(longTemplate.fullPageCss, travelTemplate.fullPageCss);

  assert.equal(longTemplate.pageStyleId, "littleh-long-journal");
  assert.equal(travelTemplate.pageStyleId, "littleh-travel-story");
  assert.match(longTemplate.fullPageCss, /\.polaroid/);
  assert.match(longTemplate.fullPageCss, /\.reflect/);
  assert.match(longTemplate.fullPageCss, /\.capsule/);
  assert.match(travelTemplate.fullPageCss, /\.route-card/);
  assert.match(travelTemplate.fullPageCss, /\.filmstrip/);
  assert.match(travelTemplate.fullPageCss, /\.vlog/);
  assert.match(longJournal, classPattern("cover"));
  assert.match(longJournal, classPattern("polaroid"));
  assert.match(travel, classPattern("route-card"));
});

test("uses each full Little H template for an empty page", () => {
  const options = { date: "2026.12.19" };
  const longJournal = canvas.adaptPageTemplate(
    "<p></p>",
    "long-journal",
    options,
  );
  const travel = canvas.adaptPageTemplate(
    "<p></p>",
    "travel-story",
    options,
  );
  assert.match(longJournal, classPattern("reflect"));
  assert.match(longJournal, classPattern("dialog"));
  assert.match(longJournal, classPattern("capsule"));
  assert.doesNotMatch(longJournal, classPattern("route-card"));
  assert.match(travel, classPattern("route-card"));
  assert.match(travel, classPattern("stats"));
  assert.match(travel, classPattern("timeline"));
  assert.match(travel, classPattern("vlog"));
  assert.doesNotMatch(travel, classPattern("reflect"));
  assert.notEqual(longJournal, travel);
});

test("keeps the original Little H page styling behind a scoped boundary", () => {
  for (const template of canvas.templates.filter(
    (item) => item.pageTemplate && /^littleh-/.test(item.pageStyleId),
  )) {
    assert.match(template.html, classPattern("xy-littleh-page"));
    assert.match(template.html, /data-littleh-theme="light"/);
    assert.doesNotMatch(template.html, /<script\b|<style\b|\bclass="[^"]*\bcontrols\b/i);
    assert.match(
      template.fullPageCss,
      /\.xy-littleh-page\[data-littleh-theme="light"\]/,
    );
    assert.match(
      template.fullPageCss,
      /\[data-littleh-theme="light"\]\[data-littleh-accent="sage"\]/,
    );
    assert.doesNotMatch(
      template.fullPageCss,
      /\[data-theme="light"\]\[data-accent=/,
    );
    assert.doesNotMatch(
      template.fullPageCss,
      /(?:^|[},]\s*)(?:html|body|:root)(?![\w-])/m,
    );
    assert.equal(
      (template.fullPageCss.match(/\{/g) || []).length,
      (template.fullPageCss.match(/\}/g) || []).length,
    );
  }
});

test("adapts the current post into a Little H template instead of demo content", () => {
  assert.match(source, /function buildToc\(source\)/);
  assert.match(source, /intro\.className="block open"/);
  assert.match(source, /prose\.className="block prose"/);
  assert.match(source, /heading\.className="h2"/);
  assert.match(source, /node\.matches\("ul,ol"\)[\s\S]*data-component-role/);
  assert.match(source, /wrap\.insertBefore\(content,marker\|\|footer\)/);
  const current =
    "<h1>青岚湖深冬骑行</h1>" +
    '<p data-component-role="note-meta">2026.12.10 · 晴 · 平静</p>' +
    "<p>2026 · 12 · 10</p>" +
    "<p>今天下午去了青岚湖，雪刚化，路上很安静。</p>" +
    "<p>骑到新修路段后掉头，沿河慢慢回家。</p>" +
    '<blockquote><p>慢一点，才能看见冬天。</p></blockquote>' +
    '<img src="file:///photo.jpg" alt="青岚湖" data-attachment-id="draft-0">';
  const adapted = canvas.adaptPageTemplate(
    current,
    "long-journal",
    {
      date: "2026.12.10",
      weather: "晴",
      mood: "平静",
      place: "青岚湖",
    },
  );

  assert.match(adapted, /class="xy-littleh-page"/);
  assert.match(adapted, /青岚湖深冬骑行/);
  assert.match(adapted, /今天下午去了青岚湖/);
  assert.match(
    adapted,
    /class="sub lead">今天下午去了青岚湖/,
  );
  assert.match(adapted, /骑到新修路段后掉头/);
  assert.match(adapted, /慢一点，才能看见冬天/);
  assert.match(adapted, /data-attachment-id="draft-0"/);
  assert.match(adapted, /class="[^"]*\bcover\b/);
  assert.match(adapted, /class="[^"]*\bprose\b/);
  assert.doesNotMatch(adapted, /四月，/);
  assert.doesNotMatch(adapted, /写下今天的标题/);
});

test("keeps a grounded summary, contents and subheadings through fused adaptation", () => {
  const current = [
    "<h1>青岚湖半日骑行</h1>",
    '<p data-component-role="summary">清晨沿河骑行，在旧码头停留后慢慢回家。</p>',
    '<ul data-component-role="contents"><li><p>出发</p></li><li><p>回程</p></li></ul>',
    '<h2 data-block-id="blk-go">出发</h2>',
    "<p>从小区东门出发，河边还带着清晨的凉意。</p>",
    '<h2 data-block-id="blk-back">回程</h2>',
    "<p>绕进小巷买了热豆浆，没有赶路。</p>",
  ].join("");
  const adapted = canvas.adaptPageTemplate(current, "fused-journal", {});

  assert.match(adapted, /class="lead"[^>]*>清晨沿河骑行/);
  assert.match(adapted, /<h2\b[^>]*id="fused-section-1"[^>]*>出发<\/h2>/);
  assert.match(adapted, /<h2\b[^>]*id="fused-section-2"[^>]*>回程<\/h2>/);
  assert.match(adapted, /href="#fused-section-1"/);
  assert.equal(
    (adapted.match(/data-fused-role="contents"/g) || []).length,
    1,
  );
  assert.doesNotMatch(adapted, /data-component-role="contents"/);
  assert.match(
    fusionV2Source,
    /getAttribute\("data-component-role"\)[\s\S]*==="contents"[\s\S]*return;/,
  );
});

test("ships compact app templates with complete deletable modules", () => {
  const daily = canvas.templateById("daily-leaf");
  const roadbook = canvas.templateById("roadbook");
  const daybook = canvas.templateById("sakura-daybook");
  const moto = canvas.templateById("moto-tour");
  const coffee = canvas.templateById("coffee-notes");
  assert.ok(daily.pageTemplate);
  assert.ok(roadbook.pageTemplate);
  assert.ok(daybook.pageTemplate);
  assert.ok(moto.pageTemplate);
  assert.ok(coffee.pageTemplate);
  assert.match(daily.html, /data-app-body/);
  assert.match(daily.html, /dl-kicker/);
  assert.match(daily.html, /dl-moments/);
  assert.match(daily.html, /dl-photo/);
  assert.match(daily.html, /dl-word/);
  assert.match(daily.html, /dl-recall/);
  assert.match(roadbook.html, /渠阳新苑/);
  assert.match(roadbook.html, /rb-route/);
  assert.match(roadbook.html, /rb-log/);
  assert.match(roadbook.html, /rb-gear/);
  assert.match(roadbook.html, /rb-receipt/);
  assert.match(roadbook.html, /rb-warning/);
  assert.match(daybook.html, /xy-sakura-daybook/);
  assert.match(daybook.html, /data-sakura-daybook-block="scene"/);
  assert.match(daybook.html, /sdb-divider/);
  assert.match(moto.html, /app-moto-tour/);
  assert.match(moto.html, /data-moto-block="cover"/);
  assert.match(moto.html, /data-moto-block="photos"/);
  assert.match(coffee.html, /app-coffee-notes/);
  assert.match(coffee.html, /data-coffee-block="cover"/);
  assert.match(coffee.html, /data-coffee-block="photos"/);
  assert.notEqual(daily.fullPageCss, roadbook.fullPageCss);
  assert.notEqual(moto.fullPageCss, coffee.fullPageCss);
  assert.match(daily.fullPageCss, /--reading-base-font-size/);
  assert.match(roadbook.fullPageCss, /--reading-line-height/);
  assert.match(moto.fullPageCss, /--reading-base-font-size/);
  assert.match(coffee.fullPageCss, /--reading-line-height/);
  assert.match(source, /function adaptAppPageTemplate\(/);
  assert.match(
    source,
    /templateId==="daily-leaf"\|\|\s*templateId==="roadbook"\|\|\s*templateId==="sakura-daybook"/,
  );
  assert.match(source, /templateId==="moto-tour"/);
  assert.match(source, /templateId==="coffee-notes"/);
});

test("keeps every roadbook log entry instead of truncating long posts", () => {
  assert.match(source, /type==="log"&&data\.timeEntries\.length/);
  assert.match(source, /data\.timeEntries\.map\(function\(entry\)\{/);
  assert.doesNotMatch(source, /data\.timeEntries\.slice\(0,10\)/);
});

test("recommends a template from the current post shape", () => {
  const route = canvas.recommendTemplate(
    "<h1>青岚湖骑行</h1><p>出发 16 km，29 min，途经湖滨路。</p>",
  );
  const daily = canvas.recommendTemplate(
    "<h1>今天</h1><p>早晨很安静，晚上回家吃饭。</p>",
  );
  const moto = canvas.recommendTemplate(
    "<h1>山路</h1><p>骑摩托翻过垭口，油箱还剩半格。</p>",
  );
  const coffee = canvas.recommendTemplate(
    "<h1>第三杯</h1><p>手冲耶加雪菲，92℃ 的柑橘和蜂蜜。</p>",
  );
  assert.equal(route.id, "roadbook");
  assert.equal(daily.id, "daily-leaf");
  assert.equal(moto.id, "moto-tour");
  assert.equal(coffee.id, "coffee-notes");
  assert.equal(
    canvas.templateList().length,
    canvas.templates.length,
  );
});

test("extracts grounded Roadbook, Daily Leaf and Daybook content from prose", () => {
  const analysis = JSON.parse(
    JSON.stringify(
      canvas.analyzeAppTemplate({
        title: "周末骑行",
        lead: "",
        blocks: [
          "周末骑摩托去潮白河，来回十六公里，风很大，中途在水边停了十二分钟。08:30 出发，下午到达潮白河。",
          "沿途头盔和手套都带了，停车花了5元，喝咖啡18元。朋友说：「慢一点，风会小。」",
        ],
        listItems: [],
        media: [{ kind: "image", alt: "河面" }],
        options: { weather: "晴", mood: "Calm", place: "潮白河" },
      }),
    ),
  );

  assert.equal(analysis.lead, "周末骑摩托去潮白河，来回十六公里，风很大，中途在水边停了十二分钟。");
  assert.deepEqual(
    analysis.metrics.map((metric) => [metric.value, metric.unit]),
    [["16", "km"], ["12", "min"]],
  );
  assert.deepEqual(analysis.route, ["潮白河"]);
  assert.deepEqual(analysis.conditions, ["风很大"]);
  assert.deepEqual(
    analysis.gear.map((item) => [item.text, item.done]),
    [["头盔", true], ["手套", true]],
  );
  assert.deepEqual(
    analysis.budget.map((item) => [item.label, item.value]),
    [["停车", 5], ["喝咖啡", 18]],
  );
  assert.deepEqual(analysis.dialogue, [
    { who: "朋友", text: "慢一点，风会小。" },
  ]);
  assert.equal(analysis.moments.length, 0);
  assert.equal(analysis.opening, "08:30 出发，下午到达潮白河。");
  assert.equal(analysis.closing, "");
  assert.equal(analysis.quote, "");
  assert.deepEqual(analysis.points, ["沿途头盔和手套都带了"]);
  assert.deepEqual(
    analysis.timeEntries.map((entry) => entry.time),
    ["08:30", "片段 2"],
  );
});

test("keeps middle-only moments and scenes distinct from opening and closing", () => {
  const analysis = JSON.parse(
    JSON.stringify(
      canvas.analyzeAppTemplate({
        title: "河堤慢慢走",
        lead: "",
        blocks: [
          "下班后去了河边。风从桥洞穿过来，水面很亮。",
          "在旧码头停了一会儿。",
          "天色暗下来以后，路灯一盏盏亮了。",
        ],
        listItems: ["带了一瓶热茶"],
      }),
    ),
  );

  assert.equal(analysis.opening, "风从桥洞穿过来，水面很亮。");
  assert.equal(analysis.closing, "天色暗下来以后，路灯一盏盏亮了。");
  assert.deepEqual(
    analysis.moments.map((item) => item.text),
    ["在旧码头停了一会儿。", "带了一瓶热茶"],
  );
  assert.deepEqual(
    analysis.scenes.map((item) => item.text),
    ["在旧码头停了一会儿。"],
  );
  assert.equal(
    analysis.moments.some(
      (item) =>
        item.text === analysis.opening || item.text === analysis.closing,
    ),
    false,
  );
});

test("adapts app templates from analysis instead of retaining demo prose", () => {
  assert.match(source, /function adaptAppPageTemplate\(/);
  assert.match(source, /appAnalyzeTemplateContent\(/);
  assert.match(source, /appTemplateBlock\(/);
  assert.match(source, /dl-photo-frame\|sdb-photo-frame\|rb-photo\|app-photo/);
  assert.match(source, /analyzeAppTemplate:appAnalyzeTemplateContent/);
});

test("moves existing post photos into the page template media slots", () => {
  const current =
    "<h1>青岚湖深冬骑行</h1>" +
    "<p>今天下午去了青岚湖，雪刚化，路上很安静。</p>" +
    '<figure><img src="file:///one.jpg" alt="one" data-attachment-id="draft-0"></figure>' +
    '<figure><img src="file:///two.jpg" alt="two" data-attachment-id="draft-1"></figure>' +
    '<figure><img src="file:///three.jpg" alt="three" data-attachment-id="draft-2"></figure>' +
    '<figure><img src="file:///four.jpg" alt="four" data-attachment-id="draft-3"></figure>';
  const adapted = canvas.adaptPageTemplate(
    current,
    "long-journal",
    { date: "2026.12.11", place: "青岚湖" },
  );

  assert.match(
    adapted,
    /<figure class="polaroid">[\s\S]*?data-attachment-id="draft-0"[\s\S]*?<\/figure>/,
  );
  assert.match(
    adapted,
    /<figure class="polaroid">[\s\S]*?data-attachment-id="draft-1"[\s\S]*?<\/figure>/,
  );
  assert.match(
    adapted,
    /<figure class="polaroid">[\s\S]*?data-attachment-id="draft-2"[\s\S]*?<\/figure>/,
  );
  assert.match(
    adapted,
    /<div class="pic">[\s\S]*?data-attachment-id="draft-3"[\s\S]*?<\/div>/,
  );
  assert.equal(
    (adapted.match(/data-attachment-id="draft-[0-3]"/g) || []).length,
    4,
  );
});

test("keeps overflow photos and videos when template slots are exhausted", () => {
  const photos = Array.from(
    { length: 8 },
    (_, index) =>
      `<img src="file:///photo-${index}.jpg" alt="photo ${index}" ` +
      `data-attachment-id="draft-${index}">`,
  ).join("");
  const current =
    "<h1>青岚湖骑行</h1>" +
    "<p>一整天的风和光。</p>" +
    photos +
    '<video src="file:///ride.mp4" data-attachment-id="draft-video"></video>';
  const adapted = canvas.adaptPageTemplate(
    current,
    "long-journal",
    { date: "2026.12.11", place: "青岚湖" },
  );

  for (let index = 0; index < 8; index += 1) {
    assert.equal(
      (adapted.match(
        new RegExp(`data-attachment-id="draft-${index}"`, "g"),
      ) || []).length,
      1,
      `photo ${index} must appear once`,
    );
  }
  assert.equal(
    (adapted.match(/data-attachment-id="draft-video"/g) || []).length,
    1,
  );
  assert.match(
    adapted,
    /<video\b[^>]*data-attachment-id="draft-video"/,
  );
});

test("moves photos out of an encoded editor snippet before arranging", () => {
  const current =
    "<h1>青岚湖骑行</h1><p>从编辑器草稿里恢复的照片。</p>" +
    '<img src="file:///one.jpg" data-attachment-id="draft-0">' +
    '<img src="file:///two.jpg" data-attachment-id="draft-1">';
  const wrapped =
    '<div data-html-snippet="true" data-snippet-html="' +
    encodeURIComponent(current) +
    '"></div>';
  const adapted = canvas.adaptPageTemplate(
    wrapped,
    "long-journal",
    { date: "2026.12.11", place: "青岚湖" },
  );

  assert.equal(
    (adapted.match(/data-attachment-id="draft-0"/g) || []).length,
    1,
  );
  assert.equal(
    (adapted.match(/data-attachment-id="draft-1"/g) || []).length,
    1,
  );
  assert.match(adapted, /<figure class="polaroid">[\s\S]*draft-0/);
});

test("reapplying a page template keeps one cover and one post body", () => {
  const options = {
    date: "2026.12.10",
    weather: "晴",
    mood: "平静",
    place: "青岚湖",
  };
  const current =
    "<h1>青岚湖深冬骑行</h1>" +
    '<p data-component-role="note-meta">2026.12.10 · 晴 · 平静</p>' +
    "<p>今天下午去了青岚湖，雪刚化，路上很安静。</p>" +
    "<p>骑到新修路段后掉头，沿河慢慢回家。</p>" +
    '<img src="file:///photo.jpg" data-attachment-id="draft-0">';
  const once = canvas.adaptPageTemplate(
    current,
    "long-journal",
    options,
  );
  const twice = canvas.adaptPageTemplate(
    once,
    "travel-story",
    options,
  );

  assert.equal((twice.match(/class="xy-littleh-page"/g) || []).length, 1);
  assert.equal((twice.match(/class="cover"/g) || []).length, 1);
  assert.equal((twice.match(/<footer class="sign"/g) || []).length, 0);
  assert.equal((twice.match(/class="foot"/g) || []).length, 0);
  assert.equal((twice.match(/<h1\b/g) || []).length, 1);
  assert.doesNotMatch(twice, /data-component-role="note-meta"/);
  assert.equal(
    (twice.match(/今天下午去了青岚湖，雪刚化/g) || []).length,
    1,
  );
  assert.equal(
    (twice.match(/骑到新修路段后掉头/g) || []).length,
    1,
  );
});

test("adds reusable Little H module families without duplicating ids", () => {
  const ids = canvas.modules().map((item) => item.id);
  for (const id of [
    "reflection",
    "dialogue",
    "memory-photo",
    "takeaways",
    "time-capsule",
    "route-map",
    "gear-list",
    "vlog-card",
  ]) {
    assert.ok(ids.includes(id), `missing module ${id}`);
  }
  assert.equal(new Set(ids).size, ids.length);
});

test("exposes the page template components as a standalone parts library", () => {
  const parts = canvas.pageParts();
  for (const id of [
    "polaroids",
    "side-story",
    "quote",
    "points",
    "timeline",
    "comparison",
    "relics",
    "note",
    "fold",
    "capsule",
    "stats",
    "trip",
  ]) {
    assert.ok(parts.some((part) => part.id === id), `missing part ${id}`);
  }
  assert.equal(new Set(parts.map((part) => part.id)).size, parts.length);
  assert.ok(parts.every((part) => part.label && part.group && part.html));
  assert.match(canvas.pagePartById("polaroids").html, /class="polaroids"/);
  assert.match(
    canvas.pagePartById("side-story").html,
    classPattern("side"),
  );
  assert.match(canvas.pagePartById("trip").html, /class="trip"/);
});

test("inserts a module at the current source selection", () => {
  const result = canvas.insertModule(
    "<h1>Title</h1>\n<p>Body</p>",
    "quote",
    15,
    15,
  );
  assert.ok(result);
  assert.match(result.value, /<blockquote/);
  assert.match(result.value, /<p>Body<\/p>$/);
  assert.match(result.value, /data-component-role="quote-card"/);
});

test("builds a visible starter document with semantic content", () => {
  const html = canvas.starter({
    date: "2026-12-09",
    weather: "晴",
    mood: "平静",
  });
  assert.match(html, /<h1>今天的标题<\/h1>/);
  assert.match(html, /2026-12-09 · 晴 · 平静/);
  assert.match(html, /data-component-role="lead"/);
  assert.match(html, /data-component-role="media-slot"/);
  assert.match(html, /data-component-role="closing"/);
});
