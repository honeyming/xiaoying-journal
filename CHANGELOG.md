# Changelog

## 0.4.1 - 2026-12-23

- Complete the on-device voice workflow: record voice inside Write/Edit,
  pause and resume long recordings, preserve an independent original
  transcript, refine it with optional SenseVoice token timestamps, and keep
  the original recoverable after editing.
- Move in-post voice playback, speed, seek, background continuation and
  lock-screen controls into the foreground playback service, so playback
  survives leaving, locking or removing the app task.
- Guard microphone access directly before creating the realtime voice audio
  recorder for release lint compliance, and keep the Ying status row working
  on Android WebViews without CSS `:has()` support.

## 0.3.8 - 2026-12-21

- Fix Send after editing an existing post when a restored draft carries
  duplicated or non-contiguous temporary media IDs. Draft attachment IDs are
  now compacted only after the outgoing post passes integrity checks, and
  media hydration uses the normalized file list.
- Keep Send blocked when the outgoing post would truly lose template
  structure, media, attachments or stable block IDs, but restore the button
  after a local block instead of leaving it stuck in a disabled state.

## 0.3.7 - 2026-12-21

- Add the shared TemplateSkill contract for all nine page templates: fit and
  avoidance rules, layout order, native modules, free-mix boundary, CSS scope,
  reading variables, mobile limits, layout intents and template-specific
  polish rhythm. Ying, the editor snapshot and the Codex skill now read the
  same template contract.
- Add Hermes Moto Tour and Coffee Notes as real content-driven page templates,
  including MA/Ying registration, native blocks, sanitizer metadata, editable
  block markers and fixed regression posts. Demo places, drinks and numbers
  never enter a real post.
- Make Ying use native template modules first: Roadbook, Travel Story, Long
  Journal, Daily Leaf, Sakura Fusion, Sakura Fusion v2, Moto Tour and Coffee
  Notes each have explicit composable-module boundaries instead of receiving
  generic headings or cards.
- Add a real rendered 375px layout review before AI page plans apply. Missing
  media, horizontal overflow, stretched photos, wrapped photo strips and
  overlapping components block apply; quieter typography and whitespace
  findings remain warnings.
- Expand design preference learning to template modules, gallery layouts and
  intent modifiers. Manual edits form one undoable adjustment batch, recent
  removals are respected by template adapters, and preferences decay over
  45 days with Undo/Clear in the Ying profile.
- Fix explicit-template plus modifier requests being overridden by generic
  local relayout, and stop "do not delete or repeat original text" from being
  misclassified as plan-only mode.
- Fix Travel Story and Long Journal reapply stability, demo caption leakage,
  missing Little H layout metadata after sanitizing, semantic `TIME` tags and
  SVG theme fills that depended on stripped groups or `currentColor`.
- Limit generic SVG ornaments to the Sakura Fusion free canvas; specialized
  templates use only their declared native decorations.

## 0.3.6 - 2026-12-20

- Add a visible Ying button to the MA editor used by Edit so the assistant is
  reachable without depending on the covered editor dock.
- Route timeline Ying rewrite, polish, layout, and template actions into the
  MA editor before sending, so review and Apply use the same live document
  snapshot instead of reopening the post and failing a stale-snapshot check.
- Restore failed Apply buttons and hide Apply for invalid timeline previews.

## 0.3.5 - 2026-12-20

- Fix Sakura Fusion repair so a valid titleless page with two body paragraphs
  stays unchanged; applying a template no longer replaces the first paragraph
  or duplicates the second.
- Fix ME to capture the active note-canvas caret on pointer down and switch the
  media tools in place without rebuilding the canvas, so photos insert at the
  chosen paragraph.

## 0.3.4 - 2026-12-20

- Add the grounded Ying writing copilot workflow: cited summaries, dynamic
  outlines and contents, adaptive template/Plain review, named polish styles,
  lossless Flow cleanup, read-only factual Proofread findings, media layout and
  caption planning, reusable structured elements, metadata suggestions,
  honest period-recap coverage, revocable expression preferences, and six
  independent version drafts.
- Fix live editor quick actions so text-only model plans are retried until a
  reviewable editor plan is staged, and allow lossless paragraph splits through
  the editorial quality gate without false unchanged-rewrite errors.

## 0.3.3 - 2026-12-20

- Simplify the Write top bar to Close, Undo, More, Preview, Save and Send:
  keep Find & replace and Share inside More, prevent Preview from being
  squeezed on 360dp phones, soften the empty placeholder, and keep only Send
  as the filled primary action without renaming Save.
- Turn ME into a dedicated media-only surface with Photo and Video types,
  selection-only layout choices, and one explicit `Add photos` / `Add video`
  confirmation that opens the system picker. Editing an existing media block
  switches the action to `Apply layout`.
- Fit the collapsed PO panel to its content with no blank area below Style and
  reduce the extra bottom writing room from 120px to 56px plus the safe area.

## 0.3.2 - 2026-12-20

- Schedule the background sync job immediately after an `AI off` toggle is
  queued, so the per-note access change no longer waits for the next periodic
  sync or an app restart before it is uploaded when a sync server is configured.

## 0.3.1 - 2026-12-19

- Move `PO` to the end of the Write dock so the compact order is
  `Y / MA / ME / MD / MP / PO / PB`; PO now sits immediately before PB while
  keeping the same Beautify and Style panel.

## 0.3.0 - 2026-12-19

- Add a per-note `AI off` boundary that excludes the note and its media, voice
  transcripts and OCR text from local and online AI, clears derived AI state
  when enabled, and reversibly withdraws supported memories.
- Show honest reflection coverage with `read X of Y` and `AI-off omitted`
  counts, keep the newest eligible notes in long AI evidence, and add a quiet
  local-first Week overview inside Reflect with optional cited Ying follow-up.
- Unify Write and Edit around MA: the flat template chooser opens from Write,
  page styles apply correctly on the first selection, and compact editing
  remains available after choosing a template.
- Redesign `Sakura Fusion v2` with dense long-form layouts, aligned photo grids
  and filmstrip, corrected side notes, and the original centered three-blossom
  bottom divider without footer clutter.
- Rebuild `Daily Leaf` as a soft leaf-themed day page and `Roadbook` as a
  distinct route log with metrics, stops, gear, receipt and safety note.
- Add `Sakura Daybook` to MA with full scoped light/dark styling, removable
  life-page blocks and the original bottom divider. MA now offers eight
  templates in a complete 4x2 grid, including the new Design Intelligence
  profiles for Ying.
- Simplify the Write dock to `Y / MA / PO / ME / MD / MP / PB`. PO contains
  Beautify and Style, while ME directly opens the photo/video presets and the
  system photo or video picker.

## 0.2.1 - 2026-12-19

- Connect Mood notes into a time-ordered peony trail below the Today chart,
  and group the same petals by day under 3 days; tapping a petal highlights
  its check-in or opens that date for closer review.
- Move `1× / 2× / 4×` time zoom into the `Today / 3 days` row so the Mood
  sheet stays compact and the chart keeps the vertical space.
- Give 3-day date headings their own compact line so four short notes fit on
  one phone row, keep horizontal scrolling for longer days, and reveal the
  selected petal automatically when a trail overflows.
- Wrap long English Mood notes inside taller adaptive peony petals instead of
  truncating them with an ellipsis; short Chinese notes retain the original
  single-line 32 px tag shape.

## 0.2.0 - 2026-12-19

- Bring the public edition up to the latest general feature set with
  Jotsy-style mind maps embedded directly inside posts: starter templates,
  branch controls, compact node images, notes, links, tasks, labels, progress,
  tones, structural layouts, pinch zoom, drag ordering, full-screen editing
  and structured review.
- Add mind-map import and export for modern XMind, legacy XMind 8, OPML,
  FreeMind, Markdown and JSON, plus PNG, PDF and SVG image export.
- Add SakuraDocument v1 as the shared block document model for existing
  posts, drafts, backups, previews, HTML/Markdown export and the rich editor.
- Upgrade Ying long-term memory with hybrid RRF retrieval, authority,
  lifecycle and type-aware decay, a bounded context budget, undoable memory
  consolidation batches and local semantic recall.
- Guard AI edits with document editing leases and snapshot checks so stale
  plans cannot overwrite newer changes, while preserving review and Undo.
- Request native JSON output from supported Ying providers, keep provider
  fallback, feed malformed replies into bounded correction retries and show a
  clear format error only after retries are exhausted.

## 0.1.1 - 2026-12-19

- Make About expose one in-app Update action instead of an external GitHub
  Releases link. Check the public release channel, download the APK and
  SHA-256 manifest, verify package identity, version and signing certificate,
  then open Android's installer.
- Fall back to the public release list if GitHub's latest-release shortcut is
  unavailable, and show retry guidance inside About without navigating away.

## 0.1.0 - 2026-12-18

- Create the sanitized public Android baseline from the private 0.35.0 feature
  set, with a separate public application ID and matching
  `com.xiaoying.journal` namespace, and no private release history.
- Include phone-local journal entries, media, drafts, search, mood check-ins,
  rich editing, templates, accessories, local backup and portable export.
- Include the offline-first Ying workspace, optional provider, MCP, Telegram
  and self-hosted sync surfaces without bundled credentials or server
  defaults.
- Add the public/private edition boundary, security policy, Chinese-first
  project README and public release audit script.
- Replace the private identity avatar with a neutral built-in sakura mark and
  disable fixed-location weather requests in the public baseline.
- Replace personal writing fixtures with synthetic examples and remove private
  roadmap, device, path and release records from the public snapshot.
- Add an optional user-supplied weather location (place name, latitude and
  longitude). Nothing is requested until the user saves a valid location, and
  the fixed private location is absent from the public baseline.
- Add first-run local-first onboarding and a persisted language preference:
  follow system, Simplified Chinese or English. Public chrome, main navigation
  and settings are translated without transforming user-written journal text.
- Add public user guide and privacy documentation covering local storage,
  backups, optional weather, AI, sync and network boundaries.
- Add one-time desktop pairing: paste or open an invite, review it in Windows
  sync settings, claim a per-device token, and store it encrypted on the phone.
  Device names now default to the phone model instead of a fixed model name.
- Preserve the complete generic SVG, accessory, template, dictionary and local
  model catalog in the public edition. Add a Device compatibility panel with
  OEM background guidance, WebView diagnostics, and a color-mix fallback for
  older Android WebViews; remove :has() selectors from runtime styling.
- Keep mood petal notes limited to eight characters for Chinese while allowing
  complete English phrases up to the existing 160-character storage limit;
  IME composition is no longer interrupted by truncation.
- Switch mood history to natural days from 00:00 to 24:00 and show the last
  three days as separate top, middle and bottom curves, with tap-to-open detail
  for each day.
- Point public quick shortcuts, update checks and release assets at the public
  package and repository, including a stable verified APK asset name.
- Finish the public-edition sanitization: neutral example agents and profiles,
  configured bot mentions, synthetic template stories and fixtures, and no
  maintainer likeness assets.
