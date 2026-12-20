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
  assert.match(template.pageCss(), /--fs:calc\(var\(--reading-base-font-size,20px\)/);
  assert.match(template.pageCss(), /--lh:var\(--reading-line-height,1\.68\)/);
  assert.match(template.pageCss(), /--pad-bottom:8px/);
  assert.match(
    template.pageCss(),
    /\.quote\.big,\.quote:not\(\.bar\):not\(\.verse\)\{[\s\S]*?var\(--accent-soft\)/,
  );
  assert.match(template.pageCss(), /\.dialog \.line:nth-child\(even\) \.say/);
  assert.match(template.pageCss(), /\.budget\{[\s\S]*?border:1px dashed/);
  assert.match(template.pageCss(), /\.photos\.polaroid\{[\s\S]*?repeat\(3/);
  assert.match(template.pageCss(), /\.photos::before\{display:none\}/);
  assert.match(template.pageCss(), /\.photos\.film \.fr\{[\s\S]*?flex:0 0 104px/);
  assert.match(template.pageCss(), /\.photos\.grid \.cell:nth-child\(4\)\{grid-column:span 2/);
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

test("opens a blank post with the full subtractable 31-type showcase", () => {
  const html = template.blankHtml({});
  assert.match(html, /data-fusion-v2-page="true"/);
  const blockTypes = Array.from(
    html.matchAll(/data-fusion-v2-block="([^"]+)"/g),
    (match) => match[1],
  );
  assert.equal(blockTypes.length, 36);
  assert.equal(new Set(blockTypes).size, 29);
  for (const block of template.blocks()) {
    if (["sign", "footer"].includes(block.type)) continue;
    assert.ok(blockTypes.includes(block.type), `missing ${block.type}`);
  }
  assert.match(html, /class="sec hero"/);
  assert.match(html, /prose drop/);
  assert.match(html, /photos polaroid/);
  assert.match(html, /photos film/);
  assert.match(html, /photos grid/);
  assert.match(html, /photos big/);
  assert.match(html, /side rev/);
  assert.match(html, /note warn/);
  assert.doesNotMatch(html, /data-editor-placeholder/);
  assert.doesNotMatch(html, /data-fusion-v2-block="(?:sign|footer)"/);
  assert.ok(blockTypes.at(-1) === "divider");
  assert.match(html, /class="divider"/);
  assert.match(html, /fill="var\(--accent,#e7a4b7\)"/);
  assert.equal(template.guide().elements.length, 31);
});

test("uses the rich showcase for empty content but not for a real post", () => {
  const empty = template.adapt("", { date: "2026.12.19" });
  assert.equal(
    (empty.match(/data-fusion-v2-block=/g) || []).length,
    36,
  );
  assert.match(empty, /2026\.12\.19/);

  const real = template.adapt(
    "<h1>冬日骑行</h1><p>潮白河的冰面刚刚安静下来。</p><img src=\"river.jpg\">",
    { date: "2026.12.19", themeMode: "light", accent: "sage" },
  );
  assert.match(real, /冬日骑行/);
  assert.match(real, /潮白河的冰面刚刚安静下来/);
  assert.doesNotMatch(real, /折多山|稻城|红灯牌收音机/);
});

test("preserves an existing Sakura Fusion v2 page instead of flattening its blocks", () => {
  const source = [
    '<div class="xy-littleh-page xy-sakura-fusion-v2" ',
    'data-fusion-v2-page="true" data-theme="light">',
    '<section data-fusion-v2-block="stats">6 天 1240 km</section>',
    '<section data-fusion-v2-block="route">成都 雅安 康定</section>',
    '<section data-fusion-v2-block="capsule">写给一年后的自己</section>',
    "</div>",
  ].join("");
  const kept = template.adapt(source, { themeMode: "light" });
  assert.match(kept, /data-fusion-v2-block="stats"/);
  assert.match(kept, /data-fusion-v2-block="route"/);
  assert.match(kept, /data-fusion-v2-block="capsule"/);
});

test("renders prose, reversed side and warning note variants", () => {
  const html = template.render({
    meta: { title: "Variants" },
    sections: [
      { type: "prose", dropcap: true, columns: true, html: "<p>正文</p>" },
      { type: "side", reverse: true, emoji: "📻", html: "<div>旁注</div>" },
      { type: "note", variant: "warn", title: "提醒", text: "注意" },
    ],
  });
  assert.match(html, /class="sec prose drop cols"/);
  assert.match(html, /class="sec side rev"/);
  assert.match(html, /class="sec note warn"/);
});

test("v2 browser adapter keeps summaries, contents, headings, quotes and drop cap", () => {
  const source = fs.readFileSync(
    new URL("../../src/main/assets/journal-sakura-fusion-v2.js", import.meta.url),
    "utf8",
  );
  assert.match(source, /data-component-role[\s\S]*contents/);
  assert.match(source, /if\(tag==="h2"\|\|tag==="h3"\)\{[\s\S]*headings\.push/);
  assert.match(source, /if\(headings\.length>=2\)\{[\s\S]*type:"toc"/);
  assert.match(source, /if\(tag==="blockquote"\)\{[\s\S]*type:"quote"/);
  assert.match(source, /dropcap:sections\.filter/);
});

test("keeps side-note text out of the image column", () => {
  const html = template.render({
    meta: { title: "Side note" },
    sections: [
      {
        type: "side",
        emoji: "📻",
        html: "<div>只出现一次的旁注文字。</div><span class=\"cap\">图注</span>",
      },
    ],
  });
  assert.equal((html.match(/只出现一次的旁注文字/g) || []).length, 1);
  assert.match(html, /<div class="pic"><div class="ph">📻<\/div><\/div>/);
});

test("uses the original three-blossom v2 divider with sized accent paths", () => {
  const html = template.render({
    meta: { title: "Divider" },
    sections: [{ type: "divider" }],
  });
  assert.match(
    html,
    /style="display:block;width:84px;height:20px"/,
  );
  assert.equal((html.match(/<path\b/g) || []).length, 15);
  assert.equal(
    (html.match(/fill="var\(--accent,#e7a4b7\)"/g) || []).length,
    15,
  );
});
