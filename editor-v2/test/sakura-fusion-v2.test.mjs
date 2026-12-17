import assert from "node:assert/strict";
import fs from "node:fs";
import test from "node:test";
import vm from "node:vm";

function loadTemplate() {
  const sandbox = { window: {}, DOMParser: undefined };
  sandbox.globalThis = sandbox.window;
  for (const file of [
    "../../src/main/assets/journal-sakura-fusion-v2-data.js",
    "../../src/main/assets/journal-sakura-fusion-v2.js",
  ]) {
    vm.runInNewContext(
      fs.readFileSync(new URL(file, import.meta.url), "utf8"),
      sandbox,
      { filename: file },
    );
  }
  return sandbox.window.XiaoyingSakuraFusionV2;
}

const template = loadTemplate();

test("ships all 31 fusion blocks with a scoped app stylesheet", () => {
  assert.equal(template.blocks().length, 31);
  assert.deepEqual(
    Array.from(template.blocks(), (item) => String(item.type)),
    [
      "hero",
      "stats",
      "toc",
      "h2",
      "prose",
      "quote",
      "photos",
      "side",
      "dialog",
      "reflect",
      "points",
      "list",
      "timeline",
      "vs",
      "bignum",
      "relics",
      "route",
      "vlog",
      "gear",
      "note",
      "fold",
      "capsule",
      "budget",
      "soundtrack",
      "bilingual",
      "mood",
      "weather",
      "mappin",
      "divider",
      "sign",
      "footer",
    ],
  );
  assert.match(template.pageCss(), /@scope \(\.xy-sakura-fusion-v2\)/);
  assert.doesNotMatch(template.pageCss(), /html,body|(?:^|\n)body\s*\{/);
  assert.match(template.spec(), /31 种区块/);
});

test("renders a real post without demo article content", () => {
  const html = template.render({
    theme: { mode: "light", accent: "sage" },
    meta: {
      date: "2026.12.14",
      title: "冬日骑行",
      lead: "青岚湖的冰面刚刚安静下来。",
      facts: ["晴", "16 km"],
    },
    sections: [
      { type: "hero" },
      { type: "h2", num: "DAY 01", title: "出发" },
      {
        type: "prose",
        html: "<p>从柳岸出发，沿湖滨路向北。</p>",
      },
      {
        type: "photos",
        variant: "grid",
        items: [
          {
            html:
              '<img src="file:///river.jpg" data-attachment-id="photo-1">',
            attachmentId: "photo-1",
          },
        ],
      },
      { type: "divider" },
    ],
  });
  assert.match(html, /data-fusion-v2-page="true"/);
  assert.match(html, /冬日骑行/);
  assert.match(html, /青岚湖的冰面刚刚安静下来/);
  assert.match(html, /data-attachment-id="photo-1"/);
  assert.match(html, /data-accent="sage"/);
  assert.doesNotMatch(html, /灯塔角|望湖岭|旧笔记本/);
});

test("opens a blank post with editable placeholders", () => {
  const html = template.blankHtml({});
  assert.match(html, /data-fusion-v2-page="true"/);
  assert.match(html, /data-editor-placeholder="true">Start writing here/);
  assert.match(html, /data-fusion-v2-block="divider"/);
  assert.equal(template.guide().elements.length, 31);
});
