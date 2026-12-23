import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { runInNewContext, Script } from "node:vm";

import {
  buildJournalThemeStyleBlock,
  buildPolishStyleBlock,
  parseJournalThemeStyleBlock,
  parsePolishStyleBlock,
  scopeJournalThemeCss,
} from "../src/editor.mjs";

const html = await readFile(
  new URL("../../src/main/assets/journal.html", import.meta.url),
  "utf8",
);
const documentCss = await readFile(
  new URL("../../src/main/assets/journal-document.css", import.meta.url),
  "utf8",
);
const editorCss = await readFile(
  new URL("../../src/main/assets/journal-editor.css", import.meta.url),
  "utf8",
);
const manifest = await readFile(
  new URL("../../src/main/AndroidManifest.xml", import.meta.url),
  "utf8",
);
const voiceGuardSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalVoiceRecordingGuardService.kt",
    import.meta.url,
  ),
  "utf8",
);
const offlineTranscriberSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalOfflineTranscriber.kt",
    import.meta.url,
  ),
  "utf8",
);
const senseVoiceSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalSenseVoiceTranscriber.kt",
    import.meta.url,
  ),
  "utf8",
);
const playbackServiceSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalPlaybackService.kt",
    import.meta.url,
  ),
  "utf8",
);
const speechModelManagerSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalSpeechModelManager.kt",
    import.meta.url,
  ),
  "utf8",
);
const editorSource = await readFile(
  new URL("../src/editor.mjs", import.meta.url),
  "utf8",
);
const unifiedPolishSource = await readFile(
  new URL("../src/unified-polish.mjs", import.meta.url),
  "utf8",
);
const fusedTemplateSource = await readFile(
  new URL("../../src/main/assets/journal-fused-template.js", import.meta.url),
  "utf8",
);
const editorBundle = await readFile(
  new URL("../../src/main/assets/editor-v2.js", import.meta.url),
  "utf8",
);
const htmlTemplateSource = await readFile(
  new URL("../../src/main/assets/journal-html-template.js", import.meta.url),
  "utf8",
);
const articleKit = await readFile(
  new URL("../../src/main/assets/journal-article-kit.js", import.meta.url),
  "utf8",
);
const designIntelligenceSource = await readFile(
  new URL(
    "../../src/main/assets/journal-design-intelligence.js",
    import.meta.url,
  ),
  "utf8",
);
const styleLibrary = await readFile(
  new URL("../../src/main/assets/journal-style-library.js", import.meta.url),
  "utf8",
);
const yingRulesSource = await readFile(
  new URL("../../src/main/assets/journal-ying-rules.js", import.meta.url),
  "utf8",
);
const moodRulesSource = await readFile(
  new URL("../../src/main/assets/journal-mood-rules.js", import.meta.url),
  "utf8",
);
const moodPetalSource = await readFile(
  new URL("../../src/main/assets/journal-mood-petal.js", import.meta.url),
  "utf8",
);
const syncRulesSource = await readFile(
  new URL("../../src/main/assets/journal-sync-rules.js", import.meta.url),
  "utf8",
);
const templatePack = await readFile(
  new URL("../../src/main/assets/journal-template-pack.js", import.meta.url),
  "utf8",
);
const sakuraStyle = await readFile(
  new URL("../../src/main/assets/journal-sakura-style.js", import.meta.url),
  "utf8",
);
const activitySource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalMainActivity.kt",
    import.meta.url,
  ),
  "utf8",
);
const voiceAudioEngineSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingVoiceAudioEngine.kt",
    import.meta.url,
  ),
  "utf8",
);
const backupAssetsSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalBackupAssets.kt",
    import.meta.url,
  ),
  "utf8",
);
const quickCaptureSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalQuickCapture.kt",
    import.meta.url,
  ),
  "utf8",
);
const moodStoreSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalMoodCheckinStore.kt",
    import.meta.url,
  ),
  "utf8",
);
const syncJobSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalSyncJobService.kt",
    import.meta.url,
  ),
  "utf8",
);
const shortcutsSource = await readFile(
  new URL("../../src/main/res/xml/shortcuts.xml", import.meta.url),
  "utf8",
);
const stringsSource = await readFile(
  new URL("../../src/main/res/values/strings.xml", import.meta.url),
  "utf8",
);
const apiClientSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalApiClient.kt",
    import.meta.url,
  ),
  "utf8",
);
const syncRunnerSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalSyncJobService.kt",
    import.meta.url,
  ),
  "utf8",
);
const outboxSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalOutbox.kt",
    import.meta.url,
  ),
  "utf8",
);
const localMetadataSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalLocalEntryMetadataStore.kt",
    import.meta.url,
  ),
  "utf8",
);
const storageManagerSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalStorageManager.kt",
    import.meta.url,
  ),
  "utf8",
);
const liveClientSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalLiveClient.kt",
    import.meta.url,
  ),
  "utf8",
);
const extensionManifestSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingExtensionManifest.kt",
    import.meta.url,
  ),
  "utf8",
);
const appLockStoreSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalAppLockStore.kt",
    import.meta.url,
  ),
  "utf8",
);
const unifiedCenterSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingUnifiedCenter.kt",
    import.meta.url,
  ),
  "utf8",
);
const telegramClientSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingTelegramClient.kt",
    import.meta.url,
  ),
  "utf8",
);
const telegramServiceSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingTelegramService.kt",
    import.meta.url,
  ),
  "utf8",
);
const telegramArtifactsSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingTelegramArtifacts.kt",
    import.meta.url,
  ),
  "utf8",
);
const mcpServerSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalMcpServer.kt",
    import.meta.url,
  ),
  "utf8",
);
const onlineAiRoutingSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/OnlineAiRouting.kt",
    import.meta.url,
  ),
  "utf8",
);
const modelProfilesSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalModelProfiles.kt",
    import.meta.url,
  ),
  "utf8",
);
const settingsSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalSettings.kt",
    import.meta.url,
  ),
  "utf8",
);
const modelApiClientSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingModelApiClient.kt",
    import.meta.url,
  ),
  "utf8",
);
const yingImaSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingImaClient.kt",
    import.meta.url,
  ),
  "utf8",
);
const portableImporterSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalPortableImporter.kt",
    import.meta.url,
  ),
  "utf8",
);
const externalImporterSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalExternalImportParser.kt",
    import.meta.url,
  ),
  "utf8",
);
const geminiNanoSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/GeminiNanoProvider.kt",
    import.meta.url,
  ),
  "utf8",
);
const yingContextAssemblerSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingContextAssembler.kt",
    import.meta.url,
  ),
  "utf8",
);
const yingInsightContextSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingInsightContext.kt",
    import.meta.url,
  ),
  "utf8",
);
const yingCoordinatorSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingCoordinator.kt",
    import.meta.url,
  ),
  "utf8",
);
const yingSessionStoreSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingSessionStore.kt",
    import.meta.url,
  ),
  "utf8",
);
const yingAgentLoopSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingAgentLoop.kt",
    import.meta.url,
  ),
  "utf8",
);
const aiDirectorSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/" +
      "JournalAiDirectorClient.kt",
    import.meta.url,
  ),
  "utf8",
);
const localServerSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalLocalServer.kt",
    import.meta.url,
  ),
  "utf8",
);
const localServerServiceSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalLocalServerService.kt",
    import.meta.url,
  ),
  "utf8",
);
const workerStatusSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingAgentWorkerStatusStore.kt",
    import.meta.url,
  ),
  "utf8",
);
const qualityRouterSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingAgentQualityRouter.kt",
    import.meta.url,
  ),
  "utf8",
);
const workflowStoreSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingWorkflowStore.kt",
    import.meta.url,
  ),
  "utf8",
);
const telegramToolsSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/YingTelegramTools.kt",
    import.meta.url,
  ),
  "utf8",
);
const discoveryBeaconSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalLocalDiscoveryBeacon.kt",
    import.meta.url,
  ),
  "utf8",
);
const widgetProviderSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalWidgetProvider.kt",
    import.meta.url,
  ),
  "utf8",
);
const widgetLayout = await readFile(
  new URL("../../src/main/res/layout/journal_widget.xml", import.meta.url),
  "utf8",
);
const shortcutsXml = await readFile(
  new URL("../../src/main/res/xml/shortcuts.xml", import.meta.url),
  "utf8",
);
const mcpAccessStoreSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalMcpAccessStore.kt",
    import.meta.url,
  ),
  "utf8",
);
const agentDraftStoreSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalAgentDraftStore.kt",
    import.meta.url,
  ),
  "utf8",
);
const peerPairingCoordinatorSource = await readFile(
  new URL(
    "../../src/main/java/com/xiaoying/journal/JournalPeerPairingCoordinator.kt",
    import.meta.url,
  ),
  "utf8",
);
const articleKitWindow = {};
runInNewContext(articleKit, { window: articleKitWindow });

test("journal inline script parses before installation", () => {
  const scripts = [
    ...html.matchAll(/<script(?:\s[^>]*)?>([\s\S]*?)<\/script>/g),
  ];
  const inline = scripts.at(-1)?.[1] || "";
  assert.ok(inline.length > 0);
  assert.doesNotThrow(() => new Script(inline));
});

test("loads extracted Ying and sync rules before the journal shell", () => {
  const shell = html.indexOf("var yingRules = window.XiaoyingYingRules");
  const syncShell = html.indexOf("var syncRules = window.XiaoyingSyncRules");
  assert.ok(shell > 0);
  assert.ok(syncShell > 0);
  assert.ok(html.indexOf('src="journal-ying-rules.js"') < shell);
  assert.ok(html.indexOf('src="journal-sync-rules.js"') < syncShell);
});

test("removes obsolete paragraph and global CSS entries", () => {
  assert.doesNotMatch(html, /\["paragraph",\s*"Paragraph"\]/);
  assert.doesNotMatch(html, /\["css-editor",\s*"Edit CSS"\]/);
});

test("adds contextual Polish controls", () => {
  assert.match(html, /data-editor-v2-quick-css="bold"/);
  assert.match(html, /id="editorV2BlockCss"/);
  assert.match(html, /id="editorV2CssTargets"/);
});

test("contains one surface coordinator", () => {
  assert.match(html, /function closeEditorV2Surfaces\(except,options\)/);
});

test("keeps Polish in the primary dock instead of the insert tray", () => {
  assert.match(html, /id="editorV2Polish"/);
  assert.doesNotMatch(html, /\["style",\s*"Polish"\]/);
});

test("keeps the Polish sheet compact and code visible", () => {
  assert.doesNotMatch(html, /editorV2CssPreview/);
  assert.doesNotMatch(html, /editorV2BlockSheetClose/);
  assert.doesNotMatch(html, /editorV2CssClose/);
  assert.match(html, /EDITOR_V2_POLISH_STARTER/);
});

test("opens full post actions from a media overflow control", () => {
  assert.match(html, /journal-media-card__more/);
  assert.match(html, /toggleTextActions\(entryBody\)/);
  assert.match(html, /event\.stopImmediatePropagation\(\)/);
});

test("keeps one clear attachment delete action", () => {
  assert.match(html, /data-file-action="delete"/);
  assert.match(html, /data-image-option="delete"/);
  assert.doesNotMatch(html, /data-file-action="delete-post"/);
  assert.doesNotMatch(html, /data-image-option="delete-post"/);
  assert.doesNotMatch(html, /function requestDeletePost\(/);
  assert.match(
    html,
    /mediaRules\.shouldDeleteWholePostFromPhoto\(/,
  );
  assert.match(html, /pendingDeleteFileWholePost/);
  assert.match(html, /Delete this post\?/);
  assert.match(html, /deleteWholePost\?""/);
});

test("keeps video posts on the original inline 16 by 9 player", () => {
  assert.match(
    html,
    /\.video-attachment\{[\s\S]*?grid-column:1\/-1;width:100%/,
  );
  assert.match(
    html,
    /\.video-frame\{[\s\S]*?aspect-ratio:16\/9/,
  );
  assert.match(html, /function videoAttachmentMarkup\(file,entryId\)/);
  assert.match(html, /data-video-fullscreen-open/);
  assert.doesNotMatch(html, /image-carousel-slide \.video-attachment/);
  assert.doesNotMatch(html, /mixedMediaCarouselMarkup/);
});

test("requests an automatic video cover even before thumbnail metadata exists", () => {
  assert.match(
    html,
    /localAttributes\+' data-video-thumbnail="1"'\+'>'/,
  );
});

test("uses a legacy video local path when generating its cover", () => {
  assert.match(
    html,
    /var localPath=card\.getAttribute\("data-file-local-path"\)\|\|""/,
  );
  assert.match(html, /native\.loadVideoThumbnail\(id,ticket,localPath\)/);
});

test("keeps an automatic video cover across source replacement", () => {
  assert.match(
    html,
    /card\.setAttribute\("data-video-poster",dataUrl\)/,
  );
  assert.match(
    html,
    /var poster=card\.getAttribute\("data-video-poster"\)\|\|""/,
  );
  assert.match(html, /posterUrl\?' poster="/);
});

test("shows a cached phone thumbnail immediately as the video cover", () => {
  assert.match(
    html,
    /var posterPath=String\(file\.thumbnail_path\|\|""\)/,
  );
  assert.match(
    html,
    /posterUrl=mediaRules\.fileUrl\(posterPath\)/,
  );
});

test("does not replace the automatic cover with a forced first-frame seek", () => {
  assert.doesNotMatch(
    html,
    /if\(video\.currentTime===0\)video\.currentTime=\.1/,
  );
});

test("renders a seekable custom video progress bar", () => {
  assert.match(html, /function videoProgressMarkup\(/);
  assert.match(html, /data-video-progress/);
  assert.match(html, /data-video-progress-fill/);
  assert.match(html, /touch-action:none/);
  assert.match(html, /videoProgressMarkup\(id\)/);
});

test("updates and seeks the custom video progress bar", () => {
  assert.match(html, /fill\.style\.width=/);
  assert.match(html, /setAttribute\("aria-valuenow"/);
  assert.match(html, /video\.currentTime=ratio\*duration/);
  assert.match(html, /addEventListener\("pointermove"/);
  assert.match(html, /event\.key==="ArrowRight"/);
});

test("shows the video progress rail only while playback is active", () => {
  const rule = html.match(/\.video-progress\{([^}]*)\}/)?.[1] || "";
  assert.match(rule, /opacity:0/);
  assert.match(rule, /visibility:hidden/);
  assert.match(rule, /pointer-events:none/);
  assert.match(
    html,
    /\.video-attachment\.video-playing \.video-progress,[\s\S]*?\.video-fullscreen\.video-playing \.video-progress\{[\s\S]*?opacity:1[\s\S]*?visibility:visible[\s\S]*?pointer-events:auto/,
  );
});

test("keeps only the duration badge on an idle video cover", () => {
  assert.match(
    html,
    /time\.textContent=\(video\.paused\|\|video\.ended\)\?[\s\S]*?:\s*formatDuration\(video\.currentTime\*1000\)/,
  );
});

test("pauses an inline video after its post leaves the viewport", () => {
  assert.match(html, /function observeJournalVideoVisibility/);
  assert.match(html, /new IntersectionObserver/);
  assert.match(
    html,
    /entry\.intersectionRatio>=\.5\)return;[\s\S]*?video\.pause\(\)/,
  );
  assert.match(html, /function refreshVideoVisibility\(\)/);
  assert.match(
    html,
    /document\.addEventListener\(\s*"scroll",[\s\S]*?scheduleVideoVisibilityRefresh/,
  );
  assert.match(
    html,
    /requestAnimationFrame\(refreshVideoVisibility\)/,
  );
  assert.match(html, /observeJournalVideoVisibility\(\)/);
});

test("releases offscreen video media and restores it when back in view", () => {
  assert.match(html, /JOURNAL_VIDEO_RELEASE_DELAY_MS\s*=\s*8000/);
  assert.match(html, /JOURNAL_VIDEO_HIDDEN_RELEASE_DELAY_MS\s*=\s*1200/);
  assert.match(html, /function releaseJournalVideoCard\(card\)/);
  assert.match(html, /video\.setAttribute\("data-video-released","1"\)/);
  assert.match(html, /video\.removeAttribute\("src"\)/);
  assert.match(html, /video\.load\(\)/);
  assert.match(html, /function restoreJournalVideoCard\(card,autoplay\)/);
  assert.match(html, /video\.setAttribute\("data-video-restoring","1"\)/);
  assert.match(html, /video\.currentTime=resumeTime/);
  assert.match(html, /scheduleJournalVideoRelease\(card/);
  assert.match(html, /document\.addEventListener\("visibilitychange"/);
});

test("supports line and paragraph spacing across matching blocks", () => {
  assert.match(html, /All paragraphs/);
  assert.match(html, /line-height: 1\.9/);
  assert.match(html, /applyPolishToType/);
});

test("opens post actions from non-interactive post areas", () => {
  assert.match(html, /\$\("timeline"\)\.addEventListener/);
  assert.match(html, /function toggleTextActions/);
  assert.match(html, /toggleTextActions\(body\)/);
  assert.match(
    html,
    /entryHead=event\.target\.closest\("\.entry-head"\)[\s\S]*?toggleTextActions\(headerBody\)/,
  );
  assert.match(html, /data-journal-expand/);
});

test("keeps permanent local media states out of the reading view", () => {
  assert.doesNotMatch(html, /return "Needs attention"/);
  assert.doesNotMatch(html, /return "Local"/);
  assert.doesNotMatch(html, /Local · Duplicate/);
});

test("separates manual Save from Send in the compact editor row", () => {
  assert.doesNotMatch(html, /id="editorV2Title"/);
  assert.match(html, /id="editorV2PreviewToggle"/);
  assert.match(html, /id="editorV2SaveDraft"[^>]*>Save</);
  assert.match(html, /id="editorV2Save"[^>]*>Send</);
  assert.match(html, /function persistEditorV2DraftNow\(\)/);
  assert.match(html, /function sendEditorV2\(\)/);
  assert.match(html, /sendEditorV2\(\);/);
  assert.match(html, /showToast\("Draft saved"\)/);
  assert.doesNotMatch(html, /Sending…/);
  assert.doesNotMatch(html, /id="editorV2Draft"/);
  assert.doesNotMatch(html, /id="editorV2Delete"/);
  assert.match(
    html,
    /\.editor-v2-preview-toggle\{[\s\S]*?margin-left:auto/,
  );
});

test("keeps page Save separate from Apply and Send", () => {
  assert.match(
    html,
    /async function saveNoteCanvasDraft\(\)[\s\S]*?persistNoteCanvasDraftNow\(\)/,
  );
  assert.doesNotMatch(html, /save\.textContent="Saving"/);
  assert.match(html, /save\.textContent=saved\?"Saved":"Save"/);
  assert.doesNotMatch(
    html,
    /async function saveNoteCanvasDraft\(\)[\s\S]*?await applyNoteCanvas\(\)/,
  );
});

test("scopes the app header away from article template covers", () => {
  assert.match(
    html,
    /\.app>header\{[\s\S]*?position:sticky/,
  );
  assert.doesNotMatch(
    html,
    /\n\s*header\{[\s\S]*?position:sticky/,
  );
  assert.match(
    html,
    /@media\(max-width:480px\)\{[\s\S]*?\.app>header\{/,
  );
});

test("clears all unfinished drafts without explanatory filler", () => {
  assert.match(html, /id="draftRecoveryClear"[^>]*>Clear</);
  assert.doesNotMatch(html, /class="draft-recovery-hint"/);
  assert.doesNotMatch(
    html,
    /Saved on this phone\. Open one to continue where you left off\./,
  );
  assert.match(html, /function clearEditorDraftsFromRecovery\(\)/);
  assert.match(html, /native\.trashAllEditorDrafts\(\)/);
  assert.match(html, /\+" cleared"/);
});

test("feeds the home widget only a privacy-safe daily count", () => {
  assert.match(html, /native\.updateJournalWidgetSnapshot\(todayCount\)/);
  assert.match(html, /item\.is_private!==true/);
  assert.match(html, /item\.is_archived!==true/);
  const start = html.indexOf("if(native.updateJournalWidgetSnapshot)");
  const end = html.indexOf('$("dateFilterButton")', start);
  const snapshotSource = html.slice(start, end);
  assert.ok(start >= 0 && end > start);
  assert.doesNotMatch(snapshotSource, /item\.body|mood|weather|place/);
});

test("keeps silent crash recovery and Add as a toggle", () => {
  assert.match(html, /draftId:editorV2State\.draftId/);
  assert.match(html, /loadEditorV2LocalDraft/);
  assert.match(html, /readEditorDraft/);
  assert.match(html, /removeEditorDraft/);
  assert.match(html, /function scheduleEditorV2Draft\(\)/);
  assert.match(html, /saveEditorV2LocalDraft\(editorV2DraftPayload\(\)\)/);
  assert.match(html, /native\.saveEditorDraft/);
  assert.match(html, /Draft restored/);
  assert.match(html, /tray\.removeAttribute\("data-mode"\)/);
  assert.doesNotMatch(html, /<span>\+<\/span>\s*Add/);
});

test("edits first photo order, live place, and mood details", () => {
  assert.match(html, /id="editorV2DetailsCover"/);
  assert.match(html, /<span>First photo<\/span>/);
  assert.match(html, /id="editorV2DetailsPlace"/);
  assert.match(html, /id="editorV2DetailsPlaceCurrent"/);
  assert.match(html, /id="editorV2DetailsMoods"/);
  assert.match(html, /data-details-cover-add="true"/);
  assert.match(html, /editorV2Root[\s\S]*querySelectorAll\("img"\)/);
  assert.match(html, /native\.setJournalEntryCover/);
  assert.match(html, /item&&item\.journal_cover_attachment_id/);
  assert.match(
    html,
    /resolved\.sort\(function\(left,right\)[\s\S]*?leftCover-rightCover/,
  );
  assert.match(html, /onJournalEntryCoverSaved:function/);
  assert.match(html, /native\.captureCurrentPlace\(ticket\)/);
  assert.doesNotMatch(html, /editorV2DetailsWeather/);
  assert.doesNotMatch(activitySource, /fun setJournalEntryWeather\(/);
  assert.match(
    activitySource,
    /fun setJournalEntryCover\(/,
  );
  assert.doesNotMatch(html, /id="editorV2DetailsStatus"/);
  assert.doesNotMatch(html, /id="editorV2DetailsStats"/);
});

test("uses collapsible Jotsy-style editor settings with thumbnails", () => {
  const start = html.indexOf('id="editorV2EditorSettingsSheet"');
  const end = html.indexOf("<section", start + 20);
  const settings = html.slice(start, end > start ? end : undefined);

  assert.match(settings, /<details class="editor-v2-settings-group">/);
  assert.match(settings, />Body text</);
  assert.match(settings, />Cards &amp; media</);
  assert.match(settings, />Behavior</);
  assert.match(settings, /id="editorV2SettingsCardThumbs"/);
  assert.match(settings, /id="editorV2SettingsImageThumbs"/);
  assert.match(settings, /id="editorV2SettingsFirstLineIndent"/);
  assert.match(settings, /id="editorV2SettingsShowWeatherMood"/);
  assert.match(settings, /id="editorV2SettingsPreviewTitle"/);
  assert.match(settings, /id="editorV2SettingsPreviewBody"/);
  assert.doesNotMatch(html, /Morning by the river/);
  assert.match(html, /function renderEditorV2SettingsPreview\(/);
  assert.doesNotMatch(settings, />Toolbar</);
  assert.match(editorCss, /editor-v2-settings-group\[open\]/);
});

test("expands the caret palette with useful Jotsy-style blocks", () => {
  assert.match(html, /action:"format:underline"/);
  assert.match(html, /action:"format:superscript"/);
  assert.match(html, /action:"format:subscript"/);
  assert.match(html, /action:"menu:indent"/);
  assert.match(html, /action:"menu:components"/);
  assert.match(html, /editorV2ContextPanelMode==="components"/);
  assert.match(html, /function editorV2HtmlElementGroups\(/);
  assert.match(html, /HTML_INSERT_ACTIONS/);
  assert.match(html, /HTML_WRAP_ACTIONS/);
  assert.match(html, /"table-3x3":/);
  assert.match(html, /"key-points":/);
  assert.match(html, /action\.indexOf\("liststyle:"\)===0/);
  assert.doesNotMatch(html, /action:"html:callout",label:"Callout"/);
});

test("closes the Phase 166B block, paste, and anchor gaps", () => {
  assert.match(editorSource, /currentBlockInfo\(\)/);
  assert.match(editorSource, /moveCurrentBlock\(direction\)/);
  assert.match(editorSource, /copyCurrentBlock\(\)/);
  assert.match(editorSource, /deleteCurrentBlock\(\)/);
  assert.match(editorSource, /handlePaste\(view, event\)/);
  assert.match(html, /id="editorV2BlockUp"/);
  assert.match(html, /id="editorV2BlockDown"/);
  assert.match(html, /id="editorV2BlockCopy"/);
  assert.match(html, /action:"menu:block"/);
  assert.match(html, /id="editorV2SettingsLetterSpacing"/);
  assert.match(html, /id="editorV2SettingsPanguSpacing"/);
  assert.match(html, /xiaoying-timeline-scroll-v2/);
  assert.match(html, /timelineVisibleAnchor\(\)/);
  assert.match(editorCss, /editor-v2-block-actions/);
});

test("silently restores an old Write draft", () => {
  assert.doesNotMatch(html, /id="editorDraftRestoreOverlay"/);
  assert.doesNotMatch(html, /Unsaved draft found/);
  assert.doesNotMatch(html, /chooseEditorV2DraftRestore/);
  assert.match(
    html,
    /editorV2State\.draftId="v2-new-"\+todayKey\(\)\+"-"\+/,
  );
  assert.match(
    html,
    /restoreSaved=\s*savedHasContent&&[\s\S]*?draftIsPageTemplate/,
  );
});

test("silently restores an existing post's stale draft", () => {
  assert.doesNotMatch(
    html,
    /Continue your draft, or open the saved journal version/,
  );
  assert.match(html, /var draftDiffers=!isNew&&/);
  assert.match(
    html,
    /restoreSaved=\s*savedHasContent&&[\s\S]*?draftIsPageTemplate/,
  );
});

test("native draft tombstones take precedence over stale localStorage", () => {
  assert.match(
    html,
    /var nativeDraftReader=native\.readEditorDraft\|\|[\s\S]*?isEditorDraftDiscarded\([\s\S]*?localStorage\.removeItem/,
  );
  assert.match(
    html,
    /deleteEditorV2DraftsForEntry\(/,
  );
  assert.match(
    activitySource,
    /fun isEditorDraftDiscarded\(draftId: String\): Boolean/,
  );
});

test("keeps background draft recovery silent", () => {
  const start = html.indexOf("onEditorDraftSaved:function");
  const end = html.indexOf("\n    onJournalLongImageSaved", start);
  const source = html.slice(start, end);

  assert.doesNotMatch(source, /Draft saved/);
  assert.doesNotMatch(source, /closeEditorV2\(\)/);
});

test("keeps result Undo visible even when applying a plan throws", () => {
  const start = html.indexOf("apply.textContent=\"Apply edit\"");
  const end = html.indexOf("var undo=document.createElement", start);
  const source = html.slice(start, end);

  assert.match(
    source,
    /try\{[\s\S]*?applyEditorV2AiPlan\(\)[\s\S]*?finally\{[\s\S]*?undo\.hidden=!\([\s\S]*?aiCommandState\(\)\.canUndo/
  );
});

test("tells the user to Send after applying an editor AI edit", () => {
  assert.match(
    html,
    /showToast\(\s*"Applied in editor\. Tap Send to update this post\."\s*\)/,
  );
});

test("keeps the first timeline title left aligned in Markdown and HTML", () => {
  assert.match(
    html,
    /\.entry-body\.markdown-rendered>\.journal-note-heading:first-child,[\s\S]*?text-align:left!important/,
  );
  assert.match(
    html,
    /\.entry-body\.html-rendered\.journal-document>p:first-child[\s\S]*?text-align:left!important/,
  );
});

test("keeps Ying result text inside the panel without horizontal scrolling", () => {
  assert.match(
    html,
    /\.ying-result\{[\s\S]*?max-width:100%;[\s\S]*?overflow-x:clip/,
  );
  assert.match(
    html,
    /\.ying-chat-turn li\{[\s\S]*?overflow-wrap:anywhere;word-break:break-word/,
  );
  assert.match(
    html,
    /\.ying-chat-turn\{[\s\S]*?grid-template-columns:minmax\(0,1fr\)/,
  );
  assert.match(
    html,
    /\.ying-chat-turn p,\.ying-chat-turn \[data-ying-chat-copy\]\{[\s\S]*?white-space:pre-wrap;overflow-wrap:anywhere;word-break:break-word/,
  );
  assert.match(
    html,
    /\.ying-result \.memory-answer\{[\s\S]*?overflow-wrap:anywhere;word-break:break-word/,
  );
  assert.match(html, /displayPrompt:String\(prompt\|\|""\)\.trim\(\)/);
  assert.match(
    yingCoordinatorSource,
    /YingRequestDisplay\.sanitize\(/,
  );
  assert.match(
    yingSessionStoreSource,
    /YingRequestDisplay\.sanitize\(/,
  );
});

test("keeps Ying inside the keyboard-safe viewport", () => {
  assert.match(
    html,
    /\.ying-sheet\{[\s\S]*?max-height:min\(\s*65dvh,\s*calc\(\s*100dvh\s*-\s*var\(--keyboard-bottom,0px\)\s*-\s*var\(--safe-top,0px\)\s*-\s*16px\s*\)\s*\)/,
  );
  assert.match(
    html,
    /\.ying-head\{[\s\S]*?display:grid;grid-template-columns:minmax\(0,1fr\) auto/,
  );
  assert.match(
    html,
    /\.ying-sheet\[data-size="work"\]\{\s*height:65dvh\s*\}/,
  );
  assert.match(
    html,
    /\.ying-chat-view,\.ying-composer,\.ying-input-card\{[\s\S]*?min-width:0;max-width:100%/,
  );
});

test("moves compact Ying chrome inside the visible input card", () => {
  assert.match(html, /id="yingHead"/);
  assert.match(
    html,
    /function positionYingHeader\(/,
  );
  assert.match(
    html,
    /input\.insertBefore\(head,input\.firstChild\)/,
  );
  assert.match(
    html,
    /sheet\.insertBefore\(head,chat\)/,
  );
});

test("restores centralized Polish rules with saved draft HTML", () => {
  assert.match(html, /var savedHtml=String\(saved\.html\)/);
  assert.match(html, /parsePolishStyleBlock\(\s*savedHtml/);
  assert.match(html, /editorV2State\.polishRules=savedPolish\.ok/);
});

test("round-trips applied AI styles through a saved draft payload", () => {
  const items = [
    { attachmentId: "photo-a", polishId: "xy-photo-a" },
    { attachmentId: "photo-b" },
  ];
  const appliedHtml =
    '<h2 data-block-id="blk-title" data-component-role="lead">Title</h2>' +
    '<figure data-block-id="blk-gallery" data-media-layout="grid" ' +
    'data-component-role="photo-pair" data-media-items="' +
    encodeURIComponent(JSON.stringify(items)) +
    '"><img data-attachment-id="photo-a">' +
    '<img data-attachment-id="photo-b"></figure>';
  const draft = JSON.parse(
    JSON.stringify({
      editor: "v2",
      draftId: "draft-persist",
      themeId: "quiet-rose",
      html:
        appliedHtml +
        buildJournalThemeStyleBlock(
          "quiet-rose",
          "p { color: #332d2f; }",
        ) +
        buildPolishStyleBlock({
          "xy-block": "margin-bottom: .6em",
          "xy-photo-a": "border-radius: 20px",
        }),
    }),
  );

  const theme = parseJournalThemeStyleBlock(draft.html);
  const polish = parsePolishStyleBlock(draft.html);
  assert.equal(draft.editor, "v2");
  assert.equal(draft.themeId, "quiet-rose");
  assert.equal(theme.ok, true);
  assert.equal(theme.themeId, "quiet-rose");
  assert.equal(polish.ok, true);
  assert.deepEqual(polish.rules, {
    "xy-block": "margin-bottom: .6em",
    "xy-photo-a": "border-radius: 20px",
  });
  assert.match(draft.html, /data-component-role="lead"/);
  assert.match(draft.html, /data-component-role="photo-pair"/);
  assert.match(draft.html, /data-media-layout="grid"/);
  const savedItems = JSON.parse(
    decodeURIComponent(
      draft.html.match(/data-media-items="([^"]+)"/)[1],
    ),
  );
  assert.equal(savedItems[0].polishId, "xy-photo-a");
});

test("keeps fused page CSS when its root is xy-fused-page", () => {
  const css =
    ".xy-littleh-page.xy-fused-page { color: #332d2f; }\n" +
    ".xy-fused-page p { margin-bottom: 6px; }";
  const parsed = parseJournalThemeStyleBlock(
    buildJournalThemeStyleBlock("fused-journal", css, true),
  );
  assert.equal(parsed.ok, true);
  assert.equal(parsed.scoped, true);
  assert.equal(parsed.scopedCss, css);

  const unsafe = parseJournalThemeStyleBlock(
    buildJournalThemeStyleBlock(
      "fused-journal",
      ".xy-fused-page p { color: red; }\nbody { display:none; }",
      true,
    ),
  );
  assert.equal(unsafe.ok, false);
});

test("upgrades legacy fused dividers before rendering saved posts", () => {
  assert.match(
    html,
    /window\.XiaoyingFusedTemplate\.normalizeEndMarks\(source\)/,
  );
});

test("uses versioned appearance typography overrides for journal text", () => {
  assert.match(html, /--reading-base-font-size:20px/);
  assert.match(
    html,
    /\.entry-body\{[\s\S]*?font-size:calc\(var\(--reading-base-font-size\)\*var\(--reading-font-scale\)\);[\s\S]*?line-height:var\(--reading-line-height\)/,
  );
  assert.match(html, /--reading-font-scale:1/);
  assert.match(html, /--reading-line-height:1\.72/);
  assert.match(
    documentCss,
    /\.entry-body\.journal-document\{[\s\S]*?font-size:calc\(var\(--reading-base-font-size,20px\)\*var\(--reading-font-scale\)\);[\s\S]*?line-height:1\.68/,
  );
  assert.match(
    documentCss,
    /\.entry-body\.journal-document\[data-theme="plain"\]\{[\s\S]*?font-size:calc\(var\(--reading-base-font-size,20px\)\*var\(--reading-font-scale\)\)/,
  );
  assert.match(
    documentCss,
    /\.journal-document h1\{[\s\S]*?font-size:calc\(30px\*var\(--reading-font-scale\)\)/,
  );
  assert.match(
    documentCss,
    /\.journal-document h2\{[\s\S]*?font-size:calc\(24px\*var\(--reading-font-scale\)\)/,
  );
  assert.match(
    documentCss,
    /\.journal-document h3\{[\s\S]*?font-size:calc\(20px\*var\(--reading-font-scale\)\)/,
  );
  assert.match(documentCss, /\.journal-document p\{margin:0 0 \.9em\}/);
});

test("adds in-block find and replace with one-step replacement history", () => {
  assert.match(html, /id="editorV2Find"/);
  assert.match(html, /id="editorV2FindPanel"/);
  assert.match(html, /id="editorV2ReplaceAll"/);
  assert.match(html, /function editorV2FindStep\(reverse\)/);
  assert.match(html, /function replaceAllEditorV2Find\(\)/);
  assert.match(editorSource, /findText\(query, afterPosition = -1, reverse = false\)/);
  assert.match(editorSource, /replaceAllFind\(query, replacement\)/);
  assert.match(editorSource, /replacementRanges\(/);
});

test("preserves Markdown scroll and caret context across mode changes", () => {
  assert.match(html, /function editorV2ScrollRatio\(\)/);
  assert.match(html, /function setEditorV2ScrollRatio\(ratio\)/);
  assert.match(html, /editorV2MarkdownCaretRatio/);
  assert.match(html, /input\.setSelectionRange\(caret,caret\)/);
  assert.match(html, /setEditorV2ScrollRatio\(editorV2MarkdownScrollRatio\)/);
});

test("honors heading TOC and timeline scroll appearance preferences", () => {
  assert.match(
    html,
    /var tocEnabled=\(appearanceState\.readingStyle\|\|\{\}\)\s*\.headingToc!==false/,
  );
  assert.match(html, /function readTimelineScrollPosition\(\)/);
  assert.match(html, /function saveTimelineScrollPosition\(\)/);
  assert.match(html, /xiaoying-timeline-scroll-v1/);
  assert.match(
    html,
    /window\.addEventListener\(\s*"scroll",\s*saveTimelineScrollPosition/,
  );
  assert.match(
    html,
    /var title=String\(node\.textContent\|\|""\)\.trim\(\);[\s\S]*?if\(!title\)return;[\s\S]*?headings\.push/,
  );
});

test("applies themes to the live editor and keeps timeline Write posts flat", () => {
  assert.match(html, /root\.classList\.add\("journal-document"\)/);
  assert.match(html, /root\.setAttribute\(\s*"data-theme"/);
  assert.match(html, /padding:3px 2px 4px/);
  assert.match(html, /margin:0 0 1px/);
});

test("contains the compact primary editor actions", () => {
  assert.match(html, /id="editorV2Ying"/);
  assert.match(html, /id="editorV2Polish"/);
  assert.match(html, /id="editorV2Markdown"/);
  assert.match(html, /id="editorV2Html"/);
  assert.match(
    html,
    /editor-v2-ying-mark[\s\S]*>MA<[\s\S]*>ME<[\s\S]*>MD<[\s\S]*>MP<[\s\S]*>PO<[\s\S]*>PB</,
  );
  assert.match(
    html,
    /grid-template-columns:repeat\(4,minmax\(0,1fr\)\)/,
  );
  assert.match(html, /id="editorV2Insert"[^>]*hidden>Add</);
  assert.match(html, /id="editorV2Html"[^>]*hidden>HTML</);
  assert.match(html, /\.editor-v2-tray\{[\s\S]*position:relative/);
  const attachStart = html.indexOf("function renderEditorV2InsertTray(tray)");
  const attachEnd = html.indexOf("function startEditorV2Picker", attachStart);
  const attachTray = html.slice(attachStart, attachEnd);
  assert.match(attachTray, /\["image","Photo"\]/);
  assert.match(attachTray, /\["gallery","Gallery"\]/);
  assert.match(attachTray, /\["video","Video"\]/);
  assert.match(attachTray, /\["music","Music"\]/);
  assert.doesNotMatch(attachTray, /\["html","HTML"\]/);
  assert.doesNotMatch(attachTray, /\["symbols","Symbols"\]/);
  assert.doesNotMatch(attachTray, /["`]html:/);
  assert.doesNotMatch(attachTray, /["`]symbol:/);
  assert.doesNotMatch(
    html,
    /\.editor-v2-tray\{[\s\S]*?max-height:190px[\s\S]*?\}/,
  );
});

test("exposes Write sharing, MA, details and editor settings", () => {
  assert.match(html, /id="editorV2Share"/);
  assert.match(html, /id="editorV2More"/);
  assert.match(html, /data-editor-share-target="wechat"/);
  assert.match(html, /data-editor-share-target="more"/);
  assert.match(html, /data-editor-share-target="copy"/);
  assert.match(html, /data-editor-more-action="details"/);
  assert.doesNotMatch(html, /data-editor-more-action="note-canvas"/);
  assert.match(html, /id="editorV2Polish"[^>]*>MA</);
  assert.doesNotMatch(html, /data-editor-more-action="apply-template"/);
  assert.doesNotMatch(html, /Apply template/);
  assert.match(html, /data-editor-more-action="template"/);
  assert.match(html, /data-editor-more-action="settings"/);
  assert.match(html, /id="editorV2DetailsSheet"/);
  assert.match(html, /id="editorV2DetailsCover"/);
  assert.match(html, /id="editorV2DetailsPlace"/);
  assert.match(html, /id="editorV2DetailsMoods"/);
  assert.match(html, /id="editorV2TemplateSheet"/);
  assert.match(html, /function openEditorV2SaveTemplate\(\)/);
  assert.match(html, /function saveEditorV2AsTemplate\(\)/);
  assert.match(html, /function openNoteCanvas\(options\)/);
  assert.match(html, /function applyNoteCanvas\(options\)/);
  assert.match(html, /function undoEditorV2Canvas\(\)/);
  assert.match(html, /MA change undone/);
  assert.match(html, /id="noteCanvas"/);
  assert.match(html, /id="noteCanvasSource"/);
  assert.match(html, /id="noteCanvasPreview"/);
  assert.doesNotMatch(html, /id="noteCanvasModules"/);
  assert.match(html, /id="noteCanvasUndo"/);
  assert.match(html, /id="noteCanvasTemplate"/);
  assert.match(html, /id="noteCanvasTheme"/);
  assert.match(html, /data-note-canvas-theme="light"/);
  assert.match(html, /data-note-canvas-theme="dark"/);
  assert.doesNotMatch(html, /id="noteCanvasResizer"/);
  assert.doesNotMatch(html, /id="noteCanvasSourceToggle"/);
  assert.match(html, /id="noteCanvasSourcePane"/);
  assert.match(html, /id="noteCanvasPreviewPane"/);
  assert.match(html, /id="noteCanvasChangeLayer"/);
  assert.match(html, /id="noteCanvasSourceLocator"/);
  assert.match(html, /function noteCanvasUndoStep\(\)/);
  assert.match(html, /function noteCanvasLocatePreviewFromSource\(\)/);
  assert.match(html, /function noteCanvasPreviewTextAt\(article,offset\)/);
  assert.match(html, /function scrollNoteCanvasSourceCaretIntoView\(index\)/);
  assert.match(html, /function showNoteCanvasSourceLocator\(index\)/);
  assert.match(html, /function applyNoteCanvasPreviewTypography\(\)/);
  assert.match(html, /"--reading-font-scale"/);
  assert.match(html, /"--paragraph-gap"/);
  assert.match(html, /className="xy-locate-range"/);
  assert.match(html, /marker\.style\.position="absolute"/);
  assert.doesNotMatch(html, /\.surroundContents\(marker\)/);
  assert.doesNotMatch(html, /function startNoteCanvasResize\(event\)/);
  assert.doesNotMatch(html, /id="noteCanvasSourceStatus"/);
  assert.match(html, /\.note-canvas-module svg\{/);
  assert.match(
    html,
    /\.note-canvas-source\{[\s\S]*?touch-action:pan-x pan-y/,
  );
  const locateSourceStart = html.indexOf(
    "function noteCanvasLocateSourceFromPreview()",
  );
  const locateSourceEnd = html.indexOf(
    "function scheduleNoteCanvasLocate(",
    locateSourceStart,
  );
  const locateSource = html.slice(locateSourceStart, locateSourceEnd);
  assert.match(locateSource, /showNoteCanvasSourceLocator\(sourceIndex\)/);
  assert.doesNotMatch(locateSource, /setSelectionRange/);
  assert.match(locateSource, /range\.setEnd\(selection\.anchorNode,selection\.anchorOffset\)/);
  assert.match(locateSource, /range\.toString\(\)\.length/);
  assert.match(html, /marker\.dataset\.sourceIndex=String\(index\)/);
  assert.match(html, /noteCanvasSourceScrollGuard=true/);
  assert.match(
    html,
    /if\(!noteCanvasSourceScrollGuard\)hideNoteCanvasSourceLocator\(\)/,
  );
  assert.doesNotMatch(html, /id="editorV2HtmlTemplateMenu"/);
  assert.match(html, /journal-note-canvas\.js/);
  assert.match(html, /journal-littleh-page-templates\.js/);
  assert.match(editorSource, /const CanvasBlock = Node\.create/);
  assert.match(editorSource, /tag: "div\[data-canvas-block\]"/);
  assert.match(html, /appearanceState\.templates\.items=/);
  assert.match(html, /function openEditorV2EditorSettings\(\)/);
  assert.match(html, /\.setup\{[\s\S]*?z-index:230/);
  assert.match(html, /native\.shareTextToPackage/);
  assert.doesNotMatch(html, /data-editor-more-action="starters"/);
  assert.doesNotMatch(html, /function openEditorV2Starters\(\)/);
  assert.match(
    activitySource,
    /fun shareTextToPackage\(\s*text: String,\s*packageName: String/s,
  );
});

test("applies Little H page templates without flattening their original design", () => {
  const applyStart = html.indexOf("async function applyNoteCanvas(options)");
  const applyEnd = html.indexOf("function resetEditorV2ThemeCss()", applyStart);
  const applySource = html.slice(applyStart, applyEnd);
  assert.match(applySource, /sanitizeSnippetInnerHtml\(raw\)/);
  assert.match(applySource, /wrapSnippetHtml\(\{/);
  assert.match(applySource, /key:"littleh-page:"/);
  assert.match(applySource, /pageCssForStyle\(/);
  assert.match(applySource, /applyEditorV2Theme\(\)/);
  assert.match(html, /adaptPageTemplate\(/);
  assert.match(html, /Current post arranged in/);
  assert.match(html, /function applyPageTemplateToCurrentEditor/);
  assert.match(html, /function setNoteCanvasPageEdit/);
  assert.match(html, /openNoteCanvas\(\{pageEdit:true\}\)/);
  assert.match(
    html,
    /\.note-canvas \.note-canvas-source-pane\{\s*display:none/,
  );
  assert.match(html, /openOptions\.pageEditor===true/);
  assert.match(html, /expandSnippetHtml\(current\)/);
  assert.match(
    html,
    /\.journal-html-snippet\{[^}]*width:100%[^}]*outline:0/s,
  );
  assert.match(
    html,
    /\.journal-html-snippet>\.xy-littleh-page \.wrap\{[^}]*max-width:none/s,
  );
  assert.match(html, /planned\.nextPageTemplateId/);
  assert.match(html, /planned\.nextPageColorMode\|\|"light"/);
  assert.match(
    html,
    /planned\.nextPageColorMode\|\|"light",\s*editorV2State\.html,\s*\{\s*designIntent:planned\.nextPageDesignIntent\|\|"balanced",\s*aiUndo:editorV2AiTemplateUndo\s*\}/,
  );
  assert.match(html, /String\(baseHtml\|\|api\.getHtml\(\)\|\|""\)/);
  assert.match(
    html,
    /var current=editorV2State\.api\.getHtml\(\);\s*if\(window\.XiaoyingEditorV2\.expandPortraitSnippets\)\{[\s\S]*?\}\s*if\(\s*noteCanvasIsPageSource\(current\)&&[\s\S]*?current=window\.XiaoyingEditorV2\.expandSnippetHtml\(current\)/,
  );
  assert.match(
    html,
    /var pageSnippet=event\.target\.closest\("\.journal-html-snippet"\);[\s\S]*?openNoteCanvas\(\{pageEdit:true\}\)/,
  );
  assert.match(html, /function editorV2PageSourceForEditing\(/);
  assert.match(
    html,
    /if\(!noteCanvasIsPageSource\(value\)\)\{\s*return typeof editor\.wrapPortraitSnippets==="function"\s*\?editor\.wrapPortraitSnippets\(value\)/,
  );
  assert.match(html, /new DOMParser\(\)/);
  assert.match(html, /querySelectorAll\("\[data-fused-block\]"\)/);
  assert.match(html, /editingRoot\.innerHTML/);
  assert.match(
    html,
    /html=editorV2PageSourceForEditing\([\s\S]*?entryThemeId/,
  );
  assert.match(
    html,
    /var outgoingHtml=editorV2HtmlWithPolish\(\);[\s\S]*?prepareEditorV2SendAttachments\(\s*outgoingHtml/,
  );
  assert.match(
    html,
    /function updateEditorV2EntryLocally\(\)[\s\S]*?var html=editorV2HtmlWithPolish\(\)/,
  );
  assert.match(
    html,
    /var pageTemplate=!!\(template&&template\.pageTemplate\)\|\|[\s\S]*?noteCanvasIsPageSource\(raw\)/,
  );
  assert.match(
    html,
    /var pageSource=noteCanvasIsPageSource\(current\);[\s\S]*?\/\^littleh-\/\.test/,
  );
  assert.match(html, /var draftIsPageTemplate=/);
  assert.match(
    html,
    /!\/\^littleh-\/\.test\(entryThemeId\)\|\|[\s\S]*?draftIsPageTemplate/,
  );
  assert.match(
    html,
    /source=editor\.expandSnippetHtml\(source\)/,
  );
  assert.match(
    html,
    /var html=window\.XiaoyingEditorV2\.expandSnippetHtml\([\s\S]*?entry\.body_html/,
  );
  assert.match(html, /sourceWithPageTheme\(/);
  assert.match(
    html,
    /data-component-role="media-slot"[\s\S]*?startPageTemplateImagePicker/,
  );
  assert.match(
    html,
    /\$\("editorV2Save"\)\.onclick=async function\(\)\{[\s\S]*?noteCanvasState&&!\$\("noteCanvas"\)\.hidden[\s\S]*?await applyNoteCanvas\(\)/,
  );
  assert.match(html, /id="noteCanvasSave"[^>]*>Save</);
  assert.match(
    html,
    /async function saveNoteCanvasDraft\(\)[\s\S]*?persistNoteCanvasDraftNow\(\)/,
  );
  assert.match(
    html,
    /var hasPageTemplate=!!host\.querySelector\("\.xy-littleh-page"\)/,
  );
  assert.match(
    html,
    /if\(!hasPageTemplate\|\|!node\.closest\("\.xy-littleh-page"\)\)\{[\s\S]*?journal-note-heading/,
  );
  assert.match(
    html,
    /function insertEditorV2IncomingFiles\(files,selectedFiles\)/,
  );
  assert.match(
    html,
    /var selected=Array\.isArray\(selectedFiles\)\?selectedFiles:\[\]/,
  );
  const loadTimelineStart = activitySource.indexOf(
    "private fun loadTimeline()",
  );
  const loadTimelineEnd = activitySource.indexOf(
    "private fun localDraftFile(",
    loadTimelineStart,
  );
  const loadTimelineSource = activitySource.slice(
    loadTimelineStart,
    loadTimelineEnd,
  );
  assert.match(loadTimelineSource, /timelineLoadLock/);
  assert.match(loadTimelineSource, /timelineScheduler\.scheduleLocal \{/);
  assert.match(
    loadTimelineSource,
    /runCatching \{ localTimelinePayload\(\) \}/,
  );
  assert.match(loadTimelineSource, /mainHandler\.post \{/);
  assert.doesNotMatch(
    loadTimelineSource,
    /emit\("onTimeline", localTimelinePayload\(\)\)/,
  );
  assert.match(
    loadTimelineSource,
    /local\.onSuccess \{[\s\S]*?emit\("onTimeline", it\)[\s\S]*?callbacks\.forEach \{ it\(\) \}/,
  );
  const submitTextStart = activitySource.indexOf("private fun submitText(");
  const submitTextEnd = activitySource.indexOf(
    "private fun agentDraftJson(",
    submitTextStart,
  );
  const submitTextSource = activitySource.slice(
    submitTextStart,
    submitTextEnd,
  );
  assert.match(
    submitTextSource,
    /loadTimelineWithLocalCallback \{[\s\S]*?onEditorSubmitted/,
  );
  assert.ok(
    submitTextSource.indexOf("loadTimelineWithLocalCallback") <
      submitTextSource.indexOf('"onEditorSubmitted"'),
  );
  assert.match(
    html,
    /mode==="image"&&editorV2UsesPageTemplate\(\)[\s\S]*?insertPageTemplateImageAtSlot/,
  );
  assert.match(
    html,
    /Array\.isArray\(payload\.incoming\)\?payload\.incoming:\[\]/,
  );
  assert.match(
    html,
    /var isPageTemplate=rendered\.isHtml&&[\s\S]*?xy-littleh-page/,
  );
  assert.match(html, /var isLong=!isPageTemplate&&/);
  assert.match(
    html,
    /async function editorV2TemplateSourceHtml\(source\)[\s\S]*?var hydratedSource=editorV2HydrateRichDocument\([\s\S]*?if\(String\(hydratedSource\.html\|\|""\)\.trim\(\)\)return hydratedSource\.html;[\s\S]*?markdownToHtml/,
  );
  assert.match(
    html,
    /var currentSource=noteCanvasIsPageSource\([\s\S]*?noteCanvasState\.originalSource[\s\S]*?\?\s*\$\("noteCanvasSource"\)\.value[\s\S]*?:\s*\([\s\S]*?editorV2State\.api[\s\S]*?getHtml\(\)/,
  );
  assert.match(html, /function editorV2AiAvailablePageTemplates/);
  assert.match(html, /function editorV2AiPageTemplateGuides/);
  assert.match(html, /function editorV2AiSnapshot\(overrides\)/);
  assert.doesNotMatch(html, /editorV2State\.api\.snapshotForAi\(\)/);
  assert.match(html, /availablePageTemplates:editorV2AiAvailablePageTemplates\(\)/);
  assert.match(html, /reflective long-form diary/);
  assert.match(html, /the post contains video/);
  assert.match(html, /pageTemplateGuides:editorV2AiPageTemplateGuides\(\)/);
  assert.match(html, /id:"fused-journal"/);
  assert.match(html, /label:"Sakura Fusion"/);
  assert.match(html, /\["smart-page","仅换模板"\]/);
  assert.match(html, /function yingLayoutTemplateChoices\(\)/);
  assert.doesNotMatch(html, /var templateActions=hasSelection/);
  assert.match(html, /Act as Ying Layout Director/);
  assert.match(html, /never substitute fused-journal for an explicitly requested newer template/);
  assert.match(html, /roadbook for a practical ride or route log/);
  assert.match(html, /daily-leaf for a soft single-day diary/);
  assert.match(html, /sakura-daybook for everyday life mixes/);
  assert.match(html, /apply_page_template 计划/);
  assert.match(html, /自动套用 Long journal 浅色模板/);
  assert.match(html, /自动套用 Travel story 游记浅色模板/);
  assert.match(html, /action==="daily-leaf"/);
  assert.match(html, /action==="roadbook"/);
  assert.match(html, /action==="sakura-daybook"/);
  assert.match(html, /自动套用 Daily Leaf 浅色模板/);
  assert.match(html, /自动套用 Roadbook 浅色模板/);
  assert.match(html, /自动套用 Sakura Daybook 浅色模板/);
  assert.match(
    editorSource,
    /function updatePageTemplateImages\(media, preferredSlot = -1\)/,
  );
  assert.match(editorSource, /updatePageTemplateImages\(visual\)/);
  assert.match(editorSource, /insertPageTemplateImageAtSlot/);
  assert.match(editorSource, /onPickPageTemplateImage/);
  assert.match(editorSource, /setNodeMarkup\(/);
  assert.match(
    editorSource,
    /type\.name !== "htmlSnippet"[\s\S]*?xy-littleh-page/,
  );
  assert.match(
    editorSource,
    /const tag = node\.tagName\.toUpperCase\(\)[\s\S]*?SNIPPET_TAGS\.has\(tag\)/,
  );
  assert.match(
    html,
    /node\.closest\("\.xy-littleh-page"\)[\s\S]*?setAttribute\("src",templateSource\)[\s\S]*?return;/,
  );
  assert.match(html, /startPageTemplateImagePicker\(/);
  assert.match(html, /"note-canvas-image"/);
  assert.match(html, /article\.addEventListener\("pointerdown",openPageImageSlot/);
  assert.match(html, /insertPageTemplateImages\(/);
  assert.match(html, /function noteCanvasPageTheme\(source\)/);
  assert.match(html, /function setNoteCanvasPageTheme\(/);
  assert.match(html, /data-littleh-theme/);
  assert.match(html, /noteCanvasState\.pageTheme/);

  assert.match(html, /function editorV2UsesPageTemplate\(\)/);
  assert.match(
    html,
    /buildJournalThemeStyleBlock\([\s\S]*?editorV2UsesPageTemplate\(\)/,
  );
  assert.match(
    html,
    /variant\.pageTemplate[\s\S]*?pageCssForStyle\(variant\.id\)/,
  );
  assert.match(html, /"html-template-littleh-"/);
});

test("keeps local timeline loads free from remote sync and media backfill", () => {
  assert.match(
    activitySource,
    /private val timelineExecutor = Executors\.newSingleThreadExecutor\(\)/,
  );
  const localStart = activitySource.indexOf(
    "private fun loadTimelineWithLocalCallback(",
  );
  const localEnd = activitySource.indexOf(
    "private fun localDraftFile(",
    localStart,
  );
  const localSource = activitySource.slice(localStart, localEnd);
  assert.match(localSource, /timelineScheduler\.scheduleLocal \{/);
  assert.match(localSource, /scheduleRemoteTimelineRefresh\(\)/);
  assert.doesNotMatch(localSource, /cacheTimelineMedia\(filtered\)/);

  const remoteStart = activitySource.indexOf(
    "private fun scheduleRemoteTimelineRefresh()",
  );
  const remoteEnd = activitySource.indexOf(
    "private fun localDraftFile(",
    remoteStart,
  );
  const remoteSource = activitySource.slice(remoteStart, remoteEnd);
  assert.match(remoteSource, /timelineScheduler\.scheduleRemote \{/);
  assert.doesNotMatch(remoteSource, /ioExecutor\.execute \{/);
  assert.match(remoteSource, /scheduleTimelineMediaCache\(filtered\)/);
  assert.match(
    remoteSource,
    /timelineScheduler\.scheduleLocal \{[\s\S]*?localTimelinePayload\(\)/,
  );

  const mediaStart = activitySource.indexOf(
    "private fun scheduleTimelineMediaCache(",
  );
  const mediaEnd = activitySource.indexOf(
    "private fun localDraftFile(",
    mediaStart,
  );
  const mediaSource = activitySource.slice(mediaStart, mediaEnd);
  assert.match(
    mediaSource,
    /timelineScheduler\.scheduleMedia \{[\s\S]*?cacheTimelineMedia\(payload\)/,
  );
  assert.match(
    activitySource,
    /JournalTimelineMediaPrefetchPolicy\.plan\(/,
  );
});

test("keeps Ying and MA as separate dock entries", () => {
  assert.match(
    html,
    /id="editorV2Ying"[^>]*aria-label="Edit current post with Ying"/,
  );
  assert.match(html, /class="editor-v2-ying-mark"/);
  assert.match(
    html,
    /id="editorV2Polish"[^>]*data-editor-mode="studio"[^>]*>MA</,
  );
  assert.match(
    html,
    /id="editorV2Insert"[\s\S]*id="editorV2Ying"[\s\S]*id="editorV2Polish"[^>]*>MA<[\s\S]*id="editorV2Media"[^>]*>ME<[\s\S]*id="editorV2Markdown"[^>]*>MD<[\s\S]*id="editorV2MindMap"[^>]*>MP<[\s\S]*id="editorV2Tools"[^>]*>PO<[\s\S]*id="editorV2Export"[^>]*>PB</,
  );
  assert.doesNotMatch(html, /data-editor-ai-mode=/);
  assert.doesNotMatch(html, /data-polish-panel=/);
});

test("keeps the Write top bar breathable and the placeholder quiet", () => {
  assert.match(html, /id="editorV2Find"[^>]*aria-expanded="false" hidden>/);
  assert.match(html, /id="editorV2Share"[^>]*aria-expanded="false" hidden>/);
  assert.match(html, /data-editor-more-action="share"/);
  assert.match(html, /action==="share"\)\{\s*openEditorV2ShareMenu\(\)/);
  assert.match(html, /\.editor-v2-bar button\[hidden\]\{display:none\}/);
  assert.match(
    html,
    /\.editor-v2-preview-toggle\{[\s\S]*?color:var\(--muted\)!important/,
  );
  assert.match(
    html,
    /\.editor-v2-preview-toggle\[aria-pressed="true"\]\{\s*color:var\(--pink\)!important/,
  );
  assert.match(
    html,
    /\.editor-v2-save-draft\{\s*color:var\(--text\)!important/,
  );
  assert.match(
    html,
    /\.xy-editor-v2-prose p\.is-editor-empty:first-child::before\{[\s\S]*?color:var\(--muted\);pointer-events:none/,
  );
});

test("keeps deterministic style actions in the required hierarchy", () => {
  assert.match(
    html,
    /function editorV2StylePrimaryChoices\(\)[\s\S]*?\["theme:plain","Plain"\][\s\S]*?\["template:article","Article template"\][\s\S]*?\["preset:reading-paper","CSS Template"\][\s\S]*?\["style:capture","Reference"\][\s\S]*?\["style:custom","Custom CSS"\][\s\S]*?\["style:more","More"\]/,
  );
  assert.match(
    html,
    /function editorV2StyleMoreChoices\(\)[\s\S]*?\["style:smart-layout","Smart Layout"\][\s\S]*?\["theme:sakura-paper","Sakura Paper"\][\s\S]*?moreStylePresets/,
  );
  assert.match(html, /\["style:element","Selected element"\]/);
  assert.match(html, /\["style:whole-post","Whole post"\]/);
  assert.doesNotMatch(
    html,
    /mode==="style"[\s\S]*?\["theme:sakura-paper","Sakura Paper"\][\s\S]*?\]/,
  );
});

test("keeps Polish HTML and CSS exclusive and scopes editor Y to the post", () => {
  assert.match(html, /data-editor-polish-tab="html"/);
  assert.match(html, /data-editor-polish-tab="css"/);
  assert.match(html, />HTML<\/button>/);
  assert.match(html, />CSS<\/button>/);
  assert.match(html, /var editorV2PolishTab = "html"/);
  assert.match(
    html,
    /data-editor-polish-tab="html"[\s\S]*?selected==="html"\?"true":"false"/,
  );
  assert.match(
    html,
    /data-editor-polish-tab="css"[\s\S]*?selected==="css"\?"true":"false"/,
  );
  assert.doesNotMatch(html, /data-ying-layout-label|editorV2YingLayout|openYingFromYi/);
  assert.doesNotMatch(html, /editor-v2-polish-scope/);
  assert.doesNotMatch(html, /editorV2YiPanelOpen|editorV2YiTemplatesOpen/);
  assert.doesNotMatch(html, /data-yi-choice|data-yi-template/);
  assert.doesNotMatch(html, /Local templates|AI one-click/);
  assert.match(
    html,
    /id="editorV2Ying"[^>]*aria-label="Edit current post with Ying"/,
  );
  assert.match(html, /postScope:"current-post"/);
  assert.match(yingContextAssemblerSource, /val postScope =/);
  assert.match(yingAgentLoopSource, /scoped to the open post only/);
  assert.match(html, /function runEditorV2HtmlAction\(/);
  assert.match(html, /function runEditorV2HtmlWrapAction\(/);
  assert.doesNotMatch(html, /function runEditorV2HtmlConfigAction\(/);
  assert.doesNotMatch(html, /html-config:/);
  assert.doesNotMatch(html, /\["Article starter","html:article-starter"\]/);
  assert.match(html, /function editorV2HtmlElementGroups\(/);
  assert.match(html, /action:"html-wrap:"\+item\.id/);
  assert.match(html, /label:"Selected text"/);
  assert.match(html, /editor-v2-context-group/);
  assert.match(html, /function editorV2TableHtml\(/);
  assert.match(editorSource, /insertSnippetHtml\(html\)/);
  assert.match(editorSource, /wrapSelectionWithRole\(role, href = ""\)/);
  assert.doesNotMatch(html, /function applyEditorV2CssQuickAction\(/);
  assert.match(html, /function applyEditorV2SakuraPack\(/);
  assert.doesNotMatch(html, /applyEditorV2YingLayout|native\.planJournalLayout/);
  assert.match(html, /editorV2LayoutVariantCss/);
  assert.match(html, /function editorV2LayoutAudit\(/);
  assert.match(html, /scrollWidth>content\.clientWidth/);
  assert.match(html, /undoEditorV2ThemeChange/);
  assert.match(html, /imageEmphasis/);
  assert.match(html, /Save as style/);
  const trayStart = html.indexOf("function renderEditorV2Tray");
  const trayEnd = html.indexOf("function closeEditorV2", trayStart);
  assert.ok(trayStart >= 0 && trayEnd > trayStart);
  assert.doesNotMatch(
    html.slice(trayStart, trayEnd),
    /\["divider","Divider"\]/,
  );
  const polishStart = html.indexOf(
    "function renderEditorV2PolishTray",
  );
  const polishEnd = html.indexOf(
    "function renderEditorV2Tray",
    polishStart,
  );
  assert.ok(polishStart >= 0 && polishEnd > polishStart);
  const polish = html.slice(polishStart, polishEnd);
  assert.doesNotMatch(polish, /From Link|More styles/);
  assert.match(polish, /editorV2PolishTab==="html"[\s\S]*?renderEditorV2HtmlLibrary\(tray\)/);
  assert.match(polish, /editorV2WholePostStyles\(\)/);
  assert.match(polish, /action==="post:components"[\s\S]*?renderEditorV2CssComponents\(tray\)/);
  assert.doesNotMatch(polish, /Article starter/);
  assert.doesNotMatch(polish, /data-polish-scope/);
  assert.doesNotMatch(polish, /HTML_INSERT_ACTIONS|HTML_WRAP_ACTIONS/);
  assert.doesNotMatch(polish, /html:library|html:reference/);
});

test("renders a clearly visible divider", () => {
  assert.match(
    documentCss,
    /\.journal-document hr\{[\s\S]*?border-top:2px solid var\(--accent/,
  );
});

test("shows only CSS quick actions on rich-text selection", () => {
  const callbackStart = html.indexOf(
    "onSelectionChange:function(selection){",
  );
  assert.ok(callbackStart >= 0);
  const callbackEnd = html.indexOf(
    "\n        }",
    callbackStart,
  );
  assert.ok(callbackEnd > callbackStart);
  const selectionCallback = html.slice(
    callbackStart,
    callbackEnd,
  );
  assert.match(
    selectionCallback,
    /editorV2SelectionToolbar"\)\.hidden=!show/,
  );
  assert.doesNotMatch(selectionCallback, /MarkdownToolbar/);
  const toolbarStart = html.indexOf(
    'id="editorV2SelectionToolbar"',
  );
  const toolbarEnd = html.indexOf(
    '<nav class="editor-v2-dock"',
    toolbarStart,
  );
  assert.ok(toolbarStart >= 0 && toolbarEnd > toolbarStart);
  const quickToolbar = html.slice(toolbarStart, toolbarEnd);
  assert.match(quickToolbar, /data-editor-v2-quick-css="larger"/);
  assert.match(quickToolbar, /data-editor-v2-quick-css="rose"/);
  assert.match(quickToolbar, /data-editor-v2-quick-css="highlight"/);
  assert.match(quickToolbar, /data-editor-v2-quick-css="more"/);
  assert.doesNotMatch(
    quickToolbar,
    /data-editor-v2-markdown-action/,
  );
  assert.match(
    html,
    /editorV2Mode==="markdown"\?"md":editorV2Mode/,
  );
});

test("keeps carousel photos seamless", () => {
  assert.match(
    documentCss,
    /\.journal-gallery\[data-media-layout="carousel"\]\{[\s\S]*?gap:0/,
  );
  assert.match(
    documentCss,
    /\.journal-gallery\[data-media-layout="carousel"\] img\{[\s\S]*?aspect-ratio:4\/3[\s\S]*?object-fit:cover/,
  );
});

test("moves timeline image carousels exactly one slide per swipe", () => {
  assert.match(
    html,
    /\.image-carousel\{[\s\S]*?border-radius:8px;background:transparent;[\s\S]*?clip-path:inset\(0 round 8px\)/,
  );
  assert.match(html, /scroll-snap-type:x mandatory/);
  assert.match(html, /scroll-snap-stop:always/);
  const carouselRule = html.match(
    /\.image-carousel-track\{([^}]*)\}/
  );
  assert.ok(carouselRule);
  assert.match(carouselRule[1], /touch-action:pan-y/);
  assert.match(html, /track\.addEventListener\("scrollend"/);
  assert.match(html, /function moveImageCarousel/);
  assert.match(
    html,
    /\.image-carousel-slide\{[\s\S]*?aspect-ratio:4\/3/,
  );
  assert.match(
    html,
    /\.single-image-frame\{[\s\S]*?aspect-ratio:4\/3/,
  );
  assert.match(
    html,
    /\.image-carousel-slide \.image-attachment img\{[\s\S]*?object-fit:cover/,
  );
  assert.match(
    html,
    /\.single-image-frame \.image-attachment img\{[\s\S]*?object-fit:cover/,
  );
  assert.doesNotMatch(html, /function imageAspectStyle/);
  assert.doesNotMatch(html, /--media-aspect/);
  assert.match(
    html,
    /function journalImageDisplayPath\(file\)[\s\S]*?displayPath=originalPath;/,
  );
});

test("shows a stable page badge inside every carousel image", () => {
  assert.match(
    html,
    /var slides=images\.map\(function\(file,index\)\{/,
  );
  assert.match(html, /class="image-carousel-page">/);
  assert.match(html, /\(index\+1\)\+'\/'\+images\.length/);
  assert.doesNotMatch(html, /image-carousel-count/);
  assert.match(
    documentCss,
    /\.journal-gallery-slide\{[\s\S]*?position:relative/,
  );
  assert.match(
    documentCss,
    /\.journal-gallery-page\{[\s\S]*?position:absolute[\s\S]*?z-index:3/,
  );
});

test("keeps date headers and same-day posts vertically compact", () => {
  assert.match(
    html,
    /\.day-marker\{[\s\S]*?min-height:26px;margin:14px 2px 0;[\s\S]*?padding:2px 0/,
  );
  assert.match(
    html,
    /html\[data-card-density=compact\] \.entry\{\s*padding-top:4px;padding-bottom:5px/,
  );
});

test("keeps every post inside the timeline width", () => {
  assert.match(
    html,
    /\.timeline\{\s*position:relative;display:grid;width:100%;min-width:0;max-width:100%/,
  );
  assert.match(
    html,
    /\.entry\{[\s\S]*?width:100%;min-width:0;max-width:100%/,
  );
  assert.match(
    html,
    /\.entry-copy\{width:100%;min-width:0;max-width:100%\}/,
  );
  assert.match(
    html,
    /\.entry-body\.page-template\{\s*width:100%;max-width:100%;\s*margin-left:0;margin-right:0/,
  );
  assert.match(
    html,
    /\.entry-body\.page-template\.journal-document\[data-theme\]\{\s*padding-left:0!important;padding-right:0!important;[\s\S]*?background:transparent!important;[\s\S]*?box-shadow:none!important;color:inherit!important/,
  );
});

test("uses one custom animation path for timeline image swipes", () => {
  const carouselRule = html.match(
    /\.image-carousel-track\{([^}]*)\}/
  );
  assert.ok(carouselRule);
  assert.doesNotMatch(carouselRule[1], /scroll-behavior:smooth/);
  assert.match(carouselRule[1], /scroll-snap-type:x mandatory/);
  assert.match(carouselRule[1], /touch-action:pan-y/);
  assert.match(html, /function moveImageCarousel/);
  assert.match(html, /function animateImageCarousel/);
  assert.match(
    html,
    /track\.addEventListener\("touchend"[\s\S]*?moveImageCarousel/,
  );
  assert.doesNotMatch(
    html.slice(
      html.indexOf("function moveImageCarousel"),
      html.indexOf("function initializeImageCarousels"),
    ),
    /behavior:"smooth"/,
  );
});

test("keeps only one inline video playing at a time", () => {
  assert.match(
    html,
    /document\.addEventListener\("play"[\s\S]*?querySelectorAll\("video"\)[\s\S]*?!video\.paused\)video\.pause\(\)/,
  );
});

test("moves editor galleries exactly one image per swipe", () => {
  assert.match(
    documentCss,
    /\.journal-gallery\[data-media-layout="carousel"\]\{[\s\S]*?scroll-snap-type:x mandatory/,
  );
  assert.match(
    documentCss,
    /\.journal-gallery\[data-media-layout="carousel"\]\{[\s\S]*?touch-action:pan-y/,
  );
  assert.match(html, /function moveEditorGallery/);
  assert.match(html, /editorGalleryTouchStart/);
  assert.match(
    html,
    /function moveEditorGallery\([\s\S]*?animateImageCarousel\(gallery/,
  );
});

test("moves rendered journal galleries exactly one image per swipe", () => {
  assert.match(html, /function moveJournalGallery/);
  assert.match(html, /journalGalleryTouchStart/);
  assert.match(
    html,
    /function moveJournalGallery\([\s\S]*?animateImageCarousel\(gallery/,
  );
  assert.match(
    html,
    /closest\(\s*'figure\.journal-gallery\[data-media-layout="carousel"\]'\s*\)/,
  );
});

test("contains one Markdown source editor for the current entry", () => {
  assert.match(html, /id="editorV2MarkdownView"/);
  assert.match(html, /id="editorV2MarkdownInput"/);
  assert.match(html, /id="editorV2MarkdownToolbar"/);
  assert.match(html, /data-editor-v2-markdown-action="bold"/);
  assert.match(html, /data-editor-v2-markdown-action="task"/);
  assert.match(html, /data-editor-v2-markdown-action="h3"/);
  assert.match(html, /data-editor-v2-markdown-action="code-block"/);
  assert.match(html, /data-editor-v2-markdown-action="image"/);
  assert.match(html, /data-editor-v2-markdown-action="table"/);
  assert.match(
    html,
    /querySelectorAll\("\[data-editor-v2-markdown-action\]"\)/,
  );
  assert.match(html, /function enterEditorV2MarkdownMode/);
  assert.match(html, /function leaveEditorV2MarkdownMode/);
  assert.match(html, /mode:editorV2Mode==="markdown"\?"markdown":"edit"/);
  assert.match(
    html,
    /id="editorV2MarkdownToolbar"[\s\S]*class="editor-v2-dock"/,
  );
  assert.match(
    html,
    /function enterEditorV2MarkdownMode\(\)\{[\s\S]*?closeEditorV2Surfaces\(\);[\s\S]*?\$\("editorV2MarkdownToolbar"\)\.hidden=false/,
  );
  assert.match(
    html,
    /function leaveEditorV2MarkdownMode\(\)\{[\s\S]*?\$\("editorV2MarkdownToolbar"\)\.hidden=true/,
  );
});

test("provides immediate text color and size controls", () => {
  assert.match(html, /data-editor-v2-quick-css="smaller"/);
  assert.match(html, /data-editor-v2-quick-css="larger"/);
  assert.match(html, /data-editor-v2-quick-css="rose"/);
  assert.match(html, /data-editor-v2-quick-css="blue"/);
  assert.match(html, /data-editor-v2-quick-css="green"/);
  assert.match(html, /data-editor-v2-quick-css="highlight"/);
  assert.match(html, /data-editor-v2-quick-css="underline"/);
  assert.match(html, /function applyEditorV2SelectionQuickCss/);
  assert.match(
    editorSource,
    /if \(scope === "selection"\) \{[\s\S]*?selection\.empty[\s\S]*?Select text before applying/,
  );
});

test("exposes Markdown edit helpers to the embedded editor", () => {
  assert.match(
    editorSource,
    /const publicApi = \{[\s\S]*?applyMarkdownEdit,/,
  );
});

test("clears composer media after publishing a new editor entry", () => {
  assert.match(html, /if\(!editorV2State\.entryId\)resetDraft\(\);/);
});

test("offers practical Polish styles and element targets", () => {
  assert.match(html, /data-polish-preset="font-size"/);
  assert.match(html, /data-polish-preset="line-height"/);
  assert.match(html, /data-polish-preset="padding"/);
  assert.match(html, /data-polish-preset="border-radius"/);
  assert.match(html, /data-polish-preset="object-fit"/);
  assert.match(html, /All headings/);
  assert.match(html, /All quotes/);
  assert.match(html, /data-polish-type=/);
});

test("starts new notes without a built-in visual theme", () => {
  assert.match(html, /themeId:"plain"/);
  assert.match(
    html,
    /parsedThemeCss\.themeId\|\|entry&&entry\.theme_id\|\|"plain"/,
  );
  assert.match(html, /\["theme:plain","Plain"\]/);
});

test("keeps the plain editor compact", () => {
  assert.match(
    documentCss,
    /\.journal-document\[data-theme="plain"\]\{[\s\S]*?padding:0[\s\S]*?font-size:calc\(16px\*var\(--reading-font-scale\)\)[\s\S]*?line-height:1\.42/,
  );
  assert.match(
    documentCss,
    /\.journal-document\[data-theme="plain"\] p\{[^}]*margin:0 0 \.42em/,
  );
});

test("ships one-tap editorial stylesheet presets under More", () => {
  assert.match(html, /EDITOR_V2_THEME_PRESETS/);
  assert.match(html, /\["preset:wechat-editorial","WeChat Editorial"\]/);
  assert.match(html, /\["preset:magazine-ink","Magazine Ink"\]/);
  assert.match(html, /\["preset:compact-notes","Compact Notes"\]/);
  assert.match(html, /\["preset:soft-paper","Soft Paper"\]/);
  assert.match(html, /function applyEditorV2StylePreset/);
  assert.match(html, /h1::after/);
  assert.match(html, /display:grid/);
  assert.match(html, /column-count/);
});

test("opens a diverse CSS template gallery from More", () => {
  assert.match(html, /\["style:more","More"\]/);
  assert.match(html, /mode==="style-more"/);
  assert.match(html, /\[\["style:back","‹ Polish"\]\]/);
  assert.match(html, /moreStylePresets/);
  const presets = articleKitWindow.XiaoyingArticleKit.moreStylePresets;
  assert.equal(presets.length >= 16, true);
  assert.equal(new Set(presets.map((preset) => preset.id)).size, presets.length);
  const gildedLetter = presets.find((preset) => preset.id === "gilded-letter");
  assert.ok(gildedLetter);
  assert.equal(gildedLetter.label, "Gilded Letter");
  assert.doesNotMatch(gildedLetter.css, /linear-gradient/i);
  for (const preset of presets) {
    assert.match(preset.label, /\S/);
    assert.equal(
      scopeJournalThemeCss(preset.css, `more-${preset.id}`).ok,
      true,
    );
  }
});

test("uses local article structure for Smart Layout", () => {
  assert.match(html, /journal-layout-advisor\.js/);
  assert.match(html, /\["style:smart-layout","Smart Layout"\]/);
  assert.match(html, /function applyEditorV2SmartLayout/);
  assert.match(html, /recommendHtml\(/);
  assert.match(html, /Smart Layout · /);
});

test("keeps Custom CSS focused on import, edit and apply", () => {
  assert.match(html, /\["style:custom","Custom CSS"\]/);
  assert.match(html, /\["style:element","Selected element"\]/);
  assert.match(html, /\["style:whole-post","Whole post"\]/);
  assert.match(html, /<strong>Custom CSS<\/strong>/);
  assert.match(html, /class="editor-v2-css-sheet editor-v2-theme-css-sheet"/);
  assert.match(html, /id="editorV2ThemeCssImport"/);
  assert.match(html, /id="editorV2ThemeCssInput"/);
  assert.match(html, /id="editorV2ThemeCssApply"/);
  assert.doesNotMatch(html, /id="editorV2ThemeCssTemplateRow"/);
  assert.doesNotMatch(html, /data-theme-template=/);
});

test("supports a per-post imported stylesheet", () => {
  assert.match(html, /id="editorV2ThemeCssSheet"/);
  assert.match(html, /id="editorV2ThemeCssInput"/);
  assert.match(html, /id="editorV2ThemeCssImport"/);
  assert.match(html, /id="editorV2ThemeCssApply"/);
  assert.match(html, /\["style:whole-post","Whole post"\]/);
  assert.match(html, /buildJournalThemeStyleBlock/);
  assert.match(html, /parseJournalThemeStyleBlock/);
});

test("captures a public article as a phone-local style preset", () => {
  assert.match(html, /id="editorV2StyleCaptureSheet"/);
  assert.match(
    html,
    /<strong id="editorV2StyleCaptureTitle">Extract template<\/strong>/,
  );
  assert.match(html, /id="editorV2StyleCaptureUrlField"/);
  assert.doesNotMatch(html, /data-style-capture-scope=/);
  assert.match(html, /id="editorV2StyleCaptureUrl"/);
  assert.match(html, /id="editorV2StyleCaptureName"/);
  assert.match(html, /id="editorV2StyleCaptureRun"/);
  assert.match(html, /id="editorV2StyleCaptureShot"/);
  assert.match(html, /id="editorV2StyleCapturePreview"/);
  assert.match(html, /id="editorV2StyleCaptureMeta"/);
  assert.match(html, /id="editorV2StyleCaptureSourceTitle"/);
  assert.match(html, /id="editorV2StyleCaptureSourceUrl"/);
  assert.match(html, /id="editorV2StyleCaptureSummary"/);
  assert.match(html, /id="editorV2StyleCaptureChips"/);
  assert.match(html, /id="editorV2StyleCaptureSave"/);
  assert.match(
    editorCss,
    /\.editor-v2-style-capture-preview\{[\s\S]*?flex:0 0 auto;[\s\S]*?min-height:180px/,
  );
  assert.match(html, /native\.captureJournalStyle/);
  assert.match(html, /xiaoying-captured-styles-v1/);
  assert.match(html, /onJournalStyleCaptured:function/);
  assert.match(html, /window\.XiaoyingStyleLibrary\.add\(/);
  assert.match(html, /favorite:false/);
  assert.match(html, /\["style:capture","Reference"\]/);
  assert.match(html, /pickJournalStyleReference/);
  assert.match(html, /runEditorV2SavedHtmlAction\(/);
  assert.match(html, /action==="post:manage-saved"/);
  assert.match(html, /function openEditorV2StyleCapture\(initialScope\)/);
  assert.match(html, /Saved to Style · /);
  assert.match(html, /Saved to HTML · /);
});

test("manages saved styles on the phone without changing note content", () => {
  assert.match(html, /<script src="journal-style-library\.js"><\/script>/);
  assert.match(html, /id="editorV2SavedStyleSheet"/);
  assert.match(html, /id="editorV2SavedStyleList"/);
  assert.match(html, /\["style:manage-saved","Manage saved"\]/);
  assert.match(html, /function openEditorV2SavedStyles/);
  assert.match(html, /function renderEditorV2SavedStyles/);
  assert.match(html, /function renameSavedEditorV2Style/);
  assert.match(html, /function deleteSavedEditorV2Style/);
  assert.match(styleLibrary, /toggleFavorite/);
  assert.match(styleLibrary, /favorite/);

  const start = html.indexOf("function deleteSavedEditorV2Style");
  const end = html.indexOf("\n  function ", start + 10);
  const deleteSource = html.slice(start, end);
  assert.match(deleteSource, /themeId="plain"/);
  assert.match(deleteSource, /getMarkdown\(\)/);
  assert.doesNotMatch(deleteSource, /setContent\s*\(/);
  assert.doesNotMatch(html, /confirm\([^)]*style/i);
});

test("keeps the library focused on applying styles and adding references", () => {
  assert.match(
    html,
    /<script src="journal-template-pack\.js"><\/script>/,
  );
  assert.match(
    html,
    /id="editorV2LibraryNewReference"[^>]*>Extract from link or image/,
  );
  assert.match(html, /id="editorV2WechatTemplates"/);
  assert.match(html, /id="editorV2WechatTemplateSlots"/);
  assert.match(html, /editorV2WechatTemplateCount/);
  assert.match(html, /id="editorV2LibraryImport"[^>]*>Import/);
  assert.match(html, /id="editorV2LibraryPackPreview"/);
  assert.match(html, /function renderEditorV2WechatTemplates\(/);
  assert.match(html, /function wechatTemplateItems\(/);
  assert.match(html, /function previewSavedEditorV2WechatTemplate\(/);
  assert.match(html, /function exportSavedEditorV2Style\(/);
  assert.match(html, /id="editorV2WechatPreviewEdit"/);
  assert.match(html, /id="editorV2WechatPreviewExport"/);
  assert.match(html, /id="editorV2WechatPreviewDelete"/);
  assert.match(html, /isWechatTemplatePreset\(preset\)\|\|/);
  assert.doesNotMatch(html, /id="editorV2TemplateRecents"/);
  assert.doesNotMatch(html, /id="editorV2TemplateRecentGrid"/);
  assert.match(
    editorCss,
    /\.editor-v2-style-capture-sheet\{[\s\S]*?z-index:24/,
  );
  assert.match(
    html,
    /\$\("editorV2SavedStyleSheet"\)\.hidden=true/,
  );
  assert.doesNotMatch(html, /data-library-filter=/);
  assert.doesNotMatch(html, /id="editorV2Library(?:Paste|Export|Copy)"/);
  assert.match(html, /function stageEditorV2StylePack\(/);
  assert.match(html, /function importEditorV2LibraryPaste\(/);
  assert.match(html, /stageEditorV2StylePack\(text,"Pasted pack code"\)/);
  assert.match(html, /function mergePendingEditorV2StylePack\(/);
  assert.match(html, /function undoMergedEditorV2StylePack\(/);
  assert.match(html, /function editorV2TemplateVariables\(/);
  assert.match(
    html,
    /XiaoyingTemplatePack\.expandVariables\(\s*preset\.html/,
  );
  assert.match(
    html,
    /function applyEditorV2StylePreset[\s\S]*?XiaoyingTemplatePack\.expandVariables/,
  );
  assert.match(html, /"post:manage-saved"/);
  assert.doesNotMatch(
    html,
    /if\(capturedStylePresets\.length\)\{\s*choices\.push\(\["Library"/,
  );
  assert.match(templatePack, /journal-template-pack/);
  assert.match(templatePack, /journal-style-pack/);
  assert.match(templatePack, /\.xiaoyingpack/);
  assert.match(templatePack, /application\/vnd\.xiaoying\.pack\+json/);
  assert.match(templatePack, /expandVariables/);
  assert.match(html, /xiaoying-template-pack"\+extension/);
  assert.match(
    activitySource,
    /application\/vnd\.xiaoying\.pack\+json/,
  );
  assert.match(styleLibrary, /function merge\(/);
  assert.match(styleLibrary, /function filter\(/);
  assert.match(activitySource, /val limit = 1024 \* 1024/);
});

test("opens Polish on HTML with both snippet groups collapsed", () => {
  assert.match(html, /var editorV2PolishTab = "html";/);
  assert.match(
    html,
    /function openEditorV2PolishTray\(\)\{[\s\S]*?editorV2PolishTab="html";[\s\S]*?editorV2SnippetExpanded="";[\s\S]*?editorV2SnippetMode="";/,
  );
  assert.doesNotMatch(html, /editorV2SnippetExpanded="inline"/);
  assert.doesNotMatch(html, /editorV2SnippetExpanded=editorV2SnippetExpanded\|\|"inline"/);
  assert.doesNotMatch(
    html.slice(
      html.indexOf("function renderEditorV2HtmlLibrary"),
      html.indexOf("function renderEditorV2CssComponents"),
    ),
    /editorV2SnippetExpanded=editorV2SnippetExpanded\|\|"inline"/,
  );
});

test("uses one shared shell for the HTML and CSS Polish panels", () => {
  assert.match(
    html,
    /class="editor-v2-snippet-browser editor-v2-polish-shell"/,
  );
  assert.match(
    html,
    /data-snippet-context="'\+\(cssMode\?"css":"html"\)\+'">[\s\S]*?editor-v2-polish-head/,
  );
  assert.match(
    html,
    /function renderEditorV2PolishTray\(tray\)\{[\s\S]*?editor-v2-polish-shell[\s\S]*?editorV2PolishTabsMarkup\("css"\)/,
  );
  assert.match(
    editorCss,
    /\.editor-v2-polish-shell\{[\s\S]*?width:min\(100%,344px\)[\s\S]*?margin:0 auto/,
  );
});

test("puts apply preview and delete actions on every WeChat template slot", () => {
  const renderStart = html.indexOf(
    "function renderEditorV2WechatTemplates()",
  );
  const renderEnd = html.indexOf(
    "\n  function renderEditorV2SavedStyles",
    renderStart,
  );
  const templateRenderer = html.slice(renderStart, renderEnd);
  assert.match(
    templateRenderer,
    /setAttribute\("data-wechat-template-action","apply"\)/,
  );
  assert.match(
    templateRenderer,
    /setAttribute\("data-wechat-template-action","preview"\)/,
  );
  assert.match(
    templateRenderer,
    /setAttribute\("data-wechat-template-action","delete"\)/,
  );
  assert.match(
    html,
    /function applyEditorV2WechatTemplate\(id\)[\s\S]*?applySavedEditorV2Style\(id\)/,
  );
  assert.match(
    html,
    /function deleteEditorV2WechatTemplate\(id\)[\s\S]*?deleteSavedEditorV2Style\(id\)/,
  );
  assert.match(editorCss, /\.editor-v2-wechat-template-card\{/);
  assert.match(editorCss, /\.editor-v2-wechat-template-actions\{/);
});

test("shows the extracted layout details instead of only a summary", () => {
  assert.match(html, /id="editorV2StyleCaptureDetails"/);
  assert.match(html, /function capturedStyleTokenFallback\(css\)/);
  assert.match(html, /function capturedStyleStructureFallback\(captured\)/);
  assert.match(
    html,
    /function renderCapturedStyleMeta\(captured\)\{[\s\S]*?capturedStyleTokenFallback\([\s\S]*?capturedStyleStructureFallback\([\s\S]*?structure\.paragraphs[\s\S]*?structure\.headings[\s\S]*?tokens\.fontFamily[\s\S]*?captured\.source_type/,
  );
  assert.match(
    editorCss,
    /\.editor-v2-style-capture-details\{[\s\S]*?grid-template-columns:repeat\(2,minmax\(0,1fr\)\)/,
  );
});

test("keeps built-ins read-only with a focused customize flow", () => {
  assert.match(html, /var editorV2BuiltInTemplates=/);
  assert.match(html, /editorV2CuratedArticleTemplates/);
  for (const id of [
    "xiaohongshu-card",
    "fashion-noir",
    "type-poster",
    "quiet-book",
    "newsprint",
    "graphite-note",
  ]) {
    assert.match(
      html,
      new RegExp(`"${id}":"[^"]+"`),
    );
    assert.ok(
      articleKitWindow.XiaoyingArticleKit.moreStylePresets.some(
        (preset) => preset.id === id,
      ),
    );
  }
  assert.match(html, /editorV2BuiltInFingerprints/);
  assert.match(html, /editorV2TemplateFingerprint/);
  assert.match(html, /function builtInTemplateItemMarkup\(preset\)/);
  assert.match(html, /data-read-only="true"/);
  assert.match(html, /data-builtin-action="customize"/);
  assert.match(html, /function customizeBuiltInEditorV2Template\(id\)/);
  assert.match(html, /XiaoyingStyleLibrary\.customize\(/);
  assert.match(
    html,
    /function customVersionOfBuiltIn\(preset\)\{[\s\S]*?String\(preset&&preset\.id/,
  );
  assert.doesNotMatch(html, /data-saved-style-action="restore-builtin"/);
  assert.match(html, /data-saved-style-action="edit-css"/);
  assert.match(html, /function restoreBuiltInFormatting\(id\)/);
  assert.match(html, /XiaoyingStyleLibrary\.restoreBuiltIn\(/);
  assert.match(html, /function activeCustomBuiltInTemplate\(\)/);
  assert.match(html, /function editSavedEditorV2StyleCss\(id\)/);
  assert.match(html, /XiaoyingStyleLibrary\.updateCss\(/);
  assert.match(html, /"Update custom"/);
  assert.match(html, /"Update style"/);
  assert.match(html, /"Built-in"/);
  assert.match(html, /Custom version · built-in v/);
});

test("consolidates templates and separates save from apply", () => {
  const wholeStart = html.indexOf("function editorV2WholePostStyles");
  const wholeEnd = html.indexOf(
    "\n  function activeCapturedTemplate",
    wholeStart,
  );
  const wholeStyles = html.slice(wholeStart, wholeEnd);

  assert.doesNotMatch(wholeStyles, /Saved · /);
  assert.doesNotMatch(wholeStyles, /\["Reference"/);
  assert.match(wholeStyles, /post:manage-saved/);
  assert.match(wholeStyles, /Templates · /);
  assert.doesNotMatch(html, /actions=\[\["Article starter","html:article-starter"\]\]/);
  assert.match(html, /id="editorV2StyleCaptureSave"/);
  assert.match(html, /id="editorV2StyleCaptureApply"/);
  assert.match(html, /id="editorV2StyleCaptureResultActions"/);
  assert.match(html, /function savePendingCapturedStyle\(/);
  assert.match(html, /function applyPendingCapturedStyle\(/);
  assert.doesNotMatch(html, /function saveCapturedStylePreset\(/);
  assert.match(html, /Saved locally/);
  assert.match(html, /Apply to post/);
  assert.match(html, /Extracted template preview/);
  assert.doesNotMatch(
    html.slice(
      html.indexOf("function renderCapturedStylePreview"),
      html.indexOf("function openEditorV2StyleCapture"),
    ),
    /editorV2State\.api\.getHtml/,
  );
  assert.match(html, /data-active-template="true"/);
  assert.match(html, /From mp\.weixin\.qq\.com|From "\+host/);
});

test("keeps the full article template available as a post style", () => {
  assert.match(html, /<script src="journal-article-kit\.js"><\/script>/);
  assert.match(html, /\["preset:reading-paper","CSS Template"\]/);
  assert.match(html, /\["template:article","Article template"\]/);
  assert.match(html, /function applyEditorV2ArticleTemplate/);
  assert.match(html, /editorV2State\.api\.setContent\(template\)/);
  assert.match(html, /editorV2State\.api\.insertHtml\(template\)/);
  assert.doesNotMatch(html, /"Article starter","html:article-starter"/);
  assert.match(editorSource, /insertHtml\(html\)/);
  assert.match(editorBundle, /insertHtml/);
  assert.doesNotMatch(html, /id="editorV2DownloadReadingCss"/);
  assert.doesNotMatch(html, /id="editorV2DownloadArticleHtml"/);
  assert.match(articleKit, /\.journal-document\[data-theme\]/);
  assert.match(articleKit, /background: var\(--paper\); color: var\(--ink\)/);
  assert.match(articleKit, /padding: 18px 16px; border: 1px solid/);
  assert.match(articleKit, /font-size: 17px; line-height: 1\.82/);
  assert.match(articleKit, /p:first-of-type \{[\s\S]*?text-align: center/);
  assert.match(articleKit, /h2 \{ margin: 1\.9em 0 \.65em/);
  assert.match(articleKit, /<h1>写下一个值得记住的标题<\/h1>/);
  assert.match(articleKit, /data-component-role=\\"lead\\"/);
  assert.match(articleKit, /<h2>从哪里开始<\/h2>/);
  assert.match(articleKit, /data-component-role=\\"quote-card\\"/);
  assert.match(articleKit, /data-component-role=\\"media-slot\\"/);
  assert.match(articleKit, /data-component-role=\\"caption\\"/);
  assert.match(articleKit, /data-component-role=\\"key-points\\"/);
  assert.match(articleKit, /data-component-role=\\"steps\\"/);
  assert.match(articleKit, /<table class=\\"journal-simple-table\\"/);
  assert.match(articleKit, /data-component-role=\\"tip\\"/);
  assert.match(articleKit, /data-component-role=\\"highlight\\"/);
  assert.match(articleKit, /<h2>留下余味<\/h2>/);
  assert.match(articleKit, /data-component-role=\\"closing\\"/);
  const articleSchema =
    articleKitWindow.XiaoyingArticleKit.articleTemplateSchema;
  assert.equal(articleSchema.schema, 1);
  assert.equal(articleSchema.id, "ma-article");
  assert.equal(articleSchema.version, "1.0.0");
  assert.equal(
    articleSchema.blocks.some((block) => block.role === "title"),
    true,
  );
  assert.equal(
    articleSchema.blocks.some((block) => block.role === "table"),
    true,
  );
  assert.equal(
    articleSchema.semanticRoles.includes("caption"),
    true,
  );
  assert.equal(
    articleKitWindow.XiaoyingArticleKit.articleTemplate.html.includes(
      "data-component-role=\"lead\"",
    ),
    true,
  );
  const packEntry =
    articleKitWindow.XiaoyingArticleKit.articleTemplatePackEntry;
  assert.equal(packEntry.id, "ma-article");
  assert.equal(packEntry.kind, "component");
  assert.equal(packEntry.extensions.articleSchema.id, "ma-article");
  assert.equal(
    scopeJournalThemeCss(
      articleKitWindow.XiaoyingArticleKit.readingPaperCss,
      "reading-paper-test",
    ).ok,
    true,
  );
});

test("exports the current Write document as HTML or Markdown", () => {
  assert.match(html, /id="editorV2Export"[^>]*>PB</);
  assert.match(html, /id="editorV2ExportSheet"/);
  assert.match(html, /id="journalCopyRichText"/);
  assert.match(html, /id="editorV2ExportHtml"/);
  assert.match(html, /id="journalSaveLongImage"/);
  assert.match(html, /id="editorV2ExportMarkdown"/);
  assert.match(html, /function editorV2ExportHtml/);
  assert.match(html, /function editorV2ExportMarkdown/);
  assert.match(html, /function copyEditorV2RichText/);
  assert.match(html, /function exportEditorV2LongImage/);
  assert.match(html, /native\.downloadTextDocument/);
  assert.match(html, /native\.copyRichHtml/);
  assert.match(html, /native\.saveJournalLongImage/);
  assert.match(html, /isHtml\?"text\/html":"text\/x-markdown"/);
  assert.match(html, />Copy for WeChat</);
  assert.match(html, />Save HTML</);
  assert.match(html, />Save long image</);
  assert.match(html, />Save Markdown</);
  assert.doesNotMatch(html, /WeChat uses its own image hosting/);
  assert.doesNotMatch(html, /editor-v2-export-hint/);
  assert.match(
    html,
    /Re-upload local photos if WeChat drops them/,
  );
  assert.match(html, /id="editorV2ExportStatus"/);
  assert.doesNotMatch(html, /Recent downloads/);
  assert.doesNotMatch(html, /id="editorV2ExportList"/);
  assert.doesNotMatch(html, /native\.listJournalExports/);
  assert.doesNotMatch(html, /native\.openJournalExport/);
  assert.doesNotMatch(html, /onJournalExports/);
  assert.match(html, /onJournalLongImageSaved/);
  assert.match(activitySource, /fun copyRichHtml\(html: String, plainText: String\)/);
  assert.match(
    activitySource,
    /fun saveJournalLongImage\(\s*fileStem: String,\s*html: String,\s*requestId: String,?\s*\)/,
  );
  assert.match(activitySource, /ClipData\.newHtmlText/);
  assert.match(activitySource, /JournalLongImageExport\.pageCount/);
  assert.match(
    html,
    /editorV2State\.preview&&previewArticle\s*\?previewArticle\s*:\s*root/,
  );
  assert.match(html, /clone\.removeAttribute\("hidden"\)/);
});

test("publishes a self-contained article without external theme links", () => {
  const start = html.indexOf("function editorV2ExportHtml");
  const end = html.indexOf("\n  function editorV2ExportFileStem", start);
  const source = html.slice(start, end);

  assert.match(source, /<!doctype html>/);
  assert.match(source, /meta name="viewport"/);
  assert.match(source, /<style>/);
  assert.doesNotMatch(source, /journal-theme\.css/);
  assert.doesNotMatch(source, /journal-document\.css/);
});

test("keeps the publishing sheet centered and touch-safe", () => {
  assert.match(
    editorCss,
    /\.editor-v2-export-sheet\{[\s\S]*?width:min\(calc\(100% - 24px\),560px\)/,
  );
  assert.match(
    editorCss,
    /\.editor-v2-export-grid button\{[\s\S]*?min-height:48px/,
  );
  assert.match(
    editorCss,
    /\.editor-v2-export-sheet\{[\s\S]*?max-height:min\(72vh,680px\)/,
  );
});

test("serves phone HTML sidecars through the local journal API", () => {
  assert.match(
    localServerSource,
    /journal-local-entry-metadata\.json/,
  );
  assert.match(localServerSource, /metadata\.apply\(/);
  assert.match(html, /function scheduleLegacyJournalHtmlMigration/);
  assert.match(html, /native\.saveJournalBodyHtml/);
  assert.match(
    activitySource,
    /fun saveJournalBodyHtml\(\s*entryId: String,\s*clientEntryId: String,\s*bodyHtml: String,?\s*\)/,
  );
});

test("provides a phone-local global media center", () => {
  assert.match(
    html,
    /<script src="journal-media-center\.js\?v=[^"]+"><\/script>/,
  );
  assert.match(html, /id="mediaCenterSearch"/);
  assert.match(html, /id="mediaCenterFilters"/);
  assert.match(html, /id="mediaCenterSummary"/);
  assert.match(html, /function renderMediaCenter/);
  assert.match(html, /XiaoyingMediaCenter\.collect\(entries\)/);
  assert.match(html, /data-media-center-action="delete"/);
  assert.match(html, /id="mediaCenterUndo"/);
  assert.match(html, /function undoMediaCenterDelete/);
  assert.match(html, /\},5000\);/);
  assert.match(html, />\s*Media\s*<\/button>/);
  assert.match(
    html,
    /photo-grid \.journal-photo-tile img\{[\s\S]*?object-fit:contain/,
  );
  assert.match(html, /native\.mediaGovernanceSummary/);
  assert.match(html, /media-center-provenance/);
  assert.match(html, /XiaoyingMediaCenter\.provenance\(photos\)/);
  assert.match(html, /id="mediaCenterAttentionFilter"/);
  assert.match(html, /attentionButton\.hidden=attentionCount===0/);
  assert.match(html, /mediaCenterRole==="attention"/);
  assert.match(html, /includeDeferred:state\.configured===true/);
});

test("shows live offline captions and inserts reviewed speech as editable text", () => {
  assert.match(html, /id="voiceLive"/);
  assert.match(html, /id="voiceReview"/);
  assert.match(html, /id="voiceReviewInsert"[^>]*>Insert text/);
  assert.match(html, /id="voiceReviewKeep"[^>]*>Keep audio only/);
  assert.match(html, /onVoiceCaption:function/);
  assert.match(html, /function showVoiceTranscript/);
  assert.match(html, /function insertDraftTranscript/);
  assert.match(html, /function insertTranscriptIntoPost/);
  assert.match(html, /editorV2State\.api\.insertSnippetHtml\(html\)/);
  assert.match(html, /editorV2State\.api\.insertHtml\(html\)/);
  assert.match(html, /id="transcriptInsert"[^>]*>Insert text/);
  assert.match(html, /id="transcriptKeep"[^>]*>Keep audio only/);
  assert.match(html, /if\(!inserted\)throw new Error/);
  assert.match(html, /Transcript inserted as editable text/);
  assert.match(html, /native\.stopVoice/);
  assert.doesNotMatch(
    html,
    /function finishHoldToTalk[\s\S]{0,900}native\.finishVoiceMessage/,
  );
  assert.match(activitySource, /onVoiceCaption/);
  assert.match(activitySource, /startLiveVoiceCaptionWorker/);
  assert.match(activitySource, /JournalOfflineTranscriber\.openLiveCaption/);
  assert.match(activitySource, /onVoiceTranscriptError/);
  assert.match(html, /data-draft-audio-toggle="1"/);
  assert.match(html, /Play recorded voice note/);
  assert.match(html, /aria-label="Remove recorded voice note"/);
  assert.match(html, /id="voiceReviewPlay"/);
  assert.match(html, /id="voiceReviewRefine"[^>]*>Refine/);
  assert.match(html, /has-voice-review \.draft-voice\{display:none\}/);
  assert.match(html, /function syncVoiceReviewPlayButton/);
  assert.match(html, /function syncVoiceReviewRefineButton/);
  assert.match(html, /onVoiceRefineResult:function/);
  assert.match(html, /native\.refineVoice/);
  assert.match(html, /native\.localRefineAvailable/);
  assert.match(activitySource, /fun refineVoice\(\)/);
  assert.match(activitySource, /fun localRefineAvailable\(\): Boolean/);
  assert.match(activitySource, /JournalSenseVoiceTranscriber\.transcribe/);
  assert.match(activitySource, /onVoiceRefineResult/);
  assert.match(html, /var draftAudio=event\.target\.closest\("\[data-draft-audio-toggle\]"\)/);
  assert.match(
    html,
    /setComposerMode\("text"\);[\s\S]{0,180}updateComposer\(\);/,
  );
  assert.match(html, /Transcript inserted · Tap Send to publish/);
});

test("records voice directly inside the post editor without replacing earlier clips", () => {
  assert.match(html, /data-editor-voice-record="true"/);
  assert.match(html, /function startEditorVoiceRecording/);
  assert.match(html, /editorV2State\.pendingPickMode="voice"/);
  assert.match(html, /mode==="voice"[\s\S]{0,80}\?"voice"/);
  assert.match(html, /native\.startEditorVoice\(\)/);
  assert.match(html, /native\.stopEditorVoice\(\)/);
  assert.match(activitySource, /fun startEditorVoice\(\)/);
  assert.match(activitySource, /fun stopEditorVoice\(\)/);
  assert.match(activitySource, /JournalVoiceDraftPolicy\.updated/);
});

test("supports tap-start long recordings with pause, focus recovery and a foreground guard", () => {
  assert.match(html, /id="voiceRecorderPanel"[^>]*hidden/);
  assert.match(html, /id="voiceRecorderPause"/);
  assert.match(html, /id="voiceRecorderFinish"/);
  assert.match(html, /id="voiceRecorderCancel"/);
  assert.match(html, /id="voiceLevelFill"/);
  assert.match(html, /function enterLongVoiceMode/);
  assert.match(html, /onVoiceRecorderState:function/);
  assert.match(html, /onVoiceLevel:function/);
  assert.match(html, /native\.pauseVoice/);
  assert.match(html, /native\.resumeVoice/);
  assert.match(html, /native\.finishLongVoice/);
  assert.match(activitySource, /JournalVoiceRecorderPolicy/);
  assert.match(activitySource, /ACTION_AUDIO_BECOMING_NOISY/);
  assert.match(activitySource, /setOnAudioFocusChangeListener/);
  assert.match(activitySource, /finishVoiceRecordingAutomatically/);
  assert.match(activitySource, /JournalVoiceRecordingGuardService\.start/);
  assert.match(manifest, /FOREGROUND_SERVICE_MICROPHONE/);
  assert.match(manifest, /JournalVoiceRecordingGuardService/);
  assert.match(manifest, /foregroundServiceType="microphone"/);
  assert.match(voiceGuardSource, /startForeground/);
  assert.match(voiceGuardSource, /FOREGROUND_SERVICE_TYPE_MICROPHONE/);
  assert.match(activitySource, /tailCaptureEndMs/);
  assert.match(activitySource, /voiceLastAudibleAtMs/);
  assert.match(activitySource, /voiceStopRequested/);
});

test("keeps the original transcript separate from edited or refined text", () => {
  assert.match(html, /id="transcriptOrigin"/);
  assert.match(html, /id="transcriptResetOriginal"[^>]*>Use original/);
  assert.match(html, /id="transcriptRefine"[^>]*>Refine with SenseVoice/);
  assert.match(html, /function showStoredOriginalTranscript/);
  assert.match(html, /function syncTranscriptOriginalActions/);
  assert.match(html, /onOriginalTranscript:function/);
  assert.match(html, /native\.originalTranscript/);
  assert.match(html, /native\.refineAudio/);
  assert.match(html, /Original transcript/);
  assert.match(html, /original transcript kept/);
  assert.match(activitySource, /JournalVoiceTranscriptStore/);
  assert.match(activitySource, /saveOriginalVoiceTranscript/);
  assert.match(activitySource, /fun originalTranscript\(/);
  assert.match(activitySource, /fun refineAudio\(/);
  assert.match(activitySource, /onOriginalTranscript/);
  assert.match(activitySource, /deleteVoiceTranscriptsForEntry/);
  assert.match(activitySource, /JournalVoiceTranscriptCleanup/);
  assert.match(activitySource, /JournalMediaFiles\.sha256/);
});

test("makes Ying transcript cleanup an explicit preview-first choice", () => {
  assert.match(html, /id="transcriptYing"/);
  assert.match(html, /data-transcript-ying="original">Original/);
  assert.match(html, /data-transcript-ying="light">Light cleanup/);
  assert.match(html, /data-transcript-ying="polished">Polished/);
  assert.match(
    html,
    /data-transcript-ying="details">Title · tags · summary/,
  );
  assert.match(html, /function transcriptYingPrompt/);
  assert.match(html, /function chooseTranscriptYing/);
  assert.match(html, /不要调用工具或自动替换正文/);
  assert.match(html, /不确定的专名、数字或术语保留原样/);
  assert.match(html, /suggestedPrompt:prompt,[\s\S]{0,80}forcePrompt:true/);
  assert.match(html, /review before Ying changes/);
});

test("aligns timestamped transcript segments with voice playback", () => {
  assert.match(html, /function renderTranscriptSegments/);
  assert.match(html, /data-transcript-seek-ms/);
  assert.match(html, /\.transcript-segment\.active/);
  assert.match(html, /native\.playLocalAudioAt/);
  assert.match(html, /native\.playAttachmentAt/);
  assert.match(html, /transcriptActiveSegmentIndex/);
  assert.match(activitySource, /transcribeDetailed/);
  assert.match(offlineTranscriberSource, /setWords\(true\)/);
  assert.match(senseVoiceSource, /transcribeDetailed/);
  assert.match(senseVoiceSource, /result\.tokens/);
  assert.match(senseVoiceSource, /result\.timestamps/);
  assert.match(senseVoiceSource, /segmentsFromSenseVoice/);
  assert.match(activitySource, /voiceSegmentsJson/);
  assert.match(html, /transcriptDisplaySegments/);
  assert.match(activitySource, /fun playAttachmentAt\(/);
  assert.match(activitySource, /fun playLocalAudioAt\(/);
  assert.match(activitySource, /startPositionMs/);
});

test("completes voice playback with speed seek background controls and resume", () => {
  assert.match(html, /class="audio-inline-player"/);
  assert.match(html, /data-audio-seek/);
  assert.match(html, /data-audio-skip="-10000"/);
  assert.match(html, /data-audio-skip="10000"/);
  assert.match(html, /data-audio-speed/);
  assert.match(html, /function nextAudioSpeed/);
  assert.match(html, /native\.skipAudio/);
  assert.match(html, /native\.setAudioPlaybackSpeed/);
  assert.match(html, /is-player-open/);
  assert.match(activitySource, /JournalPlaybackRules/);
  assert.match(activitySource, /setJournalPlaybackSpeed/);
  assert.match(activitySource, /JournalPlaybackRemote\.play/);
  assert.match(activitySource, /JournalPlaybackRemote\.pause/);
  assert.match(activitySource, /JournalPlaybackRemote\.resume/);
  assert.match(activitySource, /JournalPlaybackRemote\.seek/);
  assert.match(activitySource, /JournalPlaybackRemote\.skip/);
  assert.match(activitySource, /JournalPlaybackRemote\.setSpeed/);
  assert.match(activitySource, /JournalPlaybackRemote\.stop/);
  assert.match(activitySource, /syncPlaybackFromService/);
  assert.doesNotMatch(activitySource, /private var journalPlayer: MediaPlayer/);
  assert.doesNotMatch(activitySource, /releaseJournalPlayer/);
  assert.doesNotMatch(activitySource, /JournalPlaybackService\.shutdown/);
  assert.match(manifest, /FOREGROUND_SERVICE_MEDIA_PLAYBACK/);
  assert.match(manifest, /JournalPlaybackService/);
  assert.match(manifest, /foregroundServiceType="mediaPlayback"/);
  assert.match(manifest, /android:stopWithTask="false"/);
  assert.match(playbackServiceSource, /private var player: MediaPlayer\?/);
  assert.match(playbackServiceSource, /MediaPlayer\(\)/);
  assert.match(playbackServiceSource, /setDataSource/);
  assert.match(playbackServiceSource, /prepareAsync/);
  assert.match(playbackServiceSource, /setOnPreparedListener/);
  assert.match(playbackServiceSource, /setOnCompletionListener/);
  assert.match(playbackServiceSource, /fun pausePlayback/);
  assert.match(playbackServiceSource, /fun resumePlayback/);
  assert.match(playbackServiceSource, /fun seekPlayback/);
  assert.match(playbackServiceSource, /fun stopPlayback/);
  assert.match(playbackServiceSource, /savedPlaybackPosition/);
  assert.match(playbackServiceSource, /rememberPlaybackPosition/);
  assert.match(playbackServiceSource, /registerService/);
  assert.match(playbackServiceSource, /dispatchProgress/);
  assert.match(playbackServiceSource, /MediaSession/);
  assert.match(playbackServiceSource, /Notification\.MediaStyle/);
  assert.match(playbackServiceSource, /FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK/);
  assert.match(playbackServiceSource, /CONTROL_REWIND/);
  assert.match(playbackServiceSource, /CONTROL_FORWARD/);
});

test("manages SenseVoice on the phone with verification and Wi-Fi control", () => {
  assert.match(html, /id="speechModelsGroup"/);
  assert.match(html, /id="speechModelStatus"/);
  assert.match(html, /id="speechModelProgress"/);
  assert.match(html, /id="speechModelWifiOnly"/);
  assert.match(html, /id="speechModelDownload"/);
  assert.match(html, /id="speechModelCancel"/);
  assert.match(html, /id="speechModelDelete"/);
  assert.match(html, /function renderSpeechModelState/);
  assert.match(html, /onSpeechModelState:function/);
  assert.match(html, /native\.downloadSpeechModel/);
  assert.match(html, /native\.cancelSpeechModelDownload/);
  assert.match(html, /native\.deleteSpeechModel/);
  assert.match(html, /native\.setSpeechModelWifiOnly/);
  assert.match(activitySource, /speechModelManager\.startDownload/);
  assert.match(activitySource, /speechModelManager\.delete/);
  assert.match(activitySource, /fun reconcileSpeechModel/);
  assert.match(speechModelManagerSource, /isOnWifi/);
  assert.match(speechModelManagerSource, /SHA-256 validation failed/);
  assert.match(speechModelManagerSource, /StandardCopyOption\.ATOMIC_MOVE/);
  assert.match(speechModelManagerSource, /cancelDownload/);
});

test("plays the visible voice collection as one compact queue", () => {
  assert.match(html, /id="voiceQueue"/);
  assert.match(html, /id="voiceQueuePrevious"/);
  assert.match(html, /id="voiceQueuePlay"/);
  assert.match(html, /id="voiceQueueNext"/);
  assert.match(html, /id="voiceQueueSeek"/);
  assert.match(html, /function renderVoiceQueue/);
  assert.match(html, /XiaoyingMediaCenter\.voiceQueue/);
  assert.match(html, /function toggleVoiceQueuePlayback/);
  assert.match(html, /native\.pauseAudio/);
  assert.match(html, /native\.resumeAudio/);
  assert.match(html, /native\.seekAudio/);
  assert.match(html, /onPlaybackProgress:function/);
  assert.match(activitySource, /fun pauseAudio\(\)/);
  assert.match(activitySource, /fun resumeAudio\(\)/);
  assert.match(activitySource, /fun seekAudio\(positionMs: Double\)/);
  assert.match(activitySource, /onPlaybackProgress/);
  assert.match(
    activitySource,
    /File\(filesDir, "journal-media"\)\.canonicalFile/,
  );
  assert.match(
    activitySource,
    /File\(filesDir, "journal-media-objects"\)\.canonicalFile/,
  );
  assert.match(html, /voiceQueueRetryId/);
  assert.match(html, /native\.playAttachment\(String\(activeVoice\.id\)\)/);
});

test("keeps voice actions flat and shows real duration instead of Voice", () => {
  assert.match(
    html,
    /\.audio-actions\{padding:4px;border-radius:14px\}/,
  );
  assert.match(
    html,
    /\.audio-action\{[\s\S]*?min-height:44px;gap:3px/,
  );
  assert.match(html, /clickedAudio===activeAudioMenu/);
  assert.match(html, /event\.stopImmediatePropagation\(\)/);
  assert.match(html, /closeAudioActions\(\);\s*\},true\);/);
  assert.match(
    html,
    /\(voiceFile\?"--:--":""\)/,
  );
  assert.match(html, /data-voice-note="1"/);
  assert.match(html, /data-duration-pending="1"/);
  assert.match(html, /function hydrateVoiceDurations/);
  assert.match(html, /updateAudioDuration\(audioKey\.slice\(6\),duration\)/);
  assert.match(html, /\$\("audioDeleteDescription"\)\.textContent=""/);
  assert.match(html, /\$\("audioDeleteDescription"\)\.hidden=true/);
  assert.match(html, /\$\("audioDeleteConfirm"\)\.textContent="Delete"/);
});

test("uses the concise Select label", () => {
  assert.match(html, /data-text-action="select"[\s\S]*?<span>Select<\/span>/);
  assert.doesNotMatch(html, /<span>Select post<\/span>/);
});

test("never falls back to the legacy Aa editor", () => {
  assert.match(
    html,
    /function editorV2Enabled\(\)\{\s*return !!window\.XiaoyingEditorV2;/,
  );
  assert.doesNotMatch(html, /data-editor-engine=/);
  assert.doesNotMatch(html, /xiaoying-editor-engine/);
  assert.doesNotMatch(
    html,
    /openEditorV2\(null\)\.catch\(function\(\)\{openMixedEditorNew/,
  );
  assert.doesNotMatch(
    html,
    /openEditorV2\(entry\)\.catch\(function\(\)\{openMixedEditorForEntry/,
  );
});

test("keeps editor attachments out of the home composer", () => {
  assert.match(
    html,
    /if\(editorV2State\.open\)\{[\s\S]*?editorV2State\.draftFiles=[\s\S]*?return;[\s\S]*?draft=\{text:payload\.text\|\|""/,
  );
  assert.match(
    html,
    /draftFiles:hydratedDraftFiles[\s\S]*?if\(isNew&&editorV2State\.draftFiles\.length\)\{[\s\S]*?draft\.files=\[\];[\s\S]*?updateComposer\(\)/,
  );
});

test("post actions no longer require non-empty body text", () => {
  assert.match(
    html,
    /activeTextEntry=\{\s*id:id,\s*text:text,\s*body:body\b/,
  );
});

test("media events are isolated before post actions", () => {
  assert.match(html, /event\.stopPropagation\(\)/);
  assert.match(html, /data-audio-menu/);
  assert.match(html, /journal-media-card/);
});

test("exposes the AI command kernel through the editor bundle", () => {
  assert.match(editorSource, /createAiCommandController/);
  assert.match(editorSource, /snapshotForAi\(options = \{\}\)/);
  assert.match(editorSource, /previewCommand\(/);
  assert.match(editorSource, /applyCommand\(/);
  assert.match(editorSource, /undoLastAiCommand\(/);
  assert.match(editorBundle, /snapshotForAi/);
  assert.match(editorBundle, /undoLastAiCommand/);
});

test("routes editor Ying through one assistant entry without mode chips", () => {
  assert.match(html, /id="editorV2Ying"/);
  assert.match(
    html,
    /\$\("editorV2Ying"\)\.onclick=function\(\)\{\s*if\(editorV2Mode==="markdown"\)return;\s*closeEditorV2Surfaces\("note-canvas"\);\s*setEditorV2Mode\("ying"\);\s*openYingForEditor\(\)/
  );
  assert.doesNotMatch(html, /data-editor-ai-mode=/);
  assert.doesNotMatch(html, />Edit<\/button>[\s\S]*?>Layout<\/button>[\s\S]*?>Write<\/button>[\s\S]*?>Document<\/button>/);
  assert.match(html, /id="editorV2AiApply"/);
  assert.match(html, /id="editorV2AiCancel"/);
  assert.match(html, /id="editorV2AiUndo"/);
  assert.match(html, /function planEditorV2AiCommand/);
  assert.match(html, /function applyEditorV2AiPlan/);
  assert.match(html, /onJournalEditPlan:function/);
  assert.match(html, /native\.planJournalEdit/);
  assert.match(
    html,
    /editorV2AiPendingSnapshot\|\|\s*editorV2AiSnapshot\(\)/,
  );
  assert.match(html, /getAiState:function/);
  assert.match(html, /commitAiState:function/);
  assert.doesNotMatch(html, /<span>Ask Xiaoying<\/span>/);
  assert.match(html, /id="editorV2CustomCssClose"/);
  assert.match(
    html,
    /\$\("editorV2CustomCssClose"\)\.onclick=closeEditorV2Surfaces/,
  );
  assert.match(
    html,
    /id="editorV2AiUndo" type="button" disabled>Undo/,
  );
  assert.doesNotMatch(
    html,
    /id="editorV2AiUndo"[^>]*hidden/,
  );
  assert.doesNotMatch(html, /id="editorV2AiScope"/);
  assert.doesNotMatch(html, /function updateEditorV2AiScope/);
  assert.doesNotMatch(html, /textContent="Undone"/);
});

test("binds AI edits and sends to stale checks and persisted save receipts", () => {
  assert.match(html, /journal-ai-edit-rules\.js/);
  assert.match(html, /function editorV2AiSnapshotStillCurrent/);
  assert.match(html, /function markEditorV2AiProposalStale/);
  assert.match(html, /receiptVerified\(payload\)/);
  assert.match(html, /if\(payload\.receipt\)\{/);
  assert.match(html, /Send blocked: /);
  assert.match(html, /Saved on this phone · verified/);
  const applyStart = html.indexOf("function applyEditorV2AiPlan");
  const applyEnd = html.indexOf("function cancelEditorV2AiPreview", applyStart);
  const applySource = html.slice(applyStart, applyEnd);
  assert.match(applySource, /editorV2AiSnapshotStillCurrent/);
  const timelineStart = html.indexOf("async function applyYingPlanToTimelinePost");
  const timelineEnd = html.indexOf("function closeYing", timelineStart);
  const timelineSource = html.slice(timelineStart, timelineEnd);
  assert.doesNotMatch(timelineSource, /editorV2AiSnapshotStillCurrent/);
  assert.match(timelineSource, /editorV2State\.api\.previewCommand\(/);
  assert.match(timelineSource, /button\.textContent=originalButtonLabel/);
  assert.match(activitySource, /JournalEntrySaveReceipt\.build/);
  assert.match(activitySource, /Saved content could not be verified/);
});

test("binds exact AI text patches to the inline-preserving editor kernel", () => {
  assert.match(html, /operation\.find!==undefined/);
  assert.match(html, /The exact text patch target is ambiguous/);
  assert.match(editorBundle, /find was not found/);
  assert.match(editorBundle, /crosses inline formatting/);
  assert.match(editorBundle, /Localized text patches overlap/);
});

test("adds voice dictation to the shared Ying input", () => {
  assert.match(html, /id="yingVoiceAction"/);
  assert.match(html, /native\.startYingVoice/);
  assert.match(html, /native\.finishYingVoice/);
  assert.match(html, /onJournalCommandTranscript:function/);
  assert.match(html, /insertEditorV2AiTranscript/);
  assert.match(
    html,
    /input\.dispatchEvent\(new Event\("input",\{bubbles:true\}\)\)/,
  );
  assert.match(activitySource, /fun startCommandDictation\(\)/);
  assert.match(activitySource, /fun finishCommandDictation\(\)/);
  assert.match(activitySource, /fun cancelCommandTranscription\(\)/);
  assert.match(html, /native\.cancelCommandTranscription/);
  assert.match(html, /command-dictation-transcription-cancelled/);
  assert.match(
    activitySource,
    /addToDraft = false,[\s\S]*onJournalCommandTranscript/,
  );
  assert.match(activitySource, /JSONObject\(\)\.put\("text", text\)/);
});

test("adds an explicit full-duplex Ying voice session without auto-listening", () => {
  assert.match(html, /id="yingVoiceSession"/);
  assert.match(html, /id="yingVoiceSessionLabel">Voice</);
  assert.match(html, /data-mode="idle"/);
  assert.match(html, /id="yingVoiceMode"/);
  assert.match(
    html,
    /id="yingVoiceAction"[\s\S]{0,160}data-mode="attach"/,
  );
  assert.match(html, /native\.startYingVoiceSession/);
  assert.match(html, /native\.interruptYingVoiceSession/);
  assert.match(html, /native\.stopYingVoiceSession/);
  assert.match(html, /onYingVoiceEvent:function/);
  assert.match(html, /function handleYingVoiceEvent/);
  assert.match(
    html,
    /type==="speech_started"[\s\S]*?yingVoiceUserTurn=null;[\s\S]*?yingVoiceAssistantTurn=null/,
  );
  assert.match(html, /event\.journal_action===true/);
  assert.match(
    html,
    /event\.journal_action===true[\s\S]*?submitYingPrompt\(prompt,true\)/,
  );
  assert.match(html, /function stopYingVoiceSession/);
  assert.match(
    html,
    /renderYingEditorQuickActions\(\s*next\.page!=="telegram"/,
  );
  assert.match(html, /function yingHasEditablePostTarget\(\)/);
  assert.match(html, /event\.audio_pending===true/);
  assert.match(html, /if\(event\.local===true\)/);
  assert.match(activitySource, /\.put\("local",\s*true\)/);
  assert.match(html, /speaking:"Interrupt"/);
  assert.match(html, /type==="playback_done"/);
  assert.match(html, /function updateYingVoiceModeButton\(\)/);
  assert.match(html, /yingVoiceAutoClose/);
  assert.match(
    html,
    /type==="playback_done"[\s\S]*?if\(yingVoiceAutoClose&&!yingVoiceKeepOpenForAction\)\{\s*stopYingVoiceSession\(\)/,
  );
  assert.match(
    html,
    /function updateYingComposer\(\)[\s\S]*?\$\("yingVoiceAction"\)\.dataset\.mode="attach"/,
  );
  assert.match(
    html,
    /function updateYingComposer\(\)[\s\S]*?\$\("yingSend"\)\.disabled=/,
  );
  assert.match(
    html,
    /\$\("yingVoiceSession"\)\.onclick=function\(\)\{\s*if\(yingVoiceFallbackSpeaking\)[\s\S]*?if\(yingVoiceRecording\)/,
  );
  assert.match(html, /Speaking · tap to interrupt/);
  assert.match(
    html,
    /if\(yingVoiceSessionActive&&native\.stopYingVoiceSession\)/,
  );
  const voiceHandlerStart = html.indexOf("function handleYingVoiceEvent");
  const voiceHandlerEnd = html.indexOf(
    "function appendYingInline",
    voiceHandlerStart,
  );
  const voiceHandlerSource = html.slice(
    voiceHandlerStart,
    voiceHandlerEnd,
  );
  assert.ok(voiceHandlerStart >= 0 && voiceHandlerEnd > voiceHandlerStart);
  assert.doesNotMatch(voiceHandlerSource, /\.applyCommand\(/);
  assert.match(
    activitySource,
    /fun startYingVoiceSession\([\s\S]*?allowCloud: Boolean,[\s\S]*?conversationId: String/,
  );
  assert.match(activitySource, /fun interruptYingVoiceSession\(\)/);
  assert.match(activitySource, /fun stopYingVoiceSession\(\)/);
  assert.match(activitySource, /emit\("onYingVoiceEvent"/);
  assert.doesNotMatch(activitySource, /YingVoiceSessionClient\(/);
  assert.match(activitySource, /YingDirectQwenVoiceClient\(/);
  assert.match(activitySource, /preferredYingVoiceQwen\(/);
  assert.match(activitySource, /YingVoiceAudioEngine\(/);
  assert.match(voiceAudioEngineSource, /setCommunicationDevice/);
  assert.match(voiceAudioEngineSource, /clearCommunicationDevice/);
  assert.match(voiceAudioEngineSource, /RECORDSTATE_RECORDING/);
  assert.match(voiceAudioEngineSource, /if \(written < 0\)/);
  assert.match(activitySource, /YingVoiceBargeInDetector\(/);
  assert.match(activitySource, /weatherClient\.fetchForecast/);
  assert.match(activitySource, /voiceContext\(\)/);
  assert.match(activitySource, /YING_VOICE_WEATHER_CACHE_MS/);
  assert.match(activitySource, /launchTransport\(initialWeatherContext\)/);
  assert.match(activitySource, /refreshContextOnReady/);
  assert.match(activitySource, /yingSessionStore\.startRun/);
  assert.match(activitySource, /yingSessionStore\.finishRun/);
  assert.match(activitySource, /yingSessionStore\.recentConversation/);
  assert.match(activitySource, /conversationSummary\(/);
  assert.match(activitySource, /YingConversationRollup\.RECENT_TURNS/);
  assert.match(activitySource, /YingVoiceContext\.formatLongTerm/);
  assert.match(activitySource, /YingVoiceContext\.assembleTransport/);
  assert.match(
    yingAgentLoopSource,
    /page != "editor" && page != "timeline-post"/,
  );
  assert.match(html, /rememberYingSession\(conversationId\)/);
  assert.match(activitySource, /handleYingVoiceWeatherTool/);
  assert.match(activitySource, /sendToolResult/);
  assert.match(html, /yingVoiceLastUserText/);
  assert.match(html, /event\.name\|\|""\)==="ying_journal_action"/);
  assert.match(html, /function handleYingVoiceToolRequest/);
  assert.match(html, /operation==="apply"/);
  assert.match(html, /operation==="undo"/);
  assert.match(html, /operation==="dismiss"/);
  assert.match(html, /native\.sendYingVoiceToolResult/);
  assert.match(html, /keepVoice:true/);
  assert.match(html, /voiceTool:true/);
  assert.match(html, /if\(voiceTool\)\{\s*runRequest\.quickAction=true/);
  assert.match(html, /function completeYingVoicePlan/);
  assert.match(html, /quality_issues:qualityIssues/);
  assert.match(html, /quality_ready:/);
  assert.match(html, /function startYingVoiceToolKeepAlive/);
  assert.match(html, /native\.touchYingVoiceSession/);
  assert.match(html, /function startYingVoiceBackupTurn/);
  assert.match(html, /function rememberYingVoiceFallback/);
  assert.match(html, /Online voice limit reached\. Switching to backup voice\./);
  assert.match(
    html,
    /Online voice is not configured\. Using local dictation\./,
  );
  assert.match(
    html,
    /code==="note_private"\|\|\s*code==="cloud_disabled"\|\|\s*code==="provider_auth_failed"\|\|\s*code==="server_unconfigured"/,
  );
  assert.match(html, /Reconnecting "\+attempt/);
  assert.match(
    html,
    /submitYingPrompt\(text,yingVoiceFallbackCloudAllowed,\{\s*skipUserTurn:true/,
  );
  assert.match(html, /function finishYingVoiceBackupReply/);
  assert.match(html, /native\.speakYingBackupReply/);
  assert.match(html, /native\.stopYingBackupSpeech/);
  assert.match(html, /type==="backup_reply_done"/);
  assert.match(html, /type==="backup_speech_error"/);
  assert.match(html, /event\.engine==="qwen-tts"/);
  assert.match(html, /type==="backup_speech_fallback"/);
  assert.match(activitySource, /fun sendYingVoiceToolResult/);
  assert.match(activitySource, /fun touchYingVoiceSession/);
  assert.match(activitySource, /fun speakYingBackupReply/);
  assert.match(activitySource, /fun stopYingBackupSpeech/);
  assert.match(activitySource, /yingBackupSpeech/);
  assert.match(activitySource, /backup_reply_done/);
  assert.match(activitySource, /YingQwenBackupTtsClient\(/);
  assert.match(activitySource, /\.put\("engine", "qwen-tts"\)/);
  assert.match(activitySource, /type", "backup_speech_fallback"/);
  assert.match(activitySource, /yingVoiceDirectQwenActive/);
  assert.match(activitySource, /YingVoiceRoute\.Conversation/);
  assert.match(activitySource, /YingVoiceEvent\.Reconnecting/);
  assert.match(activitySource, /\.put\("type", "reconnecting"\)/);
  assert.match(html, /type==="reconnecting"/);
  assert.match(html, /reconnecting:"Cancel"/);
  assert.match(activitySource, /onStop\(\)[\s\S]*?stopYingVoiceSession/);
  assert.match(activitySource, /onDestroy\(\)[\s\S]*?stopYingVoiceSession/);
  assert.match(
    html,
    /function syncYingVoiceSessionWithNative\(\)/,
  );
  assert.match(html, /document\.addEventListener\("visibilitychange"/);
  assert.match(activitySource, /fun isYingVoiceSessionActive\(\): Boolean/);
});

test("shows attachment-only Ying turns after sending", () => {
  assert.match(html, /function renderYingUserAttachments\(/);
  assert.match(
    html,
    /appendYingChatTurn\("user",prompt,requestAttachments\)/
  );
  assert.match(html, /ying-chat-attachments/);
  assert.match(html, /data-ying-chat-attachment/);
});

test("hides internal empty-tool-call errors from Ying history", () => {
  assert.match(html, /function yingUserFacingMessage\(/);
  assert.match(html, /tool_call decision contains no/);
  assert.match(html, /Ying could not prepare that action\. Please try again\./);
});

test("hides invented tool-channel failures from restored history", () => {
  assert.match(html, /攻击通道/);
  assert.match(
    html,
    /if\(falseToolFailure&&!savedStaged\.length&&!eventCount\)/
  );
  assert.match(html, /setYingPanelSize\(rendered\?"answer":"compact"\)/);
});

test("offers one-step actions for every exposed Ying work tool", () => {
  assert.match(yingRulesSource, /stage_delete_note:"Delete note"/);
  assert.match(html, /yingRules\.stagedActionLabel\(tool\)/);
  assert.match(html, /tool==="stage_delete_note"/);
  assert.match(html, /native\.deleteEntry/);
  assert.doesNotMatch(
    yingRulesSource,
    /stage_publish_note:"Publish note"/,
  );
  assert.match(yingRulesSource, /image_edit:"Edit image"/);
  assert.match(yingRulesSource, /image_extract_text:"Extract text"/);
  assert.match(yingRulesSource, /image_ai:"Process with AI"/);
  assert.match(yingRulesSource, /image_enhance:"Enhance image"/);
  assert.match(yingRulesSource, /image_sticker:"Create sticker"/);
  assert.match(yingRulesSource, /image_remember:"Remember image"/);
  assert.match(yingRulesSource, /media_transcribe:"Transcribe media"/);
  assert.match(html, /native\.editImageAttachment/);
  assert.match(html, /native\.extractImageText/);
  assert.match(html, /native\.processImageWithAi/);
  assert.match(html, /native\.enhanceImage/);
  assert.match(html, /native\.createSticker/);
  assert.match(html, /native\.rememberImage/);
  assert.match(html, /native\.transcribeAudio/);
});

test("adds review-only AI title, summary and draft actions", () => {
  assert.match(html, /id="editorV2AiSuggestions"/);
  assert.match(html, /function renderEditorV2AiSuggestions/);
  assert.match(html, /function editorV2StructuralDiffHtml\(/);
  assert.match(html, /editorV2StructuralDiffHtml\(\s*nextHost/);
  assert.match(html, /INSERT · /);
  assert.match(html, /action\+"H"/);
  assert.match(html, /structuralChanges\.length/);
  assert.match(html, /function renderEditorV2AiSuggestions\(suggestions,target\)/);
  assert.match(html, /ying-result-suggestions/);
  assert.match(html, /hasInlineEditorChanges/);
  assert.match(html, /function applyEditorV2AiSuggestion/);
  assert.match(html, /data-ai-suggestion-action="copy"/);
  assert.match(html, /data-ai-suggestion-action="apply"/);
  assert.match(html, /insert_title/);
  assert.match(html, /insert_draft/);
  assert.match(html, /headingLevel===1/);
  assert.match(html, /aria-label="'\+escapeHtml\(editorV2AiSuggestionTitle/);
  assert.doesNotMatch(html, />Suggested summary<\/strong>/);
  assert.doesNotMatch(editorSource, /return "AI · Summary"/);
  assert.match(html, /editor-v2-ai-suggestion-text/);
  assert.match(html, /data-ai-suggestion-toggle/);
  assert.match(html, /text\.length>90/);
});

test("adds lightweight editor AI actions and vocabulary tag suggestions", () => {
  assert.match(html, /id="yingEditorQuickActions"/);
  assert.match(html, /id="yingEditorTagSuggestions"/);
  assert.match(html, /journal-writing-styles\.js/);
  assert.match(html, /journal-expression-style\.js/);
  assert.match(html, /data-ying-editor-action/);
  assert.match(html, /data-ying-polish-style/);
  assert.match(html, /yingEditorPolishTarget/);
  assert.match(html, /XiaoyingWritingStyles\.list/);
  assert.match(html, /XiaoyingWritingStyles\.prompt/);
  assert.match(html, /XiaoyingExpressionStyle\.guidance/);
  assert.match(html, /function recordYingExpressionDecision/);
  assert.match(html, /yingPendingExpressionStyle=String\(styleId\|\|""\)/);
  assert.match(html, /function cancelEditorV2AiPreview[\s\S]{0,900}recordYingExpressionDecision/);
  assert.match(html, /data-expression-style-memory/);
  assert.match(html, /Writing style memory forgotten/);
  assert.match(html, /action==="polish-style"/);
  assert.match(html, /function yingEditorCommand\(/);
  assert.match(html, /Shorten the selected text/);
  assert.match(html, /Translate the selected text/);
  assert.match(html, /Suggest one precise title/);
  assert.match(html, /\["outline","目录标题"/);
  assert.match(html, /\["finish-post","一键排版"/);
  assert.match(html, /\["summary","摘要总结"/);
  assert.match(html, /\["polish-post","全文润色"/);
  assert.match(html, /\["flow","理顺逻辑"\]/);
  assert.match(html, /\["proofread","校对"/);
  assert.match(html, /\["organize-media","编排媒体"\]/);
  assert.match(html, /\["extract-elements","提取元素"\]/);
  assert.match(html, /\["versions","多版本"\]/);
  assert.match(html, /\["metadata","信息"\]/);
  assert.match(html, /escapeHtml\(style\.name\|\|style\.label\)/);
  assert.match(html, /通读全文后自动决定模板、元素组合、摘要目录、引用与是否润色/);
  assert.match(html, /\["more-editor-actions",yingEditorMoreActions\?"收起":"更多"/);
  assert.match(html, /\["polish","智能润色"\]/);
  assert.match(html, /polish:source\.polish!==false/);
  assert.match(html, /action==="flow"/);
  assert.match(html, /action==="proofread"/);
  assert.match(html, /action==="organize-media"/);
  assert.match(html, /action==="extract-elements"/);
  assert.match(html, /action==="versions"/);
  assert.match(html, /只返回 6 个 suggest_version \{variant,text\}/);
  assert.match(html, /var isVersion=kind==="version"/);
  assert.match(html, /function openYingVersionDraft/);
  assert.match(html, /initialHtml:html/);
  assert.match(html, /initialDraftFiles:\[\]/);
  assert.match(html, /variant:"original"/);
  assert.match(html, /function rewriteYingVersionSuggestion/);
  assert.match(html, /action==="metadata"/);
  assert.match(html, /suggest_metadata \{kind,value,sourceBlockIds\}/);
  assert.match(html, /var isMetadata=kind==="metadata"/);
  assert.match(html, /function applyYingMetadataSuggestion/);
  assert.match(html, /Suggested mood/);
  assert.match(html, /timeline：items 按时间顺序/);
  assert.match(html, /before-after：items 必须正好 2 条/);
  assert.match(html, /word-card：只有正文明确解释/);
  assert.match(html, /merge_blocks \{blockId,nextBlockId,separator\?\}/);
  assert.match(html, /suggest_proofreading \{category,severity,message,blockIds\}/);
  assert.match(html, /var isFinding=kind==="finding"/);
  assert.match(html, /data-ai-suggestion-severity/);
  assert.match(html, /set_gallery_item_caption \{blockId,itemIndex,caption\}/);
  assert.match(html, /suggest_media_review \{issue=\\"duplicate\\"/);
  assert.match(html, /"media-duplicate":"Duplicate media"/);
  assert.match(html, /action==="outline"/);
  assert.match(html, /action==="finish-post"/);
  assert.match(html, /editorSnapshot\.finishGuidance/);
  assert.match(html, /component:"summary"/);
  assert.match(html, /lead、quote、highlight、tip、steps、callout、warning、closing/);
  assert.match(html, /quote 只能从所引用的正文块中逐字选取一句/);
  assert.match(html, /优先插入一条 quote（最多 1–2 条）/);
  assert.match(html, /优先用所选模板自带的首字下沉样式/);
  assert.match(html, /insert_heading/);
  assert.match(yingAgentLoopSource, /insert_heading \{afterBlockId,text,level=2\|3\}/);
  assert.match(yingAgentLoopSource, /component=lead\|summary\|contents/);
  assert.match(yingAgentLoopSource, /finishGuidance is the phone's deterministic shape check/);
  assert.match(yingAgentLoopSource, /Natural \(自然顺稿\)/);
  assert.match(aiDirectorSource, /Named polish styles are Natural/);
  assert.match(aiDirectorSource, /Diary \(更像日记\)/);
  assert.match(yingAgentLoopSource, /merge_blocks \{blockId,nextBlockId,separator\?\}/);
  assert.match(yingAgentLoopSource, /logic\/flow cleanup request/);
  assert.match(yingAgentLoopSource, /suggest_proofreading \{category=typo/);
  assert.match(yingAgentLoopSource, /Read-only proofreading finding/);
  assert.match(yingAgentLoopSource, /set_gallery_item_caption \{blockId,itemIndex,caption\}/);
  assert.match(yingAgentLoopSource, /suggest_media_review \{issue=duplicate/);
  assert.match(yingAgentLoopSource, /mediaPlan\.visualSimilarityAvailable is false/);
  assert.match(yingAgentLoopSource, /component=lead\|summary\|contents\|quote\|highlight\|tip\|steps\|callout\|warning\|timeline\|route\|dialogue/);
  assert.match(yingAgentLoopSource, /For an element-extraction request/);
  assert.match(yingAgentLoopSource, /suggest_metadata \{kind=tag\|mood/);
  assert.match(yingAgentLoopSource, /Metadata suggestions are review-only/);
  assert.match(aiDirectorSource, /Logical-flow requests should use only/);
  assert.match(aiDirectorSource, /merge_blocks \{blockId,nextBlockId,separator\?\}/);
  assert.match(aiDirectorSource, /suggest_proofreading \{category=typo/);
  assert.match(aiDirectorSource, /Never choose which conflicting fact is correct/);
  assert.match(aiDirectorSource, /set_gallery_item_caption \{blockId,itemIndex,caption\}/);
  assert.match(aiDirectorSource, /suggest_media_review \{issue=duplicate/);
  assert.match(aiDirectorSource, /mediaPlan\.visualSimilarityAvailable is false/);
  assert.match(aiDirectorSource, /For element extraction, return 1-4 useful/);
  assert.match(aiDirectorSource, /suggest_metadata \{kind=tag\|mood/);
  assert.match(aiDirectorSource, /Metadata suggestions are review-only/);
  assert.match(yingAgentLoopSource, /suggest_version \{variant=concise\|gentle/);
  assert.match(yingAgentLoopSource, /For multi-version output, return six review-only/);
  assert.match(aiDirectorSource, /Multi-version requests return six review-only/);
  assert.match(aiDirectorSource, /\.put\("max_tokens", 4_096\)/);
  assert.match(documentCss, /\[data-component-role="timeline"\]/);
  assert.match(documentCss, /\[data-component-role="before-after"\]/);
  assert.match(documentCss, /\[data-component-role="word-card"\]/);
  assert.match(html, /window\.XiaoyingEditorV2\.suggestTags/);
  assert.match(html, /timelineEntry[\s\S]*?editorV2State\.tags\|\|\[\]/);
  assert.match(html, /function addYingEditorSuggestedTag\(/);
  assert.match(
    html,
    /renderYingEditorQuickActions\(\s*next\.page!=="telegram"/,
  );
  assert.doesNotMatch(html, /class="ying-quick-label"/);
  assert.match(html, /function renderYingTimelineSuggestions\(/);
  assert.match(html, /function applyYingTimelineSuggestion\(/);
  assert.match(html, /yingContextRequest\.page==="timeline-post"[\s\S]*?native\.editJournalEntry/);
  assert.match(editorSource, /suggestTags/);
});

test("offers five grounded summary variants with edit rewrite and discard", () => {
  assert.match(html, /variant 必须分别为/);
  assert.match(html, /one_line：一句话摘要\/导语/);
  assert.match(html, /three_line：text 用换行分成正好三行/);
  assert.match(html, /key_points：items 正好 3–5 条关键事实/);
  assert.match(html, /share_copy：适合发微信或朋友圈/);
  assert.match(html, /original_sentence：从正文逐字摘录/);
  assert.match(html, /sourceBlockIds/);
  assert.match(html, /function editorV2AiSummaryVariantLabel/);
  assert.match(html, /function editorV2AiSuggestionSourcesMarkup/);
  assert.match(html, /function rewriteYingSummarySuggestion/);
  assert.match(html, /setAttribute\("data-summary-variants","true"\)/);
  assert.match(html, /data-ai-suggestion-edit/);
  assert.match(html, /data-ai-suggestion-action="rewrite"/);
  assert.match(html, /data-ai-suggestion-action="discard"/);
  assert.match(html, /editorV2AiSourceBlocks\(/);
  assert.match(
    html,
    /String\(operation\.variant\|\|""\)==="key_points"[\s\S]*?"• "\+String\(item/,
  );
  assert.match(
    yingAgentLoopSource,
    /suggest_summary \{variant=one_line\|three_line\|key_points\|share_copy\|original_sentence/,
  );
  assert.match(yingAgentLoopSource, /original_sentence must quote a cited source block verbatim/);
});

test("keeps outline binding lossless and skips forced structure on short posts", () => {
  assert.match(html, /使用 split_paragraph：segments\[\]\.text/);
  assert.match(html, /不能增删改词/);
  assert.match(html, /minimal 且没有现成小标题时不新增结构/);
  assert.match(html, /目录项会自动绑定实际 H2\/H3 块/);
  assert.match(html, /Short post—outline skipped/);
  assert.match(html, /guidance\.allowContents!==true/);
  assert.match(html, /await ensureJournalEditorLibraries\(\)/);
  assert.match(html, /function yingEditorCommand\(action,selection,guidance\)/);
  assert.match(
    yingAgentLoopSource,
    /split_paragraph \{blockId,segments=\[\{text,heading\?,headingLevel\?\}\]\}/,
  );
  assert.match(
    yingAgentLoopSource,
    /concatenating segments\[\]\.text in order\s+must reproduce the original paragraph/,
  );
  assert.match(
    yingAgentLoopSource,
    /Contents items are bound to actual H2\/H3 block ids/,
  );
  assert.match(editorSource, /const ContentsLinkGuard = new Plugin/);
  assert.match(editorSource, /contentsTarget/);
  assert.match(editorSource, /data-toc-target/);
  assert.match(editorSource, /addProseMirrorPlugins\(\)/);
});

test("finish post can optimize title and ground extra modules without forcing templates", () => {
  assert.match(html, /H1 标题可单独优化/);
  assert.match(html, /正文有两条合法路径/);
  assert.match(html, /允许增加有根据的比喻、拟人、通感、光影、声音、质感/);
  assert.match(html, /不得新增原文和作者本轮补充都没有的具体对象、航班、车辆、人物/);
  assert.match(html, /作者本轮消息中明确给出的见闻、动作、对象或画面/);
  assert.match(html, /必须同时视为已授权素材|属于已授权素材/);
  assert.match(html, /去 AI 味是硬约束/);
  assert.match(html, /每段最多一处新鲜意象/);
  assert.match(html, /默认编辑人格/);
  assert.match(html, /会观察、会讲故事的同行者/);
  assert.match(html, /以上是通用编辑方法，不是要求复刻某篇示例/);
  assert.match(html, /作者本人的说话方式优先于文采/);
  assert.match(html, /不能突然变成散文家、导游文案或公众号写手/);
  assert.match(html, /title 操作（如有）→ summary → contents/);
  assert.match(html, /可把它当作灵活组合画布/);
  assert.match(html, /每个内容模块都必须带 sourceBlockIds/);
  assert.match(html, /timeline、route、dialogue、checklist、budget、before-after、fold、word-card/);
  assert.match(html, /set_gallery_layout 选择 single、duo、grid、polaroid 或 filmstrip/);
  assert.match(html, /Plain 路径/);
  assert.match(html, /remove_page_format 回到 Plain/);
  assert.match(html, /no_change/);
  assert.match(html, /var noChangeOperation=stagedPlan/);
  assert.match(
    yingAgentLoopSource,
    /return one complete[\s\S]*?replace_text \{blockId,text\} for every polishable/,
  );
  assert.match(
    yingAgentLoopSource,
    /Enrichment is allowed at the expressive layer:[\s\S]*?concrete sensory/,
  );
  assert.match(
    yingAgentLoopSource,
    /Only entities, events or numbers absent from[\s\S]*?both the draft and the owner's current request are forbidden/,
  );
  assert.match(
    yingAgentLoopSource,
    /Remove AI flavor as a hard rule/,
  );
  assert.match(
    yingAgentLoopSource,
    /default editorial personality: an observant companion/,
  );
  assert.match(
    yingAgentLoopSource,
    /treat every earlier example only as evidence of this[\s\S]*?general method/,
  );
  assert.match(
    yingAgentLoopSource,
    /The author's own speaking voice always outranks[\s\S]*?literary polish/,
  );
  assert.match(
    yingAgentLoopSource,
    /fused-journal is the\s+flexible\s+composition canvas/,
  );
  assert.match(
    yingAgentLoopSource,
    /insert_component \{afterBlockId,component=lead\|summary\|contents\|quote\|highlight\|tip\|steps\|callout\|warning\|timeline\|route\|dialogue\|checklist\|budget\|fold\|word-card\|before-after\|ornament\|media-slot\|closing,text\?,items\?,sourceBlockIds\?\}/,
  );
  assert.match(yingAgentLoopSource, /no_change \{reason\}/);
});

test("keeps editor block IDs stable across AI snapshots", () => {
  assert.match(editorSource, /function htmlWithStableBlockIds\(\)/);
  assert.match(editorSource, /blockIdNormalization/);
  assert.match(editorSource, /getHtml: \(\) => htmlWithStableBlockIds\(\)/);
  assert.match(editorSource, /buildAiSnapshot\(htmlWithStableBlockIds\(\)/);
});

test("keeps summary and contents roles inside sanitized page templates", () => {
  assert.match(
    editorSource,
    /lower === "data-component-role"\) return;/,
  );
  assert.doesNotMatch(
    editorSource,
    /lower === "data-component-role"\)\s*\{[\s\S]{0,80}removeAttribute/,
  );
  assert.match(htmlTemplateSource, /var pageRoleCss=\[/);
  assert.match(htmlTemplateSource, /data-component-role="summary"/);
  assert.match(htmlTemplateSource, /data-component-role="contents"/);
});

test("undoes an AI finish plan together with its page template", () => {
  assert.match(html, /editorV2AiTemplateUndo=plannedTemplateId/);
  assert.match(html, /aiUndo:editorV2AiTemplateUndo/);
  assert.match(html, /aiUndo:openOptions\.aiUndo\|\|null/);
  assert.match(html, /function noteCanvasUndoAvailable\(\)/);
  assert.match(html, /if\(noteCanvasState\.aiUndo\)\{/);
  assert.match(html, /editorV2CanvasUndo=aiUndo/);
  assert.match(html, /noteCanvasState\.aiUndo=null/);
});

test("lets the owner apply only selected parts of a Ying plan", () => {
  assert.match(html, /data-ying-plan-operation/);
  assert.match(html, /editorV2AiResultDisabled\.has\(operationIndex\)/);
  assert.match(html, /editorV2AiResultDisabled\.add\(index\)/);
  assert.match(html, /Apply selected \(/);
  assert.match(html, /subsetPreview=editorV2State\.api\.previewCommand/);
  assert.match(html, /Choose at least one part of Ying's plan to apply/);
  assert.match(html, /data-ying-plan-field/);
  assert.match(html, /contenteditable="plaintext-only"/);
  assert.match(html, /editorV2AiResultDirty=true/);
  assert.match(html, /Apply edited/);
  assert.match(html, /split\(\/\\s\*·\\s\*\/\)/);
  assert.match(html, /data-ying-plan-preset/);
  assert.match(html, /Template only/);
  assert.match(html, /Content only/);
  assert.match(html, /function applyYingPlanPreset\(/);
  assert.match(html, /editorV2AiResultEdited\.add\(index\)/);
  assert.match(html, /data-ying-plan-template/);
  assert.match(html, /ying-plan-template-select/);
  assert.match(html, /templateOperation\.templateId=String/);
  assert.match(html, /editorV2AiResultOriginalPlan/);
  assert.match(html, /data-ying-plan-reset/);
  assert.match(html, /function resetYingPlanToOriginal\(/);
  assert.match(
    html,
    /editorSourceHtml:String\([\s\S]*?snapshot&&\(snapshot\.planHtml\|\|snapshot\.pageHtml\)\|\|snapshotSource/,
  );
  assert.match(html, /window\.XiaoyingEditorV2\.planCommand\(/);
  assert.match(html, /appendYingPlanPresetControls\(\s*timelineDiff/);
  assert.match(html, /applyToPost\.textContent="Apply edit"/);
});

test("keeps long suggestions compact until expanded", () => {
  assert.match(
    editorCss,
    /\.editor-v2-ai-suggestions\{[\s\S]*?max-height:132px/,
  );
  assert.doesNotMatch(editorCss, /\.editor-v2-ai-suggestion header/);
  assert.match(
    editorCss,
    /\.editor-v2-ai-suggestion-text\{[\s\S]*?-webkit-line-clamp:2/,
  );
  assert.match(
    editorCss,
    /data-expanded="true"[\s\S]*?display:block;[\s\S]*?-webkit-line-clamp:unset/,
  );
  assert.match(
    html,
    /toggle\.textContent=expanded\?"Less":"More"/,
  );
  assert.match(
    html,
    /!\/\^AI · \(Title\|Summary\|Draft\)\$\/\.test\(label\)/,
  );
});

test("keeps AI planning cancellable and ignores late responses", () => {
  assert.match(html, /var editorV2AiPlanning = false/);
  assert.match(html, /function cancelEditorV2AiPlanning/);
  assert.match(html, /button\.textContent=editorV2AiPlanning\?"Cancel":"Plan"/);
  assert.match(
    html,
    /editorV2AiRequestId=""[\s\S]*?Planning cancelled\./,
  );
  assert.match(
    html,
    /if\(editorV2AiPlanning\)\{[\s\S]*?editorV2AiRequestId=""/,
  );
});

test("keeps long published titles on one readable line", () => {
  const start = html.indexOf("function editorV2InlineExportHtml");
  const end = html.indexOf("\n  function editorV2ExportHtml", start);
  const source = html.slice(start, end);

  assert.match(source, /querySelectorAll\("h1"\)/);
  assert.match(source, /textContent.*length/);
  assert.match(source, /font-size/);
  assert.match(source, /white-space","nowrap"/);
  assert.doesNotMatch(source, /text-overflow/);
});

test("keeps theme buttons out of the reading preview", () => {
  const start = html.indexOf("function toggleEditorV2Preview");
  const end = html.indexOf("\n  $(", start);
  const source = html.slice(start, end);

  assert.match(
    source,
    /\$\("editorV2ThemePicker"\)\.hidden=true/,
  );
  assert.doesNotMatch(
    source,
    /editorV2ThemePicker"\)\.hidden=!editorV2State\.preview/,
  );
});

test("renders restrained editable semantic component roles", () => {
  for (const role of [
    "lead",
    "highlight",
    "tip",
    "steps",
    "photo-pair",
    "closing",
  ]) {
    assert.match(
      documentCss,
      new RegExp(`data-component-role="${role}"`),
    );
  }
  assert.match(documentCss, /data-component-role/);
});

test("applies Polish rules to the live editor, not only on export", () => {
  const start = html.indexOf("function editorV2PolishCss()");
  const end = html.indexOf("\n  function renderEditorV2Preview", start);
  const source = html.slice(start, end);

  assert.match(source, /buildPolishStyleBlock/);
  assert.match(source, /editorV2State\.polishRules/);
  assert.match(source, /var polishCss=editorV2PolishCss\(\)/);
});

test("keeps Polish and reading typography inside the MA preview", () => {
  const start = html.indexOf("function renderNoteCanvasPreview()");
  const end = html.indexOf("\n  async function openNoteCanvas", start);
  const source = html.slice(start, end);

  assert.match(html, /function editorV2PolishCss\(\)/);
  assert.match(html, /function editorV2PageReadingCss\(\)/);
  assert.match(
    source,
    /extraCss:\[\s*editorV2PolishCss\(\),\s*editorV2PageReadingCss\(\),\s*accessoryCss\s*\]/,
  );
  assert.match(
    html,
    /\[data-fused-role="lead"\][\s\S]*?var\(--reading-base-font-size,20px\)/,
  );
  assert.match(
    html,
    /\[data-fused-role="title"\] h1[\s\S]*?26px/,
  );
});

test("keeps page-template CSS out of the normal Write editor", () => {
  const start = html.indexOf("function applyEditorV2Theme()");
  const end = html.indexOf("\n  function renderEditorV2Preview", start);
  const source = html.slice(start, end);
  assert.match(
    source,
    /pageTemplate&&editorV2State\.preview/,
  );
  assert.match(source, /:pageTemplate\s*\?\{ok:true,css:""\}/);
});

test("keeps page templates intact for MA and flattens normal editing", () => {
  const start = html.indexOf("function editorV2PageSourceForEditing(");
  const end = html.indexOf(
    "\n  async function editorV2TemplateSourceHtml",
    start,
  );
  const source = html.slice(start, end);
  assert.match(source, /new DOMParser\(\)/);
  assert.match(source, /querySelector\("\.xy-fused-page,\.xy-littleh-page"\)/);
  assert.match(source, /querySelectorAll\("\[data-fused-block\]"\)/);
  assert.match(source, /options&&options\.preservePage===true/);
  assert.match(source, /wrapSnippetHtml\(\{/);
  assert.match(source, /block\.replaceWith\.apply/);
  assert.match(source, /editingRoot\.innerHTML/);
  assert.match(
    html,
    /editingPageSource&&openOptions\.pageEditor!==true[\s\S]*?entryThemeId="plain"/,
  );
  assert.match(
    html,
    /preservePage:\s*editingPageSource&&openOptions\.pageEditor===true/,
  );
  assert.match(
    html,
    /preservePage:\s*savedEditingPageSource&&\s*openOptions\.pageEditor===true/,
  );
});

test("normalizes repeated page wrappers before editing", () => {
  const start = html.indexOf("function editorV2NormalizePageTemplateSource(");
  const end = html.indexOf("\n  function editorV2PageSourceForEditing", start);
  const source = html.slice(start, end);
  assert.match(source, /collapseNestedPage/);
  assert.match(source, /replaceChildren\(wrap\)/);
});

test("captures every live MA edit before Apply or Save", () => {
  assert.match(html, /function noteCanvasSyncPreviewSource\(/);
  for (const functionName of [
    "async function applyNoteCanvas(options)",
    "function persistNoteCanvasDraftNow()",
  ]) {
    const start = html.indexOf(functionName);
    const end = html.indexOf("\n  }", start);
    const source = html.slice(start, end);
    assert.match(source, /noteCanvasSyncPreviewSource\(\)/);
  }
});

test("keeps the fused page root when serializing MA preview edits", () => {
  const start = html.indexOf("function noteCanvasSerializePreviewArticle(");
  const end = html.indexOf("\n  function noteCanvasInsertionSnapshot", start);
  const source = html.slice(start, end);
  assert.match(source, /page\.outerHTML=sourcePage\.outerHTML/);
  assert.doesNotMatch(source, /page\.innerHTML=html/);
});

test("isolates inline styles and removes empty style wrappers", () => {
  const start = html.indexOf("function fusedInlineStyleSpan(range)");
  const end = html.indexOf("\n  function fusedTextValue", start);
  const source = html.slice(start, end);
  assert.match(source, /rangeSelectsContents/);
  assert.match(source, /createRange\(\)/);
  assert.match(
    html,
    /function rangeSelectsContents\([\s\S]*?selectNodeContents\(element\)/,
  );
  assert.match(
    html,
    /querySelectorAll\("\[data-fused-inline-style\]"\)/,
  );
  assert.match(html, /function mergeNestedInlineStyleSpans\(/);
  assert.match(html, /mergeNestedInlineStyleSpans\(host\)/);
  assert.match(
    html,
    /function noteCanvasSerializePreviewArticle\([\s\S]*?mergeNestedInlineStyleSpans\(article\)/,
  );
  assert.match(html, /removeEmptyInlineStyles\(article\)/);
});

test("keeps decorative dividers compact and recovers page images", () => {
  assert.match(
    html,
    /\.xy-fused-page svg\[viewBox="0 0 160 28"\][\s\S]*?max-width:240px!important/,
  );
  assert.match(html, /id="noteCanvasDecorSvgStyle"/);
  assert.match(html, /function bindNoteCanvasImageFallbacks\(/);
  assert.match(
    html,
    /bridge\.resolveAttachmentPath\(/,
  );
  assert.match(html, /bindNoteCanvasImageFallbacks\(article\)/);
});

test("resolves current phone media paths before editing a post", () => {
  assert.match(html, /function editorV2ResolvedAttachments\(/);
  assert.match(html, /native\.resolveAttachmentPath\(/);
  assert.match(
    html,
    /editorV2HydrateRichDocument\(\s*html,\s*editorAttachments/,
  );
  assert.match(
    activitySource,
    /fun resolveAttachmentPath\(\s*id: String,\s*fileName: String,?\s*\): String/,
  );
  assert.match(
    activitySource,
    /walkTopDown\(\)[\s\S]*?file\.name\.endsWith\(/,
  );
});

test("keeps fused post titles compact at the phone reading size", () => {
  assert.match(
    html,
    /\.entry-body\.page-template \.xy-fused-page h1,[\s\S]*?font-size:calc\(26px\*var\(--reading-font-scale\)\)!important/,
  );
  assert.match(activitySource, /settings\.textZoom = 100/);
});

test("keeps published-post Edit deterministic inside MA", () => {
  const start = html.indexOf("function openEntryEditor(entryId)");
  const end = html.indexOf("\n  function closeEntryEditor()", start);
  const source = html.slice(start, end);
  assert.match(
    source,
    /openEditorV2\(entry,\{[\s\S]*?pageEditor:true,[\s\S]*?openMa:true/,
  );
  assert.doesNotMatch(
    source,
    /pageEditor:pageEditor/,
  );
  assert.match(
    html,
    /\$\("editorV2Root"\)\.hidden=openOptions\.pageEditor===true;\s*\$\("editorV2Preview"\)\.hidden=true/,
  );
  const snippetStart=html.indexOf("function applyEditorV2SnippetStyle(");
  const snippetEnd=html.indexOf(
    "\n  function insertEditorV2SnippetNow",
    snippetStart,
  );
  assert.doesNotMatch(
    html.slice(snippetStart,snippetEnd),
    /openOptions\.pageEditor/,
  );
});

test("does not paint a pink block behind selected page-template posts", () => {
  assert.match(
    html,
    /\.entry-body\.page-template\.text-selection-active\{[\s\S]*?background:transparent;[\s\S]*?box-shadow:none/,
  );
});

test("restores a full-height Polish editor with sticky actions", () => {
  assert.match(
    editorCss,
    /#editorV2AiCommand\{[^}]*height:132px[^}]*min-height:132px/s,
  );
  assert.doesNotMatch(editorCss, /is-keyboard-compact/);
  assert.doesNotMatch(html, /is-keyboard-compact/);
  assert.match(
    editorCss,
    /\.editor-v2-ai-panel \.editor-v2-css-actions\{[\s\S]*?position:sticky[\s\S]*?bottom:0/,
  );
  assert.match(
    editorCss,
    /\.editor-v2-css-sheet textarea:not\(#editorV2AiCommand\)/,
  );
  assert.match(
    editorCss,
    /\.editor-v2-ai-panel>\*\{flex:none\}/,
  );
});

test("removes Images and Voice from the primary journal toolbar", () => {
  assert.doesNotMatch(html, /data-entry-filter="images"/);
  assert.doesNotMatch(html, /data-entry-filter="voice"/);
  assert.doesNotMatch(html, /data-entry-filter="files">Files/);
  assert.match(html, /data-entry-filter="favorites">Favorites/);
  assert.match(html, /data-entry-filter="pinned">Pinned/);
});

test("renders HTML editor photos as full-width, openable images", () => {
  assert.match(
    editorSource,
    /from "\.\/rich-document\.mjs"/,
  );
  assert.match(editorSource, /resolveRichMediaReferences/);
  assert.match(html, /editorV2HydrateRichDocument\(/);
  assert.match(html, /Unresolved photos or videos/);
  assert.match(
    html,
    /resolved\.length===1[\s\S]*?\?"single"/,
  );
  assert.match(
    html,
    /data-media-index="'[\s\S]*?data-file-menu="1"/,
  );
  assert.match(
    html,
    /anchor\.tagName==="IMG" \? anchor : anchor\.querySelector\("img"\)/,
  );
  assert.match(
    html,
    /fileMenu\.matches\("img\[data-file-menu\]"\)/,
  );
  assert.match(
    html,
    /id:attachmentId\|\|"inline-image"/,
  );
  assert.match(
    html,
    /editJournalEntryHtml\([\s\S]*?JSON\.stringify\(attachmentPayload\.files\)/,
  );
  assert.match(
    activitySource,
    /updatePendingText\([\s\S]*?additionalFiles/,
  );
  assert.match(
    activitySource,
    /outbox\.persistEditorAttachments\(entryId, additionalFiles\)/,
  );
  assert.match(
    activitySource,
    /JournalHtmlDraftNormalizer\.normalize\(\s*bodyHtml,[\s\S]*?existingAttachments\.length\(\)/,
  );
  assert.match(
    activitySource,
    /localMetadataStore\.setLocalAttachments\(/,
  );
  assert.match(
    html,
    /journal-html-image\{[\s\S]*?clip-path:inset\(0 round 8px\)/,
  );
  assert.match(
    html,
    /journal-html-image \.image-attachment img\{[\s\S]*?margin:0;object-fit:cover/,
  );
  assert.match(
    documentCss,
    /data-media-layout="single"\][\s\S]*?clip-path:inset\(0 round var\(--media-radius,8px\)\)/,
  );
  assert.match(
    documentCss,
    /\.journal-gallery\[data-media-layout="single"\] img\{[\s\S]*?aspect-ratio:4\/3;object-fit:cover/,
  );
});

test("reserves scroll space so the post bottom can clear the Polish panel", () => {
  assert.match(
    html,
    /\.editor-v2\.has-bottom-sheet \.editor-v2-scroll\{[\s\S]*?--editor-bottom-sheet-space/,
  );
  assert.match(
    html,
    /\$\("editorV2"\)\.classList\.add\("has-bottom-sheet"\)/,
  );
  assert.match(
    html,
    /\$\("editorV2"\)\.classList\.remove\("has-bottom-sheet"\)/,
  );
  assert.match(html, /ResizeObserver/);
});

test("renders visible table borders even in the transparent plain theme", () => {
  assert.match(
    documentCss,
    /\.journal-simple-table td\{[\s\S]*?border:1px solid rgba\(163,74,99,/,
  );
  assert.match(
    documentCss,
    /\.journal-simple-table\{[\s\S]*?background:rgba\(163,74,99,/,
  );
});

test("does not serialize block-id factory functions into nested table cells", () => {
  assert.doesNotMatch(
    editorSource,
    /blockId:\s*\{\s*default:\s*\(\)\s*=>\s*createBlockId/,
  );
});

test("routes Ask and editor AI through the unified Ying bridge", () => {
  assert.match(html, /id="yingButton"/);
  assert.match(html, /id="yingOverlay"/);
  assert.match(html, />\s*Ying\s*</);
  assert.match(html, /native\.startYingRun\(/);
  assert.match(html, /native\.cancelYingRun\(/);
  assert.match(html, /onYingEvent:function/);
  assert.match(
    html,
    /\$\("yingButton"\)\.onclick=function\(\)\{\s*openYing\(\{page:"timeline"/,
  );
  assert.match(html, /function openYingForEditor\(/);
  assert.match(html, /editorV2State\.api\.snapshotForAi\(/);
  assert.match(
    html,
    /if\(next\.page==="editor"\)\{[\s\S]*?Edit this post, rewrite it, or adjust its layout/,
  );
  assert.match(
    html,
    /else if\(next\.page==="timeline-post"\)\{[\s\S]*?Ask about this post or tell Ying what to do/,
  );
  assert.match(html, /\.previewCommand\(/);
  assert.match(
    html,
    /\$\("editorV2Ying"\)\.onclick=function\(\)\{[\s\S]*?openYingForEditor\(\)/
  );
  assert.doesNotMatch(
    html,
    /\$\("editorV2AiPlan"\)\.onclick=planEditorV2AiCommand;/,
  );
  assert.doesNotMatch(html, /\$\("memoryClose"\)\.onclick/);
  assert.doesNotMatch(html, /\$\("memoryOverlay"\)\.onclick/);
  assert.doesNotMatch(html, /\$\("memoryAskButton"\)\.onclick/);
  assert.doesNotMatch(html, /\$\("memoryCounselButton"\)\.onclick/);
  assert.doesNotMatch(html, /\$\("memoryQuestion"\)\.addEventListener/);
  assert.doesNotMatch(html, /\$\("memoryOutput"\)\.onclick/);
});

test("separates the native bridge from page callbacks", () => {
  assert.match(
    activitySource,
    /addJavascriptInterface\(JournalNativeBridge\(\), "JournalBridge"\)/,
  );
  assert.match(html, /var native = window\.JournalBridge \|\| \{\};/);
  assert.match(html, /window\.JournalNative=\{/);
  assert.match(html, /onTimeline:function\(raw\)/);
  assert.match(html, /onState:function\(raw\)/);
});

test("makes Ying file artifacts and Markdown export actionable", () => {
  assert.match(html, /function renderYingArtifacts\(/);
  assert.match(
    html,
    /renderYingArtifacts\(stagedItems,actions\)/
  );
  assert.match(html, /data-ying-artifact-open/);
  assert.match(html, /data-ying-artifact-share/);
  assert.match(html, /native\.openYingWorkspaceFile/);
  assert.match(html, /native\.shareYingWorkspaceFile/);
  assert.match(yingRulesSource, /export_markdown:"Export Markdown"/);
  assert.match(
    html,
    /tool==="export_markdown"[\s\S]*?shareJournalEntry\([^;]+"markdown"/
  );
});

test("opens every structured document artifact from Ying results", () => {
  assert.match(html, /function yingArtifactFiles\(/);
  assert.match(html, /value\.markdownPath/);
  assert.match(html, /value\.htmlPath/);
  assert.match(html, /files\.forEach/);
});

test("exposes phone-local structured document execution to Ying surfaces", () => {
  assert.match(
    activitySource,
    /fun executeYingDocumentTool\(\s*tool: String,\s*argumentsJson: String,?\s*\)/s
  );
  assert.match(activitySource, /YingDocumentTools\.TOOL_NAMES/);
  assert.match(activitySource, /yingDocumentTools\.execute/);
});

test("never adds Edit in Write to Ying replies", () => {
  assert.doesNotMatch(html, /appendYingWriteAction\s*\(/);
  assert.doesNotMatch(html, /textContent="Edit in Write"/);
  assert.doesNotMatch(html, /textContent="Opening Write…"/);
});

test("restores Ying history without a writing shortcut", () => {
  const start = html.indexOf("function renderYingSessionConversation");
  const end = html.indexOf("\n  function resumeYingSession", start);
  const source = html.slice(start, end);

  assert.match(
    source,
    /appendYingChatTurn\("assistant",result\.message,null,\{[\s\S]*?kind:String\(run\.status/
  );
  assert.match(source, /result\.result/);
  assert.doesNotMatch(source, /appendYingWriteAction|Edit in Write/);
});

test("renders compact Ying plan and tool steps", () => {
  assert.match(html, /id="yingInputCard"/);
  assert.match(html, /id="yingModelButton"/);
  assert.match(html, /function appendYingStep/);
  assert.match(html, /type==="plan"/);
  assert.match(html, /type==="tool"/);
  assert.match(html, /data-ying-citation-entry/);
  assert.match(html, /function renderYingResult/);
});

test("restores the latest Ying conversation without a history surface", () => {
  assert.doesNotMatch(html, /id="yingHistoryButton"/);
  assert.doesNotMatch(html, /id="yingHistoryView"/);
  assert.doesNotMatch(html, /function loadYingHistory\(/);
  assert.match(html, /native\.listYingSessions\(/);
  assert.match(html, /native\.loadYingSession\(/);
  assert.match(html, /function resumeYingSession\(/);
  assert.match(html, /function restoreLastYingSession\(/);
  assert.doesNotMatch(html, /Delete all Ying history/);
});

test("gates Ying cloud context and keeps a local path", () => {
  assert.doesNotMatch(html, /id="yingCloudState"/);
  assert.match(html, /id="yingCloudConsentCard"/);
  assert.match(html, /id="yingCloudAllow"/);
  assert.match(html, /id="yingCloudLocal"/);
  assert.match(html, /native\.getYingCloudConsent\(/);
  assert.match(html, /native\.setYingCloudConsent\(/);
  assert.match(html, /cloud:!!cloud/);
  assert.match(html, /function submitYingPrompt\(prompt,cloud,options\)/);
  assert.match(html, /provider:yingProvider/);
});

test("keeps Ying chrome focused on profile and memory", () => {
  assert.doesNotMatch(html, /id="yingMoreButton"/);
  assert.doesNotMatch(html, /id="yingNewSessionButton"/);
  assert.doesNotMatch(html, /id="yingWorkspaceButton"/);
  assert.doesNotMatch(html, /id="yingRuntimeButton"/);
  assert.doesNotMatch(html, /id="yingPersonalButton"/);
  assert.match(html, /id="yingProfileButton"/);
  assert.match(html, /class="ying-wordmark"/);
  assert.doesNotMatch(html, /id="yingTitle"/);
  assert.match(html, /aria-label="Ying"/);
  assert.match(html, /ying-profile-avatar/);
  assert.match(
    html,
    /\.ying-wordmark\{[^}]*width:32px;height:32px/
  );
  assert.match(
    html,
    /\.ying-head-actions button\{[^}]*width:44px;min-width:44px;height:44px/
  );
  assert.match(
    html,
    /yingProfileButton"\)\.onclick=function\(\)\{\s*openYingPersonal\(\)/,
  );
  assert.match(html, /id="yingPersonalOverlay"/);
  assert.match(html, /id="yingPersonalContent"/);
  assert.match(html, /id="yingPersonalClose"/);
  assert.doesNotMatch(html, /id="yingPersonalTitle"/);
  assert.match(html, /aria-label="Ying profile and memory"/);
  assert.match(html, /function yingPersonalBody\(/);
  assert.doesNotMatch(html, /ying-memory-title/);
  assert.match(
    html,
    /\.ying-personal-content \.ying-profile-head strong\{[^}]*font-size:12px[^}]*font-weight:500/
  );
  assert.match(html, /id="yingClose"[^>]*><span aria-hidden="true">×<\/span>/);
  assert.match(
    html,
    /\.ying-head-actions\{[^}]*gap:0/
  );
  assert.match(
    html,
    /\.ying-resize-handle::after\{[^}]*top:-10px;bottom:-10px/
  );
  assert.match(html, /\.ying-personal-overlay\{[^}]*inset:0/);
  assert.match(
    html,
    /\$\("yingPrompt"\)\.blur\(\);\s*if\(native\.hideKeyboard\)native\.hideKeyboard\(\)/
  );
  assert.match(html, /id="yingResizeHandle"/);
  assert.ok(
    html.indexOf('id="yingResizeHandle"') <
      html.indexOf('class="journal-sheet-head ying-head"')
  );
  assert.match(
    html,
    /\.ying-resize-handle\{[^}]*height:24px[^}]*touch-action:none/
  );
  assert.match(
    html,
    /\.ying-sheet\[data-size="work"\]\{\s*height:65dvh\s*\}/
  );
  assert.doesNotMatch(html, /max-height:calc\(100dvh - 20px\)/);
  assert.match(html, /bindYingResizeHandle/);
  assert.match(html, /sheet\.classList\.add\("is-resizing"\)/);
  assert.match(html, /yingResizeGestureUntil=Date\.now\(\)\+350/);
  assert.match(html, /event\.key==="ArrowUp"\?32:-32/);
  assert.match(html, /function openYingPersonal/);
  assert.match(html, /native\.listYingRuntime/);
  assert.match(html, /runtime\.profile/);
  assert.match(html, /runtime\.memories/);
  assert.match(html, /saveYingPersonalDocument/);
  assert.match(html, /projectId:yingProjectId/);
  assert.match(html, /yingPromptDraftKey/);
  assert.match(html, /saveYingPromptDraft/);
  assert.match(
    html,
    /\$\("yingPrompt"\)\.value="";\s*clearYingPromptDraft\(\);\s*setYingAttachments\(\[\]\)/,
  );
  assert.match(html, /native\.addYingMemory/);
  assert.match(html, /memoryLabel\.textContent="memory"\+/);
  assert.match(html, /runLabel\.textContent="run status"/);
  assert.match(html, /addMemory\.textContent="Add"/);
  assert.match(html, /native\.startYingVoice/);
  assert.match(html, /openYingForTimelinePost/);
  assert.match(html, /data-text-action="ying"/);
  assert.doesNotMatch(html, /data-text-action="quote"/);
  assert.match(
    html,
    /\.ying-sheet\[data-size="compact"\] \.ying-head\{[^}]*position:relative/
  );
  assert.match(html, /var restoredDraft=false;\s*var restoredMode="edit"/);
  assert.match(html, /function openYingRuntimeView/);
  assert.doesNotMatch(html, /Skills &amp; tools/);
});

test("uses matching icon-only controls for Ying chats and profile", () => {
  const headerStart = html.indexOf('id="yingHead"');
  const panelStart = html.indexOf('id="yingSearchPanel"');
  const header = html.slice(headerStart, panelStart);
  assert.match(
    header,
    /<button id="yingSearchButton" type="button"[\s\S]*?aria-label="Ying chats and agents"[\s\S]*?<\/button>/
  );
  assert.doesNotMatch(header, /<span>Chats<\/span>/);
  assert.doesNotMatch(html, /ying-text-action/);
  assert.doesNotMatch(html, /#yingProfileButton\{/);
  assert.match(
    html,
    /\.ying-head-actions button\{[^}]*width:44px;min-width:44px;height:44px/
  );
  assert.match(
    html,
    /\.ying-head-actions svg\{[^}]*width:17px;height:17px/
  );
  assert.match(
    html,
    /\.ying-sheet\[data-size="compact"\] \.ying-head-actions button\{[^}]*width:32px;min-width:32px;height:32px/
  );
});

test("opens an English-only Mood time and value chart with compact controls", () => {
  assert.match(
    html,
    /class="top-actions"[\s\S]*?id="moodButton"[\s\S]*?id="writeButton"/
  );
  assert.match(html, /id="moodOverlay"/);
  assert.doesNotMatch(html, /id="moodCapture"/);
  assert.doesNotMatch(html, /id="moodScale"/);
  assert.doesNotMatch(html, /id="moodSubtitle"/);
  assert.doesNotMatch(html, /id="moodFootnote"/);
  assert.match(html, /id="moodChart" viewBox="0 0 340 246"/);
  assert.doesNotMatch(html, /Hey buddy/);
  assert.match(
    html,
    /class="mood-title-mark" id="moodTitle" aria-label="Mood"[\s\S]*?mood-mark-blossom/
  );
  assert.match(
    html,
    /class="mood-head-button" id="moodButton"[\s\S]*?mood-mark-blossom/
  );
  assert.match(
    html,
    /class="mood-mark-wave"[\s\S]*?M2\.6 15\.8C6\.2 15\.8 6\.8 10\.7 10\.8 10\.7/
  );
  assert.match(html, /mood-mark-blossom" transform="translate\(23\.8 8\.4\)/);
  assert.doesNotMatch(html, /mood-mark-leaf|mood-mark-pollen|rotate\(-8\)/);
  assert.doesNotMatch(html, /mood-mark-branch/);
  assert.match(
    html,
    /data-mood-range="today"[\s\S]*?data-mood-range="3"[\s\S]*?>3 days</
  );
  assert.doesNotMatch(html, /data-mood-range="7"|data-mood-range="30"/);
  assert.doesNotMatch(html, />7 days<|>30 days</);
  assert.match(html, /id="moodFeedbackEn"/);
  assert.doesNotMatch(html, /id="moodFeedbackZh"/);
  assert.doesNotMatch(html, /id="moodNoteInput"/);
  assert.doesNotMatch(html, /id="moodTags"/);
  assert.doesNotMatch(html, /id="moodCaptureHint"/);
  assert.doesNotMatch(html, /id="moodFeedbackMeta"/);
  assert.doesNotMatch(html, /id="moodChartSubtitle"/);
  assert.doesNotMatch(html, /id="moodEmpty"/);
  assert.doesNotMatch(html, /Anxiety \/ anx \/ tired/);
  assert.doesNotMatch(html, /Tap the chart/);
  assert.match(html, /id="moodZoom"[\s\S]*?data-mood-zoom="1"/);
  assert.match(html, /data-mood-zoom="2"/);
  assert.match(html, /data-mood-zoom="4"/);
  const moodRangeRow = html.indexOf('<div class="mood-range-row">');
  const moodZoomAt = html.indexOf('id="moodZoom"', moodRangeRow);
  const moodToolsAt = html.indexOf('id="moodChartTools"', moodRangeRow);
  assert.ok(moodRangeRow > 0 && moodZoomAt > moodRangeRow);
  assert.ok(moodToolsAt > moodZoomAt);
  assert.match(
    html,
    /\.mood-range-row\{[^}]*display:flex[^}]*justify-content:space-between/,
  );
  assert.doesNotMatch(html, /moodPanTrack|mood-pan-track|mood-pan-thumb/);
  assert.match(html, /id="moodDayBack"/);
  assert.match(html, /\.mood-sheet \[data-tone="forming"\]\{--mood-tone:var\(--muted\)\}/);
  assert.match(html, /moodChartGeometry/);
  assert.match(html, /left:24,right:336,top:25,bottom:211,baseline:118,step:31/);
  assert.match(html, /transform="translate\(10 '/);
  assert.match(html, /id="moodNoteTrigger"[\s\S]*?Add a note/);
  assert.match(html, /id="moodNoteComposer"[\s\S]*?id="moodPinNoteInput"/);
  assert.match(html, /id="moodPinNoteInput" type="text" maxlength="160"/);
  assert.match(html, /function clampMoodNoteInput\(event\)/);
  assert.match(html, /addEventListener\("compositionstart"/);
  assert.match(html, /addEventListener\("compositionend"/);
  assert.match(html, /placeholder="Note…"/);
  assert.doesNotMatch(html, /mood-input-petal|mood-petal-frame|mood-petal-field/);
  assert.doesNotMatch(html, /id="moodNoteComposerMeta"|id="moodPinNoteMeta"/);
  assert.doesNotMatch(html, /mood-note-composer-head|mood-note-input-row/);
  assert.match(
    html,
    /class="mood-pin-petal-bg" viewBox="0 0 120 32"[\s\S]*?mood-pin-petal-paper[\s\S]*?mood-pin-petal-fill[\s\S]*?mood-pin-petal-stroke/
  );
  assert.match(html, /id="moodPinNote"[\s\S]*?moodPinNoteText/);
  assert.match(html, /class="mood-pin-tail"/);
  assert.match(html, /class="mood-pin-hit"/);
  assert.match(html, /class="mood-chart-draft"/);
  assert.match(html, /function moodRenderNoteArea/);
  assert.match(html, /id="moodTrail"/);
  assert.match(html, /function moodTrailChip/);
  assert.match(html, /function moodRenderNoteTrail/);
  assert.match(html, /function moodSelectTrailItem/);
  assert.match(html, /data-mood-trail-id/);
  assert.match(html, /moodRenderNoteTrail\(day,"today"\)/);
  assert.match(html, /moodRenderNoteTrail\(trend,"trend"\)/);
  assert.match(html, /\.mood-trail-scroll\{[^}]*overflow-x:auto/);
  assert.match(html, /\.mood-trail-link\{[^}]*flex:0 0 24px/);
  assert.match(html, /\.mood-pin-note\.mood-trail-note\{/);
  assert.match(html, /mood-trail-day-label/);
  assert.match(html, /\.mood-trail-day\{[^}]*display:block/);
  assert.match(
    html,
    /\.mood-trail-day-label\{[^}]*display:flex[^}]*align-items:baseline/,
  );
  assert.match(html, /function moodRevealTrailSelection/);
  assert.match(html, /moodRevealTrailSelection\(host\)/);
  assert.match(html, /var trailMax=Math\.max\(156,Math\.min\(336/);
  assert.match(
    html,
    /\.mood-pin-note\.is-multiline \.mood-pin-note-text\{[^}]*overflow-wrap:anywhere/,
  );
  assert.match(html, /petalLayout\.lines>1/);
  assert.match(html, /function moodOpenNoteComposer/);
  assert.match(html, /function moodSaveNoteComposer/);
  assert.match(html, /\.mood-note-trigger\{[^}]*font-size:13px/);
  assert.match(
    html,
    /\.mood-pin-note\{[^}]*width:auto;min-width:0;min-height:0;height:32px;[^}]*padding:0;border:0;border-radius:0;background:none/
  );
  assert.match(html, /\.mood-pin-note\{[^}]*box-shadow:none;filter:none;appearance:none/);
  assert.match(
    html,
    /\.mood-pin-note:focus,\.mood-pin-note:focus-visible,[\s\S]*?outline:none/
  );
  assert.match(html, /\.mood-pin-note\[data-tone="above"\]\{[^}]*#f8e2e8[^}]*#b4667d[^}]*#8e4d61/);
  assert.match(html, /\.mood-pin-note\[data-tone="baseline"\],[\s\S]*?\[data-tone="forming"\][^}]*#ebe9e1[^}]*#7e7a6a[^}]*#605d50/);
  assert.match(html, /\.mood-pin-note\[data-tone="below"\]\{[^}]*#e5ebf1[^}]*#728497[^}]*#566a7c/);
  assert.match(html, /\.mood-pin-petal-bg \.mood-pin-petal-paper\{fill:#fffdfc\}/);
  assert.match(html, /\.mood-pin-petal-bg \.mood-pin-petal-stroke\{[^}]*stroke:var\(--petal-stroke,#b4667d\)/);
  assert.doesNotMatch(html, /\.mood-pin-note::after\{/);
  assert.match(
    html,
    /@font-face\{[^}]*font-family:"Xiaoying Cute";[^}]*ZCOOLKuaiLe-Regular\.ttf/
  );
  assert.match(
    html,
    /\.mood-pin-note-text\{[^}]*font-family:"Xiaoying Cute",[^}]*font-size:12px;font-weight:400;line-height:32px;letter-spacing:\.04em/
  );
  assert.match(html, /moodWarmPetalFont/);
  assert.match(html, /var petalLayout=petal\.layout\(note,\{/);
  assert.match(html, /maxWidth:Math\.max\(40,chartRect\.width-16\)/);
  assert.match(html, /petalSvg\.setAttribute\("viewBox","0 0 "\+width\+" "\+height\)/);
  assert.match(html, /setAttribute\("d",petalLayout\.outer\)/);
  assert.match(html, /setAttribute\("d",petalLayout\.inner\)/);
  assert.match(html, /var obstacles=\[\]/);
  assert.match(html, /function overlapArea\(leftCenter,top\)/);
  assert.match(html, /var shifts=\[0,-\.35,\.35,-\.7,\.7,-1\.05,1\.05,-1\.4,1\.4\]/);
  assert.match(html, /var verticalModes=\[/);
  assert.match(html, /var verticalGap=17/);
  assert.match(html, /var stemDistance=Math\.max\(0,distance-5\.2\)/);
  assert.match(html, /stem\.style\.width=chosen\.distance/);
  assert.match(html, /stem\.style\.left=chosen\.centerX\+"px"/);
  assert.match(html, /class="mood-pin-stem" id="moodPinStem"/);
  assert.match(html, /\.mood-note-composer\{[^}]*display:inline-flex[^}]*min-height:40px/);
  assert.match(
    html,
    /\.mood-note-composer input\{[^}]*width:136px;max-width:136px;height:36px[^}]*font-family:"Xiaoying Cute"/
  );
  assert.match(html, /moodPinNoteInput"\)\.value\|\|""\)\.trim\(\)/);
  assert.match(html, /if\(petal&&petal\.normalizeNote\)note=petal\.normalizeNote\(note\)/);
  assert.match(html, /moodHandleChartTap/);
  assert.match(html, /moodSmoothPath/);
  assert.match(html, /var path=coords\.length>1\?moodSmoothPath\(coords\):""/);
  assert.match(html, /function moodFloraIcon/);
  assert.match(html, /moodChartXForProgress/);
  assert.match(html, /moodChartProgressForX/);
  assert.match(html, /moodChartPointerDown/);
  assert.match(html, /moodTrendDayAtEvent/);
  assert.match(html, /\.mood-chart\{[^}]*touch-action:pan-y/);
  assert.match(html, /\.mood-flora\{[^}]*pointer-events:none/);
  assert.match(html, /\.mood-flora \.flora-core\{/);
  assert.match(html, /\.mood-log-list\{[^}]*max-height:70px[^}]*overflow-y:auto/);
  assert.match(
    html,
    /\.mood-sheet\{[^}]*max-height:min\([\s\S]*?624px/
  );
  assert.match(
    html,
    /\.mood-overlay\{[^}]*padding-bottom:calc\(4px \+ var\(--safe-bottom,0px\)\)/
  );
  assert.match(html, /\.mood-sheet\{[^}]*padding:16px 18px 8px/);
  assert.match(html, /id="moodDragHandle"[\s\S]*?role="separator"/);
  assert.match(html, /\.mood-drag-handle\{[^}]*touch-action:none/);
  assert.match(html, /\.mood-head\{[^}]*cursor:ns-resize;touch-action:none/);
  assert.match(html, /function moodSheetDragStart/);
  assert.match(html, /function moodSheetDragMove/);
  assert.match(html, /function moodSheetApplyHeight/);
  assert.match(
    html,
    /moodDragHandle[\s\S]*?addEventListener\("pointerdown",moodSheetDragStart\)/
  );
  assert.match(html, /mood-chart-current[\s\S]*?r="7\.6"/);
  assert.match(html, /highlighted\?"4\.6":hasNote\?"4\.3":"4"/);
  assert.match(html, /var current=isToday&&pointIndex===coords\.length-1/);
  assert.match(html, /\.mood-trend-line\{/);
  assert.match(html, /No check-ins/);
  assert.doesNotMatch(moodRulesSource, /getHours\(\)<5/);
  assert.match(moodRulesSource, /lanes:lanes/);
  assert.match(html, /\.mood-range button\{[^}]*min-height:30px/);
  assert.match(html, /\.mood-now-trigger\{[^}]*min-height:32px/);
  assert.match(moodRulesSource, /value:-3,en:"Deeply low"/);
  assert.match(moodRulesSource, /value:0,en:"Baseline"/);
  assert.match(moodRulesSource, /value:3,en:"Thriving"/);
  assert.match(moodRulesSource, /function buildDayModel/);
  assert.match(moodRulesSource, /Math\.max\(3,Math\.min\(30,Number\(rangeDays\)\|\|3\)\)/);
  assert.match(moodRulesSource, /Steady is good too/);
  assert.match(moodRulesSource, /Take it slow/);
  assert.match(moodRulesSource, /Let this one stay/);
  assert.match(moodRulesSource, /Let today settle/);
  assert.match(moodRulesSource, /above your baseline/);
  assert.match(moodRulesSource, /below your baseline/);
  const moodStart = html.indexOf('id="moodOverlay"');
  const moodEnd = html.indexOf('id="yingOverlay"', moodStart);
  const moodMarkup = html.slice(moodStart, moodEnd);
  assert.doesNotMatch(moodMarkup, /[\u4e00-\u9fff]/);
  assert.doesNotMatch(moodRulesSource, /[\u4e00-\u9fff]/);
  assert.ok(
    html.indexOf('src="journal-mood-rules.js"') <
      html.indexOf("var native = window.JournalBridge")
  );
  assert.ok(
    html.indexOf('src="journal-mood-petal.js"') <
      html.indexOf("var native = window.JournalBridge")
  );
  assert.match(moodPetalSource, /Adapted from Hermes/);
  assert.match(moodPetalSource, /style:"peony"/);
  assert.match(moodPetalSource, /height:32/);
  assert.match(moodPetalSource, /fontSize:12/);
  assert.match(moodPetalSource, /lobes:7/);
  assert.match(moodPetalSource, /boundaryPoints\(rx,ry,72,cx,cy,lobes\)/);
  assert.match(moodPetalSource, /global\.XiaoyingMoodPetal=/);
});

test("stores Mood check-ins locally without inserting charts into posts", () => {
  assert.match(activitySource, /moodCheckinStore = JournalMoodCheckinStore/);
  assert.match(
    activitySource,
    /fun loadMoodCheckins\(limit: Int\): String/
  );
  assert.match(
    activitySource,
    /fun saveMoodCheckin\(payloadJson: String\): String/
  );
  assert.match(
    activitySource,
    /fun deleteMoodCheckin\(id: String\): String/
  );
  assert.match(activitySource, /fun loadMoodCheckins\(limit: Int\): String =/);
  assert.match(activitySource, /fun saveMoodCheckin\(payloadJson: String\): String =/);
  assert.match(activitySource, /fun deleteMoodCheckin\(id: String\): String =/);
  assert.match(moodStoreSource, /class JournalMoodCheckinStore/);
  assert.match(moodStoreSource, /value in -5\.\.5/);
  assert.match(moodStoreSource, /fun mergeFrom\(source: File\): Int/);
  assert.match(
    backupAssetsSource,
    /"journal-mood-checkins\.json"/
  );
  assert.match(
    activitySource,
    /moodCheckinStore\.mergeFrom\(\s*File\(extracted, "files\/journal-mood-checkins\.json"\)/
  );
  assert.match(html, /native\.loadMoodCheckins\(/);
  assert.match(html, /native\.saveMoodCheckin\(/);
  assert.match(html, /native\.deleteMoodCheckin\(/);
  const saveStart = html.indexOf("function moodSaveCheckin(value,point)");
  const saveEnd = html.indexOf("function moodDeleteArmedClear", saveStart);
  const saveSource = html.slice(saveStart, saveEnd);
  assert.ok(saveStart >= 0 && saveEnd > saveStart);
  assert.doesNotMatch(saveSource, /\bentries\s*=/);
  assert.doesNotMatch(saveSource, /renderTimeline\(/);
  assert.doesNotMatch(saveSource, /openEditorV2\(/);
});

test("adds Mood to Android launcher shortcuts and preserves it on back", () => {
  assert.match(quickCaptureSource, /QUICK_MOOD/);
  assert.match(quickCaptureSource, /MOOD_ACTION -> "mood"/);
  assert.match(shortcutsSource, /android:shortcutId="journal-mood"/);
  assert.match(shortcutsSource, /QUICK_MOOD/);
  assert.match(shortcutsSource, /ic_shortcut_mood/);
  assert.match(stringsSource, /shortcut_mood_short">Mood/);
  assert.match(stringsSource, /shortcut_mood_long">Record a mood/);
  assert.match(html, /payload\.command==="mood"[\s\S]*?openMoodPanel\(\{source:"shortcut"\}\)/);
  assert.match(
    html,
    /!\$\("moodOverlay"\)\.hidden\)\{\s*closeMoodPanel\(\);/
  );
});

test("shows proposed memories separately until confirmed", () => {
  assert.match(
    activitySource,
    /"memoryProposals", memoryProposals/,
  );
  assert.match(html, /var memoryProposals=Array\.isArray\(runtime\.memoryProposals\)/);
  assert.match(html, /native\.confirmYingMemory\(/);
  assert.match(html, /native\.forgetYingMemory\(/);
});

test("keeps memory care and recent recall audit collapsed by default", () => {
  assert.match(activitySource, /"memoryCuration", memoryCuration/);
  assert.match(
    activitySource,
    /"memoryConsolidation", memoryConsolidation/,
  );
  assert.match(activitySource, /"memoryRecallAudit", memoryRecallAudit/);
  assert.match(html, /memory care · /);
  assert.match(html, /recent recall · /);
  assert.match(html, /native\.mergeYingMemories\(/);
  assert.match(html, /native\.previewYingMemoryConsolidation\(/);
  assert.match(html, /native\.applyYingMemoryConsolidation\(/);
  assert.match(html, /native\.undoYingMemoryConsolidation\(/);
  assert.match(html, /Memory cleanup applied · Undo available/);
  assert.match(html, /Undo last batch/);
  assert.match(html, /entry\.imaKnowledgeBases/);
  assert.match(html, /unused 180d\+/);
  assert.match(
    html,
    /className="ying-memory-more ying-profile-advanced"/
  );
  assert.match(html, /advancedSummary\.textContent="Advanced"/);
  assert.match(html, /advancedDetails\.appendChild\(runSection\)/);
  assert.match(html, /advancedDetails\.appendChild\(careDetails\)/);
  assert.match(html, /advancedDetails\.appendChild\(recallDetails\)/);
});

test("folds low-frequency Profile connections and diagnostics behind disclosure rows", () => {
  assert.match(
    html,
    /className="ying-memory-more ying-profile-connections"/
  );
  assert.match(
    html,
    /extensionSummary\.textContent="Connections & extensions"/
  );
  assert.match(html, /extensionGroup\.appendChild\(extensionSection\)/);
  assert.match(html, /card\.appendChild\(extensionGroup\)/);
  assert.match(html, /card\.appendChild\(advancedDetails\)/);
  assert.match(html, /diagnoseButton\.textContent="Run diagnostics"/);
  assert.match(
    html,
    /closeYingPersonal\(\);\s*openYingSearch\(\);\s*\$\("yingWorkspaceDiagnose"\)\.hidden=false;\s*setTimeout\(runYingWorkspaceDiagnosis,0\)/
  );
  assert.match(
    html,
    /id="yingWorkspaceDiagnose" hidden>Diagnose<\/button>/
  );
});

test("shows citation match evidence without adding another panel", () => {
  assert.match(html, /citation\.via\|\|citation\.reason/);
  assert.match(html, /ying-source-evidence/);
});

test("exposes editable working rules without auto-learning them", () => {
  assert.match(html, /runtime\.experience/);
  assert.match(html, /runtime\.experienceRules/);
  assert.doesNotMatch(
    html,
    /USER PROFILE|YING IDENTITY|WORKING RULES|RUN STATUS|EXTENSIONS/,
  );
  assert.match(html, /"user profile"/);
  assert.match(html, /"ying identity"/);
  assert.match(html, /"working rules"/);
  assert.match(html, /native\.saveYingExperienceRule\(/);
  assert.match(html, /native\.removeYingExperienceRule\(/);
  assert.match(html, /general, editor, travel/);
  assert.match(
    activitySource,
    /"experience"\s*->\s*yingPersonalContextStore\.updateExperience/
  );
  assert.match(
    activitySource,
    /fun saveYingExperienceRule\([\s\S]*?taskTypesJson: String/
  );
});

test("installs and manages Skills and MCP on the phone", () => {
  assert.match(html, /"extensions"/);
  assert.match(html, /id="yingSkillMarketplaceOverlay"/);
  assert.match(html, /function openYingSkillMarketplace\(/);
  assert.match(html, /id="yingSkillMarketplaceAction"/);
  assert.doesNotMatch(html, /id="yingSkillGithubReference"/);
  assert.match(html, /function isGithubSkillReference\(/);
  assert.match(html, /"Suggested skills"/);
  assert.match(html, /"Matching skills"/);
  assert.match(html, /"GitHub results"/);
  assert.match(
    html,
    /\.ying-skill-marketplace-content\{[\s\S]*?overflow-y:auto/
  );
  assert.match(
    html,
    /\.ying-skill-marketplace-content\{[\s\S]*?touch-action:pan-y/
  );
  assert.match(html, /runtime\.skillCatalog/);
  assert.match(html, /native\.installYingCatalogSkill\(/);
  assert.match(html, /native\.searchYingSkillMarketplace\(/);
  assert.match(html, /function reviewYingSkillRepository\(/);
  assert.match(
    html,
    /item\.source==="github"[\s\S]*?reviewYingSkillRepository\(item\.repo\)/,
  );
  assert.match(html, /native\.inspectYingSkillRepository\(/);
  assert.match(html, /native\.installYingSkillFromGithubPath\(/);
  assert.match(html, /onYingSkillRepoInspection:function\(raw\)/);
  assert.match(html, /Repository skills/);
  assert.match(html, /String\(item\.commit\)\.slice\(0,12\)/);
  assert.match(html, /Credential purpose/);
  assert.match(html, /mcpCredentialPurpose/);
  assert.match(html, /credentials\.join\("; "\)/);
  assert.match(html, /headerNames\.join\(", "\)/);
  assert.match(html, /server\.credentialPurpose/);
  assert.match(html, /instructionsPreview/);
  assert.match(html, /onYingSkillMarketplace:function\(raw\)/);
  assert.doesNotMatch(html, /Skill bundle JSON/);
  assert.doesNotMatch(html, /installYingSkill\(skillInput\.value/);
  assert.match(html, /use\.textContent="Use"/);
  assert.match(html, /native\.setYingSkillEnabled\(/);
  assert.match(html, /native\.removeYingSkill\(/);
  assert.match(html, /native\.installYingMcpServer\(/);
  assert.match(html, /native\.beginYingMcpOAuth\(/);
  assert.match(html, /native\.authorizeYingMcpServer\(/);
  assert.match(html, /OAuth authorization required/);
  assert.match(html, /native\.readYingMcpResource\(/);
  assert.match(html, /native\.loadYingMcpPrompt\(/);
  assert.match(html, /onYingMcpSelection:function\(raw\)/);
  assert.match(html, /parameterCount/);
  assert.match(html, /native\.refreshYingMcpServer\(/);
  assert.match(html, /native\.setYingMcpEnabled\(/);
  assert.match(html, /native\.removeYingMcpServer\(/);
  assert.match(html, /onYingExtensions:function\(raw\)/);
  assert.match(
    activitySource,
    /fun installYingCatalogSkill\(id: String\)/
  );
  assert.match(
    activitySource,
    /fun searchYingSkillMarketplace\(query: String\)/
  );
  assert.match(
    activitySource,
    /fun installYingSkillFromGithub\(repo: String\)/
  );
  assert.match(
    activitySource,
    /fun inspectYingSkillRepository\(repo: String\)/
  );
  assert.match(
    activitySource,
    /fun installYingSkillFromGithubPath\([\s\S]*?path: String/
  );
  assert.match(
    activitySource,
    /fun installYingMcpServer\([\s\S]*?headersJson: String[\s\S]*?credentialPurpose: String/
  );
  assert.match(
    activitySource,
    /fun beginYingMcpOAuth\([\s\S]*?clientId: String/
  );
  assert.match(
    activitySource,
    /fun authorizeYingMcpServer\(id: String\)/
  );
  assert.match(
    activitySource,
    /fun readYingMcpResource\(serverId: String, uri: String\)/
  );
  assert.match(
    activitySource,
    /fun loadYingMcpPrompt\([\s\S]*?argumentsJson: String/
  );
  assert.match(
    activitySource,
    /yingMcpClient\.refreshCatalog\(server\)/
  );
  assert.match(activitySource, /yingMcpStore\.restoreState\(before\)/);
  assert.match(extensionManifestSource, /fun namespace\(/);
  assert.match(extensionManifestSource, /sha256:/);
});

test("installs the native IMA skill with encrypted phone credentials", () => {
  assert.match(yingImaSource, /class YingImaCredentialStore/);
  assert.match(yingImaSource, /openapi\/note\/v1\/search_note/);
  assert.match(yingImaSource, /openapi\/note\/v1\/import_doc/);
  assert.match(yingImaSource, /openapi\/note\/v1\/append_doc/);
  assert.match(yingImaSource, /openapi\/wiki\/v1\/search_knowledge/);
  assert.match(yingImaSource, /openapi\/wiki\/v1\/import_urls/);
  assert.match(yingImaSource, /openapi\/wiki\/v1\/add_knowledge/);
  assert.match(html, /imaLabel\.textContent="ima"/);
  assert.match(html, /native\.saveImaCredentials/);
  assert.match(html, /native\.testImaConnection/);
  assert.match(activitySource, /fun saveImaCredentials\(/);
  assert.match(activitySource, /fun testImaConnection\(/);
  assert.match(activitySource, /ima = yingImaClient/);
});

test("preserves Ying conversation and composer draft across reopen", () => {
  const start = html.indexOf("function openYing(context)");
  const end = html.indexOf("function openYingForTimelinePost", start);
  const openSource = html.slice(start, end);

  assert.ok(start >= 0 && end > start);
  assert.match(
    openSource,
    /yingSessionScopeKey!==nextSessionScope[\s\S]*?yingOutput"\)\.innerHTML=""/,
  );
  assert.match(openSource, /restoreLastYingSession/);
  assert.match(openSource, /restoreYingPromptDraft/);
  assert.match(html, /saveYingPromptDraft\(\$\("yingPrompt"\)\.value\)/);
  assert.match(
    html,
    /!sessionId&&yingSessionScopeKey==="global"&&native\.listYingSessions[\s\S]*sessionId=String\(sessions\[0\]\.id/
  );
});

test("shows Ying provider, step, tool and checkpoint status", () => {
  assert.match(html, /yingLiveRound/);
  assert.match(html, /yingLiveToolCount/);
  assert.match(html, /parts\.push\("Step "\+yingLiveRound\)/);
  assert.doesNotMatch(html, /yingLiveRound\+"\/8"/);
  assert.match(html, /"run status"/);
  assert.match(html, /task\.resumed/);
  assert.match(html, /task\.checkpointRound/);
});

test("shows dependency-blocked runs and lets the owner cancel them", () => {
  assert.match(html, /function yingTaskIsPending\(task\)/);
  assert.match(html, /yingRules\.isPendingTask\(task\)/);
  assert.match(
    yingRulesSource,
    /var pendingStatuses=Object\.freeze\(\[[\s\S]*?"queued"[\s\S]*?"running"[\s\S]*?"blocked"/,
  );
  assert.match(html, /yingRules\.tasksForDisplay\(tasks\)/);
  assert.match(html, /dependencies\.length/);
  assert.match(html, /"dependencies "\+dependencies\.join/);
  assert.match(html, /if\(yingTaskIsPending\(task\)\)\{/);
});

test("shows the selected internal expert on run status", () => {
  assert.match(html, /String\(task\.expert\|\|""\)/);
  assert.match(html, /parts\.push\(String\(task\.expert\)\)/);
});

test("shows grouped changes and before-after text before editor apply", () => {
  assert.match(html, /preview\.operationGroups/);
  assert.match(html, /preview\.operationLabels/);
  assert.match(html, /function renderYingChangeGroups/);
  assert.match(html, /ying-change-group/);
  assert.match(html, /ying-change-labels/);
  assert.match(html, /BEFORE/);
  assert.match(html, /AFTER/);
  assert.match(html, /payload\.kind==="final"/);
  assert.match(html, /Apply edit/);
  assert.match(html, /Undo/);
});

test("labels the plan source and verifies structure after apply", () => {
  assert.match(html, /function editorV2AiSourceLabel\(/);
  assert.match(html, /Source · /);
  assert.match(html, /Local page rules/);
  assert.match(html, /Local editor rules/);
  assert.match(html, /function verifyEditorV2AppliedIntegrity\(/);
  assert.match(html, /missingAttachments/);
  assert.match(html, /lostTemplate/);
  assert.match(html, /lostMedia/);
  assert.match(html, /duplicatedTemplateRoots/);
  assert.match(html, /duplicatedAttachments/);
  assert.match(html, /duplicatedNodeIds/);
  assert.match(html, /Template structure would be wrapped twice\./);
  assert.match(html, /Media would be duplicated:/);
  assert.match(html, /Block IDs would be duplicated:/);
  assert.match(
    html,
    /var nextTemplateId=noteCanvasState\.templateId;[\s\S]*?var nextThemeCss=editorV2State\.themeCss;/,
  );
  assert.match(
    html,
    /if\(!integrity\.ok\)\{[\s\S]*?Preview blocked[\s\S]*?return;[\s\S]*?\}\s*[\s\S]*?noteCanvasState\.templateId=nextTemplateId;/,
  );
  assert.match(
    html,
    /if\(!integrity\.ok\)\{[\s\S]*?undoLastAiCommand\(\)[\s\S]*?rolled back/,
  );
  assert.match(html, /media and structure preserved/);
});

test("removes editor-level delete while keeping timeline delete", () => {
  assert.doesNotMatch(html, /id="editorDeleteOverlay"/);
  assert.doesNotMatch(html, /function requestEditorV2Delete/);
  assert.doesNotMatch(html, /function confirmEditorV2Delete/);
  assert.match(html, /data-text-action="delete"/);
});

test("prefills custom CSS and applies element polish immediately", () => {
  assert.match(html, /EDITOR_V2_CUSTOM_CSS_STARTER/);
  assert.match(
    html,
    /editorV2State\.themeCss\|\|EDITOR_V2_CUSTOM_CSS_STARTER/,
  );
  assert.match(
    html,
    /editorV2State\.polishRules\[polishId\]=result\.value;[\s\S]*?applyEditorV2Theme\(\)/,
  );
});

test("opens timeline Ying from a read-only post snapshot", () => {
  const start = html.indexOf("function openYingForTimelinePost");
  const end = html.indexOf("function closeYing", start);
  const source = html.slice(start, end);

  assert.ok(start >= 0 && end > start);
  assert.match(source, /buildAiSnapshot/);
  assert.match(
    source,
    /noteCanvasIsPageSource\(html\)\s*\?\s*editorV2PageAiSnapshot\(snapshotOptions,html\)/,
  );
  assert.match(source, /page:"timeline-post"/);
  assert.match(
    source,
    /editorSourceHtml:String\([\s\S]*?snapshot&&\(snapshot\.planHtml\|\|snapshot\.pageHtml\)\|\|snapshotSource/,
  );
  assert.match(source, /var snapshotSource=html/);
  assert.match(source, /ensureBlockIdsInHtml\(\s*html\s*\)/);
  assert.match(source, /buildAiSnapshot\(\s*snapshotSource,\s*snapshotOptions\s*\)/);
  assert.doesNotMatch(source, /openEditorV2\(entry\)/);
  assert.match(html, /function applyYingPlanToTimelinePost/);
  assert.match(html, /applyToPost\.textContent="Apply edit"/);
  assert.match(html, /function expandTimelineTextPatches\(plan\)/);
  assert.match(
    html,
    /editorV2AiResultDirty=false;\s*stagedPlan=expandTimelineTextPatches\(stagedPlan\)/,
  );
  assert.match(
    html,
    /yingContextRequest\.editorSnapshot&&[\s\S]*?yingContextRequest\.editorSnapshot\.pageHtml/,
  );
  assert.match(
    html,
    /var timelinePageSource=window\.XiaoyingEditorV2\.expandSnippetHtml\([\s\S]*?if\(noteCanvasIsPageSource\(timelinePageSource\)\)\{[\s\S]*?pageEditor:true,[\s\S]*?applyEditorV2AiPlan\(\)/,
  );
  assert.match(
    html,
    /var beforeHtml=editorV2State\.api\.getHtml\(\);[\s\S]*?var snapshot=editorV2AiSnapshot\(\);[\s\S]*?activePlan=yingRemapTimelinePlanToSnapshot\([\s\S]*?editorV2State\.api\.previewCommand\(/,
  );
  assert.match(
    html,
    /function editorV2PageAiSnapshot\(overrides,sourceOverride\)/,
  );
  assert.match(
    html,
    /var externalSource=typeof sourceOverride==="string"&&[\s\S]*?sourceOverride\.trim\(\)/,
  );
});

test("keeps Ying visible in MA and routes timeline edits into the real editor", () => {
  assert.match(
    html,
    /id="noteCanvasTemplatesButton"[\s\S]*?id="noteCanvasYing"[^>]*>Ying</,
  );
  assert.match(
    html,
    /id="noteCanvasYing"[^>]*>Ying<[\s\S]*?id="noteCanvasMedia"[^>]*>ME</,
  );
  assert.match(
    html,
    /\$\("noteCanvasYing"\)\.onclick=\$\("editorV2Ying"\)\.onclick/,
  );
  assert.match(
    html,
    /\$\("noteCanvasMedia"\)\.onclick=\$\("editorV2Media"\)\.onclick/,
  );
  assert.match(
    html,
    /\$\("noteCanvasMedia"\)\.addEventListener\("pointerdown",function\(\)\{[\s\S]*?capturePostStudioPanelCaret\(\)/,
  );
  assert.match(html, /function yingTimelineActionOpensEditor\(action\)/);
  assert.match(
    html,
    /yingContextRequest\.page==="timeline-post"[\s\S]*?openTimelineEntryForYingAction\([\s\S]*?layoutOptions/,
  );
  assert.match(
    html,
    /async function openTimelineEntryForYingAction\([\s\S]*?layoutOptions[\s\S]*?openEditorV2\(entry,\{[\s\S]*?pageEditor:true,[\s\S]*?openMa:true,[\s\S]*?loadDraft:false[\s\S]*?openYingForEditor\([\s\S]*?layoutOptions[\s\S]*?runYingEditorQuickAction\(action,styleId,layoutOptions\)/,
  );
  assert.match(
    html,
    /if\(timelinePreview&&timelinePreview\.ok\)\{\s*var applyToPost=document\.createElement\("button"\)/,
  );
  assert.match(html, /function normalizeOneClickLayoutPlan\(plan\)/);
  assert.match(
    html,
    /var modelTemplateOperation=operations\.find\([\s\S]*?op==="apply_page_template"[\s\S]*?available\.indexOf/,
  );
  assert.match(
    html,
    /target=modelTemplateOperation[\s\S]*?String\(modelTemplateOperation\.templateId\|\|""\)/,
  );
  assert.match(html, /var recommendations=Array\.isArray\(snapshot\.designRecommendations\)/);
  assert.doesNotMatch(
    html,
    /var oneClickTemplates=\["fused-journal","sakura-fusion-v2"\]\.filter/,
  );
  assert.match(
    html,
    /从 availablePageTemplates 全部模板中自主选择最合适的一个/,
  );
  assert.match(html, /一键 Ying 排版不固定任何模板/);
  assert.match(html, /selectedLayoutOptions=layoutOptions[\s\S]*?\{autoApply:true\}/);
  assert.match(html, /if\(autoApplyLayout\)autoApplyButton=apply/);
  assert.match(html, /autoApplyButton\.isConnected[\s\S]*?autoApplyButton\.click\(\)/);
  assert.match(html, /autoApplyLayout&&[\s\S]*?editorV2PageAiApplied[\s\S]*?closeYing\(\)/);
  assert.match(html, /text blocks updated\. Tap Send to keep\./);
  assert.match(html, /function yingPromptRequestsAutoRelayout\(value\)/);
  assert.match(html, /function yingPromptRejectsCurrentLayout\(value\)/);
  assert.match(
    html,
    /var requestedRelayout=!requestedInsight&&[\s\S]*?yingPromptRequestsAutoRelayout\(prompt\)/,
  );
  assert.match(html, /relayoutOptions\.autoApply=true/);
  assert.match(html, /layoutOptions\.autoApply=true/);
  assert.match(
    html,
    /action==="polish-style"[\s\S]*?autoApplyPolish=true/,
  );
  assert.match(html, /yingContextRequest\.autoApplyPolish===true/);
  assert.match(html, /runRequest\.autoRelayout=true/);
  assert.match(
    html,
    /yingPromptRejectsCurrentLayout\(prompt\)&&[\s\S]*?"rejected"/,
  );
  assert.match(
    html,
    /XiaoyingDesignIntelligence\.remember\([\s\S]*?nextTemplateId,[\s\S]*?"selected"/,
  );
  assert.match(html, /var bodyPolishOperations=operations\.filter/);
  assert.match(html, /normalizeFullPolishPlan\([\s\S]*?bodyPolishBlocks/);
  assert.match(html, /filtered=filtered\.concat\(normalizedBodyPolish\)/);
  assert.match(html, /正文有两条合法路径/);
  assert.match(html, /全文润色：必须为每个可润色 paragraph、heading、blockquote 返回从首字到末字的完整 replace_text/);
  assert.match(html, /function yingPromptRequestsEditorialBeautify\(value\)/);
  assert.match(html, /runRequest\.oneClickLayout=true/);
  assert.match(html, /relayoutOptions\.polish=false/);
  assert.match(html, /if\(autoApplyLayout\)autoApplyButton=applyToPost/);
  assert.match(html, /段没有实际改写（或只改了标点\/空格\/首字大小写）/);
  assert.match(html, /这次要求全文润色，但 Ying 没有返回正文改写/);
  assert.match(html, /自动重新生成完整计划/);
  assert.match(html, /yingPolishRetryPending=true/);
  assert.match(html, /setTimeout\(sendYingPrompt,260\)/);
  assert.match(html, /function yingRemapTimelinePlanToSnapshot\(/);
  assert.match(html, /activePlan=yingRemapTimelinePlanToSnapshot\(/);
  assert.match(html, /内容驱动编排（重要）：先读 editorSnapshot\.editorialBrief/);
  assert.match(html, /editorSnapshot\.editorialBrief/);
  assert.match(html, /requiredModules 中的模块必须优先实现/);
  assert.match(html, /必须产出 2–4 个不同的 insert_component 内容模块/);
  assert.match(html, /availableOrnaments/);
  assert.match(html, /insert_component \{component:\\"ornament\\",variant:\\"<id>\\"\}/);
  assert.match(html, /没有从正文提取至少 2 个内容元素/);
  assert.match(html, /"div\[data-component-role\]"/);
  assert.match(html, /function normalizeFullPolishPlan\(plan,blockOverride(?:,options)?\)/);
  assert.match(
    html,
    /action==="polish-post"[\s\S]*?yingContextRequest\.fullPolish=true/,
  );
  assert.match(
    html,
    /yingContextRequest\.fullPolish=target==="document"/,
  );
  assert.match(
    html,
    /全文润色计划不完整：缺少第[\s\S]*?原文未被修改/,
  );
  assert.match(html, /重新生成全文润色/);
  assert.match(html, /function yingNormalizeLayoutOptions\(value\)/);
  assert.match(html, /function yingLayoutRequestInstruction\(value\)/);
  assert.match(
    html,
    /action==="layout-options"[\s\S]*?action==="layout-option-template"[\s\S]*?action==="layout-option-toggle"[\s\S]*?action==="layout-start"/,
  );
  assert.match(
    html,
    /if\(action==="layout-start"\)[\s\S]*?yingNormalizeLayoutOptions[\s\S]*?openTimelineEntryForYingAction\([\s\S]*?layoutOptions/,
  );
  assert.match(html, /function yingLayoutGuardBlocks\(snapshot\)/);
  assert.match(html, /function yingVerifyOneClickLayoutText\(/);
  assert.match(html, /排版预览会丢失原文第/);
  assert.match(html, /排版结果会丢失原文第/);
  assert.match(html, /"p,h1,h2,h3,h4,blockquote,li,\.rb-stop"/);
  assert.match(html, /if\(child\.matches\("\.rb-stop"\)\)/);
  assert.match(html, /if\(node\.matches\("\.rb-stop"\)\)return "roadbook-stop"/);
  assert.match(
    html,
    /pendingSnapshot&&[\s\S]*?\(pendingSnapshot\.planHtml\|\|pendingSnapshot\.pageHtml\)/,
  );
  assert.doesNotMatch(html, /var switchesPageTemplate=planOperations\.some/);
});

test("offers skip controls for pending Ying changes", () => {
  assert.match(html, /function renderYingSkipActions\(/);
  assert.match(html, /native\.skipYingMutation\(/);
  assert.match(html, /native\.skipYingRun\(/);
  assert.match(
    html,
    /if\(item\.mutation&&!yingMutationPendingDecision\(item\)\)return;/,
  );
  assert.match(activitySource, /fun skipYingMutation\(/);
  assert.match(activitySource, /fun skipYingRun\(/);
});

test("opens Ying from one post with isolated post context", () => {
  assert.match(
    html,
    /data-text-action="ying"[\s\S]*?<span>Ying<\/span>/,
  );
  assert.match(
    html,
    /if\(action==="ying"\)\{[\s\S]*?openYingForTimelinePost\(yingEntryId\)/,
  );
  assert.match(
    html,
    /sessionScope:"post:"\+String\(entry\.id\|\|""\)/,
  );
  assert.match(html, /id="yingContextScope"/);
  assert.doesNotMatch(html, /This post only/);
  assert.match(html, /next\.page==="telegram"\?"Telegram chat":""/);
  assert.match(html, /yingContextScope"\)\.hidden=next\.page!=="telegram"/);
  assert.match(html, /function yingSessionStorageKey\(/);
  assert.match(html, /function yingPromptDraftKey\(/);
  assert.match(html, /yingSessionScopeKey/);
  assert.match(
    html,
    /yingSessionScopeKey==="global"[\s\S]*?xiaoying-ying-session-id/,
  );
  assert.match(
    html,
    /function openYingForEditor\(options\)\{[\s\S]*?sessionScope:"post:"\+/,
  );
  assert.match(
    html,
    /function openYingForEditor\(options\)\{[\s\S]*?postScope:"current-post"/,
  );
  assert.match(
    html,
    /editorV2Ying"\)\.onclick=function\(\)\{[\s\S]*?closeEditorV2Surfaces\("note-canvas"\)[\s\S]*?openYingForEditor\(\)/,
  );
});

test("feeds canvas text blocks into editor Ying through the full planner", () => {
  assert.match(html, /function editorV2PageAiSnapshot\(/);
  assert.match(
    html,
    /noteCanvasState[\s\S]*?editorV2PageAiSnapshot\(/,
  );
  assert.match(html, /data-block-id/);
  assert.match(html, /function editorV2PageAiPreview\(/);
  assert.match(
    html,
    /editorV2PageAiPreview\([\s\S]*?XiaoyingEditorV2\.planCommand/,
  );
  assert.match(
    html,
    /editorV2PageAiPreviewData&&noteCanvasState[\s\S]*?noteCanvasCommitMutation\(before\)/,
  );
  assert.match(
    html,
    /planned\.nextPageTemplateId[\s\S]*?adaptPageTemplate/,
  );
  assert.match(
    html,
    /pageOriginalHtml[\s\S]*?noteCanvasIsPageSource/,
  );
  assert.match(
    html,
    /editorV2PageAiApplied&&noteCanvasState[\s\S]*?noteCanvasUndoStep\(\)/,
  );
});

test("keeps floating post actions above the composer", () => {
  assert.match(
    html,
    /window\.innerHeight-menuRect\.height-safeBottom/,
  );
  assert.match(html, /composer\.getBoundingClientRect\(\)\.top/);
  assert.match(html, /topChrome\.getBoundingClientRect\(\)\.bottom\+8/);
  assert.match(html, /menu\.style\.maxHeight=/);
});

test("keeps Today data internal without a toolbar entry", () => {
  assert.doesNotMatch(html, /id="todayButton"/);
  assert.match(html, /id="todayOverlay"/);
  assert.match(html, /TODAY'S NOTES/);
  assert.match(html, /ON THIS DAY/);
  assert.match(html, /function renderToday\(/);
  assert.match(html, /value\.slice\(4,10\)===date\.slice\(4,10\)/);
  assert.match(html, /function reflectOnToday\(\)/);
  assert.match(html, /openContextualReflection\(\{/);
  assert.doesNotMatch(html, /No notes from this date in past years/);
});

test("removes Tasks from the toolbar and keeps two post action rows", () => {
  assert.doesNotMatch(html, /id="tasksButton"/);
  assert.match(html, /function openTasks\(\)/);
  assert.match(
    html,
    /#textActionGrid\{\s*grid-template-columns:repeat\(6,/,
  );
  assert.match(
    html,
    /#textActionGridSecond\{\s*grid-template-columns:repeat\(6,/,
  );
  assert.ok(
    html.indexOf('data-text-action="select"') <
      html.indexOf('data-text-action="copy"')
  );
});

test("combines text, attachment, tag, place, favorite and media search filters", () => {
  assert.match(html, /id="searchTagFilter"/);
  assert.match(html, /id="searchPlaceFilter"/);
  assert.match(html, /id="searchClearFilters"/);
  assert.match(html, /id="searchFilterChips"/);
  assert.match(html, /var searchFilterState=/);
  assert.match(html, /function entryMatchesSearchFilters\(item\)/);
  assert.match(html, /function hasSearchFilters\(\)/);
  assert.match(html, /function updateSearchFilterChips\(\)/);
  assert.match(html, /data-search-chip/);
  assert.match(html, /searchFilterState\.media==="image"/);
  assert.match(html, /mime\.indexOf\("audio\/"\)===0/);
  assert.match(html, /searchFilterState\.favorite/);
  assert.match(html, /grid-area:chips/);
  assert.match(html, /searchFilterState\.tag\.trim\(\)/);
});

test("supports safe internal journal links and search hit positioning", () => {
  assert.match(html, /xiaoying:\/\/journal\//);
  assert.match(html, /data-journal-link/);
  assert.match(html, /function openJournalInternalLink\(/);
  assert.match(html, /entry\.is_private!==true/);
  assert.match(html, /entry\.is_archived!==true/);
  assert.match(html, /Linked note is unavailable/);
  assert.match(html, /id="journalLinkPickerOverlay"/);
  assert.match(html, /function openJournalLinkPicker\(/);
  assert.match(html, /function renderJournalLinkPicker\(/);
  assert.match(html, /data-journal-link-target/);
  assert.match(html, /function insertJournalLinkInEditor\(/);
  assert.match(html, /function highlightFirstTextMatch\(/);
  assert.match(html, /journal-search-hit/);
  assert.match(html, /xiaoying-journal-recent-searches/);
  assert.match(html, /data-recent-search/);
  assert.match(html, /function journalBacklinksFor\(/);
  assert.match(html, /data-open-backlink/);
  assert.match(html, /journal-search-context-hit/);
  assert.match(html, /attachmentId:String\(file\.id\|\|""\)/);
  assert.match(html, /function timelineScrollRestoreTarget\(/);
  assert.match(
    html,
    /focusJournalSearchEntry\(item,query,result\.segment\)/,
  );
});

test("keeps template launch out of the Write surface", () => {
  assert.doesNotMatch(html, /id="templateButton"/);
  assert.doesNotMatch(html, /payload\.command==="template"/);
  assert.doesNotMatch(html, /editorV2Starters/);
  assert.doesNotMatch(html, /Start from template/);
  assert.match(html, /function renderEditorV2ContextTools\(\)/);
  assert.match(html, /function renderEditorV2ContextPanel\(\)/);
  assert.match(html, /data-editor-context-action="menu:heading"/);
  assert.match(html, /data-editor-context-action="menu:list"/);
  assert.match(html, /data-editor-context-action="menu:align"/);
  assert.match(html, /data-editor-context-action="menu:more"/);
  assert.match(html, /function runEditorV2ContextAction\(action\)/);
  assert.match(html, /window\.XiaoyingEditorV2\.COMMON_SYMBOLS/);
  assert.match(html, /xy-editor-v2-slash-menu/);
  assert.match(html, /function renderEditorV2InsertTray\(tray\)/);
});

test("keeps HTML reachable and restores the contextual HTML toolbar on focus", () => {
  assert.match(
    html,
    /id="editorV2Html"[^>]*data-editor-mode="html"[^>]*>HTML</,
  );
  assert.match(
    html,
    /\$\("editorV2Html"\)\.onclick=function\(\)\{[\s\S]*?openEditorV2HtmlLibrary\(\)/,
  );
  assert.match(
    html,
    /onSelectionChange:function\(selection\)\{[\s\S]*?editorV2EditorFocused=true;[\s\S]*?renderEditorV2ContextTools\(\)/,
  );
  assert.match(html, /var show=!noteCanvasState&&\s*!unifiedPolishState\.open/);
  assert.match(
    html,
    /function renderEditorV2ContextTools\(\)\{[\s\S]*?editorV2State\.open&&[\s\S]*?!editorV2State\.preview/,
  );
});

test("renders one shared five-tab Polish shell", () => {
  assert.match(html, /id="unifiedPolishPanel"/);
  assert.match(html, /data-polish-tab="text"/);
  assert.match(html, /data-polish-tab="insert"/);
  assert.match(html, /data-polish-tab="media"/);
  assert.match(html, /data-polish-tab="components"/);
  assert.match(html, /data-polish-tab="style"/);
  assert.match(html, /id="unifiedPolishTarget"/);
  assert.match(html, /id="unifiedPolishBody"/);
  assert.match(html, /function renderUnifiedPolishPanel\(/);
  assert.doesNotMatch(html, /id="noteCanvasPolishSheet"/);
});

test("keeps Polish target and tabs fixed while only body scrolls", () => {
  assert.match(
    html,
    /\.unified-polish\{[\s\S]*?grid-template-rows:auto auto auto minmax\(0,1fr\)/,
  );
  assert.match(
    html,
    /\.unified-polish-body\{[\s\S]*?overflow-y:auto/,
  );
  assert.match(
    html,
    /id="unifiedPolishTarget"[^>]*aria-live="polite"/,
  );
});

test("renders target, tabs and sections from shared state", () => {
  assert.match(html, /function renderUnifiedPolishSections\(/);
  assert.match(html, /data-polish-action="'/);
  assert.match(html, /unifiedPolishState\.tab/);
  assert.match(html, /unifiedPolishState\.context/);
  assert.match(html, /runUnifiedPolishAction\(/);
});

test("routes normal Write MA through the dedicated template chooser", () => {
  assert.match(html, /function editorV2UnifiedPolishAdapter\(/);
  assert.match(html, /kind:"prosemirror"/);
  assert.match(html, /applyCss:function\(css,scope\)/);
  assert.match(html, /insertAction:function\(action\)/);
  assert.match(html, /wrapSelection:function\(action\)/);
  assert.match(
    html,
    /\$\("editorV2Polish"\)\.onclick=function\(\)\{[\s\S]*?openMaTemplateChooser\(\)/,
  );
});

test("keeps unified Polish open when tapping the Write post", () => {
  assert.match(
    html,
    /unifiedPolishState\.open&&[\s\S]*?adapter\.kind==="prosemirror"[\s\S]*?editorV2EditorFocused=true;[\s\S]*?renderUnifiedPolishPanel\(\)/,
  );
});

test("keeps audio, file and requested video layouts reachable", () => {
  assert.match(html, /data-polish-media-pick="'\+\s*active/);
  assert.match(html, /active==="audio"\?"Audio":"File"/);
  assert.match(
    html,
    /mode==="video"&&unifiedLayout&&videoMedia\.length/,
  );
  assert.match(
    html,
    /items:mode==="video"\?videoMedia:imageMedia/,
  );
  assert.match(html, /if\(!current\|\|current\.kind!==kind\)return false/);
  assert.match(html, /group\.querySelector\(\s*kind==="video"\?"video":"img"/);
});

test("writes page Polish without leaking the target highlight", () => {
  assert.match(html, /function noteCanvasSerializePreviewArticle\(/);
  assert.match(
    html,
    /classList\.remove\("xy-note-polish-target"\)/,
  );
  assert.match(
    html,
    /var html=article\.innerHTML;[\s\S]*?classList\.add\("xy-note-polish-target"\)/,
  );
  assert.doesNotMatch(
    html,
    /\$\("noteCanvasSource"\)\.value=article\.innerHTML/,
  );
});

test("inserts page parts and media beside the active page target", () => {
  assert.match(html, /function noteCanvasInsertionPosition\(wrap,anchor\)/);
  assert.match(
    html,
    /while\(top\.parentElement&&top\.parentElement!==wrap\)/,
  );
  assert.match(
    html,
    /mediaInsertion\.parent\.insertBefore\([\s\S]*?mediaInsertion\.before/,
  );
  assert.match(
    html,
    /var insertion=noteCanvasInsertionPosition\(\s*wrap,\s*noteCanvasState\.contentAnchor/,
  );
});

test("keeps the selected page target after closing Polish", () => {
  const start = html.indexOf("function openNoteCanvasUnifiedPolish()");
  const end = html.indexOf(
    "function noteCanvasPersistPreviewHtml(",
    start,
  );
  const source = html.slice(start, end);
  assert.match(source, /article&&retained&&article\.contains\(retained\)/);
  assert.match(source, /onClose:function\(\)\{/);
  assert.doesNotMatch(source, /noteCanvasPolishTargetState=null/);
});

test("treats a Ma page selection as the live text target", () => {
  assert.match(
    html,
    /hasTextSelection:!!\(\s*selection&&/,
  );
  assert.doesNotMatch(html, /viewMode==="code"/);
});

test("opens existing posts in MA while Write keeps the full editor dock", () => {
  assert.match(
    html,
    /openEditorV2\(entry,\{[\s\S]*?pageEditor:true,[\s\S]*?openMa:true/,
  );
  assert.match(
    html,
    /\$\("writeButton"\)\.onclick=function\(\)\{[\s\S]*?openEditorV2\(null\)\.catch/,
  );
  assert.doesNotMatch(html, /openEditorV2\(null,\{openMa:true\}\)/);
  assert.match(
    html,
    /if\(openOptions\.openMa===true&&editorV2State\.api\)\{[\s\S]*?openNoteCanvas\(\{[\s\S]*?pageEdit:true,[\s\S]*?preserveBlank:true,[\s\S]*?primary:true/,
  );
  assert.match(
    html,
    /noteCanvasState&&noteCanvasState\.primary===true[\s\S]*?if\(closeWholeEditor\)closeEditorV2\(\)/,
  );
  const clickStart = html.indexOf(
    'var pageSnippet=event.target.closest(".journal-html-snippet")',
  );
  const clickEnd = html.indexOf(
    "var target=editorV2BlockTarget(event.target)",
    clickStart,
  );
  const clickSource = html.slice(clickStart, clickEnd);
  assert.match(clickSource, /openNoteCanvas\(\{pageEdit:true\}\)/);
  assert.match(editorSource, /dom\.contentEditable = "false"/);
  assert.match(
    html,
    /article\.setAttribute\("contenteditable","true"\)/,
  );
  assert.match(html, /id="noteCanvasPolish"[^>]*>Polish</);
  assert.match(
    html,
    /\$\("noteCanvasPolish"\)\.onclick=function\(\)\{[\s\S]*?openNoteCanvasUnifiedPolish\(\)/,
  );
  assert.doesNotMatch(html, /id="noteCanvasPolishSheet"/);
  assert.match(html, /function noteCanvasUnifiedPolishAdapter\(/);
  assert.match(html, /function noteCanvasApplyPolishCss\(css\)/);
  assert.match(html, /setTimeout\(noteCanvasRefreshPolishTarget,0\)/);
  assert.match(
    html,
    /unifiedPolishState\.open&&[\s\S]*?adapter\.kind==="prosemirror"[\s\S]*?renderUnifiedPolishPanel\(\)/,
  );
  assert.match(
    editorSource,
    /focus\(\) \{\s*try \{\s*editor\.commands\.focus\(\);/,
  );
});

test("opens MA Tools explicitly and returns to the Write editor", () => {
  assert.match(
    html,
    /id="editorV2Tools"[^>]*aria-label="Open PO tools">PO</,
  );
  assert.match(
    html,
    /\$\("editorV2Tools"\)\.onclick=function\(\)\{[\s\S]*?pageEdit:true,[\s\S]*?tools:true,[\s\S]*?preserveBlank:true/,
  );
  assert.match(html, /var preserveBlank=openOptions\.preserveBlank===true/);
  assert.match(
    html,
    /if\(openOptions\.tools===true\)setPostStudioPanelOpen\(true\)/,
  );
  assert.match(
    html,
    /id="editorV2Ying"[\s\S]*?id="editorV2Polish"[\s\S]*?id="editorV2Media"[\s\S]*?id="editorV2Markdown"[\s\S]*?id="editorV2MindMap"[\s\S]*?id="editorV2Tools"[\s\S]*?id="editorV2Export"/,
  );
  const toolsStart = html.indexOf('$("editorV2Tools").onclick=function(){');
  const toolsEnd = html.indexOf('$("editorV2Html").onclick', toolsStart);
  assert.doesNotMatch(html.slice(toolsStart, toolsEnd), /primary:true/);
});

test("opens Media directly from ME and keeps it out of the PO panel", () => {
  assert.match(
    html,
    /id="editorV2Media"[^>]*aria-label="Insert photos and video">ME</,
  );
  assert.match(
    html,
    /\$\("editorV2Media"\)\.onclick=function\(\)\{[\s\S]*?pageEdit:true,[\s\S]*?tools:true,[\s\S]*?media:true,[\s\S]*?preserveBlank:true/,
  );
  assert.match(
    html,
    /\$\("editorV2Media"\)\.onclick=function\(\)\{\s*if\(noteCanvasState\)\{[\s\S]*?capturePostStudioPanelCaret\(\)[\s\S]*?postStudioPanelCaretRange=caret;[\s\S]*?postStudioSetTool\("media"\);[\s\S]*?return;[\s\S]*?\}\s*openNoteCanvas\(/,
  );
  assert.match(
    html,
    /\$\("editorV2Media"\)\.addEventListener\("pointerdown",function\(\)\{[\s\S]*?capturePostStudioPanelCaret\(\)[\s\S]*?postStudioPanelCaretRange=caret;/,
  );
  assert.match(
    html,
    /if\(mediaOnly\)postStudioSetTool\("media"\)/,
  );
  assert.match(html, /classList\.toggle\("media-entry",mediaOnly\)/);
  assert.match(html, /id="noteCanvasTitleLabel"/);
  assert.match(html, /mediaOnly \? "ME" : "MA"|mediaOnly\?"ME":"MA"/);
  assert.match(html, /\.post-studio-sheet\.is-media-only \.post-studio-section/);
  assert.match(html, /class="post-studio-media-kinds"/);
  assert.match(html, /data-media-kind="photo"/);
  assert.match(html, /data-media-kind="video"/);
  assert.match(html, /data-media-confirm/);
  assert.match(html, /"Add video":"Add photos"/);
  assert.match(html, /"Apply layout"/);
  assert.match(html, /\?existing\s*:\s*\(groupVideo\?"video":"wide"\)/);
  assert.doesNotMatch(html, /function applyFusedMediaAdd\(kind\)/);
  assert.doesNotMatch(html, /data-studio-tool="media"/);
  assert.match(html, /id="postStudioMediaTray"/);
  assert.match(
    html,
    /\.editor-v2-dock\{[\s\S]*?grid-template-columns:repeat\(7,minmax\(0,1fr\)\)/,
  );
});

test("ME selects a layout before confirming media insertion", () => {
  assert.match(html, /var postStudioMediaKind\s*=\s*"photo"/);
  assert.match(html, /var postStudioMediaLayout\s*=\s*"wide"/);
  assert.match(
    html,
    /var kind=event\.target\.closest\("\[data-media-kind\]"\)[\s\S]*?postStudioMediaLayout=[\s\S]*?renderPostStudioMediaPanel\(\);\s*return;/,
  );
  const trayStart = html.indexOf('$("postStudioMediaTray").onclick=function(event){');
  const trayEnd = html.indexOf('$("postStudioTemplateTray").onclick', trayStart);
  const handler = html.slice(trayStart, trayEnd);
  assert.match(handler, /data-media-preset[\s\S]*?postStudioMediaLayout=[\s\S]*?renderPostStudioMediaPanel\(\)/);
  const presetBranch = handler.slice(
    handler.indexOf("var preset="),
    handler.indexOf("var confirm="),
  );
  assert.match(presetBranch, /renderPostStudioMediaPanel\(\)/);
  assert.doesNotMatch(presetBranch, /applyFusedMediaPreset/);
  assert.match(handler, /data-media-confirm[\s\S]*?applyFusedMediaPreset\(postStudioMediaLayout\)/);
  assert.match(html, /\.post-studio-media-layouts\.is-video\{\s*grid-template-columns:repeat\(2,minmax\(0,1fr\)\)/);
});

test("keeps MA header actions compact and clear on narrow phones", () => {
  const headStart = html.indexOf("    .note-canvas-head{");
  const headEnd = html.indexOf("    .post-studio-sheet{", headStart);
  const headerCss = html.slice(headStart, headEnd);
  assert.match(
    headerCss,
    /grid-template-columns:44px minmax\(0,1fr\) 44px auto auto auto/,
  );
  assert.match(headerCss, /gap:4px;min-height:54px;padding:4px 8px/);
  assert.match(
    headerCss,
    /\.note-canvas-title\{\s*min-width:0;display:flex;align-items:center;gap:4px/,
  );
  assert.match(
    headerCss,
    /\.note-canvas-template-launch\{\s*flex:none;min-height:32px;padding:0 8px;[\s\S]*?font-size:10px;font-weight:720;white-space:nowrap/,
  );
  assert.match(
    headerCss,
    /\.note-canvas-save,\s*\.note-canvas-apply\{\s*min-width:44px;padding:0 8px;border-radius:10px;\s*border:1px solid var\(--line\);font-size:11px;white-space:nowrap/,
  );
  assert.match(
    headerCss,
    /\.note-canvas-save\{\s*border-color:var\(--line\);background:var\(--control-bg\);\s*color:var\(--text\);font-weight:680/,
  );
  assert.match(
    headerCss,
    /\.note-canvas-apply\{\s*border-color:color-mix\(in srgb,var\(--pink\) 44%,var\(--line\)\);\s*background:var\(--pink-field\);color:var\(--pink\);font-weight:720/,
  );
  assert.match(
    headerCss,
    /#noteCanvasSend\.note-canvas-apply\{\s*border-color:var\(--send-bg\);background:var\(--send-bg\);\s*color:var\(--send-ink\);font-weight:750/,
  );
  assert.match(
    html,
    /@media\(max-width:404px\)\{[\s\S]*?\.note-canvas:not\(\.media-entry\) \.note-canvas-head\{\s*grid-template-areas:\s*"close \. undo save apply send"\s*"title title title title title title";\s*row-gap:4px[\s\S]*?\.note-canvas:not\(\.media-entry\) \.note-canvas-title\{grid-area:title\}[\s\S]*?#noteCanvasClose\{grid-area:close\}[\s\S]*?#noteCanvasUndo\{grid-area:undo\}[\s\S]*?#noteCanvasSave\{grid-area:save\}[\s\S]*?#noteCanvasApply\{grid-area:apply\}[\s\S]*?#noteCanvasSend\{grid-area:send\}/,
  );
});

test("media entry has a visible Done path and editor edits autosave", () => {
  assert.match(html, /\.note-canvas-title>strong\{display:none\}/);
  assert.match(
    html,
    /\.note-canvas\.media-entry #noteCanvasSend\{\s*display:block!important/,
  );
  assert.match(html, /function syncNoteCanvasMediaEntryChrome\(\)/);
  assert.match(
    html,
    /\$\("noteCanvasSend"\)\.textContent=mediaOnly\?"Done":"Send"/,
  );
  assert.match(html, /function finishNoteCanvasMediaEntry\(count\)/);
  assert.match(
    html,
    /if\(audioSaved&&noteCanvasState\.mediaOnly===true\)\{\s*setTimeout\(function\(\)\{\s*finishNoteCanvasMediaEntry\(files\.length\)/,
  );
  assert.match(
    html,
    /if\(mediaSaved&&noteCanvasState\.mediaOnly===true\)\{\s*setTimeout\(function\(\)\{\s*finishNoteCanvasMediaEntry\(files\.length\)/,
  );
  assert.match(
    html,
    /\$\("noteCanvasSend"\)\.onclick=async function\(\)\{[\s\S]*?noteCanvasState\.mediaOnly===true[\s\S]*?finishNoteCanvasMediaEntry\(\)/,
  );
  assert.match(
    html,
    /\$\("noteCanvasClose"\)\.onclick=function\(\)\{[\s\S]*?finishNoteCanvasMediaEntry\(\)/,
  );
  assert.match(
    html,
    /if\(noteCanvasState\)\{\s*if\(noteCanvasState\.mediaOnly===true\)\{\s*finishNoteCanvasMediaEntry\(\)/,
  );
  assert.match(html, /function noteCanvasMarkDirty\(\)/);
  assert.match(
    html,
    /function noteCanvasCommitMutation\(before\)\{[\s\S]*?noteCanvasMarkDirty\(\)/,
  );
  assert.match(
    html,
    /function closeNoteCanvas\(options\)\{[\s\S]*?if\([\s\S]*?closeWholeEditor&&[\s\S]*?editorV2State\.dirty[\s\S]*?persistNoteCanvasDraftNow\(\)/,
  );
});

test("sends and closes an existing template post in one action", () => {
  const closeStart = html.indexOf("function closeNoteCanvas()");
  const closeEnd = html.indexOf(
    "\n  async function applyPageTemplateToCurrentEditor",
    closeStart,
  );
  const closeSource = html.slice(closeStart, closeEnd);
  assert.doesNotMatch(closeSource, /editorV2State\.api\.focus\(\)/);
  assert.match(
    html,
    /var closeWholeEditor=!!\([\s\S]*?editorV2State\.pageEditor===true&&[\s\S]*?editorV2State\.entryId[\s\S]*?if\(closeWholeEditor\)closeEditorV2\(\)/,
  );
  assert.match(
    html,
    /\$\("noteCanvasApply"\)\.hidden=!!\(\s*editorV2State\.pageEditor===true&&\s*editorV2State\.entryId/,
  );
  assert.match(
    html,
    /\$\("noteCanvasSave"\)\.hidden=false/,
  );
  assert.match(
    html,
    /var directPostEdit=!!\(\s*editorV2State\.pageEditor===true&&\s*editorV2State\.entryId[\s\S]*?applyNoteCanvas\(\{keepCanvasOpen:directPostEdit\}\)[\s\S]*?sendEditorV2\(\)/,
  );
  assert.match(
    html,
    /if\(applyOptions\.keepCanvasOpen===true\)\{[\s\S]*?Keep MA visible until the native save callback closes the editor/,
  );
  assert.match(
    html,
    /function closeNoteCanvas\(options\)\{[\s\S]*?var closeWholeEditor=!!\([\s\S]*?if\(closeWholeEditor\)closeEditorV2\(\)/,
  );
  assert.match(
    html,
    /function closeEditorV2\(\)\{\s*closeMaTemplateChooser\(\);\s*closeNoteCanvas\(\{keepEditor:true\}\)/,
  );
});

test("verifies outgoing media before rebasing draft attachments", () => {
  const start = html.indexOf("  function sendEditorV2(){");
  const end = html.indexOf("\n  function openEntryEditor", start);
  assert.ok(start >= 0 && end > start);
  const sendSource = html.slice(start, end);
  const outgoing = sendSource.indexOf("var outgoingHtml=editorV2HtmlWithPolish();");
  const integrity = sendSource.indexOf("verifyEditorV2AppliedIntegrity(");
  const prepare = sendSource.indexOf("prepareEditorV2SendAttachments(");
  assert.ok(outgoing >= 0, "Send must capture the outgoing HTML once");
  assert.ok(
    integrity > outgoing &&
      sendSource.indexOf("editorV2State.html", integrity) > integrity &&
      sendSource.indexOf("outgoingHtml", integrity) > integrity,
    "Integrity must compare the pre-rebase outgoing HTML",
  );
  assert.ok(
    prepare > integrity &&
      sendSource.indexOf("outgoingHtml", prepare) > prepare &&
      sendSource.indexOf("editorV2State.markdown", prepare) > prepare,
    "Draft attachment IDs may only be rebased after integrity passes",
  );
});

test("re-enables canvas Send when submission is blocked locally", () => {
  assert.match(
    html,
    /if\(sendEditorV2\(\)===false\)this\.disabled=false;/,
  );
});

test("hydrates rebased draft attachments with the normalized file list", () => {
  const start = html.indexOf("  function sendEditorV2(){");
  const end = html.indexOf("\n  function openEntryEditor", start);
  const sendSource = html.slice(start, end);
  const checked = sendSource.indexOf("var checked=editorV2HydrateRichDocument(");
  assert.ok(checked >= 0);
  const args = sendSource.slice(checked, sendSource.indexOf(");", checked));
  assert.match(args, /attachmentPayload\.files\|\|\[\]/);
  assert.doesNotMatch(args, /editorV2State\.draftFiles/);
});

test("drops empty paragraphs left below a page template", () => {
  assert.match(
    html,
    /function editorV2NormalizePageTemplateSource\(source\)/,
  );
  assert.match(
    html,
    /node\.tagName==="P"&&[\s\S]*?!String\(node\.textContent\|\|""\)\.trim\(\)[\s\S]*?node\.remove\(\)/,
  );
  assert.match(
    html,
    /source=editor\.expandSnippetHtml\(source\);[\s\S]*?source=editorV2NormalizePageTemplateSource\(source\)/,
  );
  assert.match(
    html,
    /var raw=\$\("noteCanvasSource"\)\.value;\s*raw=editorV2NormalizePageTemplateSource\(raw\)/,
  );
  assert.match(
    html,
    /if\(noteCanvasIsPageSource\(html\)\)\{[\s\S]*?editorV2NormalizePageTemplateSource/,
  );
});

test("shows applied page templates with the timeline renderer", () => {
  assert.match(html, /journalBodyMarkup\(previewItem,rendered\)/);
  assert.match(html, /editorV2State\.preview=pageTemplate/);
  assert.match(html, /\$\("editorV2Root"\)\.hidden=true/);
  assert.match(html, /\$\("editorV2Preview"\)\.hidden=true/);
  assert.match(
    html,
    /if\(editorV2UsesPageTemplate\(\)&&editorV2State\.preview\)\{[\s\S]*?openNoteCanvas\(\{pageEdit:true\}\)/,
  );
  assert.match(
    html,
    /var pagePreview=noteCanvasIsPageSource\(previous\.html\)/,
  );
  assert.match(
    html,
    /\.entry-body\.page-template \.xy-fused-page[\s\S]*?background:transparent!important/,
  );
  assert.match(
    html,
    /\.entry-body\.page-template \.xy-fused-page \.wrap,[\s\S]*?#editorV2Preview \.entry-body\.page-template \.xy-fused-page \.wrap\{[\s\S]*?padding-left:0!important;padding-right:0!important/,
  );
  assert.match(
    html,
    /\[data-fused-role="body"\] p[\s\S]*?font-size:calc\(var\(--reading-base-font-size\)\*var\(--reading-font-scale\)\)!important/,
  );
});

test("renders fused MA with the same page layout as the journal", () => {
  assert.match(html, /\^\(\?:littleh-\|sakura-fusion-v2\)/);
  assert.match(html, /indexOf\("\.xy-sakura-fusion-v2"\)>=0/);
  assert.match(
    htmlTemplateSource,
    /\/\^\(\?:littleh-\|fused-\|app-\)\//,
  );
  assert.match(
    htmlTemplateSource,
    /\\bclass="\[\^"\]\*\\bxy-littleh-page\\b/,
  );
  assert.match(
    htmlTemplateSource,
    /body\{background:"\+pageBackground\+";color:"\+pageColor/,
  );
  assert.match(
    html,
    /color:getComputedStyle\(document\.documentElement\)\s*\.getPropertyValue\("--text"\)\.trim\(\)/,
  );
  assert.match(
    html,
    /String\(lineHeight\/fontSize\)/,
  );
  assert.match(
    html,
    /doc\.querySelectorAll\("\.xy-fused-page \.wrap"\)[\s\S]*?wrap\.style\.paddingLeft="0"[\s\S]*?wrap\.style\.paddingRight="0"/,
  );
  assert.match(
    html,
    /article\.style\.paddingLeft=Math\.max\(0,sampleRect\.left\)\+"px"/,
  );
  assert.match(
    html,
    /pageSource&&[\s\S]*?window\.XiaoyingFusedTemplate\.repair\([\s\S]*?editorV2TemplateVariables\(\)/,
  );
});

test("restores missing page-template CSS from the stored theme id", () => {
  const start = html.indexOf("function renderJournalHtml(");
  const end = html.indexOf("function journalHtmlBodyMarkup(", start);
  const source = html.slice(start, end);
  assert.match(source, /pageTemplateCssMissing/);
  assert.match(source, /item&&item\.theme_id/);
  assert.match(source, /pageCssForStyle\(themeId\)/);
  assert.match(source, /buildJournalThemeStyleBlock\(/);
  assert.match(source, /isFusionV2[\s\S]*?"sakura-fusion-v2"/);
  assert.match(source, /themeId==="sakura-fusion-v2"/);
});

test("updates Sakura Fusion v2 light and dark theme attributes", () => {
  assert.match(
    html,
    /function sourceWithPageTheme\(source,theme\)\{[\s\S]*?xy-sakura-fusion-v2[\s\S]*?data-theme/,
  );
});

test("keeps v2 endings compact and removes anything after the last divider", () => {
  assert.match(
    html,
    /html\[data-card-style\] \.entry\.has-page-template\{\s*margin-bottom:1px!important;padding-bottom:0!important/,
  );
  assert.match(
    html,
    /var lastV2Divider=v2Dividers\[v2Dividers\.length-1\];[\s\S]*?lastV2Divider\.nextSibling[\s\S]*?following\.remove\(\)/,
  );
});

test("uses one visible MA surface", () => {
  assert.match(html, /aria-label="MA"/);
  assert.match(html, /<strong id="noteCanvasTitleLabel">MA<\/strong>/);
  assert.match(html, /id="postStudioPanel"/);
  assert.match(html, /id="postStudioPanelToggle"/);
  assert.match(html, /id="postStudioPanelBody"[^>]*hidden/);
  for (const tool of ["beauty", "style"]) {
    assert.match(html, new RegExp(`data-studio-tool="${tool}"`));
  }
  assert.doesNotMatch(html, /data-studio-tool="media"/);
  assert.match(html, /id="postStudioMediaTray"/);
  assert.doesNotMatch(html, /data-studio-tool="element"/);
  assert.doesNotMatch(html, /data-studio-tool="layout"/);
  assert.match(html, /id="editorV2Polish"[^>]*>MA</);
  assert.doesNotMatch(html, /<strong>Studio<\/strong>/);
  assert.doesNotMatch(html, /data-editor-more-action="note-canvas"/);
});

test("loads fused template before the template registries", () => {
  assert.match(
    html,
    /journal-app-page-templates\.js[\s\S]*journal-fused-template\.js[\s\S]*journal-html-template\.js[\s\S]*journal-note-canvas\.js/,
  );
});

test("uses MA instead of a duplicate Start with template action", () => {
  assert.doesNotMatch(html, /data-editor-more-action="start-template"/);
  assert.doesNotMatch(html, /Start with template/);
  assert.match(
    html,
    /\$\("editorV2Root"\)\.hidden=openOptions\.pageEditor===true;/,
  );
});

test("opens the full MA template chooser from Write instead of hardcoding one", () => {
  assert.doesNotMatch(html, /function applyFusedTemplateFromWrite\(\)/);
  assert.doesNotMatch(html, /data-editor-more-action="apply-template"/);
  assert.doesNotMatch(html, /Apply template/);
  assert.match(html, /id="maTemplateOverlay"/);
  assert.match(html, /id="maTemplateGrid"/);
  assert.match(html, /function openMaTemplateChooser\(\)/);
  assert.match(html, /function applyMaTemplateChoice\(id\)/);
  assert.match(
    html,
    /applyPageTemplateToCurrentEditor\([\s\S]*?\{openEditor:false\}/,
  );
  assert.match(
    html,
    /\$\("editorV2PreviewToggle"\)\.setAttribute\("aria-pressed","true"\);\s*applyEditorV2Theme\(\);\s*renderEditorV2Preview\(\);/,
  );
  const studio = html.slice(
    html.indexOf("async function openNoteCanvas"),
    html.indexOf("function closeNoteCanvas"),
  );
  assert.doesNotMatch(studio, /studioAdapted|canvasKit\.adaptPageTemplate\(/);
  assert.doesNotMatch(studio, /openOptions\.studio===true/);
  assert.match(html, /function renderPostStudioTemplatePanel\(/);
  assert.match(
    html,
    /"fused-journal":\["Sakura Fusion"[\s\S]*?"sakura-fusion-v2"[\s\S]*?"long-journal"[\s\S]*?"travel-story"[\s\S]*?"daily-leaf"[\s\S]*?"roadbook"/,
  );
});

test("keeps the flat compact MA chooser above the editor and cleans it up", () => {
  assert.match(html, /\.note-canvas\{\s*position:fixed;z-index:165/);
  assert.match(html, /\.ma-template-overlay\{\s*z-index:185/);
  assert.match(html, /\.ma-template-sheet\{[\s\S]*?max-height:min\(64dvh,420px\)/);
  assert.match(
    html,
    /\.ma-template-grid \.post-studio-template-card\{[\s\S]*?min-height:38px/,
  );
  assert.doesNotMatch(html, /Remove page formatting/);
  assert.doesNotMatch(
    html,
    /"<strong>"\+escapeHtml\(label\[0\]\)\+"<\/strong>"\+\s*"<small>"/,
  );
  assert.match(
    html,
    /\.ma-template-grid \.post-studio-template-card strong\{[\s\S]*?font-weight:500/,
  );
  assert.match(
    html,
    /\.ma-template-grid>\.post-studio-template-grid\{display:contents\}/,
  );
  assert.match(
    html,
    /\.ma-template-grid \.post-studio-template-card:last-child:nth-child\(odd\)\{\s*grid-column:1\/-1/,
  );
  assert.match(
    html,
    /function closeEditorV2TopmostOverlay\(\)\{\s*if\(!\$\("maTemplateOverlay"\)\.hidden\)\{\s*closeMaTemplateChooser\(\);\s*return true/,
  );
  assert.match(html, /function closeEditorV2\(\)\{\s*closeMaTemplateChooser\(\)/);
  assert.match(
    html,
    /async function openNoteCanvas\(options\)\{\s*closeMaTemplateChooser\(\)/,
  );
});

test("declares blank template state inside MA, not article insertion", () => {
  const articleTemplate = html.slice(
    html.indexOf("async function applyEditorV2ArticleTemplate"),
    html.indexOf("async function openNoteCanvas"),
  );
  const studio = html.slice(
    html.indexOf("async function openNoteCanvas"),
    html.indexOf("function closeNoteCanvas"),
  );
  assert.doesNotMatch(articleTemplate, /\bblankTemplate\b/);
  assert.match(studio, /var blankTemplate=openOptions\.blankTemplate===true/);
});

test("offers direct page templates inside MA for an edited post", () => {
  assert.match(html, /id="noteCanvasTemplatesButton"/);
  assert.match(html, /id="postStudioTemplateTray"/);
  assert.doesNotMatch(html, /data-studio-tool="template"/);
  assert.match(html, /id="noteCanvasTemplate"/);
  assert.match(html, /function applyPostStudioTemplate\(/);
  assert.match(html, /function renderPostStudioTemplatePanel\(/);
  assert.match(html, /data-post-studio-template=/);
  assert.match(html, /function noteCanvasTemplateIdForSource\(/);
  assert.match(html, /\\bdata-fused-page="true"[\s\S]*?"fused-journal"/);
  assert.match(html, /style==="littleh-long-journal"[\s\S]*?"long-journal"/);
  assert.match(html, /style==="littleh-travel-story"[\s\S]*?"travel-story"/);
  assert.match(
    html,
    /\$\("noteCanvasTemplatesButton"\)\.hidden=false/,
  );
  assert.match(
    html,
    /\$\("noteCanvasTemplatesButton"\)\.onclick=function\(\)\{[\s\S]*?openMaTemplateChooser\(\)/,
  );
  const prepareStart = html.indexOf("function postStudioPrepare()");
  const prepareEnd = html.indexOf("\n  function postStudioSetTool", prepareStart);
  const prepareSource = html.slice(prepareStart, prepareEnd);
  assert.doesNotMatch(
    prepareSource,
    /applyPostStudioTemplate|ensurePostStudioTemplate/,
  );
});

test("keeps MA focused on contextual tools with one beauty shortcut", () => {
  assert.match(html, /function postStudioSetTool\(/);
  assert.match(html, /\["template","media","beauty","style"\]/);
  assert.match(html, /function renderPostStudioStylePanel\(/);
  assert.doesNotMatch(html, /data-studio-tool="element"/);
  assert.doesNotMatch(html, /id="postStudioModuleTray"/);
  assert.doesNotMatch(html, /postStudioLayoutPrompt/);
});

test("offers whole-page and selected-text Plain actions", () => {
  assert.match(html, /data-post-studio-template="plain"/);
  assert.match(html, /async function applyPostStudioPlain\(/);
  assert.match(
    html,
    /if\(id==="plain"\)\{\s*applyPostStudioPlain\(\)\.then/,
  );
  assert.match(html, /function applyPlainToCurrentEditor\(/);
  assert.match(designIntelligenceSource, /function plainFromPage\(/);
  assert.match(html, /data-editor-v2-clear-format="true"/);
  assert.match(html, /function clearEditorV2SelectionFormatting\(/);
  assert.match(
    html,
    /clearEditorV2SelectionFormatting\(\)\{[\s\S]*?api\.run\("clear"\)/,
  );
});

test("does not infer a page template from the MA editing surface", () => {
  const applyStart = html.indexOf("async function applyNoteCanvas(options)");
  const applyEnd = html.indexOf(
    "\n  function persistNoteCanvasDraftNow()",
    applyStart,
  );
  const persistEnd = html.indexOf(
    "\n  async function saveNoteCanvasDraft()",
    applyEnd,
  );
  const source =
    html.slice(applyStart, applyEnd) + html.slice(applyEnd, persistEnd);
  assert.match(
    source,
    /var pageTemplate=!!\(template&&template\.pageTemplate\)\|\|\s*noteCanvasIsPageSource\(raw\)/,
  );
  assert.doesNotMatch(source, /state\.pageEdit===true/);
  assert.match(source, /var explicitPlain=String\(state\.templateId\|\|""\)==="plain"/);
  assert.match(source, /editorV2State\.themeId="plain"/);
});

test("resolves selection before caret before whole post", () => {
  assert.match(html, /function noteCanvasStudioTarget\(/);
  assert.match(html, /selection&&!selection\.isCollapsed/);
  assert.match(html, /closest\("\[data-fused-block\]"\)/);
  assert.match(html, /scope:"document"/);
});

test("applies the fused template without a Layout panel", () => {
  assert.doesNotMatch(html, /data-layout-value="/);
  assert.doesNotMatch(html, /data-layout-kind="/);
  assert.doesNotMatch(html, /data-layout-kind="page"/);
  assert.doesNotMatch(html, /data-layout-kind="header"/);
  assert.doesNotMatch(html, /data-layout-kind="order"/);
  assert.doesNotMatch(html, /data-studio-action="auto-template"/);
  assert.doesNotMatch(html, /post-studio-layout-more/);
  assert.doesNotMatch(html, /data-layout-range=/);
  assert.match(html, /"fused-journal":\["Sakura Fusion"/);
  assert.doesNotMatch(html, /function applyFusedLayoutValue\(/);
  assert.doesNotMatch(html, /function applyFusedBlockLayout\(/);
});

test("Style exposes target-specific modules", () => {
  for (const value of ["text", "page"]) {
    assert.match(html, new RegExp(`data-style-module="${value}"`));
  }
  assert.doesNotMatch(html, /data-style-module="block"/);
  assert.doesNotMatch(html, /data-style-module="media"/);
  assert.match(html, /function renderPostStudioStylePanel\(/);
  assert.match(html, /function applyFusedTextStyle\(/);
  assert.match(html, /function applyFusedPageStyle\(/);
  assert.match(html, /function fusedTextStyleRanges\(/);
  assert.match(html, /function fusedTextStyleState\(/);
  assert.match(html, /var caret=postStudioPanelCaretRange/);
  assert.match(
    html,
    /return paragraph&&article\.contains\(paragraph\)\s*\?paragraph\s*:block/,
  );
  assert.match(html, /function schedulePostStudioStyleInspectorRefresh\(/);
  assert.match(html, /var postStudioStyleRefreshTimer = 0/);
  assert.match(html, /postStudioStyleMode==="text"/);
  assert.match(html, /postStudioStyleMode==="page"/);
  assert.match(
    html,
    /\.post-studio-style-modes\{[\s\S]*?repeat\(5,minmax\(0,1fr\)\)/,
  );
  assert.match(html, /data-style-mode="'\+item\[0\]/);
  for (const value of ["text", "page", "blocks", "accessory", "elements"]) {
    assert.match(html, new RegExp(`\\["${value}","`));
  }
  assert.match(html, /data-text-section/);
  assert.match(html, /postStudioTextSection==="color"/);
  assert.match(html, /postStudioTextSection==="type"/);
  assert.match(html, /post-studio-style-palette/);
  assert.match(html, /var label=item\[2\]\|\|item\[1\]\|\|item\[0\]/);
  assert.match(html, /post-studio-style-range-grid/);
  assert.match(
    html,
    /if\(postStudioStyleMode==="text"\)\{[\s\S]*?fusedStyleRange\(\s*"Size"/,
  );
  assert.match(html, /data-style-format="bold"/);
  assert.match(html, /pressed\(textState&&textState\.bold\)/);
  assert.match(
    html,
    /fusedStyleRange\(\s*"Spacing","text","letter-spacing"/,
  );
  assert.match(
    html,
    /fusedStyleRange\("Inset","page","padding-x"/,
  );
  assert.match(html, /data-style-color-clear="true"/);
  assert.match(html, /applyFusedTextStyle\("color-reset","",true\)/);
  for (const value of [
    "quote",
    "dialogue",
    "details",
    "polaroid",
    "filmstrip",
    "dropcap",
  ]) {
    assert.doesNotMatch(
      html,
      new RegExp(`data-style-module="${value}"`),
    );
  }
});

test("Style Inspector names its scope and offers paragraph Undo", () => {
  assert.match(html, /post-studio-style-inspector/);
  assert.match(
    html,
    /targetScope==="selection"\?"Selection":"Paragraph"/,
  );
  assert.match(html, /noteCanvasState\.history\.length/);
  assert.match(html, /data-style-undo="true"/);
  assert.match(html, /Undo '\+escapeHtml\(scopeLabel\.toLowerCase\(\)\)/);
  assert.match(
    html,
    /\[data-style-undo\][\s\S]*?noteCanvasUndoStep\(\)/,
  );
});

test("text selection stays scoped to selected text", () => {
  assert.match(html, /target\.scope==="selection"/);
  assert.match(html, /data-fused-inline-style/);
  assert.match(html, /postStudioTargetState\.range/);
  assert.match(html, /postStudioTargetState\.scope!=="document"/);
});

test("Long Story Media exposes lossless presets", () => {
  for (const value of [
    "wide",
    "pair",
    "strip",
    "collage",
    "polaroids",
    "filmstrip",
    "side",
    "video",
    "video-caption",
  ]) {
    assert.match(html, new RegExp(`data-media-preset="${value}"`));
  }
  assert.match(html, /function renderPostStudioMediaPanel\(/);
  assert.match(html, /function applyFusedMediaPreset\(/);
  assert.match(html, /function fusedMediaIds\(/);
  const groupStart = html.indexOf("function fusedMediaGroup(");
  const groupEnd = html.indexOf(
    "\n  function renderPostStudioMediaPanel",
    groupStart,
  );
  const groupSource = html.slice(groupStart, groupEnd);
  assert.match(
    groupSource,
    /rangeNode=target\.range&&target\.range\.startContainer/,
  );
  assert.match(groupSource, /element\.closest&&element\.closest/);
  assert.doesNotMatch(groupSource, /block\.querySelector/);
});

test("inserts picked Polaroids as template media at the active block", () => {
  assert.match(
    html,
    /var preset=layout==="polaroid"\?"polaroids":layout/,
  );
  assert.match(
    html,
    /container\.setAttribute\("data-media-preset",preset\)/,
  );
  assert.match(
    html,
    /preset==="polaroids"[\s\S]*?figure\.className="polaroid"[\s\S]*?data-media-item/,
  );
  assert.match(
    html,
    /var end=wrap\.querySelector\(\s*'\[data-fused-role="end"\],footer\.sign,\.sign'/,
  );
  assert.match(html, /function noteCanvasInsertionPosition\(/);
  assert.match(html, /function noteCanvasInsertionSnapshotForElement\(/);
  assert.match(html, /noteCanvasState\.contentAnchor=/);
  assert.match(
    html,
    /postStudioTargetFromRange\([\s\S]*?postStudioPanelCaretRange/,
  );
  assert.match(html, /target:pendingTarget/);
  assert.match(
    html,
    /anchor:noteCanvasState\.contentAnchor\|\|\s*noteCanvasInsertionSnapshot\(pendingWrap\)/,
  );
  assert.match(
    html,
    /request\.target[\s\S]*?postStudioTargetState=request\.target/,
  );
  assert.match(
    html,
    /noteCanvasInsertionPosition\([\s\S]*?request&&request\.anchor[\s\S]*?mediaInsertion\.parent\.insertBefore/,
  );
  assert.match(
    html,
    /pendingUnifiedMedia\.kind==="page"[\s\S]*?:"image"/,
  );
  assert.match(html, /function showPageMediaActions\(/);
  assert.match(html, /function deletePageMedia\(/);
  assert.match(
    html,
    /var item=media\.closest\("\[data-media-item\]"\)\|\|media;/,
  );
  assert.doesNotMatch(
    html,
    /var item=media\.closest\("\[data-media-item\]"\)\|\|media\.closest\("figure"\)/,
  );
  assert.match(html, /data-page-media-delete="true"/);
  assert.match(html, /function clearPageMediaLongPress\(/);
  assert.match(
    html,
    /article\.addEventListener\("contextmenu"[\s\S]*?showPageMediaActions\(image\)/,
  );
  assert.match(
    htmlTemplateSource,
    /\.journal-document \.journal-gallery>img[\s\S]*?max-width:100%/,
  );
  assert.match(
    html,
    /var directEditorImage=event\.target\.closest\([\s\S]*?figure\[data-media-gallery\] img\[data-attachment-id\][\s\S]*?openEditorV2BlockActions\(directEditorImage\)/,
  );
});

test("Style combines insertion and selected-text transforms", () => {
  for (const value of [
    "quote",
    "brace",
    "thumb",
    "code",
    "ordered-list",
    "unordered-list",
    "table",
    "heading",
    "timeline",
    "route",
    "callout",
    "details",
    "dialogue",
    "contents",
  ]) {
    assert.match(html, new RegExp(`value:"${value}"`));
  }
  for (const mode of ["blocks", "accessory", "elements"]) {
    assert.match(html, new RegExp(`\\["${mode}","`));
  }
  assert.match(html, /function applyFusedElement\(/);
  assert.match(html, /function convertFusedSelection\(/);
  assert.match(html, /APP_ACCESSORIES/);
  assert.match(html, /INLINE_SNIPPETS/);
  assert.match(html, /STRUCTURE_SNIPPETS/);
  assert.match(html, /data-element-accessory/);
  assert.match(html, /data-element-snippet/);
  const elementPanel = html.slice(
    html.indexOf("function postStudioElementMarkup"),
    html.indexOf("function fusedSelectedText"),
  );
  assert.doesNotMatch(html, /post-studio-element-modes/);
  assert.match(elementPanel, /post-studio-snippet-grid/);
  assert.match(
    elementPanel,
    /\(kit\.INLINE_SNIPPETS\|\|\[\]\)[\s\S]*?\.concat\(kit\.STRUCTURE_SNIPPETS\|\|\[\]\)/,
  );
  assert.match(elementPanel, /post-studio-snippet-label/);
  assert.match(elementPanel, /post-studio-snippet-thumb/);
  assert.match(elementPanel, /post-studio-portrait-sizes/);
  assert.match(elementPanel, /post-studio-portrait-delete/);
  assert.match(elementPanel, /kit\.PORTRAIT_SIZES/);
  assert.match(elementPanel, /data-portrait-size=/);
  assert.match(elementPanel, /data-portrait-delete="true"/);
  assert.match(
    elementPanel,
    /postStudioActivePortrait&&postStudioActivePortrait\.isConnected\)\|\|\s*portraitNodes\.length===1/,
  );
  assert.match(
    html,
    /if\(portraitNodes\.length===1\)\{\s*postStudioActivePortrait=portraitNodes\[0\];/,
  );
  assert.match(html, /var postStudioPortraitSize = "medium"/);
  assert.match(html, /var postStudioActivePortrait = null/);
  assert.match(
    html,
    /postStudioPortraitSize=\s*portraitSizeButton\.getAttribute\("data-portrait-size"\)/,
  );
  assert.match(
    html,
    /selectedPortrait\.setAttribute\(\s*"data-accessory-size",\s*postStudioPortraitSize/,
  );
  assert.match(
    html,
    /data-journal-accessory="portrait"\]\[data-portrait-resize-selected="true"\]/,
  );
  assert.match(
    html,
    /selectedPortraits\.forEach\(function\(element\)\{\s*element\.removeAttribute\("data-portrait-resize-selected"\)/,
  );
  assert.match(
    html,
    /function deletePostStudioActivePortrait\(\)\{[\s\S]*?portrait\.remove\(\);[\s\S]*?noteCanvasPersistPreviewHtml\(article,before\)/,
  );
  assert.match(
    html,
    /event\.key!=="Backspace"&&event\.key!=="Delete"[\s\S]*?deletePostStudioActivePortrait\(\)/,
  );
  assert.match(html, /portraitDeleteButton[\s\S]*?deletePostStudioActivePortrait\(\)/);
  assert.match(
    html,
    /window\.XiaoyingEditorV2\.resizePortraitAccessoryHtml\(\s*accessory\.html,\s*postStudioPortraitSize/,
  );
  assert.match(html, /\.post-studio-portrait-sizes button\[aria-pressed="true"\]/);
  assert.match(elementPanel, /thumbnailHtml:item\.thumbnailHtml\|\|""/);
  assert.match(html, /data-element-category/);
  assert.match(
    html,
    /postStudioElementCategory=\s*categoryButton\.getAttribute\("data-element-category"\)/,
  );
  assert.match(html, /renderPostStudioSnippetThumbnail/);
  assert.match(
    html,
    /var sourceHtml=item\.thumbnailHtml\|\|item\.html;/,
  );
  assert.match(
    html,
    /var isPortrait=String\(item\.key\|\|""\)\.indexOf\("app:portrait:"\)===0;/,
  );
  assert.match(html, /\.preview\.is-portrait>div\{width:100px/);
  assert.ok(
    html.includes("+(isPortrait?\" is-portrait\":\"\")+'\">'+safe"),
  );
  assert.match(html, /window\.XiaoyingEditorV2\.expandPortraitSnippets\(current\)/);
  assert.match(
    html,
    /window\.XiaoyingEditorV2\.wrapPortraitSnippets\(raw\)/g,
  );
  assert.match(
    html,
    /ensureEditorV2AccessoryStyle\(\);\s*var accessoryPart=/,
  );
  assert.match(html, /post-studio-portrait-aligns/);
  assert.match(elementPanel, /kit\.PORTRAIT_ALIGNMENTS/);
  assert.match(html, /data-portrait-align=/);
  assert.match(html, /function noteCanvasInsertAccessoryAtCaret/);
  assert.match(html, /alignPortraitAccessoryHtml/);
  assert.match(html, /class="ying-flower-mark"/);
  assert.doesNotMatch(html, /ying-avatar\.svg/);
  assert.match(
    html,
    /if\(raw\.indexOf\("data-journal-accessory="\)>=0\)\{\s*ensureEditorV2AccessoryStyle\(\);/,
  );
  assert.match(
    html,
    /var hasAccessory=raw\.indexOf\("data-journal-accessory="\)>=0;/,
  );
  assert.match(
    html,
    /var accessoryCss=source\.indexOf\("data-journal-accessory="\)>=0[\s\S]*?APP_ACCESSORY_CSS/,
  );
  assert.match(
    html,
    /if\(hasAccessory\)\{\s*editorV2State\.themeId=themeId;\s*editorV2State\.themeCss=themeCss;\s*ensureEditorV2AccessoryStyle\(\);\s*themeCss=String\(editorV2State\.themeCss\|\|""\);/,
  );
  assert.match(
    html,
    /if\(!noteCanvasIsPageSource\(value\)\)\{\s*return typeof editor\.wrapPortraitSnippets==="function"\s*\?editor\.wrapPortraitSnippets\(value\)/,
  );
  assert.match(html, /attachShadow\(\{mode:"open"\}\)/);
  assert.match(
    html,
    /\.post-studio-snippet-grid\{[\s\S]*?grid-template-columns:minmax\(0,1fr\)/,
  );
  assert.match(
    html,
    /\.post-studio-snippet-thumb\{\s*width:92px;height:52px/,
  );
  assert.match(
    html,
    /\.preview\{width:200px;min-height:112px;padding:7px;[\s\S]*?transform:scale\(\.46\);transform-origin:top left;[\s\S]*?font:15px\/1\.4/,
  );
  assert.match(html, /needsPhoto:item\.needsPhoto===true/);
  assert.match(html, /accessory-photo-placeholder/);
  assert.doesNotMatch(html, /data-element-mode="svg"/);
  assert.doesNotMatch(html, /data-element-mode="html"/);
  assert.doesNotMatch(html, /data-element-mode="css"/);
  assert.doesNotMatch(
    elementPanel,
    /<small>"\+\s*escapeHtml\(category\)/,
  );
});

test("keeps PO tools compact after lifting Media to ME", () => {
  assert.ok(html.indexOf('data-studio-tool="beauty"') >= 0);
  assert.ok(
    html.indexOf('data-studio-tool="style"') >
      html.indexOf('data-studio-tool="beauty"'),
  );
  assert.equal(html.indexOf('data-studio-tool="media"'), -1);
  const panelBody = html.indexOf('id="postStudioPanelBody"');
  assert.ok(
    html.indexOf('id="postStudioMediaTray"', panelBody) <
      html.indexOf('data-studio-tool="beauty"', panelBody),
  );
  assert.match(
    html,
    /\.post-studio-beauty-grid\{[\s\S]*?repeat\(6,minmax\(0,1fr\)\)[\s\S]*?min-height:34px/,
  );
  assert.match(html, /post-studio-beauty-group/);
  assert.match(html, /postStudioTextSection="format"/);
  assert.match(html, /showToast\("Place the caret in text or select text first\."\)/);
});

test("offers direct WeChat sharing and rich copy for published posts", () => {
  assert.match(html, /data-entry-share-format="wechat"/);
  assert.match(html, /data-entry-share-format="wechat-rich"/);
  assert.match(html, /native\.shareJournalEntryToWeChat\(/);
  assert.match(html, /native\.copyJournalEntryWeChatRich\(/);
  assert.match(
    activitySource,
    /fun shareJournalEntryToWeChat\(entryId: String\)/,
  );
  assert.match(
    activitySource,
    /fun copyJournalEntryWeChatRich\(entryId: String\)/,
  );
});

test("MA keeps one collapsed sheet attached to the bottom", () => {
  assert.match(
    html,
    /\.post-studio-sheet\{[^}]*position:absolute[^}]*bottom:/,
  );
  assert.match(
    html,
    /\.post-studio-sheet\.is-collapsed\{[^}]*background:transparent[^}]*box-shadow:none/,
  );
  assert.match(
    html,
    /\.post-studio-sheet\{[\s\S]*?background:color-mix\(in srgb,var\(--panel\) 94%,transparent\)/,
  );
  assert.match(
    html,
    /class="post-studio-sheet is-collapsed" id="postStudioPanel"/,
  );
  assert.match(
    html,
    /var\(--safe-bottom,0px\) - var\(--keyboard-bottom,0px\)/,
  );
  assert.match(
    html,
    /\.post-studio-sheet-body\{[^}]*height:min\(var\(--post-studio-sheet-height,170px\),56dvh\)/,
  );
  assert.match(
    html,
    /\.post-studio-sheet-body\{[^}]*background:transparent/,
  );
  assert.match(
    html,
    /\.note-canvas\.post-studio \.note-canvas-workspace\{\s*padding-bottom:0/,
  );
  assert.match(
    html,
    /\.note-canvas-workspace\{[\s\S]*?background:var\(--bg\);overflow:hidden/,
  );
  assert.match(
    html,
    /\.post-studio-sheet-grip\{[\s\S]*?position:absolute[\s\S]*?touch-action:none/,
  );
  assert.match(
    html,
    /\.post-studio-sheet\.is-collapsed \.post-studio-sheet-grip\{display:none\}/,
  );
  assert.match(
    html,
    /\.post-studio-sheet-toggle>svg\{[\s\S]*?border-radius:50%;[\s\S]*?background:var\(--text\);[\s\S]*?color:var\(--panel\)/,
  );
  assert.match(
    html,
    /\.post-studio-section-toggle\[aria-expanded="true"\]\{\s*background:var\(--control-bg\);color:var\(--text\)/,
  );
  assert.match(
    html,
    /\.post-studio-tray\{[^}]*position:static[^}]*border-top:1px solid var\(--line\)/,
  );
  assert.doesNotMatch(html, /id="postStudioToolbar"/);
  assert.doesNotMatch(html, /class="note-canvas-toolbar"/);
  assert.doesNotMatch(html, /id="noteCanvasSourceToggle"/);
  assert.doesNotMatch(html, /class="note-canvas-view-switch"/);
  assert.match(html, /\.note-canvas \.note-canvas-source-pane\{\s*display:none/);
  assert.match(html, /function startPostStudioPanelDrag\(/);
  assert.match(html, /function movePostStudioPanelDrag\(/);
  assert.match(html, /function endPostStudioPanelDrag\(/);
  assert.match(html, /function setPostStudioPanelHeight\(/);
  assert.match(
    html,
    /function postStudioPanelDefaultHeight\(\)\{[\s\S]*?body\.scrollHeight[\s\S]*?content\|\|76/,
  );
  assert.match(
    html,
    /postStudioPanel"\)\.classList\.add\("is-collapsed"\)/,
  );
  assert.match(
    html,
    /function capturePostStudioPanelCaret\(\)\{[\s\S]*?selection\.getRangeAt\(0\)\.cloneRange\(\)/,
  );
  assert.match(
    html,
    /function restorePostStudioPanelCaret\(\)\{[\s\S]*?selection\.addRange\(range\)/,
  );
  assert.match(
    html,
    /setPostStudioPanelOpen\(opening\);[\s\S]*?setTimeout\(restorePostStudioPanelCaret,0\)/,
  );
  assert.match(
    html,
    /\$\("postStudioPanel"\)\.addEventListener\("pointerdown",function\(\)\{\s*var caret=capturePostStudioPanelCaret\(\);[\s\S]*?if\(caret&&!postStudioRangeInsidePortrait\(caret\)\)\{\s*postStudioPanelCaretRange=caret;/,
  );
  assert.match(
    html,
    /postStudioPanelCaretRange=caret;[\s\S]*?restorePostStudioPanelCaret/,
  );
  assert.match(
    html,
    /\$\("postStudioPanel"\)\.addEventListener\("click",function\(event\)\{[\s\S]*?setTimeout\(restorePostStudioPanelCaret,0\)/,
  );
  assert.match(html, /id="postStudioPanelGrip"/);
  assert.match(html, /syncPostStudioPreviewBottomSpace\(\)/);
  assert.match(html, /main\.journal-document::after/);
  assert.match(
    html,
    /frameRect\.bottom-sheetRect\.top[\s\S]*?reserve=Math\.ceil\(overlap\+36\)/,
  );
  assert.match(
    html,
    /visualViewport\.addEventListener\(\s*"resize",\s*function\(\)\{[\s\S]*?syncKeyboardInset\(\);[\s\S]*?syncPostStudioPreviewBottomSpace/,
  );
});

test("lazy-loads timeline images without content-visibility GPU inflation", () => {
  const entryRule = html.match(/\.entry\{[\s\S]*?\}/)?.[0] || "";
  assert.doesNotMatch(
    entryRule,
    /content-visibility|contain-intrinsic-size/,
  );
  assert.match(
    html,
    /loading="lazy" decoding="async"/,
  );
  assert.match(
    html,
    /host\.querySelectorAll\("img"\)[\s\S]*?setAttribute\("loading","lazy"\)[\s\S]*?setAttribute\("decoding","async"\)/,
  );
  assert.match(html, /function initializeTimelineMediaLazyLoad\(/);
  assert.match(html, /data-timeline-src/);
  assert.match(html, /rootMargin:"700px 0px 700px 0px"/);
  assert.match(
    html,
    /timelineMediaObserver=new IntersectionObserver[\s\S]*?removeAttribute\("src"\)/,
  );
  const lazyStart = html.indexOf(
    "function initializeTimelineMediaLazyLoad()",
  );
  const lazyEnd = html.indexOf("\n  function renderTimeline()", lazyStart);
  const lazySource = html.slice(lazyStart, lazyEnd);
  assert.match(lazySource, /image\._timelineUnloadTimer=setTimeout/);
  assert.match(lazySource, /\},1800\)/);
  assert.match(lazySource, /function imageIsNearTimelineViewport\(image\)/);
  assert.match(
    lazySource,
    /document\.addEventListener\(\s*"scroll",[\s\S]*?capture:true,passive:true/,
  );
  assert.match(
    lazySource,
    /timelineMediaRefresh=refreshTimelineMediaVisibility;[\s\S]*?scheduleTimelineMediaRefresh\(\);\s*\}/,
  );
  assert.match(
    lazySource,
    /document\.addEventListener\(\s*"visibilitychange",[\s\S]*?scheduleTimelineMediaRefresh\(\)/,
  );
  assert.match(
    html,
    /document\.documentElement\.scrollTop=target;\s*record\.lastAppliedTop=target;\s*if\(timelineMediaRefresh\)timelineMediaRefresh\(\);/,
  );
  assert.match(
    lazySource,
    /image\.removeAttribute\("loading"\)[\s\S]*?image\.setAttribute\("src",source\)/,
  );
  assert.match(
    lazySource,
    /timelineMediaRefreshTimer=setTimeout\(\s*refreshTimelineMediaVisibility,\s*240/,
  );
  assert.match(
    lazySource,
    /timelineMediaSettledTimer=setTimeout\(\s*refreshTimelineMediaVisibility,\s*800/,
  );
  assert.match(
    html,
    /window\.refreshJournalTimelineMedia=function\(\)\{[\s\S]*?renderedTimelineSignature="";[\s\S]*?renderTimeline\(\)/,
  );
  assert.match(
    html,
    /document\.querySelectorAll\("\[data-attachment\]"\)[\s\S]*?image\.getAttribute\("data-timeline-src"\)\|\|[\s\S]*?image\.getAttribute\("src"\)[\s\S]*?return;[\s\S]*?native\.fetchAttachment\(/,
  );
  assert.doesNotMatch(lazySource, /timelineMediaObserver\.unobserve/);
});

test("keeps uncached timeline photos quietly framed while media is waiting", () => {
  assert.match(
    html,
    /\.image-attachment\.media-waiting\{[\s\S]*?min-height:132px[\s\S]*?--panel-2/,
  );
  assert.match(
    html,
    /\.image-attachment\.media-waiting img\{[\s\S]*?--media-wait-height[\s\S]*?opacity:0/,
  );
  assert.match(html, /!displayUrl\?" media-waiting":""/);
  assert.match(
    html,
    /data-attachment="'\+id\+'" data-media-state="waiting"/,
  );
  assert.match(html, /function setTimelineImageWaiting\(image,waiting\)/);
  assert.match(
    html,
    /owner\._timelineWaitHeight=measured[\s\S]*?--media-wait-height[\s\S]*?classList\.add\("media-waiting"\)/,
  );
  assert.match(
    html,
    /image\.onload=function\(\)\{\s*setTimelineImageWaiting\(image,false\);\s*\}/,
  );
  assert.match(
    html,
    /image\._timelineUnloadTimer=setTimeout\(function\(\)\{[\s\S]*?if\(image\.getAttribute\("data-timeline-lazy"\)!=="loaded"\)return;[\s\S]*?if\(imageIsNearTimelineViewport\(image\)\)return;[\s\S]*?image\.removeAttribute\("src"\)[\s\S]*?setTimelineImageWaiting\(image,true\)[\s\S]*?\},1800\)/,
  );
  assert.match(
    html,
    /if\(inTimeline&&timelineMediaObserver\)[\s\S]*?setTimelineImageWaiting\(image,true\)/,
  );
});

test("does not hide already-decoded timeline photos on scroll refresh", () => {
  const lazyStart = html.indexOf(
    "function initializeTimelineMediaLazyLoad()",
  );
  const lazyEnd = html.indexOf("\n  function renderTimeline()", lazyStart);
  const lazySource = html.slice(lazyStart, lazyEnd);
  const loaderStart = lazySource.indexOf("function loadTimelineMedia(image)");
  const decodedGuard = lazySource.indexOf(
    'image.getAttribute("src")===source',
    loaderStart,
  );
  const waitingHide = lazySource.indexOf(
    "setTimelineImageWaiting(image,true)",
    loaderStart,
  );

  assert.ok(loaderStart >= 0);
  assert.ok(decodedGuard > loaderStart);
  assert.ok(decodedGuard < waitingHide);
  assert.match(
    lazySource.slice(decodedGuard, waitingHide),
    /image\.complete\s*&&\s*image\.naturalWidth>0[\s\S]*?return;/,
  );
});

test("repairs broken timeline images after display and original fallbacks fail", () => {
  assert.match(
    html,
    /data-attachment="'\+id\+'" data-image-alt="'\+escapeHtml\(file\.file_name\)\+'"/,
  );
  assert.match(
    html,
    /image\.getAttribute\("data-media-repair-requested"\)==="1"[\s\S]*?native\.repairJournalAttachment\(/,
  );
  assert.match(
    html,
    /image\.setAttribute\("data-media-state","repairing"\)[\s\S]*?image\.alt="Repairing image…"/,
  );
  assert.match(
    html,
    /var repairedSource=payload\.repaired[\s\S]*?source\+\(source\.indexOf\("\?"\)>=0\?"&":"\?"\)\+"v="\+Date\.now\(\)/,
  );
  assert.match(
    html,
    /document\.querySelectorAll\(\s*"img\[data-attachment\],img\[data-attachment-id\],img\[data-file-id\]"/,
  );
  assert.match(html, /image\.alt="Image unavailable"/);
});

test("does not fail decoded local images when remote lookup is unavailable", () => {
  assert.match(
    activitySource,
    /private fun isPhoneLocalAttachmentId\(id: String\): Boolean[\s\S]*?id\.startsWith\("local-"\)[\s\S]*?id\.startsWith\("draft-"\)/,
  );
  assert.match(
    activitySource,
    /fun fetchAttachment\(id: String\)[\s\S]*?isPhoneLocalAttachmentId\(id\)[\s\S]*?downloadRemoteAttachment/,
  );
  assert.match(
    html,
    /image\.getAttribute\("src"\)&&\s*image\.complete&&\s*image\.naturalWidth>0/,
  );
});

test("recovers legacy draft post attachments into persistent phone files", () => {
  assert.match(activitySource, /scheduleLegacyDraftRecovery\(\)/);
  assert.match(
    activitySource,
    /private fun recoverLegacyDraftAttachments\(\)/,
  );
  assert.match(activitySource, /outbox\.persistEditorAttachments\(/);
  assert.match(activitySource, /localMetadataStore\.setLocalAttachments\(/);
  assert.match(html, /id\.indexOf\("draft-"\)===0\?id\+"\|"\+path/);
});

test("initializes Amap route cards only near the viewport", () => {
  assert.match(html, /var timelineRouteMapObserver = null/);
  assert.match(html, /function initializeTimelineRouteMaps\(/);
  assert.match(
    html,
    /timelineRouteMapObserver=new IntersectionObserver[\s\S]*?rootMargin:"600px 0px 600px 0px"/,
  );
  assert.match(html, /data-route-lazy/);
  const start = html.indexOf("function renderRouteMaps()");
  const end = html.indexOf("\n  function loadFullJournalRoute", start);
  const renderSource = html.slice(start, end);
  assert.match(renderSource, /initializeTimelineRouteMaps\(\)/);
  assert.doesNotMatch(renderSource, /drawRouteMap\(/);
});

test("uses phone-sized image variants before falling back to originals", () => {
  assert.match(
    html,
    /journal-media-objects\\\/\(\?:\[\^\/\]\+\\\/\)\+original/,
  );
  assert.match(html, /"\/display\.jpg"/);
  assert.match(
    html,
    /journal-outbox\\\/\.\+\\\.\(\?:jpe\?g/,
  );
  assert.match(html, /"\.display\.jpg"/);
  assert.match(html, /data-image-fallback/);
  assert.match(html, /function journalAttachmentOriginalSource\(file\)/);
  assert.match(html, /var imageFallback=originalSource&&/);
  assert.match(
    html,
    /document\.addEventListener\("error",[\s\S]*?data-timeline-src",fallback[\s\S]*?setAttribute\("src",fallback\)/,
  );
});

test("keeps websocket and state delivery off the Android main thread", () => {
  assert.match(
    liveClientSource,
    /client\.dispatcher\.executorService\.execute[\s\S]*?current\.cancel\(\)/,
  );
  assert.match(
    liveClientSource,
    /if \(socket === webSocket\)[\s\S]*?socket = null/,
  );
  const stateStart = activitySource.indexOf(
    "private fun deliverState()",
  );
  const stateEnd = activitySource.indexOf(
    "private fun modelProfileCatalogJson()",
    stateStart,
  );
  const stateSource = activitySource.slice(stateStart, stateEnd);
  assert.match(stateSource, /stateDeliveryLock/);
  assert.match(stateSource, /ioExecutor\.execute \{/);
  assert.match(stateSource, /JournalSettings\.load\(this\)/);
  assert.match(stateSource, /emit\("onState", payload\)/);
  assert.doesNotMatch(
    stateSource,
    /private fun deliverState\(\) \{\s*val settings/,
  );
});

test("serializes native WebView event payloads before posting to the main thread", () => {
  const start = activitySource.indexOf("private fun emit(name: String, payload: JSONObject)");
  const end = activitySource.indexOf("\n    private fun emitCommand(", start);
  const source = activitySource.slice(start, end);
  assert.ok(start >= 0);
  assert.ok(end > start);
  assert.match(source, /val quotedPayload = runCatching \{[\s\S]*?JSONObject\.quote\(payload\.toString\(\)\)/);
  assert.match(source, /mainHandler\.post \{[\s\S]*?\$quotedPayload/);
  assert.doesNotMatch(source, /mainHandler\.post \{[\s\S]*?payload\.toString\(\)/);
});

test("migrates legacy page-template galleries to horizontal media", () => {
  assert.match(
    html,
    /figure\[data-media-gallery\],figure\.journal-gallery/,
  );
  assert.match(
    html,
    /resolved\.length===1[\s\S]*?"single"[\s\S]*?supportedLayouts\.indexOf\(requestedLayout\)[\s\S]*?"carousel"/,
  );
});

test("MA errors name the missing target and recovery", () => {
  assert.match(html, /Tap into a paragraph or choose Whole post/);
  assert.match(html, /Select text first/);
  assert.match(html, /The original order was restored/);
  assert.doesNotMatch(html, /Action could not be applied/);
});

test("keeps AI layout work out of MA", () => {
  assert.doesNotMatch(html, /data-studio-action="beautify"/);
  assert.doesNotMatch(html, /postStudioBeautify/);
  assert.match(html, /data-ying-editor-action=/);
});

test("keeps MA in post preview without Code or Split modes", () => {
  assert.doesNotMatch(html, /id="noteCanvasViewPreview"/);
  assert.doesNotMatch(html, /id="noteCanvasViewCode"/);
  assert.doesNotMatch(html, /id="noteCanvasViewSplit"/);
  assert.match(html, /function setNoteCanvasViewMode\(/);
  assert.match(html, /setAttribute\("data-note-view","preview"\)/);
  assert.doesNotMatch(html, /data-note-view="split"/);
  assert.doesNotMatch(html, /function noteCanvasPreviewTargetFromSourceCaret\(/);
});

test("uses one page adapter and keeps Polish open across panes", () => {
  assert.match(html, /function noteCanvasUnifiedPolishAdapter\(/);
  assert.match(html, /kind:"page-document"/);
  assert.match(html, /activePane:"preview"/);
  assert.match(html, /function noteCanvasInsertPagePart\(/);
  assert.match(html, /setTimeout\(noteCanvasRefreshPolishTarget,0\)/);
});

test("renders media type and layout choices from the shared model", () => {
  assert.match(html, /function unifiedPolishMediaMarkup\(/);
  assert.match(html, /data-polish-media="'/);
  assert.match(html, /\["image","Photo"\]/);
  assert.match(html, /data-polish-media-layout="'/);
  assert.match(html, /MEDIA_LAYOUTS\[active\]/);
  assert.match(html, /startUnifiedPageMediaPick\(/);
  assert.match(html, /insertUnifiedPageMediaFiles\(/);
});

test("renders Hermes and template components in the shared drawer", () => {
  assert.match(html, /function unifiedPolishComponentsMarkup\(/);
  assert.match(html, /data-polish-components="'/);
  assert.match(html, /\["app","App"\]/);
  assert.match(html, /\["inline","Inline"\]/);
  assert.match(html, /\["structure","Structure"\]/);
  assert.match(html, /\["template","Template"\]/);
  assert.match(html, /data-polish-category="'/);
  assert.match(html, /unifiedPolishRecommendationMarkup/);
  assert.match(html, /unifiedPolishComponentSearch/);
  assert.match(html, /upsertSnippetCss\(/);
  assert.match(html, /pagePartById\(/);
});

test("opens the component browser on app accessories", () => {
  assert.match(html, /unifiedPolishState\.componentMode="app"/);
  assert.match(html, /unifiedPolishState\.componentCategory="常用"/);
  assert.match(
    html,
    /unifiedPolishState\.componentMode=[\s\S]*?unifiedPolishState\.componentQuery="";/,
  );
  assert.match(html, /unifiedPolishAccessoryContext\(/);
});

test("inserts app accessories through both editors and fills photo notes", () => {
  assert.match(html, /insertAccessory:function\(item\)/);
  assert.match(html, /function insertEditorV2Accessory\(item,file\)/);
  assert.match(html, /function insertUnifiedPageAccessory\(item,file\)/);
  assert.match(html, /pendingAccessory/);
  assert.match(html, /accessory-image/);
  assert.match(html, /APP_ACCESSORY_CSS/);
  assert.match(html, /APP_ACCESSORY_STYLE_KEY/);
  assert.match(html, /data-attachment-id="draft-/);
});

test("offers selection list and drop-cap actions in Polish", () => {
  assert.match(html, /data-polish-transform="'/);
  assert.match(html, /\["list","列表"\]/);
  assert.match(html, /\["dropcap","首字"\]/);
  assert.match(html, /convertSelectionToList/);
  assert.match(html, /applyDropCap/);
  assert.match(html, /noteCanvasConvertSelectionToList/);
  assert.match(html, /noteCanvasApplyDropCap/);
  assert.match(documentCss, /\.xy-dropcap\{/);
});

test("targets page spacing without overflowing the phone", () => {
  assert.match(html, /data-template-metric="'/);
  assert.match(html, /\["pagePad","页面留白",8,28,"px"\]/);
  assert.match(html, /\["headerGap","顶部间距",4,32,"px"\]/);
  assert.match(html, /\["paraGap","段间距",0,20,"px"\]/);
  assert.match(html, /\["bodySize","正文字号",13,19,"px"\]/);
  assert.match(html, /function noteCanvasSetTemplateMetric\(/);
  assert.match(html, /targetKind:target&&target\.classList&&/);
  assert.match(html, /unifiedPolishState\.tab="style"/);
  assert.match(html, /style\.getPropertyValue\(variable\)/);
  assert.match(documentCss, /--xy-page-pad/);
  assert.match(documentCss, /--xy-header-gap/);
  assert.match(documentCss, /--xy-para-gap/);
});

test("loads Daily Leaf and Roadbook into the Ma article template flow", () => {
  assert.match(
    html,
    /journal-littleh-page-templates\.js[\s\S]*journal-app-page-templates\.js[\s\S]*journal-note-canvas\.js/,
  );
  assert.match(html, /"fused-journal",[\s\S]*?"long-journal",[\s\S]*?"travel-story",[\s\S]*?"daily-leaf",[\s\S]*?"roadbook"/);
  assert.match(html, /id:"daily-leaf"/);
  assert.match(html, /id:"roadbook"/);
  assert.match(html, /bestFor:"ordinary daily entries/);
  assert.match(html, /bestFor:"motorcycle, bicycle, walking routes/);
});

test("loads Hermes Moto Tour and Coffee Notes into MA and Ying", () => {
  assert.match(
    html,
    /journal-moto-tour\.js[\s\S]*journal-coffee-notes\.js[\s\S]*journal-app-page-templates\.js/,
  );
  assert.match(html, /\["moto-tour","Moto Tour"\],[\s\S]*?\["coffee-notes","Coffee Notes"\]/);
  assert.match(html, /"sakura-daybook",\s*"moto-tour",\s*"coffee-notes"/);
  assert.match(html, /if\(action==="moto-tour"\)\{/);
  assert.match(html, /if\(action==="coffee-notes"\)\{/);
  assert.match(html, /id:"moto-tour",[\s\S]*?label:"Moto Tour"/);
  assert.match(html, /id:"coffee-notes",[\s\S]*?label:"Coffee Notes"/);
  assert.match(designIntelligenceSource, /"moto-tour":\{/);
  assert.match(designIntelligenceSource, /"coffee-notes":\{/);
  assert.match(html, /snapshot\.templateSkills/);
  assert.match(html, /function targetAllowsModule\(component\)/);
  assert.match(html, /recordYingDesignDecision\("accepted"/);
  assert.match(html, /rememberAdjustment\(/);
  assert.match(
    html,
    /function scheduleNoteCanvasHistory\(\)[\s\S]*?rememberAdjustment\(/,
  );
  assert.match(html, /snapshot\.designPreferredIntent/);
  assert.match(html, /design learning/);
  assert.match(html, /undoLastPreference\(\)/);
  assert.match(html, /forgetDesignPreferences\(\)/);
  assert.match(html, /function noteCanvasRenderedReview\(/);
  assert.match(html, /function noteCanvasReviewCriticalChecks\(/);
  assert.match(html, /var criticalLayoutChecks=/);
  assert.match(html, /排版预览检查未通过/);
  assert.match(html, /component==="ornament"/);
  assert.match(html, /targetSkill\.grammar\.freeMix===true/);
  assert.match(designIntelligenceSource, /var TEMPLATE_SKILL_SPECS=\{/);
  assert.match(designIntelligenceSource, /function evaluateRenderedMetrics\(/);
});

test("delegates page design guides to Design Intelligence profiles", () => {
  assert.match(html, /journal-design-intelligence\.js/);
  assert.match(
    html,
    /XiaoyingDesignIntelligence\.guides\([\s\S]*?editorV2AiAvailablePageTemplates/,
  );
  assert.match(html, /designRecommendations=recommendations/);
  assert.match(html, /designGate=intelligence\.gate\(recommendations\)/);
  assert.match(designIntelligenceSource, /var PROFILES=\{/);
  assert.match(designIntelligenceSource, /function rank\(/);
  assert.match(designIntelligenceSource, /function reviewDocument\(/);
  assert.match(designIntelligenceSource, /function remember\(/);
  assert.match(designIntelligenceSource, /function plainFromPage\(/);
  assert.match(designIntelligenceSource, /function jury\(/);
});

test("compacts legacy Hermes page typography without flattening its layout", () => {
  assert.match(
    documentCss,
    /\.journal-document \.xy-littleh-page:not\(\.app-page\)/,
  );
  assert.match(documentCss, /--xy-hermes-body-size:15px/);
  assert.match(documentCss, /--xy-hermes-leading:1\.68/);
});

test("keeps Style Reset compact and Apply beside the CSS field", () => {
  assert.match(
    html,
    /id="unifiedPolishTarget"[\s\S]*?id="unifiedPolishReset"/,
  );
  assert.match(
    html,
    /unified-polish-css-row[\s\S]*?id="unifiedPolishCss"[\s\S]*?id="unifiedPolishApply"/,
  );
  assert.match(html, /function applyUnifiedPolishCss\(/);
  assert.doesNotMatch(html, /unified-polish-footer/);
});

test("allows the unified Polish drawer to resize within phone bounds", () => {
  assert.match(html, /id="unifiedPolishGrip"/);
  assert.match(html, /function startUnifiedPolishResize\(/);
  assert.match(html, /Math\.min\([\s\S]*?0\.72/);
  assert.match(html, /--unified-polish-height/);
});

test("exposes a compact paired snippet library in Polish", () => {
  assert.match(html, /function renderEditorV2HtmlLibrary/);
  assert.match(html, /function editorV2SnippetModeRow\(mode,label\)/);
  assert.match(
    html,
    /\.editor-v2-snippet-browser\{[^}]*width:min\(100%,344px\)[^}]*margin:0 auto/,
  );
  assert.match(html, /editorV2SnippetModeRow\("inline","Inline"\)/);
  assert.match(html, /editorV2SnippetModeRow\("structure","Structure"\)/);
  assert.match(html, /editorV2SnippetModeRow\("parts","Template parts"\)/);
  assert.match(html, /id="editorV2SnippetCategories"/);
  assert.match(html, /id="editorV2SnippetList"/);
  assert.doesNotMatch(html, /Inline 32|Structure 59/);
});

test("lists and inserts page template components from the HTML library", () => {
  assert.match(html, /function renderEditorV2PageParts\(/);
  assert.match(html, /function insertEditorV2PagePart\(/);
  assert.match(html, /window\.XiaoyingNoteCanvas\.pageParts\(\)/);
  assert.match(
    html,
    /insertHtmlSnippet\(\{[\s\S]*?key:"page-part:"\+part\.id/,
  );
  assert.match(html, /data-page-part="'/);
  assert.match(html, /editor-v2-page-part-preview/);
  assert.match(html, /Template parts/);
});

test("pairs CSS components and keeps their HTML editable", () => {
  assert.match(html, /\["Components","post:components"\]/);
  assert.match(html, /function renderEditorV2CssComponents/);
  assert.match(html, /upsertSnippetCss/);
  assert.match(html, /id="editorV2BlockEditHtml"/);
  assert.match(html, /updateHtmlSnippet\(/);
  assert.match(html, /expandSnippetHtml\(/);
});

test("removes duplicate post reflection actions and task/history actions", () => {
  assert.doesNotMatch(html, /data-text-action="reflect"/);
  assert.doesNotMatch(html, /data-batch-action="reflect"/);
  assert.match(html, /data-text-action="highlight"/);
  assert.doesNotMatch(html, /data-text-action="deeper"/);
  assert.doesNotMatch(html, /data-text-action="task"/);
  assert.doesNotMatch(html, /data-text-action="history"/);
  assert.match(html, /id="reflectionOverlay"/);
  assert.match(html, /data-reflection-scope="note"/);
  assert.match(html, /data-reflection-scope="day"/);
  assert.match(html, /data-reflection-scope="week"/);
  assert.match(html, /data-reflection-scope="selection"/);
  assert.match(html, /function openContextualReflection/);
  assert.match(html, /native\.buildContextualReflection/);
  assert.match(html, /function askYingToGoDeeper/);
  assert.match(html, /submitYingPrompt/);
  assert.match(html, /Highlight/);
  assert.match(html, /Go Deeper/);

  const start = html.indexOf("function openContextualReflection");
  const end = html.indexOf("function renderContextualReflection", start);
  assert.ok(start >= 0 && end > start);
  const body = html.slice(start, end);
  assert.doesNotMatch(body, /submitEditorEntry|native\.send/);
});

test("keeps standalone highlights separate from place attachments", () => {
  assert.match(html, /#textActionGridSecond\{[\s\S]*?repeat\(6,/);
  assert.match(html, />Highlights<\/span>/);
  assert.match(html, /native\.setJournalEntryHighlight\(/);
  assert.match(html, /highlight_selection_text/);
  assert.match(html, /journal-inline-highlight/);
  assert.match(html, /onEntryHighlightUpdated:function\(raw\)/);
  assert.match(
    html,
    /function placeWithSelection\(place\)\{[\s\S]*?var selection=activeTextPlaceRange/,
  );
});

test("looks up local Chinese dictionary entries and in-app references", () => {
  assert.match(html, /data-text-action="dictionary"[\s\S]*?<span>Dic<\/span>/);
  assert.match(html, /id="dictionaryOverlay"/);
  assert.match(html, /id="dictionaryTitle">Dic<\/strong>/);
  assert.match(
    html,
    /\.dictionary-sheet\{[\s\S]*?width:min\(calc\(100% - 24px\),420px\)/,
  );
  assert.match(html, /id="dictionaryQuery"/);
  assert.match(html, /maxlength="40"/);
  assert.match(html, /function openDictionarySheet\(initialTerm\)/);
  assert.match(html, /native\.lookupDictionary\(term,dictionaryRequestId\)/);
  assert.match(html, /onDictionaryLookup:function\(raw\)/);
  assert.match(html, /handleDictionaryLookup\(payload\)/);
  assert.doesNotMatch(html, /data-dictionary-source="wiktionary"/);
  assert.doesNotMatch(html, /Characters, words and idioms/);
  assert.match(html, /data-dictionary-source="wikipedia"/);
  assert.match(html, /data-dictionary-source="baidu"/);
  assert.match(html, /native\.lookupEncyclopedia\(/);
  assert.match(html, /onEncyclopediaLookup:function\(raw\)/);
  assert.match(html, /id="dictionaryEncyclopedia"/);
  assert.match(html, /result\.cached\?"Cached · ":"".*?result\.source/s);
  assert.doesNotMatch(html, /native\.openDictionaryUrl/);
  assert.match(
    html,
    /action==="dictionary"[\s\S]*?openDictionarySheet\([\s\S]*?dictionarySelection\.selectionText/,
  );
  assert.match(activitySource, /fun lookupDictionary\(term: String, requestId: String\)/);
  assert.match(activitySource, /onDictionaryLookup/);
  assert.match(activitySource, /private lateinit var referenceLookup/);
  assert.match(activitySource, /fun lookupEncyclopedia\(/);
  assert.match(activitySource, /onEncyclopediaLookup/);
  assert.doesNotMatch(activitySource, /fun openDictionaryUrl\(/);
});

test("keeps reflection actions in a fixed footer below the scroll body", () => {
  assert.match(html, /id="reflectionBodyScroll"/);
  assert.match(html, /\.journal-sheet\.reflection-sheet\{[^}]*display:flex/s);
  assert.match(html, /\.reflection-body-scroll\{[^}]*overflow-y:auto/s);
  assert.match(html, /\.reflection-actions\{[^}]*position:static/s);
});

test("shows calendar notes separately from the note editor", () => {
  assert.match(html, /id="calendarDatePanel"/);
  assert.match(html, /id="calendarSelectedMeta"/);
  assert.match(html, /function openCalendarNoteEditor\(\)/);
  assert.match(html, /function eventPreviewForDate\(/);
  assert.match(html, /calendar-day-event/);
  assert.match(html, /calendarComposerOpen/);

  const panelStart = html.indexOf('id="calendarDatePanel"');
  const formStart = html.indexOf('id="calendarNoteComposer"');
  const listStart = html.indexOf('id="calendarEventList"');
  assert.ok(panelStart >= 0 && listStart > panelStart && formStart > listStart);
  assert.match(
    html,
    /id="calendarNoteSave"\s+type="button"/
  );
});

test("adds offline lunar year and legal holiday badges", () => {
  assert.match(html, /window\.HolidayUtil\.getHoliday/);
  assert.match(html, /calendar-day-holiday/);
  assert.match(html, /holiday-workday/);
  assert.match(html, /isWork\(\)\?"·班":"·休"/);
  assert.match(html, /lunar\.getYearInGanZhi\(\)/);
  assert.match(html, /lunar\.getJieQi\(\)/);
  assert.doesNotMatch(html, /streak/i);
});

test("adds dated notes inside Calendar without review prompts", () => {
  assert.match(html, /id="calendarNoteComposer"/);
  assert.match(html, /id="calendarNoteInput"/);
  assert.match(html, /id="calendarNoteSave"/);
  assert.match(html, /id="calendarEventList"/);
  assert.match(html, /native\.saveCalendarEvent/);
  assert.match(html, /native\.loadCalendarEvents/);
  assert.match(html, /function focusCalendarNoteInput\(/);
  assert.match(html, /native\.showKeyboard/);
  assert.match(html, /function keepCalendarNoteVisible\(/);
  assert.match(html, /window\.visualViewport\.addEventListener\("resize"/);
  assert.doesNotMatch(html, /native\.sendTextForDate\(/);
  assert.match(
    html,
    /class="review-panel" id="calendarReviewPanel" hidden/,
  );
  assert.match(
    html,
    /\.journal-sheet-overlay\{[\s\S]*?var\(--safe-bottom,0px\)/,
  );
  assert.match(
    html,
    /\.journal-sheet\{[\s\S]*?touch-action:pan-x pan-y/,
  );
  assert.match(
    activitySource,
    /fun showKeyboard\(\)[\s\S]*?showSoftInput\(webView, 0\)/
  );
});

test("keeps one-step Undo for manual Calendar and task writes", () => {
  assert.match(html, /id="calendarUndoBar"/);
  assert.match(html, /id="calendarUndoButton"/);
  assert.match(html, /id="taskUndoBar"/);
  assert.match(html, /id="taskUndoButton"/);
  assert.match(
    html,
    /function undoCalendarMutation\(\)\{[\s\S]*?native\.deleteCalendarEvent[\s\S]*?native\.restoreCalendarEvent/,
  );
  assert.match(
    html,
    /function toggleJournalTask\(key,done\)\{[\s\S]*?taskUndoAction=\{[\s\S]*?native\.setJournalTaskDone\(key,task\.done\)/,
  );
  assert.match(
    html,
    /function undoTaskToggle\(\)\{[\s\S]*?native\.setJournalTaskDone\(action\.key,action\.previousDone===true\)/,
  );
  assert.match(activitySource, /private fun restoreCalendarEvent\(/);
  assert.match(
    activitySource,
    /fun restoreCalendarEvent\(eventJson: String, requestId: String\)/,
  );
});

test("keeps Calendar Add fixed while dragging the sheet", () => {
  assert.match(
    html,
    /class="journal-sheet calendar-sheet" id="calendarSheet"/,
  );
  assert.match(html, /id="calendarSheetDragArea"/);
  assert.match(
    html,
    /class="calendar-sheet-body" id="calendarSheetBody"/,
  );
  assert.match(
    html,
    /id="calendarNoteSave"\s+type="button"[^>]*>Add note</,
  );
  assert.match(html, /function bindCalendarSheetDrag\(\)/);
  assert.match(html, /calendar-sheet\.is-dragging/);
});

test("exports a filtered portable journal archive", () => {
  assert.match(html, /id="exportPortableButton"/);
  assert.match(html, /id="portableExportOverlay"/);
  assert.match(html, /id="portableExportFrom"/);
  assert.match(html, /id="portableExportMedia"/);
  assert.match(html, /native\.exportPortableArchive\(/);
  assert.match(html, /onPortableExport:function\(raw\)/);
  assert.match(html, /JSON, CSV, Markdown and browser-readable HTML/);
  assert.match(
    activitySource,
    /fun exportPortableArchive\(optionsJson: String\)/
  );
  assert.match(
    activitySource,
    /JournalPortableExporter\.filterEntries\(/
  );
});

test("previews and safely imports new portable entries", () => {
  assert.match(html, /id="previewPortableButton"/);
  assert.match(html, /id="previewImportFolderButton"/);
  assert.match(html, /id="portableImportOverlay"/);
  assert.match(html, /id="portableImportConfirm"/);
  assert.match(html, /id="portableImportMode"/);
  assert.match(html, /<option value="skip">Skip<\/option>/);
  assert.match(html, /<option value="replace">Replace<\/option>/);
  assert.match(html, /<option value="copy">Keep both<\/option>/);
  assert.match(html, /native\.previewPortableArchive/);
  assert.match(html, /native\.previewImportFolder/);
  assert.match(html, /native\.confirmPortableImport/);
  assert.match(html, /onPortableImport:function\(raw\)/);
  assert.match(html, /Imported /);
  assert.match(html, / duplicates · /);
  assert.match(html, / media · failed /);
  assert.match(
    html,
    /native\.confirmPortableImport\(\s*portableImportRequestId,\s*\$\("portableImportMode"\)/,
  );
  assert.match(
    activitySource,
    /fun previewPortableArchive\(requestId: String\)/,
  );
  assert.match(
    activitySource,
    /JournalPortableArchiveParser\.materializeAttachments/,
  );
  assert.match(
    activitySource,
    /requestCode == REQUEST_PORTABLE_IMPORT[\s\S]*?phase", "cancelled"/,
  );
  assert.match(
    activitySource,
    /outbox\.enqueue\(/,
  );
  assert.match(
    portableImporterSource,
    /xiaoying-portable-journal-v1/,
  );
  assert.match(portableImporterSource, /duplicateCount/);
  assert.match(portableImporterSource, /markImportedBatch/);
  assert.match(portableImporterSource, /recordRun/);
  assert.match(portableImporterSource, /JournalPortableImportPlanner/);
  assert.match(portableImporterSource, /JournalPortableImportMode/);
  assert.match(portableImporterSource, /localClientIds/);
  assert.match(
    activitySource,
    /fun confirmPortableImport\(\s*requestId: String,\s*mode: String,?\s*\)/,
  );
  assert.match(activitySource, /phase", "progress"/);
  assert.match(activitySource, /importedClientIds/);
  assert.match(portableImporterSource, /Unsafe portable archive path/);
  assert.match(
    externalImporterSource,
    /object JournalExternalImportParser/,
  );
  assert.match(externalImporterSource, /parseJson/);
  assert.match(externalImporterSource, /parseFrontMatter/);
  assert.match(externalImporterSource, /ZipMediaIndex/);
  assert.match(externalImporterSource, /resolveStructuredMedia/);
  assert.match(externalImporterSource, /resolveLinkedMedia/);
  assert.match(externalImporterSource, /export_version/);
  assert.match(externalImporterSource, /content_plain_text/);
  assert.match(externalImporterSource, /content_delta/);
  assert.match(externalImporterSource, /MAX_ZIP_FILES/);
  assert.match(
    activitySource,
    /ACTION_OPEN_DOCUMENT_TREE/,
  );
});

test("mood selection closes competing post actions before opening", () => {
  assert.match(
    html,
    /function openEntryMood\(entryId\)\{[\s\S]*?closeTextActions\(\)[\s\S]*?moodRequestBusy=false/,
  );
  assert.match(
    html,
    /button\.setAttribute\("aria-pressed","true"\)/,
  );
  assert.match(
    html,
    /applyJournalMoodLocally\(targetId,value\);\s*closeEntryMood\(\);\s*native\.setJournalEntryMood/,
  );
  assert.match(
    html,
    /String\(payload\.requestId\|\|""\)!==activeMoodRequestId/,
  );
});

test("uses smooth one-step journal scrolling for responsive swipes", () => {
  assert.match(
    documentCss,
    /\.journal-gallery\[data-media-layout="carousel"\]\{[\s\S]*?scroll-behavior:auto;touch-action:pan-y/,
  );
  assert.match(html, /function animateImageCarousel\(track,target\)/);
  assert.doesNotMatch(
    html,
    /gallery\.scrollTo\(\{\s*left:next\*gallery\.clientWidth,\s*behavior:"smooth"\s*\}\)/,
  );
});

test("adds passive privacy settings with a native-only save path", () => {
  assert.match(html, /id="hideInBackgroundInput"[^>]*type="checkbox"/);
  assert.match(html, /id="blockScreenshotsInput"[^>]*type="checkbox"/);
  assert.match(html, /native\.savePrivacy\(/);
  assert.match(
    activitySource,
    /JournalPrivacyPolicy\.shouldSecureWindow\([\s\S]*?FLAG_SECURE/,
  );
  assert.match(
    activitySource,
    /JournalPrivacyPolicy\.shouldShowCover\([\s\S]*?privacyCover\.visibility/,
  );
});

test("offers one-time verified device pairing without background listeners", () => {
  assert.match(html, /id="peerPairingGroup"/);
  assert.match(html, /id="createPeerPairingOffer"/);
  assert.match(html, /id="peerPairingCodeInput"[^>]*maxlength="6"/);
  assert.match(html, /native\.acceptPeerPairingOffer\(/);
  assert.match(html, /native\.removePeerPairingDevice\(/);
  assert.match(html, /id="peerSyncCounts"/);
  assert.match(html, /id="confirmPeerSyncResult"/);
  assert.match(html, /id="discardPeerSyncResult"/);
  assert.match(html, /id="peerConflictOverlay"/);
  assert.match(html, /data-peer-conflict-version/);
  assert.match(html, /syncRules\.syncResult\(payload\)/);
  assert.match(html, /syncRules\.syncCounts\(sync\)/);
  assert.match(html, /syncRules\.conflictLabel\(conflict\)/);
  assert.match(syncRulesSource, /function syncResult\(payload\)/);
  assert.match(syncRulesSource, /function conflictLabel\(conflict\)/);
  assert.match(
    html,
    /A one-time listener runs only for the active two-minute pairing code/,
  );
  assert.match(activitySource, /fun peerPairingState\(\): String/);
  assert.match(
    activitySource,
    /fun createPeerPairingOffer\(displayName: String\): String/,
  );
  assert.match(
    peerPairingCoordinatorSource,
    /ServerSocket\(\s*0,\s*1,\s*InetAddress\.getByName\("0\.0\.0\.0"\)/,
  );
  assert.match(peerPairingCoordinatorSource, /OFFER_TTL_SECONDS = 120L/);
  assert.match(peerPairingCoordinatorSource, /backgroundListenersEnabled", false/);
  assert.match(peerPairingCoordinatorSource, /runClientSync\(/);
  assert.match(peerPairingCoordinatorSource, /runHostSync\(/);
  assert.match(peerPairingCoordinatorSource, /JournalPeerSecureChannel\.seal/);
  assert.match(peerPairingCoordinatorSource, /receiveMedia\(/);
  assert.match(peerPairingCoordinatorSource, /mediaStaging\.begin/);
  assert.match(
    activitySource,
    /JournalPeerSyncProjection\s*\.timelinePayload\(/,
  );
  assert.match(activitySource, /mediaCache\.store\(/);
});

test("keeps settings compact and draggable without scrolling the timeline", () => {
  assert.doesNotMatch(html, /class="appearance-label">Appearance/);
  assert.match(html, /id="settingsCard"/);
  assert.match(html, /body\.settings-open\{overflow:hidden\}/);
  assert.match(html, /body\.settings-open \.app\{pointer-events:none\}/);
  assert.match(html, /bindSettingsPanelDrag/);
  assert.match(html, /--settings-y/);
});

test("offers Jotsy-style post card layouts in Appearance", () => {
  assert.match(html, /id="appearanceCardStyle"/);
  assert.match(html, /<option value="paper">Paper<\/option>/);
  assert.match(html, /<option value="magazine">Magazine<\/option>/);
  assert.match(html, /cardStyle\.style=this\.value/);
  assert.match(html, /root\.dataset\.cardStyle=card\.style\|\|"flow"/);
  assert.match(html, /html\[data-card-style=paper\] \.entry/);
  assert.match(html, /html\[data-card-style=minimal\] \.entry/);
  assert.match(html, /html\[data-card-style=journal\] \.entry/);
  assert.match(html, /html\[data-card-style=magazine\] \.entry/);
});

test("offers compact in-place settings search with direct reveal", () => {
  assert.match(html, /<script src="journal-settings-search\.js"><\/script>/);
  assert.match(html, /id="settingsSearchInput"/);
  assert.match(html, /id="settingsSearchResults"/);
  assert.match(html, /id="settingsSearchClear"/);
  assert.match(html, /function buildSettingsSearchIndex\(\)/);
  assert.match(html, /engine\.search\(buildSettingsSearchIndex\(\),query\)/);
  assert.match(html, /function revealSettingsSearchEntry\(entry\)/);
  assert.match(html, /target\.closest\("details\.settings-group"\)/);
  assert.match(html, /group\.open=true/);
  assert.match(html, /target\.scrollIntoView\(/);
  assert.match(html, /appearanceBodyFont:\[[\s\S]*?"字体"/);
  assert.match(html, /keywords:extra,/);
  assert.match(html, /element\.matches\("label"\)/);
  assert.match(html, /element\.querySelector\(\s*"input,select,textarea,button"/);
  assert.match(html, /\.settings-searching \.settings-group\{display:none\}/);
  assert.match(html, /\.setup\.settings-searching\{[\s\S]*?place-items:start center/);
  assert.match(html, /padding-top:var\(--settings-search-top,22px\)/);
  assert.match(html, /--settings-search-top",\s*Math\.max\(22,Math\.round\(card\.offsetTop\)\)/);
  assert.match(html, /style\.removeProperty\("--settings-search-top"\)/);
  assert.match(html, /card\.parentElement\.classList\.add\("settings-searching"\)/);
  assert.match(
    html,
    /resetSettingsSearch\(\);\s*\$\("setup"\)\.hidden=!open/,
  );
});

test("lets users hide unused home tools without deleting their data", () => {
  assert.match(html, /id="homeToolsGroup"/);
  assert.match(html, /<summary>Home tools<\/summary>/);
  for (const id of [
    "Mood",
    "Ying",
    "AiChats",
    "Calendar",
    "Capture",
    "Search",
    "Media",
    "Map",
  ]) {
    assert.match(
      html,
      new RegExp(`id="homeTool${id}"[\\s\\S]*?data-home-tool=`),
    );
  }
  assert.match(html, /\[data-home-hidden="true"\]\{display:none !important\}/);
  assert.match(html, /var HOME_TOOL_CONTROLS=\{/);
  assert.match(html, /function applyHomeToolVisibility\(\)/);
  assert.match(html, /button\.setAttribute\("data-home-hidden","true"\)/);
  assert.match(html, /appearanceState\.homeTools=\{/);
  assert.match(html, /scheduleAppearanceSave\(\)/);
  assert.match(html, /appearanceState\.homeTools=appearanceState\.homeTools\|\|/);
});

test("keeps one editing lease and defers background timeline redraws", () => {
  assert.match(html, /<script src="journal-editing-session\.js"><\/script>/);
  assert.match(html, /id="editorV2SessionNotice"/);
  assert.match(html, /function beginEditorV2EditingSession\(\)/);
  assert.match(html, /native\.beginEditingSession\(/);
  assert.match(html, /function endEditorV2EditingSession\(\)/);
  assert.match(html, /native\.endEditingSession\(/);
  assert.match(
    html,
    /editingSessionRegistry\.observeTimeline\(entries\)/,
  );
  assert.match(
    html,
    /editingSessionRegistry\.isActive\(\)[\s\S]*?editingSessionDeferredRender=true/,
  );
  assert.match(html, /Updated elsewhere while you edit\. Your draft is safe/);
  assert.match(
    html,
    /beginEditorV2EditingSession\(\);[\s\S]*?if\(isNew&&editorV2State\.draftFiles\.length\)/,
  );
});

test("inserts embedded mind maps from the rich editor block library", () => {
  assert.match(html, /id="editorV2MindMap"[^>]*>MP</);
  assert.match(html, /\$\("editorV2MindMap"\)\.onclick=async function\(\)/);
  assert.match(
    html,
    /grid-template-columns:repeat\(7,minmax\(0,1fr\)\)/,
  );
  assert.match(
    html,
    /data-editor-context-action="action:mind-map"/,
  );
  assert.match(html, /action==="action:mind-map"/);
  assert.match(html, /\["mind-map","Mind map"\]/);
  assert.match(html, /if\(action\.id==="html:mind-map"\)\{/);
  assert.match(html, /editorV2State\.api\.insertMindMap\(\)/);
  assert.match(
    html,
    /Mind map is available in the rich editor/,
  );
  assert.match(html, /\.sakura-mind-map\{/);
  assert.match(html, /\.sakura-mind-map \.sm-children\{/);
  assert.match(html, /\.sakura-mind-map \.sm-editor\{/);
  assert.match(html, /\.sakura-mind-map \.sm-dock\{/);
  assert.match(html, /\.sakura-mind-map \.sm-node\.sm-selected/);
  assert.match(html, /\.sakura-mind-map \.sm-zoom\{/);
  assert.match(html, /document\.addEventListener\("xy-mind-map-ai"/);
  assert.match(
    html,
    /openYingForEditor\(\{suggestedPrompt:prompt,forcePrompt:true\}\)/,
  );
  assert.match(html, /if\(openOptions\.forcePrompt===true\)/);
  assert.match(html, /用 insert_mind_map 插入/);
  assert.match(html, /使用 expand_mind_map 返回可审阅计划/);
  assert.match(html, /MIND MAP · TOPICS ADDED/);
  assert.match(html, /\.sakura-mind-map \.sm-template-card\.sm-ai-card/);
  assert.match(html, /\.sakura-mind-map \.sm-note\{/);
  assert.match(html, /\.sakura-mind-map \.sm-check\{/);
  assert.match(html, /\.sakura-mind-map \.sm-meta-input/);
  assert.match(html, /document\.addEventListener\("xy-mind-map-export"/);
  assert.match(html, /native\.shareTextDocument\(fileName,mimeType,content\)/);
  assert.match(html, /native\.copyText\(content\)/);
  assert.match(html, /\.sakura-mind-map \.sm-export-actions/);
  assert.match(html, /document\.addEventListener\("xy-mind-map-raster-export"/);
  assert.match(html, /native\.shareRasterDocument\(fileName,mimeType,dataUrl\)/);
  assert.match(html, /Mind map PDF ready/);
  assert.match(html, /document\.addEventListener\("xy-mind-map-import-request"/);
  assert.match(html, /native\.pickMindMapFile\(requestId\)/);
  assert.match(html, /onMindMapImportLoaded:function/);
  assert.match(html, /xy-mind-map-import-result/);
  assert.match(html, /format==="xmind"/);
  assert.match(html, /native\.shareXMindDocument\(fileName,content\)/);
  assert.match(html, /XMind export ready/);
  assert.match(html, /\.sakura-mind-map \.sm-node-image\{/);
  assert.match(html, /\.sakura-mind-map \.sm-node\[data-tone="rose"\]/);
  assert.match(html, /\.sakura-mind-map \.sm-node\.sm-emphasis/);
  assert.match(html, /\.sakura-mind-map \.sm-children\[data-branch-tone="mint"\]/);
  assert.match(html, /\.sakura-mind-map \.sm-tone-button\.sm-active/);
  assert.match(html, /\.sakura-mind-map \.sm-progress\[data-progress="85"\]/);
  assert.match(html, /\.sakura-mind-map \.sm-label-chip\{/);
  assert.match(html, /\.sakura-mind-map \.sm-progress-slider\{/);
  assert.match(html, /\.sm-drag-ghost\{/);
  assert.match(html, /\.sakura-mind-map \.sm-inner\.sm-canvas-layout/);
  assert.match(html, /\.sakura-mind-map \.sm-layout-option\.sm-active/);
  assert.match(html, /\.sakura-mind-map \.sm-node\.sm-drop-before/);
  assert.match(html, /\.sakura-mind-map:fullscreen\{/);
  assert.match(html, /document\.addEventListener\("xy-mind-map-fullscreen-result"/);
  assert.match(html, /\.sakura-mind-map \.sm-review-panel\{/);
  assert.match(html, /document\.addEventListener\("xy-mind-map-review-result"/);
  assert.match(html, /本地结构检查已发现/);
  assert.match(html, /touch-action:pan-y/);
  assert.match(html, /document\.addEventListener\("xy-mind-map-image-request"/);
  assert.match(html, /native\.createMindMapNodeImage\(/);
  assert.match(html, /editorV2State\.pendingMindMapNodeImage=/);
  assert.match(html, /Node image updated/);
  assert.match(activitySource, /private fun pickMindMapFile\(requestId: String\)/);
  assert.match(activitySource, /private fun importMindMapFileFrom\(uri: Uri\)/);
  assert.match(activitySource, /private fun shareXMindDocument\(/);
  assert.match(activitySource, /JournalXMindArchive\.extract\(raw\)/);
  assert.match(activitySource, /private fun createMindMapNodeImageDataUrl\(file: File\)/);
  assert.match(activitySource, /REQUEST_MIND_MAP_IMPORT/);
});

test("offers text voice and photo quick capture", () => {
  assert.match(html, /payload\.command==="photo"[\s\S]*?chooseAttachment\("image"\)/);
  assert.match(widgetLayout, /@\+id\/journalWidgetPhoto/);
  assert.doesNotMatch(widgetLayout, /@\+id\/journalWidgetTemplate/);
  assert.match(widgetProviderSource, /JournalQuickCapture\.PHOTO_ACTION/);
  assert.match(widgetLayout, /@\+id\/journalWidgetMood/);
  assert.match(widgetProviderSource, /JournalQuickCapture\.MOOD_ACTION/);
  assert.match(shortcutsXml, /QUICK_PHOTO/);
});

test("keeps the inline delete confirmation to the action buttons", () => {
  assert.match(
    html,
    /id="textDeleteConfirm"[\s\S]*?<strong>Delete this note\?<\/strong>\s*<div class="text-delete-buttons">/,
  );
  assert.doesNotMatch(
    html,
    /id="textDeleteConfirm"[\s\S]*?<p>It will be removed from this phone and the synced library\.<\/p>/,
  );
});

test("requires explicit current-location confirmation from post actions", () => {
  assert.doesNotMatch(html, /id="currentPlaceButton"/);
  assert.doesNotMatch(html, /id="composerPlaceRow"/);
  assert.doesNotMatch(html, /id="editorV2PlaceRow"/);
  assert.match(html, /id="placeCurrentButton"/);
  assert.match(
    html,
    /action==="place"[\s\S]*?openPlacePicker\(placeEntry,placeQuery,placeSelection\)/,
  );
  assert.doesNotMatch(
    html,
    /setTimeout\(requestPickerCurrentPlace,80\)/,
  );
  assert.match(
    html,
    /\$\("placeCurrentButton"\)\.onclick=requestPickerCurrentPlace/,
  );
  assert.match(html, /activeTextPlaceQuery=String\(placeQuery\|\|""\)\.trim\(\)/);
  assert.match(html, /selectionText:text/);
  assert.match(html, /selectionStart:selectionStart/);
  assert.match(html, /selectionEnd:selectionEnd/);
  assert.match(html, /function requestPickerCurrentPlace\(/);
  assert.match(html, /native\.captureCurrentPlace\(ticket\)/);
  assert.match(html, /currentPlaceTarget="picker"/);
  assert.match(html, /native\.setJournalEntryLocation\(/);
  assert.match(activitySource, /ACCESS_COARSE_LOCATION/);
  assert.match(activitySource, /LocationManagerCompat\.getCurrentLocation/);
  assert.match(activitySource, /Priority\.PRIORITY_HIGH_ACCURACY/);
  assert.match(
    activitySource,
    /JournalLocationCandidateRules\.bestIndex\([\s\S]*?maxAgeMillis = 30_000L/,
  );
  assert.doesNotMatch(
    activitySource,
    /if \(lastKnown != null && now - lastKnown\.time <=/,
  );
  assert.doesNotMatch(activitySource, /24 \* 60 \* 60 \* 1000L/);
  assert.match(activitySource, /parseAmapReverseGeocode/);
});

test("highlights only the confirmed selected range and clears on empty selection", () => {
  assert.match(html, /place_selection_text/);
  assert.match(html, /place_selection_start/);
  assert.match(html, /place_selection_end/);
  assert.match(html, /function placeWithSelection\(/);
  assert.match(html, /clearPlaceForPicker\(placeEntryId\)/);
  assert.match(
    html,
    /function entryTextSelection\(item,textKey,startKey,endKey\)\{[\s\S]*?rawStart==null\|\|[\s\S]*?rawEnd==null/,
  );
  assert.match(
    html,
    /function placeWithSelection\(place\)\{[\s\S]*?var selection=activeTextPlaceRange/,
  );
});

test("keeps the place panel compact and free of placeholder prose", () => {
  assert.match(html, /class="journal-sheet place-sheet"/);
  assert.match(
    html,
    /\.place-sheet\{[\s\S]*?max-height:min\(62dvh,560px\)/,
  );
  assert.match(
    html,
    /\.place-sheet \.journal-sheet-head\{[^}]*margin:0 0 12px/,
  );
  assert.doesNotMatch(
    html,
    /Search a place or use your current location\./,
  );
});

test("keeps the full Write post scrollable", () => {
  assert.match(
    html,
    /\.editor-v2-scroll\{[\s\S]*?overflow:auto[\s\S]*?padding:4px 12px calc\(56px/,
  );
});

test("loads unreferenced attachments into the Write editor", () => {
  assert.match(html, /function editorV2ReferencedAttachmentIds/);
  assert.match(html, /function editorV2AttachmentHtmlForEntry/);
  assert.match(html, /XiaoyingEditorV2\.galleryHtml/);
  assert.match(html, /XiaoyingEditorV2\.mediaCardHtml/);
  assert.match(
    html,
    /html=editorV2AttachmentHtmlForEntry\(\s*entry\?Object\.assign/,
  );
});

test("uses the lighter premium dark palette", () => {
  assert.match(html, /--bg:#1b181b/);
  assert.match(html, /--panel:#242024/);
  assert.match(html, /--text:#f2ece8/);
  assert.doesNotMatch(html, /--bg:#0f0e0d/);
});

test("ships six complete Sakura Style packs", () => {
  assert.match(sakuraStyle, /id:"white-tea"/);
  assert.match(sakuraStyle, /id:"morning-mist"/);
  assert.match(sakuraStyle, /id:"rose-paper"/);
  assert.match(sakuraStyle, /id:"ink-garden"/);
  assert.match(sakuraStyle, /id:"photo-story"/);
  assert.match(sakuraStyle, /id:"quiet-night"/);
  assert.match(sakuraStyle, /function componentCss\(tokens\)/);
  assert.match(sakuraStyle, /localLayout:localLayout/);
  assert.match(
    sakuraStyle,
    /journal-document img,\.journal-document video\{width:100%/,
  );
  assert.doesNotMatch(
    sakuraStyle,
    /width:calc\(100% \+ 32px\)/,
  );
  assert.match(html, /journal-sakura-style\.js/);
});

test("all Sakura Style packs pass post CSS scoping", () => {
  const sandbox = { window: {} };
  runInNewContext(sakuraStyle, sandbox);
  const packs = sandbox.window.XiaoyingSakuraStyle.packs;
  assert.equal(packs.length, 6);
  for (const pack of packs) {
    const scoped = scopeJournalThemeCss(
      pack.css,
      `sakura-${pack.id}`,
    );
    assert.equal(scoped.ok, true, `${pack.id}: ${scoped.error}`);
    assert.match(scoped.css, /data-theme="sakura-/);
  }
});

test("exposes a scoped phone MCP endpoint and draft-only writes", () => {
  assert.match(html, /id="enableMcpAccess"/);
  assert.match(html, /id="copyMcpEndpoint"/);
  assert.match(html, /id="copyMcpToken"/);
  assert.match(html, /native\.getMcpReadStatus\(\)/);
  assert.match(activitySource, /fun enableMcpRead\(\): String/);
  assert.match(activitySource, /fun createMcpClient\(/);
  assert.match(activitySource, /fun setMcpClientTools\(/);
  assert.match(activitySource, /fun rotateMcpClientToken\(/);
  assert.match(activitySource, /fun deleteMcpClient\(/);
  assert.match(html, /id="mcpClientName"/);
  assert.match(html, /id="mcpClientList"/);
  assert.match(html, /id="mcpDraftList"/);
  assert.match(html, /id="agentDraftReviewOverlay"/);
  assert.match(html, /function openAgentDraftReview\(/);
  assert.match(html, /native\.getAgentDraftPreview/);
  assert.match(html, /native\.applyAgentDraft/);
  assert.match(html, /native\.undoAgentDraft/);
  assert.match(html, /native\.discardAgentDraft/);
  assert.match(html, /id="mcpAuditList"/);
  assert.match(html, /native\.setMcpClientEnabled/);
  assert.match(html, /native\.setMcpClientTools/);
  assert.match(mcpAccessStoreSource, /tokenHash/);
  assert.match(mcpAccessStoreSource, /fun recordAudit\(/);
  assert.match(mcpAccessStoreSource, /DRAFT_TOOL_NAMES/);
  assert.match(agentDraftStoreSource, /fun createEdit\(/);
  assert.match(agentDraftStoreSource, /getForClient\(/);
  assert.match(agentDraftStoreSource, /fun peekUndo\(/);
  assert.match(agentDraftStoreSource, /fun markUndone\(/);
  assert.match(activitySource, /fun applyAgentDraft\(/);
  assert.match(activitySource, /fun undoAgentDraft\(/);
  assert.match(activitySource, /fun discardAgentDraft\(/);
  assert.match(mcpServerSource, /xiaoying_create_note_draft/);
  assert.match(mcpServerSource, /xiaoying_create_edit_draft/);
  assert.match(mcpServerSource, /xiaoying_list_agent_drafts/);
  assert.match(mcpServerSource, /xiaoying_read_agent_draft/);
  assert.match(activitySource, /mcpReadStatus\(\)/);
  assert.match(mcpServerSource, /xiaoying_search_notes/);
  assert.match(mcpServerSource, /xiaoying_read_note/);
  assert.match(mcpServerSource, /xiaoying_get_day_context/);
  assert.doesNotMatch(
    mcpServerSource,
    /xiaoying_(?:delete|update|write)_note/,
  );
  assert.doesNotMatch(mcpServerSource, /xiaoying_create_note"/);
});

test("offers journal and isolated agent MCP presets", () => {
  assert.match(html, /id="mcpClientPresets"/);
  assert.match(html, /data-mcp-client-preset="Codex"/);
  assert.match(html, /data-mcp-client-preset="Claude Code"/);
  assert.match(html, /data-mcp-client-preset="Hermes"/);
  assert.match(
    html,
    /data-mcp-client-preset="Agent A Inbox"[\s\S]*?data-mcp-client-scope="agent-inbox"/,
  );
  assert.match(
    html,
    /data-mcp-client-preset="Agent B Inbox"[\s\S]*?data-mcp-client-scope="agent-inbox"/,
  );
  assert.match(
    html,
    /data-mcp-client-preset="Agent C Inbox"[\s\S]*?data-mcp-client-scope="agent-inbox"/,
  );
  assert.match(
    html,
    /var agentTools=\[[\s\S]*?xiaoying_list_agent_tasks[\s\S]*?xiaoying_claim_agent_task[\s\S]*?xiaoying_complete_agent_task[\s\S]*?xiaoying_update_agent_task_progress/,
  );
  assert.match(
    html,
    /scope==="agent-inbox"[\s\S]*?native\.createMcpClient/,
  );
  assert.match(
    html,
    /tool!=="xiaoying_save_conversation"[\s\S]*?native\.createMcpClient\(name,JSON\.stringify\(tools\)\)/,
  );
});

test("pairs remote agents with classified MCP endpoints", () => {
  assert.match(html, /id="mcpEndpointList"/);
  assert.match(html, /id="createMcpPairing"/);
  assert.match(html, /type:"xiaoying-mcp"/);
  assert.match(html, /endpointDetails/);
  assert.match(
    html,
    /mcpPairingInvite\(result,result\.issuedToken\)/,
  );
  assert.match(activitySource, /endpointDetails/);
  assert.match(localServerServiceSource, /endpointDetails/);
  assert.match(localServerServiceSource, /networkEndpoints/);
  assert.match(localServerSource, /fun classifyEndpoint/);
  assert.match(localServerSource, /fun isCarrierInterface/);
  assert.match(localServerSource, /100[\s\S]*?64[\s\S]*?127/);
});

test("opens Ying local drafts without leaving a stuck action", () => {
  const resolveStart = html.indexOf(
    "function resolveYingGeneratedDraft",
  );
  const openStart = html.indexOf(
    "async function openYingGeneratedDraft",
  );
  const openEnd = html.indexOf(
    "\n  function yingTimelineAttachment",
    openStart,
  );
  const resolver = html.slice(resolveStart, openStart);
  const opener = html.slice(openStart, openEnd);

  assert.match(resolver, /native\.getAgentDraftPreview\(draftId\)/);
  assert.match(resolver, /stored\.contentMarkdown/);
  assert.match(opener, /resolveYingGeneratedDraft\(args,agentDraftId\)/);
  assert.match(opener, /closeAgentDrafts\(\)/);
  assert.match(opener, /closeAgentDraftReview\(\)/);
  assert.match(opener, /resetYingStagedDraftButton\(button\)/);
  assert.match(opener, /return true/);
  assert.match(opener, /return false/);
  assert.match(html, /function resetYingStagedDraftButtons\(/);
  assert.match(
    html,
    /function openYing\(context\)\{[\s\S]*?resetYingStagedDraftButtons\(\)/,
  );
});

test("attaches each staged draft to its Ying reply", () => {
  const draftStart = html.indexOf("function renderYingDraftCard");
  const draftEnd = html.indexOf("\n  function renderYingResult", draftStart);
  const draftSource = html.slice(draftStart, draftEnd);
  const turnStart = html.indexOf("function appendYingChatTurn");
  const turnEnd = html.indexOf("\n  function appendYingInline", turnStart);
  const turnSource = html.slice(turnStart, turnEnd);

  assert.ok(draftStart >= 0 && draftEnd > draftStart);
  assert.match(draftSource, /data-ying-staged-action","stage_new_note"/);
  assert.match(draftSource, /data-ying-draft-id/);
  assert.match(draftSource, /openYingGeneratedDraft\(/);
  assert.match(draftSource, /resolved\.draftId/);
  assert.match(
    html,
    /function yingDraftIsOpenable\(item,resolved,body\)/,
  );
  assert.match(html, /item\.created!==true/);
  assert.match(html, /resolved\.draftStatus!=="draft"/);
  assert.match(html, /resolved\.draftKind!=="new"/);
  assert.match(html, /\.length>=8/);
  assert.match(draftSource, /alreadyRendered/);
  assert.match(draftSource, /card\.onclick=function\(event\)/);
  assert.match(draftSource, /open\.click\(\)/);
  assert.match(html, /function renderYingDraftCards\(items,host\)/);
  assert.match(html, /drafts\.forEach\(function\(item\)\{/);
  assert.match(html, /renderYingDraftCards\(stagedItems,result\)/);
  assert.match(
    html,
    /if\(String\(item&&item\.tool\|\|""\)==="stage_new_note"\)return;/,
  );
  assert.match(turnSource, /renderYingDraftCards\(draftItems,turn\)/);
  assert.match(
    html,
    /id="yingDraftsButton"[\s\S]*?aria-label="All drafts"/,
  );
  assert.match(html, /id="agentDraftsTitle">All drafts</);
  assert.match(
    html,
    /String\(draft\.status\|\|""\)==="draft"/,
  );
  assert.match(html, /removeYingDraftCard\(draftId\)/);
  assert.match(html, /removeYingDraftCard\(draft\.id\)/);
});

test("keeps Ying result actions above the composer after resizing", () => {
  const resizeStart = html.indexOf(
    "function setYingPanelSize(size)",
  );
  const resizeEnd = html.indexOf(
    "\n  function updateYingInputHeight",
    resizeStart,
  );
  const resizeSource = html.slice(resizeStart, resizeEnd);

  assert.match(html, /function pinYingOutputToEnd\(force\)/);
  assert.match(resizeSource, /var keepPinned=yingOutputIsNearEnd\(\)/);
  assert.match(resizeSource, /pinYingOutputToEnd\(true\)/);
  assert.match(
    html,
    /yingOutput"\)\.appendChild\(result\);[\s\S]*?pinYingOutputToEnd\(true\)/,
  );
});

test("routes Android shares into a phone-local capture inbox", () => {
  assert.match(html, /id="captureButton"/);
  assert.match(html, /id="captureOverlay"/);
  assert.match(html, /id="captureList"/);
  assert.match(html, /function renderCaptureInbox\(/);
  assert.match(html, /return "Attachment ready"/);
  assert.match(html, /onCaptureInbox:function\(raw\)/);
  assert.match(html, /onCaptureToYing:function\(raw\)/);
  assert.match(html, /native\.openCapture\(/);
  assert.match(html, /native\.askYingCapture\(/);
  assert.match(html, /native\.deleteCapture\(/);
  assert.match(activitySource, /private fun importSharedCapture\(/);
  assert.match(activitySource, /private fun openCapture\(/);
  assert.match(activitySource, /private fun askYingCapture\(/);
  assert.match(activitySource, /private fun deleteCapture\(/);
  assert.match(activitySource, /onCaptureInbox/);
  assert.doesNotMatch(
    activitySource,
    /pendingShareDraft/,
  );
});

test("configures one capability-aware phone model profile layer", () => {
  assert.match(html, /id="modelProfilePresets"/);
  assert.match(html, /id="modelProfilePreset"/);
  assert.match(html, /id="modelProfileBaseUrl"/);
  assert.match(html, /id="modelProfileModel"/);
  assert.match(html, /id="modelProfileProtocol"/);
  assert.match(html, /id="modelProfileProvider"/);
  assert.match(html, /id="modelProfileContextLength"/);
  assert.match(html, /id="modelProfileMaxOutput"/);
  assert.match(html, /id="geminiNanoCard"/);
  assert.match(html, /id="geminiNanoPrepare"/);
  assert.match(html, /id="geminiNanoTest"/);
  assert.match(html, /id="modelTaskRoutes"/);
  assert.match(html, /data-model-task=/);
  assert.match(html, /native\.setModelTaskProfile/);
  assert.match(html, /function renderModelTaskRoutes\(/);
  assert.match(html, /function modelProviderLabel\(/);
  assert.match(html, /result\.failureCode/);
  assert.match(html, /profile\.availabilityCode/);
  assert.match(html, /journal-capability-rules\.js/);
  assert.match(html, /capabilityRules\.tasks/);
  assert.match(html, /function yingModelSupportsCurrentTask\(/);
  assert.match(html, /function yingModelContextLabel\(/);
  assert.match(
    html,
    /\.ying-model-button\{[^}]*min-height:44px/,
  );
  assert.match(
    html,
    /\.ying-circle-button\{[^}]*width:44px;min-width:44px;height:44px/,
  );
  assert.match(html, /id="modelCapabilityStructured"/);
  assert.match(html, /id="modelCapabilityTools"/);
  assert.match(html, /id="modelCapabilityVision"/);
  assert.match(html, /id="modelProfileList"/);
  assert.match(html, /native\.getModelProfileCatalog/);
  assert.match(html, /native\.saveModelProfile/);
  assert.match(html, /native\.setPreferredModelProfile/);
  assert.match(html, /native\.clearModelProfileCredential/);
  assert.match(html, /native\.deleteModelProfile/);
  assert.match(html, /yingModelCatalog\.filter/);
  assert.match(html, /structured_output/);
  assert.doesNotMatch(html, /id="deepSeekKeyInput"/);
  assert.doesNotMatch(html, /id="miniMaxKeyInput"/);
  assert.match(activitySource, /fun getModelProfileCatalog\(\)/);
  assert.match(activitySource, /fun getGeminiNanoStatus\(\)/);
  assert.match(activitySource, /fun prepareGeminiNano\(/);
  assert.match(activitySource, /fun testGeminiNano\(/);
  assert.match(activitySource, /fun setModelTaskProfile\(/);
  assert.match(activitySource, /JournalAiTask\.EDITOR/);
  assert.match(activitySource, /JournalAiTask\.SUMMARY/);
  assert.match(activitySource, /JournalAiTask\.DOCUMENT/);
  assert.match(activitySource, /JournalAiTask\.IMAGE/);
  assert.match(activitySource, /localModel = geminiNanoProvider/);
  assert.match(geminiNanoSource, /class GeminiNanoProvider/);
  assert.match(geminiNanoSource, /Generation\.getClient\(\)/);
  assert.match(geminiNanoSource, /FeatureStatus\.DOWNLOADABLE/);
  assert.match(geminiNanoSource, /model\.download\(\)/);
  assert.match(geminiNanoSource, /model\.generateContent\(request\)/);
  assert.match(activitySource, /fun saveModelProfile\(/);
  assert.match(activitySource, /fun setPreferredModelProfile\(/);
  assert.match(modelProfilesSource, /class JournalModelProfileStore/);
  assert.match(modelProfilesSource, /object JournalModelPresetCatalog/);
  assert.match(modelProfilesSource, /JournalModelCapability/);
  assert.match(settingsSource, /enum class JournalAiTask/);
  assert.match(settingsSource, /YING_VISION/);
  assert.match(settingsSource, /TOOL_CALLING/);
  assert.match(settingsSource, /modelTaskRoutes/);
  assert.match(settingsSource, /setTaskModelProfile/);
  assert.match(modelProfilesSource, /JournalModelProtocol/);
  assert.match(modelProfilesSource, /JournalModelProvider/);
  assert.match(modelProfilesSource, /openai_compatible/);
  assert.match(modelProfilesSource, /OPENAI_RESPONSES/);
  assert.match(modelProfilesSource, /ANTHROPIC_MESSAGES/);
  assert.match(modelProfilesSource, /GEMINI_GENERATE_CONTENT/);
  assert.match(modelApiClientSource, /object YingModelProtocolAdapter/);
  assert.match(modelApiClientSource, /class YingModelApiClient/);
  assert.match(modelApiClientSource, /call\.enqueue/);
  assert.match(onlineAiRoutingSource, /requiredCapabilities/);
  assert.match(onlineAiRoutingSource, /supports\(requiredCapabilities\)/);
  assert.doesNotMatch(
    modelProfilesSource,
    /\.put\("apiKey",\s*apiKey\)/,
  );
});

test("keeps external AI conversations in a separate phone archive", () => {
  assert.match(html, /id="aiChatsButton"/);
  assert.match(html, /id="aiChatsOverlay"/);
  assert.match(html, /id="aiChatsList"/);
  assert.match(html, /id="aiChatDetail"/);
  assert.match(html, /function renderAiChatList\(/);
  assert.match(html, /function openAiChatDetail\(/);
  assert.match(html, /native\.listAiConversations/);
  assert.match(html, /native\.readAiConversation/);
  assert.match(html, /native\.deleteAiConversation/);
  assert.match(mcpServerSource, /xiaoying_save_conversation/);
  assert.match(mcpServerSource, /timelineChanged/);
  assert.match(mcpAccessStoreSource, /ARCHIVE_TOOL_NAMES/);
  assert.match(activitySource, /fun listAiConversations\(\)/);
  assert.match(activitySource, /fun readAiConversation\(/);
  assert.match(activitySource, /fun deleteAiConversation\(/);
});

test("searches and exports saved Ying conversations", () => {
  assert.match(html, /id="yingSearchButton"/);
  assert.match(html, /id="yingSearchPanel"/);
  assert.match(html, /id="yingSearchInput"/);
  assert.match(
    html,
    /id="yingSearchInput"[\s\S]*?aria-label="Search chats and agent tasks"/,
  );
  assert.match(html, /id="yingSearchResults"/);
  assert.match(html, /id="yingExportButton"/);
  assert.match(html, /function searchYingHistory\(/);
  assert.match(html, /native\.searchYingSessions/);
  assert.match(html, /native\.shareYingSession/);
  assert.match(activitySource, /fun searchYingSessions\(query: String\)/);
  assert.match(activitySource, /fun shareYingSession\(sessionId: String\)/);
});

test("shows one Ying workspace for chats and agent tasks", () => {
  assert.match(html, /id="yingWorkspaceCounts"/);
  assert.match(html, /data-ying-workspace-filter="chats"/);
  assert.match(html, /data-ying-workspace-filter="telegram"/);
  assert.match(html, /data-ying-workspace-filter="agents"/);
  assert.doesNotMatch(html, /data-ying-workspace-filter="all"/);
  assert.doesNotMatch(html, /data-ying-workspace-filter="review"/);
  assert.match(html, /id="yingAgentsAttentionCount" hidden/);
  assert.match(html, /var yingWorkspaceFilter = "chats"/);
  assert.match(html, /data-ying-agent-attention="0"/);
  assert.match(html, /data-ying-agent-attention="1"/);
  assert.match(html, /function loadYingWorkspace\(/);
  assert.match(html, /native\.getYingUnifiedCenter\(\)/);
  assert.match(html, /function renderYingWorkspace\(/);
  assert.match(html, /data-ying-workspace-task/);
  assert.match(html, /native\.loadYingAgentTask\(taskId\)/);
  assert.match(html, /function toggleYingWorkspaceTask\(/);
  assert.match(html, /sessionScope:telegram/);
  assert.match(html, /openYingForTimelinePost\(item\.entryId,sessionId\)/);
  assert.match(activitySource, /fun getYingUnifiedCenter\(\): String/);
  assert.match(activitySource, /fun loadYingAgentTask\(taskId: String\): String/);
  assert.match(activitySource, /YingUnifiedCenter\.snapshot\(/);
});

test("keeps Ying Insight one tap away and prepares a read-only journal prompt", () => {
  assert.match(
    html,
    /id="yingInsightButton"[\s\S]*?aria-label="Ying Insight"[\s\S]*?<span>Insight<\/span>/
  );
  assert.match(html, /var YING_INSIGHT_PROMPT =/);
  assert.match(html, /最近30天的小樱随记/);
  assert.match(html, /用日期回指原帖/);
  assert.match(html, /不要另列 sources/);
  assert.match(html, /不要修改帖子、模板或设置/);
  assert.match(html, /var YING_INSIGHT_TASK_MODE = "journal-insight"/);
  assert.match(html, /var yingInsightPending = false/);
  assert.match(html, /function openYingInsight\(\)\{/);
  assert.match(
    html,
    /function openYingInsight\(\)\{[\s\S]*?openYing\(\{page:"timeline",sessionScope:"journal-insight"\}\);[\s\S]*?yingInsightPending=true;[\s\S]*?\$\("yingPrompt"\)\.value=YING_INSIGHT_PROMPT;[\s\S]*?\$\("yingPrompt"\)\.focus\(\)/
  );
  assert.match(html, /\$\("yingInsightButton"\)\.onclick=openYingInsight;/);
});

test("grounds Ying Insight in a local thirty-day evidence pack", () => {
  assert.match(
    html,
    /function openYing\(context\)\{\s*yingInsightPending=false;/
  );
  assert.match(
    html,
    /var requestedInsight=yingInsightPending;\s*yingInsightPending=false;/
  );
  assert.match(
    html,
    /if\(requestedInsight\)\{\s*runRequest\.taskMode=YING_INSIGHT_TASK_MODE;\s*\}/
  );
  assert.match(
    yingContextAssemblerSource,
    /val insightMode = taskMode == YingInsightContext\.TASK_MODE/
  );
  assert.match(
    yingContextAssemblerSource,
    /postScope != "current-post" &&\s*!insightMode/
  );
  assert.match(
    yingContextAssemblerSource,
    /YingInsightContext\.build\(payload, now\)/
  );
  assert.match(
    yingContextAssemblerSource,
    /context\.put\("retrievalMode", "insight-window"\)/
  );
  assert.match(yingInsightContextSource, /const val WINDOW_DAYS = 30/);
  assert.match(yingInsightContextSource, /private const val MAX_ENTRIES = 24/);
  assert.match(yingInsightContextSource, /"sampled-evenly"/);
  assert.match(yingInsightContextSource, /\.put\(\s*"activeDays"/);
  assert.match(yingInsightContextSource, /\.put\("periods"/);
  assert.match(yingInsightContextSource, /\.put\("entries"/);
  assert.match(yingInsightContextSource, /YingContextBudget\.fitPrefix/);
  assert.match(yingCoordinatorSource, /val readOnlyRun = remoteReadOnly \|\| insightMode/);
  assert.match(
    yingCoordinatorSource,
    /"Journal Insight runs are read-only\. "/
  );
  assert.match(yingCoordinatorSource, /!postScoped && !insightMode/);
  assert.match(
    yingCoordinatorSource,
    /check\(!readOnlyRun\)/
  );
  assert.match(
    yingAgentLoopSource,
    /private fun journalInsightRuntimeDirective\(/
  );
  assert.match(yingAgentLoopSource, /!toolExecuted &&\s*!insightRun/);
  assert.match(
    yingAgentLoopSource,
    /date references from the pack/
  );
  assert.match(
    yingAgentLoopSource,
    /answer directly without tool calls/
  );
  assert.match(
    yingAgentLoopSource,
    /Do not add a separate\s+Sources section/
  );
});

test("keeps Insight read-only mode isolated from normal and editor Ying", () => {
  const editorStart = html.indexOf("function openYingForEditor");
  const editorEnd = html.indexOf("function planEditorV2AiCommand", editorStart);
  const editorOpen = html.slice(editorStart, editorEnd);
  assert.ok(editorStart >= 0 && editorEnd > editorStart);
  assert.match(editorOpen, /page:"editor"/);
  assert.match(editorOpen, /sessionScope:"post:"\+postScopeId/);
  assert.match(editorOpen, /postScope:"current-post"/);
  assert.match(editorOpen, /editorSnapshot:snapshot/);
  assert.match(editorOpen, /yiLayout:openOptions\.yiLayout/);
  assert.doesNotMatch(editorOpen, /taskMode|journal-insight/);
  assert.match(
    html,
    /function openYing\(context\)\{\s*yingInsightPending=false;/
  );
  assert.match(
    html,
    /if\(requestedInsight\)\{\s*runRequest\.taskMode=YING_INSIGHT_TASK_MODE;\s*\}/
  );
  assert.match(
    html,
    /function planEditorV2AiCommand\(\)\{[\s\S]*?native\.planJournalEdit\(/
  );
  assert.match(
    yingCoordinatorSource,
    /val readOnlyRun = remoteReadOnly \|\| insightMode/
  );
  assert.match(
    yingAgentLoopSource,
    /editorRuntimeDirective\(context\),\s*journalInsightRuntimeDirective\(context\)/
  );
  assert.match(
    yingAgentLoopSource,
    /!toolExecuted &&\s*!insightRun &&\s*\(\s*promptRequiresToolExecution\(prompt\) \|\|\s*shouldStageEditorPlan\s*\)/
  );
  assert.match(
    yingAgentLoopSource,
    /private fun editorRuntimeDirective\(context: JSONObject\)[\s\S]*?call stage_editor_plan with the/
  );
  assert.match(
    activitySource,
    /private fun planJournalEdit\([\s\S]*?private fun planJournalLayout\(/
  );
});

test("keeps uncommon Workspace chrome out of the header and search on demand", () => {
  const headerStart = html.indexOf('id="yingHead"');
  const panelStart = html.indexOf('id="yingSearchPanel"');
  const header = html.slice(headerStart, panelStart);
  assert.match(header, /id="yingInsightButton"/);
  assert.match(header, /id="yingSearchButton"/);
  assert.match(header, /id="yingProfileButton"/);
  assert.doesNotMatch(header, /id="yingExportButton"/);
  assert.doesNotMatch(header, /id="yingDraftsButton"/);
  assert.match(html, /id="yingExportButton"[\s\S]*?id="yingDraftsButton"/);
  assert.match(
    html,
    /function openYingSearch\(\)\{[\s\S]*?yingWorkspaceFilter="chats";\s*yingAgentAttentionOnly=false;[\s\S]*?\$\("yingWorkspaceDiagnose"\)\.hidden=true;[\s\S]*?renderYingRecentSessions\(\);\s*clearInterval\(yingWorkspaceRefreshTimer\);[\s\S]*?\},10000\);/
  );
  assert.doesNotMatch(
    html,
    /function openYingSearch\(\)\{[\s\S]*?\$\("yingSearchInput"\)\.focus\(\)/
  );
});

test("controls retry reassign and cancel from an agent task", () => {
  assert.match(html, /native\.controlYingAgentTask\(/);
  assert.match(
    html,
    /yingWorkspaceTaskActionButton\(\s*taskId,"retry"/,
  );
  assert.match(
    html,
    /yingWorkspaceTaskActionButton\(\s*taskId,"cancel","Cancel",true/,
  );
  assert.match(html, /data-ying-task-action="reassign"/);
  assert.match(html, /Attempt "\+attempt/);
  assert.match(html, /Task cancelled\. Retry is still available\./);
  assert.match(activitySource, /fun controlYingAgentTask\(/);
  assert.match(activitySource, /\.retry\(taskId\)/);
  assert.match(activitySource, /\.reassign\(taskId, agent\)/);
  assert.match(activitySource, /\.cancel\(taskId\)/);
  assert.match(activitySource, /"approve" ->/);
  assert.match(html, /yingWorkspaceTaskActionButton\(\s*taskId,"approve","Approve"/);
  assert.match(html, /item\.ledgerStatus/);
  assert.match(html, /full\.deliveryState/);
  assert.match(unifiedCenterSource, /put\("attentionTasks"/);
  assert.match(unifiedCenterSource, /"attemptHistory",\s*arrayCopy/);
  assert.match(unifiedCenterSource, /YingTelegramAgentCatalog\.asJson/);
});

test("accepts Telegram media and returns generated files", () => {
  assert.match(telegramClientSource, /data class YingTelegramAttachment/);
  assert.match(
    telegramClientSource,
    /val attachments: List<YingTelegramAttachment> = emptyList\(\)/,
  );
  assert.match(telegramClientSource, /optJSONArray\("photo"\)/);
  assert.match(telegramClientSource, /optJSONObject\("document"\)/);
  assert.match(telegramClientSource, /optJSONObject\("voice"\)/);
  assert.match(telegramClientSource, /fun downloadAttachment\(/);
  assert.match(telegramClientSource, /fun sendDocument\(/);
  assert.match(telegramServiceSource, /private fun downloadAttachments\(/);
  assert.match(telegramServiceSource, /MAX_INBOUND_BYTES/);
  assert.match(telegramServiceSource, /client\.downloadAttachment\(/);
  assert.match(
    telegramServiceSource,
    /client\.sendDocument\(file,\s*chatId\s*=/,
  );
  assert.match(telegramServiceSource, /Send text, photos, voice notes or files/);
  assert.match(telegramArtifactsSource, /YingTelegramArtifactCollector/);
  assert.match(telegramArtifactsSource, /artifactPath/);
  assert.match(telegramArtifactsSource, /canonicalFile/);
  assert.match(
    activitySource,
    /JournalAudioTranscoder[\s\S]*?\.toPcm16Wave/,
  );
  assert.match(activitySource, /textSource = "voice-transcript"/);
});

test("keeps Telegram approvals owner-bound and auditable", () => {
  assert.match(telegramServiceSource, /credentials\.bindOwner\(/);
  assert.match(telegramServiceSource, /YingTelegramControlCommandParser\.parse/);
  assert.match(telegramServiceSource, /Only the Telegram owner/);
  assert.match(telegramServiceSource, /\/approve ID/);
  assert.match(telegramServiceSource, /controls\.recordTerminal/);
  assert.match(telegramServiceSource, /YingTelegramRuntime\.control/);
  assert.match(activitySource, /YingTelegramControlHandler/);
  assert.match(activitySource, /attachControl\(/);
});

test("cancels, retries and reports progress for Telegram runs", () => {
  assert.match(telegramServiceSource, /command == "\/cancel"/);
  assert.match(telegramServiceSource, /command == "\/retry"/);
  assert.match(telegramServiceSource, /command == "\/task"/);
  assert.match(telegramServiceSource, /function formatTaskDetail|private fun formatTaskDetail/);
  assert.match(telegramServiceSource, /maybeNotifyTaskWatchdog/);
  assert.match(telegramServiceSource, /NO PROGRESS/);
  assert.match(telegramServiceSource, /YingTelegramRuntime\.cancel\(/);
  assert.match(telegramServiceSource, /fun submitRequest/);
  assert.match(telegramServiceSource, /fun maybeSendProgress/);
  assert.match(telegramServiceSource, /PROGRESS_INTERVAL_MS/);
  assert.match(telegramServiceSource, /retries\.save\(request\)/);
  assert.match(telegramServiceSource, /retries\.load\(\)/);
  assert.match(telegramServiceSource, /Use \/retry/);
  assert.match(activitySource, /attachCanceller\(/);
});

test("returns delegated Agent files through phone MCP", () => {
  assert.match(mcpServerSource, /artifactBase64/);
  assert.match(mcpServerSource, /artifactName/);
  assert.match(mcpServerSource, /MAX_AGENT_ARTIFACT_BYTES/);
  assert.match(mcpServerSource, /agentArtifactWriter/);
  assert.match(telegramServiceSource, /delegationArtifactPath/);
  assert.match(telegramServiceSource, /sendDelegatedArtifact/);
});

test("shows worker heartbeats and discovers the phone endpoint", () => {
  assert.match(html, /id="yingWorkerStatus"/);
  assert.match(html, /function renderYingWorkerStatus\(/);
  assert.match(html, /function yingAgentQualityLabel\(/);
  assert.match(html, /yingWorkspaceAgentMetrics/);
  assert.match(html, /Connection error/);
  assert.match(html, /No recent MCP heartbeat/);
  assert.match(html, /Connected · no task poll/);
  assert.match(html, /claim_overdue:"Not claimed"/);
  assert.match(html, /Not claimed · /);
  assert.match(html, /item\.claimOverdue===true/);
  assert.match(html, /progress_stalled:"No progress"/);
  assert.match(html, /No progress · /);
  assert.match(html, /item\.progressOverdue===true/);
  assert.match(html, /full\.progressHistory/);
  assert.match(html, /xiaoying_update_agent_task_progress/);
  assert.doesNotMatch(html, /" MCP · "/);
  assert.match(html, /worker\.taskPolling===true/);
  assert.match(html, /MCP heartbeat only · Telegram delivery is separate/);
  assert.match(html, /worker\.online===true/);
  assert.match(html, /yingWorkspaceRefreshTimer=setInterval/);
  assert.match(html, /clearInterval\(yingWorkspaceRefreshTimer\)/);
  assert.match(activitySource, /YingAgentWorkerStatusStore/);
  assert.match(activitySource, /yingAgentWorkerStatuses/);
  assert.match(workerStatusSource, /fun heartbeat\(/);
  assert.match(workerStatusSource, /ONLINE_TTL_MS/);
  assert.match(qualityRouterSource, /object YingAgentQualityRouter/);
  assert.match(qualityRouterSource, /successRate \* 50\.0/);
  assert.match(activitySource, /agentMetrics = YingAgentQualityRouter\.metrics/);
  assert.match(localServerServiceSource, /JournalLocalDiscoveryBeacon/);
  assert.match(discoveryBeaconSource, /255\.255\.255\.255/);
  assert.match(localServerSource, /recordProgress\(taskId, clientId\)/);
});

test("offers one-click Telegram and Agent diagnostics", () => {
  assert.match(html, /id="yingWorkspaceDiagnose"/);
  assert.match(html, /id="yingWorkspaceDiagnosis"/);
  assert.match(html, /function runYingWorkspaceDiagnosis\(/);
  assert.match(html, /native\.testTelegramConnection/);
  assert.match(html, /candidateChatAvailable/);
  assert.match(html, /updateOffset/);
  assert.match(html, /Owner pairing/);
  assert.match(html, /Telegram polling/);
  assert.match(html, /Agent workers/);
  assert.match(html, /Task queue/);
  assert.match(html, /telegramDiagnose\.textContent="Diagnose"/);
  assert.match(activitySource, /put\(\s*"candidateChatAvailable"/);
  assert.match(activitySource, /put\("updateOffset"/);
});

test("lists, runs, edits and deletes reusable Agent workflows", () => {
  assert.match(html, /id="yingWorkflowPanel"/);
  assert.match(html, /id="yingWorkflowList"/);
  assert.match(html, /function renderYingWorkflows\(/);
  assert.match(html, /native\.runYingWorkflow\(/);
  assert.match(html, /native\.deleteYingWorkflow\(/);
  assert.match(html, /workflow_save/);
  assert.ok(
    html.indexOf('id="yingSearchInput"') <
    html.indexOf('id="yingWorkflowPanel"'),
  );
  assert.match(
    html,
    /\.ying-search-panel\{[^}]*flex:1[^}]*overflow:auto/,
  );
  assert.match(activitySource, /fun runYingWorkflow\(/);
  assert.match(activitySource, /fun deleteYingWorkflow\(/);
  assert.match(workflowStoreSource, /class YingWorkflowStore/);
  assert.match(workflowStoreSource, /Research → Write → Review/);
  assert.match(telegramToolsSource, /"workflow_run"/);
  assert.match(telegramToolsSource, /"workflow_save"/);
});

test("hides the Ying composer while conversation search is open", () => {
  const start = html.indexOf("function openYingSearch");
  const end = html.indexOf("\n  function openYingSearchResult", start);
  const source = html.slice(start, end);
  const closeStart = html.indexOf("function closeYingSearch");
  const closeEnd = html.indexOf("\n  function renderYingRecentSessions", closeStart);
  const closeSource = html.slice(closeStart, closeEnd);

  assert.match(source, /\$\("yingChatView"\)\.hidden=true/);
  assert.match(closeSource, /\$\("yingChatView"\)\.hidden=false/);
});

test("keeps related memories quiet, dismissible and card-sized", () => {
  assert.match(html, /data-related-entry=/);
  assert.match(html, /role="group"/);
  assert.match(html, /role="list"/);
  assert.match(html, /role="listitem"/);
  assert.match(html, /items\.slice\(0,3\)/);
  assert.match(html, /data-related-dismiss=/);
  assert.match(html, /aria-label="Hide this related memory"/);
  assert.match(html, /Relevant post/);
  assert.match(html, /flex:0 0 100%;width:100%/);
  assert.doesNotMatch(html, /flex:0 0 100vw/);
  assert.match(html, /width:min\(84%,320px\)/);
  assert.match(html, /text-transform:none/);
  assert.match(html, /backdrop-filter:blur\(10px\)/);
  assert.match(html, /scroll-snap-stop:always/);
  assert.match(html, /function syncRelatedMemoryPager\(/);
  assert.match(html, /entry-related-pager/);
  assert.doesNotMatch(html, /class="entry-related-page"/);
  assert.match(html, /journal-related-memory-rules\.js/);
  assert.match(html, /relatedMemoryShown/);
  assert.match(html, /Object\.keys\(relatedMemorySurfaceEntries\)\.length>=3/);
  assert.match(html, /latestByDate\[String\(item\.local_date\|\|""\)\]\?\.id/);
  assert.match(html, /entry\.target\.matches\("\[data-related-entry\]"\)/);
  assert.match(
    html,
    /node\.closest\("\.entry\[data-entry-id\]"\)\|\|node/,
  );
});

test("exposes one global AI switch without removing local actions", () => {
  assert.match(html, /id="journalAiEnabled"/);
  assert.match(html, /native\.getJournalAiEnabled/);
  assert.match(html, /native\.setJournalAiEnabled/);
  assert.match(html, /local reminders, tasks and actions still work/);
});

test("video imports share the composer attachment policy", () => {
  assert.match(
    activitySource,
    /JournalComposerPolicy\.attachmentLimitBytes\(mime\)/,
  );
  assert.match(
    activitySource,
    /JournalComposerPolicy\.attachmentRejection\(/,
  );
});

test("does not start Telegram foreground service during activity creation", () => {
  const onCreate = activitySource.slice(
    activitySource.indexOf("override fun onCreate"),
    activitySource.indexOf("override fun onNewIntent"),
  );
  const onResume = activitySource.slice(
    activitySource.indexOf("override fun onResume"),
    activitySource.indexOf("override fun onPause"),
  );

  assert.doesNotMatch(onCreate, /YingTelegramService\.start\(this\)/);
  assert.match(onResume, /YingTelegramService\.start\(this\)/);
});

test("opens videos in the system photo picker before legacy gallery", () => {
  const systemVideoStart = activitySource.indexOf(
    'if (type == "video" && Build.VERSION.SDK_INT >= 33)',
  );
  const legacyVideoStart = activitySource.indexOf(
    'if (type == "video")',
    systemVideoStart + 1,
  );

  assert.ok(systemVideoStart >= 0);
  assert.ok(legacyVideoStart > systemVideoStart);
  assert.match(
    activitySource.slice(systemVideoStart, legacyVideoStart),
    /MediaStore\.ACTION_PICK_IMAGES/,
  );
  assert.match(
    activitySource.slice(systemVideoStart, legacyVideoStart),
    /this\.type = "video\/\*"/,
  );
});

test("allows selecting multiple videos from the system photo picker", () => {
  const systemVideoStart = activitySource.indexOf(
    'if (type == "video" && Build.VERSION.SDK_INT >= 33)',
  );
  const legacyVideoStart = activitySource.indexOf(
    'if (type == "video")',
    systemVideoStart + 1,
  );
  const picker = activitySource.slice(systemVideoStart, legacyVideoStart);

  assert.match(picker, /Intent\.EXTRA_ALLOW_MULTIPLE/);
  assert.match(picker, /MediaStore\.EXTRA_PICK_IMAGES_MAX/);
  assert.match(picker, /JournalComposerPolicy\.MAX_VIDEO_SELECTION/);
});

test("groups multiple journal videos into one seamless carousel", () => {
  assert.match(html, /function videoCarouselMarkup/);
  assert.match(html, /data-video-carousel/);
  assert.match(html, /videoCarouselMarkup\(videos,item\)/);
  assert.match(html, /videos\.length>1/);
  assert.match(html, /video-carousel-slide/);
  assert.match(html, /video-carousel-page/);
});

test("keeps one journal video in the singular full-width frame", () => {
  assert.match(
    html,
    /videos\.length===1[\s\S]*single-video-frame/,
  );
});

test("initializes both image and video carousel swipes", () => {
  assert.match(
    html,
    /querySelectorAll\(\s*"\[data-image-carousel\],\[data-video-carousel\]"/,
  );
});

test("loads ungrouped entry videos into one Write gallery", () => {
  const start = html.indexOf("function editorV2AttachmentHtmlForEntry");
  const end = html.indexOf("function mixedEditorExistingAttachments");
  const block = html.slice(start, end);

  assert.ok(start >= 0);
  assert.ok(end > start);
  assert.match(block, /var videos=\[\]/);
  assert.match(block, /videos\.length>1\?"carousel":"single"/);
  assert.match(block, /items:videos/);
});

test("swipes gallery videos as slides in Write and rendered posts", () => {
  assert.match(
    html,
    /function moveJournalGallery[\s\S]*?querySelectorAll\("\.journal-gallery-slide"\)/,
  );
  assert.match(
    html,
    /document\.addEventListener\("touchstart",function\(event\)\{[\s\S]*?journalGalleryTouchStart=/,
  );
  assert.match(
    html,
    /document\.addEventListener\("touchend",function\(event\)\{[\s\S]*?moveJournalGallery/,
  );
});

test("long-press opens editor photo and video actions without blocking swipes", () => {
  assert.match(html, /var editorMediaLongPressTimer=0/);
  assert.match(html, /function clearEditorMediaLongPress\(\)/);
  assert.match(
    html,
    /pointerdown[\s\S]*img\[data-attachment-id\],video\[data-attachment-id\]/,
  );
  assert.match(
    html,
    /editorMediaLongPressTimer=setTimeout\(function\(\)\{[\s\S]*openEditorV2BlockActions/,
  );
  assert.match(
    html,
    /pointermove[\s\S]*clearEditorMediaLongPress\(\)/,
  );
  assert.match(
    html,
    /editorMediaLongPressTimer=0;[\s\S]*suppressEditorMediaClick=true/,
  );
  assert.match(
    html,
    /if\(!suppressEditorMediaClick\)return;[\s\S]*stopImmediatePropagation/,
  );
  assert.match(
    html,
    /galleryItem\.matches\("img\[data-attachment-id\]"\)[\s\S]*galleryItem\.querySelector\("img"\)/,
  );
  assert.match(html, /\?"Delete photo"\s*:\"Delete\"/);
  assert.match(editorCss, /\.editor-v2-block-sheet\{[^}]*z-index:30/);
});

test("page photo actions stay above MA tools and delete the selected photo", () => {
  assert.match(
    html,
    /\.note-canvas\.page-photo-actions \.post-studio-sheet\{[\s\S]*?visibility:hidden;pointer-events:none/,
  );
  assert.match(
    html,
    /showPageMediaActions[\s\S]*?page-photo-actions/,
  );
  assert.match(
    html,
    /closePageMediaActions[\s\S]*?classList\.remove\(\s*"page-photo-actions"/,
  );
  assert.match(
    html,
    /bottom:calc\(16px \+ var\(--keyboard-bottom,0px\) \+ var\(--safe-bottom,0px\)\)/,
  );
  assert.match(
    html,
    /\.xy-page-media-actions\{position:fixed;z-index:9999/,
  );
  assert.match(
    html,
    /var hostDocument=window\.document[\s\S]*?hostDocument\.body\.appendChild\(toolbar\)/,
  );
  assert.match(
    html,
    /toolbar\.style\.left=Math\.max\(8,\(viewportWidth-width\)\/2\)[\s\S]*?toolbar\.style\.top="auto"/,
  );
  assert.match(
    html,
    /function pageMediaContainerHasContent[\s\S]*?element\.querySelector\([\s\S]*?img,video,audio,svg,table,pre,hr/,
  );
  assert.match(
    html,
    /!pageMediaContainerHasContent\(block\)[\s\S]*?block\.remove\(\)/,
  );
  assert.match(
    html,
    /function pageElementIsSvg[\s\S]*?toLowerCase\(\)==="svg"/,
  );
  assert.match(
    html,
    /pageElementIsSvg\(media\)[\s\S]*?removable=wrapper[\s\S]*?removable\.remove\(\)/,
  );
  assert.match(
    html,
    /portraitActions[\s\S]*?\?"Delete portrait"[\s\S]*?pageElementIsSvg\(media\)\?"Delete SVG":"Delete photo"/,
  );
  assert.match(
    html,
    /clearPostStudioPortraitSelection\(\);\s*showPageMediaActions\(portrait\);\s*return;/,
  );
  assert.match(
    html,
    /renderPostStudioStylePanel\(\);\s*showPageMediaActions\(portrait,\{keepSheet:true\}\);/,
  );
  assert.match(
    html,
    /toolbar\.style\.bottom="auto";\s*toolbar\.style\.top="calc\(104px \+ var\(--safe-top,0px\)\)"/,
  );
  assert.match(
    html,
    /if\(portrait\)\{\s*if\(postStudioActivePortrait===portrait\)[\s\S]*?portrait\.remove\(\);[\s\S]*?showToast\("Portrait deleted"\)/,
  );
  assert.match(
    html,
    /event\.target\.closest\("img,svg"\)[\s\S]*?showPageMediaActions\(image\)/,
  );
  const closeStart = html.indexOf("function closeNoteCanvas");
  const closeEnd = html.indexOf(
    "\n  async function applyPageTemplateToCurrentEditor",
    closeStart,
  );
  const closeSource = html.slice(closeStart, closeEnd);
  assert.match(closeSource, /closeNoteCanvasPageMediaActions\(\);/);
  const cleanupStart = html.indexOf(
    "function closeNoteCanvasPageMediaActions()",
  );
  const cleanupEnd = html.indexOf(
    "\n  function closeNoteCanvas",
    cleanupStart,
  );
  const cleanupSource = html.slice(cleanupStart, cleanupEnd);
  assert.match(cleanupSource, /querySelector\("\.xy-page-media-actions"\)/);
  assert.match(cleanupSource, /toolbar\.remove\(\)/);
});

test("MA preview keeps single photos bounded and opens the original on tap", () => {
  assert.match(
    html,
    /article\.classList\.add\("note-canvas-editing"\)/,
  );
  assert.match(
    html,
    /\.note-canvas-editing \.journal-gallery\[data-media-layout="single"\][\s\S]*?aspect-ratio:4\/3/,
  );
  assert.match(
    html,
    /event\.preventDefault\(\);[\s\S]*?event\.stopImmediatePropagation\(\);[\s\S]*?openImageViewer\(image\)/,
  );
});

test("viewer uses a bounded local photo preview instead of full-size decode", () => {
  assert.match(
    html,
    /canPreparePreview=[\s\S]*?imageReady=!!\([\s\S]*?image\.complete&&image\.naturalWidth>0[\s\S]*?setViewerImageSource\([\s\S]*?imageReady\?src:\(canPreparePreview\?"":src\)[\s\S]*?native\.prepareImageViewer\(/,
  );
  assert.match(
    html,
    /onImagePreview:function\(raw\)[\s\S]*?setViewerImageSource\([\s\S]*?mediaRules\.fileUrl\(imageViewerState\.localPath\)/,
  );
  assert.match(
    activitySource,
    /private fun prepareImageViewer\([\s\S]*?JournalImageTools\.preview\([\s\S]*?IMAGE_VIEWER_MAX_EDGE/,
  );
  assert.match(activitySource, /IMAGE_VIEWER_MAX_EDGE = 2048/);
});

test("isolates cached photo previews and attachment downloads from remote sync", () => {
  const viewerStart = activitySource.indexOf(
    "private fun prepareImageViewer(",
  );
  const viewerEnd = activitySource.indexOf(
    "private fun emitImagePreviewError(",
    viewerStart,
  );
  const viewerSource = activitySource.slice(viewerStart, viewerEnd);
  assert.match(viewerSource, /viewerExecutor\.execute/);
  assert.doesNotMatch(viewerSource, /ioExecutor\.execute/);

  const downloadStart = activitySource.indexOf(
    "private fun downloadRemoteAttachment(",
  );
  const downloadEnd = activitySource.indexOf(
    "private fun openRemoteAttachment(",
    downloadStart,
  );
  const downloadSource = activitySource.slice(
    downloadStart,
    downloadEnd,
  );
  assert.match(downloadSource, /toast\("Loading attachment"\)[\s\S]*?attachmentExecutor\.execute/);
  assert.doesNotMatch(downloadSource, /ioExecutor\.execute/);
});

test("defers nonessential timeline rebuilds during scrolling and viewing", () => {
  assert.match(html, /var timelineRenderDeferred\s*=\s*false/);
  assert.match(
    html,
    /document\.body\.classList\.contains\("viewer-open"\)[\s\S]*?performance\.now\(\)-timelineLastUserScrollAt<180[\s\S]*?timelineRenderDeferred=true/,
  );
  assert.match(
    html,
    /window\.addEventListener\("touchmove",function\(\)\{\s*timelineLastUserScrollAt=performance\.now\(\)/,
  );
  assert.match(
    html,
    /if\(timelineRenderDeferred\)\{[\s\S]*?renderTimeline\(\);/,
  );
  assert.match(
    html,
    /var inTimeline=!!image\.closest\("\.entry"\)[\s\S]*?if\(inTimeline&&timelineMediaObserver\)[\s\S]*?image\.removeAttribute\("src"\)[\s\S]*?setTimelineImageWaiting\(image,true\)[\s\S]*?timelineMediaObserver\.observe\(image\)/,
  );
});

test("upgrades background media caching without rebuilding the timeline", () => {
  const start = activitySource.indexOf(
    "private fun cacheTimelineMedia(",
  );
  const end = activitySource.indexOf(
    "private fun fetchVideoAttachment(",
    start,
  );
  const source = activitySource.slice(start, end);
  assert.match(source, /cachedImages\.forEach \{ emit\("onAttachment", it\) \}/);
  assert.match(source, /if \(needsFullTimelineRefresh\) \{\s*loadTimeline\(\)/);
  assert.doesNotMatch(source, /\n\s+loadTimeline\(\)\n\s+deliverState\(\)/);
  assert.match(activitySource, /attachmentFlights\.run\(id\)/);
  assert.match(activitySource, /private fun fetchAttachmentFile\(/);
});

test("bounds remote timeline waits and backs off after failure", () => {
  assert.match(
    apiClientSource,
    /connectTimeoutMs = 4_000,\s*readTimeoutMs = 12_000/,
  );
  assert.match(
    activitySource,
    /SystemClock\.elapsedRealtime\(\) <\s*remoteTimelineRetryAfterMs/,
  );
  assert.match(
    activitySource,
    /minOf\(remoteTimelineBackoffMs \* 2L, 120_000L\)/,
  );
});

test("binds recovered local-only attachments to already-published posts", () => {
  assert.match(apiClientSource, /fun bindAttachments\(/);
  assert.match(
    apiClientSource,
    /\/v1\/journal\/entries\/\$encodedId\/attachments\/bind/,
  );
  assert.match(apiClientSource, /"client_attachment_ids"/);
  assert.match(
    localMetadataSource,
    /fun localAttachmentBindingCandidates\(\)/,
  );
  assert.match(localMetadataSource, /published_entry_id/);
  assert.match(outboxSource, /CREATE TABLE IF NOT EXISTS pending_attachment_binds/);
  assert.match(
    outboxSource,
    /if \(oldVersion < 15\)[\s\S]*?entry_revision_conflict/,
  );
  assert.match(outboxSource, /fun remoteEntryIdForClientId\(/);
  assert.match(outboxSource, /fun pendingAttachmentBindings\(\)/);
  assert.match(syncRunnerSource, /localAttachmentBindingCandidates\(\)/);
  assert.match(syncRunnerSource, /outbox\.enqueueAttachmentBinding\(/);
  assert.match(syncRunnerSource, /capabilities\.attachmentBind/);
  assert.match(syncRunnerSource, /private fun uploadAttachmentFiles\(/);
  assert.match(syncRunnerSource, /private fun cacheBoundAttachments\(/);
  assert.match(syncRunnerSource, /api\.bindAttachments\(/);
  assert.match(syncRunnerSource, /removeLocalAttachments\(/);
  assert.match(syncRunnerSource, /pendingAttachmentBindings\(\)\.isEmpty\(\)/);
});

test("uses compact timeline image variants while keeping full viewer sources", () => {
  assert.match(storageManagerSource, /MAX_TIMELINE_EDGE = 960/);
  assert.match(storageManagerSource, /File\(directory, "timeline\.jpg"\)/);
  assert.match(storageManagerSource, /original\.name\.substringBeforeLast\('\.'\) \+ "\.timeline\.jpg"/);
  assert.match(activitySource, /mediaCache\.ensureOutboxTimelineDisplay\(/);
  assert.match(
    activitySource,
    /mediaCache\.findTimelineDisplay\(id\)/,
  );
});

test("viewer reports failed photo previews instead of loading forever", () => {
  assert.match(html, /function setViewerImageError\(message\)/);
  assert.match(
    html,
    /onImagePreview:function\(raw\)[\s\S]*?payload\.error[\s\S]*?setViewerImageError\(/,
  );
  assert.match(
    activitySource,
    /onFailure[\s\S]*?"onImagePreview"[\s\S]*?\.put\("error"/,
  );
});

test("restores timeline anchors across async layout and yields to user scrolling", () => {
  assert.match(
    html,
    /var rememberedScroll=timelineScrollRestored\s*\?timelineVisibleAnchor\(\)\s*:readTimelineScrollPosition\(\)/,
  );
  assert.match(html, /restoreTimelineScrollMemory\(rememberedScroll\)/);
  assert.match(html, /timelineAnchorResizeObserver=new ResizeObserver/);
  assert.match(
    html,
    /timelineAnchorResizeObserver\.observe\(timeline\)/,
  );
  assert.match(
    html,
    /if\(timelineUserScrollVersion!==record\.userScrollVersion\)\{\s*cancelTimelineAnchorRestore\(false\)/,
  );
  assert.match(
    html,
    /Math\.abs\(currentTop-record\.lastAppliedTop\)>2[\s\S]*?cancelTimelineAnchorRestore\(true\)/,
  );
  assert.match(
    html,
    /function saveTimelineScrollPosition\(\)\{\s*if\(timelineAnchorRestore\)[\s\S]*?cancelTimelineAnchorRestore\(false\);[\s\S]*?timelineScrollSaveTimer=setTimeout/,
  );
  assert.match(
    html,
    /window\.addEventListener\("touchstart",function\(\)\{\s*timelineUserScrollVersion\+=1;\s*cancelTimelineAnchorRestore\(false\)/,
  );
  assert.match(
    html,
    /window\.addEventListener\("wheel",function\(\)\{[\s\S]*?cancelTimelineAnchorRestore\(false\)/,
  );
  assert.match(
    html,
    /function openJournalInternalLink[\s\S]*?timelineUserScrollVersion\+=1;[\s\S]*?cancelTimelineAnchorRestore\(false\)/,
  );
});

test("supports swipe, double-tap and pinch gestures in the photo viewer", () => {
  assert.match(
    html,
    /\.image-viewer-stage\{[\s\S]*?touch-action:none/,
  );
  assert.match(
    html,
    /\.image-viewer-stage img\{[\s\S]*?transform-origin:center center;will-change:transform/,
  );
  assert.match(
    html,
    /Image preview\. Double tap to zoom\. Swipe to close\./,
  );
  assert.match(html, /function toggleImageViewerZoom\(clientX,clientY\)/);
  assert.match(html, /var nextScale=2\.35/);
  assert.match(html, /function settleViewerSwipe\(dy,velocity\)/);
  assert.match(html, /threshold=Math\.max\(72,Math\.min\(132/);
  assert.match(
    html,
    /function handleImageViewerPointerMove\(event\)[\s\S]*?Math\.min\(4,gesture\.startScale\*distance\/gesture\.startDistance\)/,
  );
  assert.match(
    html,
    /if\(gesture\.lastTapAt&&now-gesture\.lastTapAt<300\)\{\s*gesture\.lastTapAt=0;\s*toggleImageViewerZoom/,
  );
  assert.match(
    html,
    /\$\("imageViewerStage"\)\.addEventListener\(\s*"pointerdown",\s*handleImageViewerPointerDown/,
  );
  assert.match(
    html,
    /\$\("imageViewerStage"\)\.addEventListener\(\s*"pointermove",\s*handleImageViewerPointerMove/,
  );
  assert.match(
    html,
    /\$\("imageViewerStage"\)\.addEventListener\("pointerup"/,
  );
  assert.doesNotMatch(
    html,
    /\$\("imageViewerStage"\)\.onclick=closeImageViewer/,
  );
  assert.match(
    html,
    /function openImageViewer\(anchor\)[\s\S]*?resetImageViewerGestureSession\(\)/,
  );
  assert.match(
    html,
    /function closeImageViewer\(\)[\s\S]*?clearTimeout\(imageViewerTapTimer\)[\s\S]*?imageViewerGesture=null/,
  );
});

test("post Edit opens the original MA tools surface without random routing", () => {
  assert.match(
    html,
    /function openEntryEditor\(entryId\)[\s\S]*?pageEditor:true,[\s\S]*?openMa:true/,
  );
  assert.match(
    html,
    /openOptions\.openMa===true[\s\S]*?openNoteCanvas\(\{pageEdit:true\}\)/,
  );
  assert.doesNotMatch(
    html,
    /noteCanvasIsPageSource\([\s\S]*?openEditorV2\(entry,\{pageEditor:pageEditor\}\)/,
  );
  const start = html.indexOf("async function openNoteCanvas(options)");
  const end = html.indexOf("\n  function closeNoteCanvas", start);
  const source = html.slice(start, end);
  assert.match(
    source,
    /if\(noteCanvasState\)closeNoteCanvas\(\{keepEditor:true\}\)/,
  );
  assert.match(source, /closeEditorV2Surfaces\("note-canvas"\)/);
});

test("Polaroid is a three-column photo layout inserted at the chosen cursor", () => {
  assert.match(
    html,
    /pendingMediaInsertPosition=[\s\S]*?selection\.from/,
  );
  assert.match(
    html,
    /editor\.commands\.setTextSelection\(\s*mediaInsertPosition/,
  );
  assert.match(
    html,
    /function startEditorV2Picker\(mode\)[\s\S]*?pendingMediaInsertPosition=\s*editorV2State\.api\.editor\.state\.selection\.from/,
  );
  assert.match(
    documentCss,
    /\.journal-gallery\[data-media-layout="polaroid"\]\{[\s\S]*?grid-template-columns:repeat\(3,minmax\(0,1fr\)\)/,
  );
  assert.match(
    documentCss,
    /\[data-media-preset="polaroids"\]\{[\s\S]*?display:flex;flex-wrap:nowrap;[\s\S]*?overflow-x:auto/,
  );
  assert.match(
    unifiedPolishSource,
    /\{ id: "polaroid", label: "Polaroid" \}/,
  );
});

test("inserts MA Tools elements at the active paragraph cursor", () => {
  assert.match(
    html,
    /function noteCanvasInsertPagePart\(part\)[\s\S]*?noteCanvasInsertionPosition\(\s*wrap,\s*noteCanvasState\.contentAnchor/,
  );
  const start = html.indexOf("function insertFusedElementAfter(value)");
  const end = html.indexOf("\n  function applyFusedElement", start);
  const source = html.slice(start, end);
  assert.match(
    source,
    /noteCanvasInsertionPosition\(\s*wrap,\s*noteCanvasState\.contentAnchor/,
  );
  assert.doesNotMatch(
    source,
    /anchor\.nextSibling|data-fused-role="end"/,
  );
});

test("MA keeps its open tools available while editing in the page", () => {
  assert.match(
    html,
    /pageStudioOpenBeforePointer=[\s\S]*?postStudioPanelToggle[\s\S]*?aria-expanded/,
  );
  assert.match(
    html,
    /if\(pageStudioOpenBeforePointer\)[\s\S]*?setPostStudioPanelOpen\(true\)/,
  );
});

test("MA Tools exposes compact contextual beauty actions", () => {
  assert.match(html, /data-studio-tool="beauty"/);
  assert.match(html, /id="postStudioBeautyTray"/);
  assert.match(html, /function renderPostStudioBeautyTray\(\)/);
  for (const action of [
    "bold",
    "italic",
    "underline",
    "size-down",
    "size-up",
    "dropcap",
    "highlight",
    "color-reset",
    "reset",
    "unordered-list",
    "ordered-list",
    "divider",
    "quote",
    "brace",
    "dashed",
    "arrow",
    "callout",
  ]) {
    assert.match(html, new RegExp(`action:"${action}"`));
  }
  assert.match(html, /noteCanvasApplyDropCap\(value\)/);
  assert.match(html, /applyFusedTextStyle\("color",value,true\)/);
  assert.match(html, /applyFusedTextStyle\("color-reset","",true\)/);
  assert.match(html, /applyFusedTextStyle\("reset","",true\)/);
  assert.match(html, /insertFusedElementAfter\("divider"\)/);
  assert.match(
    html,
    /toggleFusedTextStyle\("font-weight","700","400"\)/,
  );
  assert.match(
    html,
    /toggleFusedTextStyle\("font-style","italic","normal"\)/,
  );
  assert.match(html, /applyFusedTextStyle\("font-size","1\.18em",true\)/);
  assert.match(html, /applyFusedTextStyle\("font-size","\.85em",true\)/);
  assert.match(
    html,
    /noteCanvasSerializePreviewArticle\(article,before&&before\.source\)/,
  );
  assert.match(
    html,
    /page\.outerHTML=sourcePage\.outerHTML;[\s\S]*?return pageDocument\.body\.innerHTML/,
  );
  assert.match(html, /function toggleFusedTextStyle\(/);
  assert.match(html, /\(\?:em\|rem\|%\|px\)/);
  assert.match(
    html,
    /preserveTextSelection=\[[\s\S]*?"bold","italic","underline","size-up","size-down",[\s\S]*?"color","color-reset","reset","highlight"/,
  );
  assert.match(
    html,
    /else if\(!preserveTextSelection\)\{\s*capturePostStudioTarget\(\)/,
  );
  assert.match(
    html,
    /candidateTextRange=[\s\S]*?postStudioTextSelectionRange[\s\S]*?if\(candidateTextRange\)/,
  );
  assert.match(
    html,
    /postStudioTextSelectionRange=\s*selection\.getRangeAt\(0\)\.cloneRange\(\)/,
  );
  assert.match(
    html,
    /postStudioTextSelectionRange=\s*postStudioTargetState\.range\.cloneRange\(\)/,
  );
  assert.match(html, /convertFusedSelection\(element,target\.range\)/);
  assert.match(
    html,
    /else if\(action==="quote"\)\{\s*result=insertFusedInlineQuoteAtCaret\(\)/,
  );
  const inlineQuoteStart = html.indexOf(
    "function insertFusedInlineQuoteAtCaret()",
  );
  const inlineQuoteEnd = html.indexOf(
    "\n  function convertFusedSelection",
    inlineQuoteStart,
  );
  const inlineQuoteSource = html.slice(inlineQuoteStart, inlineQuoteEnd);
  assert.match(inlineQuoteSource, /data-fused-inline","quote-mark/);
  assert.match(inlineQuoteSource, /range\.insertNode\(mark\)/);
  assert.doesNotMatch(
    html,
    /"ordered-list":"ordered-list",\s*"quote":"quote"/,
  );
  assert.match(fusedTemplateSource, /data-fused-role="dashed-frame"/);
  assert.match(fusedTemplateSource, /data-fused-role="arrow-note"/);
});

test("deletes only the selected gallery video and carries its attachment id", () => {
  assert.match(
    html,
    /figure\[data-media-gallery\] \[data-media-index\]/,
  );
  assert.match(
    html,
    /removeGalleryItem\([\s\S]*?editorV2BlockPosition[\s\S]*?editorV2BlockGalleryIndex/,
  );
  assert.match(
    html,
    /rememberRemovedEditorAttachment\(result\.attachmentId\)/,
  );
  assert.match(
    html,
    /editJournalEntryHtml\([\s\S]*?JSON\.stringify\(attachmentPayload\.files\)[\s\S]*?JSON\.stringify\(editorV2State\.removedAttachmentIds\|\|\[\]\)/,
  );
  assert.match(html, /function prepareEditorV2SendAttachments\(/);
  assert.match(html, /normalizeDraftAttachmentPayload\(/);
  assert.match(html, /function updateEditorV2EntryLocally\(/);
  assert.match(
    html,
    /var updatedLocally=updateEditorV2EntryLocally\(\)[\s\S]*?closeEditorV2\(\)[\s\S]*?requestAnimationFrame\(renderTimeline\)/,
  );
});

test("failed photo recovery stays removed after saving an edit", () => {
  const start = activitySource.indexOf(
    "    private fun editJournalEntry(",
  );
  const end = activitySource.indexOf(
    "    private fun editJournalEntryHtml(",
    start,
  );
  const editEntrySource = activitySource.slice(start, end);
  assert.ok(editEntrySource.length > 0);
  assert.equal(
    (
      editEntrySource.match(
        /localMetadataStore\.removeAttachments\(\s*entryId,\s*effectiveClientEntryId,\s*removedAttachmentIds\.toSet\(\)/g,
      ) || []
    ).length,
    2,
  );
  assert.match(
    html,
    /function rememberRemovedEditorAttachment\([\s\S]*?editorV2State\.attachments=editorV2State\.attachments\.filter/,
  );
  assert.match(
    html,
    /function editorV2AttachmentHtmlForEntry\([\s\S]*?files\.forEach\(function\(file\)\{[\s\S]*?if\(!id\|\|referenced\.has\(id\)\)return/,
  );
  assert.match(
    syncJobSource,
    /localMetadataStore\.recordAttachmentAliases\(\s*remoteEntryId,\s*boundClientId,\s*mappedAliases/,
  );
  assert.match(
    syncJobSource,
    /private fun cacheBoundAttachments\([\s\S]*?\): Map<String, String>[\s\S]*?mapped\[local\.attachmentId\] = remoteId/,
  );
});

test("edit requests are normalized outside the main activity", () => {
  const start = activitySource.indexOf(
    "    private fun editJournalEntry(",
  );
  const end = activitySource.indexOf(
    "    private fun editJournalEntryHtml(",
    start,
  );
  const editEntrySource = activitySource.slice(start, end);
  assert.match(
    editEntrySource,
    /val editRequest = JournalEntryEditRequest\.parse\(/,
  );
  assert.match(
    editEntrySource,
    /val cleanBody = editRequest\.body/,
  );
  assert.match(
    editEntrySource,
    /val removedAttachmentIds = editRequest\.removedAttachmentIds/,
  );
});

test("share text and file names use extracted pure rules", () => {
  assert.equal(
    (
      activitySource.match(
        /JournalShareRules\.entryText\(entry\)/g,
      ) || []
    ).length,
    2,
  );
  assert.match(
    activitySource,
    /JournalShareRules\.safeFileName\(requested, 0\)/,
  );
  assert.doesNotMatch(activitySource, /private fun safeShareFileName\(/);
  assert.doesNotMatch(activitySource, /private fun journalEntryShareText\(/);
});

test("entry place normalization lives in the current place domain", () => {
  assert.match(
    activitySource,
    /JournalCurrentPlace\.normalizeEntryPlace\(\s*JSONObject\(placeJson\)/,
  );
  assert.doesNotMatch(
    activitySource,
    /private fun normalizeJournalPlace\(/,
  );
});

test("audio file rules live outside the main activity", () => {
  assert.match(
    activitySource,
    /JournalAudioFileRules\.extensionFor\(mime, temporary\)/,
  );
  assert.doesNotMatch(activitySource, /private fun audioExtension\(/);
  assert.doesNotMatch(activitySource, /private fun hasRiffWaveHeader\(/);
});

test("local file path containment lives in a dedicated policy", () => {
  assert.match(
    activitySource,
    /JournalLocalFilePolicy\.resolve\(\s*path,\s*listOf\(/,
  );
  assert.match(activitySource, /mediaCache::contains/);
  assert.doesNotMatch(
    activitySource,
    /roots\.any \{ file\.path\.startsWith\(it\.path \+ File\.separator\) \}/,
  );
});

test("inserts a divider directly below a selected page photo", () => {
  assert.match(html, /data-page-media-divider="true"/);
  assert.match(
    html,
    /group\.parentNode\.insertBefore\(divider,group\.nextSibling\)/,
  );
});

test("renders legacy gallery directives instead of exposing them as text", () => {
  assert.match(
    html,
    /var keepRichPortrait=!!html&&\s*\/\\bdata-journal-accessory="portrait"\/i\.test\(html\.html\);[\s\S]*?!keepRichPortrait&&\s*\/:::\\s\*gallery\\b\/i\.test\(text\)[\s\S]*?markdownToHtmlSync\(text\)[\s\S]*?renderJournalHtml\(/,
  );
});

test("keeps Template out of MA Tools because bottom MA owns template choice", () => {
  const beauty = html.indexOf('data-studio-tool="beauty"');
  const style = html.indexOf('data-studio-tool="style"');
  const template = html.indexOf('data-studio-tool="template"');
  assert.ok(beauty >= 0 && style > beauty);
  assert.equal(html.indexOf('data-studio-tool="media"'), -1);
  assert.equal(template, -1);
  assert.match(html, /id="postStudioTemplateTray"/);
  assert.match(html, /id="postStudioMediaTray"/);
});

test("renders saved gallery videos as playable videos instead of images", () => {
  assert.match(
    html,
    /kind:entry\.kind==="video"\?"video":"image"/,
  );
  assert.match(
    html,
    /var mediaMarkup=isVideo[\s\S]*?videoAttachmentMarkup/,
  );
  assert.match(html, /journal-gallery-video-slide/);
  assert.match(
    documentCss,
    /\.journal-gallery-slide video\{[\s\S]*?aspect-ratio:16\/9/,
  );
});

test("puts Needs you inside Agents without a top-level attention tab", () => {
  assert.doesNotMatch(html, /id="yingWorkspaceHint"/);
  assert.doesNotMatch(html, /data-ying-workspace-filter="review"/);
  assert.match(
    html,
    /yingAgentAttentionOnly&&item\.needsMe!==true/
  );
  assert.match(
    html,
    /yingAgentsAttentionCount"\)\.hidden=!attention/
  );
  assert.match(
    html,
    /attentionFilter\.getAttribute\("data-ying-agent-attention"\)==="1"/
  );
  assert.match(
    html,
    /yingWorkspaceFilter==="agents"&&attention/
  );
});

test("single videos and carousel videos use full media frames", () => {
  assert.match(
    html,
    /\.video-frame\{[\s\S]*aspect-ratio:16\/9/,
  );
  assert.match(
    html,
    /\.editor-video-card video\{[\s\S]*width:100%;aspect-ratio:16\/9/,
  );
  assert.match(
    html,
    /\.editor-gallery video\{[\s\S]*width:100%;[\s\S]*object-fit:contain/,
  );
  assert.match(
    documentCss,
    /\.journal-gallery video\{[\s\S]*width:100%;[\s\S]*object-fit:contain/,
  );
  assert.match(
    documentCss,
    /\.journal-gallery-slide video\{[\s\S]*object-fit:cover/,
  );
  assert.match(
    html,
    /\.journal-gallery-slide \.video-frame video[\s\S]*?object-fit:cover/,
  );
});

test("moves video page badges away from duration labels", () => {
  assert.match(
    html,
    /\.video-carousel-page\{[\s\S]*?left:9px;top:9px/,
  );
  assert.match(
    documentCss,
    /\.journal-gallery-video-slide \.journal-gallery-page\{[\s\S]*?top:8px;left:8px;right:auto;bottom:auto/,
  );
});

test("captures carousel swipes above native video controls", () => {
  assert.match(
    html,
    /track\.addEventListener\("touchstart",[\s\S]*?\{passive:true,capture:true\}/,
  );
  assert.match(
    html,
    /track\.addEventListener\("touchend",[\s\S]*?\{passive:true,capture:true\}/,
  );
  assert.match(
    html,
    /editorV2Root"\)\.addEventListener\("touchstart",[\s\S]*?\{passive:true,capture:true\}/,
  );
  assert.match(
    html,
    /editorV2Root"\)\.addEventListener\("touchend",[\s\S]*?\{passive:true,capture:true\}/,
  );
});

test("video tracks avoid mandatory snap fighting the swipe handler", () => {
  assert.match(
    html,
    /\.video-carousel \.image-carousel-track\{[\s\S]*scroll-snap-type:none/,
  );
});

test("video carousel uses transforms instead of native scroll reset", () => {
  assert.match(html, /function setVideoCarouselIndex/);
  assert.match(html, /translate3d\(-/);
  assert.match(html, /next\*100/);
  assert.match(html, /dataset\.currentIndex/);
  assert.match(
    html,
    /\.video-carousel \.image-carousel-track\{[\s\S]*overflow-x:hidden/,
  );
});

test("uses a document gesture fallback for video carousel tracks", () => {
  assert.match(html, /var videoCarouselTouchStart=null/);
  assert.match(
    html,
    /document\.addEventListener\("touchstart",[\s\S]*\[data-video-carousel\]/,
  );
  assert.match(
    html,
    /document\.addEventListener\("touchend",[\s\S]*moveImageCarousel/,
  );
});

test("counts video slides in the shared carousel controller", () => {
  assert.match(
    html,
    /querySelectorAll\(\s*"\.image-carousel-slide,\.video-carousel-slide"\s*\)/,
  );
});

test("labels a gallery of videos as a video group", () => {
  assert.match(
    html,
    /videoCount===items\.length[\s\S]*\?"Video group"/,
  );
  assert.match(html, /groupLabel\+" · "\+count/);
});

test("normalizes legacy standalone video attachment ids for Write", () => {
  assert.match(html, /function normalizeEditorV2AttachmentHtml/);
  assert.match(html, /data-caption/);
  assert.match(html, /normalizeEditorV2AttachmentHtml\(entry,html\)/);
});

test("centers legacy standalone videos in the rendered post", () => {
  assert.match(
    html,
    /\.entry-body>video,[\s\S]*\.journal-document>video\{[\s\S]*width:100%!important[\s\S]*object-fit:contain!important/,
  );
});

test("renders stale legacy videos through the shared video card", () => {
  assert.match(
    html,
    /if\(!file&&node\.tagName==="VIDEO"&&node\.getAttribute\("src"\)\)\{[\s\S]*?file_name:node\.getAttribute\("data-caption"\)\|\|"Video"[\s\S]*?mime_type:"video\/mp4"/,
  );
  assert.match(
    html,
    /wrapper\.innerHTML=attachmentMarkup\(file,item&&item\.id,item&&item\.kind\)/,
  );
});

test("keeps themed video cards on the shared frame geometry", () => {
  const rule = html.match(/\.video-frame video\{([^}]*)\}/)?.[1] || "";
  assert.match(rule, /width:100%;height:100%/);
  assert.match(rule, /max-width:none;max-height:none/);
  assert.match(rule, /margin:0;border-radius:0/);
  assert.match(rule, /object-fit:contain/);
  assert.match(html, /\.journal-document \.video-frame video\{/);
});

test("captures standalone photo and video long-press above native controls", () => {
  assert.match(
    html,
    /editorMediaLongPressTarget=media;[\s\S]*?\{passive:true,capture:true\}/,
  );
});

test("shows only active upload progress in the reading view", () => {
  assert.match(html, /states\.indexOf\("uploading"\)>=0/);
  assert.match(html, /return "Uploading "\+/);
  assert.doesNotMatch(html, /return "Queued"/);
  assert.doesNotMatch(html, /return "Pending"/);
  assert.doesNotMatch(html, /return "Retrying"/);
});

test("keeps permanent media state badges out of photo and video cards", () => {
  assert.doesNotMatch(html, /mediaTransferMarkup\(file\)/);
  assert.doesNotMatch(html, /class="media-transfer-state/);
});

test("offers About with one integrated secure update flow", () => {
  assert.match(html, /<summary>About<\/summary>/);
  assert.match(html, /id="aboutVersion"/);
  assert.match(
    html,
    /<button id="checkForUpdates" type="button">Update<\/button>/,
  );
  assert.match(html, /id="downloadUpdate"/);
  assert.doesNotMatch(html, /id="openReleases"/);
  assert.doesNotMatch(html, /openExternalUrl\(latestReleaseUrl\)/);
  assert.doesNotMatch(
    html,
    /https:\/\/github\.com\/honeyming\/xiaoying-journal\/releases/,
  );
  assert.match(
    html,
    /PUBLIC_RELEASES_API=[\s\S]*?api\.github\.com\/repos\/honeyming\/xiaoying-journal\/releases/,
  );
  assert.match(html, /PUBLIC_RELEASES_API\+"\/latest"/);
  assert.match(html, /PUBLIC_RELEASES_API\+"\?per_page=10"/);
  assert.match(html, /No public update has been published yet/);
  assert.match(html, /Up to date · /);
  assert.match(html, /XiaoyingJournal-release\.apk/);
  assert.match(html, /SHA256SUMS\.txt/);
  assert.match(html, /button\.textContent="Install update"/);
  assert.match(html, /releaseUpdateDownloading=true/);
  assert.match(html, /onReleaseUpdateProgress:function/);
  assert.match(html, /onReleaseUpdateVerified:function/);
  assert.match(activitySource, /fun openExternalUrl\(url: String\)/);
  assert.match(
    activitySource,
    /fun installVerifiedReleaseUpdate\(requestId: String\)/,
  );
});

test("offers a local passcode lock without plaintext storage", () => {
  assert.match(html, /<summary>App lock<\/summary>/);
  assert.match(html, /id="appLockPasscodeInput"/);
  assert.match(html, /native\.setAppLockPasscode\(pin\)/);
  assert.match(html, /native\.clearAppLockPasscode\(\)/);
  assert.match(appLockStoreSource, /PBKDF2WithHmacSHA256/);
  assert.match(activitySource, /APP_LOCK_GRACE_MS = 30_000L/);
  assert.match(activitySource, /showAppLockOverlay\(\)/);
  assert.doesNotMatch(html, /appLockPasscode=.*value/);
});

test("teaches Ying the supplied 31-block Fusion v2 page", () => {
  assert.match(html, /action==="sakura-fusion-v2"/);
  assert.match(html, /这是用户提供的 31 区块融合模板/);
  assert.match(html, /绝不使用模板自带的示例文字/);
  assert.match(
    html,
    /data-fusion-v2-page="true"[\s\S]*?return "sakura-fusion-v2"/,
  );
  assert.match(
    html,
    /window\.XiaoyingSakuraFusionV2\.stripEditorOnly\(raw\)/,
  );
  assert.match(html, /"sakura-fusion-v2":\["Sakura Fusion v2"/);
});

test("keeps the mobile title and journal tools close for a compact header", () => {
  assert.match(
    html,
    /header\{\s*gap:10px;padding:var\(--safe-top,0px\) 14px 8px/,
  );
  assert.match(html, /main\{padding:8px 12px 190px\}/);
  assert.match(
    html,
    /\.journal-controls\{[\s\S]*gap:6px/,
  );
  assert.match(
    html,
    /\.journal-tool::before\{[\s\S]*inset:9px 0/,
  );
  assert.match(
    html,
    /\.entry-filter\{[\s\S]*height:44px[\s\S]*padding:0 9px[\s\S]*background:transparent/,
  );
  assert.match(
    html,
    /\.entry-filter::before\{[\s\S]*inset:9px 0[\s\S]*background:var\(--control-bg\)/,
  );
});

test("keeps adjacent journal posts compact", () => {
  assert.match(
    html,
    /\.entry\{[\s\S]*gap:0;padding:3px 2px 4px;border-bottom:0/,
  );
});

test("loads non-timeline libraries only when their surface opens", () => {
  for (const asset of [
    "journal-note-canvas.js",
    "journal-wechat-safe.js",
    "journal-design-intelligence.js",
    "journal-layout-advisor.js",
    "emoji-library.js",
    "lunar.js",
  ]) {
    assert.doesNotMatch(html, new RegExp(`<script src="${asset}"`));
    assert.match(html, new RegExp(`"${asset}"`));
  }
  assert.match(html, /await ensureJournalEditorLibraries\(\)/);
  assert.match(html, /loadJournalScript\("lunar\.js"\)/);
  assert.match(html, /ensureEmojiLibrary\(\)/);
});

test("feeds the WXLayout guide into Ying and the editor snapshot", () => {
  const editorLibraries = html.slice(
    html.indexOf("journalEditorLibrariesPromise=loadJournalScripts"),
    html.indexOf("var state = {"),
  );
  assert.ok(
    editorLibraries.indexOf('"journal-wechat-safe.js"') <
      editorLibraries.indexOf('"journal-design-intelligence.js"'),
  );
  assert.match(
    designIntelligenceSource,
    /function wechatGuide\(source,templateId\)/,
  );
  assert.match(
    html,
    /snapshot\.wechatDesign=intelligence\.wechatGuide\(/,
  );
});

test("routes Write rich-copy through the native WeChat validator", () => {
  assert.match(
    html,
    /native\.copyWechatRichHtml\(html,plain\)/,
  );
  assert.match(
    activitySource,
    /fun copyWechatRichHtml\(html: String, plainText: String\)/,
  );
});

test("evaluates Ying rewrites and layouts before apply", () => {
  assert.match(html, /id="editorV2AiQuality"/);
  assert.match(html, /function renderEditorV2AiQuality\(quality\)/);
  assert.match(html, /renderEditorV2AiQuality\(result\.quality\)/);
  assert.match(
    html,
    /function editorV2SimulatedPlanHtml\(planned,source\)/,
  );
  assert.match(
    html,
    /XiaoyingEditorV2\.evaluateEditorialQuality\(\{/,
  );
  assert.match(editorBundle, /evaluateEditorialQuality/);
});

test("updates installed built-in skills without overwriting custom ones", () => {
  assert.match(activitySource, /private fun syncInstalledBuiltinSkills\(\)/);
  assert.match(activitySource, /yingSkillStore\.syncBuiltin\(/);
  assert.match(activitySource, /syncInstalledBuiltinSkills\(\)/);
  assert.match(html, /catalogUpdateAvailable\(/);
  assert.match(html, /install\.textContent=.*?"Update"/);
});

test("keeps weather coordinates optional and user supplied", () => {
  assert.match(html, /id="weatherSettingsGroup"/);
  assert.match(html, /No coordinates are sent until you save a location/);
  assert.match(html, /id="weatherLocationName"/);
  assert.match(html, /id="weatherLatitude"/);
  assert.match(html, /id="weatherLongitude"/);
  assert.match(html, /id="saveWeatherLocation"/);
  assert.match(html, /id="clearWeatherLocation"/);
  assert.match(html, /native\.saveWeatherLocation/);
  assert.match(html, /native\.clearWeatherLocation/);
  assert.match(
    settingsSource,
    /fun isValidWeatherCoordinates\(/,
  );
  assert.match(settingsSource, /fun saveWeatherLocation\(/);
  assert.match(settingsSource, /fun clearWeatherLocation\(/);
  assert.match(activitySource, /fun saveWeatherLocation\(/);
  assert.match(activitySource, /fun clearWeatherLocation\(/);
  assert.match(activitySource, /refreshJournalWeatherIfNeeded\(force = true\)/);
});

test("offers system Chinese and English UI language plus onboarding", () => {
  assert.match(html, /<script src="journal-i18n\.js"><\/script>/);
  assert.match(html, /<header data-i18n-scope>/);
  assert.match(html, /class="journal-controls" data-i18n-scope/);
  assert.match(html, /id="publicOnboarding"[\s\S]*?data-i18n-scope/);
  assert.match(html, /id="publicOnboardingTitle"/);
  assert.match(html, /data-onboarding-start/);
  assert.match(html, /data-language-select aria-label="Language"/);
  assert.match(html, /<option value="system">Follow system<\/option>/);
  assert.match(html, /<option value="zh-CN">简体中文<\/option>/);
  assert.match(html, /<option value="en">English<\/option>/);
  assert.match(html, /XiaoyingI18n\.setLanguage\(state\.language/);
  assert.match(settingsSource, /fun normalizeLanguage\(/);
  assert.match(settingsSource, /fun saveLanguage\(/);
  assert.match(activitySource, /fun saveLanguage\(language: String\): Boolean/);
  assert.match(activitySource, /\.put\("language", settings\.language\)/);
});

test("keeps per-note AI off private across local and online AI boundaries", async () => {
  const policySource = await readFile(
    new URL(
      "../../src/main/java/com/xiaoying/journal/JournalAiAccessPolicy.kt",
      import.meta.url,
    ),
    "utf8",
  );
  const assemblerSource = await readFile(
    new URL(
      "../../src/main/java/com/xiaoying/journal/YingContextAssembler.kt",
      import.meta.url,
    ),
    "utf8",
  );
  const semanticSource = await readFile(
    new URL(
      "../../src/main/java/com/xiaoying/journal/PhoneSemanticRag.kt",
      import.meta.url,
    ),
    "utf8",
  );
  assert.match(html, /id="editorV2DetailsAiExcluded"/);
  assert.match(html, /Keep this note away from local and online AI/);
  assert.match(html, /aiExcluded:!!\(entry&&\(/);
  assert.match(html, /native\.setJournalEntryAiExcluded/);
  assert.match(html, /onJournalEntryAiExcluded:function/);
  assert.match(html, /class="entry-ai-off"/);
  assert.match(html, /AI-off omitted/);
  assert.match(html, /included\+" of "\+eligible\+" read"/);
  assert.match(html, /id="reflectionWeekBlock"/);
  assert.match(html, /This week, locally/);
  assert.match(html, /function renderReflectionWeekOverview/);
  assert.match(
    html,
    /\.reflection-week-days\{[^}]*grid-template-columns:repeat\(7/,
  );
  assert.match(editorCss, /\.editor-v2-details-ai-toggle\{/);
  assert.match(editorCss, /accent-color:var\(--pink\)/);
  assert.match(activitySource, /fun setJournalEntryAiExcluded\(/);
  assert.match(
    activitySource,
    /PhoneSemanticRag\.refresh\(aiTimelinePayload\(\)\)/,
  );
  assert.match(activitySource, /suppressMemoriesForEntry/);
  assert.match(activitySource, /restoreMemoriesForEntry/);
  assert.match(activitySource, /private fun aiTimelinePayload\(\)/);
  assert.match(
    activitySource,
    /JournalAiAccessPolicy\.excludedCount\(raw\) == 0/,
  );
  assert.match(policySource, /entry\.optBoolean\("is_private", false\)/);
  assert.match(policySource, /entry\.has\("ai_excluded"\)/);
  assert.match(
    assemblerSource,
    /JournalAiAccessPolicy\.safePayload\(rawPayload\)/,
  );
  assert.match(
    assemblerSource,
    /\.put\("aiAccess", if \(excludedTarget\) "excluded" else "allowed"\)/,
  );
  assert.match(
    semanticSource,
    /if \(JournalAiAccessPolicy\.isExcluded\(entry\)\) continue/,
  );
  assert.match(semanticSource, /fun refresh\(timeline: JSONObject\)/);
});
