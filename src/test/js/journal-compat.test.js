const assert = require("node:assert/strict");
const compat = require("../../main/assets/journal-compat.js");

const vars = {
  "--pink": "#a94464",
  "--line": "#40383d",
  "--panel": "#242024",
};
const resolver = (name, fallback) => vars[name] || fallback;

assert.deepEqual(
  compat.mixColors(
    { r: 255, g: 0, b: 0, a: 1 },
    { r: 0, g: 0, b: 0, a: 0 },
    50,
    50,
  ),
  { r: 255, g: 0, b: 0, a: 0.5 },
);

assert.equal(
  compat.rewriteCss(
    "border-color:color-mix(in srgb,var(--pink) 50%,transparent)",
    resolver,
  ),
  "border-color:rgba(169, 68, 100, 0.5)",
);

assert.equal(
  compat.rewriteCss(
    "background:color-mix(in srgb,var(--panel) 50%,var(--line))",
    resolver,
  ),
  "background:rgb(50, 44, 49)",
);

assert.equal(
  compat.rewriteCss(
    "box-shadow:0 1px color-mix(in srgb,#000 20%,transparent) 0 0",
    resolver,
  ),
  "box-shadow:0 1px rgba(0, 0, 0, 0.2) 0 0",
);

assert.equal(
  compat.rewriteCss(
    "border:1px solid color-mix(in srgb,currentColor 22%,transparent)",
    resolver,
  ),
  "border:1px solid color-mix(in srgb,currentColor 22%,transparent)",
);

assert.equal(
  compat.rewriteCss("color:var(--pink)", resolver),
  "color:var(--pink)",
);

console.log("journal-compat tests passed");
