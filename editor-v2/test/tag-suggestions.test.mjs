import assert from "node:assert/strict";
import test from "node:test";

import { suggestTags } from "../src/tag-suggestions.mjs";

test("suggests at most three existing vocabulary tags from post text", () => {
  const suggestions = suggestTags(
    "今天骑行去了青岚湖，回来继续 Coding。青岚湖的风很好。",
    [
      { tag: "骑行", count: 8 },
      { tag: "青岚湖", count: 4 },
      { tag: "Coding", count: 12 },
      { tag: "美食", count: 20 },
    ],
  );

  assert.deepEqual(
    [...suggestions].sort(),
    ["Coding", "青岚湖", "骑行"].sort(),
  );
});

test("filters tags already attached and unrelated vocabulary", () => {
  const suggestions = suggestTags(
    "下午去青岚湖散步",
    ["青岚湖", "散步", "工作"],
    { exclude: ["青岚湖"], limit: 2 },
  );

  assert.deepEqual(suggestions, ["散步"]);
});

test("never invents tags outside the supplied vocabulary", () => {
  assert.deepEqual(
    suggestTags("雨天在医院值班", ["骑行", "青岚湖"]),
    [],
  );
});
