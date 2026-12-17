const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

const source = fs.readFileSync(
  path.resolve(__dirname, "../../main/assets/journal-ai-edit-rules.js"),
  "utf8",
);
const context = { window: {} };
vm.runInNewContext(source, context);
const rules = context.window.XiaoyingAiEditRules;

const pending = {
  documentId: "entry-1",
  documentHash: "hash-a",
  blocks: [{ id: "b1", text: "原始文字", selection: "ignored" }],
};

assert.equal(rules.snapshotMatches(pending, pending), true);
assert.equal(
  rules.snapshotMatches(pending, { ...pending, documentHash: "hash-b" }),
  false,
);
assert.equal(
  rules.snapshotMatches(pending, { ...pending, documentId: "entry-2" }),
  false,
);
assert.equal(
  rules.snapshotMatches(
    { documentId: "draft", blocks: [{ id: "b1", text: "第一版" }] },
    { documentId: "draft", blocks: [{ id: "b1", text: "第一版" }] },
  ),
  true,
);
assert.equal(
  rules.snapshotMatches(
    { documentId: "draft", blocks: [{ id: "b1", text: "第一版" }] },
    { documentId: "draft", blocks: [{ id: "b1", text: "被改过" }] },
  ),
  false,
);

assert.equal(
  rules.receiptVerified({
    success: true,
    receipt: {
      verified: true,
      bodyMatches: true,
      htmlMatches: true,
      themeMatches: true,
    },
  }),
  true,
);
assert.equal(rules.receiptVerified({ success: true }), false);
assert.equal(
  rules.receiptVerified({
    success: true,
    receipt: {
      verified: false,
      bodyMatches: true,
      htmlMatches: false,
      themeMatches: true,
    },
  }),
  false,
);

console.log("journal-ai-edit-rules tests passed");
