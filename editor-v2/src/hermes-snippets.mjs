import inlineData from "../data/inline_snippets.json" with { type: "json" };
import structureData from "../data/structure_snippets.json" with { type: "json" };
import { SVG_ACCESSORIES } from "./svg-accessories.mjs";

function freezeItem(item) {
  return Object.freeze(item);
}

export const INLINE_SNIPPETS = Object.freeze(
  inlineData.categories.flatMap((category) =>
    category.snippets.map((snippet) =>
      freezeItem({
        key: `inline:${snippet.id}`,
        mode: "inline",
        category: category.name,
        label: snippet.name,
        html: snippet.html,
        css: "",
      }),
    ),
  ),
);

export const STRUCTURE_SNIPPETS = Object.freeze(
  [
    ...structureData.categories.flatMap((category) =>
      category.variants.map((variant) =>
        freezeItem({
          key: `structure:${category.key}:${variant.id}`,
          mode: "structure",
          category: category.name,
          label: variant.name,
          html: variant.html,
          css: variant.css,
        }),
      ),
    ),
    ...SVG_ACCESSORIES,
  ],
);

export const SNIPPETS = Object.freeze([
  ...INLINE_SNIPPETS,
  ...STRUCTURE_SNIPPETS,
]);

export function findSnippet(key) {
  return SNIPPETS.find((item) => item.key === key) || null;
}

export function snippetCategories(mode) {
  const seen = new Set();
  return SNIPPETS.filter((item) => item.mode === mode).flatMap((item) => {
    if (seen.has(item.category)) return [];
    seen.add(item.category);
    return [{ key: item.category, name: item.category }];
  });
}

export function cssMarkerForSnippet(item) {
  return String(item?.key || "")
    .replace(/^structure:/, "")
    .replace(/^inline:/, "");
}
