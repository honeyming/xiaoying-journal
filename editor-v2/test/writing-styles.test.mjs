import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL(
    "../../src/main/assets/journal-writing-styles.js",
    import.meta.url,
  ),
  "utf8",
);
const browser = {};
runInNewContext(source, { window: browser });
const styles = browser.XiaoyingWritingStyles;
const styleList = JSON.parse(JSON.stringify(styles.list()));

test("offers seven restrained polish styles in the approved order", () => {
  assert.deepEqual(
    styleList.map((style) => [style.id, style.name]),
    [
      ["natural", "自然顺稿"],
      ["tender", "温柔细腻"],
      ["playful", "俏皮一点"],
      ["concise", "克制简洁"],
      ["deepen", "深化思考"],
      ["travel", "更像游记"],
      ["diary", "更像日记"],
    ],
  );
  assert.equal(
    new Set(styleList.map((style) => style.instruction)).size,
    styles.list().length,
  );
});

test("builds style-aware selection and whole-post polish prompts", () => {
  for (const style of styleList) {
    const wholePost = styles.prompt(style.id, "document");
    const selection = styles.prompt(style.id, "selection");
    assert.match(wholePost, /rewrite the whole post \/ polish the whole post/);
    assert.match(wholePost, /replace_text/);
    assert.match(wholePost, /每一个可润色的 paragraph、heading、blockquote/);
    assert.match(wholePost, /从首字到末字的完整润色结果/);
    assert.match(wholePost, /不得遗漏、重复、合并、拆分、清空或删除任何块/);
    assert.match(wholePost, new RegExp(style.name));
    assert.match(wholePost, /保留原意、观点、作者声音/);
    assert.match(wholePost, /人名、地名、日期、时间、数字/);
    assert.match(wholePost, /不得编造经历、对话、地点或数据/);
    assert.match(wholePost, /可以充实表达层/);
    assert.match(wholePost, /比喻、拟人、通感、光影、声音、质感/);
    assert.match(wholePost, /原文和作者本轮补充都没有飞机、人物、动物或建筑/);
    assert.match(wholePost, /每个正文段落都必须有实际措辞变化/);
    assert.match(wholePost, /作者在本轮消息中明确给出了见闻、对象、动作或画面/);
    assert.match(wholePost, /去 AI 味是硬约束/);
    assert.match(wholePost, /不要总分总、首先其次最后、三连排比/);
    assert.match(wholePost, /一整段最多一处新鲜意象/);
    assert.match(wholePost, /会观察、会讲故事的同行者/);
    assert.match(wholePost, /有一点自嘲或轻描淡写的喜感/);
    assert.match(wholePost, /作者的声音永远排在文采前面/);
    assert.match(wholePost, /不能突然变成散文家或公众号写手/);
    assert.match(selection, /只润色本轮 selection/);
    assert.match(selection, new RegExp(style.name));
    assert.doesNotMatch(selection, /rewrite the whole post/);
  }
  assert.match(
    styles.prompt("playful", "selection"),
    /不要网络烂梗、表情堆砌或强行抖机灵/,
  );
  assert.equal(styles.prompt("missing", "selection"), "");
  assert.equal(styles.byId("missing"), null);
});

test("lets travel and gentle styles enrich imagery without inventing objects", () => {
  const travel = styles.byId("travel").instruction;
  const gentle = styles.byId("tender").instruction;
  assert.match(travel, /山色、云烟、风、路与铁轨/);
  assert.match(travel, /路边家狗撒欢、公鸡横穿、麻雀群突然惊飞/);
  assert.match(travel, /作者本轮明确补充的见闻/);
  assert.match(travel, /除作者本轮补充外，不凭空添加航班、车辆、人物、动物、事件/);
  assert.match(gentle, /光影、气温、声音、质感/);
  assert.match(gentle, /除作者本轮明确补充的见闻、对象或细节外，不虚构经历、人物、地点、航班、车辆/);
  const wholePost = styles.prompt("travel", "document");
  assert.match(wholePost, /三两只家狗在路边撒欢/);
  assert.match(wholePost, /群雀在最后一刻轰然飞走/);
  assert.match(wholePost, /属于已授权素材/);
  assert.match(wholePost, /作者没有给出且原文也没有的动物、险情/);
});
