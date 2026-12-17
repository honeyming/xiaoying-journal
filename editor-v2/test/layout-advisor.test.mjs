import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL(
    "../../src/main/assets/journal-layout-advisor.js",
    import.meta.url,
  ),
  "utf8",
);
const browser = {};
runInNewContext(source, { window: browser });
const advisor = browser.XiaoyingArticleLayout;

test("recommends a compact social layout for photo-heavy short notes", () => {
  const result = advisor.recommendHtml(
    "<h1>今天</h1><p>周末散步。</p><img><img><img>",
  );

  assert.equal(result.preset, "xiaohongshu-card");
  assert.equal(result.profile.images, 3);
});

test("recommends Quiet Book for long structured reading", () => {
  const paragraph = `<p>${"很长的正文内容。".repeat(120)}</p>`;
  const result = advisor.recommendHtml(
    `<h1>长文</h1>${paragraph}<h2>一节</h2>${paragraph}` +
      `<h2>二节</h2>${paragraph}<h2>三节</h2>${paragraph}`,
  );

  assert.equal(result.preset, "quiet-book");
  assert.equal(result.label, "Quiet Book");
});

test("recommends list-oriented Graphite Note", () => {
  const result = advisor.recommendHtml(
    "<h1>步骤</h1><p>记录。</p><ul><li>一</li></ul><ol><li>二</li></ol>",
  );

  assert.equal(result.preset, "graphite-note");
});

test("recommends quote-led Editorial Rose", () => {
  const result = advisor.recommendHtml(
    "<h1>摘录</h1><h2>第一节</h2><blockquote>一</blockquote>" +
      "<blockquote>二</blockquote>",
  );

  assert.equal(result.preset, "editorial-rose");
});

test("falls back to CSS Template for plain prose", () => {
  const result = advisor.recommendHtml("<p>只有一小段普通的话。</p>");

  assert.equal(result.preset, "reading-paper");
  assert.equal(result.label, "CSS Template");
});

test("returns null for an empty article", () => {
  assert.equal(advisor.recommendHtml("<p></p>"), null);
});
