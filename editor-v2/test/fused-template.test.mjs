import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL("../../src/main/assets/journal-fused-template.js", import.meta.url),
  "utf8",
);
const browser = {};
runInNewContext(source, { window: browser });
const fused = browser.XiaoyingFusedTemplate;

test("blank template opens as a rich subtractable Sakura Fusion showcase", () => {
  const html = fused.blankHtml({ title: "", date: "2026.12.12" });
  assert.match(html, /data-fused-block="title"/);
  assert.match(html, /data-fused-role="contents"/);
  assert.match(html, /data-fused-role="stats"/);
  assert.match(html, /data-fused-dropcap="true"/);
  assert.match(html, /data-media-preset="polaroids"/);
  assert.match(html, /data-media-preset="collage"/);
  assert.match(html, /data-fused-role="quote"/);
  assert.match(html, /data-fused-role="brace-note"/);
  assert.match(html, /data-fused-role="thumb-note"/);
  assert.match(html, /data-fused-role="dashed-frame"/);
  assert.match(html, /data-fused-role="arrow-note"/);
  assert.match(html, /data-fused-role="dialogue"/);
  assert.match(html, /data-fused-role="timeline"/);
  assert.match(html, /data-fused-role="route"/);
  assert.match(html, /data-fused-role="details"/);
  assert.match(html, /data-fused-role="callout"/);
  assert.match(html, /data-fused-role="ornament"/);
  assert.match(html, /class="sakura-divider"/);
  assert.match(html, /class="xy-fused-placeholder"/);
  assert.equal((html.match(/data-fused-block=/g) || []).length, 17);
  assert.doesNotMatch(html, /写下今天的标题/);
  assert.doesNotMatch(html, /向东，沿湖慢行/);
});

test("empty adaptation opens the rich showcase while real posts stay source-driven", () => {
  const empty = fused.adapt("", {});
  assert.equal((empty.match(/data-fused-block=/g) || []).length, 17);
  assert.match(empty, /data-fused-role="timeline"/);

  const real = fused.adapt(
    "<h1>潮白河半日游</h1><p>风停了，去河边把冬天看了一遍。</p>",
    {},
  );
  assert.match(real, /潮白河半日游/);
  assert.doesNotMatch(real, /折多山|稻城|红灯牌收音机/);
});

test("reapplying Sakura Fusion preserves existing rich modules", () => {
  const rich = fused.blankHtml({});
  const kept = fused.adapt(rich, {});
  assert.equal((kept.match(/data-fused-block=/g) || []).length, 17);
  assert.match(kept, /data-fused-role="stats"/);
  assert.match(kept, /data-fused-role="timeline"/);
  assert.match(kept, /data-fused-role="dialogue"/);
  assert.match(kept, /data-fused-role="route"/);
});

test("adapts only source facts and removes date/signature/footer boilerplate", () => {
  const sourcePost =
    "<h1>青岚湖半日游</h1>" +
    "<p>风停了，去河边把冬天看了一遍。</p>" +
    "<p>从柳岸小区出发，沿湖滨路向北。</p>" +
    '<img src="file:///river.jpg" data-attachment-id="photo-1">';
  const html = fused.adapt(sourcePost, {});
  assert.match(html, /青岚湖半日游/);
  assert.match(html, /photo-1/);
  assert.doesNotMatch(html, /2026\.04\.11/);
  assert.doesNotMatch(html, />小樱</);
  assert.doesNotMatch(html, /有些事现在不记/);
});

test("repairs a fused page that was flattened to one body block", () => {
  const degraded =
    '<div class="xy-littleh-page xy-fused-page" data-fused-page="true">' +
    '<div class="wrap"><div data-fused-block="body-1" data-fused-role="body">' +
    "<p>青岚湖半日游</p><p>深冬里的一次骑行。</p><p>Contents</p>" +
    "<p>出发</p><p>河边</p><p>今天沿着湖滨路向北骑行，河道结冰，残雪还没有融化。</p>" +
    '</div><img data-attachment-id="photo-1"></div></div>';
  const repaired = fused.repair(degraded, {});
  assert.match(repaired, /data-fused-role="title"/);
  assert.match(repaired, /<h1>青岚湖半日游<\/h1>/);
  assert.match(repaired, /data-fused-role="lead">深冬里的一次骑行/);
  assert.match(repaired, /data-fused-role="contents"/);
  assert.match(repaired, /出发/);
  assert.match(repaired, /河边/);
  assert.match(repaired, /data-attachment-id="photo-1"/);
  assert.match(repaired, /data-fused-dropcap="true"/);
  assert.equal(fused.repair(repaired, {}), repaired);
});

test("keeps a valid titleless fused page with two paragraphs unchanged", () => {
  const adapted = fused.adapt(
    "<p>第一段保留。</p><p>第二段也要保留。</p>",
    {},
  );
  const repaired = fused.repair(adapted, {});
  assert.equal(repaired, adapted);
  assert.equal((repaired.match(/第一段保留/g) || []).length, 1);
  assert.equal((repaired.match(/第二段也要保留/g) || []).length, 1);
});

test("adds conditional modules only with supporting content", () => {
  const html = fused.adapt(
    "<h1>路线</h1>" +
      "<h2>出发</h2><p>到柳岸小区。</p>" +
      "<h2>河边</h2><p>到达青岚湖。</p>" +
      '<figure><img data-attachment-id="a"><img data-attachment-id="b"><img data-attachment-id="c"></figure>' +
      "<p>我说：雪太大，回吧。</p><p>她说：慢一点。</p>",
    {},
  );
  assert.match(html, /data-fused-role="contents"/);
  assert.match(html, /data-media-preset="polaroids"/);
  assert.match(html, /data-fused-role="dialogue"/);
});

test("keeps grounded summary, contents, headings, quote and drop cap together", () => {
  const summary = "清晨七点出发，十点到家，沿河走了十二公里。";
  const quote = "冬天的河面让人安静，像把一周的嘈杂都收走了。";
  const html = fused.adapt(
    "<h1>周末河边慢跑</h1>" +
      `<p data-component-role="summary">${summary}</p>` +
      '<ul data-component-role="contents"><li>出发</li><li>回程</li></ul>' +
      "<h2>出发</h2><p>清晨七点从家里出发。</p>" +
      "<h2>回程</h2><p>十点到家，一共十二公里。</p>" +
      `<blockquote data-component-role="quote"><p>${quote}</p></blockquote>`,
    {},
  );

  assert.match(
    html,
    new RegExp(`data-fused-role="lead">${summary}`),
  );
  assert.match(html, /data-fused-role="contents"[\s\S]*出发[\s\S]*回程/);
  assert.match(html, /<h2[^>]*>出发<\/h2>/);
  assert.match(html, /<h2[^>]*>回程<\/h2>/);
  assert.equal((html.match(/冬天的河面让人安静/g) || []).length, 1);
  assert.match(html, /data-fused-role="quote"/);
  assert.match(html, /data-fused-dropcap="true"/);
});

test("keeps realistic portrait accessories when adapting to fused layout", () => {
  const portrait =
    '<div data-journal-accessory="portrait" data-accessory-variant="reading" ' +
    'class="journal-app-accessory xy-app-accessory">' +
    '<svg viewBox="0 0 384 384" style="display:block;width:100%;height:auto;margin:0 auto">' +
    '<path d="M0 0L384 384"></path><path d="M384 0L0 384"></path>' +
    "</svg></div>";
  const html = fused.adapt(
    "<h1>阅读一刻</h1><p>把这一页慢慢读完。</p>" + portrait,
    {},
  );

  assert.match(html, /data-fused-block="portrait-1"/);
  assert.match(html, /data-fused-role="accessory"/);
  assert.match(html, /data-journal-accessory="portrait"/);
  assert.match(html, /data-accessory-variant="reading"/);
  assert.equal((html.match(/<path\b/g) || []).length >= 2, true);
  assert.match(html, /把这一页慢慢读完/);
});

test("keeps cursor-placed inline portraits inside their paragraph", () => {
  const inlinePortrait =
    '<span data-journal-accessory="portrait" ' +
    'data-accessory-variant="custom-inline" ' +
    'data-accessory-size="signature" data-accessory-align="inline" ' +
    'class="journal-app-accessory xy-app-accessory">' +
    '<svg viewBox="0 0 384 384"><path d="M0 0L20 20"></path></svg>' +
    "</span>";
  const html = fused.adapt(
    "<h1>插画一刻</h1><p>把这一页" +
      inlinePortrait +
      "慢慢读完。</p>",
    {},
  );

  assert.equal(
    (html.match(/data-journal-accessory="portrait"/g) || []).length,
    1,
  );
  assert.doesNotMatch(html, /data-fused-block="portrait-1"/);
  assert.match(html, /data-accessory-align="inline"/);
  assert.match(html, /把这一页/);
  assert.match(html, /慢慢读完/);
});

test("supports all narrative layouts", () => {
  assert.match(
    fused.narrativeHtml("quote", "一句话"),
    /data-fused-role="quote"/,
  );
  assert.match(
    fused.narrativeHtml("brace", "一句话"),
    /data-fused-role="brace-note"/,
  );
  assert.match(
    fused.narrativeHtml("thumb", "一句话"),
    /data-fused-role="thumb-note"/,
  );
  assert.doesNotMatch(
    fused.narrativeHtml("quote", "一句话"),
    /data-media-item/,
  );
});

test("keeps the rich showcase clean and strips editor-only prompts before save", () => {
  const blank = fused.blankHtml({});
  assert.doesNotMatch(blank, /data-editor-placeholder/);
  const withPrompt =
    '<div data-editor-placeholder="true"><p>Prompt only</p></div>' +
    '<div data-fused-block="body-1"><p>Keep this</p></div>';
  const clean = fused.stripEditorOnly(withPrompt);
  assert.doesNotMatch(clean, /Prompt only|data-editor-placeholder/);
  assert.match(clean, /Keep this/);
});

test("ends fused posts with the three-sakura divider", () => {
  const html = fused.blankHtml({ title: "Long story" });
  assert.match(html, /class="sakura-divider"/);
  assert.match(html, /color:var\(--fj-accent,var\(--pink,#a5534f\)\)/);
  assert.match(html, /<svg viewBox="0 0 120 26"/);
  assert.equal((html.match(/<path\b/g) || []).length, 15);
  assert.match(fused.pageCss(), /data-fused-role='end'].*sakura-divider/);
});

test("upgrades the legacy end mark without changing the post body", () => {
  const legacy =
    '<div class="xy-fused-page" data-fused-page="true">' +
    "<p>正文保持不变</p>" +
    '<footer data-fused-role="end" aria-label="End">' +
    '<i></i><b aria-hidden="true"></b><i></i></footer></div>';
  const upgraded = fused.normalizeEndMarks(legacy);
  assert.match(upgraded, /正文保持不变/);
  assert.match(upgraded, /class="sakura-divider"/);
  assert.equal((upgraded.match(/<path\b/g) || []).length, 15);
});

test("page CSS exposes compact template variables", () => {
  const css = fused.pageCss();
  assert.match(css, /--fj-body-size:calc\(var\(--reading-base-font-size,20px\)/);
  assert.match(css, /--fj-body-leading:var\(--reading-line-height,1\.68\)/);
  assert.match(css, /--fj-para-gap:var\(--paragraph-gap,10px\)/);
  assert.match(css, /background:transparent/);
  assert.match(css, /font-family:var\(--reading-font-family,inherit\)/);
});

test("media preset changes preserve attachment order", () => {
  const html = fused.adapt(
    "<h1>照片</h1>" +
      "<p>三张照片。</p>" +
      '<figure><img data-attachment-id="a"><img data-attachment-id="b"><img data-attachment-id="c"></figure>',
    {},
  );
  const changed = fused.setMediaPreset(html, "filmstrip");
  assert.match(changed, /data-media-preset="filmstrip"/);
  assert.deepEqual(
    Array.from(changed.matchAll(/data-attachment-id="([^"]+)"/g), (m) => m[1]),
    ["a", "b", "c"],
  );
});

test("element builder keeps narrative variants free of template copy", () => {
  assert.match(
    fused.elementHtml("quote", "Only this text"),
    /Only this text/,
  );
  assert.doesNotMatch(
    fused.elementHtml("quote", "Only this text"),
    /data-media-item/,
  );
  assert.match(
    fused.elementHtml("brace", "Only this text"),
    /data-fused-role="brace-note"/,
  );
  assert.match(
    fused.elementHtml("thumb", "Only this text", "photo-1"),
    /data-media-item="photo-1"/,
  );
});

test("does not invent a placeholder title for an untitled post", () => {
  const html = fused.adapt("<p>只有正文，没有标题。</p>", {});
  assert.doesNotMatch(html, /未命名随记/);
  assert.doesNotMatch(html, /data-fused-role="title"/);
});
