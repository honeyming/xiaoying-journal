const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");

const context = { window: {} };
vm.runInNewContext(
  fs.readFileSync(
    "src/main/assets/journal-editing-session.js",
    "utf8",
  ),
  context,
);
const createRegistry =
  context.window.XiaoyingEditingSession
    .createEditingSessionRegistry;

let now = 1000;
const registry = createRegistry({
  now: () => {
    now += 1;
    return now;
  },
});

assert.equal(registry.current(), null);
assert.equal(registry.begin({}), "");

const token = registry.begin({
  surface: "editor-v2",
  entryId: "entry-1",
  clientEntryId: "client-1",
  draftId: "v2-client-1",
  revision: "rev-1",
});
assert.match(token, /^edit-1001-1$/);
assert.equal(registry.isActive(), true);
assert.equal(registry.isEditing({ id: "entry-1" }), true);
assert.equal(registry.isEditing({ client_entry_id: "client-1" }), true);
assert.equal(registry.isEditing({ id: "other" }), false);

const unchanged = registry.observeTimeline([
  { id: "entry-1", markdown_revision: "rev-1" },
]);
assert.equal(unchanged.conflict, false);
assert.equal(registry.current().conflict, false);

const changed = registry.observeTimeline([
  { id: "entry-1", markdown_revision: "rev-2" },
]);
assert.equal(changed.changed, true);
assert.equal(changed.conflict, true);
assert.equal(changed.firstConflict, true);
assert.equal(registry.current().conflict, true);
assert.equal(registry.current().externalRevision, "rev-2");

const repeated = registry.observeTimeline([
  { id: "entry-1", markdown_revision: "rev-2" },
]);
assert.equal(repeated.conflict, true);
assert.equal(repeated.firstConflict, false);

assert.equal(registry.update("wrong-token", { dirty: true }), false);
assert.equal(registry.update(token, { dirty: true }), true);
assert.equal(registry.current().dirty, true);
assert.equal(registry.end("wrong-token"), false);
assert.equal(registry.isActive(), true);
assert.equal(registry.end(token), true);
assert.equal(registry.current(), null);

const first = registry.begin({
  surface: "editor-v2",
  entryId: "entry-1",
  revision: "rev-1",
});
const second = registry.begin({
  surface: "editor-v2",
  draftId: "new-draft",
  revision: "",
});
assert.notEqual(first, second);
assert.equal(registry.current().draftId, "new-draft");
assert.equal(registry.isEditing({ id: "entry-1" }), false);

const external = registry.current();
external.draftId = "mutated-copy";
assert.equal(registry.current().draftId, "new-draft");

console.log("journal-editing-session tests passed");
