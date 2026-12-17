import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL("../../src/main/assets/journal-template-pack.js", import.meta.url),
  "utf8",
);
const browser = {};
runInNewContext(source, { window: browser });
const packs = browser.XiaoyingTemplatePack;

test("round-trips style and element packs", () => {
  const created = packs.create([
    {
      id: "captured-style",
      label: "Quiet page",
      kind: "template",
      css: ".journal-document p { color: #333; }",
    },
    {
      id: "captured-card",
      label: "Quiet card",
      kind: "component",
      html: '<section style="padding:16px">Card</section>',
    },
  ], {
    name: "Quiet collection",
    author: "示例用户",
    minAppVersion: "0.16.8",
  });

  assert.equal(created.ok, true);
  assert.equal(created.pack.kind, "mixed");
  assert.equal(created.pack.version, 2);
  assert.equal(
    created.pack.manifest.digest,
    "sha256:" + packs.digest(created.pack),
  );
  assert.equal(packs.fileExtension, ".xiaoyingpack");
  assert.equal(
    packs.mimeType,
    "application/vnd.xiaoying.pack+json",
  );
  assert.equal(created.pack.entries.length, 2);
  const parsed = packs.parse(created.text, {
    currentVersion: "0.16.8",
  });
  assert.equal(parsed.ok, true);
  assert.equal(parsed.pack.name, "Quiet collection");
  assert.equal(
    JSON.stringify(parsed.pack.entries.map((entry) => entry.kind)),
    JSON.stringify(["template", "component"]),
  );
  assert.match(parsed.pack.entries[1].html, /^<div/);

  const tampered = JSON.parse(created.text);
  tampered.entries[0].css = ".journal-document p { color: red; }";
  const rejected = packs.parse(JSON.stringify(tampered));
  assert.equal(rejected.ok, false);
  assert.match(rejected.error, /integrity/);
});

test("uses SHA-256 for the pack digest", () => {
  const value = { title: "小樱随记", count: 2 };
  const canonical = '{"count":2,"title":"小樱随记"}';
  const expected = createHash("sha256")
    .update(canonical, "utf8")
    .digest("hex");
  assert.equal(packs.digest(value), expected);
});

test("rejects scripts, remote CSS and local media paths", () => {
  const unsafeScript = packs.parse(JSON.stringify({
    format: "journal-template-pack",
    version: 1,
    entries: [{
      id: "captured-bad",
      label: "Bad element",
      kind: "component",
      html: '<section><script>alert(1)</script></section>',
    }],
  }));
  assert.equal(unsafeScript.ok, false);

  const unsafeCss = packs.parse(JSON.stringify({
    format: "journal-style-pack",
    version: 1,
    entries: [{
      id: "captured-remote",
      label: "Remote style",
      css: '@import "https://example.com/a.css";',
    }],
  }));
  assert.equal(unsafeCss.ok, false);

  const localMedia = packs.parse(JSON.stringify({
    format: "journal-template-pack",
    version: 1,
    entries: [{
      id: "captured-media",
      label: "Local media",
      kind: "component",
      html: '<img src="/data/user/0/private/photo.jpg">',
    }],
  }));
  assert.equal(localMedia.ok, false);
});

test("preserves unknown pack and item fields", () => {
  const parsed = packs.parse(JSON.stringify({
    format: "journal-style-pack",
    version: 1,
    name: "Future pack",
    futureTopLevel: { feature: "future" },
    entries: [{
      id: "captured-future",
      label: "Future item",
      kind: "template",
      css: ".journal-document p { color: #333; }",
      futureItemField: ["keep", "me"],
    }],
  }));

  assert.equal(parsed.ok, true);
  assert.equal(
    JSON.stringify(parsed.pack.extensions.futureTopLevel),
    JSON.stringify({ feature: "future" }),
  );
  assert.equal(
    JSON.stringify(parsed.pack.entries[0].extensions.futureItemField),
    JSON.stringify(["keep", "me"]),
  );
  const rewritten = packs.create(parsed.pack.entries, {
    extensions: parsed.pack.extensions,
  });
  assert.equal(
    JSON.stringify(rewritten.pack.extensions.futureTopLevel),
    JSON.stringify({ feature: "future" }),
  );
});

test("checks the minimum app version and expands only known variables", () => {
  const incompatible = packs.parse(JSON.stringify({
    format: "journal-style-pack",
    version: 1,
    minAppVersion: "99.0.0",
    entries: [{
      id: "captured-new",
      label: "New style",
      css: ".journal-document p { color: #333; }",
    }],
  }), { currentVersion: "0.16.8" });
  assert.equal(incompatible.ok, false);

  assert.equal(
    packs.expandVariables(
      "{{date}} · {{weather}} · {{mood}} · {{unknown}}",
      { date: "2026-12-05", weather: "Sunny", mood: "Calm" },
    ),
    "2026-12-05 · Sunny · Calm · {{unknown}}",
  );
});

test("migrates a copied version 0 pack without losing unknown fields", () => {
  const legacy = JSON.stringify({
    format: "journal-style-pack-v0",
    version: 0,
    name: "Legacy copied pack",
    futurePackField: { keep: true },
    styles: [{
      id: "captured-legacy",
      title: "Legacy style",
      styleCss: ".journal-document p { color: #333; }",
      builtInId: "sakura-white-tea",
      builtInVersion: "1",
      futureEntryField: ["keep"],
    }],
    elements: [{
      id: "captured-legacy-card",
      title: "Legacy card",
      contentHtml: "<section><p>Card</p></section>",
    }],
  });
  const parsed = packs.parse(legacy, { currentVersion: "0.16.8" });

  assert.equal(parsed.ok, true);
  assert.equal(parsed.pack.version, 2);
  assert.match(
    parsed.pack.manifest.digest,
    /^sha256:[a-f0-9]{64}$/,
  );
  assert.equal(parsed.pack.entries.length, 2);
  assert.equal(parsed.pack.entries[0].label, "Legacy style");
  assert.equal(parsed.pack.entries[0].builtInId, "sakura-white-tea");
  assert.match(parsed.pack.entries[0].css, /color: #333/);
  assert.match(parsed.pack.entries[1].html, /^<div/);
  assert.match(parsed.warnings.join(" "), /version 0/);
  assert.equal(
    JSON.stringify(parsed.pack.entries[0].extensions.futureEntryField),
    JSON.stringify(["keep"]),
  );

  const copiedAgain = packs.parse(JSON.stringify(parsed.pack));
  assert.equal(copiedAgain.ok, true);
  assert.equal(
    JSON.stringify(
      copiedAgain.pack.entries[0].extensions.futureEntryField,
    ),
    JSON.stringify(["keep"]),
  );
});
