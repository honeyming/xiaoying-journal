import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";

import { HTML_INSERT_ACTIONS } from "../src/snippets.mjs";
import {
  ensureBlockIdsInHtml,
  sanitizeHtml,
} from "../src/editor.mjs";
import {
  createSakuraDocument,
  inspectSakuraDocument,
  isEditorCompatibleSakuraDocument,
} from "../src/sakura-document.mjs";
import {
  applyMindMapTemplate,
  applyMindMapOperations,
  decodeMindMapTree,
  defaultMindMap,
  encodeMindMapTree,
  mindMapDomSpec,
  mindMapExport,
  mindMapFromOutline,
  mindMapHtml,
  mindMapImport,
  mindMapLayoutSpec,
  mindMapOutline,
  mindMapReview,
  mindMapPlainText,
  mindMapStorage,
  mindMapTemplateTree,
  mindMapTemplates,
  normalizeMindMap,
  MIND_MAP_LAYOUTS,
} from "../src/mind-map.mjs";

const editorSource = await readFile(
  new URL("../src/editor.mjs", import.meta.url),
  "utf8",
);

test("normalizes stable ids, limits depth and round-trips storage", () => {
  const tree = normalizeMindMap({
    root: {
      id: "not-root",
      text: "  Plan   for the day ",
      children: [
        { id: "dup", text: "A" },
        { id: "dup", text: "B", children: [{ text: "C" }] },
      ],
    },
  });

  assert.equal(tree.version, 1);
  assert.equal(tree.root.id, "root");
  assert.equal(tree.root.text, "Plan for the day");
  assert.equal(new Set(mindMapPlainText(tree).split(" · ")).size, 4);
  assert.equal(tree.root.children[0].id, "dup");
  assert.notEqual(tree.root.children[1].id, "dup");
  const restored = normalizeMindMap(mindMapStorage(tree));
  assert.deepEqual(restored, tree);
});

test("parses and renders a compact outline round trip", () => {
  const tree = mindMapFromOutline(
    "旅行计划",
    "- 路线\n  - 潮白河\n  - 家\n- 装备\n  - 头盔",
  );

  assert.equal(tree.root.text, "旅行计划");
  assert.deepEqual(
    tree.root.children.map((node) => node.text),
    ["路线", "装备"],
  );
  assert.deepEqual(
    tree.root.children[0].children.map((node) => node.text),
    ["潮白河", "家"],
  );
  assert.equal(
    mindMapOutline(tree),
    "- 路线\n  - 潮白河\n  - 家\n- 装备\n  - 头盔",
  );
});

test("encodes tree data for safe HTML attributes and decodes it", () => {
  const tree = mindMapFromOutline(
    "A & B <plan>",
    "- one \"quoted\"\n- two",
  );
  const encoded = encodeMindMapTree(tree);

  assert.doesNotMatch(encoded, /[<>"]/);
  assert.deepEqual(decodeMindMapTree(encoded), tree);
  assert.equal(decodeMindMapTree("%broken").root.id, "root");
});

test("builds a nested accessible DOM spec without raw HTML", () => {
  const spec = mindMapDomSpec(mindMapTemplateTree("brainstorm"));
  const serialized = JSON.stringify(spec);

  assert.equal(spec[0], "div");
  assert.equal(spec[1].role, "tree");
  assert.match(serialized, /sm-root/);
  assert.match(serialized, /sm-branch/);
  assert.match(serialized, /role":"treeitem/);
  assert.doesNotMatch(serialized, /<script|onclick/i);
  const html = mindMapHtml(
    mindMapFromOutline("A & B", "- <script>alert(1)</script>"),
  );
  assert.match(html, /A &amp; B/);
  assert.doesNotMatch(html, /<script>/);
  assert.match(html, /&lt;script&gt;alert\(1\)&lt;\/script&gt;/);
});

test("ships Jotsy-style starter templates and applies them to a blank map", () => {
  const templates = mindMapTemplates();
  assert.deepEqual(
    templates.map((item) => item.name),
    [
      "头脑风暴",
      "SWOT 分析",
      "读书笔记",
      "项目计划",
      "一周计划",
      "决策分析",
      "旅行清单",
      "年度目标",
    ],
  );
  assert.equal(defaultMindMap().root.children.length, 0);
  const brainstorm = applyMindMapTemplate(
    defaultMindMap(),
    "brainstorm",
  );
  assert.equal(brainstorm.root.text, "头脑风暴");
  assert.deepEqual(
    brainstorm.root.children.map((node) => node.text),
    ["问题是什么", "可能的方案", "下一步"],
  );
  const custom = applyMindMapTemplate(
    defaultMindMap("周末安排"),
    "week",
  );
  assert.equal(custom.root.text, "周末安排");
  assert.equal(custom.root.children.length, 6);
  assert.equal(applyMindMapTemplate(custom, "missing").root.text, "周末安排");
});

test("applies immutable rename insert move and delete operations", () => {
  const original = mindMapFromOutline(
    "Plan",
    "- Route\n  - River\n- Gear",
  );
  const before = JSON.stringify(original);
  const result = applyMindMapOperations(original, [
    { action: "rename", nodeId: "root", text: "Ride plan" },
    { action: "insert", parentId: "root", index: 1, text: "Weather" },
    { action: "move", nodeId: "n2", parentId: "root", index: 0 },
    { action: "delete", nodeId: "n3" },
  ]);

  assert.equal(result.ok, true);
  assert.equal(JSON.stringify(original), before);
  assert.equal(result.tree.root.text, "Ride plan");
  assert.deepEqual(
    result.tree.root.children.map((node) => node.text),
    ["River", "Route", "Weather"],
  );
  assert.equal(result.changes.length, 4);
});

test("rejects root deletion, cycles and excessive depth", () => {
  const tree = mindMapFromOutline("Plan", "- A\n  - B");

  assert.equal(
    applyMindMapOperations(tree, [
      { action: "delete", nodeId: "root" },
    ]).ok,
    false,
  );
  assert.equal(
    applyMindMapOperations(tree, [
      { action: "move", nodeId: "n1", parentId: "n2" },
    ]).ok,
    false,
  );
  let nested = { id: "root", text: "Root", children: [] };
  let cursor = nested;
  for (let index = 0; index < 11; index += 1) {
    const child = {
      id: "n" + (index + 1),
      text: "Level " + index,
      children: [],
    };
    cursor.children.push(child);
    cursor = child;
  }
  const deep = normalizeMindMap({ root: nested });
  const insert = applyMindMapOperations(deep, [
    { action: "insert", parentId: cursor.id, text: "Too deep" },
  ]);
  assert.equal(insert.ok, false);
  assert.match(insert.error, /depth/i);
});

test("collapses and expands branches while preserving collapsed state", () => {
  const tree = mindMapFromOutline(
    "Plan",
    "- Route\n  - River\n  - Home\n- Gear",
  );
  const collapsed = applyMindMapOperations(tree, [
    { action: "collapse", nodeId: "n1" },
  ]);

  assert.equal(collapsed.ok, true);
  assert.equal(collapsed.changes[0].collapsed, true);
  assert.equal(collapsed.changes[0].hiddenCount, 2);
  const stored = normalizeMindMap(mindMapStorage(collapsed.tree));
  assert.equal(stored.root.children[0].collapsed, true);
  const html = mindMapHtml(stored);
  assert.match(html, /sm-collapsed/);
  assert.match(html, /aria-expanded="false"/);
  assert.match(html, /data-mind-map-toggle="n1"[^>]*>2<\/button>/);
  assert.doesNotMatch(html, /sm-label">River/);
  assert.match(html, /sm-label">Gear/);

  const expanded = applyMindMapOperations(stored, [
    { action: "collapse", nodeId: "n1", collapsed: false },
  ]);
  assert.equal(expanded.ok, true);
  assert.equal(expanded.changes[0].collapsed, false);
  assert.match(mindMapHtml(expanded.tree), /sm-label">River/);
  assert.equal(
    applyMindMapOperations(tree, [
      { action: "collapse", nodeId: "n2" },
    ]).ok,
    false,
  );
});

test("keeps topic notes, safe links and task state through operations and HTML", () => {
  const tree = mindMapFromOutline("Plan", "- Route\n- Gear");
  const updated = applyMindMapOperations(tree, [
    {
      action: "set_note",
      nodeId: "n1",
      note: "带 <b>重点</b>\n第二行",
    },
    {
      action: "set_link",
      nodeId: "n1",
      href: "https://example.com/a?x=1&y=2",
    },
    {
      action: "set_task",
      nodeId: "n2",
      task: true,
      done: true,
    },
  ]);
  assert.equal(updated.ok, true);
  assert.equal(
    updated.tree.root.children[0].note,
    "带 <b>重点</b>\n第二行",
  );
  assert.equal(
    updated.tree.root.children[0].href,
    "https://example.com/a?x=1&y=2",
  );
  assert.equal(updated.tree.root.children[1].task, true);
  assert.equal(updated.tree.root.children[1].done, true);
  const stored = normalizeMindMap(mindMapStorage(updated.tree));
  assert.equal(stored.root.children[0].note, updated.tree.root.children[0].note);
  const html = mindMapHtml(stored);
  assert.match(html, /sm-note/);
  assert.match(html, /&lt;b&gt;重点&lt;\/b&gt;/);
  assert.match(html, /class="sm-label sm-link" href="https:\/\/example.com\/a\?x=1&amp;y=2"/);
  assert.match(html, /data-mind-map-task="n2" aria-pressed="true"/);
  assert.match(html, /sm-task-done/);
  assert.match(html, /✓<\/button>/);

  const unsafe = applyMindMapOperations(stored, [
    {
      action: "set_link",
      nodeId: "n1",
      href: "javascript:alert(1)",
    },
  ]);
  assert.equal(unsafe.ok, false);
  assert.match(unsafe.error, /http\(s\)/);
  const cleared = applyMindMapOperations(stored, [
    { action: "set_note", nodeId: "n1", note: "" },
    { action: "set_link", nodeId: "n1", href: "" },
    { action: "set_task", nodeId: "n2", task: false },
  ]);
  assert.equal(cleared.ok, true);
  assert.equal(cleared.tree.root.children[0].note, undefined);
  assert.equal(cleared.tree.root.children[0].href, undefined);
  assert.equal(cleared.tree.root.children[1].task, undefined);
});

test("exports Markdown, OPML, FreeMind, JSON and outline from one map", () => {
  const base = mindMapFromOutline(
    "Ride & Plan",
    "- Route\n  - River\n- Gear",
  );
  const rich = applyMindMapOperations(base, [
    {
      action: "set_note",
      nodeId: "n1",
      note: "Check weather\nBring water",
    },
    {
      action: "set_link",
      nodeId: "n1",
      href: "https://example.com/ride?x=1&y=2",
    },
    {
      action: "set_task",
      nodeId: "n3",
      task: true,
      done: true,
    },
  ]).tree;

  const markdown = mindMapExport(rich, "markdown");
  assert.equal(markdown.fileName, "ride-plan.md");
  assert.match(markdown.content, /^# Ride & Plan/);
  assert.match(
    markdown.content,
    /- \[Route\]\(https:\/\/example\.com\/ride\?x=1&y=2\)/,
  );
  assert.match(markdown.content, /> Check weather\n  > Bring water/);
  assert.match(markdown.content, /- \[x\] Gear/);

  const opml = mindMapExport(rich, "opml");
  assert.match(opml.content, /<opml version="2\.0">/);
  assert.match(opml.content, /text="Ride &amp; Plan"/);
  assert.match(opml.content, /_task="true" _done="true"/);
  assert.match(opml.content, /_link="https:\/\/example\.com\/ride\?x=1&amp;y=2"/);

  const freemind = mindMapExport(rich, "freemind");
  assert.match(freemind.content, /^<map version="1\.0\.1">/);
  assert.match(freemind.content, /TEXT="Ride &amp; Plan"/);
  assert.match(freemind.content, /LINK="https:\/\/example\.com\/ride\?x=1&amp;y=2"/);
  assert.match(freemind.content, /TASK="true" DONE="true"/);
  assert.match(freemind.content, /richcontent TYPE="NOTE"/);

  const json = mindMapExport(rich, "json");
  assert.deepEqual(JSON.parse(json.content), normalizeMindMap(rich));
  assert.match(mindMapExport(rich, "outline").content, /- Route/);
  const svg = mindMapExport(rich, "svg");
  assert.equal(svg.fileName, "ride-plan.svg");
  assert.equal(svg.mimeType, "image/svg+xml");
  assert.match(svg.content, /^<\?xml version="1\.0" encoding="UTF-8"\?>/);
  assert.match(svg.content, /<svg xmlns="http:\/\/www\.w3\.org\/2000\/svg"/);
  assert.match(svg.content, /Ride &amp; Plan/);
  assert.match(
    svg.content,
    /<a href="https:\/\/example\.com\/ride\?x=1&amp;y=2"/,
  );
  assert.match(svg.content, />↗<\/text>/);
  assert.match(svg.content, /Check weather/);
  assert.match(svg.content, /text-decoration="line-through"/);
  const collapsed = applyMindMapOperations(rich, [
    { action: "collapse", nodeId: "n1" },
  ]).tree;
  const collapsedSvg = mindMapExport(collapsed, "svg").content;
  assert.doesNotMatch(collapsedSvg, />River<\/text>/);
  assert.match(collapsedSvg, />1<\/text>/);
  assert.equal(mindMapExport(rich, "unknown"), null);
});

test("imports Markdown, OPML, FreeMind and JSON round trips", () => {
  const base = mindMapFromOutline(
    "Ride & <Plan>",
    "- Route [A]\n  - River\n  - Hidden\n- Gear",
  );
  const rich = applyMindMapOperations(base, [
    { action: "set_note", nodeId: "root", note: "Root note\nline 2" },
    {
      action: "set_note",
      nodeId: "n1",
      note: "Check <weather>\nBring & water",
    },
    {
      action: "set_link",
      nodeId: "n1",
      href: "https://example.com/ride?x=1&y=2",
    },
    {
      action: "set_task",
      nodeId: "n4",
      task: true,
      done: true,
    },
    { action: "collapse", nodeId: "n1" },
  ]).tree;
  ["opml", "freemind", "json"].forEach((format) => {
    const exported = mindMapExport(rich, format);
    const imported = mindMapImport(exported.content, exported.fileName);
    assert.equal(imported.ok, true, imported.error);
    assert.equal(imported.format, format);
    assert.deepEqual(imported.tree, normalizeMindMap(rich));
    assert.equal(mindMapImport(exported.content).ok, true);
  });

  const markdown = mindMapExport(rich, "markdown");
  const importedMarkdown = mindMapImport(
    markdown.content,
    markdown.fileName,
  );
  const expected = normalizeMindMap(rich);
  delete expected.root.children[0].collapsed;
  assert.equal(importedMarkdown.ok, true, importedMarkdown.error);
  assert.equal(importedMarkdown.format, "markdown");
  assert.deepEqual(importedMarkdown.tree, expected);
  assert.equal(
    mindMapImport("  - 周末\n    - 潮白河", "trip_plan.md")
      .tree.root.text,
    "trip plan",
  );
});

test("sanitizes imported links and reads external FreeMind task icons", () => {
  const opml = mindMapImport(
    '<opml version="2.0"><body><outline text="Plan">' +
      '<outline text="A &amp; B" _note="x &lt; y" ' +
      '_link="javascript:alert(1)" _task="true" _done="true"/>' +
      "</outline></body></opml>",
    "plan.opml",
  );
  assert.equal(opml.ok, true);
  const node = opml.tree.root.children[0];
  assert.equal(node.text, "A & B");
  assert.equal(node.note, "x < y");
  assert.equal(node.href, undefined);
  assert.equal(node.done, true);
  assert.doesNotMatch(mindMapHtml(opml.tree), /javascript:/i);

  const freemind = mindMapImport(
    '<map version="1.0.1"><node TEXT="Root">' +
      '<node TEXT="Child"><richcontent TYPE="NOTE"><html><body>' +
      "<p>One</p><p>Two &amp; more</p>" +
      '</body></html></richcontent></node>' +
      '<node TEXT="Done"><icon BUILTIN="button_ok"/></node>' +
      "</node></map>",
    "external.mm",
  );
  assert.equal(freemind.ok, true);
  assert.equal(
    freemind.tree.root.children[0].note,
    "One\nTwo & more",
  );
  assert.equal(freemind.tree.root.children[1].task, true);
  assert.equal(freemind.tree.root.children[1].done, true);

  const markdown = mindMapImport(
    "# Plan\n- [Unsafe](javascript:alert(1))",
    "plan.md",
  );
  assert.equal(markdown.ok, true);
  assert.equal(markdown.tree.root.children[0].text, "Unsafe");
  assert.equal(markdown.tree.root.children[0].href, undefined);
  assert.equal(mindMapImport("", "empty.md").ok, false);
  assert.match(
    mindMapImport("{}", "broken.json").error,
    /not a Sakura mind map/,
  );
  assert.match(
    mindMapImport("<opml><body></body></opml>", "empty.opml").error,
    /no topics/,
  );
  assert.match(
    mindMapImport("plain text", "unknown.xyz").error,
    /Choose an XMind/,
  );
});

test("exports and imports modern XMind workbooks", () => {
  const base = mindMapFromOutline(
    "Ride & <Plan>",
    "- Route [A]\n  - River\n  - Hidden\n- Gear",
  );
  const rich = applyMindMapOperations(base, [
    { action: "set_note", nodeId: "root", note: "Root note\nline 2" },
    {
      action: "set_note",
      nodeId: "n1",
      note: "Check <weather>\nBring & water",
    },
    {
      action: "set_link",
      nodeId: "n1",
      href: "https://example.com/ride?x=1&y=2",
    },
    {
      action: "set_task",
      nodeId: "n4",
      task: true,
      done: true,
    },
    { action: "collapse", nodeId: "n1" },
  ]).tree;
  const exported = mindMapExport(rich, "xmind");
  assert.equal(exported.fileName, "ride-plan.xmind");
  assert.equal(exported.mimeType, "application/vnd.xmind.workbook");
  const sheets = JSON.parse(exported.content);
  assert.equal(sheets.length, 1);
  assert.equal(sheets[0].title, "Ride & <Plan>");
  const root = sheets[0].rootTopic;
  assert.match(root.id, /^[0-9a-f-]{36}$/);
  assert.equal(root.title, "Ride & <Plan>");
  assert.equal(root.notes.plain.content, "Root note\nline 2");
  const route = root.children.attached[0];
  assert.equal(route.title, "Route [A]");
  assert.equal(route.href, "https://example.com/ride?x=1&y=2");
  assert.equal(route.branch, "folded");
  assert.equal(route.notes.plain.content, "Check <weather>\nBring & water");
  assert.equal(route.children.attached.length, 2);
  assert.deepEqual(root.children.attached[1].markers, [
    { markerId: "task-done" },
  ]);

  const imported = mindMapImport(
    exported.content,
    exported.fileName,
  );
  assert.equal(imported.ok, true, imported.error);
  assert.equal(imported.format, "xmind");
  assert.deepEqual(imported.tree, normalizeMindMap(rich));
  assert.deepEqual(
    mindMapImport(exported.content, "payload.json", "xmind").tree,
    normalizeMindMap(rich),
  );

  const external = mindMapImport(
    JSON.stringify([
      {
        id: "sheet-1",
        title: "External",
        rootTopic: {
          id: "topic-0",
          title: "外部导图",
          markers: [{ markerId: "task-done" }],
          branch: "folded",
          children: {
            attached: [
              {
                id: "topic-1",
                title: "Child",
                href: "javascript:alert(1)",
                notes: { plain: { content: "Line 1\nLine 2" } },
              },
              {
                id: "topic-2",
                title: "Started",
                markers: [{ markerId: "task-start" }],
              },
            ],
          },
        },
      },
    ]),
    "external.xmind",
  );
  assert.equal(external.ok, true);
  assert.equal(external.tree.root.text, "外部导图");
  assert.equal(external.tree.root.done, true);
  assert.equal(external.tree.root.collapsed, true);
  assert.equal(external.tree.root.children[0].note, "Line 1\nLine 2");
  assert.equal(external.tree.root.children[0].href, undefined);
  assert.equal(external.tree.root.children[1].task, true);
  assert.equal(external.tree.root.children[1].done, undefined);
  assert.match(
    mindMapImport("[]", "empty.xmind").error,
    /no readable topics/,
  );
  assert.match(
    mindMapImport("not-json", "broken.xmind").error,
    /could not be read/,
  );
});

test("imports legacy XMind 8 content.xml topics notes links and markers", () => {
  const legacy =
    '<?xml version="1.0" encoding="UTF-8" standalone="no"?>' +
    '<xmap-content xmlns="urn:xmind:xmap:xmlns:content:2.0" ' +
    'xmlns:xhtml="http://www.w3.org/1999/xhtml" version="2.0">' +
    '<sheet id="sheet-1" theme="theme-1"><topic id="root-topic" ' +
    'href="https://example.com/plan" branch="folded">' +
    "<title>旧版 &amp; 计划</title><children><topics type=\"attached\">" +
    '<topic id="route"><title>路线</title><notes><html><body>\n  ' +
    "<xhtml:p>第一行</xhtml:p>\n  <xhtml:p>第二行 &amp; 更多</xhtml:p>\n" +
    "</body></html></notes><marker-refs>" +
    '<marker-ref marker-id="task-start"/></marker-refs>' +
    "<children><topics type=\"attached\">" +
    '<topic id="river"><title>潮白河右堤</title></topic>' +
    "</topics></children></topic>" +
    '<topic id="gear" href="javascript:alert(1)"><title>装备</title>' +
    '<marker-refs><marker-ref marker-id="task-done"/></marker-refs>' +
    "</topic></topics></children></topic>" +
    "<title>Sheet 1</title></sheet></xmap-content>";
  const imported = mindMapImport(legacy, "legacy.xmind");
  assert.equal(imported.ok, true, imported.error);
  assert.equal(imported.format, "xmind8");
  assert.equal(imported.tree.root.text, "旧版 & 计划");
  assert.equal(imported.tree.root.href, "https://example.com/plan");
  assert.equal(imported.tree.root.collapsed, true);
  const route = imported.tree.root.children[0];
  assert.equal(route.text, "路线");
  assert.equal(route.note, "第一行\n第二行 & 更多");
  assert.equal(route.task, true);
  assert.equal(route.done, undefined);
  assert.equal(route.children[0].text, "潮白河右堤");
  const gear = imported.tree.root.children[1];
  assert.equal(gear.text, "装备");
  assert.equal(gear.href, undefined);
  assert.equal(gear.task, true);
  assert.equal(gear.done, true);
  assert.deepEqual(
    mindMapImport(legacy, "payload.bin", "xmind8").tree,
    imported.tree,
  );
  assert.match(
    mindMapImport("<xmap-content version=\"2.0\"/>", "empty.xmind").error,
    /no readable topics/,
  );
});

test("round-trips compact node images through storage HTML and exports", () => {
  const image = {
    src: "data:image/jpeg;base64,/9j/4AAQ",
    alt: "Route photo",
  };
  const base = mindMapFromOutline("Ride", "- Route\n- Gear");
  const updated = applyMindMapOperations(base, [
    { action: "set_image", nodeId: "n1", image },
  ]);
  assert.equal(updated.ok, true, updated.error);
  assert.equal(updated.changes[0].hasImage, true);
  assert.deepEqual(updated.tree.root.children[0].image, image);

  const stored = normalizeMindMap(mindMapStorage(updated.tree));
  assert.deepEqual(stored.root.children[0].image, image);
  assert.deepEqual(
    decodeMindMapTree(encodeMindMapTree(stored)),
    stored,
  );
  const html = mindMapHtml(stored);
  assert.match(html, /class="sm-node-image"/);
  assert.match(html, /src="data:image\/jpeg;base64,\/9j\/4AAQ"/);
  assert.match(html, /alt="Route photo"/);
  assert.match(
    JSON.stringify(mindMapDomSpec(stored)),
    /"sm-node-image".*data:image\/jpeg;base64,\/9j\/4AAQ/,
  );
  assert.match(
    sanitizeHtml(
      '<div class="sakura-mind-map" data-mind-map="true">' +
        html +
        "</div>",
    ),
    /data:image\/jpeg;base64,\/9j\/4AAQ/,
  );

  const svg = mindMapExport(stored, "svg").content;
  assert.ok(svg.includes('<image href="' + image.src + '"'));
  const xmind = mindMapExport(stored, "xmind");
  const sheet = JSON.parse(xmind.content)[0];
  assert.deepEqual(
    sheet.rootTopic.children.attached[0].extensions[0],
    {
      provider: "app.xiaoying.journal",
      content: { image },
    },
  );
  const imported = mindMapImport(xmind.content, xmind.fileName);
  assert.equal(imported.ok, true, imported.error);
  assert.deepEqual(imported.tree.root.children[0].image, image);
  assert.deepEqual(
    JSON.parse(mindMapExport(stored, "json").content)
      .root.children[0].image,
    image,
  );

  const invalid = applyMindMapOperations(stored, [
    {
      action: "set_image",
      nodeId: "n1",
      image: "data:image/svg+xml;base64,PHN2Zz4=",
    },
  ]);
  assert.equal(invalid.ok, false);
  assert.match(invalid.error, /JPEG, PNG or WebP/);
  const normalized = normalizeMindMap({
    root: {
      text: "Unsafe",
      image: { src: "javascript:alert(1)", alt: "bad" },
      children: [],
    },
  });
  assert.equal(normalized.root.image, undefined);
  assert.equal(
    normalizeMindMap({
      root: {
        text: "Huge",
        image: {
          src: "data:image/jpeg;base64," + "A".repeat(70_000),
          alt: "too large",
        },
        children: [],
      },
    }).root.image,
    undefined,
  );
  const cleared = applyMindMapOperations(stored, [
    { action: "set_image", nodeId: "n1", image: "" },
  ]);
  assert.equal(cleared.ok, true);
  assert.equal(cleared.tree.root.children[0].image, undefined);
});

test("round-trips node tone branch color and emphasis styles", () => {
  const base = mindMapFromOutline(
    "Ride",
    "- Route\n  - River\n- Gear",
  );
  const styled = applyMindMapOperations(base, [
    {
      action: "set_style",
      nodeId: "n1",
      tone: "rose",
      branchTone: "mint",
      emphasis: true,
    },
  ]);
  assert.equal(styled.ok, true, styled.error);
  assert.deepEqual(
    {
      tone: styled.tree.root.children[0].tone,
      branchTone: styled.tree.root.children[0].branchTone,
      emphasis: styled.tree.root.children[0].emphasis,
    },
    { tone: "rose", branchTone: "mint", emphasis: true },
  );
  const stored = normalizeMindMap(mindMapStorage(styled.tree));
  assert.equal(stored.root.children[0].tone, "rose");
  assert.equal(stored.root.children[0].branchTone, "mint");
  assert.equal(stored.root.children[0].children[0].tone, undefined);

  const html = mindMapHtml(stored);
  assert.match(
    html,
    /class="sm-node sm-branch sm-emphasis"[^>]*data-tone="rose"/,
  );
  assert.match(html, /class="sm-children" role="group" data-branch-tone="mint"/);
  assert.match(
    html,
    /class="sm-node sm-leaf"[^>]*data-node-id="n2"[^>]*data-tone="mint"/,
  );
  const spec = JSON.stringify(mindMapDomSpec(stored));
  assert.match(spec, /"sm-node sm-branch sm-emphasis"/);
  assert.match(spec, /"data-branch-tone":"mint"/);

  const svg = mindMapExport(stored, "svg").content;
  assert.match(svg, /fill="#fff1f5" stroke="#c97891" stroke-width="2"/);
  assert.match(svg, /fill="#eef9f4" stroke="#6eaa93"/);
  assert.match(svg, /stroke="#6eaa93"\/>/);
  assert.match(svg, /font-weight="800"/);

  const xmind = mindMapExport(stored, "xmind");
  const sheet = JSON.parse(xmind.content)[0];
  assert.deepEqual(
    sheet.rootTopic.children.attached[0].extensions[0].content,
    {
      tone: "rose",
      branchTone: "mint",
      emphasis: true,
    },
  );
  const imported = mindMapImport(xmind.content, xmind.fileName);
  assert.equal(imported.ok, true, imported.error);
  assert.equal(imported.tree.root.children[0].tone, "rose");
  assert.equal(imported.tree.root.children[0].branchTone, "mint");
  assert.equal(imported.tree.root.children[0].emphasis, true);

  const clearedTone = applyMindMapOperations(stored, [
    { action: "set_style", nodeId: "n1", tone: "" },
  ]);
  assert.equal(clearedTone.ok, true);
  assert.equal(clearedTone.tree.root.children[0].tone, undefined);
  assert.equal(clearedTone.tree.root.children[0].branchTone, "mint");
  assert.equal(clearedTone.tree.root.children[0].emphasis, true);
  const invalid = applyMindMapOperations(stored, [
    { action: "set_style", nodeId: "n1", tone: "rainbow" },
  ]);
  assert.equal(invalid.ok, false);
  assert.match(invalid.error, /Unknown mind-map color/);
});

test("round-trips node labels and rounded progress through exports", () => {
  const base = mindMapFromOutline("Ride", "- Route\n- Gear");
  const updated = applyMindMapOperations(base, [
    {
      action: "set_labels",
      nodeId: "n1",
      labels: "重要，复核; 重要; 第三个; 第四个",
    },
    {
      action: "set_progress",
      nodeId: "n1",
      progress: 87,
    },
  ]);
  assert.equal(updated.ok, true, updated.error);
  assert.deepEqual(updated.tree.root.children[0].labels, [
    "重要",
    "复核",
    "第三个",
  ]);
  assert.equal(updated.tree.root.children[0].progress, 85);

  const stored = normalizeMindMap(mindMapStorage(updated.tree));
  assert.deepEqual(stored.root.children[0].labels, [
    "重要",
    "复核",
    "第三个",
  ]);
  assert.equal(stored.root.children[0].progress, 85);
  assert.equal(
    normalizeMindMap({
      root: { text: "Clamped", progress: 140, children: [] },
    }).root.progress,
    100,
  );

  const html = mindMapHtml(stored);
  assert.match(html, /class="sm-label-chips"/);
  assert.match(html, /class="sm-label-chip">重要<\/span>/);
  assert.match(
    html,
    /class="sm-progress" data-progress="85" role="progressbar"[^>]*aria-valuenow="85"/,
  );
  const sanitized = sanitizeHtml(html);
  assert.match(sanitized, /data-progress="85"/);
  assert.match(sanitized, /class="sm-label-chip">复核<\/span>/);
  const spec = JSON.stringify(mindMapDomSpec(stored));
  assert.match(spec, /"sm-label-chips"/);
  assert.match(spec, /"data-progress":"85"/);

  const svg = mindMapExport(stored, "svg").content;
  assert.match(svg, />#重要  #复核  #第三个<\/text>/);
  assert.match(svg, /height="3" rx="1.5" fill="#eadfe2"\/>/);
  assert.match(svg, /height="3" rx="1.5" fill="#c97891"\/>/);

  const xmind = mindMapExport(stored, "xmind");
  const sheet = JSON.parse(xmind.content)[0];
  const extension =
    sheet.rootTopic.children.attached[0].extensions[0].content;
  assert.deepEqual(extension.labels, ["重要", "复核", "第三个"]);
  assert.equal(extension.progress, 85);
  const imported = mindMapImport(xmind.content, xmind.fileName);
  assert.equal(imported.ok, true, imported.error);
  assert.deepEqual(imported.tree.root.children[0].labels, [
    "重要",
    "复核",
    "第三个",
  ]);
  assert.equal(imported.tree.root.children[0].progress, 85);

  const cleared = applyMindMapOperations(stored, [
    { action: "set_labels", nodeId: "n1", labels: "" },
    { action: "set_progress", nodeId: "n1", progress: null },
  ]);
  assert.equal(cleared.ok, true);
  assert.equal(cleared.tree.root.children[0].labels, undefined);
  assert.equal(cleared.tree.root.children[0].progress, undefined);
  for (const progress of [-1, 101, "many"]) {
    const invalid = applyMindMapOperations(stored, [
      { action: "set_progress", nodeId: "n1", progress },
    ]);
    assert.equal(invalid.ok, false);
    assert.match(invalid.error, /between 0 and 100/);
  }
});

test("builds six editable mind-map layout structures and preserves selection", () => {
  assert.deepEqual(
    MIND_MAP_LAYOUTS.map((layout) => layout.id),
    ["right", "balanced", "org", "tree", "timeline", "fishbone"],
  );
  const base = mindMapFromOutline(
    "Ride",
    "- Route\n  - River\n  - Hills\n- Gear\n  - Helmet\n- Food",
  );
  for (const layout of MIND_MAP_LAYOUTS.slice(1)) {
    const tree = normalizeMindMap({
      root: { ...base.root, layout: layout.id },
    });
    assert.equal(tree.root.layout, layout.id);
    const spec = mindMapLayoutSpec(tree);
    assert.equal(spec.layout, layout.id);
    assert.equal(spec.nodes.length, 7);
    assert.ok(spec.links.length >= 6);
    assert.ok(spec.width > 100 && spec.height > 100);
    assert.equal(
      new Set(spec.nodes.map((entry) => entry.id)).size,
      spec.nodes.length,
    );
    const dom = JSON.stringify(mindMapDomSpec(tree));
    assert.match(dom, new RegExp("sm-layout-" + layout.id));
    assert.match(dom, /sm-canvas-node/);
    assert.match(dom, /"sm-links"/);
    const html = mindMapHtml(tree);
    assert.match(html, new RegExp("sm-layout-" + layout.id));
    assert.match(html, /sm-canvas-node/);
    const svg = mindMapExport(tree, "svg").content;
    assert.match(svg, new RegExp("<desc>" + layout.id + " layout</desc>"));
    assert.match(svg, /class="sm-svg-node"/);
  }
  const byLayout = (id) => {
    const tree = normalizeMindMap({
      root: { ...base.root, layout: id },
    });
    return new Map(
      mindMapLayoutSpec(tree).nodes.map((entry) => [entry.id, entry]),
    );
  };
  const balanced = byLayout("balanced");
  assert.ok(balanced.get("n1").x > balanced.get("root").x);
  assert.ok(balanced.get("n4").x < balanced.get("root").x);
  const org = byLayout("org");
  assert.ok(org.get("n2").y > org.get("n1").y);
  const tree = byLayout("tree");
  assert.ok(tree.get("n2").x > tree.get("n1").x);
  const timeline = byLayout("timeline");
  assert.equal(timeline.get("n1").y, timeline.get("n4").y);
  assert.ok(timeline.get("n6").x > timeline.get("n4").x);
  const fishbone = byLayout("fishbone");
  assert.ok(fishbone.get("n1").y < fishbone.get("root").y);
  assert.ok(fishbone.get("n4").y > fishbone.get("root").y);
  assert.ok(fishbone.get("root").x > fishbone.get("n1").x);

  const changed = applyMindMapOperations(base, [
    { action: "set_layout", layout: "fishbone" },
  ]);
  assert.equal(changed.ok, true, changed.error);
  assert.equal(changed.tree.root.layout, "fishbone");
  const xmind = mindMapExport(changed.tree, "xmind");
  assert.equal(
    JSON.parse(xmind.content)[0].rootTopic.extensions[0].content.layout,
    "fishbone",
  );
  const imported = mindMapImport(xmind.content, xmind.fileName);
  assert.equal(imported.ok, true, imported.error);
  assert.equal(imported.tree.root.layout, "fishbone");
  const reset = applyMindMapOperations(changed.tree, [
    { action: "set_layout", layout: "right" },
  ]);
  assert.equal(reset.tree.root.layout, undefined);
  assert.equal(
    applyMindMapOperations(base, [
      { action: "set_layout", layout: "spiral" },
    ]).ok,
    false,
  );
});

test("builds a structured local review with previewable map proposals", () => {
  const base = mindMapFromOutline(
    "Plan",
    "- Work\n  - One\n  - Two\n  - Three\n  - Four\n" +
      "- Home\n  - Clean\n- Study\n  - Read\n- 新主题",
  );
  const withTasks = applyMindMapOperations(base, [
    { action: "set_task", nodeId: "n2", task: true, done: true },
    { action: "set_task", nodeId: "n7", task: true },
  ]).tree;
  const review = mindMapReview(withTasks);
  assert.equal(review.ok, true);
  assert.equal(review.source, "Local structure rules");
  assert.equal(review.layout, "right");
  assert.equal(review.stats.branches, 4);
  assert.equal(review.stats.maxDepth, 2);
  assert.equal(review.stats.tasks, 2);
  assert.equal(review.stats.doneTasks, 1);
  assert.equal(review.stats.placeholders, 1);
  assert.match(review.summary, /main branches/);
  assert.ok(
    review.findings.some((item) => /1 of 2 tasks are still open/.test(item.text)),
  );
  assert.ok(
    review.findings.some((item) => /placeholder topic/.test(item.text)),
  );
  const layout = review.proposals.find((item) => item.kind === "layout");
  const collapse = review.proposals.find((item) => item.kind === "collapse");
  assert.equal(layout.title, "Switch to Org chart");
  assert.deepEqual(layout.operations, [
    { action: "set_layout", layout: "org" },
  ]);
  assert.equal(collapse.title, "Collapse “Work”");
  assert.equal(collapse.operations[0].action, "collapse");
  const preview = applyMindMapOperations(
    withTasks,
    layout.operations,
  );
  assert.equal(preview.ok, true);
  assert.equal(preview.tree.root.layout, "org");
  const afterLayout = mindMapReview(preview.tree);
  assert.equal(
    afterLayout.proposals.some((item) => item.kind === "layout"),
    false,
  );
  const collapsed = applyMindMapOperations(
    withTasks,
    collapse.operations,
  );
  assert.equal(collapsed.tree.root.children[0].collapsed, true);
  assert.equal(
    mindMapReview(collapsed.tree).proposals.some(
      (item) => item.kind === "collapse",
    ),
    false,
  );
});

test("registers Mind map as a block library action and SakuraDocument node", () => {
  const action = HTML_INSERT_ACTIONS.find(
    (item) => item.id === "mind-map",
  );
  assert.equal(action.label, "Mind map");
  assert.equal(action.group, "Structure");
  assert.match(editorSource, /name: "mindMap"/);
  assert.match(editorSource, /insertMindMap\(input = defaultMindMap\(\)\)/);
  assert.match(editorSource, /updateMindMap\(position, operations\)/);
  assert.match(editorSource, /setMindMapOutline\(position, title, outline\)/);
  assert.match(editorSource, /dockButton\("＋ Subtopic"/);
  assert.match(editorSource, /dockButton\("＋ Sibling"/);
  assert.match(editorSource, /dockButton\("Move"/);
  assert.match(editorSource, /Tap a new parent topic/);
  assert.match(editorSource, /const reorderSelected = \(delta\)/);
  assert.match(editorSource, /dockButton\("↑"/);
  assert.match(editorSource, /const fitZoom = \(\)/);
  assert.match(editorSource, /sm-zoom-value/);
  assert.match(editorSource, /toggleCollapse/);
  assert.match(editorSource, /moveNodeToParent/);
  assert.match(editorSource, /sm-template-card/);
  assert.match(editorSource, /applyMindMapTemplate\(/);
  assert.match(editorSource, /xy-mind-map-ai/);
  assert.match(editorSource, /AI map/);
  assert.match(editorSource, /AI Summary/);
  assert.match(editorSource, /AI Expand/);
  assert.match(editorSource, /set_note/);
  assert.match(editorSource, /set_link/);
  assert.match(editorSource, /sm-meta-editor/);
  assert.match(editorSource, /dispatchMapExport/);
  assert.match(editorSource, /data-mind-map-export/);
  assert.match(editorSource, /dispatchRasterExport/);
  assert.match(editorSource, /new window\.Image\(\)/);
  assert.match(editorSource, /xy-mind-map-raster-export/);
  assert.match(editorSource, /\["PNG image", "png"\]/);
  assert.match(editorSource, /\["PDF", "pdf"\]/);
  assert.match(editorSource, /\["XMind", "xmind"\]/);
  assert.match(editorSource, /set_image/);
  assert.match(editorSource, /set_style/);
  assert.match(editorSource, /MIND_MAP_TONES/);
  assert.match(editorSource, /touch-action|mapPointers/);
  assert.match(editorSource, /pinchStart/);
  assert.match(editorSource, /sm-tone-button/);
  assert.match(editorSource, /sm-style-editor/);
  assert.match(editorSource, /set_labels/);
  assert.match(editorSource, /set_progress/);
  assert.match(editorSource, /sm-progress-slider/);
  assert.match(editorSource, /Tags •/);
  assert.match(editorSource, /Progress •/);
  assert.match(editorSource, /MIND_MAP_LAYOUTS/);
  assert.match(editorSource, /set_layout/);
  assert.match(editorSource, /sm-layout-option/);
  assert.match(editorSource, /mindMapReview/);
  assert.match(editorSource, /sm-review-panel/);
  assert.match(editorSource, /Ask Ying/);
  assert.match(editorSource, /dragCandidate/);
  assert.match(editorSource, /moveNodeDrag/);
  assert.match(editorSource, /sm-drop-before/);
  assert.match(editorSource, /requestFullscreen/);
  assert.match(editorSource, /Exit full screen/);
  assert.match(editorSource, /xy-mind-map-image-request/);
  assert.match(editorSource, /xy-mind-map-image-loaded/);
  assert.match(editorSource, /Image •/);
  assert.match(editorSource, /sm-image-editor/);
  assert.match(editorSource, /detail\.format/);
  assert.match(editorSource, /mindMapImport\(/);
  assert.match(editorSource, /xy-mind-map-import-request/);
  assert.match(editorSource, /data-mind-map-import/);
  assert.match(editorSource, /Import file/);
  assert.match(editorSource, /sm-node-input/);
  assert.match(editorSource, /selectedId === id/);
  assert.match(editorSource, /node\.innerHTML = mindMapHtml\(tree\)/);

  const document = createSakuraDocument({
    type: "doc",
    content: [
      {
        type: "paragraph",
        attrs: { blockId: "p-1" },
        content: [{ type: "text", text: "Before" }],
      },
      {
        type: "mindMap",
        attrs: { tree: mindMapStorage(defaultMindMap()) },
      },
    ],
  });
  assert.equal(isEditorCompatibleSakuraDocument(document), true);
  assert.equal(inspectSakuraDocument(document).blockCount, 2);

  const html = ensureBlockIdsInHtml(
    '<div class="sakura-mind-map" data-mind-map="true">' +
      '<div class="sm-inner"><div class="sm-node">Root</div></div>' +
      "</div>",
    () => "blk-mind-map",
  );
  assert.match(html, /data-block-id="blk-mind-map"/);
  assert.equal((html.match(/data-block-id=/g) || []).length, 1);
});
