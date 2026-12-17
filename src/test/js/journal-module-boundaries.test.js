const assert = require("node:assert/strict");
const fs = require("node:fs");

const html = fs.readFileSync("src/main/assets/journal.html", "utf8");
const media = fs.readFileSync(
  "src/main/assets/journal-media-rules.js",
  "utf8",
);
const related = fs.readFileSync(
  "src/main/assets/journal-related-memory-rules.js",
  "utf8",
);
const timeline = fs.readFileSync(
  "src/main/assets/journal-timeline-rules.js",
  "utf8",
);

assert.match(html, /<script src="journal-media-rules\.js"><\/script>/);
assert.match(
  html,
  /<script src="journal-related-memory-rules\.js"><\/script>/,
);
assert.match(
  html,
  /<script src="journal-timeline-rules\.js"><\/script>/,
);

assert.match(media, /partitionAttachments\s*:/);
assert.match(media, /shouldDeleteWholePostFromPhoto\s*:/);
assert.match(related, /loadFeedback\s*:/);
assert.match(related, /nearestCardIndex\s*:/);
assert.match(timeline, /sortEntries\s*:/);
assert.match(timeline, /latestByDate\s*:/);

assert.match(html, /mediaRules\.partitionAttachments\(/);
assert.match(html, /mediaRules\.shouldDeleteWholePostFromPhoto\(/);
assert.match(html, /relatedMemoryRules\.loadFeedback\(/);
assert.match(html, /relatedMemoryRules\.nearestCardIndex\(/);
assert.match(html, /timelineRules\.sortEntries\(/);
assert.match(html, /timelineRules\.latestByDate\(/);

assert.doesNotMatch(html, /xiaoying-related-memory-feedback-v1/);
assert.doesNotMatch(html, /function entryHasSingleMediaAttachment\(/);
