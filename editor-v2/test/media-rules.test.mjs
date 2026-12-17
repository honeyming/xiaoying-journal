import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL("../../src/main/assets/journal-media-rules.js", import.meta.url),
  "utf8",
);
const browser = {};
runInNewContext(source, { window: browser });
const rules = browser.XiaoyingMediaRules;

test("builds valid local file URLs without turning paths into hosts", () => {
  assert.equal(
    rules.fileUrl("/data/user/0/app/files/photo.jpg"),
    "file:///data/user/0/app/files/photo.jpg",
  );
  assert.equal(
    rules.fileUrl("storage/emulated/0/Pictures/photo.jpg"),
    "file:///storage/emulated/0/Pictures/photo.jpg",
  );
  assert.equal(
    rules.fileUrl("file:///data/user/0/app/files/photo.jpg"),
    "file:///data/user/0/app/files/photo.jpg",
  );
  assert.equal(
    rules.fileUrl("content://media/external/images/1"),
    "content://media/external/images/1",
  );
});

test("drops relative and malformed file hosts", () => {
  assert.equal(rules.fileUrl("缩略图/2026-12/photo.jpg"), "");
  assert.equal(rules.fileUrl("file://缩略图/2026-12/photo.jpg"), "");
  assert.equal(rules.fileUrl("javascript:alert(1)"), "");
  assert.equal(rules.fileUrl(""), "");
});
