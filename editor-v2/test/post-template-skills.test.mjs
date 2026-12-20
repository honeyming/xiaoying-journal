import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { createRequire } from "node:module";
import test from "node:test";
import { runInNewContext } from "node:vm";

const require = createRequire(import.meta.url);
const domino = require("@mixmark-io/domino");
const dominoWindow = domino.createWindow();

const assets = [
  "journal-littleh-page-templates.js",
  "journal-sakura-daybook-data.js",
  "journal-moto-tour.js",
  "journal-coffee-notes.js",
  "journal-app-page-templates.js",
  "journal-fused-template.js",
  "journal-sakura-fusion-v2-data.js",
  "journal-sakura-fusion-v2.js",
  "journal-note-canvas.js",
];
const browser = {};
for (const file of assets) {
  const source = await readFile(
    new URL(`../../src/main/assets/${file}`, import.meta.url),
    "utf8",
  );
  runInNewContext(source, {
    window: browser,
    DOMParser: class {
      parseFromString(value) {
        return domino.createDocument(value);
      }
    },
    Node: dominoWindow.Node,
    console,
  });
}
const canvas = browser.XiaoyingNoteCanvas;

function visibleText(html) {
  return String(html || "")
    .replace(/<style[\s\S]*?<\/style>/gi, " ")
    .replace(/<script[\s\S]*?<\/script>/gi, " ")
    .replace(/<[^>]+>/g, " ")
    .replace(/&nbsp;/gi, " ")
    .replace(/&amp;/gi, "&")
    .replace(/\s+/g, "");
}

function assertRetains(html, phrases) {
  const text = visibleText(html);
  for (const phrase of phrases) {
    assert.ok(
      text.includes(phrase.replace(/\s+/g, "")),
      `missing phrase: ${phrase}`,
    );
  }
}

function photoSet(count, prefix) {
  return Array.from({ length: count }, (_, index) =>
    `<img src="file:///${prefix}-${index}.jpg" alt="${prefix} ${index + 1}" ` +
      `data-attachment-id="draft-${prefix}-${index}">`
  ).join("");
}

test("fixed regression posts survive native page adaptation and reapply", () => {
  const cases = [
    {
      id: "daily-leaf",
      source:
        "<h1>周日河堤</h1>" +
        "<p>上午沿着河堤慢慢走，风里有一点凉。</p>" +
        "<p>下午在旧码头坐了一会儿，水面被夕阳照得很亮。</p>" +
        '<img src="file:///river.jpg" alt="河堤" data-attachment-id="draft-river">',
      phrases: ["周日河堤", "沿着河堤慢慢走", "旧码头", "水面被夕阳照得很亮"],
      forbidden: ["渠阳新苑", "阳台的风"],
      root: "app-daily-leaf",
    },
    {
      id: "roadbook",
      source:
        "<h1>潮白河路线记录</h1>" +
        "<p>08:30 从家出发，沿右堤路骑行 16 km，风很大，路面干燥。</p>" +
        "<p>09:10 到河边停靠，戴上头盔和手套，带了热茶。</p>" +
        "<p>10:20 返回，停车花了 5 元。</p>" +
        photoSet(2, "road"),
      phrases: ["潮白河路线记录", "08:30", "右堤路", "09:10", "10:20", "5元"],
      forbidden: ["渠阳新苑 · 出发", "09:05", "潮白河 · 停车"],
      root: "app-roadbook",
    },
    {
      id: "fused-journal",
      source:
        "<h1>冬日回望</h1>" +
        "<p>雪下过几天，路边还留着薄冰。院门口几只家狗追着彼此跑，公鸡绕着车辙探头探脑。</p>" +
        "<p>我把这段路慢慢讲给朋友听，才发现自己记得的都是很小的声音。</p>" +
        "<blockquote>风从耳边过去，冬天像被骑到了身后。</blockquote>" +
        "<h2>回程</h2><p>回程时天色暖了一点，远处麻雀轰然飞起。</p>" +
        photoSet(2, "fusion"),
      phrases: ["冬日回望", "几只家狗", "公鸡", "风从耳边过去", "麻雀轰然飞起"],
      forbidden: ["四月，回了一趟老家", "往西，到雪山脚下"],
      root: "xy-fused-page",
    },
    {
      id: "travel-story",
      source:
        "<h1>沿河去了一趟旧镇</h1>" +
        "<p>从渠阳新苑出发，沿河堤骑往旧码头，路上风很大。</p>" +
        "<h2>停在桥边</h2><p>桥下的水很亮，我们停了一会儿，又继续往旧镇走。</p>" +
        "<p>傍晚沿原路回家，天色一点点暗下来。</p>" +
        photoSet(3, "travel"),
      phrases: ["沿河去了一趟旧镇", "渠阳新苑", "旧码头", "桥下的水很亮", "傍晚沿原路回家"],
      forbidden: ["成都", "折多山"],
      root: "xy-littleh-page",
    },
    {
      id: "long-journal",
      source:
        "<h1>和父亲说起那台收音机</h1>" +
        "<p>晚饭后，父亲坐在窗边说起那台旧收音机。</p>" +
        "<p>他说：「那时候信号不好，夜里要慢慢转天线。」我忽然想起小时候的电流声。</p>" +
        "<h2>后来</h2><p>后来我才明白，他记住的不是收音机，是等一段声音到来的耐心。</p>",
      phrases: ["和父亲说起那台收音机", "信号不好", "电流声", "耐心"],
      forbidden: ["稻城", "折多山"],
      root: "xy-littleh-page",
    },
    {
      id: "moto-tour",
      source:
        "<h1>周末小摩旅</h1>" +
        "<p>周六清晨从家出发，骑摩托沿潮白河右堤路去河边。来回十六公里，风很大。</p>" +
        "<h2>路上</h2>" +
        "<p>戴上头盔和手套，08:30 在桥头停下看水。中午在路边面馆吃饭，花了18元。</p>" +
        "<p>回程风小了，天色慢慢暗下来。</p>" +
        photoSet(9, "moto"),
      phrases: ["周末小摩旅", "骑摩托", "潮白河右堤路", "桥头停下看水", "回程风小了"],
      forbidden: ["康定", "新都桥", "ADV 650", "G318", "412", "4.2"],
      root: "app-moto-tour",
    },
    {
      id: "coffee-notes",
      source:
        "<h1>一杯云南手冲</h1>" +
        "<p>傍晚在河边小店点了一杯手冲云南保山咖啡。粉水比 1:16，水温 92℃，喝到柑橘、坚果和蜂蜜。</p>" +
        "<h2>豆子</h2>" +
        "<p>豆子是水洗中烘，香气很干净。店里用手冲壶和电子秤。</p>" +
        "<p>下次想带自己的滤杯。</p>" +
        photoSet(2, "coffee"),
      phrases: ["一杯云南手冲", "云南保山咖啡", "粉水比 1:16", "柑橘", "坚果", "蜂蜜"],
      forbidden: ["第三杯才是那杯", "云栖", "耶加雪菲", "孔加", "2:40", "巴西"],
      root: "app-coffee-notes",
    },
  ];

  for (const item of cases) {
    const once = canvas.adaptPageTemplate(item.source, item.id, {});
    const twice = canvas.adaptPageTemplate(once, item.id, {});
    assert.match(once, new RegExp(`\\b${item.root}\\b`), item.id);
    assertRetains(once, item.phrases);
    for (const forbidden of item.forbidden) {
      assert.ok(
        !visibleText(once).includes(forbidden),
        `${item.id} leaked demo text ${forbidden}`,
      );
    }
    const beforeIds = Array.from(
      item.source.matchAll(/data-attachment-id="([^"]+)"/g),
      (match) => match[1],
    );
    for (const id of beforeIds) {
      assert.equal(
        (once.match(new RegExp(`data-attachment-id="${id}"`, "g")) || []).length,
        1,
        `${item.id} must retain ${id} exactly once`,
      );
    }
    assert.equal(twice, once, `${item.id} reapply must be stable`);
  }
});

test("SVG decoration carries explicit fills and survives sanitizer-safe tags", () => {
  const fused = browser.XiaoyingFusedTemplate;
  const html = fused.blankHtml({ title: "长故事" });
  assert.doesNotMatch(html, /<g\b|currentColor/);
  assert.equal(
    (html.match(/<path\b[^>]*fill="var\(--fj-accent/g) || []).length,
    15,
  );
  assert.equal(
    (html.match(/<path\b[^>]*opacity="0\.72"/g) || []).length,
    5,
  );
  assert.equal(
    (html.match(/<path\b[^>]*opacity="0\.42"/g) || []).length,
    5,
  );
  const fusionSource = browser.XiaoyingSakuraFusionV2.pageCss
    ? browser.XiaoyingSakuraFusionV2.pageCss()
    : "";
  assert.ok(fusionSource.length > 1000);
  const routeHtml = browser.XiaoyingSakuraFusionV2.render({
    theme: { mode: "light", accent: "pink" },
    meta: { title: "沿途", route: ["家", "河边"] },
    sections: [{ type: "route", title: "路线", stops: ["家", "河边"] }],
  });
  assert.match(routeHtml, /route-card|data-fusion-v2-block="route"/);
  assert.doesNotMatch(routeHtml, /currentColor/);
  assert.match(routeHtml, /var\(--accent,#e7a4b7\)/);
});

test("template adaptation respects a recently removed native module", () => {
  const source =
    "<h1>周末小摩旅</h1>" +
    "<p>清晨从家出发，骑摩托去河边。08:30 在桥头停下看水。中午在面馆吃饭，花了 18 元。</p>" +
    "<p>回程风小了。</p>";
  browser.XiaoyingDesignIntelligence = {
    preferences() {
      return { modules: { stops: { removed: 1 } } };
    },
    modulePreferenceBias(moduleId) {
      return moduleId === "stops" ? -2.5 : 0;
    },
  };
  try {
    const adapted = canvas.adaptPageTemplate(source, "moto-tour", {});
    assert.doesNotMatch(adapted, /data-moto-block="stops"/);
    assert.match(adapted, /data-moto-block="cover"/);
    assertRetains(adapted, ["周末小摩旅", "桥头停下看水"]);
  } finally {
    delete browser.XiaoyingDesignIntelligence;
  }
});
