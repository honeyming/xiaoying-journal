import assert from "node:assert/strict";
import test from "node:test";

import {
  collectRichMediaCatalogFromHtml,
  resolveRichMediaReferences,
  validateRichMediaReferences,
} from "../src/rich-document.mjs";

const attachments = [
  {
    id: "server-a",
    file_name: "a.jpg",
    mime_type: "image/jpeg",
    local_path: "/files/a.jpg",
  },
  {
    id: "server-b",
    file_name: "b.jpg",
    mime_type: "image/jpeg",
    local_path: "/files/b.jpg",
  },
];

test("resolves local attachment indexes and writes concrete src values", () => {
  const result = resolveRichMediaReferences(
    '<div class="xy-littleh-page"><img alt="b.jpg" ' +
      'data-attachment-id="local-client-1"></div>',
    attachments,
    { clientEntryId: "client" },
  );

  assert.equal(result.ok, true);
  assert.match(result.html, /src="file:\/\/\/files\/b.jpg"/);
  assert.match(result.html, /data-attachment-id="server-b"/);
});

test("resolves draft media from the active editor list", () => {
  const result = resolveRichMediaReferences(
    '<img data-attachment-id="draft-0">',
    [],
    {
      drafts: [{
        id: "draft-0",
        name: "new.jpg",
        mimeType: "image/jpeg",
        path: "/cache/new.jpg",
      }],
    },
  );

  assert.equal(result.ok, true);
  assert.match(result.html, /src="file:\/\/\/cache\/new.jpg"/);
});

test("reports an image that has no matching attachment", () => {
  const result = validateRichMediaReferences(
    '<img alt="missing.jpg" data-attachment-id="missing">',
    attachments,
  );

  assert.equal(result.ok, false);
  assert.equal(result.unresolved.length, 1);
  assert.equal(result.unresolved[0].attachmentId, "missing");
});

test("removes an empty gallery produced by a failed render", () => {
  const result = resolveRichMediaReferences(
    '<section><figure class="journal-gallery"></figure></section>',
    attachments,
  );

  assert.equal(result.html.includes("journal-gallery"), false);
});

test("recovers missing media from a unique file-name catalog", () => {
  const drafts = [];
  const result = resolveRichMediaReferences(
    '<img alt="cat.jpg" data-attachment-id="missing">',
    [],
    {
      catalog: [{
        id: "other-post-cat",
        file_name: "cat.jpg",
        mime_type: "image/jpeg",
        local_path: "/files/cat.jpg",
      }],
      drafts,
      recoverMissing: true,
    },
  );

  assert.equal(result.ok, true);
  assert.equal(result.recovered.length, 1);
  assert.equal(drafts.length, 1);
  assert.match(result.html, /data-attachment-id="draft-0"/);
  assert.match(result.html, /src="file:\/\/\/files\/cat.jpg"/);
});

test("keeps an embedded draft image path instead of another draft-0", () => {
  const result = resolveRichMediaReferences(
    '<img src="file:///cache/actual-23493.jpg" alt="23493.jpg" ' +
      'data-attachment-id="draft-0">',
    [],
    {
      catalog: [{
        id: "draft-0",
        file_name: "23961.jpg",
        mime_type: "image/jpeg",
        local_path: "/cache/unrelated-23961.jpg",
      }],
    },
  );

  assert.equal(result.ok, true);
  assert.match(result.html, /src="file:\/\/\/cache\/actual-23493.jpg"/);
  assert.doesNotMatch(result.html, /unrelated-23961/);
});

test("deduplicates the same recovered photo in separate galleries", () => {
  const result = resolveRichMediaReferences(
    '<figure class="journal-gallery">' +
      '<img alt="cat.jpg" data-attachment-id="missing-a"></figure>' +
      '<figure class="journal-gallery">' +
      '<img alt="cat.jpg" data-attachment-id="missing-b"></figure>',
    [],
    {
      catalog: [{
        id: "other-post-cat",
        file_name: "cat.jpg",
        mime_type: "image/jpeg",
        local_path: "/files/cat.jpg",
      }],
      drafts: [],
      recoverMissing: true,
      dedupe: true,
    },
  );

  assert.equal(result.ok, true);
  assert.equal(result.html.match(/<img\b/g)?.length, 1);
  assert.equal(result.html.includes("journal-gallery"), true);
});

test("collects media paths already embedded in another rendered post", () => {
  const catalog = collectRichMediaCatalogFromHtml(
    '<img src="file:///cache/23962.jpg" alt="23962.jpg" ' +
      'data-attachment-id="draft-1">',
  );

  assert.equal(catalog.length, 1);
  assert.equal(catalog[0].id, "draft-1");
  assert.equal(catalog[0].file_name, "23962.jpg");
  assert.equal(catalog[0].local_path, "/cache/23962.jpg");
});

test("reuses one file name when every occurrence points to the same path", () => {
  const result = resolveRichMediaReferences(
    '<img alt="same.jpg" data-attachment-id="missing">',
    [
      {
        id: "first-id",
        file_name: "same.jpg",
        mime_type: "image/jpeg",
        local_path: "/files/same.jpg",
      },
      {
        id: "second-id",
        file_name: "same.jpg",
        mime_type: "image/jpeg",
        local_path: "/files/same.jpg",
      },
    ],
  );

  assert.equal(result.ok, true);
  assert.match(result.html, /src="file:\/\/\/files\/same.jpg"/);
});

test("does not guess when one file name has different paths", () => {
  const result = validateRichMediaReferences(
    '<img alt="same.jpg" data-attachment-id="missing">',
    [
      {
        id: "first-id",
        file_name: "same.jpg",
        mime_type: "image/jpeg",
        local_path: "/files/a.jpg",
      },
      {
        id: "second-id",
        file_name: "same.jpg",
        mime_type: "image/jpeg",
        local_path: "/files/b.jpg",
      },
    ],
  );

  assert.equal(result.ok, false);
});
