import {
  Editor,
  Extension,
  Mark,
  mergeAttributes,
  Node,
} from "@tiptap/core";
import Image from "@tiptap/extension-image";
import Placeholder from "@tiptap/extension-placeholder";
import StarterKit from "@tiptap/starter-kit";
import { marked } from "marked";
import TurndownService from "turndown";
import { DOMSerializer } from "@tiptap/pm/model";
import { Plugin } from "@tiptap/pm/state";
import { closeHistory } from "prosemirror-history";
import {
  localEditorCommandPlan,
  normalizeCommandPlan,
} from "./ai-command.mjs";
import {
  evaluateEditorialQuality,
  evaluateLayout,
  evaluateTextRewrite,
  extractProtectedFacts,
  qualitySummary,
} from "./editorial-quality.mjs";
import {
  buildAiSnapshot,
  createAiCommandController,
  planCommand,
} from "./editor-command.mjs";
import {
  CSS_QUICK_ACTIONS,
  HTML_INSERT_ACTIONS,
  HTML_WRAP_ACTIONS,
  cssQuickAction,
  htmlInsertAction,
  htmlWrapAction,
  mergeCssDeclarations,
} from "./snippets.mjs";
import {
  findTextMatches,
  nextTextMatch,
  previousTextMatch,
  replacementRanges,
} from "./find-replace.mjs";
import {
  COMMON_SYMBOLS,
  SYMBOL_GROUPS,
  WRITING_TEMPLATES,
  filterWritingCommands,
  suggestWritingTemplates,
} from "./writing-tools.mjs";
import { suggestTags } from "./tag-suggestions.mjs";
import {
  expandSnippetHtml,
  upsertSnippetCss,
  wrapSnippetHtml,
} from "./snippet-code.mjs";
import {
  INLINE_SNIPPETS,
  SNIPPETS,
  STRUCTURE_SNIPPETS,
  cssMarkerForSnippet,
  findSnippet,
  snippetCategories,
} from "./hermes-snippets.mjs";
import {
  findSafeOrnament,
  safeOrnaments,
} from "./svg-accessories.mjs";
import {
  collectRichMediaCatalogFromHtml,
  resolveRichMediaReferences,
  validateRichMediaReferences,
} from "./rich-document.mjs";
import {
  SAKURA_DOCUMENT_SCHEMA,
  SAKURA_DOCUMENT_VERSION,
  createSakuraDocument,
  hydrateSakuraDocumentMedia,
  inspectSakuraDocument,
  isEditorCompatibleSakuraDocument,
  migrateSakuraDocument,
  validateSakuraDocument,
} from "./sakura-document.mjs";
import {
  MEDIA_LAYOUTS,
  POLISH_TABS,
  buildPolishSections,
  defaultPolishTab,
  normalizePolishContext,
} from "./unified-polish.mjs";
import {
  applyMindMapOperations,
  applyMindMapTemplate,
  decodeMindMapTree,
  defaultMindMap,
  encodeMindMapTree,
  mindMapDomSpec,
  mindMapExport,
  mindMapFromOutline,
  mindMapHtml,
  mindMapImport,
  mindMapOutline,
  mindMapReview,
  mindMapStorage,
  mindMapTemplates,
  MIND_MAP_LAYOUTS,
  MIND_MAP_TONES,
  normalizeMindMap,
} from "./mind-map.mjs";
import {
  APP_ACCESSORIES,
  APP_ACCESSORY_CSS,
  APP_ACCESSORY_STYLE_KEY,
  DEFAULT_PORTRAIT_SIZE,
  DEFAULT_PORTRAIT_ALIGNMENT,
  PORTRAIT_ALIGNMENTS,
  PORTRAIT_SIZES,
  alignPortraitAccessoryHtml,
  accessoryRecommendations,
  expandPortraitSnippets,
  findAccessory,
  resizePortraitAccessoryHtml,
  wrapPortraitSnippets,
} from "./journal-accessories.mjs";

export {
  MEDIA_LAYOUTS,
  POLISH_TABS,
  buildPolishSections,
  defaultPolishTab,
  normalizePolishContext,
} from "./unified-polish.mjs";
export {
  SAKURA_DOCUMENT_SCHEMA,
  SAKURA_DOCUMENT_VERSION,
  createSakuraDocument,
  hydrateSakuraDocumentMedia,
  inspectSakuraDocument,
  isEditorCompatibleSakuraDocument,
  migrateSakuraDocument,
  validateSakuraDocument,
} from "./sakura-document.mjs";

const SLASH_HTML = Object.freeze({
  callout:
    '<blockquote data-component-role="callout">' +
    "<p>Write a callout…</p></blockquote>",
  quoteCard:
    '<blockquote data-component-role="quote-card">' +
    "<p>Write a memorable quote…</p></blockquote>",
  columns:
    '<table class="journal-simple-table" data-simple-table="true">' +
    "<tbody><tr><td><p>Left column</p></td>" +
    "<td><p>Right column</p></td></tr></tbody></table>",
  table:
    '<table class="journal-simple-table" data-simple-table="true">' +
    "<tbody><tr><td><p>Cell 1</p></td><td><p>Cell 2</p></td></tr>" +
    "<tr><td><p>Cell 3</p></td><td><p>Cell 4</p></td></tr>" +
    "</tbody></table>",
});

const WRITING_SLASH_COMMANDS = Object.freeze([
  {
    id: "paragraph",
    group: "Text",
    label: "Text",
    hint: "Plain paragraph",
    keywords: ["paragraph", "body", "p"],
    kind: "block",
    block: "paragraph",
  },
  {
    id: "heading-2",
    group: "Text",
    label: "Heading",
    hint: "Section heading",
    keywords: ["h2", "title", "heading"],
    kind: "block",
    block: "heading2",
  },
  {
    id: "heading-3",
    group: "Text",
    label: "Subheading",
    hint: "Smaller heading",
    keywords: ["h3", "subheading", "heading"],
    kind: "block",
    block: "heading3",
  },
  {
    id: "quote",
    group: "Text",
    label: "Quote",
    hint: "Block quote",
    keywords: ["blockquote", "citation"],
    kind: "block",
    block: "quote",
  },
  {
    id: "bullet-list",
    group: "Lists",
    label: "Bullet list",
    hint: "Simple list",
    keywords: ["ul", "list", "bullet"],
    kind: "block",
    block: "bulletList",
  },
  {
    id: "ordered-list",
    group: "Lists",
    label: "Numbered list",
    hint: "Ordered steps",
    keywords: ["ol", "list", "number"],
    kind: "block",
    block: "orderedList",
  },
  {
    id: "code-block",
    group: "Text",
    label: "Code block",
    hint: "Monospaced lines",
    keywords: ["code", "pre", "snippet"],
    kind: "block",
    block: "codeBlock",
  },
  {
    id: "divider",
    group: "Blocks",
    label: "Divider",
    hint: "Horizontal rule",
    keywords: ["hr", "line", "separator"],
    kind: "divider",
  },
  {
    id: "callout",
    group: "HTML",
    label: "Callout",
    hint: "Soft highlighted note",
    keywords: ["html", "tip", "note", "callout"],
    kind: "html",
    html: SLASH_HTML.callout,
  },
  {
    id: "quote-card",
    group: "HTML",
    label: "Quote card",
    hint: "Editorial quotation",
    keywords: ["html", "quote", "card"],
    kind: "html",
    html: SLASH_HTML.quoteCard,
  },
  {
    id: "columns",
    group: "HTML",
    label: "Two columns",
    hint: "Side-by-side comparison",
    keywords: ["html", "columns", "compare"],
    kind: "html",
    html: SLASH_HTML.columns,
  },
  {
    id: "table",
    group: "HTML",
    label: "Table",
    hint: "Editable two-column table",
    keywords: ["html", "table", "grid"],
    kind: "html",
    html: SLASH_HTML.table,
  },
  ...COMMON_SYMBOLS.map((symbol) => ({
    id: `symbol-${symbol.id}`,
    group: "Symbols",
    label: symbol.label,
    hint: symbol.value || `${symbol.open}${symbol.close}`,
    keywords: ["symbol", symbol.group, symbol.label],
    kind: "symbol",
    value: symbol.value || "",
    open: symbol.open || "",
    close: symbol.close || "",
  })),
]);

function editorFindBlocks(editor) {
  const blocks = [];
  editor.state.doc.descendants((node, position) => {
    if (!node.isTextblock) return;
    let text = "";
    const positions = [];
    node.descendants((child, childPosition) => {
      if (!child.isText) return;
      const absolute = position + 1 + childPosition;
      text += child.text;
      for (let index = 0; index < child.text.length; index += 1) {
        positions.push(absolute + index);
      }
    });
    if (text) blocks.push({ text, positions });
  });
  return blocks;
}

const ALLOWED_TAGS = new Set([
  "A",
  "BLOCKQUOTE",
  "BR",
  "CODE",
  "DIV",
  "EM",
  "FIGURE",
  "H1",
  "H2",
  "H3",
  "H4",
  "H5",
  "H6",
  "HR",
  "IMG",
  "LI",
  "OL",
  "P",
  "PRE",
  "S",
  "SPAN",
  "STRONG",
  "TABLE",
  "TBODY",
  "TD",
  "TH",
  "THEAD",
  "TIME",
  "TR",
  "UL",
  "VIDEO",
]);

const ALLOWED_ATTRIBUTES = {
  A: new Set(["href", "title", "target", "rel"]),
  DIV: new Set([
    "class",
    "role",
    "tabindex",
    "aria-label",
    "data-canvas-block",
    "data-attachment-id",
    "data-media-role",
    "data-title",
    "data-duration-ms",
    "data-html-snippet",
    "data-snippet-id",
    "data-snippet-css-marker",
    "data-snippet-html",
    "data-journal-accessory",
    "data-accessory-variant",
    "data-accessory-size",
    "data-accessory-align",
  ]),
  FIGURE: new Set([
    "class",
    "data-media-gallery",
    "data-media-layout",
    "data-media-items",
    "data-media-count",
  ]),
  IMG: new Set(["src", "alt", "title", "data-attachment-id"]),
  SPAN: new Set([
    "class",
    "aria-hidden",
    "role",
    "tabindex",
    "aria-label",
    "data-journal-accessory",
    "data-accessory-variant",
    "data-accessory-size",
    "data-accessory-align",
    "data-inline-snippet",
    "data-snippet-id",
    "data-snippet-html",
  ]),
  TABLE: new Set(["class", "data-simple-table"]),
  TIME: new Set(["datetime"]),
  VIDEO: new Set([
    "src",
    "poster",
    "controls",
    "playsinline",
    "preload",
    "data-attachment-id",
    "data-caption",
  ]),
};

const SNIPPET_TAGS = new Set([
  "A",
  "B",
  "BLOCKQUOTE",
  "BR",
  "CIRCLE",
  "CODE",
  "DETAILS",
  "DIV",
  "EM",
  "FIGCAPTION",
  "FIGURE",
  "FOOTER",
  "H1",
  "H2",
  "H3",
  "H4",
  "HR",
  "HEADER",
  "I",
  "IMG",
  "LI",
  "NAV",
  "OL",
  "P",
  "PATH",
  "PRE",
  "S",
  "SECTION",
  "SMALL",
  "SPAN",
  "STRONG",
  "SUMMARY",
  "TIME",
  "SVG",
  "TABLE",
  "TBODY",
  "TD",
  "TH",
  "THEAD",
  "TR",
  "U",
  "UL",
]);

const SNIPPET_REMOVED_TAGS = new Set([
  "FORM",
  "IFRAME",
  "OBJECT",
  "SCRIPT",
  "STYLE",
]);

const SNIPPET_ATTRIBUTES = {
  A: new Set(["href", "title", "target", "rel"]),
  CIRCLE: new Set(["cx", "cy", "r", "fill", "opacity", "stroke"]),
  DETAILS: new Set(["open"]),
  DIV: new Set([
    "class",
    "id",
    "role",
    "aria-hidden",
    "data-journal-accessory",
    "data-accessory-variant",
    "data-accessory-size",
    "data-accessory-align",
    "data-inline-snippet",
    "data-snippet-id",
    "data-snippet-html",
  ]),
  FIGURE: new Set(["class", "id", "aria-hidden"]),
  FOOTER: new Set(["class", "id", "aria-hidden"]),
  H1: new Set(["class", "id"]),
  H2: new Set(["class", "id"]),
  H3: new Set(["class", "id"]),
  H4: new Set(["class", "id"]),
  HR: new Set(["class", "id", "aria-hidden"]),
  HEADER: new Set(["class", "id", "aria-hidden"]),
  IMG: new Set([
    "src",
    "alt",
    "title",
    "data-attachment-id",
  ]),
  LI: new Set(["class", "id", "value"]),
  NAV: new Set(["class", "id", "aria-label"]),
  OL: new Set(["class", "id", "start", "type"]),
  P: new Set(["class", "id"]),
  PATH: new Set([
    "d",
    "fill",
    "opacity",
    "stroke",
    "stroke-dasharray",
    "stroke-width",
    "stroke-linecap",
    "stroke-linejoin",
  ]),
  PRE: new Set(["class", "id"]),
  SECTION: new Set(["class", "id", "aria-hidden"]),
  SMALL: new Set(["class", "id"]),
  SPAN: new Set([
    "class",
    "id",
    "role",
    "aria-hidden",
    "aria-label",
    "data-journal-accessory",
    "data-accessory-variant",
    "data-accessory-size",
    "data-accessory-align",
    "data-inline-snippet",
    "data-snippet-id",
    "data-snippet-html",
  ]),
  SUMMARY: new Set(["class", "id"]),
  SVG: new Set([
    "class",
    "id",
    "style",
    "aria-hidden",
    "viewBox",
    "preserveAspectRatio",
    "width",
    "height",
  ]),
  TABLE: new Set(["class", "id"]),
  TD: new Set(["class", "colspan", "rowspan"]),
  TH: new Set(["class", "colspan", "rowspan"]),
  TIME: new Set(["class", "id", "datetime"]),
  TR: new Set(["class"]),
  UL: new Set(["class", "id"]),
};

const PAGE_TEMPLATE_DATA_ATTRIBUTES = new Set([
  "data-attachment-id",
  "data-daily-leaf-block",
  "data-editor-only",
  "data-editor-placeholder",
  "data-fusion-block",
  "data-fusion-v2-block",
  "data-fusion-v2-page",
  "data-fused-block",
  "data-fused-dropcap",
  "data-fused-inline-style",
  "data-fused-page",
  "data-fused-preset",
  "data-fused-role",
  "data-layout",
  "data-littleh-accent",
  "data-littleh-layout",
  "data-littleh-theme",
  "data-media-item",
  "data-media-preset",
  "data-moto-block",
  "data-coffee-block",
  "data-simple-table",
  "data-speech",
  "data-theme",
  "data-timeline-item",
  "data-roadbook-block",
  "data-sakura-daybook-block",
  "data-sakura-daybook-root",
  "data-accessory-align",
  "data-inline-snippet",
  "data-snippet-id",
  "data-snippet-html",
  "data-polish",
  "data-polish-id",
  "data-block-id",
]);

function isPageTemplateDataAttribute(name) {
  return PAGE_TEMPLATE_DATA_ATTRIBUTES.has(String(name || "").toLowerCase());
}

const MEDIA_ROLES = new Set(["audio", "music", "voice", "file", "video"]);
const GALLERY_LAYOUTS = new Set([
  "single",
  "carousel",
  "grid",
  "duo",
  "filmstrip",
  "polaroid",
]);
const BLOCK_ID_TAGS = new Set([
  "BLOCKQUOTE",
  "FIGURE",
  "H1",
  "H2",
  "H3",
  "HR",
  "IMG",
  "OL",
  "P",
  "PRE",
  "TABLE",
  "UL",
  "VIDEO",
]);
const VOID_TAGS = new Set([
  "BR",
  "HR",
  "IMG",
  "INPUT",
  "META",
  "SOURCE",
]);
const POLISH_PROPERTIES = new Set([
  "background",
  "background-color",
  "border",
  "border-bottom",
  "border-color",
  "border-left",
  "border-radius",
  "border-right",
  "border-style",
  "border-top",
  "border-width",
  "box-shadow",
  "color",
  "font-family",
  "font-size",
  "font-style",
  "font-weight",
  "height",
  "letter-spacing",
  "line-height",
  "margin",
  "margin-bottom",
  "margin-left",
  "margin-right",
  "margin-top",
  "max-height",
  "max-width",
  "min-height",
  "min-width",
  "object-fit",
  "object-position",
  "opacity",
  "padding",
  "padding-bottom",
  "padding-left",
  "padding-right",
  "padding-top",
  "text-align",
  "text-decoration",
  "text-shadow",
  "text-transform",
  "transform",
  "width",
  "word-spacing",
  "float",
  "flex-wrap",
]);

const SNIPPET_STYLE_PROPERTIES = new Set([
  ...POLISH_PROPERTIES,
  "align-items",
  "align-self",
  "aspect-ratio",
  "background-clip",
  "background-image",
  "background-position",
  "background-repeat",
  "background-size",
  "border-collapse",
  "border-spacing",
  "bottom",
  "box-sizing",
  "clear",
  "column-count",
  "column-gap",
  "cursor",
  "display",
  "filter",
  "flex",
  "flex-basis",
  "flex-direction",
  "flex-flow",
  "flex-grow",
  "flex-shrink",
  "flex-wrap",
  "float",
  "gap",
  "grid-column",
  "grid-row",
  "grid-template-columns",
  "grid-template-rows",
  "inset",
  "justify-content",
  "justify-items",
  "justify-self",
  "left",
  "list-style",
  "list-style-position",
  "list-style-type",
  "order",
  "outline",
  "outline-offset",
  "overflow",
  "overflow-wrap",
  "overflow-x",
  "overflow-y",
  "position",
  "place-items",
  "right",
  "text-indent",
  "text-overflow",
  "top",
  "transform-origin",
  "vertical-align",
  "white-space",
  "word-break",
  "z-index",
]);

export function validatePolishCss(css) {
  const source = String(css || "").trim();
  if (!source) return { ok: true, value: "", error: "" };
  if (/[{}@]/.test(source)) {
    return {
      ok: false,
      value: "",
      error: "Use CSS declarations only, without selectors or @ rules.",
    };
  }
  if (/(?:url|expression)\s*\(|behavior\s*:|\!important/i.test(source)) {
    return {
      ok: false,
      value: "",
      error: "External URLs and !important are not available in Polish.",
    };
  }
  const declarations = [];
  for (const part of source.split(";")) {
    const declaration = part.trim();
    if (!declaration) continue;
    const separator = declaration.indexOf(":");
    if (separator <= 0) {
      return {
        ok: false,
        value: "",
        error: "Each line must use property: value.",
      };
    }
    const property = declaration.slice(0, separator).trim().toLowerCase();
    const value = declaration.slice(separator + 1).trim();
    if (!POLISH_PROPERTIES.has(property)) {
      return {
        ok: false,
        value: "",
        error: `${property} is not available in Polish.`,
      };
    }
    if (!value) {
      return {
        ok: false,
        value: "",
        error: `${property} needs a value.`,
      };
    }
    declarations.push(`${property}: ${value}`);
  }
  return {
    ok: true,
    value: declarations.join("; "),
    error: "",
  };
}

function validateSnippetCss(css) {
  const source = String(css || "").trim();
  if (!source) return { ok: true, value: "" };
  if (/(?:url|expression)\s*\(|behavior\s*:|\!important/i.test(source)) {
    return { ok: false, value: "" };
  }
  const declarations = [];
  for (const part of source.split(";")) {
    const declaration = part.trim();
    if (!declaration) continue;
    const separator = declaration.indexOf(":");
    if (separator <= 0) return { ok: false, value: "" };
    const property = declaration.slice(0, separator).trim().toLowerCase();
    const value = declaration.slice(separator + 1).trim();
    if (
      !SNIPPET_STYLE_PROPERTIES.has(property) ||
      !value ||
      (property === "position" && /^(?:fixed|sticky)\b/i.test(value))
    ) {
      return { ok: false, value: "" };
    }
    declarations.push(`${property}: ${value}`);
  }
  return {
    ok: true,
    value: declarations.join("; "),
  };
}

function safeSnippetUrl(
  value,
  allowFile = false,
  allowNavigation = false,
  allowInsecureHttp = true,
) {
  const source = String(value || "").trim();
  if (!source) return "";
  if (/[\u0000-\u001f\u007f]/.test(source)) return "";
  if (
    /^https:\/\//i.test(source) ||
    (allowInsecureHttp && /^http:\/\//i.test(source))
  ) {
    try {
      const parsed = new URL(source);
      if (!parsed.hostname || parsed.username || parsed.password) return "";
      return source;
    } catch (error) {
      return "";
    }
  }
  if (allowFile && /^file:\/\/\/[^\s]+$/i.test(source)) return source;
  if (
    allowNavigation &&
    /^(?:mailto:[^\s]+|#[A-Za-z0-9_.:%-]*|xiaoying:\/\/journal\/[A-Za-z0-9._:%-]+)$/i
      .test(source)
  ) {
    return source;
  }
  return "";
}

export function sanitizeContentUrl(
  value,
  {
    allowFile = false,
    allowFragment = false,
    allowJournal = false,
    allowInsecureHttp = true,
    allowImageData = false,
  } = {},
) {
  const source = String(value || "").trim();
  if (!source) return "";
  if (/[\u0000-\u001f\u007f]/.test(source)) return "";
  if (
    allowImageData &&
    source.length <= 70_000 &&
    /^data:image\/(?:jpeg|png|webp);base64,[A-Za-z0-9+/]+={0,2}$/i
      .test(source)
  ) {
    return source;
  }
  if (
    /^https:\/\//i.test(source) ||
    (allowInsecureHttp && /^http:\/\//i.test(source))
  ) {
    try {
      const parsed = new URL(source);
      if (!parsed.hostname || parsed.username || parsed.password) return "";
      return source;
    } catch (error) {
      return "";
    }
  }
  if (allowFile && /^file:\/\/\/[^\s]+$/i.test(source)) return source;
  if (allowFragment && /^#[A-Za-z0-9_.:%-]*$/.test(source)) return source;
  if (
    allowJournal &&
    /^xiaoying:\/\/journal\/[A-Za-z0-9._:%-]+$/i.test(source)
  ) {
    return source;
  }
  return "";
}

export function sanitizeSnippetInnerHtml(html) {
  const source = String(html || "");
  const pageTemplate = /class="[^"]*\bxy-littleh-page\b/i.test(source);
  const portraitAccessory =
    /\bdata-journal-accessory="portrait"/i.test(source);
  const keepAccessoryClass = (name) =>
    portraitAccessory &&
    (name === "journal-app-accessory" || name === "xy-app-accessory");
  if (typeof DOMParser === "undefined") {
    let fallback = source
      .replace(
        /<(script|style|iframe|object|form)\b[\s\S]*?<\/\1\s*>/gi,
        "",
      )
      .replace(/\s+on[a-z0-9_-]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)/gi, "")
      .replace(
        /\sstyle="([^"]*)"/gi,
        (_match, value) => {
          const checked = validateSnippetCss(value);
          return checked.ok && checked.value
            ? ` style="${checked.value}"`
            : "";
        },
      )
      .replace(
        /\sclass="([^"]*)"/gi,
        (_match, value) => {
          const classes = String(value)
            .split(/\s+/)
            .filter((name) =>
              pageTemplate
                ? /^[A-Za-z][A-Za-z0-9_-]*$/.test(name)
                : (
                  /^sp-[A-Za-z0-9_-]+$/.test(name) ||
                  keepAccessoryClass(name)
                ),
            );
          return classes.length
            ? ` class="${classes.join(" ")}"`
            : "";
        },
      )
      .replace(
        /\s(href|src)="\s*javascript:[^"]*"/gi,
        "",
      );
    return fallback;
  }
  const document = new DOMParser().parseFromString(
    source,
    "text/html",
  );
  const walker = document.createTreeWalker(document.body);
  const nodes = [];
  while (walker.nextNode()) nodes.push(walker.currentNode);
  nodes.reverse().forEach((node) => {
    if (node.nodeType !== globalThis.Node.ELEMENT_NODE) return;
    const tag = node.tagName.toUpperCase();
    if (SNIPPET_REMOVED_TAGS.has(tag)) {
      node.remove();
      return;
    }
    if (!SNIPPET_TAGS.has(tag)) {
      node.replaceWith(...node.childNodes);
      return;
    }
    const allowed = SNIPPET_ATTRIBUTES[tag] || new Set();
    [...node.attributes].forEach((attribute) => {
      const name = attribute.name;
      const lower = name.toLowerCase();
      if (lower.startsWith("on") || lower === "class") return;
      if (lower === "style") return;
      if (lower === "data-attachment-id" && tag === "IMG") return;
      if (lower === "data-component-role") return;
      if (
        pageTemplate &&
        (
          lower === "id" ||
          isPageTemplateDataAttribute(lower)
        )
      ) return;
      if (!allowed.has(name) && !allowed.has(lower)) {
        node.removeAttribute(name);
      }
    });
    if (node.hasAttribute("class")) {
      const classes = node
        .getAttribute("class")
        .split(/\s+/)
        .filter((name) =>
          pageTemplate
            ? /^[A-Za-z][A-Za-z0-9_-]*$/.test(name)
            : (
              /^sp-[A-Za-z0-9_-]+$/.test(name) ||
              keepAccessoryClass(name)
            ),
        );
      if (classes.length) node.setAttribute("class", classes.join(" "));
      else node.removeAttribute("class");
    }
    if (node.hasAttribute("style")) {
      const checked = validateSnippetCss(node.getAttribute("style"));
      if (checked.ok && checked.value) {
        node.setAttribute("style", checked.value);
      } else {
        node.removeAttribute("style");
      }
    }
    if (
      pageTemplate &&
      tag === "SVG" &&
      node.getAttribute("preserveAspectRatio") !== "none"
    ) {
      const viewBox = String(node.getAttribute("viewBox") || "")
        .match(/-?\d+(?:\.\d+)?/g)
        ?.map(Number);
      const width = viewBox?.[2];
      const height = viewBox?.[3];
      const style = node.getAttribute("style") || "";
      if (
        Number.isFinite(width) &&
        Number.isFinite(height) &&
        width > 0 &&
        height > 0
      ) {
        if (
          !node.hasAttribute("width") &&
          !/(?:^|;)\s*width\s*:/i.test(style)
        ) {
          node.setAttribute("width", String(width));
        }
        if (
          !node.hasAttribute("height") &&
          !/(?:^|;)\s*height\s*:/i.test(style)
        ) {
          node.setAttribute("height", String(height));
        }
      }
    }
    if (tag === "A") {
      const href = safeSnippetUrl(
        node.getAttribute("href"),
        false,
        true,
      );
      if (href) node.setAttribute("href", href);
      else node.removeAttribute("href");
      node.setAttribute("target", "_blank");
      node.setAttribute("rel", "noopener");
    }
    if (tag === "IMG") {
      const source = safeSnippetUrl(
        node.getAttribute("src"),
        true,
        false,
        false,
      );
      if (source) node.setAttribute("src", source);
      else node.removeAttribute("src");
    }
    if (tag === "SVG") {
      for (const attribute of node.attributes) {
        if (/url\s*\(/i.test(attribute.value)) {
          node.removeAttribute(attribute.name);
        }
      }
    }
  });
  return document.body.innerHTML;
}

export function applyMarkdownEdit(value, start, end, action) {
  const source = String(value || "");
  const from = Math.max(0, Math.min(Number(start) || 0, source.length));
  const to = Math.max(from, Math.min(Number(end) || from, source.length));
  const selected = source.slice(from, to);
  const lineActions = {
    h1: "# ",
    h2: "## ",
    h3: "### ",
    quote: "> ",
    "bullet-list": "- ",
    "ordered-list": "1. ",
    task: "- [ ] ",
  };
  const wrapActions = {
    bold: ["**", "**"],
    italic: ["*", "*"],
    strike: ["~~", "~~"],
    code: ["`", "`"],
  };

  if (lineActions[action]) {
    const prefix = lineActions[action];
    const lineStart = source.lastIndexOf("\n", Math.max(0, from - 1)) + 1;
    const nextBreak = source.indexOf("\n", to);
    const lineEnd = nextBreak < 0 ? source.length : nextBreak;
    const block = source.slice(lineStart, lineEnd);
    const replacement = block
      .split("\n")
      .map((line) => `${prefix}${line}`)
      .join("\n");
    return {
      value:
        source.slice(0, lineStart) + replacement + source.slice(lineEnd),
      selectionStart: lineStart + prefix.length,
      selectionEnd: lineStart + replacement.length,
    };
  }

  if (wrapActions[action]) {
    const [opening, closing] = wrapActions[action];
    const body = selected || "text";
    const replacement = `${opening}${body}${closing}`;
    return {
      value: source.slice(0, from) + replacement + source.slice(to),
      selectionStart: from + opening.length,
      selectionEnd: from + opening.length + body.length,
    };
  }

  if (action === "link") {
    const label = selected || "link";
    const url = "https://";
    const replacement = `[${label}](${url})`;
    const selectionStart = from + label.length + 3;
    return {
      value: source.slice(0, from) + replacement + source.slice(to),
      selectionStart,
      selectionEnd: selectionStart + url.length,
    };
  }

  if (action === "image") {
    const label = selected || "image";
    const url = "https://";
    const replacement = `![${label}](${url})`;
    const selectionStart = from + label.length + 4;
    return {
      value: source.slice(0, from) + replacement + source.slice(to),
      selectionStart,
      selectionEnd: selectionStart + url.length,
    };
  }

  if (action === "code-block") {
    const body = selected || "code";
    const replacement = `\`\`\`\n${body}\n\`\`\``;
    return {
      value: source.slice(0, from) + replacement + source.slice(to),
      selectionStart: from + 4,
      selectionEnd: from + 4 + body.length,
    };
  }

  if (action === "table") {
    const replacement =
      "| Column 1 | Column 2 |\n" +
      "| --- | --- |\n" +
      "| Text | Text |";
    const needsLeadingBreak = source.slice(0, from).trimEnd() ? "\n\n" : "";
    const needsTrailingBreak = source.slice(to).trimStart() ? "\n\n" : "";
    const cursor = from + needsLeadingBreak.length + replacement.length;
    return {
      value:
        source.slice(0, from) +
        needsLeadingBreak +
        replacement +
        needsTrailingBreak +
        source.slice(to),
      selectionStart: cursor,
      selectionEnd: cursor,
    };
  }

  if (action === "divider") {
    const needsLeadingBreak = source.slice(0, from).trimEnd() ? "\n\n" : "";
    const replacement = `${needsLeadingBreak}---\n\n`;
    const cursor = from + replacement.length;
    return {
      value: source.slice(0, from) + replacement + source.slice(to),
      selectionStart: cursor,
      selectionEnd: cursor,
    };
  }

  return {
    value: source,
    selectionStart: from,
    selectionEnd: to,
  };
}

const THEME_STYLE_PROPERTIES = new Set([
  "aspect-ratio",
  "align-items",
  "background",
  "background-color",
  "background-image",
  "background-position",
  "background-repeat",
  "background-size",
  "border",
  "border-bottom",
  "border-collapse",
  "border-color",
  "border-left",
  "border-radius",
  "border-right",
  "border-style",
  "border-top",
  "border-width",
  "bottom",
  "box-shadow",
  "box-sizing",
  "clear",
  "color",
  "column-count",
  "column-gap",
  "column-rule",
  "columns",
  "content",
  "display",
  "filter",
  "float",
  "flex-wrap",
  "font-family",
  "font-size",
  "font-style",
  "font-variant",
  "font-weight",
  "gap",
  "grid-template-columns",
  "grid-column",
  "grid-row",
  "height",
  "inset",
  "justify-content",
  "left",
  "letter-spacing",
  "line-height",
  "list-style",
  "list-style-position",
  "list-style-type",
  "margin",
  "max-height",
  "max-width",
  "min-height",
  "min-width",
  "object-fit",
  "object-position",
  "opacity",
  "outline",
  "outline-offset",
  "overflow",
  "overflow-wrap",
  "padding",
  "place-items",
  "position",
  "right",
  "row-gap",
  "text-align",
  "text-decoration",
  "text-decoration-color",
  "text-indent",
  "text-shadow",
  "text-transform",
  "top",
  "transform",
  "transform-origin",
  "vertical-align",
  "white-space",
  "width",
  "word-break",
  "word-spacing",
  "z-index",
  "margin-bottom",
  "margin-left",
  "margin-right",
  "margin-top",
  "padding-bottom",
  "padding-left",
  "padding-right",
  "padding-top",
]);

function normalizeThemeId(value) {
  return String(value || "")
    .replace(/[^A-Za-z0-9_-]/g, "")
    .slice(0, 96);
}

function readCssBlock(source, start) {
  let depth = 1;
  for (let index = start; index < source.length; index += 1) {
    if (source[index] === "{") depth += 1;
    if (source[index] === "}") depth -= 1;
    if (depth === 0) {
      return {
        body: source.slice(start, index),
        end: index + 1,
      };
    }
  }
  return null;
}

const PAGE_TEMPLATE_CSS_ROOTS = [
  ".journal-document[data-theme] .xy-littleh-page",
  ".journal-document .xy-littleh-page",
  ".xy-littleh-page",
  ".xy-fused-page",
  ".xy-sakura-fusion-v2",
  ".xy-sakura-daybook",
  ".sakura-daybook",
  ".app-page",
  ".app-daily-leaf",
  ".app-roadbook",
  ".app-moto-tour",
  ".app-coffee-notes",
];

function validatePageTemplateCssRules(source, options = {}) {
  const scopedV2 = options.scopedV2 === true;
  let index = 0;
  while (index < source.length) {
    while (index < source.length && /\s/.test(source[index])) index += 1;
    if (index >= source.length) return true;
    const brace = source.indexOf("{", index);
    if (brace < 0) return false;
    const prelude = source.slice(index, brace).trim();
    const block = readCssBlock(source, brace + 1);
    if (!prelude || !block) return false;
    if (prelude.startsWith("@")) {
      if (/^@scope\s*\(\s*\.xy-sakura-fusion-v2\s*\)$/i.test(prelude)) {
        if (!validatePageTemplateCssRules(block.body, { scopedV2: true })) {
          return false;
        }
      } else if (/^@media\b/i.test(prelude)) {
        if (!validatePageTemplateCssRules(block.body, options)) return false;
      } else return false;
    } else {
      const selectors = prelude.split(",").map((item) => item.trim());
      const valid = scopedV2
        ? selectors.every(Boolean)
        : selectors.every(
          (selector) =>
            selector &&
            PAGE_TEMPLATE_CSS_ROOTS.some((root) =>
              selector.startsWith(root)
            ),
        );
      if (!valid) {
        return false;
      }
    }
    index = block.end;
  }
  return true;
}

function validatePageTemplateCss(css) {
  const source = String(css || "")
    .replace(/\/\*[\s\S]*?\*\//g, "")
    .trim();
  if (!source) return { ok: true, css: "", error: "" };
  if (
    /@import|@font-face|@namespace|(?:url|expression)\s*\(|javascript\s*:|\bbehavior\s*:/i.test(
      source,
    )
  ) {
    return {
      ok: false,
      css: "",
      error: "External or executable CSS is not available.",
    };
  }
  if (
    !PAGE_TEMPLATE_CSS_ROOTS.some((root) => source.includes(root)) ||
    !validatePageTemplateCssRules(source)
  ) {
    return {
      ok: false,
      css: "",
      error: "Full-page CSS must stay scoped to the Little H page.",
    };
  }
  return { ok: true, css: source, error: "" };
}

function themeDeclarations(value) {
  const declarations = [];
  for (const part of String(value || "").split(";")) {
    const declaration = part.trim();
    if (!declaration) continue;
    const separator = declaration.indexOf(":");
    if (separator <= 0) {
      return { ok: false, css: "", error: "Each style must use property: value." };
    }
    const property = declaration.slice(0, separator).trim().toLowerCase();
    const propertyValue = declaration.slice(separator + 1).trim();
    if (!/^--[a-z0-9-]+$/.test(property) && !THEME_STYLE_PROPERTIES.has(property)) {
      return {
        ok: false,
        css: "",
        error: `${property} is not available in a post stylesheet.`,
      };
    }
    if (
      !propertyValue ||
      /(?:url|expression)\s*\(|javascript\s*:|\bbehavior\s*:/i.test(
        propertyValue,
      )
    ) {
      return {
        ok: false,
        css: "",
        error: `${property} contains an unsupported value.`,
      };
    }
    if (
      property === "position" &&
      !/^(?:static|relative|absolute)$/i.test(propertyValue)
    ) {
      return {
        ok: false,
        css: "",
        error: "Post stylesheets only allow static, relative or absolute positioning.",
      };
    }
    declarations.push(`${property}: ${propertyValue}`);
  }
  return {
    ok: true,
    css: declarations.join("; "),
    error: "",
  };
}

export function scopeJournalThemeCss(css, themeId) {
  const id = normalizeThemeId(themeId);
  if (!id) {
    return { ok: false, css: "", error: "Choose a custom theme id first." };
  }
  const source = String(css || "")
    .replace(/\/\*[\s\S]*?\*\//g, "")
    .trim();
  if (!source) return { ok: true, css: "", error: "" };
  if (/@import|@font-face|@namespace/i.test(source)) {
    return {
      ok: false,
      css: "",
      error: "Imports and external font rules are not available.",
    };
  }
  const root = `.journal-document[data-theme="${id}"]`;
  const selectorAllowed =
    /^(?:a|blockquote|code|em|figcaption|figure|h1|h2|h3|h4|h5|h6|hr|img|li|ol|p|pre|s|span|strong|table|tbody|td|th|thead|tr|ul|section|video|\*|\.journal-|\.sp-)/i;
  const rulePattern = /([^{}]+)\{([^{}]*)\}/g;
  const rules = [];
  const covered = [];
  let match;
  while ((match = rulePattern.exec(source))) {
    covered.push(match[0]);
    const scopedSelectors = [];
    for (const rawSelector of match[1].split(",")) {
      const selector = rawSelector.trim();
      if (!selector || selector.includes("&") || /^(?:html|body)\b/i.test(selector)) {
        return {
          ok: false,
          css: "",
          error: `${selector || "The selector"} cannot be used in a post stylesheet.`,
        };
      }
      if (selector.startsWith(root)) {
        scopedSelectors.push(selector);
      } else if (selector.startsWith(".journal-document")) {
        scopedSelectors.push(root + selector.slice(".journal-document".length));
      } else if (selector.startsWith(":root")) {
        scopedSelectors.push(root + selector.slice(":root".length));
      } else if (selectorAllowed.test(selector)) {
        scopedSelectors.push(`${root} ${selector}`);
      } else {
        return {
          ok: false,
          css: "",
          error: `${selector} is outside the post content.`,
        };
      }
    }
    const declarations = themeDeclarations(match[2]);
    if (!declarations.ok) return declarations;
    rules.push(`${scopedSelectors.join(", ")} { ${declarations.css} }`);
  }
  if (!rules.length) {
    return { ok: false, css: "", error: "No CSS rules were found." };
  }
  const remainder = covered
    .reduce((value, rule) => value.replace(rule, ""), source)
    .replace(/\s+/g, "");
  if (remainder) {
    return {
      ok: false,
      css: "",
      error: "Use plain CSS rules without unsupported at-rules.",
    };
  }
  return { ok: true, css: rules.join("\n"), error: "" };
}

export function buildJournalThemeStyleBlock(
  themeId,
  css,
  pageScoped = false,
) {
  const id = normalizeThemeId(themeId);
  const source = String(css || "").trim();
  if (!id || !source) return "";
  return [
    `<style data-journal-theme-css data-theme-id="${id}"` +
      `${pageScoped ? ' data-journal-theme-scoped="true"' : ""}>`,
    source,
    "</style>",
  ].join("\n");
}

export function parseJournalThemeStyleBlock(html) {
  const match = String(html || "").match(
    /<style\s+data-journal-theme-css[^>]*data-theme-id="([A-Za-z0-9_-]+)"([^>]*)>([\s\S]*?)<\/style>/i,
  );
  if (!match) {
    return {
      ok: true,
      themeId: "",
      css: "",
      scopedCss: "",
      scoped: false,
      error: "",
    };
  }
  const themeId = normalizeThemeId(match[1]);
  const css = match[3].trim();
  const pageScoped = /\bdata-journal-theme-scoped="true"/i.test(match[2]);
  if (pageScoped) {
    const checked = validatePageTemplateCss(css);
    if (!checked.ok) {
      return {
        ok: false,
        themeId,
        css,
        scopedCss: "",
        scoped: true,
        error: checked.error,
      };
    }
    return {
      ok: true,
      themeId,
      css,
      scopedCss: css,
      scoped: true,
      error: "",
    };
  }
  const scoped = scopeJournalThemeCss(css, themeId);
  if (!scoped.ok) {
    return {
      ok: false,
      themeId,
      css,
      scopedCss: "",
      scoped: false,
      error: scoped.error,
    };
  }
  return {
    ok: true,
    themeId,
    css,
    scopedCss: scoped.css,
    scoped: false,
    error: "",
  };
}

export function polishStyleAttributes(kind, css) {
  const checked = validatePolishCss(css);
  if (!checked.ok || !checked.value) return {};
  return {
    style: checked.value,
    "data-polish": kind,
  };
}

function normalizePolishId(value) {
  return String(value || "")
    .replace(/[^A-Za-z0-9_-]/g, "")
    .slice(0, 80);
}

export function createPolishId() {
  const bytes = new Uint8Array(8);
  if (globalThis.crypto?.getRandomValues) {
    globalThis.crypto.getRandomValues(bytes);
  } else {
    for (let index = 0; index < bytes.length; index += 1) {
      bytes[index] = Math.floor(Math.random() * 256);
    }
  }
  return `xy-${[...bytes]
    .map((value) => value.toString(16).padStart(2, "0"))
    .join("")}`;
}

export function createBlockId() {
  return createPolishId().replace(/^xy-/, "blk-");
}

function normalizeBlockId(value) {
  return String(value || "")
    .replace(/[^A-Za-z0-9_-]/g, "")
    .slice(0, 80);
}

function blockIdFromStartTag(attributes) {
  const match = String(attributes || "").match(
    /(?:^|\s)data-block-id\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))/i,
  );
  return normalizeBlockId(match?.[1] || match?.[2] || match?.[3] || "");
}

function withBlockId(attributes, blockId) {
  const source = String(attributes || "");
  const withoutId = source.replace(
    /(?:^|\s)data-block-id\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)/gi,
    "",
  );
  const selfClosing = /\/\s*$/.test(withoutId);
  const body = selfClosing
    ? withoutId.replace(/\/\s*$/, "").trimEnd()
    : withoutId.trimEnd();
  return `${body} data-block-id="${blockId}"${selfClosing ? " /" : ""}`;
}

export function ensureBlockIdsInHtml(
  html,
  nextId = createBlockId,
) {
  const source = String(html || "");
  if (!source) return "";
  const stack = [];
  const seen = new Set();
  return source.replace(
    /<!--[\s\S]*?-->|<(\/?)([A-Za-z][A-Za-z0-9:-]*)([^>]*)>/g,
    (whole, closing, rawTag, attributes) => {
      if (!rawTag) return whole;
      const tag = rawTag.toUpperCase();
      if (closing) {
        const index = stack.lastIndexOf(tag);
        if (index >= 0) stack.splice(index, 1);
        return whole;
      }
      const selfClosing =
        VOID_TAGS.has(tag) || /\/\s*$/.test(String(attributes || ""));
      const isMediaDiv =
        tag === "DIV" &&
        /(?:^|\s)data-media-role\s*=/i.test(String(attributes || ""));
      const isMindMapDiv =
        tag === "DIV" &&
        /(?:^|\s)data-mind-map\s*=\s*(?:"true"|'true'|true)/i.test(
          String(attributes || ""),
        );
      const isTopLevel = stack.length === 0;
      let nextAttributes = attributes;
      if (
        isTopLevel &&
        (BLOCK_ID_TAGS.has(tag) || isMediaDiv || isMindMapDiv)
      ) {
        const existing = blockIdFromStartTag(attributes);
        if (existing && !seen.has(existing)) {
          seen.add(existing);
        } else {
          const generated = normalizeBlockId(nextId()) || createBlockId();
          nextAttributes = withBlockId(attributes, generated);
          seen.add(generated);
        }
      } else if (isTopLevel) {
        const existing = blockIdFromStartTag(attributes);
        if (existing) seen.add(existing);
      }
      if (!selfClosing) stack.push(tag);
      return `<${rawTag}${nextAttributes}>`;
    },
  );
}

export function buildPolishStyleBlock(rules = {}) {
  const entries = Object.entries(rules)
    .map(([id, css]) => {
      const checked = validatePolishCss(css);
      return [
        normalizePolishId(id),
        checked.ok ? checked.value : "",
      ];
    })
    .filter(([id, css]) => id && css)
    .sort(([left], [right]) => left.localeCompare(right));
  if (!entries.length) return "";
  return [
    "<style data-journal-polish>",
    ...entries.map(([id, css]) =>
      `.journal-document [data-polish-id="${id}"] { ${css} }`
    ),
    "</style>",
  ].join("\n");
}

export function parsePolishStyleBlock(html) {
  const source = String(html || "");
  const match = source.match(
    /<style\s+data-journal-polish[^>]*>([\s\S]*?)<\/style>/i,
  );
  if (!match) return { ok: true, rules: {}, error: "" };
  const rules = {};
  const rulePattern =
    /(?:\.journal-document\s+)?\[data-polish-id="([A-Za-z0-9_-]+)"\]\s*\{([^}]*)\}/g;
  let rule;
  while ((rule = rulePattern.exec(match[1]))) {
    const checked = validatePolishCss(rule[2]);
    if (!checked.ok) {
      return { ok: false, rules: {}, error: checked.error };
    }
    rules[rule[1]] = checked.value;
  }
  const remainder = match[1]
    .replace(
      /(?:\.journal-document\s+)?\[data-polish-id="[A-Za-z0-9_-]+"\]\s*\{[^}]*\}/g,
      "",
    )
    .replace(/\s+/g, "")
    .trim();
  if (remainder) {
    return {
      ok: false,
      rules: {},
      error: "Only generated Polish rules are allowed.",
    };
  }
  return { ok: true, rules, error: "" };
}

export function capturePolishTargets(html) {
  if (typeof DOMParser === "undefined") return [];
  const document = new DOMParser().parseFromString(
    String(html || ""),
    "text/html",
  );
  return [...document.querySelectorAll("[data-polish-id]")]
    .map((element, ordinal) => ({
      id: element.getAttribute("data-polish-id"),
      tag: element.tagName.toLowerCase(),
      ordinal,
      attachmentId:
        element.getAttribute("data-attachment-id") || "",
      text: (element.textContent || "").trim().slice(0, 160),
    }))
    .filter((target) => target.id);
}

export function reattachPolishTargets(html, targets, rules) {
  if (typeof DOMParser === "undefined") {
    return { html: String(html || ""), unmatched: targetCount(targets) };
  }
  const document = new DOMParser().parseFromString(
    String(html || ""),
    "text/html",
  );
  const candidates = [...document.body.querySelectorAll("*")];
  const claimed = new Set();
  let unmatched = 0;
  (Array.isArray(targets) ? targets : []).forEach((target) => {
    if (!target?.id || !rules?.[target.id]) return;
    let element = null;
    if (target.attachmentId) {
      element = candidates.find((node) =>
        !claimed.has(node) &&
        node.tagName.toLowerCase() === target.tag &&
        node.getAttribute("data-attachment-id") ===
          target.attachmentId
      );
    }
    if (!element) {
      const sameTag = candidates.filter((node) =>
        !claimed.has(node) &&
        node.tagName.toLowerCase() === target.tag
      );
      element = sameTag.find((node) =>
        (node.textContent || "").trim().includes(target.text)
      ) || sameTag[0] || null;
    }
    if (!element) {
      unmatched += 1;
      return;
    }
    claimed.add(element);
    element.setAttribute("data-polish-id", target.id);
  });
  return { html: document.body.innerHTML, unmatched };
}

function targetCount(targets) {
  return Array.isArray(targets) ? targets.length : 0;
}

export function applyGalleryItemPolishJson(itemsJson, index, css) {
  let items = [];
  try {
    items = JSON.parse(decodeURIComponent(String(itemsJson || "[]")));
  } catch (_error) {
    return { ok: false, items: itemsJson, error: "Gallery data is invalid." };
  }
  if (!Array.isArray(items) || !items[index]) {
    return { ok: false, items: itemsJson, error: "Choose a gallery image." };
  }
  const checked = validatePolishCss(css);
  if (!checked.ok) return { ok: false, items: itemsJson, error: checked.error };
  const next = items.map((item, itemIndex) => {
    if (itemIndex !== index) return item;
    const copy = { ...item };
    if (checked.value) copy.style = checked.value;
    else delete copy.style;
    return copy;
  });
  return {
    ok: true,
    items: encodeURIComponent(JSON.stringify(next)),
    error: "",
  };
}

export function applyGalleryItemPolishIdJson(
  itemsJson,
  index,
  polishId,
) {
  let items = [];
  try {
    items = JSON.parse(decodeURIComponent(String(itemsJson || "[]")));
  } catch (_error) {
    return { ok: false, items: itemsJson, error: "Gallery data is invalid." };
  }
  if (!Array.isArray(items) || !items[index]) {
    return { ok: false, items: itemsJson, error: "Choose a gallery image." };
  }
  const next = items.map((item, itemIndex) => {
    if (itemIndex !== index) return item;
    const copy = { ...item };
    if (polishId) copy.polishId = polishId;
    else {
      delete copy.polishId;
      delete copy.style;
    }
    return copy;
  });
  return {
    ok: true,
    items: encodeURIComponent(JSON.stringify(next)),
    error: "",
  };
}

function escapeAttribute(value) {
  return String(value || "")
    .replaceAll("&", "&amp;")
    .replaceAll('"', "&quot;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;");
}

export function mediaCardHtml(media) {
  const role = MEDIA_ROLES.has(media?.role) ? media.role : "file";
  const attachmentId = escapeAttribute(media?.attachmentId);
  const title = escapeAttribute(media?.title || "Attachment");
  const durationMs = Math.max(0, Number(media?.durationMs) || 0);
  return `<div class="journal-media-card" ` +
    `data-attachment-id="${attachmentId}" ` +
    `data-media-role="${role}" ` +
    `data-title="${title}" ` +
    `data-duration-ms="${durationMs}">` +
    `<span class="journal-media-card__play" aria-hidden="true"></span>` +
    `<span class="journal-media-card__copy">` +
    `<span class="journal-media-card__title">${title}</span>` +
    `<span class="journal-media-card__meta">${role}</span>` +
    `</span>` +
    `<span class="journal-media-card__more" role="button" ` +
    `tabindex="0" aria-label="Open media actions">⋯</span>` +
    `</div>`;
}

export function galleryHtml(gallery) {
  const layout = GALLERY_LAYOUTS.has(gallery?.layout)
    ? gallery.layout
    : "carousel";
  const items = (Array.isArray(gallery?.items) ? gallery.items : [])
    .filter((item) => item?.attachmentId)
    .map((item) => {
      const checked = validatePolishCss(item.style);
      return {
        attachmentId: String(item.attachmentId),
        kind: item.kind === "video" ? "video" : "image",
        src: String(item.src || ""),
        alt: String(item.alt || ""),
        style: checked.ok ? checked.value : "",
        polishId: String(item.polishId || ""),
      };
    });
  const encoded = escapeAttribute(encodeURIComponent(JSON.stringify(items)));
  const media = items.map((item, index) => {
    const polish = item.polishId
      ? ` data-polish-id="${escapeAttribute(item.polishId)}" ` +
        `data-polish="gallery-item"`
      : (item.style
        ? ` style="${escapeAttribute(item.style)}" ` +
          `data-polish="gallery-item"`
        : "");
    if (item.kind === "video") {
      return `<video src="${escapeAttribute(item.src)}" ` +
        `data-attachment-id="${escapeAttribute(item.attachmentId)}" ` +
        `data-media-index="${index}" ` +
        `data-caption="${escapeAttribute(item.alt || "Video")}" ` +
        `data-file-menu="1" controls="controls" ` +
        `playsinline="playsinline" preload="metadata"${polish}></video>`;
    }
    return `<img src="${escapeAttribute(item.src)}" ` +
      `alt="${escapeAttribute(item.alt)}" ` +
      `data-attachment-id="${escapeAttribute(item.attachmentId)}" ` +
      `data-media-index="${index}" loading="lazy" ` +
      `decoding="async"${polish}>`;
  }).join("");
  return `<figure class="journal-gallery" data-media-gallery="true" ` +
    `data-media-layout="${layout}" data-media-items="${encoded}">` +
    media +
    `</figure>`;
}

function mediaContextForNode(node) {
  if (!node?.type?.name) return { kind: "", layout: "" };
  if (node.type.name === "mediaGallery") {
    let items = [];
    try {
      items = JSON.parse(decodeURIComponent(node.attrs.items || "[]"));
    } catch (_error) {}
    const kinds = new Set(
      items.map((item) =>
        item.kind === "video" ? "video" : "image"
      ),
    );
    return {
      kind: kinds.size === 1 ? [...kinds][0] : "image",
      layout: node.attrs.layout || "carousel",
    };
  }
  if (
    node.type.name === "image" ||
    node.type.name === "attachmentImage"
  ) {
    return { kind: "image", layout: "single" };
  }
  if (node.type.name === "videoAttachment") {
    return { kind: "video", layout: "single" };
  }
  if (node.type.name === "attachmentMedia") {
    return {
      kind: node.attrs.role === "audio" || node.attrs.role === "music"
        ? "audio"
        : "file",
      layout: "single",
    };
  }
  return { kind: "", layout: "" };
}

export function galleryMarkdown(gallery) {
  const layout = GALLERY_LAYOUTS.has(gallery?.layout)
    ? gallery.layout
    : "carousel";
  return [
    `:::gallery layout="${layout}"`,
    ...(Array.isArray(gallery?.items) ? gallery.items : [])
      .filter((item) => item?.attachmentId)
      .map((item) => {
        const label = String(item.alt || "");
        const bang = item.kind === "video" ? "" : "!";
        return `${bang}[${label}](attachment:${item.attachmentId})`;
      }),
    ":::",
  ].join("\n");
}

export function normalizeDraftAttachmentPayload(html, markdown, files) {
  const sourceFiles = Array.isArray(files) ? files : [];
  const sourceHtml = String(html || "");
  const sourceMarkdown = String(markdown || "");
  const referenced = Array.from(
    new Set(
      Array.from(sourceHtml.matchAll(/draft-(\d+)/g), (match) =>
        Number(match[1])
      ).filter((index) => (
        Number.isInteger(index) &&
        index >= 0 &&
        index < sourceFiles.length
      )),
    ),
  ).sort((left, right) => left - right);
  const mapping = new Map(
    referenced.map((oldIndex, newIndex) => [oldIndex, newIndex]),
  );
  const rewrite = (value) => String(value || "").replace(
    /draft-(\d+)/g,
    (token, rawIndex) => {
      const next = mapping.get(Number(rawIndex));
      return next === undefined ? token : `draft-${next}`;
    },
  );
  return {
    html: rewrite(sourceHtml),
    markdown: rewrite(sourceMarkdown),
    files: referenced.map((index) => sourceFiles[index]),
  };
}

export function removeGalleryItemJson(encoded, targetIndex) {
  let items = [];
  try {
    items = JSON.parse(decodeURIComponent(String(encoded || "[]")));
  } catch (_error) {}
  const index = Number(targetIndex);
  if (
    !Array.isArray(items) ||
    !Number.isInteger(index) ||
    index < 0 ||
    index >= items.length
  ) {
    return {
      ok: false,
      error: "That gallery item is unavailable.",
      items: String(encoded || "[]"),
      remaining: Array.isArray(items) ? items.length : 0,
    };
  }
  const removed = items[index];
  const next = items.filter((_item, position) => position !== index);
  return {
    ok: true,
    removed,
    items: encodeURIComponent(JSON.stringify(next)),
    remaining: next.length,
  };
}

export function markdownToHtmlSync(markdown) {
  const source = String(markdown || "")
    .replace(/\r\n?/g, "\n")
    .replace(
      /:::gallery layout="(single|carousel|grid)"\n([\s\S]*?)\n:::/g,
      (_match, layout, body) => {
        const items = [];
        body.replace(
          /(!?)\[([^\]]*)\]\(attachment:([^)]+)\)/g,
          (_mediaMatch, imagePrefix, alt, attachmentId) => {
            items.push({
              attachmentId,
              kind: imagePrefix ? "image" : "video",
              alt,
              src: "",
            });
            return "";
          },
        );
        return galleryHtml({ layout, items });
      },
    );
  const parsed = marked.parse(source, {
    async: false,
    breaks: true,
    gfm: true,
  });
  return normalizeAttachmentHtml(String(parsed));
}

export async function markdownToHtml(markdown) {
  return markdownToHtmlSync(markdown);
}

export function htmlToMarkdown(html) {
  const turndown = new TurndownService({
    bulletListMarker: "-",
    codeBlockStyle: "fenced",
    emDelimiter: "*",
    headingStyle: "atx",
    strongDelimiter: "**",
  });
  turndown.addRule("attachmentImage", {
    filter: "img",
    replacement(_content, node) {
      const id = node.getAttribute("data-attachment-id") || "";
      const label = node.getAttribute("alt") || "";
      if (id) return `![${label}](attachment:${id})`;
      return `![${label}](${node.getAttribute("src") || ""})`;
    },
  });
  turndown.addRule("mediaGallery", {
    filter(node) {
      return node.nodeName === "FIGURE" &&
        node.getAttribute("data-media-gallery") === "true";
    },
    replacement(_content, node) {
      const raw = node.getAttribute("data-media-items") || "";
      let items = [];
      try {
        items = JSON.parse(decodeURIComponent(raw));
      } catch (_error) {}
      if (!items.length) {
        items = [
          ...node.querySelectorAll(
            "img[data-attachment-id],video[data-attachment-id]",
          ),
        ].map((media) => ({
          attachmentId: media.getAttribute("data-attachment-id"),
          kind: media.tagName.toLowerCase() === "video"
            ? "video"
            : "image",
          alt: media.getAttribute("alt") ||
            media.getAttribute("data-caption") ||
            "",
        }));
      }
      return galleryMarkdown({
        layout: node.getAttribute("data-media-layout") || "carousel",
        items,
      });
    },
  });
  turndown.addRule("mediaCard", {
    filter: "div[data-media-role]",
    replacement(_content, node) {
      const id = node.getAttribute("data-attachment-id") || "";
      const title = node.getAttribute("data-title") || "Attachment";
      const role = node.getAttribute("data-media-role") || "file";
      const prefixes = {
        audio: "音频",
        music: "音乐",
        voice: "语音",
        video: "视频",
        file: "文件",
      };
      return id
        ? `[${prefixes[role] || prefixes.file}：${title}](attachment:${id})`
        : title;
    },
  });
  turndown.addRule("videoAttachment", {
    filter: "video",
    replacement(_content, node) {
      const id = node.getAttribute("data-attachment-id") || "";
      const label = node.getAttribute("data-caption") || "Video";
      if (id) return `[${label}](attachment:${id})`;
      return "";
    },
  });
  return turndown
    .turndown(String(html || ""))
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

export function insertPageTemplateImages(html, media, preferredSlot = -1) {
  const source = String(html || "");
  const images = (Array.isArray(media) ? media : [])
    .filter((item) =>
      item?.kind === "image" &&
      item?.src &&
      item?.attachmentId
    );
  if (
    !images.length ||
    !/\bclass="[^"]*\bxy-littleh-page\b/i.test(source)
  ) {
    return { ok: false, html: source, inserted: 0 };
  }
  const imageMarkup = (item) =>
    `<img src="${escapeAttribute(item.src)}" ` +
    `alt="${escapeAttribute(item.alt || "Photo")}" ` +
    `data-attachment-id="${escapeAttribute(item.attachmentId)}">`;
  let cursor = 0;
  let slotIndex = -1;
  let preferredPending =
    Number.isInteger(preferredSlot) && preferredSlot >= 0;
  let result = source.replace(
    /(<div\b[^>]*\bclass="[^"]*\bph\b[^"]*"[^>]*>)([\s\S]*?)(<\/div>)/gi,
    (match, open, content, close) => {
      slotIndex += 1;
      if (
        cursor >= images.length ||
        /<img\b/i.test(content) ||
        (preferredPending && slotIndex !== preferredSlot)
      ) {
        return match;
      }
      preferredPending = false;
      return open + imageMarkup(images[cursor++]) + close;
    },
  );
  if (cursor < images.length) {
    result = result.replace(
      /<p\b[^>]*\bdata-component-role="media-slot"[^>]*>[\s\S]*?<\/p>/gi,
      (match) => {
        slotIndex += 1;
        if (
          cursor >= images.length ||
          (preferredPending && slotIndex !== preferredSlot)
        ) {
          return match;
        }
        preferredPending = false;
        return (
          '<figure class="photo-big">' +
          imageMarkup(images[cursor++]) +
          "</figure>"
        );
      },
    );
  }
  if (cursor < images.length) {
    const extras = images.slice(cursor).map((item) =>
      '<figure class="photo-big">' +
        imageMarkup(item) +
        `<figcaption>${escapeAttribute(item.alt || "Photo")}</figcaption>` +
      "</figure>",
    ).join("");
    const block = '<section class="block">' + extras + "</section>";
    const insertion = result.lastIndexOf("</div></div>");
    result = insertion >= 0
      ? result.slice(0, insertion) + block + result.slice(insertion)
      : result + block;
    cursor = images.length;
  }
  return { ok: true, html: result, inserted: cursor };
}

export function buildMediaInsertionContent(media) {
  const content = [];
  const source = Array.isArray(media) ? media : [];
  for (let index = 0; index < source.length; index += 1) {
    const item = source[index];
    const attachmentId = String(item?.attachmentId || "");
    const src = String(item?.src || "");
    if (!attachmentId) continue;
    if (item.kind === "image") {
      if (!src) continue;
      content.push({
        type: "image",
        attrs: {
          src,
          alt: String(item.alt || "Photo"),
          attachmentId,
        },
      });
      continue;
    }
    if (item.kind === "video") {
      if (!src) continue;
      const videos = [];
      for (
        let videoIndex = index;
        videoIndex < source.length;
        videoIndex += 1
      ) {
        const candidate = source[videoIndex];
        if (candidate?.kind !== "video") break;
        if (!candidate.attachmentId || !candidate.src) continue;
        videos.push(candidate);
      }
      if (videos.length > 1) {
        content.push({
          type: "mediaGallery",
          attrs: {
            layout: "carousel",
            items: encodeURIComponent(JSON.stringify(
              videos.map((video) => ({
                kind: "video",
                attachmentId: String(video.attachmentId),
                src: String(video.src),
                alt: String(video.caption || video.alt || "Video"),
              })),
            )),
          },
        });
        index += videos.length - 1;
        continue;
      }
      content.push({
        type: "videoAttachment",
        attrs: {
          src,
          attachmentId,
          caption: String(item.caption || "Video"),
        },
      });
      continue;
    }
    content.push({
      type: "attachmentMedia",
      attrs: {
        attachmentId,
        role: MEDIA_ROLES.has(item.kind) ? item.kind : "file",
        title: String(item.label || item.title || "Attachment"),
        durationMs: Math.max(0, Number(item.durationMs) || 0),
      },
    });
  }
  return content;
}

function normalizeAttachmentHtml(html) {
  if (typeof DOMParser === "undefined") return html;
  const document = new DOMParser().parseFromString(html, "text/html");
  document.querySelectorAll('a[href^="attachment:"]').forEach((anchor) => {
    const attachmentId = anchor.getAttribute("href").slice(
      "attachment:".length,
    );
    const label = anchor.textContent || "Attachment";
    const roleMatch = label.match(/^(音乐|音频|语音|视频|文件)[：:]/);
    const roles = {
      音乐: "music",
      音频: "audio",
      语音: "voice",
      视频: "video",
      文件: "file",
    };
    const card = document.createElement("div");
    card.innerHTML = mediaCardHtml({
      attachmentId,
      role: roleMatch ? roles[roleMatch[1]] : "file",
      title: roleMatch
        ? label.slice(roleMatch[0].length).trim()
        : label,
    });
    anchor.replaceWith(card.firstElementChild);
  });
  document.querySelectorAll('img[src^="attachment:"]').forEach((image) => {
    image.setAttribute(
      "data-attachment-id",
      image.getAttribute("src").slice("attachment:".length),
    );
    image.removeAttribute("src");
  });
  return document.body.innerHTML;
}

export function sanitizeHtml(html) {
  const source = String(html || "");
  if (typeof DOMParser === "undefined") {
    return source
      .replace(
        /<(script|iframe|object|form)\b[\s\S]*?<\/\1\s*>/gi,
        "",
      )
      .replace(/\s+on[a-z0-9_-]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)/gi, "")
      .replace(
        /\s(href|src|poster)\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)/gi,
        (match, name) => {
          const value = match
            .replace(new RegExp(`^\\s*${name}\\s*=\\s*`, "i"), "")
            .replace(/^["']|["']$/g, "");
          return sanitizeContentUrl(value, {
            allowFile: /^(?:src|poster)$/i.test(name),
            allowFragment: /^href$/i.test(name),
            allowJournal: /^href$/i.test(name),
            allowInsecureHttp: /^href$/i.test(name),
            allowImageData: /^(?:src|poster)$/i.test(name),
          })
            ? match
            : "";
        },
      );
  }
  const pageTemplate = /class="[^"]*\bxy-littleh-page\b/i.test(source);
  const portraitAccessory =
    /\bdata-journal-accessory="portrait"/i.test(source);
  const document = new DOMParser().parseFromString(
    source,
    "text/html",
  );
  const walker = document.createTreeWalker(document.body);
  const nodes = [];
  while (walker.nextNode()) {
    const current = walker.currentNode;
    if (
      current.nodeType === globalThis.Node.ELEMENT_NODE &&
      current.parentElement?.closest?.('div[data-mind-map="true"]')
    ) {
      continue;
    }
    nodes.push(current);
  }
  nodes.reverse().forEach((node) => {
    if (node.nodeType !== globalThis.Node.ELEMENT_NODE) return;
    const tag = node.tagName.toUpperCase();
    if (
      tag === "DIV" &&
      node.getAttribute("data-mind-map") === "true"
    ) {
      const tree = decodeMindMapTree(
        node.getAttribute("data-mind-map-tree") || "",
      );
      const blockId = normalizeBlockId(
        node.getAttribute("data-block-id") || "",
      );
      [...node.attributes].forEach((attribute) => {
        if (
          ![
            "class",
            "data-mind-map",
            "data-mind-map-tree",
            "data-block-id",
          ].includes(attribute.name.toLowerCase())
        ) {
          node.removeAttribute(attribute.name);
        }
      });
      node.setAttribute(
        "class",
        "sakura-mind-map",
      );
      node.setAttribute("data-mind-map", "true");
      node.setAttribute(
        "data-mind-map-tree",
        encodeMindMapTree(tree),
      );
      if (blockId) {
        node.setAttribute("data-block-id", blockId);
      } else {
        node.removeAttribute("data-block-id");
      }
      node.innerHTML = mindMapHtml(tree);
      return;
    }
    const portraitPart =
      portraitAccessory &&
      Boolean(
        node.matches?.('[data-journal-accessory="portrait"]') ||
          node.closest?.('[data-journal-accessory="portrait"]'),
      );
    const useSnippetRules = pageTemplate || portraitPart;
    if (tag === "STYLE") {
      if (node.hasAttribute("data-journal-theme-css")) {
        const parsed = parseJournalThemeStyleBlock(node.outerHTML);
        if (!parsed.ok) {
          node.remove();
          return;
        }
        node.setAttribute("data-theme-id", parsed.themeId);
        node.textContent = parsed.scopedCss;
        return;
      }
      if (!node.hasAttribute("data-journal-polish")) {
        node.remove();
        return;
      }
      const parsed = parsePolishStyleBlock(node.outerHTML);
      if (!parsed.ok) {
        node.remove();
        return;
      }
      node.textContent = Object.entries(parsed.rules)
        .map(([id, css]) =>
          `.journal-document [data-polish-id="${id}"] { ${css} }`
        )
        .join("\n");
      return;
    }
    if (
      !ALLOWED_TAGS.has(tag) &&
      !(useSnippetRules && SNIPPET_TAGS.has(tag))
    ) {
      node.replaceWith(...node.childNodes);
      return;
    }
    const allowed = new Set([
      ...(ALLOWED_ATTRIBUTES[tag] || []),
      ...(useSnippetRules ? SNIPPET_ATTRIBUTES[tag] || [] : []),
    ]);
    [...node.attributes].forEach((attribute) => {
      const name = attribute.name;
      const lower = name.toLowerCase();
      const isPolishAttribute =
        lower === "style" ||
        lower === "data-polish" ||
        lower === "data-polish-id" ||
        lower === "data-block-id" ||
        lower === "data-component-role" ||
        lower === "data-toc-target" ||
        lower === "data-fused-inline-style" ||
        lower === "data-fused-role";
      const isPageAttribute =
        pageTemplate &&
        (
          lower === "class" ||
          lower === "id" ||
          isPageTemplateDataAttribute(lower)
        );
      if (
        !allowed.has(name) &&
        !allowed.has(lower) &&
        !isPolishAttribute &&
        !isPageAttribute
      ) {
        node.removeAttribute(name);
      }
    });
    if (node.hasAttribute("style")) {
      const safeStyle = useSnippetRules
        ? validateSnippetCss(node.getAttribute("style"))
        : validatePolishCss(node.getAttribute("style"));
      if (safeStyle.ok && safeStyle.value) {
        node.setAttribute("style", safeStyle.value);
      } else {
        node.removeAttribute("style");
        node.removeAttribute("data-polish");
      }
    }
    if (
      node.hasAttribute("data-polish") &&
      !["inline", "block", "media", "gallery", "gallery-item"].includes(
        node.getAttribute("data-polish"),
      )
    ) {
      node.removeAttribute("data-polish");
    }
    if (node.hasAttribute("data-polish-id")) {
      const polishId = normalizePolishId(
        node.getAttribute("data-polish-id"),
      );
      if (polishId) node.setAttribute("data-polish-id", polishId);
      else node.removeAttribute("data-polish-id");
    }
    if (node.hasAttribute("data-block-id")) {
      const blockId = normalizeBlockId(
        node.getAttribute("data-block-id"),
      );
      if (blockId) node.setAttribute("data-block-id", blockId);
      else node.removeAttribute("data-block-id");
    }
    if (tag === "A") {
      const href = sanitizeContentUrl(node.getAttribute("href"), {
        allowFragment: true,
        allowJournal: true,
      });
      if (href) node.setAttribute("href", href);
      else node.removeAttribute("href");
      node.setAttribute("target", "_blank");
      node.setAttribute("rel", "noopener");
    }
    if (tag === "IMG") {
      const sourceUrl = sanitizeContentUrl(node.getAttribute("src"), {
        allowFile: true,
        allowInsecureHttp: false,
        allowImageData: true,
      });
      if (sourceUrl) node.setAttribute("src", sourceUrl);
      else node.removeAttribute("src");
    }
    if (tag === "VIDEO") {
      ["src", "poster"].forEach((attribute) => {
        const sourceUrl = sanitizeContentUrl(node.getAttribute(attribute), {
          allowFile: true,
          allowInsecureHttp: false,
          allowImageData: true,
        });
        if (sourceUrl) node.setAttribute(attribute, sourceUrl);
        else node.removeAttribute(attribute);
      });
    }
  });
  return document.body.innerHTML;
}

const InlineStyleMark = Mark.create({
  name: "inlineStyle",
  inclusive: false,
  addAttributes() {
    return {
      style: {
        default: null,
        parseHTML: (element) => element.getAttribute("style"),
        renderHTML: (attributes) => {
          const checked = validatePolishCss(attributes.style || "");
          return checked.ok && checked.value
            ? { style: checked.value }
            : {};
        },
      },
      fused: {
        default: false,
        parseHTML: (element) =>
          element.hasAttribute("data-fused-inline-style"),
        renderHTML: (attributes) =>
          attributes.fused
            ? { "data-fused-inline-style": "true" }
            : {},
      },
      polishId: {
        default: null,
        parseHTML: (element) =>
          element.getAttribute("data-polish-id"),
        renderHTML: (attributes) =>
          attributes.polishId
            ? { "data-polish-id": attributes.polishId }
            : {},
      },
      polishKind: {
        default: null,
        parseHTML: (element) =>
          element.getAttribute("data-polish"),
        renderHTML: (attributes) =>
          attributes.polishKind
            ? { "data-polish": attributes.polishKind }
            : {},
      },
    };
  },
  parseHTML() {
    return [
      { tag: "span[data-fused-inline-style]" },
      { tag: "span[data-polish-id]" },
      { tag: "span[style]" },
    ];
  },
  renderHTML({ HTMLAttributes }) {
    return ["span", mergeAttributes(HTMLAttributes), 0];
  },
});

const FusedRoleAttributes = Extension.create({
  name: "fusedRoleAttributes",
  addGlobalAttributes() {
    return [
      {
        types: ["horizontalRule"],
        attributes: {
          fusedRole: {
            default: null,
            parseHTML: (element) =>
              element.getAttribute("data-fused-role"),
            renderHTML: (attributes) =>
              attributes.fusedRole
                ? { "data-fused-role": attributes.fusedRole }
                : {},
          },
        },
      },
    ];
  },
});

const PolishMark = Mark.create({
  name: "polish",
  inclusive: false,
  addAttributes() {
    return {
      polishId: {
        default: null,
        parseHTML: (element) =>
          element.getAttribute("data-polish-id"),
        renderHTML: (attributes) =>
          attributes.polishId
            ? {
                "data-polish-id": attributes.polishId,
                "data-polish": "inline",
              }
            : {},
      },
    };
  },
  parseHTML() {
    return [{ tag: 'span[data-polish="inline"]' }];
  },
  renderHTML({ HTMLAttributes }) {
    return [
      "span",
      mergeAttributes(HTMLAttributes, { class: "journal-polish" }),
      0,
    ];
  },
});

function polishAttributesForTypes(types, kind) {
  return {
    types,
    attributes: {
      polishId: {
        default: null,
        parseHTML: (element) =>
          element.getAttribute("data-polish-id"),
        renderHTML: (attributes) =>
          attributes.polishId
            ? {
                "data-polish-id": attributes.polishId,
                "data-polish": kind,
              }
            : {},
      },
    },
  };
}

const PolishAttributes = Extension.create({
  name: "polishAttributes",
  addGlobalAttributes() {
    return [
      polishAttributesForTypes(
        [
          "paragraph",
          "heading",
          "blockquote",
          "bulletList",
          "orderedList",
          "codeBlock",
          "horizontalRule",
          "htmlSnippet",
          "journalAccessory",
        ],
        "block",
      ),
      polishAttributesForTypes(
        ["image", "videoAttachment", "attachmentMedia"],
        "media",
      ),
      polishAttributesForTypes(["mediaGallery"], "gallery"),
    ];
  },
});

function blockIdAttributesForTypes(types) {
  return {
    types,
    attributes: {
      blockId: {
        default: null,
        parseHTML: (element) =>
          element.getAttribute("data-block-id"),
        renderHTML: (attributes) =>
          attributes.blockId
            ? { "data-block-id": attributes.blockId }
            : {},
      },
      componentRole: {
        default: null,
        parseHTML: (element) =>
          element.getAttribute("data-component-role"),
        renderHTML: (attributes) =>
          attributes.componentRole
            ? {
                "data-component-role": attributes.componentRole,
              }
            : {},
      },
      contentsTarget: {
        default: null,
        parseHTML: (element) =>
          element.getAttribute("data-toc-target"),
        renderHTML: (attributes) =>
          attributes.contentsTarget
            ? { "data-toc-target": attributes.contentsTarget }
            : {},
      },
    },
  };
}

function normalizedContentsLabel(value) {
  return String(value || "")
    .replace(/\s+/g, " ")
    .trim()
    .toLocaleLowerCase();
}

const ContentsLinkGuard = new Plugin({
  appendTransaction(transactions, _oldState, newState) {
    if (!transactions.some((transaction) => transaction.docChanged)) {
      return null;
    }
    const headingsInOrder = [];
    newState.doc.descendants((node, position) => {
      if (
        node.type.name !== "heading" ||
        Number(node.attrs.level || 1) < 2
      ) {
        return;
      }
      const id = String(node.attrs.blockId || "").trim();
      if (!id) return;
      const text = String(node.textContent || "")
        .replace(/\s+/g, " ")
        .trim();
      headingsInOrder.push({ id, text, pos: position });
    });
    const actions = [];
    newState.doc.descendants((node, position) => {
      if (
        node.type.name !== "bulletList" ||
        node.attrs.componentRole !== "contents"
      ) {
        return;
      }
      const records = [];
      node.forEach((item, offset) => {
        if (item.type.name !== "listItem") return;
        records.push({
          item,
          pos: position + 1 + offset,
          target: String(item.attrs.contentsTarget || "").trim(),
          text: String(item.textContent || "")
            .replace(/\s+/g, " ")
            .trim(),
          remove: false,
          bind: false,
        });
      });
      if (!records.length) {
        actions.push({
          type: "remove",
          from: position,
          to: position + node.nodeSize,
        });
        return;
      }
      const candidates = headingsInOrder.filter(
        (heading) => heading.pos > position,
      );
      const candidateIds = new Set(
        candidates.map((heading) => heading.id),
      );
      const candidatesByText = new Map();
      for (const heading of candidates) {
        const key = normalizedContentsLabel(heading.text);
        if (!key) continue;
        const matches = candidatesByText.get(key) || [];
        matches.push(heading.id);
        candidatesByText.set(key, matches);
      }
      const used = new Set();
      records.forEach((record) => {
        if (!record.text) {
          record.target = "";
          record.remove = true;
          return;
        }
        if (record.target && !candidateIds.has(record.target)) {
          record.target = "";
          record.remove = true;
          return;
        }
        if (record.target) used.add(record.target);
      });
      records.forEach((record) => {
        if (record.remove || record.target || !record.text) return;
        const matches =
          candidatesByText.get(normalizedContentsLabel(record.text)) || [];
        if (matches.length === 1 && !used.has(matches[0])) {
          record.target = matches[0];
          record.bind = true;
          used.add(record.target);
        }
      });
      const pending = records.filter(
        (record) => !record.remove && !record.target && record.text,
      );
      const remaining = candidates.filter(
        (heading) => !used.has(heading.id),
      );
      if (pending.length && pending.length === remaining.length) {
        pending.forEach((record, index) => {
          record.target = remaining[index].id;
          record.bind = true;
          used.add(record.target);
        });
      }
      records.forEach((record) => {
        if (!record.remove && !record.target) record.remove = true;
      });
      const kept = records.filter((record) => !record.remove);
      if (!kept.length) {
        actions.push({
          type: "remove",
          from: position,
          to: position + node.nodeSize,
        });
        return;
      }
      records.forEach((record) => {
        if (record.remove) {
          actions.push({
            type: "remove",
            from: record.pos,
            to: record.pos + record.item.nodeSize,
          });
        } else if (record.bind) {
          actions.push({
            type: "bind",
            pos: record.pos,
            item: record.item,
            target: record.target,
          });
        }
      });
    });
    if (!actions.length) return null;
    actions.sort(
      (left, right) =>
        (right.from ?? right.pos) - (left.from ?? left.pos),
    );
    const transaction = newState.tr;
    for (const action of actions) {
      if (action.type === "remove") {
        transaction.delete(action.from, action.to);
      } else {
        transaction.setNodeMarkup(action.pos, undefined, {
          ...action.item.attrs,
          contentsTarget: action.target,
        });
      }
    }
    return transaction.docChanged ? transaction : null;
  },
});

const BlockIdAttributes = Extension.create({
  name: "blockIdAttributes",
  addGlobalAttributes() {
    return [
      blockIdAttributesForTypes([
        "paragraph",
        "heading",
        "blockquote",
        "bulletList",
        "orderedList",
        "listItem",
        "codeBlock",
        "horizontalRule",
        "image",
        "videoAttachment",
        "attachmentMedia",
        "mediaGallery",
        "simpleTable",
        "canvasBlock",
        "htmlSnippet",
        "mindMap",
        "journalAccessory",
      ]),
    ];
  },
  addProseMirrorPlugins() {
    return [ContentsLinkGuard];
  },
});

const SimpleTable = Node.create({
  name: "simpleTable",
  group: "block",
  content: "tableRow+",
  isolating: true,
  parseHTML() {
    return [{ tag: "table.journal-simple-table" }];
  },
  renderHTML({ HTMLAttributes }) {
    return [
      "table",
      mergeAttributes(HTMLAttributes, {
        class: "journal-simple-table",
        "data-simple-table": "true",
      }),
      ["tbody", 0],
    ];
  },
});

const CanvasBlock = Node.create({
  name: "canvasBlock",
  group: "block",
  content: "block+",
  defining: true,
  addAttributes() {
    return {
      canvasBlock: {
        default: "section",
        parseHTML: (element) =>
          element.getAttribute("data-canvas-block") || "section",
        renderHTML: (attributes) => ({
          "data-canvas-block": attributes.canvasBlock || "section",
        }),
      },
    };
  },
  parseHTML() {
    return [{ tag: "div[data-canvas-block]" }];
  },
  renderHTML({ HTMLAttributes }) {
    return ["div", mergeAttributes(HTMLAttributes), 0];
  },
});

const SimpleTableRow = Node.create({
  name: "tableRow",
  content: "tableCell+",
  parseHTML() {
    return [{ tag: "tr" }];
  },
  renderHTML({ HTMLAttributes }) {
    return ["tr", mergeAttributes(HTMLAttributes), 0];
  },
});

const SimpleTableCell = Node.create({
  name: "tableCell",
  content: "paragraph+",
  isolating: true,
  parseHTML() {
    return [{ tag: "td" }, { tag: "th" }];
  },
  renderHTML({ HTMLAttributes }) {
    return ["td", mergeAttributes(HTMLAttributes), 0];
  },
});

const AttachmentImage = Image.extend({
  addAttributes() {
    return {
      ...this.parent?.(),
      attachmentId: {
        default: null,
        parseHTML: (element) => element.getAttribute("data-attachment-id"),
        renderHTML: (attributes) =>
          attributes.attachmentId
            ? { "data-attachment-id": attributes.attachmentId }
            : {},
      },
    };
  },
});

const VideoAttachment = Node.create({
  name: "videoAttachment",
  group: "block",
  atom: true,
  draggable: true,
  addAttributes() {
    return {
      src: { default: null },
      attachmentId: {
        default: null,
        parseHTML: (element) => element.getAttribute("data-attachment-id"),
        renderHTML: (attributes) =>
          attributes.attachmentId
            ? { "data-attachment-id": attributes.attachmentId }
            : {},
      },
      caption: {
        default: "",
        parseHTML: (element) => element.getAttribute("data-caption") || "",
        renderHTML: (attributes) =>
          attributes.caption
            ? { "data-caption": attributes.caption }
            : {},
      },
    };
  },
  parseHTML() {
    return [{ tag: "video[data-attachment-id]" }];
  },
  renderHTML({ HTMLAttributes }) {
    return [
      "video",
      mergeAttributes(HTMLAttributes, {
        controls: "controls",
        playsinline: "playsinline",
        preload: "metadata",
      }),
    ];
  },
});

const AttachmentMedia = Node.create({
  name: "attachmentMedia",
  group: "block",
  atom: true,
  draggable: true,
  addAttributes() {
    return {
      attachmentId: {
        default: null,
        parseHTML: (element) => element.getAttribute("data-attachment-id"),
        renderHTML: (attributes) =>
          attributes.attachmentId
            ? { "data-attachment-id": attributes.attachmentId }
            : {},
      },
      role: {
        default: "file",
        parseHTML: (element) =>
          element.getAttribute("data-media-role") || "file",
        renderHTML: (attributes) => ({
          "data-media-role": attributes.role || "file",
        }),
      },
      title: {
        default: "Attachment",
        parseHTML: (element) =>
          element.getAttribute("data-title") || "Attachment",
        renderHTML: (attributes) => ({
          "data-title": attributes.title || "Attachment",
        }),
      },
      durationMs: {
        default: 0,
        parseHTML: (element) =>
          Number(element.getAttribute("data-duration-ms")) || 0,
        renderHTML: (attributes) => ({
          "data-duration-ms": String(Number(attributes.durationMs) || 0),
        }),
      },
    };
  },
  parseHTML() {
    return [{ tag: "div[data-attachment-id][data-media-role]" }];
  },
  renderHTML({ HTMLAttributes }) {
    return [
      "div",
      mergeAttributes(HTMLAttributes, {
        class: "journal-media-card",
        role: "button",
        tabindex: "0",
        "aria-label": `Open ${
          HTMLAttributes["data-title"] || "Attachment"
        }`,
      }),
      [
        "span",
        { class: "journal-media-card__play", "aria-hidden": "true" },
      ],
      [
        "span",
        { class: "journal-media-card__copy" },
        [
          "span",
          { class: "journal-media-card__title" },
          String(HTMLAttributes["data-title"] || "Attachment"),
        ],
        [
          "span",
          { class: "journal-media-card__meta" },
          String(HTMLAttributes["data-media-role"] || "file"),
        ],
      ],
      [
        "span",
        {
          class: "journal-media-card__more",
          role: "button",
          tabindex: "0",
          "aria-label": "Open media actions",
        },
        "⋯",
      ],
    ];
  },
});

const JournalAccessory = Node.create({
  name: "journalAccessory",
  group: "block",
  content: "block+",
  defining: true,
  addAttributes() {
    return {
      accessoryType: {
        default: "info-strip",
        parseHTML: (element) =>
          element.getAttribute("data-journal-accessory"),
        renderHTML: (attributes) => ({
          "data-journal-accessory": attributes.accessoryType,
        }),
      },
      accessoryVariant: {
        default: "capsule",
        parseHTML: (element) =>
          element.getAttribute("data-accessory-variant"),
        renderHTML: (attributes) => ({
          "data-accessory-variant": attributes.accessoryVariant,
        }),
      },
    };
  },
  parseHTML() {
    return [{ tag: "div[data-journal-accessory]" }];
  },
  renderHTML({ HTMLAttributes }) {
    return [
      "div",
      mergeAttributes(HTMLAttributes, {
        class: "journal-app-accessory xy-app-accessory",
      }),
      0,
    ];
  },
});

const MediaGallery = Node.create({
  name: "mediaGallery",
  group: "block",
  atom: true,
  draggable: true,
  addAttributes() {
    return {
      layout: {
        default: "carousel",
        parseHTML: (element) =>
          element.getAttribute("data-media-layout") || "carousel",
        renderHTML: (attributes) => ({
          "data-media-layout": GALLERY_LAYOUTS.has(attributes.layout)
            ? attributes.layout
            : "carousel",
        }),
      },
      items: {
        default: "[]",
        parseHTML: (element) =>
          element.getAttribute("data-media-items") || "[]",
        renderHTML: (attributes) => ({
          "data-media-items": attributes.items || "[]",
        }),
      },
    };
  },
  parseHTML() {
    return [{ tag: "figure[data-media-gallery]" }];
  },
  renderHTML({ HTMLAttributes, node }) {
    let items = [];
    try {
      items = JSON.parse(decodeURIComponent(node.attrs.items || "[]"));
    } catch (_error) {}
    return [
      "figure",
      mergeAttributes(HTMLAttributes, {
        class: "journal-gallery",
        "data-media-gallery": "true",
      }),
      ...items.map((item, index) => {
        const safeStyle = validatePolishCss(item.style);
        const isVideo = item.kind === "video";
        return [
          isVideo ? "video" : "img",
          {
            src: item.src || "",
            ...(isVideo ? {} : { alt: item.alt || "" }),
            ...(isVideo
              ? {
                  "data-caption": item.alt || "Video",
                  "data-file-menu": "1",
                  controls: "controls",
                  playsinline: "playsinline",
                  preload: "metadata",
                }
              : {}),
            "data-attachment-id": item.attachmentId,
            "data-media-index": String(index),
            ...(item.polishId
              ? {
                  "data-polish-id": item.polishId,
                  "data-polish": "gallery-item",
                }
              : (safeStyle.ok && safeStyle.value
              ? {
                  style: safeStyle.value,
                  "data-polish": "gallery-item",
                }
              : {})),
          },
        ];
      }),
    ];
  },
});

function decodeSnippetHtml(value) {
  try {
    return decodeURIComponent(String(value || ""));
  } catch (_error) {
    return "";
  }
}

const HtmlSnippet = Node.create({
  name: "htmlSnippet",
  group: "block",
  atom: true,
  selectable: true,
  draggable: true,
  addAttributes() {
    return {
      html: {
        default: "",
        parseHTML: (element) =>
          decodeSnippetHtml(
            element.getAttribute("data-snippet-html") || "",
          ),
        renderHTML: (attributes) =>
          attributes.html
            ? {
                "data-snippet-html": encodeURIComponent(attributes.html),
              }
            : {},
      },
      snippetId: {
        default: "",
        parseHTML: (element) =>
          element.getAttribute("data-snippet-id") || "",
        renderHTML: (attributes) =>
          attributes.snippetId
            ? { "data-snippet-id": attributes.snippetId }
            : {},
      },
      cssMarker: {
        default: "",
        parseHTML: (element) =>
          element.getAttribute("data-snippet-css-marker") || "",
        renderHTML: (attributes) =>
          attributes.cssMarker
            ? { "data-snippet-css-marker": attributes.cssMarker }
            : {},
      },
    };
  },
  parseHTML() {
    return [{ tag: 'div[data-html-snippet="true"]' }];
  },
  renderHTML({ HTMLAttributes }) {
    return [
      "div",
      mergeAttributes(HTMLAttributes, {
        class: "journal-html-snippet",
        "data-html-snippet": "true",
      }),
    ];
  },
  addNodeView() {
    return ({ node }) => {
      const dom = document.createElement("div");
      dom.className = "journal-html-snippet";
      dom.setAttribute("data-html-snippet", "true");
      dom.contentEditable = "false";
      const render = (current) => {
        dom.innerHTML = sanitizeSnippetInnerHtml(current.attrs.html || "");
        [...dom.querySelectorAll(".ph")].forEach((slot) => {
          if (slot.querySelector("img")) return;
          slot.classList.add("xy-page-image-slot");
          slot.setAttribute("role", "button");
          slot.setAttribute("tabindex", "0");
          slot.setAttribute("aria-label", "Add photo");
          const hint = document.createElement("span");
          hint.className = "xy-page-image-slot-hint";
          hint.textContent = "+ Photo";
          slot.appendChild(hint);
        });
        dom.setAttribute("data-snippet-id", current.attrs.snippetId || "");
        dom.setAttribute(
          "data-snippet-css-marker",
          current.attrs.cssMarker || "",
        );
      };
      render(node);
      return {
        dom,
        update(current) {
          if (current.type !== node.type) return false;
          render(current);
          return true;
        },
      };
    };
  },
});

const MindMapBlock = Node.create({
  name: "mindMap",
  group: "block",
  atom: true,
  selectable: true,
  draggable: true,
  isolating: true,
  addAttributes() {
    return {
      tree: {
        default: mindMapStorage(defaultMindMap()),
        parseHTML: (element) =>
          mindMapStorage(
            decodeMindMapTree(
              element.getAttribute("data-mind-map-tree") || "",
            ),
          ),
        renderHTML: (attributes) => ({
          "data-mind-map-tree": encodeMindMapTree(attributes.tree),
        }),
      },
    };
  },
  parseHTML() {
    return [{ tag: 'div[data-mind-map="true"]' }];
  },
  renderHTML({ node, HTMLAttributes }) {
    const tree = normalizeMindMap(node.attrs.tree);
    return [
      "div",
      mergeAttributes(HTMLAttributes, {
        class: "sakura-mind-map",
        "data-mind-map": "true",
      }),
      mindMapDomSpec(tree),
    ];
  },
  addNodeView() {
    return ({ node, editor, getPos }) => {
      const dom = document.createElement("div");
      dom.className = "sakura-mind-map sm-editable";
      dom.setAttribute("data-mind-map", "true");
      dom.contentEditable = "false";
      let currentTree = normalizeMindMap(node.attrs.tree);
      let selectedId = "root";
      let editingNodeId = "";
      let editingOutline = false;
      let movingNodeId = "";
      let zoom = 1;
      let metaMode = "";
      let metaNodeId = "";
      let metaError = "";
      let exportOpen = false;
      let importRequestId = "";
      let imageRequestId = "";
      let imageNodeId = "";
      let reviewData = null;
      let reviewPreview = null;

      const findNode = (id) => {
        let found = null;
        const visit = (value) => {
          if (value.id === id) {
            found = value;
            return;
          }
          value.children.forEach((child) => {
            if (!found) visit(child);
          });
        };
        visit(currentTree.root);
        return found;
      };

      const parentInfo = (id) => {
        let result = null;
        const visit = (parent) => {
          parent.children.forEach((child, index) => {
            if (child.id === id) {
              result = { parent, index };
            } else if (!result) {
              visit(child);
            }
          });
        };
        visit(currentTree.root);
        return result;
      };

      const subtreeContains = (parent, id) =>
        parent.id === id ||
        parent.children.some((child) => subtreeContains(child, id));

      const commitTree = (nextTree, keepPanel = false) => {
        const position =
          typeof getPos === "function" ? getPos() : null;
        if (position === null || position === undefined) return false;
        currentTree = normalizeMindMap(nextTree);
        if (!keepPanel) {
          metaMode = "";
          metaNodeId = "";
        }
        metaError = "";
        exportOpen = false;
        if (!findNode(selectedId)) selectedId = "root";
        if (editingNodeId && !findNode(editingNodeId)) {
          editingNodeId = "";
        }
        if (movingNodeId && !findNode(movingNodeId)) {
          movingNodeId = "";
        }
        if (metaNodeId && !findNode(metaNodeId)) {
          metaMode = "";
          metaNodeId = "";
          metaError = "";
        }
        editor.view.dispatch(
          editor.state.tr.setNodeMarkup(
            position,
            undefined,
            {
              ...node.attrs,
              tree: mindMapStorage(currentTree),
            },
          ),
        );
        return true;
      };

      const reportImport = (detail) => {
        dom.dispatchEvent(
          new CustomEvent("xy-mind-map-import-result", {
            bubbles: true,
            detail,
          }),
        );
      };

      const onImportLoaded = (event) => {
        const detail = event.detail || {};
        if (
          !importRequestId ||
          String(detail.requestId || "") !== importRequestId
        ) {
          return;
        }
        importRequestId = "";
        if (detail.cancelled) return;
        if (detail.error) {
          reportImport({
            ok: false,
            error: String(detail.error),
          });
          return;
        }
        const result = mindMapImport(
          detail.content,
          detail.name,
          detail.format,
        );
        if (!result.ok) {
          reportImport({
            ok: false,
            error: result.error,
          });
          return;
        }
        editingNodeId = "";
        editingOutline = false;
        movingNodeId = "";
        selectedId = "root";
        zoom = 1;
        const applied = commitTree(result.tree);
        reportImport({
          ok: applied,
          format: result.format,
          name: String(detail.name || ""),
          error: applied ? "" : "The mind map is no longer open.",
        });
        if (applied) setTimeout(fitZoom, 0);
      };
      document.addEventListener(
        "xy-mind-map-import-loaded",
        onImportLoaded,
      );

      const requestImport = () => {
        importRequestId =
          "mmi-" +
          Date.now().toString(36) +
          "-" +
          Math.random().toString(36).slice(2, 8);
        exportOpen = false;
        render();
        dom.dispatchEvent(
          new CustomEvent("xy-mind-map-import-request", {
            bubbles: true,
            detail: { requestId: importRequestId },
          }),
        );
      };

      const reportImageResult = (detail) => {
        dom.dispatchEvent(
          new CustomEvent("xy-mind-map-image-result", {
            bubbles: true,
            detail,
          }),
        );
      };

      const onImageLoaded = (event) => {
        const detail = event.detail || {};
        if (
          !imageRequestId ||
          String(detail.requestId || "") !== imageRequestId
        ) {
          return;
        }
        const nodeId = imageNodeId;
        imageRequestId = "";
        imageNodeId = "";
        if (detail.cancelled) return;
        if (detail.error) {
          reportImageResult({
            ok: false,
            error: String(detail.error),
          });
          return;
        }
        const result = applyMindMapOperations(currentTree, [
          {
            action: "set_image",
            nodeId,
            image: {
              src: detail.dataUrl,
              alt: detail.alt,
            },
          },
        ]);
        if (!result.ok) {
          reportImageResult({
            ok: false,
            error: result.error || "The node image could not be saved.",
          });
          return;
        }
        selectedId = nodeId;
        editingNodeId = "";
        editingOutline = false;
        movingNodeId = "";
        metaMode = "";
        metaNodeId = "";
        metaError = "";
        const applied = commitTree(result.tree);
        reportImageResult({
          ok: applied,
          nodeId,
          error: applied ? "" : "The mind map is no longer open.",
        });
      };
      document.addEventListener(
        "xy-mind-map-image-loaded",
        onImageLoaded,
      );

      const requestNodeImage = (nodeId) => {
        if (!nodeId || !findNode(nodeId)) return;
        imageRequestId =
          "mmg-" +
          Date.now().toString(36) +
          "-" +
          Math.random().toString(36).slice(2, 8);
        imageNodeId = nodeId;
        dom.dispatchEvent(
          new CustomEvent("xy-mind-map-image-request", {
            bubbles: true,
            detail: { requestId: imageRequestId, nodeId },
          }),
        );
      };

      const focusNodeInput = () => {
        setTimeout(() => {
          const input = dom.querySelector(".sm-node-input");
          input?.focus();
          input?.select?.();
        }, 0);
      };

      const openMapAi = (detail) => {
        dom.dispatchEvent(
          new CustomEvent("xy-mind-map-ai", {
            bubbles: true,
            detail: {
              blockId: node.attrs.blockId || "",
              ...detail,
            },
          }),
        );
      };

      const dispatchMapExport = (format) => {
        const payload = mindMapExport(currentTree, format);
        if (!payload) return;
        dom.dispatchEvent(
          new CustomEvent("xy-mind-map-export", {
            bubbles: true,
            detail: {
              ...payload,
              blockId: node.attrs.blockId || "",
            },
          }),
        );
      };

      const dispatchRasterExport = async (format) => {
        const payload = mindMapExport(currentTree, "svg");
        if (!payload) return;
        try {
          const dimensions = payload.content.match(
            /<svg[^>]*\bwidth="(\d+)"[^>]*\bheight="(\d+)"/,
          );
          const width = Number(dimensions?.[1]) || 640;
          const height = Number(dimensions?.[2]) || 480;
          const scale = Math.max(
            1,
            Math.min(3, 1800 / Math.max(1, width)),
          );
          const canvas = document.createElement("canvas");
          canvas.width = Math.max(1, Math.round(width * scale));
          canvas.height = Math.max(1, Math.round(height * scale));
          const context = canvas.getContext("2d");
          if (!context) throw new Error("Canvas is unavailable.");
          const image = new window.Image();
          await new Promise((resolve, reject) => {
            image.onload = resolve;
            image.onerror = () => reject(new Error("SVG could not load."));
            image.src =
              "data:image/svg+xml;charset=utf-8," +
              encodeURIComponent(payload.content);
          });
          context.drawImage(
            image,
            0,
            0,
            canvas.width,
            canvas.height,
          );
          const dataUrl = canvas.toDataURL("image/png");
          const pdf = format === "pdf";
          dom.dispatchEvent(
            new CustomEvent("xy-mind-map-raster-export", {
              bubbles: true,
              detail: {
                format,
                blockId: node.attrs.blockId || "",
                fileName: payload.fileName.replace(
                  /\.svg$/,
                  pdf ? ".pdf" : ".png",
                ),
                mimeType: pdf ? "application/pdf" : "image/png",
                dataUrl,
              },
            }),
          );
        } catch (error) {
          dom.dispatchEvent(
            new CustomEvent("xy-mind-map-raster-export", {
              bubbles: true,
              detail: {
                format,
                error:
                  error?.message || "Image export could not be prepared.",
              },
            }),
          );
        }
      };

      const commitNodeEdit = (id, text) => {
        const nodeValue = findNode(id);
        if (!nodeValue) {
          editingNodeId = "";
          render();
          return;
        }
        const clean = String(text || "").trim();
        editingNodeId = "";
        if (!clean || clean === nodeValue.text) {
          render();
          return;
        }
        const result = applyMindMapOperations(currentTree, [
          { action: "rename", nodeId: id, text: clean },
        ]);
        if (!result.ok) {
          render();
          return;
        }
        commitTree(result.tree);
      };

      const addChild = (parentId) => {
        const result = applyMindMapOperations(currentTree, [
          { action: "insert", parentId, text: "新主题" },
        ]);
        if (!result.ok) return;
        selectedId = result.changes[0].nodeId;
        editingNodeId = selectedId;
        editingOutline = false;
        commitTree(result.tree);
        focusNodeInput();
      };

      const addSibling = (id) => {
        const info = parentInfo(id);
        if (!info) return;
        const result = applyMindMapOperations(currentTree, [
          {
            action: "insert",
            parentId: info.parent.id,
            index: info.index + 1,
            text: "新主题",
          },
        ]);
        if (!result.ok) return;
        selectedId = result.changes[0].nodeId;
        editingNodeId = selectedId;
        editingOutline = false;
        commitTree(result.tree);
        focusNodeInput();
      };

      const deleteSelected = () => {
        if (selectedId === "root") return;
        const result = applyMindMapOperations(currentTree, [
          { action: "delete", nodeId: selectedId },
        ]);
        if (!result.ok) return;
        selectedId = result.changes[0].parentId;
        editingNodeId = "";
        editingOutline = false;
        commitTree(result.tree);
      };

      const toggleTask = (id) => {
        const value = findNode(id);
        if (!value || value.task !== true) return;
        const result = applyMindMapOperations(currentTree, [
          {
            action: "set_task",
            nodeId: id,
            task: true,
            done: value.done !== true,
          },
        ]);
        if (!result.ok) return;
        editingNodeId = "";
        movingNodeId = "";
        commitTree(result.tree);
      };

      const toggleCollapse = (id) => {
        const value = findNode(id);
        if (!value || value.children.length === 0) return;
        const result = applyMindMapOperations(currentTree, [
          { action: "collapse", nodeId: id },
        ]);
        if (!result.ok) return;
        if (
          result.changes[0].collapsed &&
          value.id !== selectedId &&
          subtreeContains(value, selectedId)
        ) {
          selectedId = id;
          editingNodeId = "";
        }
        movingNodeId = "";
        commitTree(result.tree);
      };

      const moveNodeToParent = (nodeId, parentId) => {
        if (!nodeId || !parentId || nodeId === parentId) return;
        const result = applyMindMapOperations(currentTree, [
          { action: "move", nodeId, parentId },
        ]);
        if (!result.ok) return;
        selectedId = nodeId;
        editingNodeId = "";
        editingOutline = false;
        movingNodeId = "";
        commitTree(result.tree);
      };

      const reorderSelected = (delta) => {
        if (selectedId === "root") return;
        const info = parentInfo(selectedId);
        if (!info) return;
        const targetIndex = info.index + delta;
        if (targetIndex < 0 || targetIndex >= info.parent.children.length) {
          return;
        }
        const result = applyMindMapOperations(currentTree, [
          {
            action: "move",
            nodeId: selectedId,
            parentId: info.parent.id,
            index: targetIndex,
          },
        ]);
        if (!result.ok) return;
        movingNodeId = "";
        editingNodeId = "";
        commitTree(result.tree);
      };

      const applyZoom = (value) => {
        zoom = Math.max(
          0.55,
          Math.min(1.4, Math.round(value * 100) / 100),
        );
        const inner = dom.querySelector(".sm-inner");
        if (inner) inner.style.zoom = String(zoom);
        const readout = dom.querySelector(".sm-zoom-value");
        if (readout) readout.textContent = Math.round(zoom * 100) + "%";
      };

      const fitZoom = () => {
        const inner = dom.querySelector(".sm-inner");
        if (!inner) return;
        inner.style.zoom = "1";
        const contentWidth =
          inner.scrollWidth || inner.getBoundingClientRect().width;
        const available = Math.max(120, dom.clientWidth - 20);
        zoom = Math.max(
          0.55,
          Math.min(1, available / Math.max(1, contentWidth)),
        );
        applyZoom(zoom);
        dom.scrollLeft = 0;
      };

      const dockButton = (label, className, handler) => {
        const button = document.createElement("button");
        button.type = "button";
        button.className = className || "";
        button.textContent = label;
        button.onclick = (event) => {
          event.preventDefault();
          event.stopPropagation();
          handler();
        };
        return button;
      };

      const render = () => {
        dom.innerHTML = "";
        const displayTree = reviewPreview?.tree || currentTree;
        dom.classList.toggle("sm-review-preview", !!reviewPreview);
        if (node.attrs.blockId) {
          dom.setAttribute("data-block-id", node.attrs.blockId);
        }
        dom.setAttribute(
          "data-mind-map-tree",
          encodeMindMapTree(currentTree),
        );
        const rendered = DOMSerializer.renderSpec(
          document,
          mindMapDomSpec(displayTree),
        );
        dom.appendChild(rendered.dom);
        const inner = dom.querySelector(".sm-inner");
        if (inner) inner.style.zoom = String(zoom);
        const zoomBar = document.createElement("div");
        zoomBar.className = "sm-zoom";
        zoomBar.appendChild(
          dockButton("−", "sm-zoom-button", () => {
            applyZoom(zoom - 0.1);
          }),
        );
        const zoomValue = document.createElement("span");
        zoomValue.className = "sm-zoom-value";
        zoomValue.textContent = Math.round(zoom * 100) + "%";
        zoomBar.appendChild(zoomValue);
        zoomBar.appendChild(
          dockButton("+", "sm-zoom-button", () => {
            applyZoom(zoom + 0.1);
          }),
        );
        zoomBar.appendChild(
          dockButton("Fit", "sm-zoom-button", fitZoom),
        );
        dom.appendChild(zoomBar);
        dom.querySelectorAll(".sm-node").forEach((element) => {
          const nodeId = element.getAttribute("data-node-id");
          element.classList.toggle(
            "sm-selected",
            nodeId === selectedId,
          );
          element.classList.toggle(
            "sm-moving",
            nodeId === movingNodeId,
          );
        });
        if (editingNodeId) {
          const target = Array.from(
            dom.querySelectorAll(".sm-node"),
          ).find(
            (element) =>
              element.getAttribute("data-node-id") === editingNodeId,
          );
          const label = target?.querySelector(
            ":scope > .sm-label-wrap > .sm-label",
          );
          const value = findNode(editingNodeId);
          if (label && value) {
            const input = document.createElement("input");
            input.type = "text";
            input.className = "sm-node-input";
            input.value = value.text;
            input.setAttribute("aria-label", "Edit topic");
            input.addEventListener("click", (event) => {
              event.stopPropagation();
            });
            input.addEventListener("keydown", (event) => {
              if (event.key === "Enter") {
                event.preventDefault();
                event.stopPropagation();
                commitNodeEdit(editingNodeId, input.value);
              } else if (event.key === "Escape") {
                event.preventDefault();
                event.stopPropagation();
                editingNodeId = "";
                render();
              }
            });
            label.replaceWith(input);
          }
        }
        if (
          currentTree.root.children.length === 0 &&
          !editingNodeId &&
          !editingOutline &&
          !movingNodeId
        ) {
          const templates = document.createElement("div");
          templates.className = "sm-templates";
          const label = document.createElement("div");
          label.className = "sm-templates-label";
          label.textContent = "Templates";
          const track = document.createElement("div");
          track.className = "sm-template-track";
          const aiCard = document.createElement("button");
          aiCard.type = "button";
          aiCard.className = "sm-template-card sm-ai-card";
          const aiName = document.createElement("strong");
          aiName.textContent = "AI map";
          const aiPreview = document.createElement("small");
          aiPreview.textContent = "Ying 根据本帖生成分支";
          aiCard.appendChild(aiName);
          aiCard.appendChild(aiPreview);
          aiCard.onclick = (event) => {
            event.preventDefault();
            event.stopPropagation();
            openMapAi({ action: "generate" });
          };
          track.appendChild(aiCard);
          mindMapTemplates().forEach((template) => {
            const button = document.createElement("button");
            button.type = "button";
            button.className = "sm-template-card";
            button.setAttribute("data-mind-map-template", template.id);
            const name = document.createElement("strong");
            name.textContent = template.name;
            const preview = document.createElement("small");
            preview.textContent = applyMindMapTemplate(
              defaultMindMap(),
              template.id,
            ).root.children
              .slice(0, 3)
              .map((child) => child.text)
              .join(" · ");
            button.appendChild(name);
            button.appendChild(preview);
            button.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              const next = applyMindMapTemplate(
                currentTree,
                template.id,
              );
              selectedId = "root";
              editingNodeId = "";
              editingOutline = false;
              movingNodeId = "";
              commitTree(next);
            };
            track.appendChild(button);
          });
          templates.appendChild(label);
          templates.appendChild(track);
          dom.appendChild(templates);
        }
        const dock = document.createElement("div");
        dock.className = "sm-dock";
        dock.setAttribute("role", "toolbar");
        dock.setAttribute("aria-label", "Mind map actions");
        const selectedNode = findNode(selectedId);
        if (movingNodeId) {
          const hint = document.createElement("span");
          hint.className = "sm-hint";
          hint.textContent = "Tap a new parent topic";
          dock.appendChild(hint);
          dock.appendChild(
            dockButton("Cancel", "", () => {
              movingNodeId = "";
              render();
            }),
          );
        } else if (editingNodeId) {
          dock.appendChild(
            dockButton("Done", "sm-primary", () => {
              const input = dom.querySelector(".sm-node-input");
              commitNodeEdit(editingNodeId, input?.value || "");
            }),
          );
        } else {
          dock.appendChild(
            dockButton("＋ Subtopic", "", () => addChild(selectedId)),
          );
          if (selectedId !== "root") {
            dock.appendChild(
              dockButton("＋ Sibling", "", () => addSibling(selectedId)),
            );
          }
          dock.appendChild(
            dockButton("Edit", "", () => {
              editingNodeId = selectedId;
              editingOutline = false;
              metaMode = "";
              metaNodeId = "";
              exportOpen = false;
              render();
              focusNodeInput();
            }),
          );
          if (selectedNode) {
            dock.appendChild(
              dockButton(
                selectedNode.note ? "Note •" : "Note",
                "",
                () => {
                  metaMode = "note";
                  metaNodeId = selectedId;
                  metaError = "";
                  exportOpen = false;
                  editingOutline = false;
                  editingNodeId = "";
                  render();
                  setTimeout(() => {
                    dom.querySelector(".sm-meta-input")?.focus();
                  }, 0);
                },
              ),
            );
            dock.appendChild(
              dockButton(
                selectedNode.href ? "Link •" : "Link",
                "",
                () => {
                  metaMode = "link";
                  metaNodeId = selectedId;
                  metaError = "";
                  exportOpen = false;
                  editingOutline = false;
                  editingNodeId = "";
                  render();
                  setTimeout(() => {
                    dom.querySelector(".sm-meta-input")?.focus();
                  }, 0);
                },
              ),
            );
            dock.appendChild(
              dockButton(
                selectedNode.image ? "Image •" : "Image",
                "",
                () => {
                  metaMode = selectedNode.image ? "image" : "";
                  metaNodeId = selectedNode.image ? selectedId : "";
                  metaError = "";
                  exportOpen = false;
                  editingOutline = false;
                  editingNodeId = "";
                  render();
                  if (!selectedNode.image) {
                    requestNodeImage(selectedId);
                  }
                },
              ),
            );
            dock.appendChild(
              dockButton(
                selectedNode.task ? "Untask" : "Task",
                "",
                () => {
                  const result = applyMindMapOperations(currentTree, [
                    {
                      action: "set_task",
                      nodeId: selectedId,
                      task: selectedNode.task !== true,
                    },
                  ]);
                  if (!result.ok) return;
                  metaMode = "";
                  metaNodeId = "";
                  commitTree(result.tree);
                },
              ),
            );
            dock.appendChild(
              dockButton(
                selectedNode.tone ||
                  selectedNode.branchTone ||
                  selectedNode.emphasis === true
                  ? "Color •"
                  : "Color",
                "",
                () => {
                  metaMode = "style";
                  metaNodeId = selectedId;
                  metaError = "";
                  exportOpen = false;
                  editingOutline = false;
                  editingNodeId = "";
                  render();
                },
              ),
            );
            dock.appendChild(
              dockButton(
                selectedNode.labels?.length ? "Tags •" : "Tags",
                "",
                () => {
                  metaMode = "labels";
                  metaNodeId = selectedId;
                  metaError = "";
                  exportOpen = false;
                  editingOutline = false;
                  editingNodeId = "";
                  render();
                  setTimeout(() => {
                    dom.querySelector(".sm-meta-input")?.focus();
                  }, 0);
                },
              ),
            );
            dock.appendChild(
              dockButton(
                Number.isInteger(selectedNode.progress)
                  ? "Progress •"
                  : "Progress",
                "",
                () => {
                  metaMode = "progress";
                  metaNodeId = selectedId;
                  metaError = "";
                  exportOpen = false;
                  editingOutline = false;
                  editingNodeId = "";
                  render();
                },
              ),
            );
          }
        }
        if (!movingNodeId && !editingNodeId) {
          if (selectedId !== "root") {
            const info = parentInfo(selectedId);
            if (info && info.parent.children.length > 1) {
              dock.appendChild(
                dockButton("↑", "", () => reorderSelected(-1)),
              );
              dock.appendChild(
                dockButton("↓", "", () => reorderSelected(1)),
              );
            }
          }
          if (selectedNode?.children?.length) {
            dock.appendChild(
              dockButton(
                selectedNode.collapsed ? "Expand" : "Collapse",
                "",
                () => toggleCollapse(selectedId),
              ),
            );
          }
          dock.appendChild(
            dockButton(
              editingOutline ? "Close outline" : "Outline",
              "",
              () => {
                editingOutline = !editingOutline;
                editingNodeId = "";
                metaMode = "";
                metaNodeId = "";
                metaError = "";
                exportOpen = false;
                render();
                if (editingOutline) {
                  setTimeout(() => {
                    dom.querySelector(".sm-outline")?.focus();
                  }, 0);
                }
              },
            ),
          );
          if (selectedId !== "root") {
            dock.appendChild(
              dockButton("Move", "", () => {
                movingNodeId = selectedId;
                editingNodeId = "";
                editingOutline = false;
                render();
              }),
            );
          }
          if (
            selectedNode &&
            currentTree.root.children.length > 0
          ) {
            dock.appendChild(
              dockButton(
                selectedId === "root"
                  ? "AI Summary"
                  : "AI Expand",
                "sm-ai-action",
                () => {
                  if (selectedId === "root") {
                    reviewData = mindMapReview(currentTree);
                    reviewPreview = null;
                    metaMode = "review";
                    metaNodeId = "root";
                    metaError = "";
                    exportOpen = false;
                    editingOutline = false;
                    editingNodeId = "";
                    render();
                  } else {
                    openMapAi({
                      action: "expand",
                      nodeId: selectedId,
                      text: selectedNode.text,
                    });
                  }
                },
              ),
            );
          }
          dock.appendChild(
            dockButton(
              currentTree.root.layout ? "Layout •" : "Layout",
              "",
              () => {
                metaMode = metaMode === "layout" ? "" : "layout";
                metaNodeId = selectedId;
                metaError = "";
                exportOpen = false;
                editingOutline = false;
                editingNodeId = "";
                render();
              },
            ),
          );
          dock.appendChild(
            dockButton(
              exportOpen ? "Close export" : "Export",
              "",
              () => {
                exportOpen = !exportOpen;
                editingOutline = false;
                metaMode = "";
                metaNodeId = "";
                metaError = "";
                render();
              },
            ),
          );
          dock.appendChild(
            dockButton(
              document.fullscreenElement === dom
                ? "Exit full screen"
                : "Full screen",
              "",
              () => {
                void toggleFullscreen();
              },
            ),
          );
        }
        if (!movingNodeId && !editingNodeId && selectedId !== "root") {
          dock.appendChild(
            dockButton("Delete", "sm-danger", deleteSelected),
          );
        }
        dom.appendChild(dock);
        if (metaMode === "image" && metaNodeId) {
          const imageNode = findNode(metaNodeId);
          if (imageNode?.image) {
            const panel = document.createElement("div");
            panel.className = "sm-editor sm-image-editor";
            const preview = document.createElement("img");
            preview.className = "sm-image-preview";
            preview.src = imageNode.image.src;
            preview.alt = imageNode.image.alt;
            preview.width = 52;
            preview.height = 52;
            const actions = document.createElement("div");
            actions.className = "sm-editor-actions";
            const choose = document.createElement("button");
            choose.type = "button";
            choose.className = "sm-apply";
            choose.textContent = "Change photo";
            choose.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              requestNodeImage(metaNodeId);
            };
            const remove = document.createElement("button");
            remove.type = "button";
            remove.className = "sm-cancel sm-image-remove";
            remove.textContent = "Remove";
            remove.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              const result = applyMindMapOperations(currentTree, [
                {
                  action: "set_image",
                  nodeId: metaNodeId,
                  image: "",
                },
              ]);
              if (!result.ok) return;
              metaMode = "";
              metaNodeId = "";
              metaError = "";
              commitTree(result.tree);
            };
            const cancel = document.createElement("button");
            cancel.type = "button";
            cancel.className = "sm-cancel";
            cancel.textContent = "Cancel";
            cancel.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              metaMode = "";
              metaNodeId = "";
              render();
            };
            panel.addEventListener("keydown", (event) => {
              if (event.key === "Escape") {
                event.preventDefault();
                event.stopPropagation();
                metaMode = "";
                metaNodeId = "";
                render();
              }
            });
            actions.appendChild(choose);
            actions.appendChild(remove);
            actions.appendChild(cancel);
            panel.appendChild(preview);
            panel.appendChild(actions);
            dom.appendChild(panel);
          }
        }
        if (metaMode === "style" && metaNodeId) {
          const styleNode = findNode(metaNodeId);
          if (styleNode) {
            const panel = document.createElement("div");
            panel.className = "sm-editor sm-style-editor";
            const commitStyle = (patch) => {
              const result = applyMindMapOperations(currentTree, [
                {
                  action: "set_style",
                  nodeId: metaNodeId,
                  ...patch,
                },
              ]);
              if (!result.ok) return;
              commitTree(result.tree, true);
            };
            const addToneRow = (label, field, current) => {
              const row = document.createElement("div");
              row.className = "sm-style-row";
              const name = document.createElement("span");
              name.className = "sm-style-label";
              name.textContent = label;
              const swatches = document.createElement("div");
              swatches.className = "sm-tone-swatches";
              ["", ...MIND_MAP_TONES].forEach((tone) => {
                const button = document.createElement("button");
                button.type = "button";
                button.className =
                  "sm-tone-button" +
                  (tone ? " sm-tone-" + tone : " sm-tone-none") +
                  (current === tone ? " sm-active" : "");
                button.dataset.tone = tone;
                button.setAttribute("aria-pressed", String(current === tone));
                button.setAttribute(
                  "aria-label",
                  (tone || "Default") + " " + field,
                );
                button.onclick = (event) => {
                  event.preventDefault();
                  event.stopPropagation();
                  commitStyle({ [field]: tone });
                };
                swatches.appendChild(button);
              });
              row.appendChild(name);
              row.appendChild(swatches);
              panel.appendChild(row);
            };
            addToneRow("Topic", "tone", styleNode.tone || "");
            addToneRow(
              "Branch",
              "branchTone",
              styleNode.branchTone || "",
            );
            const actions = document.createElement("div");
            actions.className = "sm-editor-actions";
            const emphasis = document.createElement("button");
            emphasis.type = "button";
            emphasis.className =
              styleNode.emphasis === true ? "sm-apply" : "sm-cancel";
            emphasis.textContent = "Strong";
            emphasis.setAttribute(
              "aria-pressed",
              String(styleNode.emphasis === true),
            );
            emphasis.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              commitStyle({
                emphasis: styleNode.emphasis !== true,
              });
            };
            const reset = document.createElement("button");
            reset.type = "button";
            reset.className = "sm-cancel";
            reset.textContent = "Reset";
            reset.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              commitStyle({
                tone: "",
                branchTone: "",
                emphasis: false,
              });
            };
            const done = document.createElement("button");
            done.type = "button";
            done.className = "sm-apply";
            done.textContent = "Done";
            done.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              metaMode = "";
              metaNodeId = "";
              render();
            };
            panel.addEventListener("keydown", (event) => {
              if (event.key === "Escape") {
                event.preventDefault();
                event.stopPropagation();
                metaMode = "";
                metaNodeId = "";
                render();
              }
            });
            actions.appendChild(emphasis);
            actions.appendChild(reset);
            actions.appendChild(done);
            panel.appendChild(actions);
            dom.appendChild(panel);
          }
        }
        if (metaMode === "layout") {
          const panel = document.createElement("div");
          panel.className = "sm-editor sm-layout-editor";
          const currentLayout = currentTree.root.layout || "right";
          const options = document.createElement("div");
          options.className = "sm-layout-options";
          MIND_MAP_LAYOUTS.forEach((layout) => {
            const button = document.createElement("button");
            button.type = "button";
            button.className =
              "sm-layout-option" +
              (currentLayout === layout.id ? " sm-active" : "");
            button.dataset.layout = layout.id;
            button.textContent = layout.label;
            button.setAttribute(
              "aria-pressed",
              String(currentLayout === layout.id),
            );
            button.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              const result = applyMindMapOperations(currentTree, [
                { action: "set_layout", layout: layout.id },
              ]);
              if (!result.ok) return;
              commitTree(result.tree, true);
            };
            options.appendChild(button);
          });
          panel.addEventListener("keydown", (event) => {
            if (event.key === "Escape") {
              event.preventDefault();
              event.stopPropagation();
              metaMode = "";
              metaNodeId = "";
              render();
            }
          });
          panel.appendChild(options);
          dom.appendChild(panel);
        }
        if (metaMode === "review" && reviewData) {
          const panel = document.createElement("div");
          panel.className = "sm-editor sm-review-panel";
          const header = document.createElement("div");
          header.className = "sm-review-header";
          const title = document.createElement("strong");
          title.textContent = "Ying review";
          const source = document.createElement("span");
          source.textContent = reviewData.source;
          header.appendChild(title);
          header.appendChild(source);
          const summary = document.createElement("p");
          summary.className = "sm-review-summary";
          summary.textContent = reviewData.summary;
          panel.appendChild(header);
          panel.appendChild(summary);
          const findings = document.createElement("div");
          findings.className = "sm-review-findings";
          reviewData.findings.forEach((finding) => {
            const item = document.createElement("span");
            item.dataset.kind = finding.kind;
            item.textContent = finding.text;
            findings.appendChild(item);
          });
          panel.appendChild(findings);
          const applyProposal = (proposal) => {
            const result = applyMindMapOperations(currentTree, [
              ...proposal.operations,
            ]);
            if (!result.ok) return;
            reviewData = null;
            reviewPreview = null;
            metaMode = "";
            metaNodeId = "";
            metaError = "";
            commitTree(result.tree);
            dom.dispatchEvent(
              new CustomEvent("xy-mind-map-review-result", {
                bubbles: true,
                detail: { ok: true, title: proposal.title },
              }),
            );
          };
          if (reviewPreview) {
            const confirm = document.createElement("div");
            confirm.className = "sm-review-confirm";
            const label = document.createElement("strong");
            label.textContent = "Preview · " + reviewPreview.title;
            const apply = document.createElement("button");
            apply.type = "button";
            apply.className = "sm-apply";
            apply.textContent = "Apply";
            apply.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              applyProposal(reviewPreview);
            };
            const cancel = document.createElement("button");
            cancel.type = "button";
            cancel.className = "sm-cancel";
            cancel.textContent = "Cancel";
            cancel.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              reviewPreview = null;
              render();
              setTimeout(fitZoom, 0);
            };
            confirm.appendChild(label);
            confirm.appendChild(apply);
            confirm.appendChild(cancel);
            panel.appendChild(confirm);
          } else if (reviewData.proposals.length) {
            const proposalList = document.createElement("div");
            proposalList.className = "sm-review-proposals";
            reviewData.proposals.forEach((proposal) => {
              const row = document.createElement("div");
              row.className = "sm-review-proposal";
              row.dataset.proposal = proposal.id;
              const copy = document.createElement("div");
              const name = document.createElement("strong");
              name.textContent = proposal.title;
              const detail = document.createElement("span");
              detail.textContent = proposal.detail;
              copy.appendChild(name);
              copy.appendChild(detail);
              const actions = document.createElement("div");
              actions.className = "sm-review-proposal-actions";
              const preview = document.createElement("button");
              preview.type = "button";
              preview.textContent = "Preview";
              preview.onclick = (event) => {
                event.preventDefault();
                event.stopPropagation();
                const result = applyMindMapOperations(currentTree, [
                  ...proposal.operations,
                ]);
                if (!result.ok) return;
                reviewPreview = {
                  ...proposal,
                  tree: result.tree,
                };
                render();
                setTimeout(fitZoom, 0);
              };
              const apply = document.createElement("button");
              apply.type = "button";
              apply.className = "sm-apply";
              apply.textContent = "Apply";
              apply.onclick = (event) => {
                event.preventDefault();
                event.stopPropagation();
                applyProposal(proposal);
              };
              actions.appendChild(preview);
              actions.appendChild(apply);
              row.appendChild(copy);
              row.appendChild(actions);
              proposalList.appendChild(row);
            });
            panel.appendChild(proposalList);
          }
          const footer = document.createElement("div");
          footer.className = "sm-editor-actions";
          const ask = document.createElement("button");
          ask.type = "button";
          ask.className = "sm-apply";
          ask.textContent = "Ask Ying";
          ask.onclick = (event) => {
            event.preventDefault();
            event.stopPropagation();
            const review = reviewData;
            reviewData = null;
            reviewPreview = null;
            metaMode = "";
            metaNodeId = "";
            render();
            openMapAi({
              action: "summarize",
              stats: review.stats,
              findings: review.findings.map((item) => item.text),
            });
          };
          const close = document.createElement("button");
          close.type = "button";
          close.className = "sm-cancel";
          close.textContent = "Close";
          close.onclick = (event) => {
            event.preventDefault();
            event.stopPropagation();
            reviewData = null;
            reviewPreview = null;
            metaMode = "";
            metaNodeId = "";
            render();
            setTimeout(fitZoom, 0);
          };
          footer.appendChild(ask);
          footer.appendChild(close);
          panel.appendChild(footer);
          panel.addEventListener("keydown", (event) => {
            if (event.key === "Escape") {
              event.preventDefault();
              event.stopPropagation();
              reviewData = null;
              reviewPreview = null;
              metaMode = "";
              metaNodeId = "";
              render();
              setTimeout(fitZoom, 0);
            }
          });
          dom.appendChild(panel);
        }
        if (metaMode === "progress" && metaNodeId) {
          const progressNode = findNode(metaNodeId);
          if (progressNode) {
            let pendingProgress = Number.isInteger(progressNode.progress)
              ? progressNode.progress
              : 50;
            const panel = document.createElement("div");
            panel.className = "sm-editor sm-progress-editor";
            const label = document.createElement("span");
            label.className = "sm-progress-label";
            label.textContent = "Progress";
            const slider = document.createElement("input");
            slider.type = "range";
            slider.className = "sm-progress-slider";
            slider.min = "0";
            slider.max = "100";
            slider.step = "5";
            slider.value = String(pendingProgress);
            slider.setAttribute("aria-label", "Topic progress");
            const readout = document.createElement("output");
            readout.className = "sm-progress-readout";
            readout.textContent = pendingProgress + "%";
            slider.oninput = () => {
              pendingProgress = Number(slider.value) || 0;
              readout.textContent = pendingProgress + "%";
            };
            const actions = document.createElement("div");
            actions.className = "sm-editor-actions";
            const apply = document.createElement("button");
            apply.type = "button";
            apply.className = "sm-apply";
            apply.textContent = "Apply";
            const clear = document.createElement("button");
            clear.type = "button";
            clear.className = "sm-cancel";
            clear.textContent = "Clear";
            const cancel = document.createElement("button");
            cancel.type = "button";
            cancel.className = "sm-cancel";
            cancel.textContent = "Cancel";
            const commitProgress = (value) => {
              const result = applyMindMapOperations(currentTree, [
                {
                  action: "set_progress",
                  nodeId: metaNodeId,
                  progress: value,
                },
              ]);
              if (!result.ok) return;
              metaMode = "";
              metaNodeId = "";
              metaError = "";
              commitTree(result.tree);
            };
            apply.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              commitProgress(pendingProgress);
            };
            clear.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              commitProgress("");
            };
            cancel.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              metaMode = "";
              metaNodeId = "";
              render();
            };
            panel.addEventListener("keydown", (event) => {
              if (event.key === "Escape") {
                event.preventDefault();
                event.stopPropagation();
                metaMode = "";
                metaNodeId = "";
                render();
              }
            });
            actions.appendChild(apply);
            actions.appendChild(clear);
            actions.appendChild(cancel);
            panel.appendChild(label);
            panel.appendChild(slider);
            panel.appendChild(readout);
            panel.appendChild(actions);
            dom.appendChild(panel);
          }
        }
        if (
          metaMode &&
          metaNodeId &&
          metaMode !== "image" &&
          metaMode !== "style" &&
          metaMode !== "layout" &&
          metaMode !== "review" &&
          metaMode !== "progress"
        ) {
          const metaNode = findNode(metaNodeId);
          if (metaNode) {
            const panel = document.createElement("div");
            panel.className = "sm-editor sm-meta-editor";
            const input =
              metaMode === "note"
                ? document.createElement("textarea")
                : document.createElement("input");
            if (metaMode === "link") input.type = "url";
            input.className = "sm-meta-input";
            input.value =
              metaMode === "note"
                ? metaNode.note || ""
                : metaMode === "labels"
                  ? (metaNode.labels || []).join(", ")
                  : metaNode.href || "";
            input.placeholder =
              metaMode === "note"
                ? "Note for this topic"
                : metaMode === "labels"
                  ? "e.g. key point, review"
                  : "https://example.com";
            input.setAttribute(
              "aria-label",
              metaMode === "note"
                ? "Topic note"
                : metaMode === "labels"
                  ? "Topic tags"
                  : "Topic link",
            );
            if (metaMode === "note") input.rows = 3;
            const error = document.createElement("p");
            error.className = "sm-meta-error";
            error.textContent = metaError;
            error.hidden = !metaError;
            const actions = document.createElement("div");
            actions.className = "sm-editor-actions";
            const apply = document.createElement("button");
            apply.type = "button";
            apply.className = "sm-apply";
            apply.textContent = "Apply";
            const commitMeta = () => {
              const operation =
                metaMode === "note"
                  ? {
                      action: "set_note",
                      nodeId: metaNodeId,
                      note: input.value,
                    }
                  : metaMode === "labels"
                    ? {
                        action: "set_labels",
                        nodeId: metaNodeId,
                        labels: input.value,
                      }
                    : {
                        action: "set_link",
                        nodeId: metaNodeId,
                        href: input.value,
                      };
              const result = applyMindMapOperations(currentTree, [
                operation,
              ]);
              if (!result.ok) {
                metaError = result.error || "This value could not be saved.";
                error.textContent = metaError;
                error.hidden = false;
                return;
              }
              metaMode = "";
              metaNodeId = "";
              metaError = "";
              commitTree(result.tree);
            };
            apply.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              commitMeta();
            };
            const cancel = document.createElement("button");
            cancel.type = "button";
            cancel.className = "sm-cancel";
            cancel.textContent = "Cancel";
            cancel.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              metaMode = "";
              metaNodeId = "";
              metaError = "";
              render();
            };
            panel.addEventListener("keydown", (event) => {
              if (event.key === "Escape") {
                event.preventDefault();
                event.stopPropagation();
                metaMode = "";
                metaNodeId = "";
                metaError = "";
                render();
              } else if (
                event.key === "Enter" &&
                (metaMode === "link" || metaMode === "labels")
              ) {
                event.preventDefault();
                event.stopPropagation();
                commitMeta();
              }
            });
            actions.appendChild(apply);
            actions.appendChild(cancel);
            panel.appendChild(input);
            panel.appendChild(error);
            panel.appendChild(actions);
            dom.appendChild(panel);
          }
        }
        if (exportOpen) {
          const panel = document.createElement("div");
          panel.className = "sm-editor sm-export-panel";
          const label = document.createElement("div");
          label.className = "sm-export-label";
          label.textContent = "Export mind map";
          const actions = document.createElement("div");
          actions.className = "sm-export-actions";
          [
            ["Copy outline", "outline"],
            ["Markdown", "markdown"],
            ["OPML", "opml"],
            ["FreeMind", "freemind"],
            ["XMind", "xmind"],
            ["SVG image", "svg"],
            ["PNG image", "png"],
            ["PDF", "pdf"],
            ["JSON", "json"],
          ].forEach(([text, format]) => {
            const button = document.createElement("button");
            button.type = "button";
            button.setAttribute("data-mind-map-export", format);
            button.textContent = text;
            button.onclick = (event) => {
              event.preventDefault();
              event.stopPropagation();
              if (format === "png" || format === "pdf") {
                dispatchRasterExport(format);
                exportOpen = false;
                render();
                return;
              }
              dispatchMapExport(format);
              if (format !== "outline") {
                exportOpen = false;
                render();
              }
            };
            actions.appendChild(button);
          });
          const importButton = document.createElement("button");
          importButton.type = "button";
          importButton.className = "sm-import-button";
          importButton.setAttribute("data-mind-map-import", "file");
          importButton.textContent = "Import file";
          importButton.onclick = (event) => {
            event.preventDefault();
            event.stopPropagation();
            requestImport();
          };
          actions.appendChild(importButton);
          panel.appendChild(label);
          panel.appendChild(actions);
          dom.appendChild(panel);
        }
        if (!editingOutline) return;
        if (editingNodeId) return;
        const panel = document.createElement("div");
        panel.className = "sm-editor";
        const title = document.createElement("input");
        title.type = "text";
        title.className = "sm-title-input";
        title.value = currentTree.root.text;
        title.setAttribute("aria-label", "Mind map title");
        const outline = document.createElement("textarea");
        outline.className = "sm-outline";
        outline.value = mindMapOutline(currentTree);
        outline.rows = Math.min(
          9,
          Math.max(4, outline.value.split("\n").length + 1),
        );
        outline.setAttribute("aria-label", "Mind map outline");
        const actions = document.createElement("div");
        actions.className = "sm-editor-actions";
        const apply = document.createElement("button");
        apply.type = "button";
        apply.className = "sm-apply";
        apply.textContent = "Apply";
        const cancel = document.createElement("button");
        cancel.type = "button";
        cancel.className = "sm-cancel";
        cancel.textContent = "Cancel";
        apply.onclick = (event) => {
          event.preventDefault();
          event.stopPropagation();
          const next = mindMapFromOutline(
            title.value,
            outline.value,
          );
          editingOutline = false;
          selectedId = "root";
          editingNodeId = "";
          commitTree(next);
        };
        cancel.onclick = (event) => {
          event.preventDefault();
          event.stopPropagation();
          editingOutline = false;
          render();
        };
        panel.addEventListener("keydown", (event) => {
          if (event.key === "Escape") {
            event.preventDefault();
            event.stopPropagation();
            editingOutline = false;
            render();
          }
        });
        actions.appendChild(apply);
        actions.appendChild(cancel);
        panel.appendChild(title);
        panel.appendChild(outline);
        panel.appendChild(actions);
        dom.appendChild(panel);
      };

      const mapPointers = new Map();
      let pinchStart = null;
      let panStart = null;
      let suppressMapClickUntil = 0;
      let dragCandidate = null;
      let dragState = null;
      let dragGhost = null;
      let dragTimer = 0;
      const pointerDistance = (first, second) =>
        Math.hypot(second.x - first.x, second.y - first.y);
      const nodeElement = (id) =>
        Array.from(dom.querySelectorAll(".sm-node")).find(
          (element) => element.getAttribute("data-node-id") === id,
        ) || null;
      const clearDropMarks = () => {
        dom.querySelectorAll(
          ".sm-drop-before,.sm-drop-after,.sm-drop-into,.sm-dragging",
        ).forEach((element) => {
          element.classList.remove(
            "sm-drop-before",
            "sm-drop-after",
            "sm-drop-into",
            "sm-dragging",
          );
        });
      };
      const cleanupNodeDrag = () => {
        if (dragTimer) {
          clearTimeout(dragTimer);
          dragTimer = 0;
        }
        dragCandidate = null;
        dragState = null;
        if (dragGhost) {
          dragGhost.remove();
          dragGhost = null;
        }
        clearDropMarks();
        dom.classList.remove("sm-node-dragging");
      };
      const beginNodeDrag = (candidate) => {
        if (!candidate || dragState) return;
        const source = findNode(candidate.nodeId);
        if (!source || candidate.nodeId === "root") return;
        dragCandidate = null;
        dragTimer = 0;
        dragState = {
          pointerId: candidate.pointerId,
          nodeId: candidate.nodeId,
          targetId: "",
          mode: "",
        };
        dom.classList.add("sm-node-dragging");
        nodeElement(candidate.nodeId)?.classList.add("sm-dragging");
        dragGhost = document.createElement("div");
        dragGhost.className = "sm-drag-ghost";
        dragGhost.textContent = source.text;
        dragGhost.dataset.mode = "move";
        document.body.appendChild(dragGhost);
        suppressMapClickUntil = Date.now() + 350;
      };
      const moveNodeDrag = (event) => {
        if (!dragState || dragState.pointerId !== event.pointerId) return;
        if (dragGhost) {
          dragGhost.style.left = event.clientX + 12 + "px";
          dragGhost.style.top = event.clientY - 18 + "px";
        }
        const source = findNode(dragState.nodeId);
        const hit = document
          .elementFromPoint(event.clientX, event.clientY)
          ?.closest?.(".sm-node");
        let targetId = "";
        let mode = "";
        if (hit && dom.contains(hit) && source) {
          const candidateId = hit.getAttribute("data-node-id") || "";
          if (
            candidateId &&
            candidateId !== source.id &&
            !subtreeContains(source, candidateId)
          ) {
            targetId = candidateId;
            if (candidateId === "root" || !parentInfo(candidateId)) {
              mode = "into";
            } else {
              const label =
                hit.querySelector(
                  ":scope>.sm-label-wrap>.sm-label",
                ) || hit;
              const rect = label.getBoundingClientRect();
              const relative =
                (event.clientX - rect.left) /
                Math.max(1, rect.width);
              mode =
                relative < 0.24
                  ? "before"
                  : relative > 0.76
                    ? "after"
                    : "into";
            }
          }
        }
        clearDropMarks();
        nodeElement(dragState.nodeId)?.classList.add("sm-dragging");
        if (targetId) {
          nodeElement(targetId)?.classList.add("sm-drop-" + mode);
        }
        dragState.targetId = targetId;
        dragState.mode = mode;
        if (dragGhost) {
          const target = targetId ? findNode(targetId) : null;
          const verb =
            mode === "before"
              ? "Before"
              : mode === "after"
                ? "After"
                : mode === "into"
                  ? "Into"
                  : "";
          dragGhost.textContent = target
            ? verb + " · " + target.text
            : source?.text || dragGhost.textContent;
          dragGhost.dataset.mode = mode || "move";
        }
        suppressMapClickUntil = Date.now() + 350;
        event.preventDefault();
      };
      const finishNodeDrag = (event) => {
        if (!dragState || dragState.pointerId !== event.pointerId) {
          return false;
        }
        const { nodeId, targetId, mode } = dragState;
        let parentId = "";
        let index = 0;
        if (targetId && mode === "into") {
          const target = findNode(targetId);
          if (target) {
            parentId = target.id;
            index = target.children.length;
          }
        } else if (targetId && (mode === "before" || mode === "after")) {
          const targetInfo = parentInfo(targetId);
          if (targetInfo) {
            parentId = targetInfo.parent.id;
            index = targetInfo.index + (mode === "after" ? 1 : 0);
            const sourceInfo = parentInfo(nodeId);
            if (
              sourceInfo &&
              sourceInfo.parent.id === parentId &&
              sourceInfo.index < index
            ) {
              index -= 1;
            }
          }
        }
        let changed = false;
        if (parentId) {
          const result = applyMindMapOperations(currentTree, [
            { action: "move", nodeId, parentId, index },
          ]);
          if (result.ok) {
            selectedId = nodeId;
            editingNodeId = "";
            editingOutline = false;
            movingNodeId = "";
            metaMode = "";
            metaNodeId = "";
            cleanupNodeDrag();
            changed = commitTree(result.tree);
          }
        }
        cleanupNodeDrag();
        suppressMapClickUntil = Date.now() + 350;
        return changed;
      };
      const reportFullscreen = (detail) => {
        dom.dispatchEvent(
          new CustomEvent("xy-mind-map-fullscreen-result", {
            bubbles: true,
            detail,
          }),
        );
      };
      const onFullscreenChange = () => {
        const active = document.fullscreenElement === dom;
        dom.classList.toggle("sm-fullscreen", active);
        render();
        setTimeout(() => {
          if (dom.isConnected) fitZoom();
        }, 80);
      };
      const toggleFullscreen = async () => {
        try {
          if (document.fullscreenElement === dom) {
            await document.exitFullscreen();
            return;
          }
          if (typeof dom.requestFullscreen !== "function") {
            throw new Error("Full screen is unavailable on this device.");
          }
          await dom.requestFullscreen();
        } catch (error) {
          reportFullscreen({
            ok: false,
            error: error?.message || "Full screen is unavailable.",
          });
        }
      };
      document.addEventListener(
        "fullscreenchange",
        onFullscreenChange,
      );
      dom.addEventListener("pointerdown", (event) => {
        if (event.pointerType !== "touch") return;
        if (reviewPreview) return;
        if (
          !event.target?.closest?.(".sm-inner") ||
          event.target.closest("button,input,textarea")
        ) {
          return;
        }
        mapPointers.set(event.pointerId, {
          x: event.clientX,
          y: event.clientY,
        });
        const nodeTarget = event.target.closest(".sm-node");
        const nodeId = nodeTarget?.getAttribute("data-node-id") || "";
        if (nodeId && nodeId !== "root" && mapPointers.size === 1) {
          dragCandidate = {
            pointerId: event.pointerId,
            nodeId,
            startX: event.clientX,
            startY: event.clientY,
          };
          if (dragTimer) clearTimeout(dragTimer);
          dragTimer = setTimeout(() => {
            if (
              dragCandidate?.pointerId === event.pointerId &&
              !dragState
            ) {
              beginNodeDrag(dragCandidate);
            }
          }, 320);
        }
        if (mapPointers.size === 1) {
          panStart = {
            id: event.pointerId,
            x: event.clientX,
            y: event.clientY,
            scrollLeft: dom.scrollLeft,
            moved: false,
          };
          pinchStart = null;
        } else if (mapPointers.size === 2) {
          if (dragTimer) {
            clearTimeout(dragTimer);
            dragTimer = 0;
          }
          dragCandidate = null;
          const points = [...mapPointers.values()];
          pinchStart = {
            distance: Math.max(1, pointerDistance(points[0], points[1])),
            zoom,
          };
          panStart = null;
          suppressMapClickUntil = Date.now() + 350;
        }
      });
      const moveMapPointer = (event) => {
        if (!mapPointers.has(event.pointerId)) return;
        mapPointers.set(event.pointerId, {
          x: event.clientX,
          y: event.clientY,
        });
        if (dragState?.pointerId === event.pointerId) {
          moveNodeDrag(event);
          return;
        }
        if (dragCandidate?.pointerId === event.pointerId) {
          const moved = Math.hypot(
            event.clientX - dragCandidate.startX,
            event.clientY - dragCandidate.startY,
          );
          if (moved > 7) {
            if (dragTimer) clearTimeout(dragTimer);
            dragTimer = 0;
            dragCandidate = null;
          }
        }
        if (mapPointers.size >= 2 && pinchStart) {
          const points = [...mapPointers.values()];
          const nextZoom = Math.max(
            0.55,
            Math.min(
              1.4,
              pinchStart.zoom *
                (pointerDistance(points[0], points[1]) /
                  pinchStart.distance),
            ),
          );
          if (Math.abs(nextZoom - zoom) >= 0.005) {
            const inner = dom.querySelector(".sm-inner");
            const midpointX = (points[0].x + points[1].x) / 2;
            const previousZoom = zoom;
            const anchorX = inner
              ? (midpointX - inner.getBoundingClientRect().left) /
                previousZoom
              : 0;
            applyZoom(nextZoom);
            if (inner) {
              dom.scrollLeft +=
                inner.getBoundingClientRect().left +
                anchorX * zoom -
                midpointX;
            }
          }
          suppressMapClickUntil = Date.now() + 350;
          event.preventDefault();
          return;
        }
        if (
          panStart &&
          panStart.id === event.pointerId &&
          mapPointers.size === 1
        ) {
          const dx = event.clientX - panStart.x;
          const dy = event.clientY - panStart.y;
          if (
            !panStart.moved &&
            Math.abs(dx) > 7 &&
            Math.abs(dx) >= Math.abs(dy)
          ) {
            panStart.moved = true;
          }
          if (panStart.moved) {
            dom.scrollLeft = panStart.scrollLeft - dx;
            suppressMapClickUntil = Date.now() + 350;
            event.preventDefault();
          }
        }
      };
      const releaseMapPointer = (event) => {
        if (!mapPointers.has(event.pointerId)) return;
        const wasPinching = mapPointers.size >= 2 || !!pinchStart;
        const wasPanning = panStart?.moved === true;
        let wasDragging = false;
        if (dragState?.pointerId === event.pointerId) {
          wasDragging = true;
          if (event.type === "pointercancel") cleanupNodeDrag();
          else finishNodeDrag(event);
        } else if (dragCandidate?.pointerId === event.pointerId) {
          if (dragTimer) {
            clearTimeout(dragTimer);
            dragTimer = 0;
          }
          dragCandidate = null;
        }
        mapPointers.delete(event.pointerId);
        if (mapPointers.size === 1) {
          const [id, point] = mapPointers.entries().next().value;
          panStart = {
            id,
            x: point.x,
            y: point.y,
            scrollLeft: dom.scrollLeft,
            moved: false,
          };
          pinchStart = null;
        } else if (mapPointers.size === 0) {
          panStart = null;
          pinchStart = null;
        }
        if (wasPinching || wasPanning || wasDragging) {
          suppressMapClickUntil = Date.now() + 350;
        }
      };
      window.addEventListener("pointermove", moveMapPointer);
      window.addEventListener("pointerup", releaseMapPointer);
      window.addEventListener("pointercancel", releaseMapPointer);

      dom.addEventListener("click", (event) => {
        if (
          reviewPreview &&
          event.target?.closest?.(".sm-inner")
        ) {
          event.preventDefault();
          event.stopPropagation();
          return;
        }
        if (
          Date.now() < suppressMapClickUntil &&
          event.target?.closest?.(".sm-inner")
        ) {
          event.preventDefault();
          event.stopPropagation();
          return;
        }
        const taskToggle = event.target?.closest?.(
          "[data-mind-map-task]",
        );
        if (taskToggle) {
          event.preventDefault();
          event.stopPropagation();
          toggleTask(
            taskToggle.getAttribute("data-mind-map-task") || "",
          );
          return;
        }
        const toggle = event.target?.closest?.(
          "[data-mind-map-toggle]",
        );
        if (toggle) {
          event.preventDefault();
          event.stopPropagation();
          toggleCollapse(
            toggle.getAttribute("data-mind-map-toggle") || "",
          );
          return;
        }
        if (
          event.target?.closest?.(
            ".sm-dock,.sm-editor,.sm-node-input,.sm-zoom",
          )
        ) {
          return;
        }
        const element = event.target?.closest?.(".sm-node");
        if (!element || !dom.contains(element)) return;
        const id = element.getAttribute("data-node-id") || "";
        if (!id) return;
        if (movingNodeId) {
          moveNodeToParent(movingNodeId, id);
          return;
        }
        const link = event.target?.closest?.("a.sm-link");
        if (link) {
          if (selectedId === id) return;
          event.preventDefault();
        }
        if (editingNodeId) {
          const input = dom.querySelector(".sm-node-input");
          commitNodeEdit(editingNodeId, input?.value || "");
          return;
        }
        metaMode = "";
        metaNodeId = "";
        metaError = "";
        exportOpen = false;
        if (selectedId === id) {
          editingNodeId = id;
          editingOutline = false;
          render();
          focusNodeInput();
        } else {
          selectedId = id;
          render();
        }
      });
      render();
      return {
        dom,
        destroy() {
          document.removeEventListener(
            "xy-mind-map-import-loaded",
            onImportLoaded,
          );
          document.removeEventListener(
            "xy-mind-map-image-loaded",
            onImageLoaded,
          );
          window.removeEventListener("pointermove", moveMapPointer);
          window.removeEventListener("pointerup", releaseMapPointer);
          window.removeEventListener("pointercancel", releaseMapPointer);
          document.removeEventListener(
            "fullscreenchange",
            onFullscreenChange,
          );
          cleanupNodeDrag();
          if (document.fullscreenElement === dom) {
            void document.exitFullscreen?.().catch(() => {});
          }
        },
        update(updated) {
          if (updated.type !== node.type) return false;
          currentTree = normalizeMindMap(updated.attrs.tree);
          if (metaMode === "review") {
            reviewData = mindMapReview(currentTree);
            reviewPreview = null;
          }
          if (!findNode(selectedId)) selectedId = "root";
          if (editingNodeId && !findNode(editingNodeId)) {
            editingNodeId = "";
          }
          if (movingNodeId && !findNode(movingNodeId)) {
            movingNodeId = "";
          }
          if (metaNodeId && !findNode(metaNodeId)) {
            metaMode = "";
            metaNodeId = "";
            metaError = "";
          }
          render();
          return true;
        },
        stopEvent(event) {
          return Boolean(
            event.target?.closest?.(
              ".sm-node,.sm-dock,.sm-editor,.sm-templates,.sm-zoom",
            ),
          );
        },
        ignoreMutation() {
          return true;
        },
      };
    };
  },
});

const InlineHtmlSnippet = Node.create({
  name: "inlineHtmlSnippet",
  group: "inline",
  inline: true,
  atom: true,
  selectable: true,
  addAttributes() {
    return {
      html: {
        default: "",
        parseHTML: (element) =>
          decodeSnippetHtml(
            element.getAttribute("data-snippet-html") || "",
          ),
        renderHTML: (attributes) =>
          attributes.html
            ? {
                "data-snippet-html": encodeURIComponent(attributes.html),
              }
            : {},
      },
      snippetId: {
        default: "",
        parseHTML: (element) =>
          element.getAttribute("data-snippet-id") || "",
        renderHTML: (attributes) =>
          attributes.snippetId
            ? { "data-snippet-id": attributes.snippetId }
            : {},
      },
    };
  },
  parseHTML() {
    return [{ tag: 'span[data-inline-snippet="true"]' }];
  },
  renderHTML({ HTMLAttributes }) {
    return [
      "span",
      mergeAttributes(HTMLAttributes, {
        class: "journal-inline-snippet",
        "data-inline-snippet": "true",
      }),
    ];
  },
  addNodeView() {
    return ({ node }) => {
      const dom = document.createElement("span");
      dom.className = "journal-inline-snippet";
      dom.setAttribute("data-inline-snippet", "true");
      dom.contentEditable = "false";
      const render = (current) => {
        dom.innerHTML = sanitizeSnippetInnerHtml(current.attrs.html || "");
        dom.setAttribute("data-snippet-id", current.attrs.snippetId || "");
      };
      render(node);
      return {
        dom,
        update(current) {
          if (current.type !== node.type) return false;
          render(current);
          return true;
        },
      };
    };
  },
});

export function mount(root, options = {}) {
  if (!root) throw new Error("Editor root is required");
  root.classList.add("xy-editor-v2-content", "xy-editor-v2-host");
  let slashMenu = null;
  const suppliedDocument = options.document;
  const hasSuppliedDocument =
    suppliedDocument !== undefined &&
    suppliedDocument !== null &&
    (typeof suppliedDocument !== "string" ||
      suppliedDocument.trim().length > 0);
  const initialDocument = hasSuppliedDocument
    ? migrateSakuraDocument(suppliedDocument)
    : { ok: false };
  const initialContent =
    initialDocument.ok &&
    isEditorCompatibleSakuraDocument(initialDocument.document)
      ? initialDocument.document.content
      : ensureBlockIdsInHtml(sanitizeHtml(options.html || ""));
  const editor = new Editor({
    element: root,
    extensions: [
      StarterKit.configure({
        heading: { levels: [1, 2, 3, 4, 5, 6] },
        link: {
          openOnClick: false,
          autolink: true,
        },
      }),
      InlineStyleMark,
      FusedRoleAttributes,
      PolishMark,
      PolishAttributes,
      BlockIdAttributes,
      CanvasBlock,
      SimpleTable,
      SimpleTableRow,
      SimpleTableCell,
      AttachmentImage.configure({
        allowBase64: false,
        inline: false,
      }),
      Placeholder.configure({
        placeholder: "Write anything…",
      }),
      VideoAttachment,
      AttachmentMedia,
      JournalAccessory,
      MediaGallery,
      HtmlSnippet,
      MindMapBlock,
      InlineHtmlSnippet,
    ],
    content: initialContent,
    editorProps: {
      attributes: {
        class: "xy-editor-v2-prose",
        "aria-label": "Note body",
      },
      handleKeyDown(_view, event) {
        if (event.key !== "Escape" || !slashMenu || slashMenu.hidden) {
          return false;
        }
        closeWritingSlashMenu();
        return true;
      },
      handlePaste(view, event) {
        const clipboard = event.clipboardData;
        if (!clipboard) return false;
        if (clipboard.getData("text/html")) return false;
        const text = clipboard.getData("text/plain");
        if (!text.trim()) return false;
        const parentType = view.state.selection.$from.parent.type.name;
        if (parentType === "codeBlock" || parentType === "tableCell") {
          return false;
        }
        const markdownLike =
          /^(#{1,3})\s/m.test(text) ||
          /^[-*+]\s/m.test(text) ||
          /^\d+\.\s/m.test(text) ||
          /^>\s/m.test(text) ||
          /```/.test(text) ||
          /\*\*[^*\n]+\*\*/.test(text) ||
          /\[[^\]\n]+\]\([^)]+\)/.test(text) ||
          /^\|.+\|$/m.test(text);
        if (!markdownLike) return false;
        const parsed = marked.parse(text, {
          async: false,
          breaks: false,
          gfm: true,
        });
        editor.commands.insertContent(sanitizeHtml(String(parsed)));
        return true;
      },
    },
    onUpdate({ editor: current }) {
      refreshWritingSlashMenu(current);
      options.onChange?.(
        current.getHTML(),
        htmlToMarkdown(expandSnippetHtml(current.getHTML())),
      );
    },
    onSelectionUpdate({ editor: current }) {
      if (current.state.selection.empty) {
        refreshWritingSlashMenu(current);
      } else {
        closeWritingSlashMenu();
      }
      options.onSelectionChange?.({
        empty: current.state.selection.empty,
        bold: current.isActive("bold"),
        italic: current.isActive("italic"),
        link: current.isActive("link"),
        quote: current.isActive("blockquote"),
        bulletList: current.isActive("bulletList"),
      });
    },
  });

  function htmlWithStableBlockIds() {
    let transaction = editor.state.tr;
    let changed = false;
    editor.state.doc.forEach((node, offset) => {
      if (
        Object.prototype.hasOwnProperty.call(
          node.type.attrs || {},
          "blockId",
        ) &&
        !node.attrs.blockId
      ) {
        transaction = transaction.setNodeMarkup(
          offset,
          node.type,
          { ...node.attrs, blockId: createBlockId() },
        );
        changed = true;
      }
    });
    if (changed) {
      transaction.setMeta("addToHistory", false);
      transaction.setMeta("blockIdNormalization", true);
      editor.view.dispatch(transaction);
    }
    return ensureBlockIdsInHtml(editor.getHTML());
  }

  function updatePageTemplateImages(media, preferredSlot = -1) {
    let target = null;
    editor.state.doc.descendants((node, position) => {
      if (
        node.type.name !== "htmlSnippet" ||
        !/\bclass="[^"]*\bxy-littleh-page\b/i.test(
          String(node.attrs.html || ""),
        )
      ) {
        return true;
      }
      target = { node, position };
      return false;
    });
    if (!target) return false;
    const result = insertPageTemplateImages(
      target.node.attrs.html,
      media,
      preferredSlot,
    );
    if (!result.ok) return false;
    editor.view.dispatch(
      editor.state.tr.setNodeMarkup(
        target.position,
        null,
        {
          ...target.node.attrs,
          html: result.html,
        },
      ),
    );
    return true;
  }

  root.addEventListener("click", (event) => {
    const slot = event.target.closest?.(".ph.xy-page-image-slot");
    const snippet = slot?.closest?.('[data-html-snippet="true"]');
    const page = slot?.closest?.(".xy-littleh-page");
    if (!slot || !snippet || !page || slot.querySelector("img")) return;
    const slots = [...page.querySelectorAll(".ph")];
    const slotIndex = slots.indexOf(slot);
    event.preventDefault();
    event.stopPropagation();
    options.onPickPageTemplateImage?.(slotIndex);
  }, true);

  const documentObject = root.ownerDocument;
  slashMenu = documentObject.createElement("div");
  slashMenu.className = "xy-editor-v2-slash-menu";
  slashMenu.setAttribute("role", "listbox");
  slashMenu.setAttribute("aria-label", "Insert content");
  slashMenu.hidden = true;
  root.appendChild(slashMenu);

  function closeWritingSlashMenu() {
    if (!slashMenu) return;
    slashMenu.hidden = true;
    slashMenu.innerHTML = "";
  }

  function writingSlashContext() {
    const selection = editor.state.selection;
    if (!selection.empty || selection.$from.parent.type.name === "codeBlock") {
      return null;
    }
    const before = selection.$from.parent.textBetween(
      0,
      selection.$from.parentOffset,
      "\n",
      "\0",
    );
    const match = /(?:^|\s)\/([^\s/]*)$/.exec(before);
    if (!match) return null;
    const query = match[1] || "";
    return {
      from: selection.from - query.length - 1,
      to: selection.from,
      query,
    };
  }

  function renderWritingSlashMenu(context) {
    const matches = filterWritingCommands(
      WRITING_SLASH_COMMANDS,
      context.query,
    ).slice(0, 28);
    if (!matches.length) {
      slashMenu.innerHTML =
        '<p class="xy-editor-v2-slash-empty">No matching insert</p>';
    } else {
      let lastGroup = "";
      const rows = [];
      for (const command of matches) {
        if (command.group !== lastGroup) {
          lastGroup = command.group;
          rows.push(
            '<p class="xy-editor-v2-slash-group">' +
              `${lastGroup}</p>`,
          );
        }
        const preview = command.hint || "";
        rows.push(
          '<button type="button" role="option" ' +
            `data-writing-command="${command.id}">` +
            `<strong>${command.label}</strong>` +
            `<span>${preview}</span></button>`,
        );
      }
      slashMenu.innerHTML = rows.join("");
    }
    slashMenu.hidden = false;

    const selection = editor.state.selection;
    const coordinates = editor.view.coordsAtPos(selection.from);
    const host = root.getBoundingClientRect();
    const width = Math.min(308, Math.max(220, host.width - 16));
    slashMenu.style.width = `${width}px`;
    slashMenu.style.left = "8px";
    slashMenu.style.top = "8px";
    const height = slashMenu.offsetHeight;
    const left = Math.min(
      Math.max(8, coordinates.left - host.left - 10),
      Math.max(8, host.width - width - 8),
    );
    let top = coordinates.bottom - host.top + 8;
    if (top + height > host.height - 8) {
      top = Math.max(8, coordinates.top - host.top - height - 8);
    }
    slashMenu.style.left = `${left}px`;
    slashMenu.style.top = `${top}px`;
  }

  function refreshWritingSlashMenu(current = editor) {
    if (current !== editor || !current.isEditable) {
      closeWritingSlashMenu();
      return;
    }
    const context = writingSlashContext();
    if (!context) {
      closeWritingSlashMenu();
      return;
    }
    renderWritingSlashMenu(context);
  }

  function runWritingSlashCommand(command) {
    const context = writingSlashContext();
    if (!context || !command) return false;
    const chain = editor
      .chain()
      .focus()
      .deleteRange({ from: context.from, to: context.to });
    if (command.kind === "html") {
      chain.insertContent(sanitizeHtml(command.html));
    } else if (command.kind === "symbol") {
      chain.insertContent(
        `${command.open || ""}${command.value || ""}${command.close || ""}`,
      );
    } else if (command.kind === "divider") {
      chain.setHorizontalRule();
    } else if (command.block === "paragraph") {
      chain.setParagraph();
    } else if (command.block === "heading2") {
      chain.setHeading({ level: 2 });
    } else if (command.block === "heading3") {
      chain.setHeading({ level: 3 });
    } else if (command.block === "quote") {
      chain.toggleBlockquote();
    } else if (command.block === "bulletList") {
      chain.toggleBulletList();
    } else if (command.block === "orderedList") {
      chain.toggleOrderedList();
    } else if (command.block === "codeBlock") {
      chain.toggleCodeBlock();
    }
    const changed = chain.run();
    if (
      changed &&
      command.kind === "symbol" &&
      command.close
    ) {
      editor.commands.setTextSelection(
        editor.state.selection.from - command.close.length,
      );
    }
    closeWritingSlashMenu();
    return changed;
  }

  slashMenu.addEventListener("pointerdown", (event) => {
    event.preventDefault();
  });
  slashMenu.addEventListener("click", (event) => {
    const button = event.target.closest("[data-writing-command]");
    if (!button) return;
    const command = WRITING_SLASH_COMMANDS.find(
      (item) => item.id === button.getAttribute("data-writing-command"),
    );
    runWritingSlashCommand(command);
  });

  const api = {
    editor,
    destroy() {
      editor.destroy();
      if (window.XiaoyingEditorV2?.activeEditor === api) {
        window.XiaoyingEditorV2.activeEditor = null;
      }
    },
    focus() {
      try {
        editor.commands.focus();
      } catch (_error) {}
    },
    closeSlashMenu() {
      closeWritingSlashMenu();
    },
    insertTextAtCursor(payload = {}) {
      const value = typeof payload === "string" ? payload : payload.value || "";
      const open = typeof payload === "string" ? "" : payload.open || "";
      const close = typeof payload === "string" ? "" : payload.close || "";
      const selection = editor.state.selection;
      if (!selection.empty && open && close) {
        const selected = editor.state.doc.textBetween(
          selection.from,
          selection.to,
          "\n",
        );
        return editor
          .chain()
          .focus()
          .deleteSelection()
          .insertContent(`${open}${selected}${close}`)
          .run();
      }
      const inserted = editor
        .chain()
        .focus()
        .insertContent(`${open}${value}${close}`)
        .run();
      if (inserted && open && close) {
        editor.commands.setTextSelection(
          editor.state.selection.from - close.length,
        );
      }
      return inserted;
    },
    getHtml() {
      return htmlWithStableBlockIds();
    },
    getMarkdown() {
      return htmlToMarkdown(expandSnippetHtml(editor.getHTML()));
    },
    getDocument() {
      return createSakuraDocument(editor.getJSON());
    },
    setDocument(document) {
      const migrated = migrateSakuraDocument(document);
      if (!migrated.ok) return migrated;
      if (!isEditorCompatibleSakuraDocument(migrated.document)) {
        return {
          ok: false,
          code: "unsupported_node",
          error: "This document contains a node this editor cannot render.",
        };
      }
      editor.commands.setContent(migrated.document.content, {
        emitUpdate: false,
      });
      return {
        ok: true,
        document: api.getDocument(),
      };
    },
    currentPolishState() {
      const selection = editor.state.selection;
      const resolved = selection.$from;
      const blockPosition = resolved.depth > 0
        ? resolved.before(1)
        : null;
      const blockNode = blockPosition === null
        ? null
        : editor.state.doc.nodeAt(blockPosition);
      return {
        hasSelection: !selection.node && !selection.empty,
        selectionPolishId:
          editor.getAttributes("polish").polishId || "",
        blockPosition,
        blockType: blockNode?.type.name || "",
        blockPolishId: blockNode?.attrs?.polishId || "",
        node: blockNode,
      };
    },
    currentMediaContext() {
      const selection = editor.state.selection;
      const selectedMedia = mediaContextForNode(selection.node);
      if (selectedMedia.kind) return selectedMedia;
      const position = selection.$from.depth > 0
        ? selection.$from.before(1)
        : null;
      const node = position === null
        ? null
        : editor.state.doc.nodeAt(position);
      return mediaContextForNode(node);
    },
    currentBlockInfo() {
      const selection = editor.state.selection;
      const nodeSelection = selection.node;
      const position = nodeSelection
        ? selection.from
        : (selection.$from.depth > 0
          ? selection.$from.before(1)
          : null);
      if (position === null) {
        return { ok: false, error: "Place the cursor inside a block." };
      }
      const node = editor.state.doc.nodeAt(position);
      if (!node) {
        return { ok: false, error: "The current block is unavailable." };
      }
      const resolved = editor.state.doc.resolve(position);
      const index = resolved.index(0);
      return {
        ok: true,
        position,
        index,
        type: node.type.name,
        blockId: String(node.attrs.blockId || ""),
        canMoveUp: index > 0,
        canMoveDown:
          index < editor.state.doc.childCount - 1,
      };
    },
    moveCurrentBlock(direction) {
      const info = api.currentBlockInfo();
      if (!info.ok) return info;
      const target = info.index + (Number(direction) < 0 ? -1 : 1);
      if (target < 0 || target >= editor.state.doc.childCount) {
        return {
          ok: false,
          error: direction < 0
            ? "This block is already first."
            : "This block is already last.",
        };
      }
      const starts = [];
      editor.state.doc.forEach((_node, offset) => starts.push(offset));
      const node = editor.state.doc.nodeAt(info.position);
      if (!node) {
        return { ok: false, error: "The current block is unavailable." };
      }
      const insertPosition = direction < 0
        ? starts[target]
        : info.position + editor.state.doc.child(target).nodeSize;
      const transaction = closeHistory(editor.state.tr);
      transaction.delete(
        info.position,
        info.position + node.nodeSize,
      );
      transaction.insert(insertPosition, node);
      transaction.setMeta("addToHistory", true);
      editor.view.dispatch(transaction);
      editor.chain().focus().setNodeSelection(insertPosition).run();
      return { ok: true, index: target };
    },
    copyCurrentBlock() {
      const info = api.currentBlockInfo();
      if (!info.ok) return info;
      const node = editor.state.doc.nodeAt(info.position);
      if (!node) {
        return { ok: false, error: "The current block is unavailable." };
      }
      const attrs = { ...node.attrs };
      if (Object.prototype.hasOwnProperty.call(attrs, "blockId")) {
        attrs.blockId = createBlockId();
      }
      const copy = node.type.create(attrs, node.content, node.marks);
      const insertPosition = info.position + node.nodeSize;
      const transaction = closeHistory(editor.state.tr);
      transaction.insert(insertPosition, copy);
      transaction.setMeta("addToHistory", true);
      editor.view.dispatch(transaction);
      editor.chain().focus().setNodeSelection(insertPosition).run();
      return { ok: true, index: info.index + 1 };
    },
    deleteCurrentBlock() {
      const info = api.currentBlockInfo();
      if (!info.ok) return info;
      const node = editor.state.doc.nodeAt(info.position);
      if (!node) {
        return { ok: false, error: "The current block is unavailable." };
      }
      const transaction = closeHistory(editor.state.tr);
      transaction.delete(
        info.position,
        info.position + node.nodeSize,
      );
      transaction.setMeta("addToHistory", true);
      editor.view.dispatch(transaction);
      editor.chain().focus().run();
      return { ok: true, index: info.index };
    },
    removeGalleryItem(blockPosition, itemIndex) {
      const position = Number(blockPosition);
      const node = editor.state.doc.nodeAt(position);
      if (!node || node.type.name !== "mediaGallery") {
        return { ok: false, error: "The media gallery is unavailable." };
      }
      const result = removeGalleryItemJson(node.attrs.items, itemIndex);
      if (!result.ok) return result;
      const transaction = closeHistory(editor.state.tr);
      if (!result.remaining) {
        transaction.delete(position, position + node.nodeSize);
      } else {
        const next = node.type.create(
          {
            ...node.attrs,
            items: result.items,
            layout: result.remaining === 1 ? "single" : node.attrs.layout,
          },
          node.content,
          node.marks,
        );
        transaction.replaceWith(
          position,
          position + node.nodeSize,
          next,
        );
      }
      transaction.setMeta("addToHistory", true);
      editor.view.dispatch(transaction);
      editor.chain().focus().run();
      return {
        ok: true,
        attachmentId: String(result.removed?.attachmentId || ""),
        remaining: result.remaining,
      };
    },
    applyPolish(css, scope = "selection") {
      const checked = validatePolishCss(css);
      if (!checked.ok) return checked;
      if (scope === "selection") {
        if (editor.state.selection.empty) {
          return {
            ok: false,
            value: "",
            error: "Select text before applying a text style.",
          };
        }
        const existingId =
          editor.getAttributes("polish").polishId || "";
        const polishId = checked.value
          ? (existingId || createPolishId())
          : null;
        editor
          .chain()
          .focus()
          [checked.value ? "setMark" : "unsetMark"](
            "polish",
            checked.value ? { polishId } : undefined,
          )
          .run();
        return { ...checked, polishId: polishId || existingId };
      }
      const state = api.currentPolishState();
      if (state.blockPosition === null || !state.blockType) {
        return {
          ok: false,
          value: "",
          error: "Choose text or a block before applying Polish.",
        };
      }
      const node = editor.state.doc.nodeAt(state.blockPosition);
      const existingId = node?.attrs?.polishId || "";
      const polishId = checked.value
        ? (existingId || createPolishId())
        : null;
      editor
        .chain()
        .focus()
        .setNodeSelection(state.blockPosition)
        .updateAttributes(state.blockType, {
          polishId,
        })
        .run();
      return { ...checked, polishId: polishId || existingId };
    },
    applyNodePolish(position, css) {
      const checked = validatePolishCss(css);
      if (!checked.ok) return checked;
      const node = editor.state.doc.nodeAt(position);
      if (!node) {
        return {
          ok: false,
          value: "",
          error: "The selected block is no longer available.",
        };
      }
      const existingId = node.attrs.polishId || "";
      const polishId = checked.value
        ? (existingId || createPolishId())
        : null;
      editor
        .chain()
        .focus()
        .setNodeSelection(position)
        .updateAttributes(node.type.name, {
          polishId,
        })
        .run();
      return { ...checked, polishId: polishId || existingId };
    },
    applyPolishToType(type, css) {
      const checked = validatePolishCss(css);
      if (!checked.ok) return checked;
      const positions = [];
      editor.state.doc.descendants((node, position) => {
        if (node.type.name === type) positions.push(position);
      });
      if (!positions.length) {
        return {
          ok: false,
          value: "",
          error: `No ${type} elements were found.`,
        };
      }
      const transaction = editor.state.tr;
      const polishIds = [];
      positions.forEach((position) => {
        const node = transaction.doc.nodeAt(position);
        if (!node || node.type.name !== type) return;
        const existingId = node.attrs.polishId || "";
        const polishId = checked.value
          ? (existingId || createPolishId())
          : null;
        if (polishId || existingId) {
          polishIds.push(polishId || existingId);
        }
        transaction.setNodeMarkup(position, undefined, {
          ...node.attrs,
          polishId,
        });
      });
      editor.view.dispatch(transaction);
      return {
        ...checked,
        affected: positions.length,
        polishIds,
      };
    },
    applyGalleryItemPolish(position, index, css) {
      const checked = validatePolishCss(css);
      if (!checked.ok) return checked;
      const node = editor.state.doc.nodeAt(position);
      if (!node || node.type.name !== "mediaGallery") {
        return {
          ok: false,
          value: "",
          error: "The selected gallery is no longer available.",
        };
      }
      let items = [];
      try {
        items = JSON.parse(decodeURIComponent(node.attrs.items || "[]"));
      } catch (_error) {
        items = [];
      }
      const existingId = items[index]?.polishId || "";
      const polishId = checked.value
        ? (existingId || createPolishId())
        : null;
      const result = applyGalleryItemPolishIdJson(
        node.attrs.items,
        index,
        polishId,
      );
      if (!result.ok) return { ...result, value: "" };
      editor
        .chain()
        .focus()
        .setNodeSelection(position)
        .updateAttributes("mediaGallery", { items: result.items })
        .run();
      return {
        ok: true,
        value: checked.value,
        error: "",
        polishId: polishId || existingId,
      };
    },
    insertPageTemplateImageAtSlot(media, preferredSlot = -1) {
      return updatePageTemplateImages(
        Array.isArray(media) ? media : [media],
        preferredSlot,
      );
    },
    insertImage({ src, attachmentId, alt = "" }) {
      if (updatePageTemplateImages([
        { kind: "image", src, attachmentId, alt },
      ])) {
        return true;
      }
      const inserted = editor
        .chain()
        .focus()
        .setImage({ src, alt, attachmentId })
        .run();
      if (inserted) {
        editor.commands.setTextSelection(editor.state.selection.to);
      }
      return inserted;
    },
    insertVideo({ src, attachmentId, caption = "Video" }) {
      const inserted = editor
        .chain()
        .focus()
        .insertContent({
          type: "videoAttachment",
          attrs: { src, attachmentId, caption },
        })
        .run();
      if (inserted) {
        editor.commands.setTextSelection(editor.state.selection.to);
      }
      return inserted;
    },
    insertMediaCard(media) {
      const inserted = editor
        .chain()
        .focus()
        .insertContent(buildMediaInsertionContent([
          { ...media, kind: media.role },
        ]))
        .run();
      if (inserted) {
        editor.commands.setTextSelection(editor.state.selection.to);
      }
      return inserted;
    },
    insertGallery(gallery) {
      const images = (Array.isArray(gallery?.items) ? gallery.items : [])
        .filter((item) => item?.kind !== "video")
        .map((item) => ({ ...item, kind: "image" }));
      if (images.length === (gallery?.items || []).length &&
        updatePageTemplateImages(images)) {
        return true;
      }
      const inserted = editor
        .chain()
        .focus()
        .insertContent({
          type: "mediaGallery",
          attrs: {
            layout: GALLERY_LAYOUTS.has(gallery.layout)
              ? gallery.layout
              : "carousel",
            items: encodeURIComponent(JSON.stringify(gallery.items || [])),
          },
        })
        .run();
      if (inserted) {
        editor.commands.setTextSelection(editor.state.selection.to);
      }
      return inserted;
    },
    updateGalleryLayout(layout) {
      if (!GALLERY_LAYOUTS.has(layout)) {
        return { ok: false, error: "Unknown gallery layout." };
      }
      const selection = editor.state.selection;
      const selectedNode = selection.node;
      if (
        selectedNode?.type.name === "image" ||
        selectedNode?.type.name === "videoAttachment"
      ) {
        if (layout === "single") return { ok: true };
        const item = selectedNode.type.name === "videoAttachment"
          ? {
              attachmentId: selectedNode.attrs.attachmentId,
              kind: "video",
              src: selectedNode.attrs.src,
              alt: selectedNode.attrs.caption || "",
            }
          : {
              attachmentId: selectedNode.attrs.attachmentId,
              kind: "image",
              src: selectedNode.attrs.src,
              alt: selectedNode.attrs.alt || "",
            };
        const replaced = editor
          .chain()
          .focus()
          .deleteSelection()
          .insertContent({
            type: "mediaGallery",
            attrs: {
              layout,
              items: encodeURIComponent(JSON.stringify([item])),
            },
          })
          .run();
        return replaced
          ? { ok: true }
          : { ok: false, error: "Gallery layout could not be applied." };
      }
      let target = null;
      editor.state.doc.descendants((node, position) => {
        if (target || node.type.name !== "mediaGallery") return;
        if (
          selection.from >= position &&
          selection.from <= position + node.nodeSize
        ) {
          target = { node, position };
        }
      });
      if (!target) {
        return { ok: false, error: "Select a gallery first." };
      }
      const changed = editor
        .chain()
        .focus()
        .setNodeSelection(target.position)
        .updateAttributes("mediaGallery", { layout })
        .run();
      return changed
        ? { ok: true, layout }
        : { ok: false, error: "Gallery layout could not be updated." };
    },
    insertParagraph() {
      editor
        .chain()
        .focus()
        .insertContent({ type: "paragraph" })
        .run();
    },
    insertDivider() {
      editor.chain().focus().setHorizontalRule().run();
    },
    insertLink({ href, label = href }) {
      editor
        .chain()
        .focus()
        .insertContent({
          type: "text",
          text: label,
          marks: [{ type: "link", attrs: { href } }],
        })
        .run();
    },
    insertMediaBatch(media) {
      const visual = (Array.isArray(media) ? media : [])
        .filter((item) => item?.kind === "image");
      if (
        visual.length > 0 &&
        visual.length === (Array.isArray(media) ? media.length : 0) &&
        updatePageTemplateImages(visual)
      ) {
        return true;
      }
      const content = buildMediaInsertionContent(media);
      if (!content.length) return false;
      const inserted = editor
        .chain()
        .focus()
        .insertContent(content)
        .run();
      if (inserted) {
        editor.commands.setTextSelection(editor.state.selection.to);
      }
      return inserted;
    },
    run(command, value) {
      const chain = editor.chain().focus();
      const actions = {
        bold: () => chain.toggleBold().run(),
        italic: () => chain.toggleItalic().run(),
        strike: () => chain.toggleStrike().run(),
        code: () => chain.toggleCode().run(),
        paragraph: () => chain.setParagraph().run(),
        heading: () => chain.toggleHeading({ level: 2 }).run(),
        heading1: () => chain.toggleHeading({ level: 1 }).run(),
        heading2: () => chain.toggleHeading({ level: 2 }).run(),
        heading3: () => chain.toggleHeading({ level: 3 }).run(),
        quote: () => chain.toggleBlockquote().run(),
        bulletList: () => chain.toggleBulletList().run(),
        orderedList: () => chain.toggleOrderedList().run(),
        codeBlock: () => chain.toggleCodeBlock().run(),
        horizontalRule: () => chain.setHorizontalRule().run(),
        link: () => chain.extendMarkRange("link").setLink({ href: value }).run(),
        unlink: () => chain.extendMarkRange("link").unsetLink().run(),
        clear: () => chain.unsetAllMarks().clearNodes().run(),
        undo: () => chain.undo().run(),
        redo: () => chain.redo().run(),
      };
      actions[command]?.();
    },
    setContent(html) {
      editor.commands.setContent(
        ensureBlockIdsInHtml(sanitizeHtml(html)),
        {
        emitUpdate: false,
        },
      );
    },
    insertHtml(html) {
      const content = ensureBlockIdsInHtml(
        sanitizeHtml(String(html || "")),
      );
      if (!content) return false;
      return editor
        .chain()
        .focus()
        .setTextSelection(editor.state.doc.content.size)
        .insertContent(content)
        .run();
    },
    insertSnippetHtml(html) {
      const content = ensureBlockIdsInHtml(
        sanitizeHtml(String(html || "")),
      );
      if (!content) return false;
      return editor.chain().focus().insertContent(content).run();
    },
    insertAccessory(item) {
      if (
        item?.type === "portrait" ||
        String(item?.key || "").startsWith("app:portrait:")
      ) {
        if (/\bdata-accessory-align="inline"/i.test(item?.html || "")) {
          const html = sanitizeSnippetInnerHtml(item?.html || "");
          const snippetId = String(item?.key || "").trim();
          if (!html || !snippetId) return false;
          const inserted = editor
            .chain()
            .focus()
            .insertContent({
              type: "inlineHtmlSnippet",
              attrs: { html, snippetId },
            })
            .run();
          if (inserted) {
            editor.commands.setTextSelection(editor.state.selection.to);
          }
          return inserted;
        }
        return api.insertHtmlSnippet(item);
      }
      const content = ensureBlockIdsInHtml(
        sanitizeHtml(String(item?.html || "")),
      );
      if (!content) return false;
      return editor.chain().focus().insertContent(content).run();
    },
    convertSelectionToList() {
      if (editor.state.selection.empty) {
        return { ok: false, error: "Select multiple lines first." };
      }
      const changed = editor.chain().focus().toggleBulletList().run();
      return changed
        ? { ok: true }
        : { ok: false, error: "The selection cannot become a list." };
    },
    applyDropCap(color = "") {
      const resolved = editor.state.selection.$from;
      if (!resolved.parent.inlineContent) {
        return { ok: false, error: "Place the caret in a text block." };
      }
      const text = resolved.parent.textContent;
      const characters = Array.from(text);
      let offset = characters.findIndex((value) => !/^\s$/.test(value));
      if (offset < 0) {
        return { ok: false, error: "The block has no text." };
      }
      const first = characters[offset];
      const start = resolved.start();
      const before = characters.slice(0, offset).join("");
      offset = before.length;
      editor.commands.setTextSelection({
        from: start + offset,
        to: start + offset + first.length,
      });
      const checkedColor = color
        ? validatePolishCss(`color: ${String(color)};`)
        : { ok: true, value: "" };
      if (!checkedColor.ok) {
        return { ok: false, error: checkedColor.error };
      }
      const css =
        "float: left;font-size: 2.8em;line-height: .82;" +
        "font-weight: 700;margin: .04em .12em 0 0;" +
        (checkedColor.value ? `${checkedColor.value};` : "");
      return api.applyPolish(css, "selection");
    },
    insertHtmlSnippet(item) {
      const html = sanitizeSnippetInnerHtml(item?.html || "");
      const snippetId = String(item?.key || "").trim();
      if (!html || !snippetId) return false;
      const inserted = editor
        .chain()
        .focus()
        .insertContent({
          type: "htmlSnippet",
          attrs: {
            html,
            snippetId,
            cssMarker: snippetId,
          },
        })
        .run();
      if (inserted) {
        editor.commands.setTextSelection(editor.state.selection.to);
      }
      return inserted;
    },
    insertMindMap(input = defaultMindMap()) {
      const tree = normalizeMindMap(input);
      const inserted = editor
        .chain()
        .focus()
        .insertContent({
          type: "mindMap",
          attrs: {
            blockId: createBlockId(),
            tree: mindMapStorage(tree),
          },
        })
        .run();
      if (inserted) {
        editor.commands.setTextSelection(editor.state.selection.to);
      }
      return inserted;
    },
    updateMindMap(position, operations) {
      const node = editor.state.doc.nodeAt(position);
      if (!node || node.type.name !== "mindMap") {
        return {
          ok: false,
          error: "The selected mind map is unavailable.",
        };
      }
      const result = applyMindMapOperations(
        node.attrs.tree,
        operations,
      );
      if (!result.ok) return result;
      editor.view.dispatch(
        editor.state.tr.setNodeMarkup(
          position,
          undefined,
          {
            ...node.attrs,
            tree: mindMapStorage(result.tree),
          },
        ),
      );
      return {
        ok: true,
        tree: result.tree,
        changes: result.changes,
      };
    },
    setMindMapOutline(position, title, outline) {
      const node = editor.state.doc.nodeAt(position);
      if (!node || node.type.name !== "mindMap") {
        return {
          ok: false,
          error: "The selected mind map is unavailable.",
        };
      }
      const tree = mindMapFromOutline(title, outline);
      editor.view.dispatch(
        editor.state.tr.setNodeMarkup(
          position,
          undefined,
          {
            ...node.attrs,
            tree: mindMapStorage(tree),
          },
        ),
      );
      return { ok: true, tree };
    },
    appendPagePart(html) {
      const part = sanitizeSnippetInnerHtml(html);
      if (!part) return false;
      let target = null;
      editor.state.doc.descendants((node, position) => {
        if (
          target ||
          node.type.name !== "htmlSnippet" ||
          !/\bxy-littleh-page\b/i.test(node.attrs.html || "")
        ) {
          return;
        }
        target = { node, position };
      });
      if (!target) return false;
      const current = String(target.node.attrs.html || "");
      const footer = current.search(/<footer\b[^>]*\bclass="[^"]*\bsign\b/i);
      const next = footer >= 0
        ? current.slice(0, footer) + part + current.slice(footer)
        : current.replace(
          /<\/div>\s*<\/div>\s*$/i,
          part + "</div></div>",
        );
      if (next === current) return false;
      return editor
        .chain()
        .focus()
        .setNodeSelection(target.position)
        .updateAttributes("htmlSnippet", { html: next })
        .run();
    },
    updateHtmlSnippet(position, html) {
      const node = editor.state.doc.nodeAt(position);
      if (!node || node.type.name !== "htmlSnippet") {
        return {
          ok: false,
          error: "The selected HTML component is unavailable.",
        };
      }
      const clean = sanitizeSnippetInnerHtml(html);
      if (!clean) {
        return {
          ok: false,
          error: "This HTML is empty or unsafe.",
        };
      }
      editor
        .chain()
        .focus()
        .setNodeSelection(position)
        .updateAttributes("htmlSnippet", { html: clean })
        .run();
      return { ok: true, html: clean };
    },
    wrapSelectionWithRole(role, href = "") {
      const selection = editor.state.selection;
      if (selection.empty) return false;
      const text = editor.state.doc.textBetween(
        selection.from,
        selection.to,
        "\n",
      );
      const escaped = text
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;");
      const inner = role === "link-card"
        ? `<a href="${String(href || "").replace(/"/g, "&quot;")}">${escaped}</a>`
        : escaped;
      return editor
        .chain()
        .focus()
        .deleteSelection()
        .insertContent(
          ensureBlockIdsInHtml(
            sanitizeHtml(
              `<blockquote data-component-role="${role}"><p>${inner}</p></blockquote>`,
            ),
          ),
        )
        .run();
    },
    findText(query, afterPosition = -1, reverse = false) {
      const blocks = editorFindBlocks(editor);
      const matches = findTextMatches(blocks, query);
      const match = reverse
        ? previousTextMatch(blocks, query, afterPosition)
        : nextTextMatch(blocks, query, afterPosition);
      if (!match) {
        return { ok: false, count: matches.length };
      }
      editor.commands.setTextSelection({
        from: match.from,
        to: match.to,
      });
      editor.commands.scrollIntoView();
      return {
        ok: true,
        count: matches.length,
        from: match.from,
        to: match.to,
      };
    },
    replaceFindResult(query, replacement, afterPosition = -1) {
      const found = api.findText(query, afterPosition);
      if (!found.ok) return found;
      const value = String(replacement ?? "");
      const transaction = closeHistory(editor.state.tr);
      transaction.insertText(value, found.from, found.to);
      editor.view.dispatch(transaction);
      return {
        ...found,
        to: found.from + value.length,
      };
    },
    replaceAllFind(query, replacement) {
      const matches = findTextMatches(
        editorFindBlocks(editor),
        query,
      );
      if (!matches.length) {
        return { ok: false, count: 0 };
      }
      const ranges = replacementRanges(
        matches,
        String(replacement ?? ""),
      );
      const transaction = closeHistory(editor.state.tr);
      ranges.forEach(({ from, to, replacement: value }) => {
        transaction.insertText(value, from, to);
      });
      transaction.setMeta("addToHistory", true);
      editor.view.dispatch(transaction);
      return { ok: true, count: matches.length };
    },
  };
  const aiCommand = createAiCommandController({
    getHtml: () => htmlWithStableBlockIds(),
    setHtml: (html) => {
      editor.commands.setContent(
        ensureBlockIdsInHtml(sanitizeHtml(html)),
        { emitUpdate: false },
      );
    },
    getState: () =>
      typeof options.getAiState === "function"
        ? options.getAiState()
        : {},
    commitState: (state) => {
      options.commitAiState?.(state);
    },
  });
  api.snapshotForAi = function snapshotForAi(options = {}) {
    const selection = editor.state.selection;
    const blockPosition = selection.$from.depth > 0
      ? selection.$from.before(1)
      : null;
    const blockNode = blockPosition === null
      ? null
      : editor.state.doc.nodeAt(blockPosition);
    return buildAiSnapshot(htmlWithStableBlockIds(), {
      ...options,
      selection: selection.empty
        ? {
            blockId: blockNode?.attrs?.blockId || "",
            from: 0,
            to: 0,
            text: "",
          }
        : {
            blockId: blockNode?.attrs?.blockId || "",
            from: Math.max(0, selection.from - blockPosition - 1),
            to: Math.max(0, selection.to - blockPosition - 1),
            text: editor.state.doc.textBetween(
              selection.from,
              selection.to,
              " ",
            ),
          },
    });
  };
  api.previewCommand = function previewCommand(plan, options = {}) {
    return aiCommand.preview(
      plan,
      options.snapshot || api.snapshotForAi(options),
    );
  };
  api.applyCommand = function applyCommand(plan, options = {}) {
    if (plan) {
      const preview = api.previewCommand(plan, options);
      if (!preview?.ok) return preview;
    }
    return aiCommand.apply();
  };
  api.cancelCommandPreview = function cancelCommandPreview() {
    return aiCommand.cancel();
  };
  api.undoLastAiCommand = function undoLastAiCommand() {
    return aiCommand.undo();
  };
  api.aiCommandState = function aiCommandState() {
    return {
      hasPreview: aiCommand.hasPreview(),
      canUndo: aiCommand.canUndo(),
    };
  };
  if (typeof window !== "undefined" && window.XiaoyingEditorV2) {
    window.XiaoyingEditorV2.activeEditor = api;
  }
  return api;
}

const publicApi = {
  APP_ACCESSORIES,
  APP_ACCESSORY_CSS,
  APP_ACCESSORY_STYLE_KEY,
  SAKURA_DOCUMENT_SCHEMA,
  SAKURA_DOCUMENT_VERSION,
  DEFAULT_PORTRAIT_SIZE,
  DEFAULT_PORTRAIT_ALIGNMENT,
  COMMON_SYMBOLS,
  CSS_QUICK_ACTIONS,
  HTML_INSERT_ACTIONS,
  HTML_WRAP_ACTIONS,
  INLINE_SNIPPETS,
  MEDIA_LAYOUTS,
  POLISH_TABS,
  PORTRAIT_ALIGNMENTS,
  PORTRAIT_SIZES,
  SNIPPETS,
  STRUCTURE_SNIPPETS,
  SYMBOL_GROUPS,
  WRITING_TEMPLATES,
  applyGalleryItemPolishIdJson,
  applyGalleryItemPolishJson,
  alignPortraitAccessoryHtml,
  applyMarkdownEdit,
  buildJournalThemeStyleBlock,
  buildAiSnapshot,
  buildPolishSections,
  buildPolishStyleBlock,
  buildMediaInsertionContent,
  capturePolishTargets,
  cssMarkerForSnippet,
  cssQuickAction,
  createBlockId,
  createAiCommandController,
  createSakuraDocument,
  collectRichMediaCatalogFromHtml,
  createPolishId,
  defaultPolishTab,
  ensureBlockIdsInHtml,
  expandPortraitSnippets,
  expandSnippetHtml,
  evaluateEditorialQuality,
  evaluateLayout,
  evaluateTextRewrite,
  extractProtectedFacts,
  findSnippet,
  findAccessory,
  galleryHtml,
  galleryMarkdown,
  htmlInsertAction,
  htmlWrapAction,
  insertPageTemplateImages,
  mergeCssDeclarations,
  htmlToMarkdown,
  hydrateSakuraDocumentMedia,
  inspectSakuraDocument,
  isEditorCompatibleSakuraDocument,
  markdownToHtml,
  markdownToHtmlSync,
  mediaCardHtml,
  mount,
  migrateSakuraDocument,
  localEditorCommandPlan,
  normalizePolishContext,
  normalizeDraftAttachmentPayload,
  normalizeCommandPlan,
  parsePolishStyleBlock,
  parseJournalThemeStyleBlock,
  polishStyleAttributes,
  planCommand,
  qualitySummary,
  filterWritingCommands,
  suggestWritingTemplates,
  suggestTags,
  accessoryRecommendations,
  reattachPolishTargets,
  resolveRichMediaReferences,
  resizePortraitAccessoryHtml,
  sanitizeContentUrl,
  sanitizeHtml,
  sanitizeSnippetInnerHtml,
  scopeJournalThemeCss,
  snippetCategories,
  safeOrnaments,
  findSafeOrnament,
  upsertSnippetCss,
  validateRichMediaReferences,
  validateSakuraDocument,
  validatePolishCss,
  wrapPortraitSnippets,
  wrapSnippetHtml,
};

if (typeof window !== "undefined") {
  window.XiaoyingEditorV2 = publicApi;
}

export default publicApi;
