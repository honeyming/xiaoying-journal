import test from "node:test";
import assert from "node:assert/strict";

import {
  COMMON_SYMBOLS,
  SYMBOL_GROUPS,
  WRITING_TEMPLATES,
  filterWritingCommands,
  suggestWritingTemplates,
  writingPeriodForHour,
} from "../src/writing-tools.mjs";

test("ships a diverse starter library without duplicate ids", () => {
  assert.ok(WRITING_TEMPLATES.length >= 8);
  assert.equal(
    new Set(WRITING_TEMPLATES.map((item) => item.id)).size,
    WRITING_TEMPLATES.length,
  );
  for (const template of WRITING_TEMPLATES) {
    assert.ok(template.title);
    assert.ok(template.hint);
    assert.ok(template.body.includes("# "));
  }
});

test("suggests five templates from time of day and recent use", () => {
  assert.equal(writingPeriodForHour(7), "morning");
  assert.equal(writingPeriodForHour(14), "afternoon");
  assert.equal(writingPeriodForHour(20), "evening");
  assert.equal(writingPeriodForHour(1), "night");

  const suggestions = suggestWritingTemplates(20, ["ride"]);
  assert.equal(suggestions.length, 5);
  assert.equal(suggestions[0].id, "ride");
  assert.ok(suggestions.some((item) => item.id === "evening"));
  assert.equal(
    new Set(suggestions.map((item) => item.id)).size,
    suggestions.length,
  );
});

test("ignores recent ids that no longer exist", () => {
  const suggestions = suggestWritingTemplates(8, ["deleted", "weekly"]);
  assert.equal(suggestions[0].id, "weekly");
  assert.ok(!suggestions.some((item) => item.id === "deleted"));
});

test("symbol groups provide useful text, arrows and paired punctuation", () => {
  assert.equal(SYMBOL_GROUPS.length, 4);
  assert.ok(COMMON_SYMBOLS.length >= 24);
  assert.ok(COMMON_SYMBOLS.some((item) => item.value === "—"));
  assert.ok(COMMON_SYMBOLS.some((item) => item.value === "→"));
  assert.ok(
    COMMON_SYMBOLS.some(
      (item) => item.open === "「" && item.close === "」",
    ),
  );
});

test("filters slash commands by label, hint and keyword", () => {
  const commands = [
    {
      id: "heading",
      label: "Heading",
      hint: "Section title",
      keywords: ["h2", "title"],
    },
    {
      id: "mono",
      label: "Mono",
      hint: "Code",
      keywords: ["code", "pre"],
    },
  ];
  assert.deepEqual(
    filterWritingCommands(commands, "title").map((item) => item.id),
    ["heading"],
  );
  assert.deepEqual(
    filterWritingCommands(commands, "pre").map((item) => item.id),
    ["mono"],
  );
  assert.equal(filterWritingCommands(commands, "").length, 2);
});
