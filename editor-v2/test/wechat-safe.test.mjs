import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL(
    "../../src/main/assets/journal-wechat-safe.js",
    import.meta.url,
  ),
  "utf8",
);

function loadWechatSafe() {
  const context = {
    console,
    Date,
    JSON,
    Math,
  };
  context.globalThis = context;
  runInNewContext(source, context);
  return context.XiaoyingWechatSafe;
}

test("resolves the WXLayout safe color families and highlights", () => {
  const safe = loadWechatSafe();
  assert.deepEqual(
    Array.from(safe.families()),
    [
      "parchment",
      "rose",
      "sage",
      "lavender",
      "warmNeutral",
      "charcoal",
      "neutral",
      "bridge",
      "morandiBlue",
    ],
  );
  assert.equal(safe.token("parchment.base"), "#F4ECD7");
  assert.equal(safe.token("parchment.border"), "#D9CEB0");
  assert.equal(safe.token("neutral.surface"), "#FAFAFA");
  assert.equal(safe.token("neutral.surfaceGray"), "#EEEEEE");
  assert.equal(safe.token("textScheme.onLightNeutralL1"), "#383838");
  assert.equal(safe.token("textScheme.onDarkWarmL1"), "#F4ECD7");
  assert.equal(safe.token("highlights.cool.deep"), "#4A635C");
});

test("resolves the warm WeChat-safe theme used by native export", () => {
  const safe = loadWechatSafe();
  const theme = safe.theme("warm");
  assert.equal(theme.id, "warm");
  assert.equal(theme.colors.surface, "#FAFAFA");
  assert.equal(theme.colors.soft, "#F4ECD7");
  assert.equal(theme.colors.heading, "#383838");
  assert.equal(theme.colors.body, "#525252");
  assert.equal(theme.colors.muted, "#666666");
  assert.equal(theme.colors.border, "#D9CEB0");
  assert.equal(theme.colors.accent, "#6E6248");
  assert.equal(theme.highlight.id, "H1");
  assert.deepEqual(
    Array.from(theme.textScheme.levels),
    ["#383838", "#525252", "#666666", "#888888"],
  );
});

test("recommends a restrained layout mix from post shape", () => {
  const safe = loadWechatSafe();
  const long = safe.guide(
    `<h1>长文</h1><p>${"沿河骑行，风从耳边过去。".repeat(400)}</p>`,
    "fused-journal",
  );
  assert.equal(long.theme.id, "warm");
  assert.deepEqual(
    Array.from(long.templates.map((item) => item.id)),
    ["L01", "L02"],
  );

  const daily = safe.guide(
    {
      chars: 180,
      headings: 0,
      media: 0,
      quotes: false,
      route: false,
      reflection: true,
    },
    "daily-leaf",
  );
  assert.deepEqual(
    Array.from(daily.templates.map((item) => item.id)),
    ["T00", "T01", "T08"],
  );

  const roadbook = safe.guide(
    {
      chars: 620,
      headings: 2,
      media: 2,
      quotes: false,
      route: true,
      chronology: true,
    },
    "roadbook",
  );
  assert.equal(roadbook.theme.id, "cool-neutral");
  assert.ok(roadbook.templates.some((item) => item.id === "T07"));
  assert.ok(roadbook.rules.some((rule) => rule.includes("two dark cards")));
});

test("audits paste compatibility without mutating the input", () => {
  const safe = loadWechatSafe();
  const unsafe = [
    '<div class="wrap" style="background:linear-gradient(red,blue)">',
    "未包裹",
    "<style>p{color:red}</style>",
    "</div>",
  ].join("");
  const result = safe.audit(unsafe);
  const errors = result.errors.map((item) => item.code);
  const warnings = result.warnings.map((item) => item.code);

  assert.equal(result.ok, false);
  assert.ok(errors.includes("wechat-div"));
  assert.ok(errors.includes("wechat-style"));
  assert.ok(errors.includes("wechat-class"));
  assert.ok(errors.includes("wechat-unwrapped-text"));
  assert.ok(warnings.includes("wechat-gradient"));
  assert.equal(
    typeof safe.audit,
    "function",
  );
});

test("accepts paste-safe text wrapped in span leaf", () => {
  const safe = loadWechatSafe();
  const valid =
    '<section style="padding:16px;background:#FAFAFA">' +
    '<p style="color:#383838"><span leaf="">今天沿河走了很久。</span></p>' +
    "</section>";
  const result = safe.audit(valid);
  assert.equal(result.ok, true);
  assert.equal(result.counts.leaf, 1);
  assert.equal(result.counts.inlineStyles, 2);
});
