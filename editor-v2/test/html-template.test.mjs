import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL("../../src/main/assets/journal-html-template.js", import.meta.url),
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
runInNewContext(appPageSource, { window: browser });
runInNewContext(fusedSource, { window: browser });
runInNewContext(fusionV2DataSource, { window: browser });
runInNewContext(fusionV2Source, { window: browser });
runInNewContext(source, { window: browser });
const template = browser.XiaoyingHtmlTemplate;

test("covers the modern note element and responsive document contract", () => {
  const css = template.css;
  for (const selector of [
    "h1",
    "h2",
    "h3",
    "h4",
    "h5",
    "h6",
    "blockquote",
    "table",
    "figure",
    "figcaption",
    "details",
    "audio",
    "pre",
    "mark",
    "dl",
    "progress",
  ]) {
    assert.match(css, new RegExp(`\\b${selector}\\b`));
  }
  assert.match(css, /--xy-paper:/);
  assert.match(css, /--xy-accent:/);
  assert.match(css, /max-width: 46rem/);
  assert.match(
    css,
    /font-size: calc\(var\(--reading-base-font-size[^)]*\)\s*\*\s*var\(--reading-font-scale/,
  );
  assert.match(
    css,
    /line-height: calc\(var\(--reading-line-height[^)]*\)\s*-\s*\.08\)/,
  );
  assert.match(css, /margin: 0 0 var\(--paragraph-gap/);
  const rootRule = css.match(
    /^\.journal-document\[data-theme\] \{([\s\S]*?)\}/,
  )?.[1] || "";
  assert.doesNotMatch(rootRule, /\bborder\s*:/);
  assert.match(css, /\.journal-document\[data-theme\] a:focus-visible/);
  assert.doesNotMatch(css, /@import|@font-face|url\s*\(/i);
  assert.match(
    template.documentCss,
    /html \{ min-height: 100%; overflow-x: hidden; overflow-y: auto/,
  );
  assert.match(
    template.documentCss,
    /body \{ min-height: 100%;[^}]*overflow: visible/,
  );
});

test("registers compact Long Story page CSS", () => {
  const css = template.pageCssForStyle("fused-journal");
  assert.match(css, /--fj-body-size:calc\(var\(--reading-base-font-size,20px\)/);
  assert.match(css, /--fj-body-leading:var\(--reading-line-height,1\.68\)/);
});

test("builds a complete editable note with semantic roles", () => {
  const html = template.completeTemplate({
    date: "2026-12-09",
    weather: "晴 12°C",
    mood: "平静",
  });
  assert.match(html, /<h1>在这里写下标题<\/h1>/);
  assert.match(html, /data-component-role="note-meta"/);
  assert.match(html, /2026-12-09 · 晴 12°C · 平静/);
  assert.match(html, /data-component-role="lead"/);
  assert.match(html, /<blockquote/);
  assert.match(html, /<ul>/);
  assert.match(html, /journal-simple-table/);
  assert.match(html, /data-component-role="tip"/);
  assert.match(html, /data-component-role="closing"/);
});

test("preserves existing content and adds only missing structure", () => {
  const current =
    "<h1>青岚湖半日游</h1>" +
    '<p data-component-role="note-meta">2026-12-09</p>' +
    "<p>已经写下的正文。</p>" +
    "<blockquote><p>已经存在的引用。</p></blockquote>" +
    "<ul><li>已经存在的列表。</li></ul>";
  const result = template.mergeHtml(current, { date: "2026-12-09" });

  assert.equal(result.mode, "preserved");
  assert.match(result.html, /^<h1>青岚湖半日游<\/h1>/);
  assert.match(result.html, /已经写下的正文/);
  assert.equal((result.html.match(/青岚湖半日游/g) || []).length, 1);
  assert.equal(
    (result.html.match(/data-component-role="note-meta"/g) || []).length,
    1,
  );
  assert.equal(
    (result.html.match(/data-component-role="quote-card"/g) || []).length,
    0,
  );
  assert.equal(
    (result.html.match(/data-component-role="tip"/g) || []).length,
    1,
  );
  assert.equal((result.html.match(/<ul>/g) || []).length, 1);
  assert.match(result.html, /journal-simple-table/);
  assert.match(result.html, /data-component-role="closing"/);
});

test("standalone export is local responsive HTML5", () => {
  const html = template.standaloneDocument({
    title: "青岚湖半日游",
    html: "<h1>青岚湖半日游</h1><p>正文</p>",
  });
  assert.match(html, /^<!doctype html>/);
  assert.match(html, /<html lang="zh-CN">/);
  assert.match(html, /name="viewport"/);
  assert.match(html, /class="journal-document"/);
  assert.match(
    html,
    /<main class="journal-document" data-theme="html-note"><h1>/,
  );
  assert.match(html, /@media \(max-width: 560px\)/);
  assert.match(html, /@media print/);
  assert.match(html, /prefers-reduced-motion/);
  assert.doesNotMatch(html, /https?:\/\//);
});

test("standalone preview includes per-post Polish CSS", () => {
  const html = template.standaloneDocument({
    title: "Polish preview",
    html: '<p data-polish-id="xy-abc">Styled</p>',
    extraCss:
      '.journal-document [data-polish-id="xy-abc"] { font-size: 22px; }',
  });

  assert.match(
    html,
    /\.journal-document \[data-polish-id="xy-abc"\] \{ font-size: 22px; \}/,
  );
});

test("offers restrained style variants on one stable document structure", () => {
  assert.deepEqual(
    Array.from(template.styleVariants, (item) => item.id),
    [
      "editorial",
      "quiet",
      "rose",
      "dusk",
      "ink",
      "mint",
      "newsprint",
      "paper",
      "littleh-long-journal",
      "littleh-travel-story",
      "app-daily-leaf",
      "app-roadbook",
      "sakura-daybook",
      "fused-journal",
      "sakura-fusion-v2",
    ],
  );
  const editorial = template.cssForStyle("editorial");
  const quiet = template.cssForStyle("quiet");
  const dusk = template.cssForStyle("dusk");
  assert.equal(editorial, template.css);
  assert.notEqual(quiet, editorial);
  assert.match(quiet, /--xy-paper: #fdfdfc/);
  assert.match(dusk, /--xy-paper: #2c282b/);
  assert.match(
    template.standaloneDocument({ styleId: "quiet" }),
    /--xy-paper: #fdfdfc/,
  );
});

test("keeps original Little H CSS and appends reading typography overrides", () => {
  const id = "littleh-long-journal";
  const variant = template.styleVariants.find((item) => item.id === id);
  assert.equal(variant.pageTemplate, true);
  assert.ok(template.pageCssForStyle(id).startsWith(variant.css));
  assert.match(
    template.pageCssForStyle(id),
    /--fs-body:calc\(var\(--reading-base-font-size,20px\)/,
  );
  assert.match(template.pageCssForStyle(id), /font-size:var\(--fs-body\)!important/);
  assert.notEqual(template.pageCssForStyle(id), template.cssForStyle(id));

  const document = template.standaloneDocument({
    styleId: id,
    pageTemplate: true,
    background: "#f3ede8",
    html: '<div class="xy-littleh-page"><header class="cover">原始封面</header></div>',
  });
  assert.match(document, /\.xy-littleh-page \.cover/);
  assert.match(
    document,
    /\.journal-document \.xy-littleh-page \.ph\{position:relative;cursor:pointer\}/,
  );
  assert.doesNotMatch(document, /:has\(/);
  assert.match(document, /body\{background:#f3ede8/);
  assert.match(document, /--reading-base-font-size/);
});

test("registers Daily Leaf, Roadbook and Sakura Daybook page styles", () => {
  for (const id of ["app-daily-leaf", "app-roadbook", "sakura-daybook"]) {
    const variant = template.styleVariants.find((item) => item.id === id);
    assert.ok(variant);
    assert.equal(variant.pageTemplate, true);
    assert.equal(template.pageCssForStyle(id), variant.css);
    if (id !== "sakura-daybook") {
      assert.match(variant.css, /\.xy-littleh-page[^{]*\.app-page/);
    }
  }
  assert.match(
    template.pageCssForStyle("sakura-daybook"),
    /\.xy-sakura-daybook/,
  );
});
