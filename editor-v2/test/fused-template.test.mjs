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

test("fused draft acts as a flexible composer for semantic elements", () => {
  const post =
    "<h1>潮白河半日骑行</h1>"+
    "<p>风停了，沿右堤路慢慢向北。</p>"+
    '<p data-component-role="summary">从渠阳新苑出发，午后到潮白河边折返。</p>'+
    '<ol data-component-role="timeline"><li><p>12:30 穿好护具出发</p></li><li><p>13:10 到达河边</p></li></ol>'+
    '<ul data-component-role="checklist"><li><p>带了手套和热茶</p></li></ul>'+
    '<details data-component-role="fold"><summary>路况补充</summary><p>桥下有薄冰，提前减速。</p></details>'+
    "<p>回到家时，天色刚刚暗下来。</p>";
  const html = fused.adapt(post, {});
  for (const role of ["summary", "timeline", "checklist", "fold"]) {
    assert.match(
      html,
      new RegExp(`data-component-role=["']${role}["']`),
    );
  }
  assert.match(html, /12:30 穿好护具出发/);
  assert.match(html, /带了手套和热茶/);
  assert.match(html, /桥下有薄冰，提前减速/);
  assert.match(html, /回到家时，天色刚刚暗下来/);
  assert.match(source, /\[data-component-role='timeline'\]/);
  assert.match(source, /\[data-component-role='checklist'\]/);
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
  assert.equal((html.match(/<path\b[^>]*\bfill="var\(--fj-accent/g) || []).length, 15);
  assert.equal((html.match(/<path\b[^>]*\bopacity="0\.72"/g) || []).length, 5);
  assert.equal((html.match(/<path\b[^>]*\bopacity="0\.42"/g) || []).length, 5);
  assert.doesNotMatch(html, /<g\b|currentColor/);
  assert.match(fused.pageCss(), /data-fused-role='end'].*sakura-divider/);
  assert.doesNotMatch(fused.pageCss(), /currentColor/);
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

test("keeps overflow photos in one horizontally scrollable fused strip", () => {
  const photos = Array.from(
    { length: 9 },
    (_, index) =>
      `<img data-attachment-id="pic-${index + 1}" alt="photo ${index + 1}">`,
  ).join("");
  const html = fused.adapt(
    "<h1>九张照片的骑行</h1><p>一路向北，照片都留在路上。</p>" + photos,
    {},
  );
  assert.equal(
    (html.match(/data-media-preset="polaroids"/g) || []).length,
    1,
  );
  assert.ok(source.includes("[data-media-preset='polaroids']>*,"));
  assert.ok(
    source.includes("[data-media-preset='filmstrip']>*{flex:0 0 30%"),
  );
  for (let index = 1; index <= 9; index += 1) {
    assert.equal(
      (html.match(new RegExp(`data-attachment-id="pic-${index}"`, "g")) || [])
        .length,
      1,
    );
  }
});

test("keeps positioned quote, callout and SVG ornament variants in body order", () => {
  const html = fused.adapt(
    "<h1>冬日骑行</h1>" +
      '<p class="lead" data-component-role="lead">出发时风很冷。</p>' +
      "<p>第一段正文。</p>" +
      '<blockquote data-component-role="quote" data-block-id="quote-1"><p>一路无语，手指脚趾开始抗议。</p></blockquote>' +
      '<blockquote data-component-role="callout" data-block-id="callout-1"><p>每到此处必堵。</p></blockquote>' +
      '<div data-component-role="ornament" data-ornament-variant="petals" data-block-id="orn-1"><div class="sp-svg-ornament" data-svg-ornament="petals"><svg viewBox="0 0 180 56"><path d="M1 1"></path></svg></div></div>' +
      "<p>第二段正文。</p>",
    {},
  );
  const first = html.indexOf("第一段正文");
  const quote = html.indexOf("一路无语");
  const callout = html.indexOf("每到此处必堵");
  const ornament = html.indexOf('data-ornament-variant="petals"');
  const second = html.indexOf("第二段正文");
  assert.ok(
    first < quote && quote < callout && callout < ornament && ornament < second,
  );
  assert.match(html, /data-fused-role="quote"/);
  assert.match(html, /data-component-role="callout"/);
  assert.match(html, /data-ornament-variant="petals"/);
});
