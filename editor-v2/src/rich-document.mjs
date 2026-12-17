function fileUrl(path) {
  const value = String(path || "").trim();
  if (!value) return "";
  if (value.startsWith("file://")) return value;
  return `file://${value.startsWith("/") ? "" : "/"}${value}`;
}

function pathFromFileUrl(value) {
  const url = String(value || "").trim();
  if (!url.startsWith("file://")) return url;
  const path = url.slice("file://".length);
  try {
    return decodeURIComponent(path.startsWith("/") ? path : `/${path}`);
  } catch (_error) {
    return path;
  }
}

function attribute(tag, name) {
  const escaped = name.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const match = tag.match(
    new RegExp(`\\b${escaped}\\s*=\\s*(?:"([^"]*)"|'([^']*)'|([^\\s>]+))`, "i"),
  );
  return String(match?.[1] ?? match?.[2] ?? match?.[3] ?? "").trim();
}

function replaceAttribute(tag, name, value) {
  const escaped = name.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const pattern = new RegExp(
    `(\\b${escaped}\\s*=\\s*)(?:"[^"]*"|'[^']*'|[^\\s>]+)`,
    "i",
  );
  if (pattern.test(tag)) {
    return tag.replace(pattern, `$1"${value}"`);
  }
  return tag.replace(/\s*\/?>$/, (ending) =>
    ` ${name}="${value}"${ending.startsWith("/") ? "/>" : ">"}`,
  );
}

function attachmentIndex(attachments) {
  const byId = new Map();
  const byName = new Map();
  const nameKeys = new Map();
  const ambiguousNames = new Set();
  attachments.forEach((item) => {
    const id = String(item?.id || "").trim();
    const name = String(item?.file_name || item?.name || "").trim();
    if (id) byId.set(id, item);
    if (!name) return;
    const resourceKey = String(
      item?.local_path ||
        item?.cached_path ||
        item?.path ||
        id,
    );
    const existingKey = nameKeys.get(name);
    if (existingKey && existingKey !== resourceKey) {
      ambiguousNames.add(name);
      return;
    }
    nameKeys.set(name, resourceKey);
    if (!byName.has(name)) byName.set(name, item);
  });
  ambiguousNames.forEach((name) => {
    byName.delete(name);
  });
  return { byId, byName };
}

function localAttachmentIndex(id, clientEntryId, attachments) {
  const value = String(id || "");
  if (!value.startsWith("local-")) return -1;
  const prefix = clientEntryId ? `local-${clientEntryId}-` : "";
  const suffix = prefix && value.startsWith(prefix)
    ? value.slice(prefix.length)
    : value.slice(value.lastIndexOf("-") + 1);
  const index = Number(suffix);
  return Number.isInteger(index) && index >= 0 && index < attachments.length
    ? index
    : -1;
}

function resolveNode(tag, nodeName, attachments, options, state) {
  const attachmentId = attribute(tag, "data-attachment-id");
  const alt = attribute(tag, "alt") || attribute(tag, "data-caption");
  const src = attribute(tag, "src");
  const index = attachmentIndex(attachments);
  const catalogIndex = attachmentIndex(options.catalog || []);
  const localIndex = localAttachmentIndex(
    attachmentId,
    String(options.clientEntryId || ""),
    attachments,
  );
  const draftIndex = attachmentId.startsWith("draft-")
    ? Number(attachmentId.slice(6))
    : -1;
  const draftReference = attachmentId.startsWith("draft-");
  const draft = Number.isInteger(draftIndex) && draftIndex >= 0
    ? (options.drafts || [])[draftIndex] || null
    : null;
  let file = index.byId.get(attachmentId) ||
    (localIndex >= 0 ? attachments[localIndex] : null) ||
    draft ||
    index.byName.get(alt) ||
    (draftReference ? null : catalogIndex.byId.get(attachmentId)) ||
    catalogIndex.byName.get(alt);
  let recovered = false;
  if (
    file &&
    options.recoverMissing &&
    !index.byId.has(attachmentId) &&
    !draft &&
    localIndex < 0
  ) {
    const key = String(
      file.id ||
        file.file_name ||
        file.local_path ||
        file.cached_path ||
        "",
    );
    recovered = true;
    const existing = state.recoveredByKey.get(key);
    if (existing) {
      file = existing;
    } else {
      const draft = {
        id: `draft-${state.drafts.length}`,
        name: String(file.file_name || file.name || "Photo"),
        mimeType: String(file.mime_type || file.mimeType || ""),
        path: String(
          file.local_path || file.cached_path || file.path || "",
        ),
      };
      state.drafts.push(draft);
      state.recovered.push(draft);
      state.recoveredByKey.set(key, draft);
      file = draft;
    }
  }
  const path = String(
    file?.local_path ||
      file?.cached_path ||
      file?.path ||
      "",
  );
  if (!file || !path) {
    if (!src) {
      state.unresolved.push({
        attachmentId,
        fileName: alt,
        reason: file ? "missing_path" : "missing_attachment",
      });
    }
    return tag;
  }
  const mime = String(file.mime_type || file.mimeType || "");
  const expected = nodeName === "img" ? "image/" : "video/";
  if (mime && !mime.startsWith(expected)) {
    state.unresolved.push({
      attachmentId,
      fileName: alt || String(file.file_name || file.name || ""),
      reason: "media_type_mismatch",
    });
    return tag;
  }
  const mediaKey = String(
    file.id ||
      file.name ||
      file.file_name ||
      path,
  );
  if (options.dedupe && state.seenMedia.has(mediaKey)) {
    return "";
  }
  state.seenMedia.add(mediaKey);
  let resolved = replaceAttribute(tag, "src", fileUrl(path));
  if (file.id || recovered) {
    resolved = replaceAttribute(
      resolved,
      "data-attachment-id",
      String(file.id || ""),
    );
  }
  return resolved;
}

function removeEmptyGalleries(html) {
  let result = String(html || "");
  let previous = "";
  while (result !== previous) {
    previous = result;
    result = result.replace(
      /<figure\b[^>]*\bclass="[^"]*\bjournal-gallery\b[^"]*"[^>]*>[\s\S]*?<\/figure>/gi,
      (figure) => /<(?:img|video)\b/i.test(figure) ? figure : "",
    );
  }
  return result;
}

export function resolveRichMediaReferences(
  html,
  attachments = [],
  options = {},
) {
  const source = String(html || "");
  const media = Array.isArray(attachments) ? attachments : [];
  const state = {
    drafts: Array.isArray(options.drafts)
      ? options.drafts
      : [],
    unresolved: [],
    recovered: [],
    recoveredByKey: new Map(),
    seenMedia: new Set(),
  };
  let result = source.replace(
    /<(img|video)\b[^>]*>/gi,
    (tag, nodeName) => resolveNode(
      tag,
      String(nodeName).toLowerCase(),
      media,
      options,
      state,
    ),
  );
  result = removeEmptyGalleries(result);
  return {
    ok: state.unresolved.length === 0,
    html: result,
    unresolved: state.unresolved,
    recovered: state.recovered,
    drafts: state.drafts,
  };
}

export function validateRichMediaReferences(
  html,
  attachments = [],
  options = {},
) {
  return resolveRichMediaReferences(html, attachments, options);
}

export function collectRichMediaCatalogFromHtml(html) {
  const source = String(html || "");
  const catalog = [];
  const seen = new Set();
  source.replace(/<(img|video)\b[^>]*>/gi, (tag, nodeName) => {
    const src = attribute(tag, "src");
    if (!src) return tag;
    const path = pathFromFileUrl(src);
    const id = attribute(tag, "data-attachment-id") || path;
    if (!id || seen.has(id)) return tag;
    const name = attribute(tag, "alt") ||
      attribute(tag, "data-caption") ||
      path.split("/").pop() ||
      "Media";
    seen.add(id);
    catalog.push({
      id,
      file_name: name,
      mime_type: String(nodeName).toLowerCase() === "img"
        ? "image/*"
        : "video/*",
      local_path: path,
      cached_path: path,
    });
    return tag;
  });
  return catalog;
}
