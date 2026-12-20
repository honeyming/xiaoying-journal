import { normalizeCommandPlan } from "./ai-command.mjs";
import { evaluateEditorialQuality } from "./editorial-quality.mjs";
import { findSafeOrnament } from "./svg-accessories.mjs";
import {
  createBlockId,
  createPolishId,
  ensureBlockIdsInHtml,
  validatePolishCss,
} from "./editor.mjs";
import {
  applyMindMapOperations,
  decodeMindMapTree,
  encodeMindMapTree,
  mindMapFromOutline,
  mindMapHtml,
  mindMapOutline,
  normalizeMindMap,
} from "./mind-map.mjs";

const VOID_TAGS = new Set(["BR", "HR", "IMG", "INPUT", "META", "SOURCE"]);
const TEXT_BLOCK_TAGS = new Set(["P", "H1", "H2", "H3", "BLOCKQUOTE"]);
const BLOCK_TYPE_TO_TAG = {
  paragraph: "p",
  heading1: "h1",
  heading2: "h2",
  heading3: "h3",
  blockquote: "blockquote",
  bulletList: "ul",
  orderedList: "ol",
};
const TAG_TO_BLOCK_TYPE = {
  P: "paragraph",
  H1: "heading",
  H2: "heading",
  H3: "heading",
  BLOCKQUOTE: "blockquote",
  UL: "bulletList",
  OL: "orderedList",
  PRE: "codeBlock",
  HR: "horizontalRule",
  IMG: "image",
  VIDEO: "videoAttachment",
  TABLE: "simpleTable",
  FIGURE: "mediaGallery",
  DIV: "attachmentMedia",
};
const MEDIA_KINDS = new Set([
  "image",
  "video",
  "music",
  "audio",
  "voice",
  "file",
]);
const OPERATION_GROUPS = [
  ["layout", "Layout"],
  ["media", "Media"],
  ["content", "Content"],
  ["mindmap", "Mind map"],
  ["polish", "Polish"],
  ["suggestions", "Suggestions"],
];

function failure(error, quality = null) {
  return {
    ok: false,
    error,
    quality,
    nextHtml: "",
    nextThemeId: "",
    nextThemeCss: "",
    nextPolishRules: {},
    nextStylePresetId: "",
    nextPageTemplateId: "",
    nextPageColorMode: "",
    nextPageDesignIntent: "",
    nextRemovePageFormat: false,
    runSmartLayout: false,
    suggestions: [],
    operationLabels: [],
    operationGroups: [],
    changedSections: [],
    changedText: false,
  };
}

function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function decodeHtmlText(value) {
  return String(value || "")
    .replace(/&nbsp;/gi, " ")
    .replace(/&amp;/gi, "&")
    .replace(/&lt;/gi, "<")
    .replace(/&gt;/gi, ">")
    .replace(/&quot;/gi, '"')
    .replace(/&#39;/gi, "'");
}

function plainText(html) {
  return decodeHtmlText(
    String(html || "")
      .replace(/<(script|style)\b[^>]*>[\s\S]*?<\/\1>/gi, " ")
      .replace(/<br\s*\/?>/gi, " ")
      .replace(/<[^>]*>/g, " "),
  )
    .replace(/\s+/g, " ")
    .trim();
}

function documentHash(html) {
  const source = String(html || "");
  let hash = 0x811c9dc5;
  for (let index = 0; index < source.length; index += 1) {
    hash ^= source.charCodeAt(index);
    hash = Math.imul(hash, 0x01000193);
  }
  return `doc-${(hash >>> 0).toString(16).padStart(8, "0")}`;
}

function attributeValue(attributes, name) {
  const escaped = String(name).replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const match = String(attributes || "").match(
    new RegExp(
      `(?:^|\\s)${escaped}\\s*=\\s*(?:"([^"]*)"|'([^']*)'|([^\\s>]+))`,
      "i",
    ),
  );
  return match?.[1] ?? match?.[2] ?? match?.[3] ?? "";
}

function withoutAttribute(openTag, name) {
  const escaped = String(name).replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  return String(openTag || "").replace(
    new RegExp(
      `\\s${escaped}\\s*=\\s*(?:"[^"]*"|'[^']*'|[^\\s>]+)`,
      "gi",
    ),
    "",
  );
}

function setAttribute(openTag, name, value) {
  const source = withoutAttribute(openTag, name);
  const selfClosing = /\/\s*>$/.test(source);
  const body = selfClosing
    ? source.replace(/\/\s*>$/, "").trimEnd()
    : source.replace(/>$/, "").trimEnd();
  return `${body} ${name}="${escapeHtml(value)}"${selfClosing ? " />" : ">"}`;
}

function topLevelBlocks(html) {
  const source = String(html || "");
  const blocks = [];
  const stack = [];
  const pattern = /<!--[\s\S]*?-->|<(\/?)([A-Za-z][A-Za-z0-9:-]*)([^>]*)>/g;
  let match;
  while ((match = pattern.exec(source))) {
    const closing = match[1] === "/";
    const rawTag = match[2];
    if (!rawTag) continue;
    const tag = rawTag.toUpperCase();
    if (closing) {
      const stackIndex = stack
        .map((entry) => entry.tag)
        .lastIndexOf(tag);
      if (stackIndex < 0) continue;
      const entry = stack[stackIndex];
      stack.splice(stackIndex);
      if (stack.length === 0) {
        blocks.push({
          tag: entry.tag,
          start: entry.start,
          end: pattern.lastIndex,
          openEnd: entry.openEnd,
          attributes: entry.attributes,
          innerHtml: source.slice(entry.openEnd, match.index),
          outerHtml: source.slice(entry.start, pattern.lastIndex),
        });
      }
      continue;
    }
    const attributes = match[3] || "";
    const selfClosing =
      VOID_TAGS.has(tag) || /\/\s*$/.test(attributes);
    if (stack.length === 0) {
      const entry = {
        tag,
        start: match.index,
        openEnd: pattern.lastIndex,
        attributes,
      };
      if (selfClosing) {
        blocks.push({
          ...entry,
          end: pattern.lastIndex,
          innerHtml: "",
          outerHtml: source.slice(entry.start, pattern.lastIndex),
        });
      } else {
        stack.push(entry);
      }
    } else if (!selfClosing) {
      stack.push({
        tag,
        start: match.index,
        openEnd: pattern.lastIndex,
        attributes,
      });
    }
  }
  return blocks;
}

function blockType(tag, attributes) {
  if (tag === "DIV") {
    if (
      /(?:^|\s)data-mind-map\s*=\s*(?:"true"|'true'|true)/i.test(
        String(attributes || ""),
      )
    ) {
      return "mindMap";
    }
    return attributeValue(attributes, "data-media-role")
      ? "attachmentMedia"
      : "";
  }
  return TAG_TO_BLOCK_TYPE[tag] || "";
}

function blockId(attributes) {
  return attributeValue(attributes, "data-block-id");
}

function galleryItemsFromAttributes(attributes) {
  const encoded = attributeValue(attributes, "data-media-items");
  if (!encoded) return [];
  try {
    const decoded = JSON.parse(decodeURIComponent(encoded));
    if (!Array.isArray(decoded)) return [];
    return decoded.map((item, index) => ({
      index: index + 1,
      attachmentId: String(item?.attachmentId || ""),
      alt: String(item?.alt || ""),
    }));
  } catch (_error) {
    return [];
  }
}

function decodedGalleryItems(attributes) {
  const encoded = attributeValue(attributes, "data-media-items");
  if (!encoded) return [];
  try {
    const decoded = JSON.parse(decodeURIComponent(encoded));
    return Array.isArray(decoded) ? decoded : [];
  } catch (_error) {
    return [];
  }
}

function recommendedGalleryLayout(items) {
  const count = items.length;
  const videoCount = items.filter((item) => item.kind === "video").length;
  if (videoCount > 0) {
    return count === 1
      ? { layout: "single", reason: "Keep one video at full width." }
      : {
          layout: "carousel",
          reason: "Keep multiple videos playable one at a time.",
        };
  }
  if (count <= 1) {
    return { layout: "single", reason: "Keep one photo unhurried." };
  }
  if (count === 2) {
    return {
      layout: "duo",
      reason: "Two photos read clearly side by side.",
    };
  }
  if (count <= 6) {
    return {
      layout: "grid",
      reason: "Three to six photos stay visible together without swiping.",
    };
  }
  return {
    layout: "carousel",
    reason: "Larger groups are easier to browse one at a time.",
  };
}

function buildMediaPlan(blocks, availableMedia) {
  const kinds = new Map(
    availableMedia.map((item) => [item.attachmentId, item.kind]),
  );
  const galleries = [];
  const occurrences = new Map();
  const mediaBlockIndexes = [];
  let lastTextIndex = -1;
  let textBlockCount = 0;
  blocks.forEach((block, blockIndex) => {
    if (String(block.text || "").trim()) {
      lastTextIndex = blockIndex;
      textBlockCount += 1;
    }
    if (
      block.type === "mediaGallery" ||
      block.type === "image" ||
      block.type === "videoAttachment"
    ) {
      mediaBlockIndexes.push(blockIndex);
    }
    if (block.type !== "mediaGallery") return;
    const items = (block.galleryItems || []).map((item) => {
      const kind = kinds.get(item.attachmentId) === "video"
        ? "video"
        : "image";
      const normalized = {
        index: item.index,
        attachmentId: item.attachmentId,
        kind,
        alt: item.alt || "",
      };
      const list = occurrences.get(normalized.attachmentId) || [];
      list.push({
        blockId: block.id,
        itemIndex: normalized.index,
        alt: normalized.alt,
      });
      occurrences.set(normalized.attachmentId, list);
      return normalized;
    });
    const recommendation = recommendedGalleryLayout(items);
    galleries.push({
      blockId: block.id,
      blockIndex,
      layout: block.galleryLayout || "",
      mediaCount: items.length,
      items,
      recommendedLayout: recommendation.layout,
      recommendationReason: recommendation.reason,
    });
  });
  const duplicates = [...occurrences.entries()]
    .filter(([, list]) => list.length > 1)
    .map(([attachmentId, list]) => ({ attachmentId, occurrences: list }));
  const allAtEnd =
    textBlockCount >= 4 &&
    mediaBlockIndexes.length > 0 &&
    mediaBlockIndexes.every((index) => index > lastTextIndex);
  return {
    uniquePhotosAndVideos: availableMedia.filter(
      (item) => item.kind === "image" || item.kind === "video",
    ).length,
    totalGalleryItems: galleries.reduce(
      (sum, gallery) => sum + gallery.mediaCount,
      0,
    ),
    galleries,
    duplicates,
    allAtEnd,
    visualSimilarityAvailable: false,
  };
}

function mediaKind(value, fallback = "file") {
  const kind = String(value || "").trim().toLowerCase();
  return MEDIA_KINDS.has(kind) ? kind : fallback;
}

function mediaTitle(value, fallback) {
  return decodeHtmlText(String(value || "").trim()).slice(0, 180) ||
    fallback;
}

function collectMediaFromHtml(html) {
  const source = String(html || "");
  const items = new Map();
  const add = (item) => {
    const attachmentId = String(item?.attachmentId || "").trim().slice(0, 120);
    if (!attachmentId) return;
    const kind = mediaKind(item.kind);
    const current = items.get(attachmentId);
    items.set(attachmentId, {
      attachmentId,
      kind,
      title: mediaTitle(
        item.title || current?.title,
        kind === "image" ? "Image" : "Attachment",
      ),
      source: String(item.source || current?.source || ""),
      durationMs: Math.max(
        0,
        Number(item.durationMs || current?.durationMs) || 0,
      ),
    });
  };

  topLevelBlocks(source).forEach((block) => {
    const type = blockType(block.tag, block.attributes);
    if (type === "mediaGallery") {
      decodedGalleryItems(block.attributes).forEach((item) => {
        add({
          attachmentId: item?.attachmentId,
          kind: "image",
          title: item?.alt || "Image",
          source: item?.src || "",
        });
      });
      return;
    }
    const attachmentId = attributeValue(
      block.attributes,
      "data-attachment-id",
    );
    if (!attachmentId) return;
    if (type === "image") {
      add({
        attachmentId,
        kind: "image",
        title: attributeValue(block.attributes, "alt") || "Image",
        source: attributeValue(block.attributes, "src"),
      });
    } else if (type === "videoAttachment") {
      add({
        attachmentId,
        kind: "video",
        title:
          attributeValue(block.attributes, "data-caption") || "Video",
        source: attributeValue(block.attributes, "src"),
      });
    } else if (type === "attachmentMedia") {
      add({
        attachmentId,
        kind: attributeValue(block.attributes, "data-media-role"),
        title:
          attributeValue(block.attributes, "data-title") || "Attachment",
        durationMs: Number(
          attributeValue(block.attributes, "data-duration-ms"),
        ),
      });
    }
  });

  const tagPattern = /<(img|video|div)\b([^>]*)>/gi;
  let match;
  while ((match = tagPattern.exec(source))) {
    const tag = match[1].toUpperCase();
    const attributes = match[2] || "";
    const attachmentId = attributeValue(attributes, "data-attachment-id");
    if (!attachmentId) continue;
    if (tag === "IMG") {
      add({
        attachmentId,
        kind: "image",
        title:
          attributeValue(attributes, "alt") ||
          attributeValue(attributes, "title") ||
          "Image",
        source: attributeValue(attributes, "src"),
      });
    } else if (tag === "VIDEO") {
      add({
        attachmentId,
        kind: "video",
        title:
          attributeValue(attributes, "data-caption") || "Video",
        source: attributeValue(attributes, "src"),
      });
    } else if (
      attributeValue(attributes, "data-media-role")
    ) {
      add({
        attachmentId,
        kind: attributeValue(attributes, "data-media-role"),
        title:
          attributeValue(attributes, "data-title") || "Attachment",
        durationMs: Number(
          attributeValue(attributes, "data-duration-ms"),
        ),
      });
    }
  }
  return [...items.values()];
}

export function buildAiSnapshot(html, options = {}) {
  const source = ensureBlockIdsInHtml(String(html || ""));
  const blocks = topLevelBlocks(source)
    .map((block) => {
      const id = blockId(block.attributes);
      const type = blockType(block.tag, block.attributes);
      if (!id || !type) return null;
      const mindMap =
        type === "mindMap"
          ? normalizeMindMap(
              decodeMindMapTree(
                attributeValue(
                  block.attributes,
                  "data-mind-map-tree",
                ),
              ),
            )
          : null;
      return {
        id,
        type,
        ...(type === "heading"
          ? {
              headingLevel:
                block.tag === "H1"
                  ? 1
                  : block.tag === "H2"
                    ? 2
                    : 3,
            }
          : {}),
        role: attributeValue(
          block.attributes,
          "data-component-role",
        ),
        text:
          type === "mediaGallery" ||
          type === "attachmentMedia" ||
          type === "image" ||
          type === "videoAttachment"
            ? ""
            : type === "mindMap"
              ? mindMapOutline(mindMap)
              : inlinePlainText(block.innerHtml),
        ...(mindMap
          ? {
              mindMap,
              mindMapTitle: mindMap.root.text,
            }
          : {}),
        galleryLayout: attributeValue(
          block.attributes,
          "data-media-layout",
        ),
        mediaCount: type === "mediaGallery"
          ? galleryItemsFromAttributes(block.attributes).length
          : 0,
        ...(type === "mediaGallery"
          ? {
              galleryItems: galleryItemsFromAttributes(
                block.attributes,
              ),
            }
          : {}),
      };
    })
    .filter(Boolean);
  const availableMedia = collectMediaFromHtml(source).map((item) => ({
    attachmentId: item.attachmentId,
    kind: item.kind,
    title: item.title,
  }));
  return {
    documentId: String(options.documentId || ""),
    documentHash: documentHash(source),
    selection: options.selection || {
      blockId: "",
      from: 0,
      to: 0,
      text: "",
    },
    blocks,
    availableMedia,
    mediaPlan: buildMediaPlan(blocks, availableMedia),
    availableThemes: Array.isArray(options.availableThemes)
      ? options.availableThemes
      : [
          "plain",
          "sakura-paper",
          "journal-cream",
          "quiet-rose",
          "graphite-night",
        ],
    availableStylePresets: Array.isArray(options.availableStylePresets)
      ? options.availableStylePresets
      : [],
    availablePageTemplates: Array.isArray(options.availablePageTemplates)
      ? options.availablePageTemplates
      : [],
    pageTemplateGuides: Array.isArray(options.pageTemplateGuides)
      ? options.pageTemplateGuides
      : [],
  };
}

function findBlock(html, id) {
  return topLevelBlocks(html).find(
    (block) => blockId(block.attributes) === id,
  );
}

function replaceBlockTag(html, block, nextTag) {
  const openTag = html.slice(block.start, block.openEnd);
  const nextOpenTag = openTag.replace(
    new RegExp(`^<${block.tag}\\b`, "i"),
    `<${nextTag}`,
  );
  const closeTag = `</${block.tag.toLowerCase()}>`;
  const nextCloseTag = `</${nextTag}>`;
  const closeStart = block.end - closeTag.length;
  const nextBlock = openTag.length === block.end - block.start
    ? nextOpenTag
    : `${nextOpenTag}${block.innerHtml}${nextCloseTag}`;
  return (
    html.slice(0, block.start) +
    nextBlock +
    html.slice(block.end)
  );
}

function replaceOpeningAttribute(html, block, name, value) {
  const openTag = html.slice(block.start, block.openEnd);
  const nextOpenTag = setAttribute(openTag, name, value);
  return (
    html.slice(0, block.start) +
    nextOpenTag +
    html.slice(block.openEnd)
  );
}

function removeOpeningAttribute(html, block, name) {
  const openTag = html.slice(block.start, block.openEnd);
  return (
    html.slice(0, block.start) +
    withoutAttribute(openTag, name) +
    html.slice(block.openEnd)
  );
}

const INLINE_ENTITIES = new Map([
  ["&nbsp;", " "],
  ["&amp;", "&"],
  ["&lt;", "<"],
  ["&gt;", ">"],
  ["&quot;", "\""],
  ["&#39;", "'"],
]);

function decodeInlineToken(token) {
  let text = "";
  const map = [];
  let index = 0;
  while (index < token.length) {
    if (token[index] === "&") {
      const end = token.indexOf(";", index + 1);
      if (end > index && end - index <= 8) {
        const entity = token.slice(index, end + 1).toLowerCase();
        const value = INLINE_ENTITIES.get(entity);
        if (value !== undefined) {
          text += value;
          map.push({ start: index, end: end + 1 });
          index = end + 1;
          continue;
        }
      }
    }
    text += token[index];
    map.push({ start: index, end: index + 1 });
    index += 1;
  }
  return { text, map };
}

function inlineTextSegments(innerHtml) {
  const source = String(innerHtml || "");
  const segments = [];
  const tokenPattern = /<[^>]*>|[^<]+/g;
  let offset = 0;
  let match;
  while ((match = tokenPattern.exec(source)) !== null) {
    const raw = match[0];
    if (raw.startsWith("<")) continue;
    const decoded = decodeInlineToken(raw);
    segments.push({
      raw,
      rawStart: match.index,
      rawEnd: match.index + raw.length,
      text: decoded.text,
      map: decoded.map,
      start: offset,
      end: offset + decoded.text.length,
    });
    offset += decoded.text.length;
  }
  return { source, segments, textLength: offset };
}

function inlineDecodedText(innerHtml) {
  return inlineTextSegments(innerHtml).segments
    .map((segment) => segment.text)
    .join("");
}

function inlinePlainText(innerHtml) {
  const spaced = String(innerHtml || "")
    .replace(/<br\s*\/?>/gi, " ")
    .replace(
      /<\/?(?:article|blockquote|div|figcaption|figure|h[1-6]|li|ol|p|section|table|tbody|td|th|thead|tr|ul)\b[^>]*>/gi,
      " ",
    );
  return inlineDecodedText(spaced).replace(/\s+/g, " ").trim();
}

function replaceInlineText(innerHtml, from, to, replacement) {
  const parsed = inlineTextSegments(innerHtml);
  if (from < 0 || to < from || to > parsed.textLength) {
    return { ok: false, error: "The text patch is outside this block." };
  }
  if (from === to && parsed.segments.length === 0) {
    return { ok: true, innerHtml: escapeHtml(replacement) };
  }
  let segment = null;
  if (from === to) {
    segment = parsed.segments.find(
      (item) => from >= item.start && from < item.end,
    ) || (
      from === parsed.textLength
        ? parsed.segments[parsed.segments.length - 1]
        : null
    );
  } else {
    segment = parsed.segments.find(
      (item) => from >= item.start && to <= item.end,
    );
  }
  if (!segment) {
    return {
      ok: false,
      error:
        "The text patch crosses inline formatting or a link. " +
        "Choose a smaller exact phrase or replace the whole block.",
    };
  }
  const localFrom = from - segment.start;
  const localTo = to - segment.start;
  const rawStart =
    localFrom < segment.map.length
      ? segment.map[localFrom].start
      : segment.raw.length;
  const rawEnd =
    localTo > localFrom
      ? segment.map[localTo - 1].end
      : rawStart;
  const nextRaw =
    segment.raw.slice(0, rawStart) +
    escapeHtml(String(replacement ?? "")) +
    segment.raw.slice(rawEnd);
  return {
    ok: true,
    innerHtml:
      parsed.source.slice(0, segment.rawStart) +
      nextRaw +
      parsed.source.slice(segment.rawEnd),
  };
}

function replaceBlockText(html, block, operation) {
  if (!TEXT_BLOCK_TAGS.has(block.tag)) {
    return {
      ok: false,
      error: "Text rewrite is available only for text blocks.",
    };
  }
  let nextInnerHtml = escapeHtml(operation.text);
  if (operation.from !== undefined && operation.to !== undefined) {
    const patched = replaceInlineText(
      block.innerHtml,
      operation.from,
      operation.to,
      operation.text,
    );
    if (!patched.ok) return patched;
    nextInnerHtml = patched.innerHtml;
  } else if (operation.find !== undefined) {
    const current = inlineDecodedText(block.innerHtml);
    const first = current.indexOf(operation.find);
    if (first < 0) {
      return {
        ok: false,
        error: "The exact text patch target was not found.",
      };
    }
    if (current.indexOf(operation.find, first + 1) >= 0) {
      return {
        ok: false,
        error:
          "The exact text patch target is ambiguous; include more context.",
      };
    }
    const patched = replaceInlineText(
      block.innerHtml,
      first,
      first + operation.find.length,
      operation.text,
    );
    if (!patched.ok) return patched;
    nextInnerHtml = patched.innerHtml;
  }
  const nextBlock =
    html
      .slice(block.start, block.openEnd) +
    nextInnerHtml +
    `</${block.tag.toLowerCase()}>`;
  return {
    ok: true,
    html: html.slice(0, block.start) + nextBlock + html.slice(block.end),
  };
}

function operationLabel(operation, snapshot) {
  if (operation.op === "set_theme") {
    return `Style · ${operation.themeId}`;
  }
  if (operation.op === "set_style_preset") {
    return `Style · ${operation.presetId}`;
  }
  if (operation.op === "run_smart_layout") {
    return "Style · Smart Layout";
  }
  if (operation.op === "no_change") {
    return "";
  }
  if (operation.op === "apply_page_template") {
    const intent = operation.designIntent &&
      operation.designIntent !== "balanced"
      ? ` · ${operation.designIntent}`
      : "";
    return `Template · ${operation.templateId} · ${operation.colorMode || "light"}${intent}`;
  }
  if (operation.op === "remove_page_format") {
    return "Template · Plain";
  }
  if (operation.op === "insert_mind_map") {
    return "Mind map · Generate";
  }
  if (operation.op === "replace_mind_map") {
    return "Mind map · Rebuild";
  }
  if (operation.op === "expand_mind_map") {
    return `Mind map · Add ${operation.items.length} subtopic${
      operation.items.length === 1 ? "" : "s"
    }`;
  }
  if (operation.op === "set_block_type") {
    return `Block · ${operation.type}`;
  }
  if (operation.op === "set_component_role") {
    return `Block · ${operation.role || "Body"}`;
  }
  if (operation.op === "insert_component") {
    return `Insert · ${operation.component}`;
  }
  if (operation.op === "replace_with_component") {
    return `Replace · ${operation.component}`;
  }
  if (operation.op === "set_gallery_layout") {
    return `Photos · ${operation.layout}`;
  }
  if (operation.op === "set_gallery_item_caption") {
    return `Photos · Caption ${operation.itemIndex}`;
  }
  if (operation.op === "apply_gallery_item_polish") {
    return `Photo ${operation.itemIndex} · Style`;
  }
  if (operation.op === "apply_safe_polish") {
    return `Polish · ${operation.scope}`;
  }
  if (operation.op === "insert_table") {
    return `Insert · ${operation.rows}×${operation.columns} table`;
  }
  if (operation.op === "insert_media") {
    const media = (snapshot?.availableMedia || []).find(
      (item) => item.attachmentId === operation.attachmentId,
    );
    const label = media?.title
      ? ` · ${media.title}`
      : "";
    return `Media · ${operation.kind}${label}`;
  }
  if (operation.op === "move_block") {
    return "Layout · Reorder block";
  }
  if (operation.op === "merge_blocks") {
    return "Flow · Merge paragraphs";
  }
  if (operation.op === "split_paragraph") {
    const headings = operation.segments.filter((segment) => segment.heading);
    return headings.length
      ? `Split · paragraph + ${headings.length} heading${headings.length === 1 ? "" : "s"}`
      : "Split · paragraph";
  }
  if (operation.op === "insert_title") {
    return "Insert · title";
  }
  if (operation.op === "insert_heading") {
    return `Insert · heading ${operation.level || 2}`;
  }
  if (operation.op === "insert_draft") {
    return "Draft · Insert";
  }
  if (operation.op === "replace_text") {
    return operation.find !== undefined
      ? "Text · Patch"
      : "Text · Rewrite";
  }
  if (operation.op === "suggest_title") {
    return "";
  }
  if (operation.op === "suggest_summary") {
    return "";
  }
  if (operation.op === "suggest_proofreading") {
    return "";
  }
  if (operation.op === "suggest_media_review") {
    return "";
  }
  if (operation.op === "suggest_metadata") {
    return "";
  }
  if (operation.op === "suggest_version") {
    return "";
  }
  if (operation.op === "suggest_draft") {
    return "";
  }
  return operation.op;
}

function operationGroupKey(op) {
  if (
    ["insert_mind_map", "replace_mind_map", "expand_mind_map"].includes(op)
  ) {
    return "mindmap";
  }
  if (
    [
      "set_theme",
      "set_style_preset",
      "run_smart_layout",
      "apply_page_template",
      "remove_page_format",
      "set_block_type",
      "set_component_role",
      "set_gallery_layout",
      "move_block",
    ].includes(op)
  ) {
    return "layout";
  }
  if (
    op === "insert_media" ||
    op === "set_gallery_item_caption"
  ) {
    return "media";
  }
  if (
    [
      "insert_component",
      "replace_with_component",
      "insert_table",
      "insert_title",
      "insert_heading",
      "merge_blocks",
      "split_paragraph",
      "insert_draft",
      "replace_text",
    ].includes(op)
  ) {
    return "content";
  }
  if (
    ["apply_gallery_item_polish", "apply_safe_polish"].includes(op)
  ) {
    return "polish";
  }
  if (op.startsWith("suggest_")) return "suggestions";
  return "content";
}

function operationGroups(operations, labels) {
  const groups = new Map(
    OPERATION_GROUPS.map(([key, label]) => [
      key,
      { key, label, labels: [] },
    ]),
  );
  operations.forEach((operation, index) => {
    const label = labels[index];
    if (!label) return;
    groups.get(operationGroupKey(operation.op))?.labels.push(label);
  });
  return [...groups.values()].filter((group) => group.labels.length);
}

function simpleTableHtml(rows, columns) {
  const rowHtml = Array.from({ length: rows }, () =>
    `<tr>${Array.from(
      { length: columns },
      () => "<td><p></p></td>",
    ).join("")}</tr>`
  ).join("");
  return (
    '<table class="journal-simple-table" data-simple-table="true">' +
    `<tbody>${rowHtml}</tbody></table>`
  );
}

function semanticComponentHtml(block, operation) {
  const blockIdAttribute = operation.blockId
    ? ` data-block-id="${escapeHtml(operation.blockId)}"`
    : "";
  const polishId = block
    ? attributeValue(block.attributes, "data-polish-id")
    : "";
  const polishIdAttribute = polishId
    ? ` data-polish-id="${escapeHtml(polishId)}"`
    : "";
  if (operation.component === "steps") {
    const items = operation.items
      .map((item) => `<li><p>${escapeHtml(item)}</p></li>`)
      .join("");
    return `<ol${blockIdAttribute} data-component-role="steps"${polishIdAttribute}>${items}</ol>`;
  }
  if (operation.component === "contents") {
    const items = operation.items
      .map((item) =>
        `<li data-component-role="contents-item"><p>${escapeHtml(item)}</p></li>`
      )
      .join("");
    return `<ul${blockIdAttribute} data-component-role="contents"${polishIdAttribute}>${items}</ul>`;
  }
  if (
    operation.component === "timeline" ||
    operation.component === "route" ||
    operation.component === "dialogue" ||
    operation.component === "checklist" ||
    operation.component === "budget" ||
    operation.component === "before-after"
  ) {
    const ordered =
      operation.component === "timeline" ||
      operation.component === "route";
    const tag = ordered ? "ol" : "ul";
    const items = operation.items
      .map((item) => `<li><p>${escapeHtml(item)}</p></li>`)
      .join("");
    return `<${tag}${blockIdAttribute} data-component-role="${escapeHtml(operation.component)}"${polishIdAttribute}>${items}</${tag}>`;
  }
  if (operation.component === "callout") {
    return (
      `<blockquote${blockIdAttribute} ` +
      `data-component-role="callout"${polishIdAttribute}>` +
      `<p>${escapeHtml(operation.text)}</p></blockquote>`
    );
  }
  if (operation.component === "quote") {
    return (
      `<blockquote${blockIdAttribute} ` +
      `data-component-role="quote"${polishIdAttribute}>` +
      `<p>${escapeHtml(operation.text)}</p></blockquote>`
    );
  }
  if (operation.component === "warning") {
    return (
      `<blockquote${blockIdAttribute} ` +
      `data-component-role="warning"${polishIdAttribute}>` +
      `<p>${escapeHtml(operation.text)}</p></blockquote>`
    );
  }
  if (
    operation.component === "fold" ||
    operation.component === "word-card"
  ) {
    const lines = String(operation.text || "")
      .split(/\n+/)
      .map((line) => line.trim())
      .filter(Boolean);
    const title = lines.shift() || "";
    const body = lines.join("\n");
    if (operation.component === "fold") {
      return (
        `<details${blockIdAttribute} data-component-role="fold"` +
        `${polishIdAttribute}><summary>${escapeHtml(title)}</summary>` +
        `<p>${escapeHtml(body).replace(/\n/g, "<br>")}</p></details>`
      );
    }
    return (
      `<div${blockIdAttribute} data-component-role="word-card"` +
      `${polishIdAttribute}><strong>${escapeHtml(title)}</strong>` +
      `<p>${escapeHtml(body).replace(/\n/g, "<br>")}</p></div>`
    );
  }
  if (operation.component === "media-slot") {
    return (
      `<p${blockIdAttribute} data-component-role="media-slot"` +
      `${polishIdAttribute}>` +
      `${escapeHtml(operation.text || "Photo / video slot")}</p>`
    );
  }
  if (operation.component === "ornament") {
    const variant = String(operation.variant || "").trim();
    const snippet = variant ? findSafeOrnament(variant) : null;
    if (snippet) {
      return (
        `<div${blockIdAttribute} data-component-role="ornament" ` +
        `data-ornament-variant="${escapeHtml(snippet.id)}" ` +
        `aria-hidden="true"${polishIdAttribute}>` +
        snippet.html +
        "</div>"
      );
    }
    return (
      `<div${blockIdAttribute} data-component-role="ornament" ` +
      `aria-hidden="true"${polishIdAttribute}>` +
      `<svg viewBox="0 0 120 24" width="120" height="24">` +
      `<path d="M3 18C22 5 37 5 53 14C66 21 81 20 117 6" ` +
      `fill="none" stroke="currentColor" stroke-width="1.4" ` +
      `stroke-linecap="round" opacity=".55"/>` +
      `<circle cx="57" cy="15" r="2.4" fill="currentColor" ` +
      `opacity=".55"/></svg></div>`
    );
  }
  let innerHtml = escapeHtml(operation.text).replace(/\n/g, "<br>");
  if (block && operation.text === "") {
    innerHtml = TEXT_BLOCK_TAGS.has(block.tag)
      ? block.innerHtml
      : escapeHtml(plainText(block.innerHtml));
  }
  return `<p${blockIdAttribute} data-component-role="${escapeHtml(operation.component)}"${polishIdAttribute}>${innerHtml}</p>`;
}

function insertedMediaHtml(media, blockId) {
  const attachmentId = escapeHtml(media.attachmentId);
  const title = escapeHtml(media.title);
  if (media.kind === "image") {
    return (
      `<img data-block-id="${escapeHtml(blockId)}" ` +
      `data-attachment-id="${attachmentId}" ` +
      (media.source
        ? `src="${escapeHtml(media.source)}" `
        : "") +
      `alt="${title}">`
    );
  }
  if (media.kind === "video") {
    return (
      `<video data-block-id="${escapeHtml(blockId)}" ` +
      `data-attachment-id="${attachmentId}" ` +
      (media.source
        ? `src="${escapeHtml(media.source)}" `
        : "") +
      `data-caption="${title}" controls="controls" ` +
      `playsinline="playsinline" preload="metadata"></video>`
    );
  }
  return (
    `<div data-block-id="${escapeHtml(blockId)}" ` +
    `data-attachment-id="${attachmentId}" ` +
    `data-media-role="${escapeHtml(media.kind)}" ` +
    `data-title="${title}" ` +
    `data-duration-ms="${Math.max(0, Number(media.durationMs) || 0)}"></div>`
  );
}

function movedBlockHtml(html, blockId, afterBlockId) {
  const moving = findBlock(html, blockId);
  if (!moving) {
    return {
      ok: false,
      error: `Block ${blockId} is not part of this post.`,
    };
  }
  if (!findBlock(html, afterBlockId)) {
    return {
      ok: false,
      error: `Block ${afterBlockId} is not part of this post.`,
    };
  }
  const segment = html.slice(moving.start, moving.end);
  const withoutBlock =
    html.slice(0, moving.start) + html.slice(moving.end);
  const anchor = findBlock(withoutBlock, afterBlockId);
  if (!anchor) {
    return {
      ok: false,
      error: `Block ${afterBlockId} is not part of this post.`,
    };
  }
  return {
    ok: true,
    html:
      withoutBlock.slice(0, anchor.end) +
      segment +
      withoutBlock.slice(anchor.end),
  };
}

function isMindMapBlock(block) {
  return Boolean(block) &&
    block.tag === "DIV" &&
    attributeValue(block.attributes, "data-mind-map") === "true";
}

function replaceMindMapBlockHtml(html, block, tree) {
  const opening = setAttribute(
    html.slice(block.start, block.openEnd),
    "data-mind-map-tree",
    encodeMindMapTree(tree),
  );
  return (
    html.slice(0, block.start) +
    opening +
    mindMapHtml(tree) +
    "</div>" +
    html.slice(block.end)
  );
}

function localizedTextPatchError(operations) {
  const rangesByBlock = new Map();
  const wholeBlocks = new Set();
  for (const operation of operations) {
    if (operation.op !== "replace_text") continue;
    if (operation.from === undefined || operation.to === undefined) {
      wholeBlocks.add(operation.blockId);
      continue;
    }
    const ranges = rangesByBlock.get(operation.blockId) || [];
    ranges.push({ from: operation.from, to: operation.to });
    rangesByBlock.set(operation.blockId, ranges);
  }
  for (const [blockId, ranges] of rangesByBlock) {
    if (wholeBlocks.has(blockId)) {
      return (
        "Do not combine a whole-block rewrite with localized text patches " +
        "for the same block."
      );
    }
    ranges.sort((left, right) => left.from - right.from);
    for (let index = 1; index < ranges.length; index += 1) {
      if (ranges[index].from < ranges[index - 1].to) {
        return (
          "Localized text patches overlap in block " +
          `${blockId}; make each find target distinct.`
        );
      }
    }
  }
  return "";
}

function compactContentsText(value) {
  return String(value || "")
    .replace(/\s+/g, " ")
    .trim()
    .toLocaleLowerCase();
}

function bindContentsTargets(html) {
  const blocks = topLevelBlocks(html);
  const headings = blocks
    .filter((block) => {
      const type = blockType(block.tag, block.attributes);
      const level = block.tag === "H2" ? 2 : block.tag === "H3" ? 3 : 0;
      return type === "heading" && level >= 2 && blockId(block.attributes);
    })
    .map((block) => ({
      id: blockId(block.attributes),
      text: plainText(block.innerHtml),
      start: block.start,
    }));
  const contentsBlocks = blocks
    .filter(
      (block) =>
        block.tag === "UL" &&
        attributeValue(block.attributes, "data-component-role") ===
          "contents",
    )
    .reverse();
  let result = html;
  for (const block of contentsBlocks) {
    const candidates = headings.filter(
      (heading) => heading.start > block.start,
    );
    const candidateIds = new Set(
      candidates.map((heading) => heading.id),
    );
    const candidatesByText = new Map();
    for (const heading of candidates) {
      const key = compactContentsText(heading.text);
      if (!key) continue;
      const matches = candidatesByText.get(key) || [];
      matches.push(heading.id);
      candidatesByText.set(key, matches);
    }
    const rawItems = [];
    const itemPattern = /<li\b([^>]*)>([\s\S]*?)<\/li>/gi;
    let match;
    while ((match = itemPattern.exec(block.innerHtml))) {
      rawItems.push({
        open: `<li${match[1]}>`,
        innerHtml: match[2],
        text: plainText(match[2]),
        target: attributeValue(match[1], "data-toc-target"),
        stale: false,
      });
    }
    const used = new Set();
    for (const item of rawItems) {
      if (item.target && candidateIds.has(item.target)) {
        used.add(item.target);
      } else {
        if (item.target) item.stale = true;
        item.target = "";
      }
    }
    for (const item of rawItems) {
      if (item.target) continue;
      const matches =
        candidatesByText.get(compactContentsText(item.text)) || [];
      if (matches.length === 1 && !used.has(matches[0])) {
        item.target = matches[0];
        used.add(item.target);
      }
    }
    const pending = rawItems.filter(
      (item) => !item.target && !item.stale && item.text,
    );
    const remaining = candidates.filter((heading) => !used.has(heading.id));
    if (pending.length && pending.length === remaining.length) {
      pending.forEach((item, index) => {
        item.target = remaining[index].id;
        used.add(item.target);
      });
    }
    const bound = rawItems.filter(
      (item) => item.target && !item.stale && item.text,
    );
    if (!bound.length) {
      result =
        result.slice(0, block.start) +
        result.slice(block.end);
      continue;
    }
    const nextOpen = `<ul${block.attributes}>`;
    const body = bound.map((item) => {
      let open = setAttribute(
        item.open,
        "data-component-role",
        "contents-item",
      );
      open = setAttribute(open, "data-toc-target", item.target);
      return `${open}${item.innerHtml}</li>`;
    }).join("");
    result =
      result.slice(0, block.start) +
      `${nextOpen}${body}</ul>` +
      result.slice(block.end);
  }
  return result;
}

export function planCommand(
  snapshot,
  commandPlan,
  beforeState,
  options = {},
) {
  const normalized = normalizeCommandPlan(commandPlan, snapshot);
  if (!normalized.ok) return failure(normalized.error);
  const patchError = localizedTextPatchError(
    normalized.plan.operations,
  );
  if (patchError) return failure(patchError);

  let nextHtml = ensureBlockIdsInHtml(String(beforeState?.html || ""));
  const nextThemeId = String(beforeState?.themeId || "");
  const nextThemeCss = String(beforeState?.themeCss || "");
  const nextPolishRules = {
    ...(beforeState?.polishRules || {}),
  };
  const suggestions = [];
  const operationLabels = [];
  const changedSections = [];
  let selectedThemeId = nextThemeId;
  let selectedStylePresetId = "";
  let selectedPageTemplateId = "";
  let selectedPageColorMode = "";
  let selectedPageDesignIntent = "";
  let removePageFormat = false;
  let runSmartLayout = false;
  let changedText = false;
  const insertionTails = new Map();
  const polishId =
    typeof options.nextPolishId === "function"
      ? options.nextPolishId
      : createPolishId;

  for (
    let operationIndex = 0;
    operationIndex < normalized.plan.operations.length;
    operationIndex += 1
  ) {
    const operation = normalized.plan.operations[operationIndex];
    operationLabels.push(operationLabel(operation, snapshot));
    if (operation.op === "set_theme") {
      selectedThemeId = operation.themeId;
      changedSections.push({ kind: "theme", id: operation.themeId });
      continue;
    }
    if (operation.op === "set_style_preset") {
      selectedStylePresetId = operation.presetId;
      changedSections.push({
        kind: "style-preset",
        id: operation.presetId,
      });
      continue;
    }
    if (operation.op === "run_smart_layout") {
      runSmartLayout = true;
      changedSections.push({ kind: "smart-layout" });
      continue;
    }
    if (operation.op === "remove_page_format") {
      removePageFormat = true;
      changedSections.push({ kind: "plain" });
      continue;
    }
    if (operation.op === "insert_mind_map") {
      const anchor = operation.afterBlockId
        ? findBlock(nextHtml, operation.afterBlockId)
        : null;
      if (operation.afterBlockId && !anchor) {
        return failure(
          `The mind-map anchor ${operation.afterBlockId} is unavailable.`,
        );
      }
      const tree = mindMapFromOutline(
        operation.title,
        operation.outline,
      );
      const newBlockId = createBlockId();
      const blockHtml =
        `<div data-block-id="${escapeHtml(newBlockId)}" ` +
        `class="sakura-mind-map" data-mind-map="true" ` +
        `data-mind-map-tree="${encodeMindMapTree(tree)}">` +
        mindMapHtml(tree) +
        "</div>";
      nextHtml = anchor
        ? nextHtml.slice(0, anchor.end) +
          blockHtml +
          nextHtml.slice(anchor.end)
        : nextHtml + blockHtml;
      changedSections.push({
        kind: "mindmap",
        id: newBlockId,
        action: "insert",
      });
      changedText = true;
      continue;
    }
    if (operation.op === "replace_mind_map") {
      const block = findBlock(nextHtml, operation.blockId);
      if (!isMindMapBlock(block)) {
        return failure("The selected mind map is unavailable.");
      }
      const tree = mindMapFromOutline(
        operation.title,
        operation.outline,
      );
      nextHtml = replaceMindMapBlockHtml(nextHtml, block, tree);
      changedSections.push({
        kind: "mindmap",
        id: operation.blockId,
        action: "replace",
      });
      changedText = true;
      continue;
    }
    if (operation.op === "expand_mind_map") {
      const block = findBlock(nextHtml, operation.blockId);
      if (!isMindMapBlock(block)) {
        return failure("The selected mind map is unavailable.");
      }
      const currentTree = decodeMindMapTree(
        attributeValue(block.attributes, "data-mind-map-tree"),
      );
      const expanded = applyMindMapOperations(
        currentTree,
        operation.items.map((text) => ({
          action: "insert",
          parentId: operation.nodeId,
          text,
        })),
      );
      if (!expanded.ok) return failure(expanded.error);
      nextHtml = replaceMindMapBlockHtml(
        nextHtml,
        block,
        expanded.tree,
      );
      changedSections.push({
        kind: "mindmap",
        id: operation.blockId,
        action: "expand",
        nodeId: operation.nodeId,
        added: operation.items.length,
      });
      changedText = true;
      continue;
    }
    if (operation.op === "apply_page_template") {
      selectedPageTemplateId = operation.templateId;
      selectedPageColorMode = operation.colorMode || "light";
      selectedPageDesignIntent = operation.designIntent || "balanced";
      changedSections.push({
        kind: "page-template",
        id: operation.templateId,
        operationIndex,
        colorMode: selectedPageColorMode,
        designIntent: selectedPageDesignIntent,
      });
      continue;
    }
    if (operation.op === "no_change") {
      continue;
    }
    if (operation.op === "suggest_title") {
      suggestions.push({ kind: "title", text: operation.text });
      continue;
    }
    if (operation.op === "suggest_summary") {
      if (!operation.variant && !operation.sourceBlockIds) {
        suggestions.push({ kind: "summary", text: operation.text });
      } else {
        const blocks = Array.isArray(snapshot?.blocks)
          ? snapshot.blocks
          : [];
        const positions = new Map(
          blocks.map((block, index) => [String(block.id || ""), index]),
        );
        suggestions.push({
          kind: "summary",
          variant: operation.variant || "",
          text: operation.text,
          ...(Array.isArray(operation.items)
            ? { items: operation.items.slice() }
            : {}),
          sourceBlockIds: (operation.sourceBlockIds || []).slice(),
          sourceBlocks: (operation.sourceBlockIds || []).map((id) => {
            const index = positions.get(String(id));
            const block = index === undefined ? null : blocks[index];
            return {
              id,
              label: index === undefined ? id : `Block ${index + 1}`,
              type: String(block?.type || ""),
              excerpt: String(block?.text || "")
                .replace(/\s+/g, " ")
                .trim()
                .slice(0, 140),
            };
          }),
        });
      }
      continue;
    }
    if (operation.op === "suggest_draft") {
      suggestions.push({ kind: "draft", text: operation.text });
      continue;
    }
    if (operation.op === "suggest_proofreading") {
      const blocks = Array.isArray(snapshot?.blocks)
        ? snapshot.blocks
        : [];
      const positions = new Map(
        blocks.map((block, index) => [String(block.id || ""), index]),
      );
      suggestions.push({
        kind: "finding",
        category: operation.category,
        severity: operation.severity,
        text: operation.message,
        sourceBlockIds: operation.blockIds.slice(),
        sourceBlocks: operation.blockIds.map((id) => {
          const index = positions.get(String(id));
          const block = index === undefined ? null : blocks[index];
          return {
            id,
            label: index === undefined ? id : `Block ${index + 1}`,
            type: String(block?.type || ""),
            excerpt: String(block?.text || "")
              .replace(/\s+/g, " ")
              .trim()
              .slice(0, 140),
          };
        }),
      });
      continue;
    }
    if (operation.op === "suggest_media_review") {
      const blocks = Array.isArray(snapshot?.blocks)
        ? snapshot.blocks
        : [];
      const positions = new Map(
        blocks.map((block, index) => [String(block.id || ""), index]),
      );
      suggestions.push({
        kind: "finding",
        category: `media-${operation.issue}`,
        severity: operation.severity,
        text: operation.message,
        sourceBlockIds: operation.blockIds.slice(),
        sourceBlocks: operation.blockIds.map((id) => {
          const index = positions.get(String(id));
          const block = index === undefined ? null : blocks[index];
          return {
            id,
            label: index === undefined ? id : `Block ${index + 1}`,
            type: String(block?.type || ""),
            excerpt: String(block?.text || "")
              .replace(/\s+/g, " ")
              .trim()
              .slice(0, 140),
          };
        }),
      });
      continue;
    }
    if (operation.op === "suggest_metadata") {
      const blocks = Array.isArray(snapshot?.blocks)
        ? snapshot.blocks
        : [];
      const positions = new Map(
        blocks.map((block, index) => [String(block.id || ""), index]),
      );
      suggestions.push({
        kind: "metadata",
        metadataKind: operation.kind,
        text: operation.value,
        sourceBlockIds: operation.sourceBlockIds.slice(),
        sourceBlocks: operation.sourceBlockIds.map((id) => {
          const index = positions.get(String(id));
          const block = index === undefined ? null : blocks[index];
          return {
            id,
            label: index === undefined ? id : `Block ${index + 1}`,
            type: String(block?.type || ""),
            excerpt: String(block?.text || "")
              .replace(/\s+/g, " ")
              .trim()
              .slice(0, 140),
          };
        }),
      });
      continue;
    }
    if (operation.op === "suggest_version") {
      suggestions.push({
        kind: "version",
        variant: operation.variant,
        text: operation.text,
      });
      continue;
    }
    if (operation.op === "insert_title") {
      const titleHtml =
        `<h1 data-block-id="${createBlockId()}">` +
        `${escapeHtml(operation.text)}</h1>`;
      const first = topLevelBlocks(nextHtml)[0];
      const offset = first ? first.start : 0;
      nextHtml =
        nextHtml.slice(0, offset) +
        titleHtml +
        nextHtml.slice(offset);
      changedText = true;
      changedSections.push({ kind: "text", id: "title" });
      continue;
    }
    if (operation.op === "insert_heading") {
      const anchorId =
        insertionTails.get(operation.afterBlockId) ||
        operation.afterBlockId;
      const anchor = findBlock(nextHtml, anchorId);
      if (!anchor) {
        return failure(
          `Block ${operation.afterBlockId} is not part of this post.`,
        );
      }
      const tag = Number(operation.level) === 3 ? "h3" : "h2";
      const headingId = createBlockId();
      const headingHtml =
        `<${tag} data-block-id="${headingId}">` +
        `${escapeHtml(operation.text)}</${tag}>`;
      nextHtml =
        nextHtml.slice(0, anchor.end) +
        headingHtml +
        nextHtml.slice(anchor.end);
      insertionTails.set(operation.afterBlockId, headingId);
      changedText = true;
      changedSections.push({
        kind: "heading",
        id: operation.afterBlockId,
        blockId: headingId,
        operationIndex,
        action: "insert",
        level: Number(operation.level) === 3 ? 3 : 2,
      });
      continue;
    }
    if (operation.op === "split_paragraph") {
      const block = findBlock(nextHtml, operation.blockId);
      if (!block || block.tag !== "P") {
        return failure(
          `Paragraph ${operation.blockId} is not part of this post.`,
        );
      }
      const withoutBreaks = block.innerHtml.replace(/<br\s*\/?>/gi, "");
      if (/<[^>]+>/.test(withoutBreaks)) {
        return failure(
          "split_paragraph supports plain paragraphs only; " +
            "keep inline marks in one segment or edit them separately.",
        );
      }
      const originalOpening = nextHtml.slice(block.start, block.openEnd);
      const parts = [];
      operation.segments.forEach((segment, index) => {
        if (segment.heading) {
          const tag = Number(segment.headingLevel) === 3 ? "h3" : "h2";
          const headingId = createBlockId();
          parts.push(
            `<${tag} data-block-id="${headingId}">` +
              `${escapeHtml(segment.heading)}</${tag}>`,
          );
          changedSections.push({
            kind: "heading",
            id: operation.blockId,
            blockId: headingId,
            operationIndex,
            action: "insert",
            level: Number(segment.headingLevel) === 3 ? 3 : 2,
          });
        }
        const inner = escapeHtml(segment.text).replace(/\n/g, "<br>");
        if (index === 0) {
          parts.push(`${originalOpening}${inner}</p>`);
        } else {
          parts.push(
            `<p data-block-id="${createBlockId()}">${inner}</p>`,
          );
        }
      });
      nextHtml =
        nextHtml.slice(0, block.start) +
        parts.join("") +
        nextHtml.slice(block.end);
      changedText = true;
      changedSections.push({
        kind: "text",
        id: operation.blockId,
      });
      continue;
    }
    if (operation.op === "insert_draft") {
      if (
        plainText(nextHtml).trim() ||
        topLevelBlocks(nextHtml).some((block) => {
          const type = blockType(block.tag, block.attributes);
          return type !== "" &&
            ![
              "paragraph",
              "heading",
              "blockquote",
              "bulletList",
              "orderedList",
            ].includes(type);
        })
      ) {
        return failure("An AI draft can replace only an empty post.");
      }
      const paragraphs = operation.text
        .split(/\n{2,}/)
        .map((paragraph) => paragraph.trim())
        .filter(Boolean)
        .map((paragraph) =>
          `<p data-block-id="${createBlockId()}">` +
          escapeHtml(paragraph).replace(/\n/g, "<br>") +
          "</p>"
        )
        .join("");
      nextHtml = paragraphs;
      changedText = true;
      changedSections.push({ kind: "text", id: "draft" });
      continue;
    }
    if (operation.op === "insert_table") {
      const anchor = findBlock(nextHtml, operation.afterBlockId);
      if (!anchor) {
        return failure(
          `Block ${operation.afterBlockId} is not part of this post.`,
        );
      }
      nextHtml =
        nextHtml.slice(0, anchor.end) +
        simpleTableHtml(operation.rows, operation.columns) +
        nextHtml.slice(anchor.end);
      changedSections.push({
        kind: "table",
        id: operation.afterBlockId,
      });
      continue;
    }
    if (operation.op === "insert_media") {
      const anchor = findBlock(nextHtml, operation.afterBlockId);
      if (!anchor) {
        return failure(
          `Block ${operation.afterBlockId} is not part of this post.`,
        );
      }
      const media = collectMediaFromHtml(nextHtml).find(
        (item) => item.attachmentId === operation.attachmentId,
      );
      if (!media || media.kind !== operation.kind) {
        return failure(
          `Attachment ${operation.attachmentId} is no longer available.`,
        );
      }
      const newBlockId = createBlockId();
      nextHtml =
        nextHtml.slice(0, anchor.end) +
        insertedMediaHtml(media, newBlockId) +
        nextHtml.slice(anchor.end);
      changedSections.push({
        kind: "media",
        id: newBlockId,
        afterBlockId: operation.afterBlockId,
        attachmentId: operation.attachmentId,
        mediaKind: operation.kind,
      });
      continue;
    }
    if (operation.op === "move_block") {
      const moved = movedBlockHtml(
        nextHtml,
        operation.blockId,
        operation.afterBlockId,
      );
      if (!moved.ok) return failure(moved.error);
      nextHtml = moved.html;
      changedText = true;
      changedSections.push({
        kind: "block-move",
        id: operation.blockId,
        afterBlockId: operation.afterBlockId,
      });
      continue;
    }
    if (operation.op === "merge_blocks") {
      const first = findBlock(nextHtml, operation.blockId);
      const second = findBlock(nextHtml, operation.nextBlockId);
      if (!first || first.tag !== "P") {
        return failure(
          `Paragraph ${operation.blockId} is not part of this post.`,
        );
      }
      if (!second || second.tag !== "P") {
        return failure(
          `Paragraph ${operation.nextBlockId} is not part of this post.`,
        );
      }
      if (!/^\s*$/.test(nextHtml.slice(first.end, second.start))) {
        return failure(
          "merge_blocks requires two adjacent paragraph blocks.",
        );
      }
      const separator = escapeHtml(operation.separator || "")
        .replace(/\n/g, "<br>");
      const merged =
        nextHtml.slice(first.start, first.openEnd) +
        first.innerHtml +
        separator +
        second.innerHtml +
        "</p>";
      nextHtml =
        nextHtml.slice(0, first.start) +
        merged +
        nextHtml.slice(second.end);
      changedText = true;
      changedSections.push({
        kind: "text",
        id: operation.blockId,
        mergedBlockId: operation.nextBlockId,
      });
      continue;
    }
    if (operation.op === "insert_component") {
      const anchorId =
        insertionTails.get(operation.afterBlockId) ||
        operation.afterBlockId;
      const anchor = findBlock(nextHtml, anchorId);
      if (!anchor) {
        return failure(
          `Block ${operation.afterBlockId} is not part of this post.`,
        );
      }
      const componentId = createBlockId();
      nextHtml =
        nextHtml.slice(0, anchor.end) +
        semanticComponentHtml(null, {
          ...operation,
          blockId: componentId,
        }) +
        nextHtml.slice(anchor.end);
      insertionTails.set(operation.afterBlockId, componentId);
      changedText = true;
      changedSections.push({
        kind: "component",
        id: operation.afterBlockId,
        blockId: componentId,
        operationIndex,
        action: "insert",
        component: operation.component,
      });
      continue;
    }
    if (operation.op === "apply_safe_polish") {
      const checked = validatePolishCss(operation.css);
      if (!checked.ok) return failure(checked.error);
      const textTypes = new Set([
        "paragraph",
        "heading",
        "blockquote",
        "bulletList",
        "orderedList",
        "codeBlock",
      ]);
      let targets = [];
      if (operation.scope === "document") {
        targets = topLevelBlocks(nextHtml).filter((candidate) =>
          textTypes.has(
            blockType(candidate.tag, candidate.attributes),
          )
        );
      } else if (operation.scope === "type") {
        targets = topLevelBlocks(nextHtml).filter(
          (candidate) =>
            blockType(candidate.tag, candidate.attributes) ===
            operation.blockType,
        );
      } else {
        const target = findBlock(nextHtml, operation.blockId);
        if (target) targets = [target];
      }
      if (!targets.length) {
        return failure("No matching blocks were found for Polish.");
      }
      const assignments = targets
        .slice()
        .sort((left, right) => left.start - right.start)
        .map((target) => {
          const current = attributeValue(
            target.attributes,
            "data-polish-id",
          );
          const id = current || polishId();
          nextPolishRules[id] = checked.value;
          return { target, id };
        });
      assignments
        .sort((left, right) => right.target.start - left.target.start)
        .forEach(({ target, id }) => {
          const openTag = nextHtml.slice(
            target.start,
            target.openEnd,
          );
          nextHtml =
            nextHtml.slice(0, target.start) +
            setAttribute(openTag, "data-polish-id", id) +
            nextHtml.slice(target.openEnd);
        });
      changedSections.push({
        kind: "polish",
        id: operation.blockId || operation.blockType || "document",
      });
      continue;
    }

    const block = findBlock(nextHtml, operation.blockId);
    if (!block) {
      return failure(
        `Block ${operation.blockId} is not part of this post.`,
      );
    }
    if (operation.op === "set_block_type") {
      const nextTag = BLOCK_TYPE_TO_TAG[operation.type];
      nextHtml = replaceBlockTag(nextHtml, block, nextTag);
      changedSections.push({
        kind: "block-type",
        id: operation.blockId,
      });
      continue;
    }
    if (operation.op === "set_gallery_layout") {
      nextHtml = replaceOpeningAttribute(
        nextHtml,
        block,
        "data-media-layout",
        operation.layout,
      );
      changedSections.push({
        kind: "gallery-layout",
        id: operation.blockId,
      });
      continue;
    }
    if (operation.op === "set_gallery_item_caption") {
      if (block.tag !== "FIGURE") {
        return failure("The selected block is not a photo or video group.");
      }
      let items = decodedGalleryItems(block.attributes);
      const item = items[operation.itemIndex - 1];
      if (!item) {
        return failure(
          `Gallery item ${operation.itemIndex} is not available.`,
        );
      }
      items = items.map((entry, index) =>
        index === operation.itemIndex - 1
          ? { ...entry, alt: operation.caption }
          : entry
      );
      nextHtml = replaceOpeningAttribute(
        nextHtml,
        block,
        "data-media-items",
        encodeURIComponent(JSON.stringify(items)),
      );
      const updated = findBlock(nextHtml, operation.blockId);
      if (updated) {
        let mediaIndex = 0;
        const inner = updated.innerHtml.replace(
          /<(img|video)\b[^>]*>/gi,
          (tag) => {
            const index = mediaIndex;
            mediaIndex += 1;
            if (index !== operation.itemIndex - 1) return tag;
            return /^<video\b/i.test(tag)
              ? setAttribute(tag, "data-caption", operation.caption)
              : setAttribute(tag, "alt", operation.caption);
          },
        );
        nextHtml =
          nextHtml.slice(0, updated.openEnd) +
          inner +
          nextHtml.slice(updated.end);
      }
      changedSections.push({
        kind: "gallery-caption",
        id: operation.blockId,
        itemIndex: operation.itemIndex,
      });
      continue;
    }
    if (operation.op === "apply_gallery_item_polish") {
      if (block.tag !== "FIGURE") {
        return failure("The selected block is not a photo group.");
      }
      let items = [];
      try {
        items = JSON.parse(
          decodeURIComponent(
            attributeValue(block.attributes, "data-media-items") ||
            "[]",
          ),
        );
      } catch (_error) {
        return failure("The selected photo group is invalid.");
      }
      const item = items[operation.itemIndex - 1];
      if (!item) {
        return failure(
          `Gallery image ${operation.itemIndex} is not available.`,
        );
      }
      const existingId = String(item.polishId || "");
      const nextPolishId = operation.css
        ? existingId || polishId()
        : null;
      items = items.map((entry, index) => {
        if (index !== operation.itemIndex - 1) return entry;
        const copy = { ...entry };
        if (nextPolishId) copy.polishId = nextPolishId;
        else delete copy.polishId;
        delete copy.style;
        return copy;
      });
      if (nextPolishId) {
        nextPolishRules[nextPolishId] = operation.css;
      } else if (existingId) {
        delete nextPolishRules[existingId];
      }
      nextHtml = replaceOpeningAttribute(
        nextHtml,
        block,
        "data-media-items",
        encodeURIComponent(JSON.stringify(items)),
      );
      changedSections.push({
        kind: "gallery-item",
        id: operation.blockId,
        itemIndex: operation.itemIndex,
      });
      continue;
    }
    if (operation.op === "set_component_role") {
      nextHtml = operation.role
        ? replaceOpeningAttribute(
            nextHtml,
            block,
            "data-component-role",
            operation.role,
          )
        : removeOpeningAttribute(
            nextHtml,
            block,
            "data-component-role",
          );
      changedSections.push({
        kind: "component-role",
        id: operation.blockId,
      });
      continue;
    }
    if (operation.op === "replace_with_component") {
      if (operation.component === "photo-pair") {
        if (block.tag !== "FIGURE") {
          return failure(
            "Photo pair requires an existing two-image group.",
          );
        }
        let items = [];
        try {
          items = JSON.parse(
            decodeURIComponent(
              attributeValue(block.attributes, "data-media-items") ||
              "[]",
            ),
          );
        } catch (_error) {
          return failure("The selected photo group is invalid.");
        }
        if (!Array.isArray(items) || items.length !== 2) {
          return failure(
            "Photo pair requires an existing two-image group.",
          );
        }
        nextHtml = replaceOpeningAttribute(
          nextHtml,
          block,
          "data-component-role",
          "photo-pair",
        );
        const updatedGallery = findBlock(nextHtml, operation.blockId);
        nextHtml = replaceOpeningAttribute(
          nextHtml,
          updatedGallery,
          "data-media-layout",
          "grid",
        );
      } else {
        if (
          operation.component === "steps" ||
          operation.text !== ""
        ) {
          changedText = true;
        }
        nextHtml =
          nextHtml.slice(0, block.start) +
          semanticComponentHtml(block, operation) +
          nextHtml.slice(block.end);
      }
      changedSections.push({
        kind: "component",
        id: operation.blockId,
        blockId: operation.blockId,
        operationIndex,
        action: "replace",
        component: operation.component,
      });
      continue;
    }
    if (operation.op === "replace_text") {
      const rewritten = replaceBlockText(nextHtml, block, operation);
      if (!rewritten.ok) return failure(rewritten.error);
      nextHtml = rewritten.html;
      changedText = true;
      changedSections.push({
        kind: "text",
        id: operation.blockId,
      });
      continue;
    }
  }

  if (!changedText && plainText(nextHtml) !== plainText(beforeState.html)) {
    return failure("This plan would change text outside an explicit rewrite.");
  }
  nextHtml = ensureBlockIdsInHtml(nextHtml);
  const touchesOutline = normalized.plan.operations.some((operation) =>
    operation.op === "split_paragraph" ||
    operation.op === "insert_heading" ||
    (
      operation.op === "insert_component" &&
      operation.component === "contents"
    ) ||
    (
      operation.op === "replace_with_component" &&
      operation.component === "contents"
    )
  );
  if (touchesOutline) {
    nextHtml = bindContentsTargets(nextHtml);
  }
  const hasRewriteOperation = normalized.plan.operations.some(
    (operation) =>
      operation.op === "replace_text" ||
      operation.op === "insert_mind_map" ||
      operation.op === "replace_mind_map" ||
      operation.op === "expand_mind_map" ||
      operation.op === "insert_title" ||
      operation.op === "insert_heading" ||
      operation.op === "insert_draft" ||
      (["insert_component", "replace_with_component"].includes(
        operation.op,
      ) &&
        (String(operation.text || "").trim() !== "" ||
          (Array.isArray(operation.items) && operation.items.length > 0))),
  );
  const quality = evaluateEditorialQuality({
    beforeHtml: String(beforeState?.html || ""),
    afterHtml: nextHtml,
    changedText: hasRewriteOperation,
    allowFactChanges: normalized.plan.operations.some(
      (operation) => operation.allowFactChanges === true,
    ),
    allowUnchangedReadableText: (() => {
      const patches = normalized.plan.operations.filter(
        (operation) => operation.op === "replace_text",
      );
      return patches.length > 0 &&
        patches.every((operation) =>
          typeof operation.find === "string" &&
          operation.find !== operation.text &&
          operation.find.replace(/\s+/g, "") ===
            String(operation.text || "").replace(/\s+/g, "")
        );
    })(),
    allowRemoveTemplate: removePageFormat,
    nextPolishRules,
  });
  if (!quality.gate.ready) {
    const blocker = quality.gate.blockers[0];
    return failure(
      "Editorial quality gate blocked this plan: " +
        (blocker?.message || "the result did not pass review."),
      quality,
    );
  }
  return {
    ok: true,
    error: "",
    quality,
    nextHtml,
    nextThemeId: selectedThemeId,
    nextThemeCss,
    nextPolishRules,
    nextStylePresetId: selectedStylePresetId,
    nextPageTemplateId: selectedPageTemplateId,
    nextPageColorMode: selectedPageColorMode,
    nextPageDesignIntent: selectedPageDesignIntent,
    nextRemovePageFormat: removePageFormat,
    runSmartLayout,
    suggestions,
    operationLabels,
    operationGroups: operationGroups(
      normalized.plan.operations,
      operationLabels,
    ),
    changedSections,
    changedText,
  };
}

export function createAiCommandController(options = {}) {
  let previewState = null;
  let undoState = null;
  const getHtml =
    typeof options.getHtml === "function" ? options.getHtml : () => "";
  const setHtml =
    typeof options.setHtml === "function" ? options.setHtml : () => {};
  const getState =
    typeof options.getState === "function"
      ? options.getState
      : () => ({});
  const commitState =
    typeof options.commitState === "function"
      ? options.commitState
      : () => {};
  function currentHtml() {
    return String(getHtml() || "");
  }
  function undoStillMatchesCurrentDocument() {
    return !!undoState &&
      currentHtml() === String(undoState.afterHtml || "");
  }

  return {
    preview(plan, snapshot) {
      const beforeState = getState();
      const currentHtml = String(getHtml() || beforeState.html || "");
      const currentSnapshot =
        snapshot || buildAiSnapshot(currentHtml);
      const planned = planCommand(
        currentSnapshot,
        plan,
        {
          ...beforeState,
          html: currentHtml,
        },
      );
      if (!planned.ok) return planned;
      previewState = {
        beforeState: {
          ...beforeState,
          html: currentHtml,
        },
        planned,
      };
      return planned;
    },
    apply() {
      if (!previewState) return null;
      const { beforeState, planned } = previewState;
      try {
        setHtml(planned.nextHtml);
        commitState(planned);
        undoState = {
          ...beforeState,
          afterHtml: currentHtml(),
        };
        previewState = null;
        return planned;
      } catch (error) {
        setHtml(beforeState.html);
        commitState({
          ...beforeState,
          nextThemeId: beforeState.themeId || "",
          nextThemeCss: beforeState.themeCss || "",
          nextPolishRules: beforeState.polishRules || {},
        });
        previewState = null;
        return failure(
          error?.message || "The edit plan could not be applied.",
        );
      }
    },
    cancel() {
      if (!previewState) return false;
      previewState = null;
      return true;
    },
    undo() {
      if (!undoState) return false;
      if (!undoStillMatchesCurrentDocument()) return false;
      const beforeState = undoState;
      undoState = null;
      setHtml(beforeState.html);
      commitState({
        ...beforeState,
        nextThemeId: beforeState.themeId || "",
        nextThemeCss: beforeState.themeCss || "",
        nextPolishRules: beforeState.polishRules || {},
      });
      return true;
    },
    hasPreview() {
      return !!previewState;
    },
    canUndo() {
      return undoStillMatchesCurrentDocument();
    },
  };
}
