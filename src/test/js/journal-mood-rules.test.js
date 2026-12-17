const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");

const context = { window: {} };
vm.runInNewContext(
  fs.readFileSync("src/main/assets/journal-mood-rules.js", "utf8"),
  context,
);
const rules = context.window.XiaoyingMoodRules;

function at(year, month, day, hour, minute) {
  return new Date(year, month - 1, day, hour, minute, 0, 0).getTime();
}

function checkin(id, value, recordedAt, overrides = {}) {
  const date = new Date(recordedAt);
  return {
    id,
    value,
    local_date:
      `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-` +
      String(date.getDate()).padStart(2, "0"),
    local_time:
      `${String(date.getHours()).padStart(2, "0")}:` +
      String(date.getMinutes()).padStart(2, "0"),
    slot: "morning",
    note: "",
    recorded_at_ms: recordedAt,
    ...overrides,
  };
}

const earlyToday = at(2026, 12, 18, 1, 28);
assert.equal(rules.localDateKey(new Date(earlyToday)), "2026-12-18");

const legacyEarly = checkin("legacy-early", 1, earlyToday, {
  local_date: "2026-12-17",
  local_time: "01:28",
  slot: "bedtime",
});
const canonical = rules.canonicalItem(legacyEarly);
assert.equal(canonical.local_date, "2026-12-18");
assert.equal(canonical.local_time, "01:28");
assert.equal(canonical.slot, "bedtime");

const items = [
  checkin("d16-a", 1, at(2026, 12, 16, 8, 0)),
  checkin("d16-b", -1, at(2026, 12, 16, 12, 0)),
  checkin("d17-a", -2, at(2026, 12, 17, 8, 0)),
  checkin("d17-b", 1, at(2026, 12, 17, 18, 0)),
  legacyEarly,
  checkin("today-b", 2, at(2026, 12, 18, 8, 0)),
];

const trend = rules.buildTrendModel(items, at(2026, 12, 18, 9, 30), 3);
assert.equal(trend.days, 3);
assert.deepEqual(
  Array.from(trend.lanes, (lane) => lane.dateKey),
  ["2026-12-16", "2026-12-17", "2026-12-18"],
);
assert.deepEqual(
  Array.from(trend.lanes, (lane) => lane.labelEn),
  ["2 days ago", "Yesterday", "Today"],
);
assert.deepEqual(
  Array.from(trend.lanes, (lane) =>
    Array.from(lane.points, (point) => point.id),
  ),
  [
    ["d16-a", "d16-b"],
    ["d17-a", "d17-b"],
    ["legacy-early", "today-b"],
  ],
);
assert.deepEqual(
  Array.from(trend.lanes[0].points, (point) => point.value),
  [1, -1],
);
assert.equal(trend.lanes[1].raw, -0.5);
assert.equal(trend.lanes[2].points[0].progress, (1 * 60 + 28) / 1440);
assert.equal(rules.relativeDayLabel("2026-12-16", "2026-12-18"), "2 days ago");
assert.equal(rules.relativeDayLabel("2026-12-17", "2026-12-18"), "Yesterday");
assert.equal(rules.relativeDayLabel("2026-12-18", "2026-12-18"), "Today");

const earlyDay = rules.buildTodayModel(
  [legacyEarly, checkin("today-later", -1, at(2026, 12, 18, 5, 17))],
  at(2026, 12, 18, 2, 0),
);
assert.equal(earlyDay.dateKey, "2026-12-18");
assert.equal(earlyDay.currentSlot, "bedtime");
assert.deepEqual(
  Array.from(earlyDay.events, (event) => event.id),
  ["legacy-early", "today-later"],
);

console.log("journal-mood-rules.test.js passed");
