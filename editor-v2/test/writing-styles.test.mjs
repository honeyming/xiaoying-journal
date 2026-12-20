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
    assert.match(wholePost, new RegExp(style.name));
    assert.match(wholePost, /保留原意、观点、作者声音/);
    assert.match(wholePost, /人名、地名、日期、时间、数字/);
    assert.match(wholePost, /不得编造经历、对话、地点或数据/);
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
