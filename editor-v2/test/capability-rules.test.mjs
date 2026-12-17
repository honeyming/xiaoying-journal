import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL(
    "../../src/main/assets/journal-capability-rules.js",
    import.meta.url,
  ),
  "utf8",
);
const html = await readFile(
  new URL("../../src/main/assets/journal.html", import.meta.url),
  "utf8",
);
const sandbox = {};
runInNewContext(source, sandbox);
const rules = sandbox.XiaoyingCapabilityRules;

function profile(id, capabilities, available = true) {
  return { id, label: id, capabilities, available };
}

test("keeps task requirements aligned with Ying runtime tasks", () => {
  assert.deepEqual(
    JSON.parse(
      JSON.stringify(
        rules.tasks.map((task) => [
          task.id,
          task.label,
          task.required.join(","),
        ]),
      ),
    ),
    [
      ["editor", "Post editor", "structured_output"],
      ["summary", "Quick summary", "structured_output"],
      ["document", "Documents", "structured_output"],
      ["ying", "Ying tools", "structured_output,tool_calling"],
      [
        "ying_vision",
        "Ying with images",
        "structured_output,tool_calling,vision",
      ],
      ["image", "Image tasks", "vision"],
    ],
  );
});

test("rejects unavailable or incomplete model capabilities", () => {
  const task = rules.taskById("ying");
  assert.equal(
    rules.supportsTask(
      profile("text-only", ["structured_output", "tool_calling"]),
      task,
    ),
    true,
  );
  assert.equal(
    rules.supportsTask(
      profile("no-tools", ["structured_output"]),
      task,
    ),
    false,
  );
  assert.equal(
    rules.supportsTask(
      profile("offline", ["structured_output", "tool_calling"], false),
      task,
    ),
    false,
  );
});

test("routes explicit tasks first, then primary, then catalog priority", () => {
  const catalog = {
    preferredProfileId: "primary",
    taskRoutes: { ying: "routed" },
    profiles: [
      profile("primary", ["structured_output"]),
      profile("routed", ["structured_output", "tool_calling"]),
      profile("fallback", ["structured_output", "tool_calling"]),
    ],
  };
  assert.equal(
    rules.effectiveProfileForTask(catalog, "ying").id,
    "routed",
  );
  catalog.taskRoutes.ying = "";
  catalog.profiles[0].capabilities.push("tool_calling");
  assert.equal(
    rules.effectiveProfileForTask(catalog, "ying").id,
    "primary",
  );
  catalog.preferredProfileId = "missing";
  assert.equal(
    rules.effectiveProfileForTask(catalog, "ying").id,
    "primary",
  );
});

test("summarizes models, Skills and MCP with one runtime contract", () => {
  const runtime = {
    skills: [
      { enabled: true, revoked: false, toolCount: 3 },
      { enabled: false, revoked: false, allowedTools: ["ignored"] },
      { enabled: true, revoked: true, allowedTools: ["ignored"] },
    ],
    mcp: [
      { enabled: true, revoked: false, toolCount: 2 },
      { enabled: false, revoked: false, toolCount: 4 },
    ],
  };
  const catalog = {
    profiles: [
      profile("text", ["structured_output"], false),
      profile("ying", ["structured_output", "tool_calling"]),
    ],
  };
  const state = rules.runtimeCapabilityState(runtime, catalog);
  assert.equal(state.modelsAvailable, 1);
  assert.equal(state.modelsTotal, 2);
  assert.equal(state.yingReady, true);
  assert.equal(state.yingProfileId, "ying");
  assert.equal(state.skillsEnabled, 1);
  assert.equal(state.skillsTotal, 3);
  assert.equal(state.mcpEnabled, 1);
  assert.equal(state.mcpTotal, 2);
  assert.equal(state.enabledTools, 5);
});

test("resolves local and online model dependencies for one task", () => {
  const catalog = {
    profiles: [
      profile("online-ying", [
        "structured_output",
        "tool_calling",
      ]),
    ],
  };
  const runtime = {
    localModel: {
      id: "gemini-nano",
      label: "Gemini Nano",
      available: true,
      capabilities: ["structured_output"],
    },
    skills: [{ enabled: true, revoked: false, toolCount: 2 }],
    mcp: [],
  };
  const route = rules.resolveTaskCapabilities(
    catalog,
    runtime,
    "ying",
  );
  assert.equal(route.profile.id, "online-ying");
  assert.equal(route.modelReady, true);
  assert.equal(route.toolSources, 1);
  assert.equal(route.ready, true);
  assert.deepEqual(JSON.parse(JSON.stringify(route.blockers)), []);
  const local = rules.resolveTaskCapabilities(
    catalog,
    {
      ...runtime,
      localModel: {
        ...runtime.localModel,
        capabilities: ["structured_output", "tool_calling"],
      },
    },
    "ying_vision",
  );
  assert.equal(local.ready, false);
  assert.equal(local.blockers.includes("vision"), true);
  const builtin = rules.resolveTaskCapabilities(
    catalog,
    {
      builtinTools: true,
      skills: [],
      mcp: [],
    },
    "ying",
  );
  assert.equal(builtin.toolSources, 1);
  assert.equal(builtin.ready, true);
});

test("journal uses the extracted capability boundary", () => {
  assert.match(html, /journal-capability-rules\.js/);
  assert.match(html, /var capabilityRules = window\.XiaoyingCapabilityRules/);
  assert.match(
    html,
    /capabilityRules\.capabilityLabels\(profile\)/,
  );
  assert.match(
    html,
    /capabilityRules\.effectiveProfileForTask\(\s*modelProfileCatalog/,
  );
  assert.match(html, /"Automatic · none available"/);
  assert.match(html, /capabilityRules\.runtimeCapabilityState\(/);
  assert.match(html, /capabilityRules\.resolveTaskCapabilities\(/);
  assert.match(html, /routeLabel\.textContent="Ying route"/);
  assert.match(html, /capabilityLabel\.textContent="Ying"/);
  assert.match(html, /capabilityParts\.join\(" · "\)/);
  assert.match(
    html,
    /if\(!\(modelProfileCatalog\.profiles\|\|\[\]\)\.length\)\{\s*refreshModelProfiles\(\);/,
  );
});
