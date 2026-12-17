import assert from "node:assert/strict";
import test from "node:test";

import {
  findTextMatches,
  nextTextMatch,
  previousTextMatch,
  replacementRanges,
} from "../src/find-replace.mjs";

const blocks = [
  {
    text: "Alpha beta alpha",
    positions: Array.from({ length: 16 }, (_, index) => 10 + index),
  },
  {
    text: "Gamma alpha",
    positions: Array.from({ length: 11 }, (_, index) => 40 + index),
  },
];

test("findTextMatches is case-insensitive and stays within each block", () => {
  const matches = findTextMatches(blocks, "ALPHA");

  assert.deepEqual(
    matches.map(({ from, to }) => [from, to]),
    [
      [10, 15],
      [21, 26],
      [46, 51],
    ],
  );
});

test("nextTextMatch wraps after the last result", () => {
  const first = nextTextMatch(blocks, "alpha", 10);
  assert.equal(first.from, 21);

  const wrapped = nextTextMatch(blocks, "alpha", 46);
  assert.equal(wrapped.from, 10);
});

test("previousTextMatch wraps before the first result", () => {
  const previous = previousTextMatch(blocks, "alpha", 21);
  assert.equal(previous.from, 10);

  const wrapped = previousTextMatch(blocks, "alpha", 10);
  assert.equal(wrapped.from, 46);
});

test("replacementRanges plans reverse-order replacements", () => {
  const matches = findTextMatches(blocks, "alpha");

  assert.deepEqual(
    replacementRanges(matches, "omega"),
    [
      { from: 46, to: 51, replacement: "omega" },
      { from: 21, to: 26, replacement: "omega" },
      { from: 10, to: 15, replacement: "omega" },
    ],
  );
});
