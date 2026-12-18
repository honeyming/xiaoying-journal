export const HTML_INSERT_ACTIONS = Object.freeze([
  { id: "lead", label: "Lead", kind: "insert", group: "Writing" },
  { id: "highlight", label: "Highlight", kind: "insert", group: "Writing" },
  { id: "closing", label: "Closing", kind: "insert", group: "Writing" },
  { id: "section", label: "Section", kind: "insert", group: "Structure" },
  { id: "steps", label: "Steps", kind: "insert", group: "Structure" },
  { id: "key-points", label: "Key points", kind: "insert", group: "Structure" },
  { id: "checklist", label: "Checklist", kind: "insert", group: "Structure" },
  { id: "columns", label: "Two cols", kind: "insert", group: "Structure" },
  { id: "columns-3", label: "Three cols", kind: "insert", group: "Structure" },
  { id: "table", label: "Table 2×2", kind: "insert", group: "Structure" },
  { id: "table-3x3", label: "Table 3×3", kind: "insert", group: "Structure" },
  { id: "table-4x3", label: "Table 4×3", kind: "insert", group: "Structure" },
  { id: "mind-map", label: "Mind map", kind: "insert", group: "Structure" },
  { id: "divider", label: "Divider", kind: "divider", group: "Structure" },
  { id: "quote-card", label: "Quote card", kind: "insert", group: "Emphasis" },
  { id: "callout", label: "Callout", kind: "insert", group: "Emphasis" },
  { id: "tip", label: "Tip", kind: "insert", group: "Emphasis" },
  { id: "caption", label: "Caption", kind: "insert", group: "Emphasis" },
  {
    id: "article-starter",
    label: "Article starter",
    kind: "article",
    group: "Template",
  },
]);

export const HTML_WRAP_ACTIONS = Object.freeze([
  { id: "callout", label: "Wrap as Callout", role: "callout" },
  { id: "quote-card", label: "Wrap as Quote card", role: "quote-card" },
  { id: "highlight", label: "Wrap as Highlight", role: "highlight" },
  { id: "link-card", label: "Wrap as Link card", role: "link-card" },
]);

export const CSS_QUICK_ACTIONS = Object.freeze({
  selection: Object.freeze([
    { id: "larger", label: "Larger", css: "font-size: 1.14em;" },
    { id: "smaller", label: "Smaller", css: "font-size: .92em;" },
    { id: "bold", label: "Bold", css: "font-weight: 650;" },
    { id: "light", label: "Light", css: "font-weight: 400;" },
    { id: "italic", label: "Italic", css: "font-style: italic;" },
    {
      id: "serif",
      label: "Serif",
      css:
        'font-family: "Noto Serif SC", Georgia, serif;',
    },
    { id: "rose", label: "Rose", css: "color: #9b4e67;" },
    { id: "ink", label: "Ink", css: "color: #332d2f;" },
    { id: "blue", label: "Blue", css: "color: #4f6b7a;" },
    { id: "green", label: "Green", css: "color: #5d6b50;" },
    {
      id: "highlight",
      label: "Highlight",
      css: "background: #f7e2e9;",
    },
    {
      id: "highlight-sand",
      label: "Sand",
      css: "background: #f5eddc;",
    },
    {
      id: "underline",
      label: "Underline",
      css: "text-decoration: underline;",
    },
    { id: "roomy", label: "Roomy", css: "line-height: 1.9;" },
    { id: "compact", label: "Compact", css: "line-height: 1.55;" },
    {
      id: "wide-letter",
      label: "Letter",
      css: "letter-spacing: .04em;",
    },
    { id: "clear", label: "Clear", css: "" },
  ]),
  block: Object.freeze([
    {
      id: "soft-card",
      label: "Soft card",
      css:
        "background: #fff7f9; border: 1px solid #ead7dd; " +
        "border-radius: 12px; padding: 12px 14px;",
    },
    {
      id: "outline",
      label: "Outline",
      css: "border: 1px solid #d9c7cb; padding: 10px 12px;",
    },
    {
      id: "rounded",
      label: "Rounded",
      css: "border-radius: 14px;",
    },
    {
      id: "roomier",
      label: "Roomier",
      css: "padding: 14px 16px; margin: .8em 0;",
    },
    {
      id: "centered",
      label: "Center",
      css: "text-align: center;",
    },
    { id: "muted", label: "Muted", css: "opacity: .82;" },
  ]),
});

export function htmlInsertAction(id) {
  return HTML_INSERT_ACTIONS.find((item) => item.id === id) || null;
}

export function htmlWrapAction(id) {
  return HTML_WRAP_ACTIONS.find((item) => item.id === id) || null;
}

export function cssQuickAction(scope, id) {
  const item = (CSS_QUICK_ACTIONS[scope] || [])
    .find((entry) => entry.id === id);
  return item ? { ...item, scope } : null;
}

export function mergeCssDeclarations(base, next) {
  const declarations = new Map();
  for (const source of [base, next]) {
    String(source || "")
      .split(";")
      .map((part) => part.trim())
      .filter(Boolean)
      .forEach((part) => {
        const separator = part.indexOf(":");
        if (separator <= 0) return;
        const property = part.slice(0, separator).trim().toLowerCase();
        const value = part.slice(separator + 1).trim();
        if (!property || !value) return;
        declarations.set(property, value);
      });
  }
  return [...declarations.entries()]
    .map(([property, value]) => `${property}: ${value};`)
    .join(" ");
}
