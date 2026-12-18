const assert = require("node:assert/strict");
const fs = require("node:fs");
const vm = require("node:vm");

const context = { window: {} };
vm.runInNewContext(
  fs.readFileSync("src/main/assets/journal-settings-search.js", "utf8"),
  context,
);
const engine = context.window.XiaoyingSettingsSearch;

const groupEntries = [
  ["appearance-group", "Appearance", "", true],
  ["privacy-group", "Privacy", "", true],
  ["app-lock-group", "App lock", "", true],
  ["sync-group", "Devices & sync", "", true],
  ["mcp-group", "MCP access", "", true],
  ["windows-sync-group", "Windows sync · optional", "", true],
  ["phone-ai-group", "Phone AI", "", true],
  ["maps-group", "Maps", "", true],
  ["data-backup-group", "Data & backup", "", true],
  ["home-tools-group", "Home tools", "", true],
  ["about-group", "About", "", true],
].map(([id, title, breadcrumb, topLevel]) => ({
  id,
  title,
  breadcrumb,
  topLevel,
  keywords: engine.aliasesFor(title),
}));

const entries = groupEntries.concat([
  {
    id: "appearance-font",
    title: "Font",
    breadcrumb: "Appearance",
    keywords: ["字体", "ziti", "font"],
  },
  {
    id: "app-lock-passcode",
    title: "Set passcode",
    breadcrumb: "App lock",
    keywords: ["suo", "mima", "passcode"],
  },
  {
    id: "update-button",
    title: "Check for updates",
    breadcrumb: "About",
    keywords: ["更新", "gengxin"],
  },
]);

assert.deepEqual(
  Array.from(engine.aliasesFor("Devices & sync")).includes("peidui"),
  true,
);
assert.equal(engine.search(entries, "   ").length, 0);
assert.equal(engine.search(entries, "font")[0].entry.id, "appearance-font");
assert.equal(
  engine.search(entries, "字体")[0].entry.id,
  "appearance-font",
);
assert.equal(
  engine.search(entries, "字体")[1].entry.id,
  "appearance-group",
);
assert.equal(
  engine.search(entries, "suo mima")[0].entry.id,
  "app-lock-passcode",
);
assert.equal(
  engine.search(entries, "suo mima")[1].entry.id,
  "app-lock-group",
);
assert.equal(
  engine.search(entries, "关于 更新")[0].entry.id,
  "about-group",
);
assert.equal(
  engine.search(entries, "备份")[0].entry.id,
  "data-backup-group",
);
assert.equal(
  engine.search(entries, "update")[0].entry.id,
  "update-button",
);
assert.equal(
  engine.search(entries, "does-not-exist").length,
  0,
);

console.log("journal-settings-search tests passed");
