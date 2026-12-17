import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import vm from "node:vm";

const source = await readFile(
  new URL("../../src/main/assets/journal-mood-rules.js", import.meta.url),
  "utf8",
);
const sandbox = { window: {} };
vm.runInNewContext(source, sandbox, { filename: "journal-mood-rules.js" });
const rules = sandbox.window.XiaoyingMoodRules;

function at(hour, minute = 0, day = 17) {
  return new Date(2026, 11, day, hour, minute, 0, 0).getTime();
}

function item(overrides = {}) {
  const recorded = overrides.time || "08:00";
  const [hour, minute] = recorded.split(":").map(Number);
  return {
    id: overrides.id || `mood-${Math.random()}`,
    local_date: overrides.date || "2026-12-17",
    local_time: recorded,
    slot: overrides.slot || "morning",
    value: overrides.value ?? 0,
    recorded_at_ms: overrides.recorded_at_ms || at(hour, minute),
    note: "",
    ...overrides,
  };
}

test("maps five day periods on natural calendar days", () => {
  assert.equal(rules.slotForDate(new Date(at(5, 0))).id, "morning");
  assert.equal(rules.slotForDate(new Date(at(11, 0))).id, "noon");
  assert.equal(rules.slotForDate(new Date(at(14, 0))).id, "afternoon");
  assert.equal(rules.slotForDate(new Date(at(18, 0))).id, "evening");
  assert.equal(rules.slotForDate(new Date(at(22, 30))).id, "bedtime");
  assert.equal(rules.slotForDate(new Date(at(2, 0))).id, "bedtime");
  assert.equal(rules.localDateKey(new Date(at(2, 0, 18))), "2026-12-18");
  assert.equal(rules.localDateKey(new Date(at(22, 0, 18))), "2026-12-18");
  assert.equal(
    rules.canonicalItem(
      item({
        date: "2026-12-17",
        time: "01:28",
        recorded_at_ms: at(1, 28, 18),
        slot: "bedtime",
      }),
    ).local_date,
    "2026-12-18",
  );
});

test("provides seven English mood levels with three above and below baseline", () => {
  assert.equal(rules.SCALE.length, 7);
  assert.equal(rules.SCALE[0].value, -3);
  assert.equal(rules.SCALE[0].en, "Deeply low");
  assert.equal(rules.SCALE[3].value, 0);
  assert.equal(rules.SCALE[3].en, "Baseline");
  assert.equal(rules.SCALE[6].value, 3);
  assert.equal(rules.SCALE[6].en, "Thriving");
  assert.equal(rules.scaleForValue(-2).en, "Heavy");
  assert.equal(rules.levelForValue(-5), -3);
  assert.equal(rules.levelForValue(5), 3);
});

test("builds a same-slot personal baseline only after three distinct days", () => {
  const early = [
    item({ date: "2026-12-14", value: -1 }),
    item({ date: "2026-12-15", value: -1 }),
  ];
  assert.equal(rules.baselineFor(early, "2026-12-17", "morning").value, null);
  assert.equal(
    rules.baselineFor(early, "2026-12-17", "morning").confidence,
    "forming",
  );

  const ready = early.concat([
    item({ date: "2026-12-16", value: 1 }),
  ]);
  const baseline = rules.baselineFor(ready, "2026-12-17", "morning");
  assert.equal(baseline.value, -1);
  assert.equal(baseline.confidence, "early");
  assert.equal(baseline.days, 3);

  const steady = [];
  for (let day = 10; day <= 16; day += 1) {
    steady.push(item({ date: `2026-12-${day}`, value: day % 2 ? 1 : 0 }));
  }
  assert.equal(
    rules.baselineFor(steady, "2026-12-17", "morning").confidence,
    "steady",
  );
});

test("today timeline keeps every timestamped point and period summaries", () => {
  const items = [
    item({ id: "a", slot: "morning", time: "08:10", value: -1 }),
    item({ id: "b", slot: "morning", time: "09:20", value: 1 }),
    item({ id: "c", slot: "evening", time: "19:30", value: 2 }),
  ];
  const model = rules.buildTodayModel(items, at(20, 0));
  const morning = model.points.find((point) => point.slot === "morning");
  const noon = model.points.find((point) => point.slot === "noon");
  const evening = model.points.find((point) => point.slot === "evening");
  assert.equal(morning.value, 0);
  assert.equal(morning.samples, 2);
  assert.equal(noon.value, null);
  assert.equal(noon.status, "empty");
  assert.equal(evening.value, 2);
  assert.equal(model.currentSlot, "evening");
  assert.equal(model.events.length, 3);
  assert.deepEqual(
    model.events.map((event) => event.localTime),
    ["08:10", "09:20", "19:30"],
  );
  assert.deepEqual(
    model.events.map((event) => event.value),
    [-1, 1, 2],
  );
});

test("builds a past day timeline for trend drill-down without mixing dates", () => {
  const items = [
    item({
      id: "prev-a",
      date: "2026-12-15",
      slot: "morning",
      time: "08:05",
      value: -2,
    }),
    item({
      id: "prev-b",
      date: "2026-12-15",
      slot: "evening",
      time: "18:40",
      value: 1,
    }),
    item({
      id: "today-a",
      date: "2026-12-17",
      slot: "morning",
      time: "09:10",
      value: 3,
    }),
  ];
  const day = rules.buildDayModel(items, "2026-12-15", at(17, 0));
  assert.equal(day.dateKey, "2026-12-15");
  assert.equal(day.currentSlot, "");
  assert.equal(day.count, 2);
  assert.deepEqual(
    day.events.map((event) => event.id),
    ["prev-a", "prev-b"],
  );
  assert.equal(day.points.find((point) => point.slot === "morning").value, -2);
  assert.equal(day.points.find((point) => point.slot === "evening").value, 1);
  assert.equal(
    rules.buildDayModel(items, "2026-12-16", at(17, 0)).events.length,
    0,
  );
});

test("trend keeps each day's points, personal baseline and missing lanes", () => {
  const items = [];
  for (let day = 1; day <= 5; day += 1) {
    items.push(
      item({
        id: `baseline-${day}`,
        date: `2026-12-${String(day).padStart(2, "0")}`,
        slot: "morning",
        value: -1,
      }),
    );
  }
  items.push(
    item({
      id: "today-morning",
      date: "2026-12-17",
      slot: "morning",
      value: 1,
    }),
  );
  const trend = rules.buildTrendModel(items, at(20, 0), 7);
  const today = trend.lanes.find((lane) => lane.dateKey === "2026-12-17");
  const missing = trend.lanes.find((lane) => lane.dateKey === "2026-12-16");
  assert.equal(today.points.length, 1);
  assert.equal(today.points[0].value, 1);
  assert.equal(today.points[0].status, "above");
  assert.equal(missing.points.length, 0);
  assert.equal(missing.raw, null);
});

test("builds three recent daily lanes in top-to-bottom order", () => {
  const trend = rules.buildTrendModel(
    [
      item({ id: "older", date: "2026-12-14", value: 1 }),
      item({
        id: "recent-a",
        date: "2026-12-16",
        time: "08:00",
        value: -1,
      }),
      item({
        id: "recent-b",
        date: "2026-12-16",
        time: "18:00",
        value: 2,
      }),
    ],
    at(20, 0),
    3,
  );
  assert.equal(trend.days, 3);
  assert.deepEqual(
    Array.from(trend.lanes, (lane) => lane.dateKey),
    ["2026-12-15", "2026-12-16", "2026-12-17"],
  );
  assert.deepEqual(
    Array.from(trend.lanes, (lane) => lane.labelEn),
    ["2 days ago", "Yesterday", "Today"],
  );
  assert.deepEqual(
    Array.from(trend.lanes[1].points, (point) => point.id),
    ["recent-a", "recent-b"],
  );
});

test("feedback compares with the same-period baseline and is English only", () => {
  const low = item({
    id: "feedback-low",
    slot: "afternoon",
    value: -1,
  });
  const lowFeedback = rules.feedbackFor(low, { value: 0 });
  assert.equal(lowFeedback.pool, "below");
  assert.match(lowFeedback.english, /slow|gentle|pause|steps/i);
  assert.equal(lowFeedback.chinese, undefined);

  const evening = item({
    id: "feedback-bed",
    slot: "bedtime",
    time: "23:10",
    value: 1,
  });
  assert.equal(rules.feedbackFor(evening, null).pool, "bedtime");

  const deep = item({
    id: "feedback-deep",
    slot: "noon",
    value: -3,
  });
  assert.equal(rules.feedbackFor(deep, null).pool, "veryLow");
  assert.equal(rules.feedbackFor(deep, { value: -3 }).pool, "baseline");

  const anxious = item({
    id: "feedback-anxious",
    slot: "afternoon",
    value: -1,
    note: "anxiety",
  });
  assert.equal(rules.feedbackFor(anxious, { value: 0 }).pool, "anxiety");
  assert.match(rules.feedbackFor(anxious, { value: 0 }).english, /breath|thing|thought|front/i);

  const tired = item({
    id: "feedback-tired",
    slot: "afternoon",
    value: -1,
    note: "tired",
  });
  assert.equal(rules.feedbackFor(tired, { value: 0 }).pool, "tired");
});
