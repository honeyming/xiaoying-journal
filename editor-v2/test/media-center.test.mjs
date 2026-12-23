import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext } from "node:vm";

const source = await readFile(
  new URL("../../src/main/assets/journal-media-center.js", import.meta.url),
  "utf8",
);
const browser = {};
runInNewContext(source, { window: browser });
const library = browser.XiaoyingMediaCenter;

const entries = [
  {
    id: "entry-a",
    local_date: "2026-11-29",
    created_at_utc: "2026-11-29T02:00:00Z",
    body: "Morning walk",
    tags: ["walk"],
    attachments: [
      {
        id: "photo-a",
        file_name: "river.jpg",
        mime_type: "image/jpeg",
        local_path: "/phone/river.jpg",
        byte_size: 20,
        width: 1200,
        height: 3000,
        media_reference_count: 2,
        media_reference_locations: ["post:entry-a", "draft:draft-a"],
      },
      {
        id: "photo-b",
        file_name: "tree.jpg",
        mime_type: "image/jpeg",
        cached_path: "/phone/tree.jpg",
        byte_size: 10,
      },
    ],
  },
  {
    id: "entry-b",
    local_date: "2026-11-28",
    created_at_utc: "2026-11-28T03:00:00Z",
    kind: "voice",
    transcript: "Call the doctor",
    attachments: [
      {
        id: "voice-a",
        file_name: "voice.wav",
        mime_type: "audio/wav",
        local_path: "/phone/voice.wav",
        byte_size: 7,
      },
      {
        id: "music-a",
        file_name: "song.mp3",
        mime_type: "audio/mpeg",
        media_role: "music",
        byte_size: 3,
      },
      {
        id: "video-a",
        file_name: "clip.mp4",
        mime_type: "video/mp4",
        byte_size: 2,
      },
      {
        id: "file-a",
        file_name: "report.pdf",
        mime_type: "application/pdf",
        byte_size: 1,
      },
    ],
  },
];

const attentionEntries = [
  {
    id: "entry-attention",
    local_date: "2026-12-08",
    created_at_utc: "2026-12-08T02:00:00Z",
    attachments: [
      {
        id: "local-entry-0",
        file_name: "ride-1.mp4",
        mime_type: "video/mp4",
        local_path: "/phone/ride-1.mp4",
        byte_size: 100,
        transfer_state: "local",
        uploaded_bytes: 0,
      },
      {
        id: "local-entry-1",
        file_name: "ride-2.mp4",
        mime_type: "video/mp4",
        local_path: "/phone/ride-2.mp4",
        byte_size: 100,
        transfer_state: "pending",
        uploaded_bytes: 50,
        duplicate_content: true,
        duplicate_of_attachment_id: "local-entry-0",
      },
      {
        id: "local-entry-2",
        file_name: "note.jpg",
        mime_type: "image/jpeg",
        local_path: "/phone/note.jpg",
        byte_size: 10,
      },
    ],
  },
];

test("collects every local attachment and infers stable media roles", () => {
  const items = library.collect(entries);

  assert.equal(items.length, 6);
  assert.deepEqual(
    Array.from(items, (item) => item.role).sort(),
    ["file", "image", "image", "music", "video", "voice"],
  );
  assert.equal(items.find((item) => item.id === "photo-b").local, true);
  const photo = items.find((item) => item.id === "photo-a");
  assert.equal(photo.width, 1200);
  assert.equal(photo.height, 3000);
  assert.equal(photo.referenceCount, 2);
  assert.deepEqual(
    Array.from(photo.referenceLocations),
    ["post:entry-a", "draft:draft-a"],
  );
  const provenance = library.provenance([photo]);
  assert.equal(provenance.references, 2);
  assert.deepEqual(
    Array.from(provenance.locations),
    ["post:entry-a", "draft:draft-a"],
  );
  const voice = items.find((item) => item.id === "voice-a");
  assert.equal(voice.entryTitle, "Call the doctor");
  assert.equal(voice.entryText, "Call the doctor");
});

test("filters by role and searches note or attachment text", () => {
  const items = library.collect(entries);

  assert.deepEqual(
    Array.from(
      library.filter(items, "photos", ""),
      (item) => item.id,
    ),
    ["photo-a", "photo-b"],
  );
  assert.deepEqual(
    Array.from(
      library.filter(items, "voice", "doctor"),
      (item) => item.id,
    ),
    ["voice-a"],
  );
  assert.deepEqual(
    Array.from(
      library.filter(items, "files", "report"),
      (item) => item.id,
    ),
    ["file-a"],
  );
});

test("groups newest dates first and totals real byte sizes", () => {
  const items = library.collect(entries);
  const groups = library.group(items);
  const summary = library.summary(items);

  assert.deepEqual(Array.from(groups, (group) => group.date), [
    "2026-11-29",
    "2026-11-28",
  ]);
  assert.equal(summary.total, 6);
  assert.equal(summary.local, 3);
  assert.equal(summary.bytes, 43);
  assert.equal(summary.counts.image, 2);
  assert.equal(summary.counts.music, 1);
});

test("ignores malformed attachments without stable ids", () => {
  const items = library.collect([
    {
      id: "entry-c",
      local_date: "2026-11-27",
      attachments: [
        { file_name: "missing.jpg", mime_type: "image/jpeg" },
        { id: "ok", file_name: "ok.pdf", mime_type: "application/pdf" },
      ],
    },
  ]);

  assert.deepEqual(Array.from(items, (item) => item.id), ["ok"]);
});

test("collects deferred and duplicate media for on-demand repair", () => {
  const items = library.collect(attentionEntries);
  const deferred = items.find((item) => item.id === "local-entry-0");
  const duplicate = items.find((item) => item.id === "local-entry-1");
  const ordinary = items.find((item) => item.id === "local-entry-2");

  assert.equal(deferred.transferState, "local");
  assert.equal(deferred.deferred, true);
  assert.equal(duplicate.duplicateContent, true);
  assert.equal(duplicate.duplicateOfAttachmentId, "local-entry-0");
  assert.equal(ordinary.deferred, false);
});

test("filters attention items without surfacing them in the normal reading list", () => {
  const items = library.collect(attentionEntries);
  const options = { includeDeferred: true };

  assert.deepEqual(
    Array.from(
      library.filter(items, "attention", "", options),
      (item) => item.id,
    ),
    ["local-entry-0", "local-entry-1"],
  );
  assert.deepEqual(
    Array.from(library.filter(items, "photos", ""), (item) => item.id),
    ["local-entry-2"],
  );
  assert.equal(library.summary(items, options).attention, 2);
});

test("does not treat phone-only media as an issue when sync is disabled", () => {
  const items = library.collect(attentionEntries);
  const options = { includeDeferred: false };

  assert.deepEqual(
    Array.from(
      library.filter(items, "attention", "", options),
      (item) => item.id,
    ),
    ["local-entry-1"],
  );
  assert.equal(library.summary(items, options).attention, 1);
});

test("builds a visible voice queue and moves to adjacent recordings", () => {
  const items = library.collect([
    entries[1],
    {
      id: "entry-newer",
      local_date: "2026-12-01",
      created_at_utc: "2026-12-01T09:00:00Z",
      body: "Morning thought",
      attachments: [
        {
          id: "voice-b",
          file_name: "voice.wav",
          mime_type: "audio/wav",
          local_path: "/phone/voice-b.wav",
        },
      ],
    },
  ]);
  const queue = library.voiceQueue(items, "");

  assert.deepEqual(
    Array.from(queue, (item) => item.id),
    ["voice-b", "voice-a"],
  );
  assert.equal(library.adjacent(queue, "voice-b", 1).item.id, "voice-a");
  assert.equal(library.adjacent(queue, "voice-a", -1).item.id, "voice-b");
  assert.equal(library.adjacent(queue, "voice-b", -1).item, null);
  assert.equal(library.adjacent(queue, "voice-a", 1).item, null);
  assert.deepEqual(
    Array.from(
      library.voiceQueue(items, "doctor"),
      (item) => item.id,
    ),
    ["voice-a"],
  );
});
