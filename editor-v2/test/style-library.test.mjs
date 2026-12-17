import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

function memoryStorage() {
  const values = new Map();
  return {
    getItem(key) {
      return values.has(key) ? values.get(key) : null;
    },
    setItem(key, value) {
      values.set(key, String(value));
    },
  };
}

const source = await readFile(
  new URL("../../src/main/assets/journal-style-library.js", import.meta.url),
  "utf8",
);
const browser = {};
runInNewContext(source, {
  window: browser,
  localStorage: memoryStorage(),
  URL,
});
const library = browser.XiaoyingStyleLibrary;

test("normalizes and de-duplicates captured styles", () => {
  const values = library.normalize([
    { id: "captured-a", label: "A", css: "p { color: #333; }" },
    { id: "captured-a", label: "A2", css: "p { color: #444; }" },
    { id: "!", label: "Bad", css: "p { color: red; }" },
  ]);

  assert.equal(values.length, 1);
  assert.equal(values[0].label, "A");
  assert.equal(values[0].favorite, false);
});

test("keeps reusable HTML elements alongside whole-post templates", () => {
  const values = library.normalize([
    {
      id: "captured-template",
      label: "Template",
      css: ".journal-document { color: #333; }",
    },
    {
      id: "captured-element",
      label: "Element",
      kind: "component",
      html: '<section style="padding:16px"><p>Preview</p></section>',
      sourceName: "reference.jpg",
    },
  ]);

  assert.equal(values.length, 2);
  assert.equal(values[0].kind, "template");
  assert.equal(values[1].kind, "component");
  assert.match(values[1].html, /padding:16px/);
});

test("favorites sort first without changing the saved style", () => {
  const entries = library.normalize([
    {
      id: "captured-a",
      label: "A",
      css: "p{}",
      createdAt: "2026-01-01",
    },
    {
      id: "captured-b",
      label: "B",
      css: "p{}",
      createdAt: "2026-01-02",
    },
  ]);
  const next = library.toggleFavorite(entries, "captured-a");

  assert.equal(next[0].id, "captured-a");
  assert.equal(next[0].css, "p{}");
});

test("rename changes metadata only", () => {
  const entries = library.normalize([
    {
      id: "captured-a",
      label: "Before",
      css: ".journal-document[data-theme] { color: #333; }",
    },
  ]);
  const next = library.rename(entries, "captured-a", "After");

  assert.equal(next[0].label, "After");
  assert.equal(next[0].css, entries[0].css);
});

test("add moves an existing id to the front without duplication", () => {
  const first = library.add([], {
    id: "captured-a",
    label: "A",
    css: "p{}",
    createdAt: "2026-01-01",
  });
  const next = library.add(first, {
    id: "captured-a",
    label: "Updated",
    css: "p{}",
    createdAt: "2026-01-02",
  });

  assert.equal(next.length, 1);
  assert.equal(next[0].label, "Updated");
});

test("delete removes only the requested style", () => {
  const entries = library.normalize([
    { id: "captured-a", label: "A", css: "p{}" },
    { id: "captured-b", label: "B", css: "p{}" },
  ]);
  const next = library.remove(entries, "captured-a");

  assert.deepEqual(Array.from(next, (item) => item.id), ["captured-b"]);
});

test("filters styles, elements and favorites as separate library views", () => {
  const entries = library.normalize([
    { id: "captured-style", label: "Style", css: "p{}" },
    {
      id: "captured-favorite",
      label: "Favorite",
      css: "p{}",
      favorite: true,
    },
    {
      id: "captured-element",
      label: "Element",
      kind: "component",
      html: "<section>Element</section>",
    },
  ]);

  assert.deepEqual(
    Array.from(library.filter(entries, "styles"), (item) => item.id),
    ["captured-favorite", "captured-style"],
  );
  assert.deepEqual(
    Array.from(library.filter(entries, "elements"), (item) => item.id),
    ["captured-element"],
  );
  assert.deepEqual(
    Array.from(library.filter(entries, "favorites"), (item) => item.id),
    ["captured-favorite"],
  );
});

test("merges packs without replacing existing items and preserves extensions", () => {
  const existing = library.normalize([{
    id: "captured-existing",
    label: "Existing",
    css: "p{}",
    futureField: "keep",
  }]);
  const merged = library.merge(existing, [
    {
      id: "captured-existing",
      label: "Replacement",
      css: "p{color:red}",
    },
    {
      id: "captured-imported",
      label: "Imported",
      css: "p{color:#333}",
      futureItem: { source: "pack" },
    },
  ]);

  assert.equal(merged.length, 2);
  assert.equal(
    merged.find((item) => item.id === "captured-existing").label,
    "Existing",
  );
  assert.equal(
    merged.find((item) => item.id === "captured-existing")
      .extensions.futureField,
    "keep",
  );
  assert.deepEqual(
    merged.find((item) => item.id === "captured-imported")
      .extensions.futureItem,
    { source: "pack" },
  );
});

test("replaces legacy hostname-only labels with readable source names", () => {
  const values = library.normalize([
    {
      id: "captured-wechat",
      label: "mp.weixin.qq.com",
      css: "p{}",
      sourceUrl: "https://mp.weixin.qq.com/s/example",
    },
    {
      id: "captured-article",
      label: "example.com",
      css: "p{}",
      sourceUrl: "https://example.com/article",
      sourceName: "Rain path",
    },
  ]);

  assert.equal(values[0].label, "WeChat article");
  assert.equal(values[1].label, "Rain path");
});

test("keeps built-ins separate from reusable custom versions", () => {
  const builtIn = {
    id: "sakura-white-tea",
    label: "White Tea",
    kind: "template",
    css: ".journal-document { color: #333; }",
    builtInVersion: "1",
  };
  const created = library.customize([], builtIn);

  assert.equal(created.ok, true);
  assert.equal(created.created, true);
  assert.equal(created.preset.id, "custom-sakura-white-tea");
  assert.equal(created.preset.builtInId, builtIn.id);
  assert.equal(created.preset.builtInVersion, "1");

  const reopened = library.customize(created.entries, builtIn);
  assert.equal(reopened.created, false);
  assert.equal(reopened.entries.length, 1);

  const restored = library.restoreBuiltIn(
    reopened.entries,
    reopened.preset.id,
    Object.assign({}, builtIn, {
      css: ".journal-document { color: #444; }",
      builtInVersion: "2",
    }),
  );
  assert.equal(restored[0].id, "custom-sakura-white-tea");
  assert.equal(restored[0].label, "White Tea · Custom");
  assert.equal(restored[0].css, ".journal-document { color: #444; }");
  assert.equal(restored[0].builtInVersion, "2");

  const updated = library.updateCss(
    restored,
    restored[0].id,
    ".journal-document { color: #555; }",
  );
  assert.equal(updated[0].css, ".journal-document { color: #555; }");
  assert.equal(updated[0].builtInId, builtIn.id);
});
