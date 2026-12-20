import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL(
    "../../src/main/assets/journal-expression-style.js",
    import.meta.url,
  ),
  "utf8",
);

function memoryStorage() {
  const data = new Map();
  return {
    getItem(key) {
      return data.has(key) ? data.get(key) : null;
    },
    setItem(key, value) {
      data.set(key, String(value));
    },
  };
}

test("learns expression preferences only from explicit decisions and can forget them", () => {
  const browser = { localStorage: memoryStorage() };
  runInNewContext(source, { window: browser });
  const style = browser.XiaoyingExpressionStyle;
  const initial = JSON.parse(JSON.stringify(style.summary()));
  assert.equal(initial.samples, 0);
  assert.equal(style.guidance(), "");

  style.recordDecision({
    outcome: "accepted",
    styleId: "playful",
    beforeHtml: "<p>风起。</p>",
    afterHtml: "<p>风停了！我笑了。走吧。</p>",
    operations: [
      { op: "insert_component", component: "timeline" },
      { op: "insert_component", component: "budget" },
    ],
  });
  style.recordDecision({
    outcome: "rejected",
    styleId: "tender",
    beforeHtml: "<p>风起。</p>",
    afterHtml: "",
    operations: [
      { op: "insert_component", component: "fold" },
      { op: "insert_component", component: "fold" },
      {
        op: "replace_text",
        text: "在这个快节奏的时代，不禁让人流连忘返。",
      },
    ],
  });
  style.recordDecision({
    outcome: "accepted",
    operations: [],
    titleText: "风停以后？",
  });

  const learned = JSON.parse(JSON.stringify(style.summary()));
  assert.equal(learned.samples, 3);
  assert.equal(learned.accepted, 2);
  assert.equal(learned.rejected, 1);
  assert.deepEqual(learned.preferredModules.slice(0, 2), [
    "timeline",
    "budget",
  ]);
  assert.deepEqual(learned.avoidedModules, ["fold"]);
  assert.deepEqual(learned.avoidedCliches, [
    "在这个快节奏的时代",
    "不禁让人",
    "流连忘返",
  ]);
  assert.equal(learned.styles.playful.accepted, 1);
  assert.equal(learned.styles.tender.rejected, 1);
  assert.equal(learned.title.samples, 1);
  assert.equal(learned.title.conciseRatio, 1);
  assert.equal(learned.title.questionRatio, 1);
  assert.equal(learned.title.lyricalRatio, 1);

  const guidance = style.guidance();
  assert.match(guidance, /只来自用户明确的 Apply \/ Cancel 选择/);
  assert.match(guidance, /句子偏短/);
  assert.match(guidance, /少量俏皮幽默/);
  assert.match(guidance, /playful \+1/);
  assert.match(guidance, /常用模块：时间线、花费/);
  assert.match(guidance, /少用模块：折叠补充/);
  assert.match(guidance, /避用套话：在这个快节奏的时代/);
  assert.match(guidance, /标题偏简洁/);
  assert.match(guidance, /自然问句/);
  assert.match(guidance, /画面感/);

  style.forget();
  const forgotten = JSON.parse(JSON.stringify(style.summary()));
  assert.equal(forgotten.samples, 0);
  assert.equal(style.guidance(), "");
});
