import { validatePolishCss } from "./editor.mjs";
import {
  addedProtectedFacts,
  missingProtectedFacts,
} from "./editorial-quality.mjs";
import {
  normalizeMindMap,
} from "./mind-map.mjs";
import { findSafeOrnament } from "./svg-accessories.mjs";

const MAX_OPERATIONS = 24;
const BLOCK_TYPES = new Set([
  "paragraph",
  "heading1",
  "heading2",
  "heading3",
  "blockquote",
  "bulletList",
  "orderedList",
]);
const COMPONENT_ROLES = new Set([
  "",
  "lead",
  "summary",
  "contents",
  "quote",
  "highlight",
  "tip",
  "steps",
  "callout",
  "warning",
  "timeline",
  "route",
  "dialogue",
  "checklist",
  "budget",
  "fold",
  "word-card",
  "before-after",
  "ornament",
  "media-slot",
  "photo-pair",
  "closing",
]);
const INSERTABLE_COMPONENTS = new Set([
  "lead",
  "summary",
  "contents",
  "quote",
  "highlight",
  "tip",
  "steps",
  "callout",
  "warning",
  "timeline",
  "route",
  "dialogue",
  "checklist",
  "budget",
  "fold",
  "word-card",
  "before-after",
  "ornament",
  "media-slot",
  "closing",
]);
const MULTI_ITEM_COMPONENTS = new Set([
  "timeline",
  "route",
  "dialogue",
  "checklist",
  "budget",
  "before-after",
]);
const GALLERY_LAYOUTS = new Set([
  "single",
  "carousel",
  "grid",
  "duo",
  "filmstrip",
  "polaroid",
]);
const MEDIA_KINDS = new Set([
  "image",
  "video",
  "music",
  "audio",
  "voice",
  "file",
]);
const POLISH_SCOPES = new Set([
  "selection",
  "block",
  "type",
  "document",
]);
const WHOLE_POST_STYLE_OPS = new Set([
  "set_theme",
  "set_style_preset",
  "run_smart_layout",
  "apply_page_template",
  "remove_page_format",
]);
const DESIGN_INTENTS = new Set([
  "balanced",
  "restrained",
  "compact",
  "photo-first",
  "text-first",
  "redo",
]);
const SUMMARY_VARIANTS = new Set([
  "one_line",
  "three_line",
  "key_points",
  "share_copy",
  "original_sentence",
]);
const PROOFREAD_CATEGORIES = new Set([
  "typo",
  "punctuation",
  "spacing",
  "time",
  "number",
  "name",
  "place",
  "unit",
  "repetition",
  "cliche",
  "length",
]);
const PROOFREAD_SEVERITIES = new Set([
  "error",
  "warning",
  "note",
]);
const MEDIA_REVIEW_ISSUES = new Set([
  "duplicate",
  "repeated_caption",
  "all_at_end",
  "visual_similarity",
]);
const METADATA_KINDS = new Set([
  "tag",
  "mood",
  "place",
  "person",
  "event",
  "route",
]);
const VERSION_VARIANTS = new Set([
  "concise",
  "gentle",
  "moments",
  "wechat",
  "english",
  "bilingual",
]);
const ALLOWED_KEYS = {
  set_theme: new Set(["op", "themeId"]),
  set_style_preset: new Set(["op", "presetId"]),
  run_smart_layout: new Set(["op"]),
  no_change: new Set(["op", "reason"]),
  apply_page_template: new Set([
    "op",
    "templateId",
    "colorMode",
    "designIntent",
  ]),
  remove_page_format: new Set(["op"]),
  insert_mind_map: new Set([
    "op",
    "afterBlockId",
    "title",
    "outline",
  ]),
  replace_mind_map: new Set([
    "op",
    "blockId",
    "title",
    "outline",
    "allowFactChanges",
  ]),
  expand_mind_map: new Set([
    "op",
    "blockId",
    "nodeId",
    "items",
  ]),
  set_block_type: new Set(["op", "blockId", "type"]),
  set_component_role: new Set(["op", "blockId", "role"]),
  insert_component: new Set([
    "op",
    "afterBlockId",
    "component",
    "text",
    "items",
    "variant",
    "sourceBlockIds",
  ]),
  replace_with_component: new Set([
    "op",
    "blockId",
    "component",
    "text",
    "items",
    "variant",
    "sourceBlockIds",
  ]),
  set_gallery_layout: new Set(["op", "blockId", "layout"]),
  set_gallery_item_caption: new Set([
    "op",
    "blockId",
    "itemIndex",
    "caption",
  ]),
  apply_gallery_item_polish: new Set([
    "op",
    "blockId",
    "itemIndex",
    "css",
  ]),
  apply_safe_polish: new Set([
    "op",
    "scope",
    "blockId",
    "blockType",
    "css",
  ]),
  insert_table: new Set([
    "op",
    "afterBlockId",
    "rows",
    "columns",
  ]),
  insert_media: new Set([
    "op",
    "afterBlockId",
    "attachmentId",
    "kind",
  ]),
  move_block: new Set(["op", "blockId", "afterBlockId"]),
  merge_blocks: new Set([
    "op",
    "blockId",
    "nextBlockId",
    "separator",
  ]),
  split_paragraph: new Set(["op", "blockId", "segments"]),
  insert_title: new Set(["op", "text"]),
  insert_heading: new Set([
    "op",
    "afterBlockId",
    "text",
    "level",
  ]),
  insert_draft: new Set(["op", "text"]),
  replace_text: new Set([
    "op",
    "blockId",
    "text",
    "find",
    "from",
    "to",
    "allowFactChanges",
  ]),
  suggest_title: new Set(["op", "text"]),
  suggest_summary: new Set([
    "op",
    "text",
    "variant",
    "items",
    "sourceBlockIds",
  ]),
  suggest_proofreading: new Set([
    "op",
    "category",
    "severity",
    "message",
    "blockIds",
  ]),
  suggest_media_review: new Set([
    "op",
    "issue",
    "severity",
    "message",
    "blockIds",
  ]),
  suggest_metadata: new Set([
    "op",
    "kind",
    "value",
    "sourceBlockIds",
  ]),
  suggest_version: new Set(["op", "variant", "text"]),
  suggest_draft: new Set(["op", "text"]),
};

function failure(error) {
  return { ok: false, plan: null, warnings: [], error };
}

function cleanText(value, limit) {
  return String(value ?? "").trim().slice(0, limit);
}

function cleanPatchText(value, limit) {
  return String(value ?? "")
    .replace(/\r\n?/g, "\n")
    .slice(0, limit);
}

function cleanMindMapOutline(value) {
  const outline = String(value ?? "")
    .replace(/\r\n?/g, "\n")
    .trim();
  if (!outline) return "";
  if (outline.length > 30_000) return null;
  return outline;
}

function mindMapHasNode(root, id) {
  if (!root || !id) return false;
  if (root.id === id) return true;
  return (root.children || []).some((child) =>
    mindMapHasNode(child, id),
  );
}

function cleanIndex(value, fallback = null) {
  if (value === undefined || value === null || value === "") return fallback;
  const number = Number(value);
  return Number.isInteger(number) && number >= 0 ? number : null;
}

const MATCH_PUNCTUATION = new Map([
  ["\u2018", "'"],
  ["\u2019", "'"],
  ["\u201a", "'"],
  ["\u201b", "'"],
  ["\u2032", "'"],
  ["\u201c", '"'],
  ["\u201d", '"'],
  ["\u201e", '"'],
  ["\u201f", '"'],
  ["\u2033", '"'],
  ["\u2010", "-"],
  ["\u2011", "-"],
  ["\u2012", "-"],
  ["\u2013", "-"],
  ["\u2014", "-"],
  ["\u2015", "-"],
  ["\u2212", "-"],
  ["\uff0c", ","],
  ["\u3002", "."],
  ["\uff01", "!"],
  ["\uff1f", "?"],
  ["\uff1a", ":"],
  ["\uff1b", ";"],
  ["\uff08", "("],
  ["\uff09", ")"],
  ["\u3010", "["],
  ["\u3011", "]"],
  ["\u3001", ","],
  ["\uff5e", "~"],
]);

function analyzeMatchText(value) {
  const source = String(value ?? "");
  const units = [];
  function emit(canonical, raw, start, end) {
    const characters = Array.from(canonical);
    characters.forEach((character, index) => {
      units.push({
        canonical: character,
        raw: index === 0 ? raw : "",
        start,
        end,
      });
    });
  }
  let index = 0;
  while (index < source.length) {
    const codePoint = source.codePointAt(index);
    const character = String.fromCodePoint(codePoint);
    const next = index + character.length;
    if (/\s/u.test(character)) {
      let end = next;
      while (end < source.length) {
        const nextCharacter = String.fromCodePoint(
          source.codePointAt(end),
        );
        if (!/\s/u.test(nextCharacter)) break;
        end += nextCharacter.length;
      }
      emit(" ", source.slice(index, end), index, end);
      index = end;
      continue;
    }
    if (
      character === "\u200b" ||
      character === "\u200c" ||
      character === "\u200d" ||
      character === "\ufeff"
    ) {
      index = next;
      continue;
    }
    if (character === "\u2026" || character === "\u22ef") {
      let end = next;
      while (end < source.length) {
        const nextCharacter = String.fromCodePoint(
          source.codePointAt(end),
        );
        if (
          nextCharacter !== "\u2026" &&
          nextCharacter !== "\u22ef"
        ) {
          break;
        }
        end += nextCharacter.length;
      }
      emit("...", source.slice(index, end), index, end);
      index = end;
      continue;
    }
    emit(
      MATCH_PUNCTUATION.get(character) ||
        character.toLowerCase(),
      character,
      index,
      next,
    );
    index = next;
  }
  return {
    canonical: units.map((unit) => unit.canonical).join(""),
    units,
  };
}

function normalizedMatchRange(currentText, findText) {
  const haystack = analyzeMatchText(currentText);
  const needle = analyzeMatchText(findText);
  if (!needle.canonical) {
    return { ok: false, ambiguous: false, error: "empty" };
  }
  const first = haystack.canonical.indexOf(needle.canonical);
  if (first < 0) {
    return { ok: false, ambiguous: false, error: "missing" };
  }
  if (
    haystack.canonical.indexOf(
      needle.canonical,
      first + needle.canonical.length,
    ) >= 0
  ) {
    return { ok: false, ambiguous: true, error: "ambiguous" };
  }
  const startUnit = haystack.units[first];
  const endUnit =
    haystack.units[first + needle.canonical.length - 1];
  return {
    ok: true,
    from: startUnit.start,
    to: endUnit.end,
  };
}

function preserveOriginalStyle(originalText, replacementText) {
  const original = analyzeMatchText(originalText);
  const replacement = analyzeMatchText(replacementText);
  if (!original.units.length || !replacement.units.length) {
    return replacementText;
  }
  if (original.units.length === replacement.units.length) {
    return replacement.units
      .map((unit, index) => {
        const originalUnit = original.units[index];
        if (
          unit.canonical === originalUnit.canonical &&
          (unit.raw || originalUnit.raw) &&
          unit.raw !== originalUnit.raw
        ) {
          return originalUnit.raw;
        }
        return unit.raw;
      })
      .join("");
  }
  const units = replacement.units.map((unit) => ({ ...unit }));
  const punctuation = (unit) =>
    !!unit &&
    !!unit.raw &&
    !/[\p{L}\p{N}]/u.test(unit.canonical);
  if (
    punctuation(units[0]) &&
    punctuation(original.units[0]) &&
    units[0].canonical === original.units[0].canonical
  ) {
    units[0].raw = original.units[0].raw;
  }
  const last = units.length - 1;
  if (
    punctuation(units[last]) &&
    punctuation(original.units[original.units.length - 1]) &&
    units[last].canonical ===
      original.units[original.units.length - 1].canonical
  ) {
    units[last].raw = original.units[original.units.length - 1].raw;
  }
  return units.map((unit) => unit.raw).join("");
}

function blockMap(snapshot) {
  return new Map(
    (Array.isArray(snapshot?.blocks) ? snapshot.blocks : [])
      .filter((block) => block && block.id)
      .map((block) => [String(block.id), block]),
  );
}

function mediaMap(snapshot) {
  return new Map(
    (Array.isArray(snapshot?.availableMedia)
      ? snapshot.availableMedia
      : []
    )
      .filter((item) => item && item.attachmentId)
      .map((item) => [String(item.attachmentId), item]),
  );
}

function validateAllowedKeys(operation, allowed) {
  for (const key of Object.keys(operation || {})) {
    if (!allowed.has(key)) {
      return `${key} is not allowed in an AI edit operation.`;
    }
  }
  return "";
}

function requireBlock(blocks, blockId) {
  const id = cleanText(blockId, 80);
  if (!id) return { ok: false, error: "A block id is required." };
  const block = blocks.get(id);
  if (!block) {
    return {
      ok: false,
      error: `Block ${id} is not part of this post.`,
    };
  }
  return { ok: true, block, id };
}

function normalizeComponentPayload(operation, allowEmptyText) {
  const component = cleanText(operation.component, 40);
  if (!COMPONENT_ROLES.has(component) || component === "") {
    return failure(
      `${component || "(empty)"} is not a supported semantic component.`,
    );
  }

  if (component === "ornament") {
    if (operation.text !== undefined || operation.items !== undefined) {
      return failure("Ornament does not accept text or items.");
    }
    const variant = cleanText(operation.variant, 80);
    if (variant && !findSafeOrnament(variant)) {
      return failure(`${variant} is not an available ornament variant.`);
    }
    return {
      ok: true,
      value: {
        component,
        items: [],
        text: "",
        ...(variant ? { variant } : {}),
      },
    };
  }

  if (component === "media-slot") {
    if (operation.items !== undefined) {
      return failure("Media slot does not accept step items.");
    }
    return {
      ok: true,
      value: {
        component,
        items: [],
        text: cleanText(
          operation.text || "Photo / video slot",
          300,
        ),
      },
    };
  }

  if (component === "photo-pair") {
    return {
      ok: true,
      value: { component, items: [], text: "" },
    };
  }

  if (
    component === "steps" ||
    component === "contents" ||
    MULTI_ITEM_COMPONENTS.has(component)
  ) {
    const limits = {
      contents: 12,
      steps: 20,
      timeline: 12,
      route: 10,
      dialogue: 10,
      checklist: 20,
      budget: 12,
      "before-after": 2,
    };
    const maxItems = limits[component] || 12;
    const minItems = component === "before-after" ? 2 : 1;
    if (
      !Array.isArray(operation.items) ||
      operation.items.length < minItems ||
      operation.items.length > maxItems
    ) {
      const label = component === "contents"
        ? "Contents"
        : component === "steps"
          ? "Steps"
          : component;
      return failure(
        `${label} requires between ${minItems} and ${maxItems} text items.`,
      );
    }
    const items = operation.items.map((item) =>
      cleanText(item, 2_000)
    );
    if (items.some((item) => !item)) {
      return failure("Items cannot contain empty text.");
    }
    return {
      ok: true,
      value: { component, items, text: "" },
    };
  }

  if (operation.items !== undefined) {
    return failure(`${component} does not accept step items.`);
  }
  const text = cleanText(operation.text, 8_000);
  if (!text && !allowEmptyText) {
    return failure(`${component} requires text when inserted.`);
  }
  if (
    (component === "fold" || component === "word-card") &&
    !/\n\s*\S/.test(text)
  ) {
    return failure(
      component === "fold"
        ? "Fold requires a summary line, then a newline and its body."
        : "Word card requires the word, then a newline and its meaning.",
    );
  }
  return {
    ok: true,
    value: { component, items: [], text },
  };
}

function normalizeEvidenceSourceIds(operation, blocks, payload) {
  if (operation.sourceBlockIds === undefined) {
    return { ok: true, value: [] };
  }
  if (!Array.isArray(operation.sourceBlockIds)) {
    return failure("sourceBlockIds must be an array of block ids.");
  }
  const sourceBlockIds = [];
  for (const rawId of operation.sourceBlockIds) {
    const id = cleanText(rawId, 80);
    if (!id || sourceBlockIds.includes(id)) continue;
    sourceBlockIds.push(id);
  }
  if (!sourceBlockIds.length || sourceBlockIds.length > 8) {
    return failure(
      "sourceBlockIds must cite between 1 and 8 source blocks.",
    );
  }
  const sourceBlocks = [];
  for (const id of sourceBlockIds) {
    const source = requireBlock(blocks, id);
    if (!source.ok) return failure(source.error);
    sourceBlocks.push(source.block);
  }
  const sourceText = sourceBlocks
    .map((block) => String(block.text || "").trim())
    .filter(Boolean)
    .join("\n");
  if (!sourceText) {
    return failure("sourceBlockIds must include a text source block.");
  }
  const candidate = [
    String(payload.text || "").trim(),
    ...(Array.isArray(payload.items) ? payload.items : []),
  ].filter(Boolean).join("\n");
  if (candidate) {
    const added = addedProtectedFacts(sourceText, candidate);
    if (added.length) {
      return failure(
        `Evidence module added unsupported facts: ${added.join(", ")}.`,
      );
    }
  }
  return { ok: true, value: sourceBlockIds };
}

function normalizeOperation(operation, snapshot, blocks) {
  const op = cleanText(operation?.op, 80);
  const allowed = ALLOWED_KEYS[op];
  if (!allowed) return failure(`${op || "This operation"} is not supported.`);
  const keyError = validateAllowedKeys(operation, allowed);
  if (keyError) return failure(keyError);

  if (op === "set_theme") {
    const themeId = cleanText(operation.themeId, 80);
    const available = new Set(snapshot?.availableThemes || []);
    if (!available.has(themeId)) {
      return failure(`Theme ${themeId || "(empty)"} is not available.`);
    }
    return { ok: true, value: { op, themeId } };
  }

  if (op === "set_style_preset") {
    const presetId = cleanText(operation.presetId, 120);
    const available = new Set(snapshot?.availableStylePresets || []);
    if (!available.has(presetId)) {
      return failure(
        `Style preset ${presetId || "(empty)"} is not available.`,
      );
    }
    return { ok: true, value: { op, presetId } };
  }

  if (op === "run_smart_layout") {
    return { ok: true, value: { op } };
  }

  if (op === "no_change") {
    return {
      ok: true,
      value: {
        op,
        reason: cleanText(operation.reason, 500),
      },
    };
  }

  if (op === "remove_page_format") {
    return { ok: true, value: { op } };
  }

  if (op === "apply_page_template") {
    const templateId = cleanText(operation.templateId, 80);
    const available = new Set(snapshot?.availablePageTemplates || []);
    if (!available.has(templateId)) {
      return failure(
        `Page template ${templateId || "(empty)"} is not available.`,
      );
    }
    const colorMode = cleanText(
      operation.colorMode || "light",
      8,
    ).toLowerCase();
    if (!["light", "dark"].includes(colorMode)) {
      return failure("Page template colorMode must be light or dark.");
    }
    const designIntent = cleanText(
      operation.designIntent || "balanced",
      20,
    ).toLowerCase();
    if (!DESIGN_INTENTS.has(designIntent)) {
      return failure(
        "Page template designIntent is not supported.",
      );
    }
    return {
      ok: true,
      value: { op, templateId, colorMode, designIntent },
    };
  }

  if (op === "insert_mind_map") {
    const afterBlockId = cleanText(operation.afterBlockId, 80);
    if (afterBlockId) {
      const anchor = requireBlock(blocks, afterBlockId);
      if (!anchor.ok) return failure(anchor.error);
    } else if (blocks.size > 0) {
      return failure(
        "insert_mind_map requires afterBlockId when the post has blocks.",
      );
    }
    const title = cleanText(operation.title, 160);
    const outline = cleanMindMapOutline(operation.outline);
    if (!title) return failure("insert_mind_map requires a title.");
    if (!outline) {
      return failure(
        outline === null
          ? "Mind-map outline is too long."
          : "insert_mind_map requires an indented outline.",
      );
    }
    return {
      ok: true,
      value: {
        op,
        afterBlockId,
        title,
        outline,
      },
    };
  }

  if (op === "replace_mind_map") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    if (target.block.type !== "mindMap") {
      return failure("The selected block is not a mind map.");
    }
    const title = cleanText(
      operation.title || target.block.mindMapTitle || "思维导图",
      160,
    );
    const outline = cleanMindMapOutline(operation.outline);
    if (!title) return failure("replace_mind_map requires a title.");
    if (!outline) {
      return failure(
        outline === null
          ? "Mind-map outline is too long."
          : "replace_mind_map requires an indented outline.",
      );
    }
    return {
      ok: true,
      value: {
        op,
        blockId: target.id,
        title,
        outline,
        ...(operation.allowFactChanges === true
          ? { allowFactChanges: true }
          : {}),
      },
    };
  }

  if (op === "expand_mind_map") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    if (target.block.type !== "mindMap") {
      return failure("The selected block is not a mind map.");
    }
    const tree = normalizeMindMap(target.block.mindMap);
    const nodeId = cleanText(operation.nodeId, 80);
    if (!mindMapHasNode(tree.root, nodeId)) {
      return failure(
        `Mind-map topic ${nodeId || "(empty)"} is not part of this map.`,
      );
    }
    if (
      !Array.isArray(operation.items) ||
      operation.items.length < 1 ||
      operation.items.length > 7
    ) {
      return failure(
        "expand_mind_map requires between 1 and 7 subtopics.",
      );
    }
    const items = operation.items.map((item) =>
      cleanText(item, 500)
    );
    if (items.some((item) => !item)) {
      return failure("Mind-map subtopics cannot be empty.");
    }
    return {
      ok: true,
      value: {
        op,
        blockId: target.id,
        nodeId,
        items,
      },
    };
  }

  if (op === "set_block_type") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    const type = cleanText(operation.type, 40);
    if (!BLOCK_TYPES.has(type)) {
      return failure(`${type || "(empty)"} is not a supported block type.`);
    }
    return {
      ok: true,
      value: { op, blockId: target.id, type },
    };
  }

  if (op === "set_component_role") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    const role = cleanText(operation.role, 40);
    if (!COMPONENT_ROLES.has(role)) {
      return failure(`${role || "(empty)"} is not a supported component.`);
    }
    return {
      ok: true,
      value: { op, blockId: target.id, role },
    };
  }

  if (op === "insert_component") {
    const target = requireBlock(blocks, operation.afterBlockId);
    if (!target.ok) return failure(target.error);
    if (!INSERTABLE_COMPONENTS.has(cleanText(operation.component, 40))) {
      if (cleanText(operation.component, 40) === "photo-pair") {
        return failure(
          "Photo pair can only style an existing two-image group.",
        );
      }
      return failure(
        `${cleanText(operation.component, 40) || "(empty)"} is not an insertable semantic component.`,
      );
    }
    const payload = normalizeComponentPayload(operation, false);
    if (!payload.ok) return payload;
    const evidence = normalizeEvidenceSourceIds(
      operation,
      blocks,
      payload.value,
    );
    if (!evidence.ok) return evidence;
    return {
      ok: true,
      value: {
        op,
        afterBlockId: target.id,
        ...payload.value,
        ...(evidence.value.length
          ? { sourceBlockIds: evidence.value }
          : {}),
      },
    };
  }

  if (op === "replace_with_component") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    const payload = normalizeComponentPayload(operation, true);
    if (!payload.ok) return payload;
    const evidence = normalizeEvidenceSourceIds(
      operation,
      blocks,
      payload.value,
    );
    if (!evidence.ok) return evidence;
    if (payload.value.component === "photo-pair") {
      if (
        target.block.type !== "mediaGallery" ||
        Number(target.block.mediaCount) !== 2
      ) {
        return failure(
          "Photo pair requires an existing two-image group.",
        );
      }
    }
    return {
      ok: true,
      value: {
        op,
        blockId: target.id,
        ...payload.value,
        ...(evidence.value.length
          ? { sourceBlockIds: evidence.value }
          : {}),
      },
    };
  }

  if (op === "set_gallery_layout") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    if (target.block.type !== "mediaGallery") {
      return failure("The selected block is not a photo group.");
    }
    const layout = cleanText(operation.layout, 40);
    if (!GALLERY_LAYOUTS.has(layout)) {
      return failure(`${layout || "(empty)"} is not a gallery layout.`);
    }
    return {
      ok: true,
      value: { op, blockId: target.id, layout },
    };
  }

  if (op === "set_gallery_item_caption") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    if (target.block.type !== "mediaGallery") {
      return failure("The selected block is not a photo or video group.");
    }
    const itemIndex = Number(operation.itemIndex);
    const itemCount = Number(target.block.mediaCount) || 0;
    if (
      !Number.isInteger(itemIndex) ||
      itemIndex < 1 ||
      itemIndex > itemCount
    ) {
      return failure(
        `Gallery item ${operation.itemIndex || "(empty)"} is not available.`,
      );
    }
    const caption = cleanText(operation.caption, 120);
    if (!caption) {
      return failure("set_gallery_item_caption requires a short caption.");
    }
    return {
      ok: true,
      value: {
        op,
        blockId: target.id,
        itemIndex,
        caption,
      },
    };
  }

  if (op === "apply_gallery_item_polish") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    if (target.block.type !== "mediaGallery") {
      return failure("The selected block is not a photo group.");
    }
    const itemIndex = Number(operation.itemIndex);
    const itemCount = Number(target.block.mediaCount) || 0;
    if (
      !Number.isInteger(itemIndex) ||
      itemIndex < 1 ||
      itemIndex > itemCount
    ) {
      return failure(
        `Gallery image ${operation.itemIndex || "(empty)"} is not available.`,
      );
    }
    const checked = validatePolishCss(operation.css);
    if (!checked.ok) return failure(checked.error);
    return {
      ok: true,
      value: {
        op,
        blockId: target.id,
        itemIndex,
        css: checked.value,
      },
    };
  }

  if (op === "apply_safe_polish") {
    const scope = cleanText(operation.scope || "block", 40);
    if (!POLISH_SCOPES.has(scope)) {
      return failure(`${scope} is not a Polish scope.`);
    }
    const blockId = cleanText(operation.blockId, 80);
    if (scope === "block" || scope === "selection") {
      const target = requireBlock(blocks, blockId);
      if (!target.ok) return failure(target.error);
    }
    const blockType = cleanText(operation.blockType, 40);
    if (scope === "type" && !BLOCK_TYPES.has(blockType)) {
      return failure(`${blockType || "(empty)"} is not a block type.`);
    }
    const checked = validatePolishCss(operation.css);
    if (!checked.ok) return failure(checked.error);
    return {
      ok: true,
      value: {
        op,
        scope,
        blockId,
        blockType,
        css: checked.value,
      },
    };
  }

  if (op === "insert_table") {
    const target = requireBlock(blocks, operation.afterBlockId);
    if (!target.ok) return failure(target.error);
    const rows = Number(operation.rows);
    const columns = Number(operation.columns);
    if (!Number.isInteger(rows) || rows < 1 || rows > 20) {
      return failure("Table rows must be between 1 and 20.");
    }
    if (!Number.isInteger(columns) || columns < 1 || columns > 5) {
      return failure("Table columns must be between 1 and 5.");
    }
    return {
      ok: true,
      value: {
        op,
        afterBlockId: target.id,
        rows,
        columns,
      },
    };
  }

  if (op === "insert_media") {
    const target = requireBlock(blocks, operation.afterBlockId);
    if (!target.ok) return failure(target.error);
    const attachmentId = cleanText(operation.attachmentId, 120);
    if (!attachmentId) {
      return failure("insert_media requires an attachment id.");
    }
    const media = mediaMap(snapshot).get(attachmentId);
    if (!media) {
      return failure(
        `Attachment ${attachmentId} is not available in this post.`,
      );
    }
    const requestedKind = cleanText(operation.kind, 40);
    if (requestedKind && !MEDIA_KINDS.has(requestedKind)) {
      return failure(`${requestedKind} is not a supported media kind.`);
    }
    const kind = cleanText(media.kind, 40);
    if (!MEDIA_KINDS.has(kind)) {
      return failure(`Attachment ${attachmentId} has an invalid media kind.`);
    }
    if (requestedKind && requestedKind !== kind) {
      return failure(
        `Attachment ${attachmentId} is ${kind}, not ${requestedKind}.`,
      );
    }
    return {
      ok: true,
      value: {
        op,
        afterBlockId: target.id,
        attachmentId,
        kind,
      },
    };
  }

  if (op === "move_block") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    const anchor = requireBlock(blocks, operation.afterBlockId);
    if (!anchor.ok) return failure(anchor.error);
    if (target.id === anchor.id) {
      return failure("A block cannot be moved after itself.");
    }
    return {
      ok: true,
      value: {
        op,
        blockId: target.id,
        afterBlockId: anchor.id,
      },
    };
  }

  if (op === "merge_blocks") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    const next = requireBlock(blocks, operation.nextBlockId);
    if (!next.ok) return failure(next.error);
    if (
      target.block.type !== "paragraph" ||
      next.block.type !== "paragraph"
    ) {
      return failure("merge_blocks requires two paragraph blocks.");
    }
    const order = [...blocks.keys()];
    const targetIndex = order.indexOf(target.id);
    if (order[targetIndex + 1] !== next.id) {
      return failure(
        "merge_blocks can only merge a paragraph with the paragraph " +
          "immediately after it.",
      );
    }
    const separator = cleanPatchText(operation.separator ?? "", 8);
    if (/[<>&]/.test(separator)) {
      return failure("merge_blocks separator must be plain text.");
    }
    return {
      ok: true,
      value: {
        op,
        blockId: target.id,
        nextBlockId: next.id,
        separator,
      },
    };
  }

  if (op === "split_paragraph") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    if (target.block.type !== "paragraph") {
      return failure("split_paragraph requires a paragraph block.");
    }
    const rawSegments = Array.isArray(operation.segments)
      ? operation.segments
      : [];
    if (rawSegments.length < 2 || rawSegments.length > 8) {
      return failure(
        "split_paragraph requires between 2 and 8 segments.",
      );
    }
    const segments = [];
    for (const raw of rawSegments) {
      if (
        !raw ||
        typeof raw !== "object" ||
        Array.isArray(raw)
      ) {
        return failure("Each split paragraph segment must be an object.");
      }
      const keyError = validateAllowedKeys(
        raw,
        new Set(["text", "heading", "headingLevel"]),
      );
      if (keyError) return failure(keyError);
      const text = cleanPatchText(raw.text, 8_000).trim();
      if (!text) {
        return failure("Split paragraph segments cannot be empty.");
      }
      const heading = cleanText(raw.heading, 160);
      let headingLevel = 2;
      if (heading) {
        headingLevel = raw.headingLevel === undefined
          ? 2
          : Number(raw.headingLevel);
        if (headingLevel !== 2 && headingLevel !== 3) {
          return failure("Split heading level must be 2 or 3.");
        }
      }
      segments.push({
        text,
        ...(heading ? { heading, headingLevel } : {}),
      });
    }
    const compact = (value) =>
      String(value ?? "").replace(/\s+/g, "");
    if (
      compact(segments.map((segment) => segment.text).join("")) !==
      compact(target.block.text)
    ) {
      return failure(
        "split_paragraph segments must preserve the paragraph text " +
          "without adding or removing words.",
      );
    }
    return {
      ok: true,
      value: {
        op,
        blockId: target.id,
        segments,
      },
    };
  }

  if (op === "suggest_proofreading") {
    const category = cleanText(operation.category, 30).toLowerCase();
    if (!PROOFREAD_CATEGORIES.has(category)) {
      return failure(
        `Proofreading category ${category || "(empty)"} is not supported.`,
      );
    }
    const severity = cleanText(
      operation.severity || "warning",
      20,
    ).toLowerCase();
    if (!PROOFREAD_SEVERITIES.has(severity)) {
      return failure(
        `Proofreading severity ${severity || "(empty)"} is not supported.`,
      );
    }
    const message = cleanText(operation.message, 500);
    if (message.length < 4) {
      return failure("Proofreading findings need a short reason.");
    }
    const rawIds = Array.isArray(operation.blockIds)
      ? operation.blockIds
      : [];
    if (rawIds.length < 1 || rawIds.length > 8) {
      return failure(
        "Proofreading findings require between 1 and 8 blockIds.",
      );
    }
    const blockIds = [];
    for (const rawId of rawIds) {
      const id = cleanText(rawId, 80);
      const target = requireBlock(blocks, id);
      if (!target.ok) return failure(target.error);
      if (!blockIds.includes(target.id)) blockIds.push(target.id);
    }
    return {
      ok: true,
      value: {
        op,
        category,
        severity,
        message,
        blockIds,
      },
    };
  }

  if (op === "suggest_media_review") {
    const issue = cleanText(operation.issue, 40).toLowerCase();
    if (!MEDIA_REVIEW_ISSUES.has(issue)) {
      return failure(
        `Media review issue ${issue || "(empty)"} is not supported.`,
      );
    }
    const severity = cleanText(
      operation.severity || "warning",
      20,
    ).toLowerCase();
    if (!PROOFREAD_SEVERITIES.has(severity)) {
      return failure(
        `Media review severity ${severity || "(empty)"} is not supported.`,
      );
    }
    const message = cleanText(operation.message, 500);
    if (message.length < 4) {
      return failure("Media review findings need a short reason.");
    }
    const rawIds = Array.isArray(operation.blockIds)
      ? operation.blockIds
      : [];
    if (rawIds.length < 1 || rawIds.length > 8) {
      return failure(
        "Media review findings require between 1 and 8 blockIds.",
      );
    }
    const blockIds = [];
    for (const rawId of rawIds) {
      const id = cleanText(rawId, 80);
      const target = requireBlock(blocks, id);
      if (!target.ok) return failure(target.error);
      if (!blockIds.includes(target.id)) blockIds.push(target.id);
    }
    return {
      ok: true,
      value: {
        op,
        issue,
        severity,
        message,
        blockIds,
      },
    };
  }

  if (op === "suggest_metadata") {
    const kind = cleanText(operation.kind, 30).toLowerCase();
    if (!METADATA_KINDS.has(kind)) {
      return failure(
        `Metadata suggestion kind ${kind || "(empty)"} is not supported.`,
      );
    }
    const value = cleanText(operation.value, 120);
    if (!value) {
      return failure("Metadata suggestions require a value.");
    }
    const rawIds = Array.isArray(operation.sourceBlockIds)
      ? operation.sourceBlockIds
      : [];
    if (rawIds.length < 1 || rawIds.length > 4) {
      return failure(
        "Metadata suggestions require between 1 and 4 sourceBlockIds.",
      );
    }
    const sourceBlockIds = [];
    for (const rawId of rawIds) {
      const id = cleanText(rawId, 80);
      const target = requireBlock(blocks, id);
      if (!target.ok) return failure(target.error);
      if (!sourceBlockIds.includes(target.id)) {
        sourceBlockIds.push(target.id);
      }
    }
    return {
      ok: true,
      value: {
        op,
        kind,
        value,
        sourceBlockIds,
      },
    };
  }

  if (op === "suggest_version") {
    const variant = cleanText(operation.variant, 40).toLowerCase();
    if (!VERSION_VARIANTS.has(variant)) {
      return failure(
        `Version variant ${variant || "(empty)"} is not supported.`,
      );
    }
    const text = cleanPatchText(operation.text, 12_000).trim();
    if (!text) return failure("Version suggestions require text.");
    return { ok: true, value: { op, variant, text } };
  }

  if (op === "insert_title") {
    const text = cleanText(operation.text, 160);
    if (!text) return failure("insert_title requires text.");
    if (
      Array.from(blocks.values()).some(
        (block) =>
          block.type === "heading" &&
          Number(block.headingLevel) === 1,
      )
    ) {
      return failure(
        "This post already has a title. Rewrite the existing H1 instead.",
      );
    }
    return { ok: true, value: { op, text } };
  }

  if (op === "insert_heading") {
    const anchor = requireBlock(blocks, operation.afterBlockId);
    if (!anchor.ok) return failure(anchor.error);
    const text = cleanText(operation.text, 160);
    if (!text) return failure("insert_heading requires short heading text.");
    const level = operation.level === undefined
      ? 2
      : Number(operation.level);
    if (level !== 2 && level !== 3) {
      return failure("insert_heading level must be 2 or 3.");
    }
    return {
      ok: true,
      value: {
        op,
        afterBlockId: anchor.id,
        text,
        level,
      },
    };
  }

  if (op === "insert_draft") {
    const text = cleanText(operation.text, 8_000);
    if (!text) return failure("insert_draft requires text.");
    const hasContent = Array.from(blocks.values()).some(
      (block) =>
        String(block.text || "").trim() ||
        Number(block.mediaCount) > 0,
    );
    if (hasContent) {
      return failure("An AI draft can replace only an empty post.");
    }
    return { ok: true, value: { op, text } };
  }

  if (op === "replace_text") {
    const target = requireBlock(blocks, operation.blockId);
    if (!target.ok) return failure(target.error);
    let from = cleanIndex(operation.from);
    let to = cleanIndex(operation.to);
    if ((from === null) !== (to === null)) {
      return failure("Both text positions must be supplied together.");
    }
    const hasFind =
      operation.find !== undefined && operation.find !== null;
    const normalizedFind = hasFind
      ? cleanPatchText(operation.find, 4_001)
      : "";
    const find = normalizedFind.slice(0, 4_000);
    if (hasFind && !find) {
      return failure("replace_text find must not be empty.");
    }
    if (normalizedFind.length > 4_000) {
      return failure("replace_text find is too long.");
    }
    if (hasFind && from !== null) {
      return failure(
        "Use either replace_text find or from/to, not both.",
      );
    }
    if (from !== null && (to < from || to > String(target.block.text || "").length)) {
      return failure("The selected text range is outside this block.");
    }
    const currentText = String(target.block.text || "");
    let normalizedMatch = false;
    if (hasFind) {
      const first = currentText.indexOf(find);
      if (first < 0) {
        const loose = normalizedMatchRange(currentText, find);
        if (!loose.ok) {
          return failure(
            loose.ambiguous
              ? `replace_text find matches more than once in block ${target.id}; include more surrounding text.`
              : `replace_text find was not found in block ${target.id}.`,
          );
        }
        from = loose.from;
        to = loose.to;
        normalizedMatch = true;
      } else {
        if (currentText.indexOf(find, first + 1) >= 0) {
          return failure(
            `replace_text find matches more than once in block ${target.id}; include more surrounding text.`,
          );
        }
        from = first;
        to = first + find.length;
      }
    }
    const replacement =
      hasFind || from !== null
        ? cleanPatchText(operation.text, 8_000)
        : cleanText(operation.text, 8_000);
    const protectedSource =
      from === null
        ? currentText
        : currentText.slice(from, to);
    const text =
      normalizedMatch && from !== null
        ? preserveOriginalStyle(protectedSource, replacement)
        : replacement;
    const nextText =
      from === null
        ? text
        : currentText.slice(0, from) +
          text +
          currentText.slice(to);
    const allowFactChanges = operation.allowFactChanges === true;
    if (!allowFactChanges) {
      const missing = missingProtectedFacts(
        protectedSource,
        nextText,
      );
      const added = addedProtectedFacts(
        currentText,
        nextText,
      );
      if (missing.length || added.length) {
        const messages = [];
        if (missing.length) {
          messages.push(
            `Rewrite would remove protected facts: ${missing.join(", ")}.`,
          );
        }
        if (added.length) {
          messages.push(
            `Rewrite would have added unsupported facts: ${added.join(", ")}.`,
          );
        }
        return failure(
          messages.join(" "),
        );
      }
    }
    return {
      ok: true,
      value: {
        op,
        blockId: target.id,
        text,
        ...(from === null ? {} : { from, to }),
        ...(hasFind ? { find } : {}),
        ...(allowFactChanges ? { allowFactChanges: true } : {}),
      },
    };
  }

  if (op === "suggest_title") {
    const text = cleanText(operation.text, 160);
    if (!text) return failure("suggest_title requires text.");
    return { ok: true, value: { op, text } };
  }

  if (op === "suggest_summary") {
    const variant = cleanText(operation.variant, 40).toLowerCase();
    if (!variant) {
      const text = cleanText(operation.text, 600);
      if (!text) return failure("suggest_summary requires text.");
      return { ok: true, value: { op, text } };
    }
    if (!SUMMARY_VARIANTS.has(variant)) {
      return failure(
        `Summary variant ${variant} is not supported.`,
      );
    }
    const rawIds = Array.isArray(operation.sourceBlockIds)
      ? operation.sourceBlockIds
      : [];
    const sourceBlockIds = [];
    for (const rawId of rawIds) {
      const id = cleanText(rawId, 80);
      if (!id || sourceBlockIds.includes(id)) continue;
      sourceBlockIds.push(id);
    }
    if (!sourceBlockIds.length) {
      return failure(
        "A typed summary candidate requires sourceBlockIds.",
      );
    }
    if (sourceBlockIds.length > 8) {
      return failure(
        "A summary candidate may cite at most eight source blocks.",
      );
    }
    const sourceBlocks = [];
    for (const id of sourceBlockIds) {
      const source = requireBlock(blocks, id);
      if (!source.ok) return failure(source.error);
      sourceBlocks.push(source.block);
    }
    const sourceText = sourceBlocks
      .map((block) => String(block.text || "").trim())
      .filter(Boolean)
      .join("\n");
    if (!sourceText) {
      return failure(
        "Summary sourceBlockIds must include a text block.",
      );
    }
    let text = "";
    let items = [];
    if (variant === "key_points") {
      if (
        !Array.isArray(operation.items) ||
        operation.items.length < 3 ||
        operation.items.length > 5
      ) {
        return failure(
          "Key-point summaries require between 3 and 5 items.",
        );
      }
      items = operation.items.map((item) => cleanText(item, 500));
      if (items.some((item) => !item)) {
        return failure("Key-point summary items cannot be empty.");
      }
      text = items.map((item) => `• ${item}`).join("\n");
    } else if (variant === "three_line") {
      if (operation.items !== undefined) {
        if (
          !Array.isArray(operation.items) ||
          operation.items.length !== 3
        ) {
          return failure("Three-line summaries require exactly 3 lines.");
        }
        items = operation.items.map((item) => cleanText(item, 400));
      } else {
        items = String(operation.text ?? "")
          .split(/\r?\n/)
          .map((item) => cleanText(item, 400))
          .filter(Boolean);
      }
      const lines = items.filter(Boolean);
      if (lines.length !== 3) {
        return failure("Three-line summaries require exactly 3 lines.");
      }
      items = lines;
      text = items.join("\n");
    } else {
      if (operation.items !== undefined) {
        return failure(
          `${variant} summaries do not accept items.`,
        );
      }
      const limit = variant === "share_copy" ? 500 : 400;
      text = cleanText(operation.text, limit).replace(/\s+/g, " ");
      if (!text) return failure(`suggest_summary ${variant} requires text.`);
    }
    if (variant === "original_sentence") {
      const normalizedSource = sourceText.replace(/\s+/g, " ");
      const normalizedQuote = text.replace(/\s+/g, " ");
      if (!normalizedSource.includes(normalizedQuote)) {
        return failure(
          "Today's sentence must quote a cited source block verbatim.",
        );
      }
    } else {
      const added = addedProtectedFacts(sourceText, text);
      if (added.length) {
        return failure(
          `Summary candidate added unsupported facts: ${added.join(", ")}.`,
        );
      }
    }
    return {
      ok: true,
      value: {
        op,
        variant,
        text,
        ...(items.length ? { items } : {}),
        sourceBlockIds,
      },
    };
  }

  if (op === "suggest_draft") {
    const text = cleanText(operation.text, 8_000);
    if (!text) return failure("suggest_draft requires text.");
    return { ok: true, value: { op, text } };
  }

  const text = cleanText(operation.text, 8_000);
  if (!text) return failure(`${op} requires text.`);
  return { ok: true, value: { op, text } };
}

export function normalizeCommandPlan(plan, snapshot = {}) {
  if (!plan || typeof plan !== "object" || Array.isArray(plan)) {
    return failure("AI did not return an edit plan.");
  }
  if (Number(plan.version) !== 1) {
    return failure("The edit plan version is not supported.");
  }
  const scope = cleanText(plan.scope || "document", 40);
  if (!["document", "block", "selection"].includes(scope)) {
    return failure("The edit plan scope is invalid.");
  }
  const operations = Array.isArray(plan.operations)
    ? plan.operations
    : [];
  if (!operations.length) {
    return failure("The edit plan contains no operations.");
  }
  if (operations.length > MAX_OPERATIONS) {
    return failure(`An edit plan may contain at most ${MAX_OPERATIONS} operations.`);
  }

  const blocks = blockMap(snapshot);
  const normalized = [];
  for (const rawOperation of operations) {
    let operation = rawOperation;
    if (
      rawOperation &&
      typeof rawOperation === "object" &&
      !Array.isArray(rawOperation) &&
      rawOperation.op === undefined &&
      typeof rawOperation.type === "string"
    ) {
      const { type, ...rest } = rawOperation;
      operation = { ...rest, op: type };
    }
    const result = normalizeOperation(operation, snapshot, blocks);
    if (!result.ok) return result;
    normalized.push(result.value);
  }
  const styleWriters = normalized.filter((operation) =>
    WHOLE_POST_STYLE_OPS.has(operation.op)
  );
  if (styleWriters.length > 1) {
    return failure(
      "The plan contains more than one whole-post style operation.",
    );
  }
  if (
    normalized.some((operation) => operation.op === "no_change") &&
    normalized.length > 1
  ) {
    return failure("no_change cannot be combined with edit operations.");
  }

  return {
    ok: true,
    plan: {
      version: 1,
      scope,
      summary: cleanText(plan.summary, 300),
      operations: normalized,
    },
    warnings: [],
    error: "",
  };
}

const LOCAL_NUMBERS = {
  一: 1,
  二: 2,
  两: 2,
  三: 3,
  四: 4,
  五: 5,
  六: 6,
  七: 7,
  八: 8,
  九: 9,
  十: 10,
};

function localNumber(value) {
  const source = String(value || "").trim();
  if (/^\d+$/.test(source)) return Number(source);
  if (LOCAL_NUMBERS[source]) return LOCAL_NUMBERS[source];
  const ten = source.match(/^十([一二三四五六七八九])$/);
  if (ten) return 10 + LOCAL_NUMBERS[ten[1]];
  return 0;
}

export function localEditorCommandPlan(command, snapshot = {}) {
  const clean = String(command || "").trim();
  if (!clean || !/(列表|表格|表|table)/i.test(clean)) {
    return { ok: false, plan: null, error: "" };
  }
  const rowFirst = clean.match(
    /([一二两三四五六七八九十\d]+)\s*行\s*([一二两三四五六七八九十\d]+)\s*列/,
  );
  const columnFirst = clean.match(
    /([一二两三四五六七八九十\d]+)\s*列\s*([一二两三四五六七八九十\d]+)\s*行/,
  );
  if (!rowFirst && !columnFirst) {
    return { ok: false, plan: null, error: "" };
  }
  const rows = localNumber(
    rowFirst ? rowFirst[1] : columnFirst[2],
  );
  const columns = localNumber(
    rowFirst ? rowFirst[2] : columnFirst[1],
  );
  const anchor = String(snapshot?.selection?.blockId || "").trim() ||
    String(
      Array.isArray(snapshot?.blocks) && snapshot.blocks.length
        ? snapshot.blocks[snapshot.blocks.length - 1].id
        : "",
    );
  if (!anchor) {
    return {
      ok: false,
      plan: null,
      error: "Place the cursor in the post before inserting a table.",
    };
  }
  return normalizeCommandPlan(
    {
      version: 1,
      scope: "block",
      summary: `Insert a ${rows}-row ${columns}-column table.`,
      operations: [
        {
          op: "insert_table",
          afterBlockId: anchor,
          rows,
          columns,
        },
      ],
    },
    snapshot,
  );
}
