import {
  HTML_INSERT_ACTIONS,
  HTML_WRAP_ACTIONS,
} from "./snippets.mjs";
import {
  INLINE_SNIPPETS,
  STRUCTURE_SNIPPETS,
} from "./hermes-snippets.mjs";
import {
  APP_ACCESSORIES,
  accessoryRecommendations,
  normalizeAccessoryContext,
} from "./journal-accessories.mjs";

export const POLISH_TABS = Object.freeze([
  { id: "text", label: "Text" },
  { id: "insert", label: "Insert" },
  { id: "media", label: "Media" },
  { id: "components", label: "Components" },
  { id: "style", label: "Style" },
]);

export const MEDIA_LAYOUTS = Object.freeze({
  image: Object.freeze([
    { id: "single", label: "Single" },
    { id: "carousel", label: "Carousel" },
    { id: "grid", label: "Grid" },
    { id: "duo", label: "Duo" },
    { id: "filmstrip", label: "Filmstrip" },
    { id: "polaroid", label: "Polaroid" },
  ]),
  video: Object.freeze([
    { id: "single", label: "Single" },
    { id: "carousel", label: "Carousel" },
    { id: "filmstrip", label: "Filmstrip" },
  ]),
  audio: Object.freeze([]),
  file: Object.freeze([]),
});

export function normalizePolishContext(input = {}) {
  const targetKind = String(input.targetKind || "none");
  return {
    targetKind,
    targetLabel: String(input.targetLabel || ""),
    hasTextSelection: input.hasTextSelection === true,
    hasBlockTarget: input.hasBlockTarget === true,
    activeMediaKind: ["image", "video", "audio", "file"].includes(
      input.activeMediaKind,
    )
      ? input.activeMediaKind
      : "",
    isPageTemplate: input.isPageTemplate === true,
    activePane: input.activePane === "code" ? "code" : "preview",
    accessoryContext: normalizeAccessoryContext(input.accessoryContext),
  };
}

export function defaultPolishTab(context) {
  if (context.hasTextSelection) return "text";
  if (context.activeMediaKind) return "media";
  if (context.targetKind === "page") return "style";
  if (context.hasBlockTarget) return "text";
  if (context.isPageTemplate && context.targetKind === "page-template") {
    return "components";
  }
  return "insert";
}

function htmlInsertSections() {
  const labels = {
    Writing: "writing",
    Structure: "structure",
    Emphasis: "emphasis",
  };
  return ["Writing", "Structure", "Emphasis"].map((group) => ({
    id: labels[group],
    label: group,
    actions: HTML_INSERT_ACTIONS
      .filter((item) => item.group === group)
      .map((item) => ({
        id: `html:${item.id}`,
        label: item.label,
        kind: item.kind,
        sourceId: item.id,
      })),
  }));
}

function wrapSection(context) {
  if (!context.hasTextSelection) return [];
  return [{
    id: "wrap",
    label: "Wrap selection",
    actions: HTML_WRAP_ACTIONS.map((item) => ({
      id: `wrap:${item.id}`,
      label: item.label.replace(/^Wrap as /, ""),
      kind: "wrap",
      sourceId: item.id,
    })),
  }];
}

function componentSections(mode) {
  const source = mode === "inline" ? INLINE_SNIPPETS : STRUCTURE_SNIPPETS;
  const groups = new Map();
  for (const item of source) {
    if (!groups.has(item.category)) {
      groups.set(item.category, []);
    }
    groups.get(item.category).push({
      id: `component:${mode}:${item.key}`,
      label: item.label,
      kind: "component",
      sourceId: item.key,
      mode,
      needsCss: mode === "structure" && !!item.css,
    });
  }
  return [...groups].map(([id, actions]) => ({
    id: `component-${mode}-${id}`,
    label: id,
    mode,
    actions,
  }));
}

function templatePartSection(pageParts, context) {
  if (!context.isPageTemplate || !pageParts.length) return [];
  return [{
    id: "template-parts",
    label: "Template parts",
    mode: "template",
    actions: pageParts.map((part) => ({
      id: `template:${part.id}`,
      label: part.label,
      kind: "template-part",
      sourceId: part.id,
      previewHtml: part.html,
    })),
  }];
}

function appAccessoryAction(item, category = "") {
  return {
    id: `accessory:${item.key}`,
    label: item.label,
    kind: "accessory",
    sourceId: item.key,
    category,
  };
}

function appAccessorySections(context) {
  const sections = [];
  const recommended = accessoryRecommendations(context.accessoryContext);
  if (recommended.length) {
    sections.push({
      id: "recommended",
      label: "For this post",
      actions: recommended.map((item) => appAccessoryAction(item)),
    });
  }
  const common = APP_ACCESSORIES.filter((item) => item.common);
  if (common.length) {
    sections.push({
      id: "accessory-common",
      label: "常用",
      actions: common.map((item) => appAccessoryAction(item, "常用")),
    });
  }
  for (const category of [
    "文字",
    "图文",
    "旅途",
    "回忆",
    "词典",
  ]) {
    const actions = APP_ACCESSORIES
      .filter((item) => item.category === category)
      .map((item) => appAccessoryAction(item, category));
    if (actions.length) {
      sections.push({
        id: `accessory-${category}`,
        label: category,
        actions,
      });
    }
  }
  return sections;
}

export function buildPolishSections(tab, context, pageParts = []) {
  if (tab === "text") return wrapSection(context);
  if (tab === "insert") return htmlInsertSections();
  if (tab === "media") return [];
  if (tab === "components") {
    return [
      ...appAccessorySections(context),
      ...componentSections("inline"),
      ...componentSections("structure"),
      ...templatePartSection(pageParts, context),
    ];
  }
  return [];
}
