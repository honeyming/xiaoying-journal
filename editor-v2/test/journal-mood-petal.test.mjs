import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import vm from "node:vm";

const source = await readFile(
  new URL("../../src/main/assets/journal-mood-petal.js", import.meta.url),
  "utf8",
);
const sandbox = { window: {} };
vm.runInNewContext(source, sandbox, {
  filename: "journal-mood-petal.js",
});
const petal = sandbox.window.XiaoyingMoodPetal;

test("uses Hermes' compact peony tag32 proportions", () => {
  assert.equal(petal.tag32.style, "peony");
  assert.equal(petal.tag32.height, 32);
  assert.equal(petal.tag32.fontSize, 12);
  assert.equal(petal.tag32.padX, 15);
  assert.equal(petal.tag32.letterSpacing, 0.04);
});

test("expands the whole petal to match the actual note width", () => {
  const one = petal.layout("雨");
  const three = petal.layout("慢慢来");
  const five = petal.layout("今天很好呀");
  const eight = petal.layout("夜色温柔晚风很轻");
  assert.ok(one.width < three.width);
  assert.ok(three.width < five.width);
  assert.ok(five.width < eight.width);
  assert.equal(one.height, 32);
  assert.equal(eight.width, 132);
  assert.equal(eight.lobes, 7);
});

test("regenerates a smooth closed contour instead of stretching a bitmap", () => {
  const layout = petal.layout("今天很好呀");
  assert.match(layout.outer, /^M .+ Z$/);
  assert.match(layout.inner, /^M .+ Z$/);
  assert.equal((layout.outer.match(/ C /g) || []).length, 72);
  assert.equal((layout.inner.match(/ C /g) || []).length, 72);
  assert.notEqual(layout.outer, layout.inner);
  assert.doesNotMatch(layout.outer, /NaN|undefined|Infinity/);
  assert.doesNotMatch(layout.inner, /NaN|undefined|Infinity/);
  assert.equal(layout.paper, "#FFFDFC");
});

test("clamps oversized legacy notes without changing the petal rhythm", () => {
  const layout = petal.layout("这是一条以前保存的很长很长的旧心情便签", {
    maxWidth: 146,
  });
  assert.equal(layout.width, 146);
  assert.equal(layout.height, 32);
  assert.equal(layout.lines, 1);
  assert.equal(layout.lobes, 7);
  assert.equal(petal.geometry(146, 32), petal.geometry(146, 32));
});

test("wraps long English notes into a taller petal instead of truncating them", () => {
  const short = petal.layout("grateful", { maxWidth: 132 });
  assert.equal(short.lines, 1);
  assert.equal(short.height, 32);
  const long = petal.layout(
    "grateful but a little tired and still hopeful about tomorrow",
    { maxWidth: 132 },
  );
  assert.equal(long.width, 132);
  assert.ok(long.lines > 1);
  assert.ok(long.height > 32);
  assert.equal((long.outer.match(/ C /g) || []).length, 72);
  assert.doesNotMatch(long.outer, /NaN|undefined|Infinity/);
});

test("limits Chinese notes to eight characters but keeps English phrases", () => {
  assert.equal(petal.noteLimits.chinese, 8);
  assert.equal(petal.noteLimits.english, 160);
  assert.equal(
    petal.normalizeNote("夜色温柔晚风很轻很舒服"),
    "夜色温柔晚风很轻",
  );
  assert.equal(
    petal.normalizeNote("I feel grateful today"),
    "I feel grateful today",
  );
  assert.equal(petal.clampNoteInput("hello "), "hello ");
  assert.equal(
    petal.normalizeNote("今天 grateful"),
    "今天 grate",
  );
  const longEnglish = "word ".repeat(40);
  assert.equal(petal.clampNoteInput(longEnglish).length, 160);
});
