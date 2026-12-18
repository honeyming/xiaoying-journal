import assert from "node:assert/strict";
import test from "node:test";

import {
  SAKURA_DOCUMENT_SCHEMA,
  SAKURA_DOCUMENT_VERSION,
  createSakuraDocument,
  hydrateSakuraDocumentMedia,
  inspectSakuraDocument,
  isEditorCompatibleSakuraDocument,
  migrateSakuraDocument,
  validateSakuraDocument,
} from "../src/sakura-document.mjs";
import editorApi from "../src/editor.mjs";

function legacyDocument() {
  const galleryItems = encodeURIComponent(
    JSON.stringify([
      {
        kind: "image",
        src: "file:///old/a.jpg",
        attachmentId: "att-1",
        alt: "A",
      },
      {
        kind: "video",
        src: "file:///old/v.mp4",
        attachmentId: "att-2",
        alt: "V",
      },
    ]),
  );
  return {
    type: "doc",
    content: [
      {
        type: "paragraph",
        attrs: { blockId: "b-1", polishId: "polish-1" },
        content: [
          {
            type: "text",
            text: "Hello",
            marks: [
              {
                type: "inlineStyle",
                attrs: { style: "color: red" },
              },
            ],
          },
        ],
      },
      {
        type: "image",
        attrs: {
          src: "file:///old/a.jpg",
          attachmentId: "att-1",
          alt: "A",
        },
      },
      {
        type: "mediaGallery",
        attrs: { layout: "carousel", items: galleryItems },
      },
      {
        type: "htmlSnippet",
        attrs: {
          snippetId: "demo",
          html:
            '<div class="demo"><img data-attachment-id="att-3" src="file:///old/c.jpg"></div>',
        },
      },
      {
        type: "futureBlock",
        attrs: { futureField: { nested: true } },
      },
    ],
  };
}

test("migrates legacy editor JSON to versioned SakuraDocument with stable block IDs", () => {
  let sequence = 0;
  const migrated = migrateSakuraDocument(legacyDocument(), {
    idFactory: () => `id-${++sequence}`,
  });

  assert.equal(migrated.ok, true);
  assert.equal(migrated.changed, true);
  assert.equal(migrated.document.schema, SAKURA_DOCUMENT_SCHEMA);
  assert.equal(migrated.document.version, SAKURA_DOCUMENT_VERSION);
  assert.equal(migrated.document.content.content[0].attrs.blockId, "b-1");
  assert.equal(
    migrated.document.content.content[1].attrs.blockId,
    "id-1",
  );
  assert.equal(
    migrated.document.content.content[4].type,
    "futureBlock",
  );
  assert.deepEqual(
    migrated.document.content.content[4].attrs.futureField,
    { nested: true },
  );
  assert.equal(
    migrated.document.content.content[0].content[0].marks[0].attrs
      .style,
    "color: red",
  );
  assert.equal(validateSakuraDocument(migrated.document).ok, true);

  const again = migrateSakuraDocument(migrated.document);
  assert.equal(again.ok, true);
  assert.equal(again.changed, false);
  assert.deepEqual(again.document, migrated.document);
});

test("replaces duplicate block IDs without dropping unknown attributes", () => {
  const migrated = createSakuraDocument(
    {
      type: "doc",
      content: [
        { type: "paragraph", attrs: { blockId: "same", x: 1 } },
        { type: "heading", attrs: { blockId: "same", level: 2 } },
      ],
    },
    { idFactory: () => "fresh-id" },
  );
  assert.equal(migrated.content.content[0].attrs.blockId, "same");
  assert.equal(migrated.content.content[1].attrs.blockId, "fresh-id");
  assert.equal(migrated.content.content[0].attrs.x, 1);
});

test("rejects future SakuraDocument versions without destructive fallback", () => {
  const result = migrateSakuraDocument({
    schema: SAKURA_DOCUMENT_SCHEMA,
    version: SAKURA_DOCUMENT_VERSION + 1,
    content: { type: "doc", content: [] },
  });
  assert.equal(result.ok, false);
  assert.equal(result.code, "future_version");
});

test("inspects document media references and editor compatibility", () => {
  const migrated = migrateSakuraDocument(legacyDocument(), {
    idFactory: () => "generated-id",
  });
  assert.equal(migrated.ok, true);
  const stats = inspectSakuraDocument(migrated.document);
  assert.equal(stats.blockCount, 5);
  assert.equal(stats.mediaCount, 4);
  assert.deepEqual(stats.attachmentIds, [
    "att-1",
    "att-2",
    "att-3",
  ]);
  assert.equal(
    isEditorCompatibleSakuraDocument(migrated.document),
    false,
  );
});

test("hydrates local media paths in nodes, galleries and HTML snippets", () => {
  const migrated = migrateSakuraDocument(legacyDocument(), {
    idFactory: () => "generated-id",
  });
  const hydrated = hydrateSakuraDocumentMedia(
    migrated.document,
    [
      {
        id: "att-1",
        local_path: "/new/a.jpg",
        mime_type: "image/jpeg",
      },
      {
        id: "att-2",
        local_path: "/new/v.mp4",
        mime_type: "video/mp4",
      },
      {
        id: "att-3",
        local_path: "/new/c.jpg",
        mime_type: "image/jpeg",
      },
    ],
  );
  assert.equal(hydrated.ok, true);
  const blocks = hydrated.document.content.content;
  assert.equal(blocks[1].attrs.src, "file:///new/a.jpg");
  const items = JSON.parse(decodeURIComponent(blocks[2].attrs.items));
  assert.equal(items[0].src, "file:///new/a.jpg");
  assert.equal(items[1].src, "file:///new/v.mp4");
  assert.match(blocks[3].attrs.html, /src="file:\/\/\/new\/c\.jpg"/);
  assert.match(blocks[3].attrs.html, /data-attachment-id="att-3"/);
  assert.equal(blocks[4].type, "futureBlock");
});

test("exposes SakuraDocument helpers through the editor bridge", () => {
  assert.equal(typeof editorApi.createSakuraDocument, "function");
  assert.equal(typeof editorApi.migrateSakuraDocument, "function");
  assert.equal(typeof editorApi.hydrateSakuraDocumentMedia, "function");
  assert.equal(typeof editorApi.inspectSakuraDocument, "function");
  assert.equal(
    editorApi.SAKURA_DOCUMENT_SCHEMA,
    "xiaoying.sakura-document",
  );
});
