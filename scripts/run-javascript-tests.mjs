import { spawnSync } from "node:child_process";
import { readdirSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const repo = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "..");
const sourceTestDir = path.join(repo, "src", "test", "js");
const sourceTests = readdirSync(sourceTestDir)
  .filter((name) => name.endsWith(".test.js"))
  .sort();

if (!sourceTests.length) {
  console.error("No source JavaScript tests were found.");
  process.exit(1);
}

function run(label, command, args) {
  console.log(`\n[test] ${label}`);
  const result = spawnSync(command, args, {
    cwd: repo,
    env: process.env,
    stdio: "inherit",
  });
  if (result.error) {
    throw new Error(`${label} could not start: ${result.error.message}`);
  }
  if (result.status !== 0) {
    process.exit(result.status ?? 1);
  }
}

for (const name of sourceTests) {
  run(name, process.execPath, [path.join("src", "test", "js", name)]);
}

if (process.platform === "win32") {
  run(
    "editor-v2 full suite",
    process.env.ComSpec || "cmd.exe",
    ["/d", "/s", "/c", "npm --prefix editor-v2 test"],
  );
} else {
  run("editor-v2 full suite", "npm", ["--prefix", "editor-v2", "test"]);
}
