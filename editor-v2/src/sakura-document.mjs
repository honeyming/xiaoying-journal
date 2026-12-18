import { resolveRichMediaReferences } from "./rich-document.mjs";

export const SAKURA_DOCUMENT_SCHEMA = "xiaoying.sakura-document";
export const SAKURA_DOCUMENT_VERSION = 1;

const BLOCK_ID_PATTERN = /^[A-Za-z0-9][A-Za-z0-9._:-]{0,79}$/;
const EDITOR_NODE_TYPES = new Set([
  "doc",
  "paragraph",
  "text",
  "heading",
  "hardBreak",
  "blockquote",
  "bulletList",
  "orderedList",
  "listItem",
  "codeBlock",
  "horizontalRule",
  "image",
  "videoAttachment",
  "attachmentMedia",
  "journalAccessory",
  "mediaGallery",
  "htmlSnippet",
  "inlineHtmlSnippet",
  "simpleTable",
  "tableRow",
  "tableCell",
  "canvasBlock",
  "mindMap",
]);

let fallbackIdCounter = 0;

function cloneJson(value) {
  if (value === undefined) return undefined;
  return JSON.parse(JSON.stringify(value));
}

function isObject(value) {
  return !!value && typeof value === "object" && !Array.isArray(value);
}

function newBlockId() {
  fallbackIdCounter += 1;
  return (
    "sd-" +
    Date.now().toString(36) +
    "-" +
    fallbackIdCounter.toString(36) +
    "-" +
    Math.random().toString(36).slice(2, 7)
  );
}

function validBlockId(value) {
  return (
    typeof value === "string" &&
    BLOCK_ID_PATTERN.test(value.trim())
  );
}

function normalizeDocumentContent(content, idFactory) {
  const root = content?.type === "doc"
    ? cloneJson(content)
    : {
        type: "doc",
        content: Array.isArray(content) ? cloneJson(content) : [],
      };
  const usedBlockIds = new Set();
  let changed = false;
  root.type = "doc";
  root.content = Array.isArray(root.content) ? root.content : [];
  root.content = root.content.map((node) => {
    if (!isObject(node) || typeof node.type !== "string" || !node.type) {
      changed = true;
      return {
        type: "paragraph",
        attrs: {
          blockId: nextUniqueBlockId(idFactory, usedBlockIds),
        },
        content: [
          {
            type: "text",
            text: safeJsonText(node),
          },
        ],
      };
    }
    const normalized = cloneJson(node);
    const attrs = isObject(normalized.attrs)
      ? { ...normalized.attrs }
      : {};
    let blockId =
      typeof attrs.blockId === "string" ? attrs.blockId.trim() : "";
    if (!validBlockId(blockId) || usedBlockIds.has(blockId)) {
      blockId = nextUniqueBlockId(idFactory, usedBlockIds);
      changed = true;
    } else {
      usedBlockIds.add(blockId);
    }
    if (attrs.blockId !== blockId) changed = true;
    normalized.attrs = { ...attrs, blockId };
    return normalized;
  });
  return { root, changed };
}

function nextUniqueBlockId(idFactory, used) {
  let candidate = String(idFactory() || "").trim();
  if (!validBlockId(candidate)) candidate = newBlockId();
  while (used.has(candidate)) {
    candidate = newBlockId();
  }
  used.add(candidate);
  return candidate;
}

function safeJsonText(value) {
  try {
    return JSON.stringify(value);
  } catch (_error) {
    return String(value ?? "");
  }
}

function parseDocumentInput(input) {
  let value = input;
  if (typeof value === "string") {
    const source = value.trim();
    if (!source) {
      return {
        ok: true,
        value: { type: "doc", content: [] },
        sourceSchema: "",
        sourceVersion: 0,
      };
    }
    try {
      value = JSON.parse(source);
    } catch (_error) {
      return {
        ok: false,
        code: "invalid_json",
        error: "SakuraDocument JSON is invalid.",
      };
    }
  }
  if (value == null) {
    return {
      ok: true,
      value: { type: "doc", content: [] },
      sourceSchema: "",
      sourceVersion: 0,
    };
  }
  if (!isObject(value)) {
    return {
      ok: false,
      code: "invalid_document",
      error: "SakuraDocument must be an object.",
    };
  }
  if (value.schema === SAKURA_DOCUMENT_SCHEMA) {
    const version = Number(value.version ?? 0);
    if (!Number.isInteger(version) || version < 0) {
      return {
        ok: false,
        code: "invalid_version",
        error: "SakuraDocument version is invalid.",
      };
    }
    if (version > SAKURA_DOCUMENT_VERSION) {
      return {
        ok: false,
        code: "future_version",
        error:
          "This note uses a newer SakuraDocument version than this app supports.",
      };
    }
    if (!isObject(value.content)) {
      return {
        ok: false,
        code: "missing_content",
        error: "SakuraDocument content is missing.",
      };
    }
    return {
      ok: true,
      value: value.content,
      sourceSchema: value.schema,
      sourceVersion: version,
    };
  }
  if (value.schema && value.schema !== SAKURA_DOCUMENT_SCHEMA) {
    return {
      ok: false,
      code: "unsupported_schema",
      error: "This is not a SakuraDocument payload.",
    };
  }
  if (isObject(value.document)) {
    const nested = parseDocumentInput(value.document);
    if (!nested.ok) return nested;
    return {
      ...nested,
      sourceSchema:
        nested.sourceSchema || String(value.schema || ""),
      sourceVersion:
        nested.sourceVersion || Number(value.version || 0),
    };
  }
  if (value.type === "doc") {
    return {
      ok: true,
      value,
      sourceSchema: "",
      sourceVersion: 0,
    };
  }
  if (value.content?.type === "doc" || Array.isArray(value.content)) {
    return {
      ok: true,
      value:
        value.content?.type === "doc"
          ? value.content
          : {
              type: "doc",
              content: value.content,
            },
      sourceSchema: String(value.schema || ""),
      sourceVersion: Number(value.version || 0),
    };
  }
  return {
    ok: false,
    code: "invalid_document",
    error: "SakuraDocument content could not be identified.",
  };
}

export function migrateSakuraDocument(input, options = {}) {
  const parsed = parseDocumentInput(input);
  if (!parsed.ok) return parsed;
  const idFactory =
    typeof options.idFactory === "function"
      ? options.idFactory
      : newBlockId;
  const normalized = normalizeDocumentContent(
    parsed.value,
    idFactory,
  );
  const document = {
    schema: SAKURA_DOCUMENT_SCHEMA,
    version: SAKURA_DOCUMENT_VERSION,
    content: normalized.root,
  };
  const validation = validateSakuraDocument(document);
  if (!validation.ok) {
    return {
      ok: false,
      code: "invalid_document",
      error: validation.errors.join("; "),
    };
  }
  return {
    ok: true,
    document,
    changed:
      normalized.changed ||
      parsed.sourceSchema !== SAKURA_DOCUMENT_SCHEMA ||
      parsed.sourceVersion !== SAKURA_DOCUMENT_VERSION,
    sourceSchema: parsed.sourceSchema,
    sourceVersion: parsed.sourceVersion,
  };
}

export function createSakuraDocument(content, options = {}) {
  const migrated = migrateSakuraDocument(content, options);
  if (!migrated.ok) {
    throw new Error(
      migrated.error || "SakuraDocument could not be created.",
    );
  }
  return migrated.document;
}

export function validateSakuraDocument(document) {
  const errors = [];
  if (!isObject(document)) {
    return { ok: false, errors: ["document must be an object"] };
  }
  if (document.schema !== SAKURA_DOCUMENT_SCHEMA) {
    errors.push("schema must be " + SAKURA_DOCUMENT_SCHEMA);
  }
  if (document.version !== SAKURA_DOCUMENT_VERSION) {
    errors.push("version must be " + SAKURA_DOCUMENT_VERSION);
  }
  if (!isObject(document.content) || document.content.type !== "doc") {
    errors.push("content must be a ProseMirror doc node");
  } else if (!Array.isArray(document.content.content)) {
    errors.push("content.content must be an array");
  }
  const seen = new Set();
  const blocks = Array.isArray(document.content?.content)
    ? document.content.content
    : [];
  blocks.forEach((block, index) => {
    const blockId = block?.attrs?.blockId;
    if (!validBlockId(blockId)) {
      errors.push(`block ${index} has an invalid blockId`);
    } else if (seen.has(blockId)) {
      errors.push(`block ${index} repeats blockId ${blockId}`);
    } else {
      seen.add(blockId);
    }
  });
  return { ok: errors.length === 0, errors };
}

export function isEditorCompatibleSakuraDocument(document) {
  const validation = validateSakuraDocument(document);
  if (!validation.ok) return false;
  let compatible = true;
  walkNodes(document.content, (node) => {
    if (!EDITOR_NODE_TYPES.has(node?.type)) compatible = false;
  });
  return compatible;
}

function walkNodes(node, visitor) {
  if (!isObject(node)) return;
  visitor(node);
  if (!Array.isArray(node.content)) return;
  node.content.forEach((child) => walkNodes(child, visitor));
}

function decodeGalleryItems(value) {
  if (typeof value !== "string" || !value.trim()) return null;
  const source = value.trim();
  try {
    const decoded = /^\[/.test(source)
      ? source
      : decodeURIComponent(source);
    const items = JSON.parse(decoded);
    return Array.isArray(items) ? items : null;
  } catch (_error) {
    return null;
  }
}

export function inspectSakuraDocument(document) {
  const migrated = migrateSakuraDocument(document);
  const normalized = migrated.ok ? migrated.document : document;
  const attachmentIds = new Set();
  let nodeCount = 0;
  let mediaCount = 0;
  walkNodes(normalized?.content, (node) => {
    nodeCount += 1;
    if (node.type === "image" || node.type === "videoAttachment") {
      const id = String(node.attrs?.attachmentId || "").trim();
      if (id) attachmentIds.add(id);
      mediaCount += 1;
      return;
    }
    if (node.type === "mediaGallery") {
      const items = decodeGalleryItems(node.attrs?.items);
      if (items) {
        items.forEach((item) => {
          const id = String(item?.attachmentId || "").trim();
          if (id) attachmentIds.add(id);
          mediaCount += 1;
        });
      }
      return;
    }
    if (
      node.type === "htmlSnippet" ||
      node.type === "inlineHtmlSnippet"
    ) {
      const html = String(node.attrs?.html || "");
      const matches = html.matchAll(
        /<(?:img|video)\b[^>]*\bdata-attachment-id=["']([^"']+)["']/gi,
      );
      for (const match of matches) {
        if (match[1]) attachmentIds.add(match[1].trim());
        mediaCount += 1;
      }
    }
  });
  return {
    blockCount: Array.isArray(normalized?.content?.content)
      ? normalized.content.content.length
      : 0,
    nodeCount,
    mediaCount,
    attachmentIds: [...attachmentIds].sort(),
  };
}

function escapeAttribute(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/"/g, "&quot;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;");
}

function attributeValue(tag, name) {
  const escaped = name.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const match = String(tag || "").match(
    new RegExp(
      `\\b${escaped}\\s*=\\s*(?:"([^"]*)"|'([^']*)'|([^\\s>]+))`,
      "i",
    ),
  );
  return String(
    match?.[1] ?? match?.[2] ?? match?.[3] ?? "",
  )
    .replace(/&quot;/g, '"')
    .replace(/&lt;/g, "<")
    .replace(/&gt;/g, ">")
    .replace(/&amp;/g, "&");
}

function hydrateMediaTag(
  tag,
  nodeName,
  attachments,
  options,
  state,
) {
  const result = resolveRichMediaReferences(tag, attachments, {
    ...options,
    drafts: state.drafts,
    dedupe: false,
  });
  state.drafts = result.drafts;
  state.unresolved.push(...(result.unresolved || []));
  state.recovered.push(...(result.recovered || []));
  if (!result.ok) return null;
  const opening = String(result.html || "").match(
    new RegExp(`^<${nodeName}\\b[^>]*>`, "i"),
  )?.[0];
  if (!opening) return null;
  return {
    src: attributeValue(opening, "src"),
    attachmentId: attributeValue(opening, "data-attachment-id"),
  };
}

export function hydrateSakuraDocumentMedia(
  document,
  attachments = [],
  options = {},
) {
  const migrated = migrateSakuraDocument(document);
  if (!migrated.ok) return migrated;
  const output = cloneJson(migrated.document);
  const media = Array.isArray(attachments) ? attachments : [];
  const state = {
    drafts: Array.isArray(options.drafts) ? options.drafts : [],
    unresolved: [],
    recovered: [],
  };
  const resolverOptions = {
    clientEntryId: String(options.clientEntryId || ""),
    catalog: Array.isArray(options.catalog) ? options.catalog : [],
    recoverMissing: !!options.recoverMissing,
  };
  function hydrateNode(node) {
    if (!isObject(node)) return;
    if (node.type === "image" || node.type === "videoAttachment") {
      const isImage = node.type === "image";
      const attrs = isObject(node.attrs) ? { ...node.attrs } : {};
      const tag = isImage
        ? `<img data-attachment-id="${escapeAttribute(attrs.attachmentId)}" alt="${escapeAttribute(attrs.alt)}" src="${escapeAttribute(attrs.src)}">`
        : `<video data-attachment-id="${escapeAttribute(attrs.attachmentId)}" data-caption="${escapeAttribute(attrs.caption)}" src="${escapeAttribute(attrs.src)}"></video>`;
      const resolved = hydrateMediaTag(
        tag,
        isImage ? "img" : "video",
        media,
        resolverOptions,
        state,
      );
      if (resolved) {
        if (resolved.src) attrs.src = resolved.src;
        if (resolved.attachmentId) {
          attrs.attachmentId = resolved.attachmentId;
        }
        node.attrs = attrs;
      }
    } else if (node.type === "mediaGallery") {
      const attrs = isObject(node.attrs) ? { ...node.attrs } : {};
      const items = decodeGalleryItems(attrs.items);
      if (items) {
        let changed = false;
        const updated = items.map((item) => {
          if (!isObject(item)) return item;
          const isVideo = item.kind === "video";
          const tag = isVideo
            ? `<video data-attachment-id="${escapeAttribute(item.attachmentId)}" data-caption="${escapeAttribute(item.alt)}" src="${escapeAttribute(item.src)}"></video>`
            : `<img data-attachment-id="${escapeAttribute(item.attachmentId)}" alt="${escapeAttribute(item.alt)}" src="${escapeAttribute(item.src)}">`;
          const resolved = hydrateMediaTag(
            tag,
            isVideo ? "video" : "img",
            media,
            resolverOptions,
            state,
          );
          if (!resolved) return item;
          changed = true;
          return {
            ...item,
            ...(resolved.src ? { src: resolved.src } : {}),
            ...(resolved.attachmentId
              ? { attachmentId: resolved.attachmentId }
              : {}),
          };
        });
        if (changed) {
          attrs.items = encodeURIComponent(JSON.stringify(updated));
          node.attrs = attrs;
        }
      }
    } else if (
      (node.type === "htmlSnippet" ||
        node.type === "inlineHtmlSnippet") &&
      typeof node.attrs?.html === "string" &&
      node.attrs.html
    ) {
      const result = resolveRichMediaReferences(
        node.attrs.html,
        media,
        {
          ...resolverOptions,
          drafts: state.drafts,
          dedupe: false,
        },
      );
      state.drafts = result.drafts;
      state.unresolved.push(...(result.unresolved || []));
      state.recovered.push(...(result.recovered || []));
      if (result.ok) {
        node.attrs = {
          ...node.attrs,
          html: result.html,
        };
      }
    }
    if (Array.isArray(node.content)) {
      node.content.forEach(hydrateNode);
    }
  }
  hydrateNode(output.content);
  return {
    ok: state.unresolved.length === 0,
    document: output,
    unresolved: state.unresolved,
    recovered: state.recovered,
    drafts: state.drafts,
  };
}
