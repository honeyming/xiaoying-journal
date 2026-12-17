import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

async function load(name){
  const source=await readFile(
    new URL(`../../src/main/assets/${name}`,import.meta.url),
    "utf8",
  );
  const sandbox={};
  runInNewContext(source,sandbox);
  return sandbox;
}

test("keeps Ying task and action rules outside the journal shell",async()=>{
  const rules=(await load("journal-ying-rules.js")).XiaoyingYingRules;
  assert.equal(rules.isPendingTask({status:"blocked"}),true);
  assert.equal(rules.isPendingTask({status:"completed"}),false);
  assert.deepEqual(
    JSON.parse(JSON.stringify(rules.tasksForDisplay([
      {id:"done",status:"completed"},
      {id:"run",status:"running"},
      {id:"queued",status:"queued"},
    ]).map((item)=>item.id))),
    ["run","queued","done"],
  );
  assert.equal(rules.toolLabel("search_notes"),"Search Notes");
  assert.equal(rules.stagedActionLabel("create_task"),"Create task");
  assert.equal(
    rules.qualityLabel({samples:2,successRate:.75,averageSeconds:12}),
    "75% · 12s",
  );
  assert.equal(rules.catalogUpdateAvailable("1.2.0","1.0.0"),true);
  assert.equal(rules.catalogUpdateAvailable("1.10.0","1.2.0"),true);
  assert.equal(rules.catalogUpdateAvailable("1.2.0","1.2.0"),false);
  assert.equal(rules.catalogUpdateAvailable("1.0.0","1.2.0"),false);
  assert.equal(rules.catalogUpdateAvailable("", "1.0.0"),false);
});

test("keeps sync projection and conflict labels outside the journal shell",async()=>{
  const rules=(await load("journal-sync-rules.js")).XiaoyingSyncRules;
  assert.equal(
    rules.syncResult({
      pendingSyncResult:{sentCount:2},
      lastSyncResult:{sentCount:1},
    }).sentCount,
    2,
  );
  assert.equal(
    rules.syncCounts({receivedCount:1,sentCount:2,conflictCount:1}),
    "1 received 2 sent 1 conflict",
  );
  assert.equal(
    rules.conflictLabel({reason:"delete_edit_conflict"}),
    "Delete/edit conflict",
  );
  assert.equal(
    rules.trustedDevices({trustedDevices:[{deviceId:"phone"}]}).length,
    1,
  );
});
