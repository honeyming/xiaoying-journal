const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");

const context = { window: {} };
vm.runInNewContext(
  fs.readFileSync("src/main/assets/journal-timeline-rules.js", "utf8"),
  context,
);
const rules = context.window.XiaoyingTimelineRules;

const entries = [
  {
    id: "older",
    local_date: "2026-12-06",
    created_at_utc: "2026-12-06T01:00:00Z",
  },
  {
    id: "newer",
    local_date: "2026-12-06",
    created_at_utc: "2026-12-06T03:00:00Z",
  },
  {
    id: "pinned",
    local_date: "2026-12-05",
    created_at_utc: "2026-12-05T02:00:00Z",
    is_pinned: true,
  },
  {
    id: "undated",
    created_at_utc: "2026-12-07T00:00:00Z",
  },
];

assert.deepEqual(
  Array.from(rules.sortEntries(entries, "newest"), (item) => item.id),
  ["pinned", "undated", "newer", "older"],
);
assert.deepEqual(
  Array.from(rules.sortEntries(entries, "oldest"), (item) => item.id),
  ["pinned", "older", "newer", "undated"],
);
assert.equal(rules.latestByDate(entries)["2026-12-06"].id, "newer");
assert.equal(
  rules.latestByDate(
    [
      { id: "top", local_date: "2026-12-06" },
      { id: "lower", local_date: "2026-12-06" },
    ],
    "newest",
  )["2026-12-06"].id,
  "top",
);
assert.equal(
  rules.latestByDate(
    [
      { id: "top", local_date: "2026-12-06" },
      { id: "lower", local_date: "2026-12-06" },
    ],
    "oldest",
  )["2026-12-06"].id,
  "lower",
);
assert.equal(
  rules.latestByDate(
    [
      {
        id: "later",
        local_date: "2026-12-06",
        created_at_utc: "2026-12-06T09:48:24Z",
      },
      {
        id: "earlier",
        local_date: "2026-12-06",
        created_at_utc: "2026-12-06T06:12:00Z",
      },
    ],
    "oldest",
  )["2026-12-06"].id,
  "later",
);
assert.equal(
  rules.latestByDate(
    [
      {
        id: "video-caption",
        local_date: "2026-12-13",
        body: "冬日骑行",
      },
      {
        id: "written-note",
        local_date: "2026-12-13",
        body: "周日下午沿青岚湖骑行，记录一路的冬日风景。",
      },
    ],
    "newest",
    12,
  )["2026-12-13"].id,
  "written-note",
);
assert.equal(
  Object.prototype.hasOwnProperty.call(
    rules.latestByDate(entries),
    "",
  ),
  false,
);
