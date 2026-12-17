import {
  evaluateLayout,
  evaluateTextRewrite,
  qualitySummary,
} from "../src/editorial-quality.mjs";
import {
  LAYOUT_CASES,
  REWRITE_CASES,
} from "../benchmarks/editorial-quality-cases.mjs";

function issueCodes(items, severity) {
  return Array.from(
    new Set(
      (items || [])
        .filter((item) => !severity || item.severity === severity)
        .map((item) => item.code),
    ),
  );
}

const failures = [];
const results = [];

function checkCase(kind, item, report) {
  const blockers = issueCodes(report.gate.blockers);
  const warnings = issueCodes(report.issues, "warning");
  if (report.gate.ready !== item.gateReady) {
    failures.push(
      `${kind}:${item.id} expected ready=${item.gateReady}, got ${report.gate.ready}`,
    );
  }
  for (const code of item.expectedBlockers || []) {
    if (!blockers.includes(code)) {
      failures.push(`${kind}:${item.id} missing blocker ${code}`);
    }
  }
  for (const code of item.expectedWarnings || []) {
    if (!warnings.includes(code)) {
      failures.push(`${kind}:${item.id} missing warning ${code}`);
    }
  }
  if (item.minScore !== undefined && report.score < item.minScore) {
    failures.push(
      `${kind}:${item.id} score ${report.score} below ${item.minScore}`,
    );
  }
  if (item.maxScore !== undefined && report.score > item.maxScore) {
    failures.push(
      `${kind}:${item.id} score ${report.score} above ${item.maxScore}`,
    );
  }
  results.push({
    id: item.id,
    kind,
    score: report.score,
    grade: report.grade,
    dimensions: report.dimensions,
    gateReady: report.gate.ready,
    blockers,
    warnings,
  });
}

for (const item of REWRITE_CASES) {
  checkCase("rewrite", item, evaluateTextRewrite(item.before, item.after));
}
for (const item of LAYOUT_CASES) {
  checkCase("layout", item, evaluateLayout(item.before, item.after));
}

const combined = evaluateTextRewrite(
  REWRITE_CASES[0].before,
  REWRITE_CASES[0].after,
);
const output = {
  ok: failures.length === 0,
  qualityGate: {
    rewriteCases: REWRITE_CASES.length,
    layoutCases: LAYOUT_CASES.length,
    failures,
  },
  summary: qualitySummary({
    score: combined.score,
    rewrite: combined,
    layout: null,
    issues: combined.issues,
  }),
  results,
};
console.log(JSON.stringify(output, null, 2));
if (!output.ok) process.exitCode = 1;
