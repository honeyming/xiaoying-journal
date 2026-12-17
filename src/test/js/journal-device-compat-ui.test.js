const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const root = path.resolve(__dirname, "..", "..", "..");
const html = fs.readFileSync(
  path.join(root, "src/main/assets/journal.html"),
  "utf8",
);
const fused = fs.readFileSync(
  path.join(root, "src/main/assets/journal-fused-template.js"),
  "utf8",
);
const htmlTemplate = fs.readFileSync(
  path.join(root, "src/main/assets/journal-html-template.js"),
  "utf8",
);

assert.match(html, /<script src="journal-compat\.js"><\/script>/);
assert.match(html, /id="deviceCompatibilityGroup"/);
assert.match(html, /id="openBatterySettings"/);
assert.match(html, /id="openAppSettings"/);
assert.match(html, /onDeviceCompatibility:function/);
assert.match(html, /Xiaomi HyperOS|Allow Autostart/);
assert.match(html, /OPPO ColorOS|Auto launch/);
assert.match(html, /allow manual app launch/);
assert.doesNotMatch(html, /:has\(/);
assert.doesNotMatch(fused, /:has\(/);
assert.doesNotMatch(htmlTemplate, /:has\(/);

for (const name of [
  "sakura_svg_accessories.json",
  "inline_snippets.json",
  "structure_snippets.json",
]) {
  assert.equal(
    fs.existsSync(path.join(root, "editor-v2/data", name)),
    true,
    `${name} must remain in the public edition`,
  );
}

console.log("journal-device-compat-ui tests passed");
