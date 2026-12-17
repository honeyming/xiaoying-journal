function safeMarkerKey(value) {
  return String(value || "")
    .replace(/[^A-Za-z0-9:_-]/g, "-")
    .replace(/-+/g, "-")
    .slice(0, 100);
}

function escapeAttribute(value) {
  return String(value || "")
    .replace(/&/g, "&amp;")
    .replace(/"/g, "&quot;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;");
}

function escapeRegExp(value) {
  return String(value).replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

export function snippetCssBlock(key, css) {
  const marker = safeMarkerKey(key);
  const source = String(css || "").trim();
  if (!marker || !source) return "";
  return [
    `/*sp:${marker}*/`,
    source,
    `/*sp-end:${marker}*/`,
  ].join("\n");
}

export function upsertSnippetCss(base, key, css) {
  const marker = safeMarkerKey(key);
  const block = snippetCssBlock(marker, css);
  const source = String(base || "").trim();
  if (!marker) return source;
  const pattern = new RegExp(
    `${escapeRegExp(`/*sp:${marker}*/`)}[\\s\\S]*?` +
      escapeRegExp(`/*sp-end:${marker}*/`),
    "g",
  );
  const preserved = source.replace(pattern, "").trim();
  return [preserved, block].filter(Boolean).join("\n\n");
}

export function wrapSnippetHtml(item) {
  const key = String(item?.key || "").trim();
  const html = String(item?.html || "").trim();
  if (!key || !html) return "";
  return (
    '<div class="journal-html-snippet" data-html-snippet="true" ' +
    `data-snippet-id="${escapeAttribute(key)}" ` +
    `data-snippet-css-marker="${escapeAttribute(key)}" ` +
    `data-snippet-html="${encodeURIComponent(html)}"></div>`
  );
}

export function wrapInlineSnippetHtml(item) {
  const key = String(item?.key || "").trim();
  const html = String(item?.html || "").trim();
  if (!key || !html) return "";
  return (
    '<span class="journal-inline-snippet" data-inline-snippet="true" ' +
    `data-snippet-id="${escapeAttribute(key)}" ` +
    `data-snippet-html="${encodeURIComponent(html)}"></span>`
  );
}

export function expandSnippetHtml(html) {
  return String(html || "").replace(
    /<(div|span)\b[^>]*\bdata-(?:html|inline)-snippet="true"[^>]*>\s*<\/\1>/gi,
    (wrapper) => {
      const match = wrapper.match(
        /\bdata-snippet-html="([^"]*)"/i,
      );
      if (!match) return wrapper;
      try {
        return decodeURIComponent(match[1]);
      } catch {
        return wrapper;
      }
    },
  );
}
