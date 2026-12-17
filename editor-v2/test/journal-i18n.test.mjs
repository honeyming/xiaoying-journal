import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import vm from "node:vm";

const source = await readFile(
  new URL("../../src/main/assets/journal-i18n.js", import.meta.url),
  "utf8",
);
const sandbox = { window: { navigator: { language: "en-US" } } };
vm.runInNewContext(source, sandbox, { filename: "journal-i18n.js" });
const i18n = sandbox.window.XiaoyingI18n;

test("resolves system, Chinese and English language preferences", () => {
  assert.equal(i18n.normalizePreference("zh"), "zh-CN");
  assert.equal(i18n.normalizePreference("en_US"), "en");
  assert.equal(i18n.normalizePreference("other"), "system");
  assert.equal(i18n.resolveLanguage("system", "zh-Hans-CN"), "zh-CN");
  assert.equal(i18n.resolveLanguage("system", "en-GB"), "en");
  assert.equal(i18n.resolveLanguage("en", "zh-CN"), "en");
});

test("translates public UI labels without touching arbitrary user text", () => {
  assert.equal(i18n.translateText("Save", "zh-CN"), "保存");
  assert.equal(i18n.translateText("Save", "en"), "Save");
  assert.equal(i18n.translateText("小樱随记", "en"), "Xiaoying Journal");
  assert.equal(i18n.translateText("小樱随记", "zh-CN"), "小樱随记");
  assert.equal(
    i18n.translateText("A private sentence that is not UI", "zh-CN"),
    "A private sentence that is not UI",
  );
});

test("ships onboarding and privacy copy in both languages", () => {
  for (const key of [
    "Welcome to Xiaoying Journal",
    "Your journal stays on this phone. No account, telemetry, or default server is included.",
    "Optional AI, weather, Telegram and self-hosted sync are off until you configure them",
    "Start local journal",
  ]) {
    assert.ok(i18n.catalog[key]?.zh);
    assert.ok(i18n.catalog[key]?.en);
  }
});
