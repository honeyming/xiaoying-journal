import assert from "node:assert/strict";
import test from "node:test";
import {
  MEDIA_LAYOUTS,
  POLISH_TABS,
  buildPolishSections,
  defaultPolishTab,
  normalizePolishContext,
} from "../src/unified-polish.mjs";

test("selects the first useful tab from the current target", () => {
  assert.equal(
    defaultPolishTab(normalizePolishContext({ hasTextSelection: true })),
    "text",
  );
  assert.equal(
    defaultPolishTab(normalizePolishContext({ activeMediaKind: "image" })),
    "media",
  );
  assert.equal(
    defaultPolishTab(normalizePolishContext({
      isPageTemplate: true,
      targetKind: "page-template",
    })),
    "components",
  );
  assert.equal(
    defaultPolishTab(normalizePolishContext({
      isPageTemplate: true,
      targetKind: "page",
      hasBlockTarget: true,
    })),
    "style",
  );
  assert.equal(
    defaultPolishTab(normalizePolishContext({ hasBlockTarget: true })),
    "text",
  );
  assert.equal(defaultPolishTab(normalizePolishContext()), "insert");
});

test("defines the approved five tabs once", () => {
  assert.deepEqual(
    POLISH_TABS.map((tab) => tab.id),
    ["text", "insert", "media", "components", "style"],
  );
  assert.equal(new Set(POLISH_TABS.map((tab) => tab.id)).size, 5);
});

test("reuses existing HTML actions instead of duplicating them", () => {
  const sections = buildPolishSections(
    "insert",
    normalizePolishContext({ hasTextSelection: true }),
  );
  assert.ok(sections.some((section) => section.id === "writing"));
  assert.ok(sections.some((section) => section.id === "structure"));
  assert.ok(sections.some((section) => section.id === "emphasis"));
  assert.ok(
    sections.some((section) =>
      section.actions.some((action) => action.id === "html:lead"),
    ),
  );
});

test("limits media layouts by media type", () => {
  assert.deepEqual(
    MEDIA_LAYOUTS.image.map((item) => item.id),
    ["single", "carousel", "grid", "duo", "filmstrip", "polaroid"],
  );
  assert.deepEqual(
    MEDIA_LAYOUTS.video.map((item) => item.id),
    ["single", "carousel", "filmstrip"],
  );
  assert.deepEqual(MEDIA_LAYOUTS.audio, []);
  assert.deepEqual(MEDIA_LAYOUTS.file, []);
});

test("groups Hermes and template components without duplicate ids", () => {
  const pageParts = [
    { id: "polaroids", label: "Polaroids", html: "<div></div>" },
    { id: "trip", label: "Trip", html: "<div></div>" },
  ];
  const sections = buildPolishSections(
    "components",
    normalizePolishContext({
      isPageTemplate: true,
      targetKind: "page-template",
    }),
    pageParts,
  );
  assert.ok(sections.some((section) => section.id.includes("inline")));
  assert.ok(sections.some((section) => section.id.includes("structure")));
  assert.ok(sections.some((section) => section.id === "template-parts"));
  const ids = sections.filter((section) =>
    !section.id.startsWith("accessory-")
  ).flatMap((section) =>
    section.actions.map((action) => action.id),
  );
  assert.equal(new Set(ids).size, ids.length);
});

test("merges app accessories and context recommendations", () => {
  const context = normalizePolishContext({
    accessoryContext: {
      hasPhoto: true,
      hasPlace: true,
      hasRoute: true,
    },
  });
  const sections = buildPolishSections("components", context);
  const recommended = sections.find((item) => item.id === "recommended");
  assert.ok(recommended);
  assert.ok(recommended.actions.length <= 4);
  assert.deepEqual(
    recommended.actions.map((item) => item.sourceId),
    [
      "app:photo-note:below",
      "app:info-strip:capsule",
      "app:route-summary:line",
    ],
  );
  assert.ok(sections.some((item) => item.id === "accessory-common"));
  assert.ok(sections.some((item) => item.id === "accessory-文字"));
  assert.ok(sections.some((item) => item.id === "accessory-图文"));
  assert.ok(sections.some((item) => item.id === "accessory-旅途"));
  assert.ok(sections.some((item) => item.id === "accessory-回忆"));
  assert.ok(sections.some((item) => item.id === "accessory-词典"));
  assert.equal(sections.some((item) => /头像/.test(item.id)), false);
});
