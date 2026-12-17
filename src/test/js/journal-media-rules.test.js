const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");

const context = { window: {} };
vm.runInNewContext(
  fs.readFileSync("src/main/assets/journal-media-rules.js", "utf8"),
  context,
);
const rules = context.window.XiaoyingMediaRules;

assert.equal(rules.isImage("image/jpeg"), true);
assert.equal(rules.isAudio({ mime_type: "audio/mp4" }), true);
assert.equal(rules.isVideo({ mime_type: "video/mp4" }), true);
assert.equal(rules.isMedia({ mime_type: "application/pdf" }), false);

function node(id) {
  return {
    getAttribute(name) {
      return name === "data-attachment-id" ? id : null;
    },
  };
}

function container(ids, bodyText = "") {
  return {
    querySelectorAll() {
      return ids.map(node);
    },
    querySelector(selector) {
      return selector === ".entry-body" ? { textContent: bodyText } : null;
    },
  };
}

assert.deepEqual(
  Array.from(rules.attachmentIds(container(["photo-1", "photo-1"]))),
  ["photo-1"],
);
assert.equal(
  rules.shouldDeleteWholePostFromPhoto(
    container(["photo-1"]),
    "photo-1",
    "image/jpeg",
  ),
  true,
);
assert.equal(
  rules.shouldDeleteWholePostFromPhoto(
    container(["photo-1"], "A long post with one photo"),
    "photo-1",
    "image/jpeg",
  ),
  false,
);
assert.equal(
  rules.shouldDeleteWholePostFromPhoto(
    container(["photo-1", "video-1"]),
    "photo-1",
    "image/jpeg",
  ),
  false,
);

const files = [
  { id: "photo-a", mime_type: "image/jpeg" },
  { id: "video-a", mime_type: "video/mp4" },
  { id: "photo-b", mime_type: "image/png" },
  { id: "file-a", mime_type: "application/pdf" },
];
const partitioned = rules.partitionAttachments(
  files,
  new Set(["photo-a"]),
  "photo-b",
);
assert.deepEqual(
  Array.from(partitioned.images, (file) => file.id),
  ["photo-b"],
);
assert.deepEqual(
  Array.from(partitioned.others, (file) => file.id),
  ["video-a", "file-a"],
);
assert.equal(
  rules.shouldDeleteWholePostFromPhoto(
    container(["photo-1"]),
    "photo-1",
    "video/mp4",
  ),
  false,
);
