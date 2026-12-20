import assert from "node:assert/strict";
import test from "node:test";

import {
  addedProtectedFacts,
  evaluateEditorialQuality,
  evaluateLayout,
  evaluateTextRewrite,
  extractProtectedFacts,
  missingProtectedFacts,
  qualitySummary,
} from "../src/editorial-quality.mjs";
import {
  LAYOUT_CASES,
  REWRITE_CASES,
} from "../benchmarks/editorial-quality-cases.mjs";

function codes(items) {
  return new Set(Array.from(items || [], (item) => item.code));
}

test("extracts and compares protected facts", () => {
  const source =
    '2026年12月15日 10:30，在青岚湖遇到 2 位朋友，说过“风很大”。';
  const facts = extractProtectedFacts(source);

  assert.ok(facts.some((fact) => fact.includes("2026年12月15日")));
  assert.ok(facts.includes("10:30"));
  assert.ok(facts.includes("2"));
  assert.ok(facts.some((fact) => fact.includes("风很大")));
  assert.ok(
    missingProtectedFacts(source, "后来我们沿河回家了。").includes("10:30"),
  );
  assert.ok(
    addedProtectedFacts(
      "我们在河边坐了一会儿。",
      "2026年12月16日，我们在河边坐了一会儿。",
    ).some((fact) => fact.includes("2026年12月16日")),
  );
});

test("accepts correcting spaces between digits without inventing a number", () => {
  const before = "整装完毕，接近 1 3 点时出发。";
  const after = "整装完毕，接近 13 点时出发。";
  assert.ok(extractProtectedFacts(before).includes("13"));
  assert.deepEqual(addedProtectedFacts(before, after), []);
  const report = evaluateTextRewrite(before, after);
  assert.equal(
    codes(report.gate.blockers).has("facts_added"),
    false,
  );
  assert.equal(
    codes(report.gate.blockers).has("facts_removed"),
    false,
  );
});

test("rewards a grounded rewrite that preserves facts and voice", () => {
  const item = REWRITE_CASES.find(
    (entry) => entry.id === "grounded-river-rewrite",
  );
  const report = evaluateTextRewrite(item.before, item.after);

  assert.equal(report.gate.ready, true);
  assert.ok(report.score >= item.minScore);
  assert.ok(report.dimensions.fidelity >= 90);
  assert.ok(report.dimensions.clarity >= 70);
  assert.ok(report.dimensions.rhythm >= 65);
  assert.ok(report.dimensions.richness >= 70);
  assert.ok(report.dimensions.concision >= 80);
});

test("penalizes formulaic phrases and repeated sentences", () => {
  const item = REWRITE_CASES.find(
    (entry) => entry.id === "formulaic-and-repetitive",
  );
  const report = evaluateTextRewrite(item.before, item.after);
  const warnings = codes(report.issues);

  assert.equal(report.gate.ready, true);
  assert.ok(report.score <= item.maxScore);
  assert.ok(warnings.has("formulaic_language"));
  assert.ok(warnings.has("repetition"));
});

test("blocks unchanged text, removed facts, invented numbers and truncation", () => {
  for (const id of [
    "unchanged-placeholder",
    "invented-date",
    "severe-truncation",
  ]) {
    const item = REWRITE_CASES.find((entry) => entry.id === id);
    const report = evaluateTextRewrite(item.before, item.after);
    assert.equal(report.gate.ready, false, id);
    for (const blocker of item.expectedBlockers) {
      assert.ok(codes(report.gate.blockers).has(blocker), id);
    }
  }
  const removed = evaluateTextRewrite(
    "2026年12月15日我们在河边坐了一会儿。",
    "后来我们坐在河边，看风从水面上过去。",
  );
  assert.ok(codes(removed.gate.blockers).has("facts_removed"));
});

test("caps blocked reports below a passing quality grade", () => {
  const rewrite = evaluateTextRewrite(
    "我们在河边坐了一会儿，风很大。",
    "2026年12月16日，我们在河边坐了一会儿，风很大。",
  );
  assert.equal(rewrite.gate.ready, false);
  assert.ok(rewrite.score <= 50);
  assert.equal(rewrite.grade, "weak");

  const layout = evaluateLayout(
    "<p>今天风很轻，河边很安静。</p>",
    '<p data-component-role="ornament">1</p>' +
      '<p data-component-role="ornament">2</p>' +
      '<p data-component-role="ornament">3</p>' +
      '<p data-component-role="ornament">4</p>' +
      '<p data-component-role="ornament">5</p>' +
      '<p data-component-role="ornament">6</p>' +
      "<hr>",
  );
  assert.equal(layout.gate.ready, false);
  assert.ok(layout.score <= 50);
  assert.equal(layout.grade, "weak");
});

test("evaluates layout fidelity, density, media and restraint", () => {
  const organized = LAYOUT_CASES.find(
    (entry) => entry.id === "organized-long-layout",
  );
  const good = evaluateLayout(organized.before, organized.after);
  assert.equal(good.gate.ready, true);
  assert.ok(good.score >= organized.minScore);
  assert.deepEqual(Array.from(good.metrics.attachmentIds), [
    "photo-1",
    "photo-2",
    "photo-3",
  ]);
  assert.equal(good.dimensions.fidelity, 100);

  const missing = LAYOUT_CASES.find(
    (entry) => entry.id === "missing-gallery-media",
  );
  const broken = evaluateLayout(missing.before, missing.after);
  assert.equal(broken.gate.ready, false);
  assert.ok(codes(broken.gate.blockers).has("media_missing"));

  const loud = LAYOUT_CASES.find(
    (entry) => entry.id === "overdecorated-short-post",
  );
  const overloaded = evaluateLayout(loud.before, loud.after);
  assert.equal(overloaded.gate.ready, false);
  assert.ok(codes(overloaded.gate.blockers).has("layout_overstructured"));
  assert.ok(codes(overloaded.issues).has("decorative_overload"));
});

test("ignores synthetic draft media-item ids when checking real attachments", () => {
  const before =
    '<figure data-media-item="draft-0"><img data-attachment-id="real-1" src="a.jpg"></figure>' +
    '<figure data-media-item="draft-1"><img data-attachment-id="real-2" src="b.jpg"></figure>';
  const after =
    '<figure data-media-item="real-1"><img data-attachment-id="real-1" src="a.jpg"></figure>' +
    '<figure data-media-item="real-2"><img data-attachment-id="real-2" src="b.jpg"></figure>';
  const result = evaluateLayout(before, after);
  assert.equal(codes(result.gate.blockers).has("media_missing"), false);
});

test("blocks loss of a page template unless removal was requested", () => {
  const before =
    '<div class="xy-fused-page"><h1>山路</h1><p>沿途很安静。</p></div>';
  const after = "<h1>山路</h1><p>沿途很安静。</p>";
  const blocked = evaluateLayout(before, after);
  assert.ok(codes(blocked.gate.blockers).has("template_lost"));

  const allowed = evaluateLayout(before, after, {
    allowRemoveTemplate: true,
  });
  assert.equal(codes(allowed.gate.blockers).has("template_lost"), false);
});

test("combines rewrite and layout reports into one compact quality summary", () => {
  const rewriteCase = REWRITE_CASES[0];
  const quality = evaluateEditorialQuality({
    beforeHtml: `<p>${rewriteCase.before}</p>`,
    afterHtml: `<p>${rewriteCase.after}</p>`,
    changedText: true,
    changedSections: [{ kind: "text", id: "body" }],
  });

  assert.ok(quality.rewrite);
  assert.ok(quality.layout);
  assert.equal(quality.gate.ready, true);
  assert.match(qualitySummary(quality), /^Quality \d+ · Polish \d+ · Layout \d+/);
});

test("keeps template chrome out of page rewrite fact checks", () => {
  const quality = evaluateEditorialQuality({
    beforeHtml: "<p>她沿着潮白河走了很久。</p>",
    afterHtml:
      '<div data-fused-page="true"><span>RIDERS</span>' +
      "<span>3</span><span>5</span><p>她沿着潮白河走了很远。</p></div>",
    rewriteBeforeHtml: "<p>她沿着潮白河走了很久。</p>",
    rewriteAfterHtml: "<p>她沿着潮白河走了很远。</p>",
    changedText: true,
  });

  assert.equal(quality.gate.ready, true);
  assert.ok(quality.rewrite);
  assert.ok(quality.layout);
});
