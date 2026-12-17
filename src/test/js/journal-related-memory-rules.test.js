const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");

const context = { window: {} };
vm.runInNewContext(
  fs.readFileSync(
    "src/main/assets/journal-related-memory-rules.js",
    "utf8",
  ),
  context,
);
const rules = context.window.XiaoyingRelatedMemoryRules;
const now = Date.UTC(2026, 11, 6);

function storage(initial) {
  const values = new Map(initial ? [[rules.feedbackKey, initial]] : []);
  return {
    getItem(key) {
      return values.get(key) ?? null;
    },
    setItem(key, value) {
      values.set(key, value);
    },
    read() {
      return values.get(rules.feedbackKey);
    },
  };
}

const recent = now - 2 * 24 * 60 * 60 * 1000;
const stale = now - 200 * 24 * 60 * 60 * 1000;
const source = storage(JSON.stringify({
  recent,
  stale,
}));
assert.equal(
  JSON.stringify(rules.loadFeedback(source, now)),
  JSON.stringify({ recent }),
);

const target = storage();
rules.saveFeedback(
  target,
  Object.fromEntries(
    Array.from({ length: 505 }, (_, index) => [`key-${index}`, index]),
  ),
);
assert.equal(Object.keys(JSON.parse(target.read())).length, 500);
assert.equal(rules.pairKey("entry-1", "entry-2"), "entry-1|entry-2");

const cards = [
  { offsetLeft: 0, offsetWidth: 300 },
  { offsetLeft: 308, offsetWidth: 300 },
  { offsetLeft: 616, offsetWidth: 300 },
];
assert.equal(rules.nearestCardIndex(cards, 0, 300), 0);
assert.equal(rules.nearestCardIndex(cards, 308, 300), 1);
assert.equal(rules.nearestCardIndex(cards, 616, 300), 2);
