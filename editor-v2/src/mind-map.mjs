export const MIND_MAP_VERSION = 1;
export const MIND_MAP_MAX_DEPTH = 11;
export const MIND_MAP_MAX_NODES = 200;
export const MIND_MAP_MAX_TEXT = 500;
export const MIND_MAP_MAX_IMAGE_CHARS = 70_000;
export const MIND_MAP_MAX_LABELS = 3;
export const MIND_MAP_MAX_LABEL_TEXT = 24;
export const MIND_MAP_PROGRESS_STEP = 5;
export const MIND_MAP_LAYOUTS = Object.freeze([
  { id: "right", label: "Logic right" },
  { id: "balanced", label: "Balanced" },
  { id: "org", label: "Org chart" },
  { id: "tree", label: "Directory" },
  { id: "timeline", label: "Timeline" },
  { id: "fishbone", label: "Fishbone" },
]);
const MIND_MAP_LAYOUT_IDS = new Set(
  MIND_MAP_LAYOUTS.map((layout) => layout.id),
);
export const MIND_MAP_TONES = Object.freeze([
  "rose",
  "peach",
  "amber",
  "mint",
  "sky",
  "violet",
  "slate",
]);

const MIND_MAP_TONE_COLORS = Object.freeze({
  rose: { accent: "#c97891", fill: "#fff1f5", text: "#73364a" },
  peach: { accent: "#d38f72", fill: "#fff3ec", text: "#764635" },
  amber: { accent: "#c6a153", fill: "#fff8e7", text: "#6f5524" },
  mint: { accent: "#6eaa93", fill: "#eef9f4", text: "#315e50" },
  sky: { accent: "#739fc3", fill: "#eef6fc", text: "#355b78" },
  violet: { accent: "#9b8bc4", fill: "#f4f1fb", text: "#554676" },
  slate: { accent: "#8d919d", fill: "#f2f3f5", text: "#4e535e" },
});

const NODE_ID_PATTERN = /^[A-Za-z0-9][A-Za-z0-9._:-]{0,39}$/;

function cleanText(value, fallback = "Untitled") {
  const text = String(value ?? "")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, MIND_MAP_MAX_TEXT);
  return text || fallback;
}

function cleanMindMapNote(value) {
  const note = String(value ?? "")
    .replace(/\r\n?/g, "\n")
    .replace(/[ \t]+/g, " ")
    .replace(/\n{3,}/g, "\n\n")
    .trim()
    .slice(0, 1_000);
  return note;
}

export function safeMindMapHref(value) {
  const href = String(value ?? "").trim().slice(0, 2_000);
  if (!href) return "";
  if (/^https?:\/\//i.test(href)) return href;
  if (/^mailto:/i.test(href)) return href;
  if (/^xiaoying:\/\/journal\//i.test(href)) return href;
  return "";
}

function safeMindMapImage(value) {
  const source =
    typeof value === "string"
      ? { src: value }
      : value && typeof value === "object" && !Array.isArray(value)
        ? value
        : null;
  if (!source) return null;
  const raw = String(source.src ?? "").replace(/\s+/g, "");
  if (!raw || raw.length > MIND_MAP_MAX_IMAGE_CHARS) return null;
  const match =
    /^data:image\/(jpeg|png|webp);base64,([A-Za-z0-9+/]+={0,2})$/i
      .exec(raw);
  if (!match || match[2].length % 4 === 1) return null;
  return {
    src:
      `data:image/${match[1].toLowerCase()};base64,` + match[2],
    alt:
      String(source.alt ?? "")
        .replace(/\s+/g, " ")
        .trim()
        .slice(0, 120) || "Topic image",
  };
}

function cleanMindMapTone(value) {
  const tone = String(value ?? "").trim().toLowerCase();
  return MIND_MAP_TONES.includes(tone) ? tone : "";
}

function cleanMindMapLabels(value) {
  const source = Array.isArray(value)
    ? value
    : String(value ?? "").split(/[,，;；\n]+/);
  const labels = [];
  const seen = new Set();
  for (const item of source) {
    const label = String(item ?? "")
      .replace(/^#+/, "")
      .replace(/\s+/g, " ")
      .trim()
      .slice(0, MIND_MAP_MAX_LABEL_TEXT);
    const key = label.toLocaleLowerCase();
    if (!label || seen.has(key)) continue;
    seen.add(key);
    labels.push(label);
    if (labels.length >= MIND_MAP_MAX_LABELS) break;
  }
  return labels;
}

function cleanMindMapProgress(value) {
  if (value === null || value === undefined || value === "") {
    return null;
  }
  const numeric = Number(value);
  if (!Number.isFinite(numeric)) return null;
  const clamped = Math.max(0, Math.min(100, numeric));
  return (
    Math.round(clamped / MIND_MAP_PROGRESS_STEP) *
    MIND_MAP_PROGRESS_STEP
  );
}

function nextGeneratedId(state) {
  let candidate = "";
  do {
    candidate = "n" + state.nextId;
    state.nextId += 1;
  } while (state.used.has(candidate));
  return candidate;
}

function normalizeNode(value, depth, state) {
  if (state.count >= MIND_MAP_MAX_NODES) return null;
  const source =
    value && typeof value === "object" && !Array.isArray(value)
      ? value
      : { text: value };
  let id = String(source.id || "").trim();
  if (
    !id ||
    !NODE_ID_PATTERN.test(id) ||
    state.used.has(id) ||
    (depth === 0 && id !== "root")
  ) {
    id = depth === 0 ? "root" : nextGeneratedId(state);
  }
  if (state.used.has(id)) id = nextGeneratedId(state);
  state.used.add(id);
  state.count += 1;
  const node = {
    id,
    text: cleanText(source.text),
    children: [],
  };
  if (depth === 0) {
    const layout = String(source.layout ?? "").trim().toLowerCase();
    if (MIND_MAP_LAYOUT_IDS.has(layout) && layout !== "right") {
      node.layout = layout;
    }
  }
  const note = cleanMindMapNote(source.note);
  if (note) node.note = note;
  const href = safeMindMapHref(source.href);
  if (href) node.href = href;
  const image = safeMindMapImage(source.image);
  if (image) node.image = image;
  const tone = cleanMindMapTone(source.tone);
  if (tone) node.tone = tone;
  const branchTone = cleanMindMapTone(source.branchTone);
  if (branchTone) node.branchTone = branchTone;
  if (source.emphasis === true) node.emphasis = true;
  const labels = cleanMindMapLabels(source.labels);
  if (labels.length) node.labels = labels;
  const progress = cleanMindMapProgress(source.progress);
  if (progress !== null) node.progress = progress;
  if (source.task === true) {
    node.task = true;
    if (source.done === true) node.done = true;
  }
  if (depth >= MIND_MAP_MAX_DEPTH) return node;
  const children = Array.isArray(source.children)
    ? source.children
    : [];
  for (const child of children) {
    const normalized = normalizeNode(child, depth + 1, state);
    if (!normalized) break;
    node.children.push(normalized);
  }
  if (node.children.length && source.collapsed === true) {
    node.collapsed = true;
  }
  return node;
}

function parseInput(input) {
  let value = input;
  if (typeof value === "string") {
    const source = value.trim();
    if (!source) return null;
    try {
      value = JSON.parse(source);
    } catch (_error) {
      return null;
    }
  }
  if (!value || typeof value !== "object" || Array.isArray(value)) {
    return null;
  }
  if (value.root && typeof value.root === "object") return value.root;
  if (value.type === "doc") return null;
  return value;
}

export function normalizeMindMap(input) {
  const parsed = parseInput(input);
  const state = { used: new Set(), nextId: 1, count: 0 };
  const root = normalizeNode(parsed || defaultMindMap(), 0, state);
  root.id = "root";
  return {
    version: MIND_MAP_VERSION,
    root,
  };
}

export function defaultMindMap(title = "主题") {
  return {
    version: MIND_MAP_VERSION,
    root: {
      id: "root",
      text: cleanText(title),
      children: [],
    },
  };
}

const TEMPLATE_DEFINITIONS = Object.freeze([
  {
    id: "brainstorm",
    name: "头脑风暴",
    outline:
      "问题是什么\n" +
      "  背景\n" +
      "  目标\n" +
      "可能的方案\n" +
      "  方案 A\n" +
      "  方案 B\n" +
      "  方案 C\n" +
      "下一步\n" +
      "  要验证的\n" +
      "  需要的帮助",
  },
  {
    id: "swot",
    name: "SWOT 分析",
    outline:
      "优势\n" +
      "  擅长什么\n" +
      "劣势\n" +
      "  需要改进什么\n" +
      "机会\n" +
      "  外部的有利因素\n" +
      "威胁\n" +
      "  外部的风险",
  },
  {
    id: "book",
    name: "读书笔记",
    outline:
      "作者与背景\n" +
      "核心观点\n" +
      "  观点一\n" +
      "  观点二\n" +
      "精彩摘录\n" +
      "我的思考\n" +
      "行动清单",
  },
  {
    id: "project",
    name: "项目计划",
    outline:
      "目标\n" +
      "  要达成的结果\n" +
      "  衡量标准\n" +
      "里程碑\n" +
      "  第一阶段\n" +
      "  第二阶段\n" +
      "  第三阶段\n" +
      "资源\n" +
      "  人员\n" +
      "  预算\n" +
      "风险\n" +
      "  可能的问题\n" +
      "  应对办法",
  },
  {
    id: "week",
    name: "一周计划",
    outline:
      "周一\n" +
      "周二\n" +
      "周三\n" +
      "周四\n" +
      "周五\n" +
      "周末",
  },
  {
    id: "decision",
    name: "决策分析",
    outline:
      "选项 A\n" +
      "  好处\n" +
      "  代价\n" +
      "选项 B\n" +
      "  好处\n" +
      "  代价\n" +
      "判断标准\n" +
      "最终选择",
  },
  {
    id: "trip",
    name: "旅行清单",
    outline:
      "行程\n" +
      "  交通\n" +
      "  住宿\n" +
      "行李\n" +
      "  证件\n" +
      "  衣物\n" +
      "  电子设备\n" +
      "预算\n" +
      "必去的地方",
  },
  {
    id: "goals",
    name: "年度目标",
    outline:
      "健康\n" +
      "学习\n" +
      "工作\n" +
      "家人与朋友\n" +
      "兴趣\n" +
      "财务",
  },
]);

export function mindMapTemplates() {
  return TEMPLATE_DEFINITIONS.map((template) => ({
    ...template,
  }));
}

export function mindMapTemplateTree(templateId) {
  const template = TEMPLATE_DEFINITIONS.find(
    (item) => item.id === templateId,
  );
  if (!template) return null;
  return mindMapFromOutline(template.name, template.outline);
}

export function applyMindMapTemplate(input, templateId) {
  const template = TEMPLATE_DEFINITIONS.find(
    (item) => item.id === templateId,
  );
  if (!template) return normalizeMindMap(input);
  const parsed = mindMapFromOutline(template.name, template.outline);
  const base = normalizeMindMap(input);
  const currentTitle = String(base.root.text || "").trim();
  if (
    currentTitle &&
    currentTitle !== "主题" &&
    currentTitle !== "Mind map"
  ) {
    parsed.root.text = currentTitle;
  }
  return normalizeMindMap(parsed);
}

export function mindMapStorage(input) {
  return JSON.stringify(normalizeMindMap(input));
}

export function encodeMindMapTree(input) {
  return encodeURIComponent(mindMapStorage(input));
}

export function decodeMindMapTree(encoded) {
  const raw = String(encoded || "").trim();
  if (!raw) return normalizeMindMap(defaultMindMap());
  let decoded = raw;
  try {
    decoded = decodeURIComponent(raw);
  } catch (_error) {}
  return normalizeMindMap(decoded);
}

export function mindMapFromOutline(title, outline) {
  const root = {
    id: "root",
    text: cleanText(title),
    children: [],
  };
  const stack = [root];
  let nextId = 1;
  String(outline || "")
    .split(/\r?\n/)
    .forEach((raw) => {
      const line = String(raw || "").trimEnd();
      if (!line.trim()) return;
      const heading = line.match(/^(#{1,6})\s+(.+)$/);
      const bullet = line.match(/^(\s*)[-*+]\s+(.+)$/);
      let depth = 1;
      let text = "";
      if (heading) {
        depth = Math.max(1, heading[1].length);
        text = heading[2];
      } else if (bullet) {
        const spaces = bullet[1].replace(/\t/g, "  ").length;
        depth = Math.max(1, Math.floor(spaces / 2) + 1);
        text = bullet[2];
      } else {
        const spaces = (
          line.match(/^\s*/)?.[0] || ""
        ).replace(/\t/g, "  ").length;
        depth = Math.max(1, Math.floor(spaces / 2) + 1);
        text = line.trim();
      }
      const parentDepth = Math.min(
        Math.max(0, depth - 1),
        stack.length - 1,
        MIND_MAP_MAX_DEPTH - 1,
      );
      const node = {
        id: "n" + nextId,
        text: cleanText(text),
        children: [],
      };
      nextId += 1;
      stack[parentDepth].children.push(node);
      stack.splice(parentDepth + 1, stack.length, node);
    });
  return normalizeMindMap({ root });
}

export function mindMapOutline(input) {
  const tree = normalizeMindMap(input);
  const lines = [];
  function visit(node, depth) {
    if (depth > 0) {
      lines.push("  ".repeat(depth - 1) + "- " + node.text);
    }
    node.children.forEach((child) => visit(child, depth + 1));
  }
  visit(tree.root, 0);
  return lines.join("\n");
}

export function mindMapPlainText(input) {
  const tree = normalizeMindMap(input);
  const parts = [];
  function visit(node) {
    parts.push(node.text);
    node.children.forEach(visit);
  }
  visit(tree.root);
  return parts.join(" · ");
}

export function mindMapDescendantCount(input) {
  const node =
    input && typeof input === "object" && Array.isArray(input.children)
      ? input
      : null;
  if (!node) return 0;
  return node.children.reduce(
    (total, child) =>
      total + 1 + mindMapDescendantCount(child),
    0,
  );
}

function nodeSpec(
  node,
  depth,
  inheritedTone = "",
  position = null,
  flat = false,
) {
  const children = node.children || [];
  const effectiveTone = node.tone || inheritedTone || "";
  const childTone = node.branchTone || inheritedTone || "";
  const collapsed = node.collapsed === true && children.length > 0;
  const hiddenCount = collapsed
    ? mindMapDescendantCount(node)
    : 0;
  const label = node.href
    ? [
        "a",
        {
          class: "sm-label sm-link",
          href: node.href,
          target: "_blank",
          rel: "noopener noreferrer",
        },
        node.text,
      ]
    : ["span", { class: "sm-label" }, node.text];
  const labels = node.labels?.length
    ? [
        [
          "span",
          { class: "sm-label-chips" },
          ...node.labels.map((labelText) => [
            "span",
            { class: "sm-label-chip" },
            labelText,
          ]),
        ],
      ]
    : [];
  const progress = Number.isInteger(node.progress)
    ? [
        [
          "span",
          {
            class: "sm-progress",
            "data-progress": String(node.progress),
            role: "progressbar",
            "aria-label": "Topic progress",
            "aria-valuemin": "0",
            "aria-valuemax": "100",
            "aria-valuenow": String(node.progress),
          },
          [
            "span",
            { class: "sm-progress-track" },
            ["span", { class: "sm-progress-fill" }, ""],
          ],
        ],
      ]
    : [];
  const labelWrap = [
    "div",
    {
      class:
        "sm-label-wrap" +
        (node.task === true && node.done === true
          ? " sm-task-done"
          : ""),
    },
    label,
    ...labels,
    ...progress,
    ...(node.note
      ? [["span", { class: "sm-note" }, node.note]]
      : []),
  ];
  const task = node.task === true
    ? [
        [
          "button",
          {
            class: "sm-check",
            type: "button",
            "data-mind-map-task": node.id,
            "aria-pressed": String(node.done === true),
            "aria-label":
              node.done === true
                ? "Mark task not done"
                : "Mark task done",
          },
          node.done === true ? "✓" : "○",
        ],
      ]
    : [];
  const image = node.image
    ? [
        [
          "img",
          {
            class: "sm-node-image",
            src: node.image.src,
            alt: node.image.alt,
            width: "26",
            height: "26",
          },
          "",
        ],
      ]
    : [];
  return [
    "div",
    {
      class:
        "sm-node " +
        (depth === 0
          ? "sm-root"
          : depth === 1
            ? "sm-branch"
            : "sm-leaf") +
        (collapsed ? " sm-collapsed" : "") +
        (node.emphasis === true ? " sm-emphasis" : "") +
        (position ? " sm-canvas-node" : ""),
      role: "treeitem",
      "aria-level": String(depth + 1),
      "data-node-id": node.id,
      ...(effectiveTone ? { "data-tone": effectiveTone } : {}),
      ...(position
        ? {
            style: "left:" + position.x + "px;top:" + position.y + "px",
          }
        : {}),
      ...(children.length
        ? { "aria-expanded": String(!collapsed) }
        : {}),
    },
    ...task,
    ["span", { class: "sm-dot", "aria-hidden": "true" }, ""],
    ...image,
    labelWrap,
    children.length
      ? [
          "button",
          {
            class: "sm-toggle",
            type: "button",
            "data-mind-map-toggle": node.id,
            "aria-label": collapsed
              ? "Expand " + hiddenCount + " hidden topics"
              : "Collapse branch",
          },
          collapsed ? String(hiddenCount) : "−",
        ]
      : ["span", { class: "sm-no-children" }, ""],
    ...(children.length && !collapsed && !flat
      ? [
          [
            "div",
            {
              class: "sm-children",
              role: "group",
              ...(childTone
                ? { "data-branch-tone": childTone }
                : {}),
            },
            ...children.map((child) =>
              nodeSpec(child, depth + 1, childTone),
            ),
          ],
        ]
      : []),
  ];
}

export function mindMapDomSpec(input) {
  const tree = normalizeMindMap(input);
  const layout = mindMapLayout(tree);
  if (layout !== "right") {
    return mindMapCanvasDomSpec(tree, layout);
  }
  return [
    "div",
    {
      class: "sm-inner",
      role: "tree",
      "aria-label": "Mind map: " + tree.root.text,
    },
    nodeSpec(tree.root, 0),
  ];
}

function escapeHtml(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function nodeHtml(
  node,
  depth,
  inheritedTone = "",
  position = null,
  flat = false,
) {
  const effectiveTone = node.tone || inheritedTone || "";
  const childTone = node.branchTone || inheritedTone || "";
  const className =
    "sm-node " +
    (depth === 0
      ? "sm-root"
      : depth === 1
        ? "sm-branch"
        : "sm-leaf") +
    (node.collapsed === true ? " sm-collapsed" : "") +
    (node.emphasis === true ? " sm-emphasis" : "") +
    (position ? " sm-canvas-node" : "");
  const children = node.children || [];
  const label = node.href
    ? `<a class="sm-label sm-link" href="${escapeHtml(node.href)}" ` +
      'target="_blank" rel="noopener noreferrer">' +
      escapeHtml(node.text) +
      "</a>"
    : `<span class="sm-label">${escapeHtml(node.text)}</span>`;
  const note = node.note
    ? `<span class="sm-note">${escapeHtml(node.note)}</span>`
    : "";
  const labels = node.labels?.length
    ? '<span class="sm-label-chips">' +
      node.labels
        .map(
          (labelText) =>
            `<span class="sm-label-chip">${escapeHtml(labelText)}</span>`,
        )
        .join("") +
      "</span>"
    : "";
  const progress = Number.isInteger(node.progress)
    ? '<span class="sm-progress" data-progress="' +
      node.progress +
      '" role="progressbar" aria-label="Topic progress" ' +
      'aria-valuemin="0" aria-valuemax="100" aria-valuenow="' +
      node.progress +
      '"><span class="sm-progress-track">' +
      '<span class="sm-progress-fill"></span></span></span>'
    : "";
  const task = node.task === true
    ? '<button class="sm-check" type="button" ' +
      `data-mind-map-task="${escapeHtml(node.id)}" ` +
      `aria-pressed="${node.done === true}" ` +
      `aria-label="${
        node.done === true ? "Mark task not done" : "Mark task done"
      }">` +
      (node.done === true ? "✓" : "○") +
      "</button>"
    : "";
  const image = node.image
    ? '<img class="sm-node-image" src="' +
      escapeHtml(node.image.src) +
      '" alt="' +
      escapeHtml(node.image.alt) +
      '" width="26" height="26">'
    : "";
  const labelWrap =
    '<div class="sm-label-wrap' +
    (node.task === true && node.done === true
      ? " sm-task-done"
      : "") +
    '">' +
    label +
    labels +
    progress +
    note +
    "</div>";
  return (
    `<div class="${className}" role="treeitem" ` +
    `aria-level="${depth + 1}" ` +
    `data-node-id="${escapeHtml(node.id)}"` +
    (position
      ? ` style="left:${position.x}px;top:${position.y}px"`
      : "") +
    (effectiveTone
      ? ` data-tone="${escapeHtml(effectiveTone)}"`
      : "") +
    (children.length
      ? ` aria-expanded="${node.collapsed === true ? "false" : "true"}"`
      : "") +
    ">" +
    task +
    '<span class="sm-dot" aria-hidden="true"></span>' +
    image +
    labelWrap +
    (children.length
      ? '<button class="sm-toggle" type="button" ' +
        `data-mind-map-toggle="${escapeHtml(node.id)}" ` +
        `aria-label="${
          node.collapsed === true
            ? "Expand " + mindMapDescendantCount(node) + " hidden topics"
            : "Collapse branch"
        }">` +
        (node.collapsed === true
          ? String(mindMapDescendantCount(node))
          : "−") +
        "</button>" +
        (node.collapsed === true || flat
          ? ""
          : '<div class="sm-children" role="group"' +
            (childTone
              ? ` data-branch-tone="${escapeHtml(childTone)}">`
              : ">") +
            children
              .map((child) => nodeHtml(child, depth + 1, childTone))
              .join("") +
            "</div>")
      : '<span class="sm-no-children"></span>') +
    "</div>"
  );
}

export function mindMapHtml(input) {
  const tree = normalizeMindMap(input);
  const layout = mindMapLayout(tree);
  if (layout !== "right") {
    return mindMapCanvasHtml(tree, layout);
  }
  return (
    '<div class="sm-inner" role="tree" aria-label="Mind map: ' +
    escapeHtml(tree.root.text) +
    '">' +
    nodeHtml(tree.root, 0) +
    "</div>"
  );
}

function mindMapLayout(tree) {
  const layout = String(tree?.root?.layout || "right").toLowerCase();
  return MIND_MAP_LAYOUT_IDS.has(layout) ? layout : "right";
}

function visibleMindChildren(node) {
  return node.collapsed === true ? [] : node.children || [];
}

export function mindMapReview(input) {
  const tree = normalizeMindMap(input);
  const stats = {
    nodeCount: 0,
    maxDepth: 0,
    leafCount: 0,
    branches: tree.root.children.length,
    tasks: 0,
    doneTasks: 0,
    notes: 0,
    labels: 0,
    images: 0,
    longTopics: 0,
    placeholders: 0,
  };
  let widest = null;
  const visit = (node, depth) => {
    stats.nodeCount += 1;
    stats.maxDepth = Math.max(stats.maxDepth, depth);
    if (!node.children.length) stats.leafCount += 1;
    if (node.task === true) {
      stats.tasks += 1;
      if (node.done === true) stats.doneTasks += 1;
    }
    if (node.note) stats.notes += 1;
    if (node.labels?.length) stats.labels += node.labels.length;
    if (node.image) stats.images += 1;
    if (Array.from(node.text).length > 36) stats.longTopics += 1;
    if (
      depth > 0 &&
      (node.text === "新主题" || node.text === "主题" ||
        /^Untitled$/i.test(node.text))
    ) {
      stats.placeholders += 1;
    }
    if (
      depth > 0 &&
      (!widest ||
        node.children.length > widest.children.length ||
        (node.children.length === widest.children.length &&
          mindMapDescendantCount(node) > mindMapDescendantCount(widest)))
    ) {
      widest = node;
    }
    node.children.forEach((child) => visit(child, depth + 1));
  };
  visit(tree.root, 0);

  const layout = mindMapLayout(tree);
  let preferredLayout = "right";
  if (stats.maxDepth <= 2 && stats.branches >= 4) {
    preferredLayout = "org";
  } else if (stats.maxDepth >= 3 && stats.nodeCount >= 8) {
    preferredLayout = "balanced";
  } else if (stats.branches >= 5) {
    preferredLayout = "timeline";
  }
  const proposals = [];
  if (preferredLayout !== layout) {
    const label =
      MIND_MAP_LAYOUTS.find((item) => item.id === preferredLayout)?.label ||
      preferredLayout;
    proposals.push({
      id: "layout-" + preferredLayout,
      kind: "layout",
      title: "Switch to " + label,
      detail:
        stats.branches >= 4 && stats.maxDepth <= 2
          ? "Four or more parallel branches fit a top-down overview."
          : "This shape is easier to scan with the recommended structure.",
      operations: [{ action: "set_layout", layout: preferredLayout }],
    });
  }
  if (
    widest &&
    widest.children.length >= 4 &&
    widest.collapsed !== true
  ) {
    proposals.push({
      id: "collapse-" + widest.id,
      kind: "collapse",
      title: "Collapse “" + widest.text + "”",
      detail:
        "Hide " + mindMapDescendantCount(widest) +
        " descendants to focus on the main branches.",
      operations: [
        { action: "collapse", nodeId: widest.id, collapsed: true },
      ],
    });
  }
  const findings = [];
  if (stats.tasks > 0) {
    const open = stats.tasks - stats.doneTasks;
    findings.push({
      kind: open > 0 ? "attention" : "positive",
      text:
        open > 0
          ? open + " of " + stats.tasks + " tasks are still open."
          : "All " + stats.tasks + " tasks are complete.",
    });
  }
  if (stats.longTopics > 0) {
    findings.push({
      kind: "attention",
      text:
        stats.longTopics +
        (stats.longTopics === 1
          ? " topic is longer than 36 characters."
          : " topics are longer than 36 characters."),
    });
  }
  if (stats.placeholders > 0) {
    findings.push({
      kind: "attention",
      text:
        stats.placeholders +
        (stats.placeholders === 1
          ? " placeholder topic still needs a name."
          : " placeholder topics still need names."),
    });
  }
  if (!findings.length) {
    findings.push({
      kind: "positive",
      text: "No open tasks, placeholders or overlong topics detected.",
    });
  }
  return {
    ok: true,
    source: "Local structure rules",
    layout,
    stats,
    summary:
      stats.nodeCount +
      " topics across " +
      (stats.maxDepth + 1) +
      " levels · " +
      stats.branches +
      " main " +
      (stats.branches === 1 ? "branch" : "branches"),
    findings: findings.slice(0, 4),
    proposals: proposals.slice(0, 3),
  };
}

function canvasNodeMetrics(node) {
  const taskWidth = node.task === true ? 18 : 0;
  const imageWidth = node.image ? 26 : 0;
  const linkWidth = node.href ? 14 : 0;
  const toggleWidth = node.children?.length ? 34 : 0;
  const textWidth =
    approxTextWidth(node.text, 12) +
    22 +
    taskWidth +
    imageWidth +
    linkWidth +
    toggleWidth;
  const labelWidth = node.labels?.length
    ? node.labels.reduce(
        (total, label) => total + approxTextWidth(label, 9) + 12,
        0,
      ) +
      Math.max(0, node.labels.length - 1) * 3 +
      8
    : 0;
  const noteLines = node.note ? node.note.split("\n") : [];
  const noteWidth = noteLines.length
    ? Math.max(...noteLines.map((line) => approxTextWidth(line, 10))) + 18
    : 0;
  const width = Math.max(
    64,
    Math.min(230, Math.max(textWidth, labelWidth, noteWidth)),
  );
  const height =
    30 +
    (node.labels?.length ? 17 : 0) +
    (Number.isInteger(node.progress) ? 8 : 0) +
    Math.min(6, noteLines.length) * 13;
  return { width: Math.ceil(width), height: Math.ceil(height) };
}

function toneStroke(tone) {
  return (
    MIND_MAP_TONE_COLORS[tone]?.accent ||
    "#d6b1bd"
  );
}

function canvasPath(kind, points) {
  const round = (value) => Math.round(value * 100) / 100;
  const [x1, y1, x2, y2] = points.map(round);
  if (kind === "curve-h") {
    const middle = round((x1 + x2) / 2);
    return (
      `M ${x1} ${y1} C ${middle} ${y1}, ` +
      `${middle} ${y2}, ${x2} ${y2}`
    );
  }
  if (kind === "curve-v") {
    const middle = round((y1 + y2) / 2);
    return (
      `M ${x1} ${y1} C ${x1} ${middle}, ` +
      `${x2} ${middle}, ${x2} ${y2}`
    );
  }
  if (kind === "directory") {
    return `M ${x1} ${y1} V ${y2} H ${x2}`;
  }
  return `M ${x1} ${y1} L ${x2} ${y2}`;
}

function finalizeCanvasLayout(
  rawEntries,
  rawEdges,
  rawAxes,
  layout,
) {
  const padding = 28;
  const points = rawEntries.flatMap((entry) => [
    [entry.x, entry.y],
    [entry.x + entry.width, entry.y + entry.height],
  ]);
  [...rawEdges, ...rawAxes].forEach((edge) => {
    for (let index = 0; index < edge.points.length; index += 2) {
      points.push([edge.points[index], edge.points[index + 1]]);
    }
  });
  const minX = Math.min(...points.map((point) => point[0]));
  const minY = Math.min(...points.map((point) => point[1]));
  const maxX = Math.max(...points.map((point) => point[0]));
  const maxY = Math.max(...points.map((point) => point[1]));
  const dx = padding - minX;
  const dy = padding - minY;
  const nodes = rawEntries.map((entry) => ({
    ...entry,
    x: Math.round((entry.x + dx) * 100) / 100,
    y: Math.round((entry.y + dy) * 100) / 100,
  }));
  const links = [...rawAxes, ...rawEdges].map((edge) => {
    const shifted = edge.points.slice();
    for (let index = 0; index < shifted.length; index += 2) {
      shifted[index] = shifted[index] + dx;
      shifted[index + 1] = shifted[index + 1] + dy;
    }
    return {
      kind: edge.kind,
      tone: edge.tone || "",
      color: toneStroke(edge.tone),
      path: canvasPath(edge.kind, shifted),
    };
  });
  return {
    layout,
    width: Math.ceil(maxX - minX + padding * 2),
    height: Math.ceil(maxY - minY + padding * 2),
    nodes,
    links,
  };
}

export function mindMapLayoutSpec(input) {
  const tree = normalizeMindMap(input);
  const layout = mindMapLayout(tree);
  const metricCache = new Map();
  const metrics = (node) => {
    if (!metricCache.has(node.id)) {
      metricCache.set(node.id, canvasNodeMetrics(node));
    }
    return metricCache.get(node.id);
  };
  const entries = [];
  const edges = [];
  const axes = [];
  const addEntry = (node, depth, x, y, inheritedTone) => {
    const size = metrics(node);
    const entry = {
      id: node.id,
      node,
      depth,
      x,
      y,
      width: size.width,
      height: size.height,
      effectiveTone: node.tone || inheritedTone || "",
      childTone: node.branchTone || inheritedTone || "",
    };
    entries.push(entry);
    return entry;
  };
  if (layout === "right") {
    return null;
  }
  const root = tree.root;
  if (layout === "balanced") {
    const gapX = 42;
    const gapY = 14;
    const rootEntry = addEntry(
      root,
      0,
      -metrics(root).width / 2,
      -metrics(root).height / 2,
      "",
    );
    const heights = new Map();
    const subtreeHeight = (node) => {
      if (heights.has(node.id)) return heights.get(node.id);
      const children = visibleMindChildren(node);
      const own = metrics(node).height;
      const childrenHeight = children.length
        ? children.reduce(
            (total, child) => total + subtreeHeight(child),
            0,
          ) +
          gapY * (children.length - 1)
        : 0;
      const height = Math.max(own, childrenHeight);
      heights.set(node.id, height);
      return height;
    };
    const placeSide = (node, parent, direction, top, depth, inheritedTone) => {
      const size = metrics(node);
      const height = subtreeHeight(node);
      const x =
        direction === "right"
          ? parent.x + parent.width + gapX
          : parent.x - gapX - size.width;
      const entry = addEntry(
        node,
        depth,
        x,
        top + (height - size.height) / 2,
        inheritedTone,
      );
      const children = visibleMindChildren(node);
      const childrenHeight = children.length
        ? children.reduce(
            (total, child) => total + subtreeHeight(child),
            0,
          ) +
          gapY * (children.length - 1)
        : 0;
      let childTop = top + (height - childrenHeight) / 2;
      children.forEach((child) => {
        const childEntry = placeSide(
          child,
          entry,
          direction,
          childTop,
          depth + 1,
          entry.childTone,
        );
        edges.push({
          kind: "curve-h",
          tone: entry.childTone,
          points:
            direction === "right"
              ? [
                  entry.x + entry.width,
                  entry.y + entry.height / 2,
                  childEntry.x,
                  childEntry.y + childEntry.height / 2,
                ]
              : [
                  entry.x,
                  entry.y + entry.height / 2,
                  childEntry.x + childEntry.width,
                  childEntry.y + childEntry.height / 2,
                ],
        });
        childTop += subtreeHeight(child) + gapY;
      });
      return entry;
    };
    const visible = visibleMindChildren(root);
    const sides = [
      visible.filter((_, index) => index % 2 === 0),
      visible.filter((_, index) => index % 2 === 1),
    ];
    sides.forEach((group, sideIndex) => {
      if (!group.length) return;
      const total =
        group.reduce((sum, child) => sum + subtreeHeight(child), 0) +
        gapY * (group.length - 1);
      let top = -total / 2;
      group.forEach((child) => {
        const childEntry = placeSide(
          child,
          rootEntry,
          sideIndex === 0 ? "right" : "left",
          top,
          1,
          rootEntry.childTone,
        );
        edges.push({
          kind: "curve-h",
          tone: rootEntry.childTone,
          points:
            sideIndex === 0
              ? [
                  rootEntry.x + rootEntry.width,
                  rootEntry.y + rootEntry.height / 2,
                  childEntry.x,
                  childEntry.y + childEntry.height / 2,
                ]
              : [
                  rootEntry.x,
                  rootEntry.y + rootEntry.height / 2,
                  childEntry.x + childEntry.width,
                  childEntry.y + childEntry.height / 2,
                ],
        });
        top += subtreeHeight(child) + gapY;
      });
    });
    return finalizeCanvasLayout(entries, edges, axes, layout);
  }
  if (layout === "org") {
    const gapX = 30;
    const gapY = 54;
    const widths = new Map();
    const subtreeWidth = (node) => {
      if (widths.has(node.id)) return widths.get(node.id);
      const children = visibleMindChildren(node);
      const own = metrics(node).width;
      const childrenWidth = children.length
        ? children.reduce(
            (total, child) => total + subtreeWidth(child),
            0,
          ) +
          gapX * (children.length - 1)
        : 0;
      const width = Math.max(own, childrenWidth);
      widths.set(node.id, width);
      return width;
    };
    const placeOrg = (node, left, top, depth, inheritedTone) => {
      const size = metrics(node);
      const width = subtreeWidth(node);
      const entry = addEntry(
        node,
        depth,
        left + (width - size.width) / 2,
        top,
        inheritedTone,
      );
      const children = visibleMindChildren(node);
      if (!children.length) return entry;
      const childrenWidth =
        children.reduce(
          (total, child) => total + subtreeWidth(child),
          0,
        ) +
        gapX * (children.length - 1);
      let cursor = left + (width - childrenWidth) / 2;
      children.forEach((child) => {
        const childEntry = placeOrg(
          child,
          cursor,
          top + size.height + gapY,
          depth + 1,
          entry.childTone,
        );
        edges.push({
          kind: "curve-v",
          tone: entry.childTone,
          points: [
            entry.x + entry.width / 2,
            entry.y + entry.height,
            childEntry.x + childEntry.width / 2,
            childEntry.y,
          ],
        });
        cursor += subtreeWidth(child) + gapX;
      });
      return entry;
    };
    placeOrg(root, 0, 0, 0, "");
    return finalizeCanvasLayout(entries, edges, axes, layout);
  }
  if (layout === "tree") {
    const indent = 24;
    const gapY = 9;
    const heights = new Map();
    const widths = new Map();
    const measure = (node) => {
      if (heights.has(node.id)) return;
      const size = metrics(node);
      const children = visibleMindChildren(node);
      let height = size.height;
      let width = size.width;
      if (children.length) {
        children.forEach(measure);
        height +=
          12 +
          children.reduce(
            (total, child) => total + heights.get(child.id),
            0,
          ) +
          gapY * (children.length - 1);
        width = Math.max(
          width,
          indent +
            Math.max(...children.map((child) => widths.get(child.id))),
        );
      }
      heights.set(node.id, height);
      widths.set(node.id, width);
    };
    measure(root);
    const placeTree = (node, left, top, depth, inheritedTone) => {
      const size = metrics(node);
      const entry = addEntry(node, depth, left, top, inheritedTone);
      let cursor = top + size.height + 12;
      visibleMindChildren(node).forEach((child) => {
        const childEntry = placeTree(
          child,
          left + indent,
          cursor,
          depth + 1,
          entry.childTone,
        );
        edges.push({
          kind: "directory",
          tone: entry.childTone,
          points: [
            entry.x + 10,
            entry.y + entry.height,
            childEntry.x,
            childEntry.y + 11,
          ],
        });
        cursor += heights.get(child.id) + gapY;
      });
      return entry;
    };
    placeTree(root, 0, 0, 0, "");
    return finalizeCanvasLayout(entries, edges, axes, layout);
  }
  if (layout === "timeline") {
    const gapX = 34;
    const gapY = 8;
    const widths = new Map();
    const heights = new Map();
    const measure = (node) => {
      if (heights.has(node.id)) return;
      const size = metrics(node);
      const children = visibleMindChildren(node);
      let width = size.width;
      let height = size.height;
      if (children.length) {
        children.forEach(measure);
        width = Math.max(
          width,
          18 + Math.max(...children.map((child) => widths.get(child.id))),
        );
        height +=
          20 +
          children.reduce(
            (total, child) => total + heights.get(child.id),
            0,
          ) +
          gapY * (children.length - 1);
      }
      widths.set(node.id, width);
      heights.set(node.id, height);
    };
    const rootSize = metrics(root);
    const branches = visibleMindChildren(root);
    branches.forEach(measure);
    const totalWidth = branches.length
      ? branches.reduce(
          (total, child) => total + widths.get(child.id),
          0,
        ) +
        gapX * (branches.length - 1)
      : rootSize.width;
    const rootEntry = addEntry(
      root,
      0,
      Math.max(0, (totalWidth - rootSize.width) / 2),
      0,
      "",
    );
    const branchesTop = rootSize.height + 54;
    let cursor = 0;
    const centers = [];
    const placeTimeline = (
      node,
      columnLeft,
      top,
      depth,
      inheritedTone,
      center,
    ) => {
      const size = metrics(node);
      const width = widths.get(node.id);
      const entry = addEntry(
        node,
        depth,
        columnLeft + (center ? (width - size.width) / 2 : 0),
        top,
        inheritedTone,
      );
      let childTop = top + size.height + 20;
      visibleMindChildren(node).forEach((child) => {
        const childEntry = placeTimeline(
          child,
          columnLeft + 18,
          childTop,
          depth + 1,
          entry.childTone,
          false,
        );
        edges.push({
          kind: "curve-v",
          tone: entry.childTone,
          points: [
            entry.x + entry.width / 2,
            entry.y + entry.height,
            childEntry.x + childEntry.width / 2,
            childEntry.y,
          ],
        });
        childTop += heights.get(child.id) + gapY;
      });
      return entry;
    };
    branches.forEach((child, index) => {
      const entry = placeTimeline(
        child,
        cursor,
        branchesTop,
        1,
        rootEntry.childTone,
        true,
      );
      edges.push({
        kind: "curve-v",
        tone: rootEntry.childTone,
        points: [
          rootEntry.x + rootEntry.width / 2,
          rootEntry.y + rootEntry.height,
          entry.x + entry.width / 2,
          entry.y,
        ],
      });
      centers.push(entry.x + entry.width / 2);
      cursor += widths.get(child.id) + gapX;
      if (index === branches.length - 1) {
        // Keep the last center for the axis below.
      }
    });
    if (centers.length > 1) {
      const axisY = branchesTop + metrics(branches[0]).height / 2;
      axes.push({
        kind: "straight",
        tone: "",
        points: [
          centers[0],
          axisY,
          centers[centers.length - 1],
          axisY,
        ],
      });
    }
    return finalizeCanvasLayout(entries, edges, axes, layout);
  }
  if (layout === "fishbone") {
    const columnGap = 38;
    const rootSize = metrics(root);
    const branches = visibleMindChildren(root);
    const widths = new Map();
    const measure = (node) => {
      if (widths.has(node.id)) return widths.get(node.id);
      const width = Math.max(
        metrics(node).width,
        ...visibleMindChildren(node).map(measure),
      );
      widths.set(node.id, width);
      return width;
    };
    branches.forEach(measure);
    const totalColumns = branches.length
      ? branches.reduce(
          (total, child) => total + widths.get(child.id),
          0,
        ) +
        columnGap * (branches.length - 1)
      : rootSize.width;
    const rootX = totalColumns + 46;
    const rootEntry = addEntry(
      root,
      0,
      rootX,
      -rootSize.height / 2,
      "",
    );
    let cursor = 0;
    const attachments = [];
    branches.forEach((child, index) => {
      const size = metrics(child);
      const columnWidth = widths.get(child.id);
      const centerX = cursor + columnWidth / 2;
      const side = index % 2 === 0 ? -1 : 1;
      const entry = addEntry(
        child,
        1,
        centerX - size.width / 2,
        side < 0 ? -66 - size.height : 66,
        rootEntry.childTone,
      );
      const attachmentX = Math.min(rootX - 24, centerX);
      attachments.push(attachmentX);
      edges.push({
        kind: "straight",
        tone: entry.childTone,
        points: [
          attachmentX,
          0,
          entry.x + entry.width / 2,
          side < 0 ? entry.y + entry.height : entry.y,
        ],
      });
      const direction = { value: side < 0 ? entry.y : entry.y + entry.height };
      const placeCauses = (
        parent,
        kids,
        depth,
        inheritedTone,
      ) => {
        kids.forEach((kid) => {
          const kidSize = metrics(kid);
          const y =
            side < 0
              ? direction.value - 18 - kidSize.height
              : direction.value + 18;
          const kidEntry = addEntry(
            kid,
            depth,
            parent.x + (parent.width - kidSize.width) / 2,
            y,
            inheritedTone,
          );
          edges.push({
            kind: "curve-v",
            tone: parent.childTone,
            points:
              side < 0
                ? [
                    parent.x + parent.width / 2,
                    parent.y,
                    kidEntry.x + kidEntry.width / 2,
                    kidEntry.y + kidEntry.height,
                  ]
                : [
                    parent.x + parent.width / 2,
                    parent.y + parent.height,
                    kidEntry.x + kidEntry.width / 2,
                    kidEntry.y,
                  ],
          });
          direction.value =
            side < 0 ? kidEntry.y : kidEntry.y + kidEntry.height;
          placeCauses(
            kidEntry,
            visibleMindChildren(kid),
            depth + 1,
            kidEntry.childTone,
          );
        });
      };
      placeCauses(
        entry,
        visibleMindChildren(child),
        2,
        entry.childTone,
      );
      cursor += columnWidth + columnGap;
    });
    const spineStart = attachments.length
      ? Math.max(0, Math.min(...attachments) - 34)
      : 0;
    axes.push({
      kind: "straight",
      tone: "",
      points: [spineStart, 0, rootX, 0],
    });
    return finalizeCanvasLayout(entries, edges, axes, layout);
  }
  return null;
}

function mindMapCanvasDomSpec(tree, layout) {
  const spec = mindMapLayoutSpec(tree);
  return [
    "div",
    {
      class: "sm-inner sm-canvas-layout sm-layout-" + layout,
      role: "tree",
      "aria-label": "Mind map: " + tree.root.text,
      style: "width:" + spec.width + "px;height:" + spec.height + "px",
    },
    [
      "svg",
      {
        class: "sm-links",
        width: String(spec.width),
        height: String(spec.height),
        viewBox: "0 0 " + spec.width + " " + spec.height,
        "aria-hidden": "true",
      },
      ...spec.links.map((link) => [
        "path",
        {
          d: link.path,
          fill: "none",
          stroke: link.color,
          "stroke-width": link.kind === "straight" ? "1.3" : "1.4",
          "stroke-linecap": "round",
        },
      ]),
    ],
    ...spec.nodes.map((entry) =>
      nodeSpec(
        entry.node,
        entry.depth,
        entry.effectiveTone,
        { x: entry.x, y: entry.y },
        true,
      ),
    ),
  ];
}

function mindMapCanvasHtml(tree, layout) {
  const spec = mindMapLayoutSpec(tree);
  const links = spec.links
    .map(
      (link) =>
        '<path d="' +
        escapeHtml(link.path) +
        '" fill="none" stroke="' +
        link.color +
        '" stroke-width="' +
        (link.kind === "straight" ? "1.3" : "1.4") +
        '" stroke-linecap="round"></path>',
    )
    .join("");
  return (
    '<div class="sm-inner sm-canvas-layout sm-layout-' +
    layout +
    '" role="tree" aria-label="Mind map: ' +
    escapeHtml(tree.root.text) +
    '" style="width:' +
    spec.width +
    "px;height:" +
    spec.height +
    'px"><svg class="sm-links" width="' +
    spec.width +
    '" height="' +
    spec.height +
    '" viewBox="0 0 ' +
    spec.width +
    " " +
    spec.height +
    '" aria-hidden="true">' +
    links +
    "</svg>" +
    spec.nodes
      .map((entry) =>
        nodeHtml(
          entry.node,
          entry.depth,
          entry.effectiveTone,
          { x: entry.x, y: entry.y },
          true,
        ),
      )
      .join("") +
    "</div>"
  );
}

function decodeXmlEntities(value) {
  const named = {
    amp: "&",
    lt: "<",
    gt: ">",
    quot: '"',
    apos: "'",
    nbsp: " ",
  };
  return String(value ?? "").replace(
    /&(#x[0-9a-f]+|#\d+|amp|lt|gt|quot|apos|nbsp);/gi,
    (whole, entity) => {
      const key = entity.toLowerCase();
      if (named[key]) return named[key];
      const hex = key.startsWith("#x");
      const point = Number.parseInt(
        key.slice(hex ? 2 : 1),
        hex ? 16 : 10,
      );
      if (
        !Number.isFinite(point) ||
        point <= 0 ||
        point > 0x10ffff ||
        (point >= 0xd800 && point <= 0xdfff)
      ) {
        return whole;
      }
      return String.fromCodePoint(point);
    },
  );
}

function parseXmlAttributes(source) {
  const attributes = {};
  const pattern =
    /([A-Za-z_][A-Za-z0-9_.:-]*)\s*=\s*(?:"([^"]*)"|'([^']*)')/g;
  let match = pattern.exec(String(source || ""));
  while (match) {
    attributes[match[1].toLowerCase()] = decodeXmlEntities(
      match[2] ?? match[3] ?? "",
    );
    match = pattern.exec(String(source || ""));
  }
  return attributes;
}

function scanXmlTags(source, visit) {
  const pattern =
    /<\s*(\/?)\s*([A-Za-z_][A-Za-z0-9_.:-]*)([^<>]*?)>/g;
  let match = pattern.exec(source);
  while (match) {
    const end = pattern.lastIndex;
    const resumed = visit({
      closing: match[1] === "/",
      name: match[2].toLowerCase(),
      attributes: match[3]
        .replace(/\/\s*$/, "")
        .trim(),
      selfClosing: /\/\s*>$/.test(match[0]),
      start: match.index,
      end,
    });
    match = pattern.exec(source);
    if (resumed && Number.isFinite(resumed.resumeAt)) {
      pattern.lastIndex = resumed.resumeAt;
      match = pattern.exec(source);
    }
  }
}

function xmlFlag(value) {
  return /^(?:true|1|yes)$/i.test(String(value || "").trim());
}

function htmlNoteText(value) {
  return decodeXmlEntities(
    String(value || "")
      .replace(
        /<(?:[A-Za-z_][A-Za-z0-9_.-]*:)?br\s*\/?>/gi,
        "\n",
      )
      .replace(
        /<\/(?:[A-Za-z_][A-Za-z0-9_.-]*:)?(?:p|div|li|h[1-6])>/gi,
        "\n",
      )
      .replace(/<[^>]*>/g, ""),
  )
    .replace(/\u00a0/g, " ");
}

function importMindMapJson(source) {
  let parsed;
  try {
    parsed = JSON.parse(source);
  } catch (_error) {
    throw new Error("This JSON file could not be read.");
  }
  const root =
    parsed && typeof parsed === "object" && !Array.isArray(parsed)
      ? parsed.root || parsed
      : null;
  if (
    !root ||
    typeof root !== "object" ||
    Array.isArray(root) ||
    typeof root.text !== "string" ||
    !root.text.trim()
  ) {
    throw new Error("This JSON file is not a Sakura mind map.");
  }
  return normalizeMindMap({ root });
}

function importMindMapOpml(source) {
  let root = null;
  const stack = [];
  scanXmlTags(source, (tag) => {
    if (tag.name !== "outline") return;
    if (tag.closing) {
      stack.pop();
      return;
    }
    const attributes = parseXmlAttributes(tag.attributes);
    const node = {
      text:
        attributes.text ||
        attributes.title ||
        attributes._title ||
        "Untitled",
      children: [],
    };
    const note =
      attributes._note ??
      attributes.note ??
      attributes.description;
    if (note) node.note = note;
    const href =
      attributes._link ||
      attributes.link ||
      attributes.url ||
      attributes.htmlurl;
    if (href) node.href = href;
    if (
      xmlFlag(attributes._task) ||
      xmlFlag(attributes.task)
    ) {
      node.task = true;
      if (
        xmlFlag(attributes._done) ||
        xmlFlag(attributes.done)
      ) {
        node.done = true;
      }
    }
    if (
      xmlFlag(attributes._collapsed) ||
      xmlFlag(attributes.collapsed)
    ) {
      node.collapsed = true;
    }
    if (!root) {
      root = node;
      if (!tag.selfClosing) stack.push(node);
      return;
    }
    const parent = stack[stack.length - 1] || root;
    parent.children.push(node);
    if (!tag.selfClosing) stack.push(node);
  });
  if (!root) throw new Error("This OPML file has no topics.");
  return normalizeMindMap({ root });
}

function importMindMapFreeMind(source) {
  let root = null;
  const stack = [];
  scanXmlTags(source, (tag) => {
    if (tag.name === "icon" && !tag.closing && stack.length) {
      const attributes = parseXmlAttributes(tag.attributes);
      if (attributes.builtin?.toLowerCase() === "button_ok") {
        const current = stack[stack.length - 1];
        current.task = true;
        current.done = true;
      }
      return;
    }
    if (tag.name === "richcontent" && !tag.closing && stack.length) {
      const attributes = parseXmlAttributes(tag.attributes);
      if (attributes.type?.toUpperCase() !== "NOTE") return;
      const rest = source.slice(tag.end);
      const closing = /<\/\s*richcontent\s*>/i.exec(rest);
      if (!closing) return;
      stack[stack.length - 1].note = htmlNoteText(
        rest.slice(0, closing.index),
      );
      return {
        resumeAt: tag.end + closing.index + closing[0].length,
      };
    }
    if (tag.name !== "node") return;
    if (tag.closing) {
      stack.pop();
      return;
    }
    const attributes = parseXmlAttributes(tag.attributes);
    const node = {
      text:
        attributes.text ||
        attributes.localized_text ||
        attributes.id ||
        "Untitled",
      children: [],
    };
    if (attributes.link) node.href = attributes.link;
    if (xmlFlag(attributes.task) || xmlFlag(attributes.done)) {
      node.task = true;
      if (xmlFlag(attributes.done)) node.done = true;
    }
    if (xmlFlag(attributes.folded)) node.collapsed = true;
    if (!root) {
      root = node;
      if (!tag.selfClosing) stack.push(node);
      return;
    }
    const parent = stack[stack.length - 1] || root;
    parent.children.push(node);
    if (!tag.selfClosing) stack.push(node);
  });
  if (!root) throw new Error("This FreeMind file has no topics.");
  return normalizeMindMap({ root });
}

function decodeMarkdownText(value) {
  return String(value || "").replace(
    /\\([\\`*_[\]{}()#+\-.!>])/g,
    "$1",
  );
}

function parseMarkdownTopic(value) {
  const raw = String(value || "").trim();
  const link = /^\[((?:\\.|[^\]])+)\]\((.+)\)$/.exec(raw);
  if (!link) {
    return { text: decodeMarkdownText(raw), href: "" };
  }
  return {
    text: decodeMarkdownText(link[1]),
    href: safeMindMapHref(link[2].trim()),
  };
}

function importTitleFromFileName(fileName) {
  const base = String(fileName || "")
    .replace(/^.*[\\/]/, "")
    .replace(/\.[^.]+$/, "")
    .replace(/[_-]+/g, " ")
    .trim();
  return cleanText(base, "主题");
}

function importMindMapMarkdown(source, fileName) {
  const lines = source.split(/\r?\n/);
  const headingIndex = lines.findIndex((line) =>
    /^#\s+\S/.test(line),
  );
  const title =
    headingIndex >= 0
      ? lines[headingIndex].replace(/^#\s+/, "")
      : importTitleFromFileName(fileName);
  const root = {
    id: "root",
    text: cleanText(decodeMarkdownText(title), "主题"),
    children: [],
  };
  const stack = [{ indent: -1, node: root }];
  let currentNode = root;
  let nextId = 1;
  lines.forEach((rawLine, index) => {
    if (index === headingIndex) return;
    const line = rawLine.replace(/\s+$/, "");
    if (!line.trim()) return;
    const note = /^[ \t]*>\s?(.*)$/.exec(line);
    if (note) {
      currentNode.note = currentNode.note
        ? currentNode.note + "\n" + note[1]
        : note[1];
      return;
    }
    const bullet = /^([ \t]*)[-*+]\s+(.+)$/.exec(line);
    if (!bullet) return;
    const indent = bullet[1].replace(/\t/g, "  ").length;
    while (
      stack.length > 1 &&
      stack[stack.length - 1].indent >= indent
    ) {
      stack.pop();
    }
    let body = bullet[2];
    let task = false;
    let done = false;
    const checkbox = /^\[([ xX])\]\s+(.+)$/.exec(body);
    if (checkbox) {
      task = true;
      done = checkbox[1].toLowerCase() === "x";
      body = checkbox[2];
    }
    const topic = parseMarkdownTopic(body);
    const node = {
      id: "n" + nextId,
      text: cleanText(topic.text),
      children: [],
    };
    nextId += 1;
    if (topic.href) node.href = topic.href;
    if (task) {
      node.task = true;
      if (done) node.done = true;
    }
    stack[stack.length - 1].node.children.push(node);
    stack.push({ indent, node });
    currentNode = node;
  });
  return normalizeMindMap({ root });
}

function normalizeXMindTopicTree(rootTopic) {
  const state = { nextId: 1, count: 0 };
  const convert = (topic, depth) => {
    if (
      !topic ||
      typeof topic !== "object" ||
      Array.isArray(topic) ||
      state.count >= MIND_MAP_MAX_NODES
    ) {
      return null;
    }
    state.count += 1;
    const node = {
      id: depth === 0 ? "root" : "n" + state.nextId,
      text: cleanText(topic.title ?? topic.text ?? topic.name),
      children: [],
    };
    if (depth > 0) state.nextId += 1;
    if (typeof topic.href === "string") node.href = topic.href;
    const journalExtension = Array.isArray(topic.extensions)
      ? topic.extensions.find(
          (item) =>
            item?.provider === "app.xiaoying.journal" &&
            item?.content &&
            typeof item.content === "object",
        )
      : null;
    const journalContent = journalExtension?.content || {};
    if (journalContent.image) {
      node.image = journalContent.image;
    } else if (
      typeof topic.image?.src === "string" &&
      topic.image.src.startsWith("data:image/")
    ) {
      node.image = topic.image;
    }
    if (journalContent.tone) node.tone = journalContent.tone;
    if (journalContent.branchTone) {
      node.branchTone = journalContent.branchTone;
    }
    if (journalContent.emphasis === true) node.emphasis = true;
    if (Array.isArray(journalContent.labels)) {
      node.labels = journalContent.labels;
    }
    if (journalContent.progress !== undefined) {
      node.progress = journalContent.progress;
    }
    if (depth === 0 && journalContent.layout) {
      node.layout = journalContent.layout;
    }
    const note = topic.notes?.plain?.content;
    if (typeof note === "string") node.note = note;
    const markers = Array.isArray(topic.markers)
      ? topic.markers
          .map((marker) => String(marker?.markerId || "").toLowerCase())
          .filter(Boolean)
      : [];
    if (markers.includes("task-done")) {
      node.task = true;
      node.done = true;
    } else if (markers.some((marker) => marker.startsWith("task-"))) {
      node.task = true;
    }
    if (topic.branch === "folded" || topic.collapsed === true) {
      node.collapsed = true;
    }
    if (depth >= MIND_MAP_MAX_DEPTH) return node;
    const attached = Array.isArray(topic.children)
      ? topic.children
      : Array.isArray(topic.children?.attached)
        ? topic.children.attached
        : [];
    for (const child of attached) {
      const converted = convert(child, depth + 1);
      if (!converted) break;
      node.children.push(converted);
    }
    return node;
  };
  const root = convert(rootTopic, 0);
  if (!root) throw new Error("This XMind file has no readable topics.");
  return normalizeMindMap({ root });
}

function importMindMapXMind(source) {
  let parsed;
  try {
    parsed = JSON.parse(source);
  } catch (_error) {
    throw new Error("This XMind file could not be read.");
  }
  const sheets = Array.isArray(parsed)
    ? parsed
    : Array.isArray(parsed?.sheets)
      ? parsed.sheets
      : [];
  const sheet =
    sheets.find(
      (item) =>
        item &&
        typeof item === "object" &&
        item.rootTopic &&
        typeof item.rootTopic === "object",
    ) || sheets.find((item) => item && typeof item === "object");
  if (!sheet?.rootTopic || typeof sheet.rootTopic !== "object") {
    throw new Error("This XMind file has no readable topics.");
  }
  return normalizeXMindTopicTree(sheet.rootTopic);
}

function importMindMapXMindLegacy(source) {
  let root = null;
  let titleStart = -1;
  const stack = [];
  scanXmlTags(source, (tag) => {
    if (tag.name === "topic") {
      if (tag.closing) {
        stack.pop();
        return;
      }
      const attributes = parseXmlAttributes(tag.attributes);
      const topic = {
        title: "",
        children: [],
      };
      const href = attributes.href || attributes["xlink:href"];
      if (href) topic.href = href;
      if (
        attributes.branch === "folded" ||
        xmlFlag(attributes.folded)
      ) {
        topic.branch = "folded";
      }
      if (!root) {
        root = topic;
      } else {
        const parent = stack[stack.length - 1] || root;
        parent.children.push(topic);
      }
      if (!tag.selfClosing) stack.push(topic);
      return;
    }
    if (tag.name === "title") {
      if (tag.closing) {
        if (titleStart >= 0 && stack.length) {
          stack[stack.length - 1].title = htmlNoteText(
            source.slice(titleStart, tag.start),
          )
            .replace(/\n+/g, " ")
            .trim();
        }
        titleStart = -1;
      } else if (stack.length) {
        titleStart = tag.end;
      }
      return;
    }
    if (tag.name === "notes" && !tag.closing && stack.length) {
      const rest = source.slice(tag.end);
      const closing =
        /<\/\s*(?:[A-Za-z_][A-Za-z0-9_.-]*:)?notes\s*>/i.exec(rest);
      if (!closing) return;
      stack[stack.length - 1].notes = {
        plain: {
          content: htmlNoteText(rest.slice(0, closing.index))
            .split("\n")
            .map((line) => line.trim())
            .filter(Boolean)
            .join("\n"),
        },
      };
      return {
        resumeAt: tag.end + closing.index + closing[0].length,
      };
    }
    if (tag.name === "marker-ref" && !tag.closing && stack.length) {
      const attributes = parseXmlAttributes(tag.attributes);
      const markerId =
        attributes["marker-id"] ||
        attributes.markerid ||
        attributes.id;
      if (markerId) {
        const current = stack[stack.length - 1];
        current.markers = current.markers || [];
        current.markers.push({ markerId });
      }
    }
  });
  if (!root) throw new Error("This XMind file has no readable topics.");
  return normalizeXMindTopicTree(root);
}

export function mindMapImport(
  input,
  fileName = "",
  formatHint = "",
) {
  const source = String(input ?? "")
    .replace(/^\uFEFF/, "")
    .trim();
  if (!source) {
    return {
      ok: false,
      error: "The selected mind map file is empty.",
    };
  }
  const name = String(fileName || "").trim();
  const extension =
    name.toLowerCase().match(/\.([a-z0-9]+)$/)?.[1] || "";
  const hint = String(formatHint || "").trim().toLowerCase();
  try {
    if (
      hint === "xmind8" ||
      ((hint === "xmind" || extension === "xmind") &&
        source.startsWith("<"))
    ) {
      return {
        ok: true,
        format: "xmind8",
        tree: importMindMapXMindLegacy(source),
      };
    }
    if (hint === "xmind" || extension === "xmind") {
      return {
        ok: true,
        format: "xmind",
        tree: importMindMapXMind(source),
      };
    }
    if (
      extension === "json" ||
      source.startsWith("{") ||
      source.startsWith("[")
    ) {
      return {
        ok: true,
        format: "json",
        tree: importMindMapJson(source),
      };
    }
    if (
      ["mm", "freemind"].includes(extension) ||
      /<map\b/i.test(source.slice(0, 512))
    ) {
      return {
        ok: true,
        format: "freemind",
        tree: importMindMapFreeMind(source),
      };
    }
    if (
      extension === "opml" ||
      /<opml\b/i.test(source.slice(0, 512))
    ) {
      return {
        ok: true,
        format: "opml",
        tree: importMindMapOpml(source),
      };
    }
    if (
      ["md", "markdown", "mdown", "mkd"].includes(extension) ||
      /^#\s+\S/m.test(source) ||
      /^\s*[-*+]\s+\S/m.test(source)
    ) {
      return {
        ok: true,
        format: "markdown",
        tree: importMindMapMarkdown(source, name),
      };
    }
    if (extension === "txt") {
      return {
        ok: true,
        format: "outline",
        tree: mindMapFromOutline(
          importTitleFromFileName(name),
          source,
        ),
      };
    }
    throw new Error(
      "Choose an XMind, OPML, FreeMind, Markdown, JSON or outline file.",
    );
  } catch (error) {
    return {
      ok: false,
      error: error?.message || "This mind map could not be imported.",
    };
  }
}

function exportSlug(input) {
  const slug = String(input || "")
    .trim()
    .toLowerCase()
    .replace(/[^\p{L}\p{N}_-]+/gu, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 80);
  return slug || "mind-map";
}

function exportMarkdown(tree) {
  const lines = ["# " + tree.root.text, ""];
  if (tree.root.note) {
    lines.push(
      "> " + tree.root.note.replace(/\n/g, "\n> "),
      "",
    );
  }
  function visit(node, depth) {
    const indent = "  ".repeat(depth - 1);
    const task = node.task === true
      ? `[${node.done === true ? "x" : " "}] `
      : "";
    const label = String(node.text || "")
      .replace(/\[/g, "\\[")
      .replace(/\]/g, "\\]");
    const text = node.href
      ? `[${label}](${node.href})`
      : label;
    lines.push(`${indent}- ${task}${text}`);
    if (node.note) {
      lines.push(
        `${indent}  > ` +
          node.note.replace(/\n/g, `\n${indent}  > `),
      );
    }
    node.children.forEach((child) => visit(child, depth + 1));
  }
  tree.root.children.forEach((child) => visit(child, 1));
  return lines.join("\n").trimEnd() + "\n";
}

function exportOpml(tree) {
  function outline(node) {
    const attributes = [
      `text="${escapeHtml(node.text)}"`,
    ];
    if (node.note) {
      attributes.push(`_note="${escapeHtml(node.note)}"`);
    }
    if (node.href) {
      attributes.push(`_link="${escapeHtml(node.href)}"`);
    }
    if (node.task === true) {
      attributes.push('_task="true"');
      if (node.done === true) attributes.push('_done="true"');
    }
    if (node.collapsed === true) {
      attributes.push('_collapsed="true"');
    }
    const children = node.children.map(outline).join("");
    return children
      ? `<outline ${attributes.join(" ")}>${children}</outline>`
      : `<outline ${attributes.join(" ")}/>`;
  }
  return (
    '<?xml version="1.0" encoding="UTF-8"?>\n' +
    '<opml version="2.0">\n' +
    `  <head><title>${escapeHtml(tree.root.text)}</title></head>\n` +
    "  <body>\n" +
    "    " +
    outline(tree.root) +
    "\n  </body>\n</opml>\n"
  );
}

function exportFreeMind(tree) {
  function nodeXml(node) {
    const attributes = [`TEXT="${escapeHtml(node.text)}"`];
    if (node.href) {
      attributes.push(`LINK="${escapeHtml(node.href)}"`);
    }
    if (node.task === true) {
      attributes.push('TASK="true"');
      if (node.done === true) attributes.push('DONE="true"');
    }
    if (node.collapsed === true) {
      attributes.push('FOLDED="true"');
    }
    const note = node.note
      ? '<richcontent TYPE="NOTE"><html><head/>' +
        `<body><p>${escapeHtml(node.note).replace(/\n/g, "</p><p>")}` +
        "</p></body></html></richcontent>"
      : "";
    const children = node.children.map(nodeXml).join("");
    return children || note
      ? `<node ${attributes.join(" ")}>${children}${note}</node>`
      : `<node ${attributes.join(" ")}/>`;
  }
  return (
    '<map version="1.0.1">' +
    nodeXml(tree.root) +
    "</map>\n"
  );
}

function xmindUuid() {
  const crypto = globalThis.crypto;
  if (crypto && typeof crypto.randomUUID === "function") {
    return crypto.randomUUID();
  }
  return "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(
    /[xy]/g,
    (character) => {
      const value = Math.floor(Math.random() * 16);
      return (character === "x" ? value : (value & 0x3) | 0x8)
        .toString(16);
    },
  );
}

function xmindTopic(node, isRoot = false) {
  const topic = {
    id: xmindUuid(),
    title: node.text,
    style: { id: xmindUuid(), properties: {} },
  };
  if (node.href) topic.href = node.href;
  if (node.note) {
    topic.notes = {
      html: {
        content: {
          paragraphs: [{ spans: [{ text: node.note }] }],
        },
      },
      plain: { content: node.note },
      ops: { ops: [{ insert: node.note }] },
    };
  }
  if (node.task === true) {
    topic.markers = [
      { markerId: node.done === true ? "task-done" : "task-start" },
    ];
  }
  const journalContent = {};
  if (node.image) journalContent.image = node.image;
  if (node.tone) journalContent.tone = node.tone;
  if (node.branchTone) journalContent.branchTone = node.branchTone;
  if (node.emphasis === true) journalContent.emphasis = true;
  if (node.labels?.length) journalContent.labels = node.labels;
  if (Number.isInteger(node.progress)) {
    journalContent.progress = node.progress;
  }
  if (isRoot && node.layout) journalContent.layout = node.layout;
  if (Object.keys(journalContent).length) {
    topic.extensions = [
      {
        provider: "app.xiaoying.journal",
        content: journalContent,
      },
    ];
  }
  if (node.children.length) {
    topic.children = {
      attached: node.children.map((child) =>
        xmindTopic(child, false),
      ),
    };
    if (node.collapsed === true) topic.branch = "folded";
  }
  return topic;
}

function exportXMind(tree) {
  const sheet = {
    id: xmindUuid(),
    title: tree.root.text,
    rootTopic: xmindTopic(tree.root, true),
    style: { id: xmindUuid(), properties: {} },
    topicPositioning: "fixed",
  };
  return JSON.stringify([sheet]);
}

function approxTextWidth(value, fontSize) {
  return Array.from(String(value || "")).reduce(
    (total, character) =>
      total +
      (character.codePointAt(0) > 0xff
        ? fontSize * 1.02
        : fontSize * 0.62),
    0,
  );
}

function fitSvgText(value, maxWidth, fontSize) {
  const characters = Array.from(String(value || ""));
  if (approxTextWidth(characters.join(""), fontSize) <= maxWidth) {
    return characters.join("");
  }
  let result = "";
  for (const character of characters) {
    if (approxTextWidth(result + character + "…", fontSize) > maxWidth) {
      break;
    }
    result += character;
  }
  return (result || characters[0] || "") + "…";
}

function exportCanvasSvg(tree, layout) {
  const spec = mindMapLayoutSpec(tree);
  const parts = [
    '<?xml version="1.0" encoding="UTF-8"?>',
    `<svg xmlns="http://www.w3.org/2000/svg" width="${spec.width}" ` +
      `height="${spec.height}" viewBox="0 0 ${spec.width} ${spec.height}" ` +
      `role="img" aria-label="${escapeHtml("Mind map: " + tree.root.text)}">`,
    `<title>${escapeHtml(tree.root.text)}</title>`,
    `<desc>${escapeHtml(layout + " layout")}</desc>`,
    '<defs><filter id="sm-shadow" x="-20%" y="-20%" width="140%" height="140%">' +
      '<feDropShadow dx="0" dy="2" stdDeviation="2" flood-color="#5b3543" flood-opacity="0.10"/>' +
      "</filter></defs>",
    `<rect width="${spec.width}" height="${spec.height}" rx="18" fill="#f7f2ef"/>`,
    '<g fill="none" stroke-width="1.4" stroke-linecap="round">',
    ...spec.links.map(
      (link) =>
        `<path d="${link.path}" stroke="${link.color}" stroke-width="${
          link.kind === "straight" ? "1.3" : "1.4"
        }"/>`,
    ),
    "</g>",
  ];
  spec.nodes.forEach((entry) => {
    const node = entry.node;
    const tone = MIND_MAP_TONE_COLORS[entry.effectiveTone];
    const x = entry.x;
    const y = entry.y;
    const fill = tone
      ? tone.fill
      : entry.depth === 0
        ? "#f7e2e9"
        : entry.depth === 1
          ? "#fff9fa"
          : "#fffdfb";
    const stroke = tone
      ? tone.accent
      : entry.depth === 0
        ? "#d08ca3"
        : entry.depth === 1
          ? "#d9b6c1"
          : "#e7d7d2";
    const textColor = tone
      ? tone.text
      : entry.depth === 0
        ? "#7b3146"
        : "#3b3234";
    const fontWeight =
      node.emphasis === true
        ? "800"
        : entry.depth <= 1
          ? "700"
          : "500";
    parts.push('<g class="sm-svg-node">');
    parts.push(
      `<rect x="${x}" y="${y}" width="${entry.width}" ` +
        `height="${entry.height}" rx="9" fill="${fill}" ` +
        `stroke="${stroke}" stroke-width="${
          node.emphasis === true ? "2" : "1.1"
        }" filter="url(#sm-shadow)"/>`,
    );
    let textX = x + 9;
    if (node.task === true) {
      parts.push(
        `<circle cx="${x + 12}" cy="${y + 14}" r="5.2" ` +
          `fill="${node.done ? "#f3d7e1" : "#ffffff"}" ` +
          `stroke="${node.done ? "#b85f7d" : "#c991a4"}"/>`,
      );
      if (node.done) {
        parts.push(
          `<path d="M ${x + 9.2} ${y + 14} l 2 2 l 3.6 -4.2" ` +
            'fill="none" stroke="#9b4e67" stroke-width="1.3" ' +
            'stroke-linecap="round" stroke-linejoin="round"/>',
        );
      }
      textX = x + 22;
    }
    if (node.image) {
      parts.push(
        `<image href="${escapeHtml(node.image.src)}" ` +
          `x="${textX}" y="${y + 4}" width="20" height="20" ` +
          'preserveAspectRatio="xMidYMid slice"/>',
        `<rect x="${textX}" y="${y + 4}" width="20" height="20" rx="5" ` +
          'fill="none" stroke="#d9b6c1" stroke-width="0.8"/>',
      );
      textX += 26;
    }
    const collapsed =
      node.collapsed === true && node.children.length > 0;
    const label = fitSvgText(
      node.text,
      Math.max(16, entry.width - (textX - x) - 18 - (node.href ? 12 : 0)),
      12,
    );
    const attributes =
      `x="${textX}" y="${y + 18}" fill="${textColor}" font-size="12" ` +
      `font-weight="${fontWeight}" ` +
      'font-family="system-ui, -apple-system, Noto Sans SC, sans-serif"';
    if (node.href) {
      parts.push(
        `<a href="${escapeHtml(node.href)}" target="_blank">` +
          `<text ${attributes} text-decoration="underline">${escapeHtml(label)}</text></a>`,
      );
    } else {
      const done =
        node.task === true && node.done === true
          ? ' text-decoration="line-through" opacity="0.56"'
          : "";
      parts.push(
        `<text ${attributes}${done}>${escapeHtml(label)}</text>`,
      );
    }
    const labelText = node.labels?.length
      ? node.labels.map((item) => "#" + item).join("  ")
      : "";
    if (labelText) {
      parts.push(
        `<text x="${x + 10}" y="${y + 38}" fill="${
          tone ? tone.accent : "#a2677b"
        }" font-size="9" font-weight="650" ` +
          'font-family="system-ui, -apple-system, Noto Sans SC, sans-serif">' +
          `${escapeHtml(fitSvgText(labelText, entry.width - 20, 9))}</text>`,
      );
    }
    const secondaryOffset = labelText ? 12 : 0;
    const noteLines = node.note
      ? node.note.split("\n").slice(0, 6).map((line) => line.trim())
      : [];
    noteLines.forEach((line, index) => {
      parts.push(
        `<text x="${x + 9}" y="${
          y + 34 + secondaryOffset + index * 13
        }" fill="#8d7a80" font-size="10" ` +
          'font-family="system-ui, -apple-system, Noto Sans SC, sans-serif">' +
          `${escapeHtml(fitSvgText(line, entry.width - 18, 10))}</text>`,
      );
    });
    if (Number.isInteger(node.progress)) {
      const trackWidth = Math.max(
        36,
        Math.min(120, entry.width - 18),
      );
      const trackY =
        y + 29 + secondaryOffset + noteLines.length * 13;
      parts.push(
        `<rect x="${x + 9}" y="${trackY}" width="${trackWidth}" ` +
          'height="3" rx="1.5" fill="#eadfe2"/>',
      );
      if (node.progress > 0) {
        parts.push(
          `<rect x="${x + 9}" y="${trackY}" width="${
            (trackWidth * node.progress) / 100
          }" height="3" rx="1.5" fill="${
            tone ? tone.accent : "#c97891"
          }"/>`,
        );
      }
    }
    if (collapsed) {
      parts.push(
        `<circle cx="${x + entry.width}" cy="${y + 1}" r="8" ` +
          'fill="#fff7f9" stroke="#d08ca3" stroke-width="1"/>',
        `<text x="${x + entry.width}" y="${y + 4.5}" ` +
          'text-anchor="middle" fill="#9b4e67" font-size="9" ' +
          `font-weight="700">${mindMapDescendantCount(node)}</text>`,
      );
    }
    parts.push("</g>");
  });
  parts.push("</svg>\n");
  return parts.join("\n");
}

function exportSvg(tree) {
  const layout = mindMapLayout(tree);
  if (layout !== "right") return exportCanvasSvg(tree, layout);
  const gapX = 34;
  const gapY = 8;
  const pad = 20;
  function layoutNode(node, depth, inheritedTone = "") {
    const collapsed = node.collapsed === true && node.children.length > 0;
    const effectiveTone = node.tone || inheritedTone || "";
    const childTone = node.branchTone || inheritedTone || "";
    const children = collapsed
      ? []
      : node.children.map((child) =>
          layoutNode(child, depth + 1, childTone),
        );
    const labelWidth = approxTextWidth(node.text, 12) + 22 +
      (node.task === true ? 18 : 0) +
      (node.image ? 26 : 0) +
      (node.href ? 14 : 0);
    const labelText = node.labels?.length
      ? node.labels.map((label) => "#" + label).join("  ")
      : "";
    const labelLineWidth = labelText
      ? approxTextWidth(labelText, 9) + 20
      : 0;
    const noteLines = node.note
      ? node.note.split("\n").slice(0, 3).map((line) => line.trim())
      : [];
    const noteWidth = noteLines.length
      ? Math.max(...noteLines.map((line) => approxTextWidth(line, 10))) + 20
      : 0;
    const nodeWidth = Math.max(
      56,
      Math.min(240, Math.max(labelWidth, labelLineWidth, noteWidth)),
    );
    const hasProgress = Number.isInteger(node.progress);
    const nodeHeight =
      28 +
      (labelText ? 12 : 0) +
      noteLines.length * 13 +
      (hasProgress ? 7 : 0);
    const childrenHeight = children.length
      ? children.reduce((sum, child) => sum + child.height, 0) +
        gapY * (children.length - 1)
      : 0;
    const childrenWidth = children.length
      ? Math.max(...children.map((child) => child.width))
      : 0;
    return {
      node,
      depth,
      collapsed,
      effectiveTone,
      childTone,
      children,
      nodeWidth,
      nodeHeight,
      noteLines,
      labelText,
      hasProgress,
      childrenHeight,
      width: nodeWidth + (children.length ? gapX + childrenWidth : 0),
      height: Math.max(nodeHeight, childrenHeight),
      x: 0,
      y: 0,
    };
  }
  const root = layoutNode(tree.root, 0);
  const nodes = [];
  const links = [];
  function place(layout, x, top) {
    layout.x = x;
    layout.y = top + (layout.height - layout.nodeHeight) / 2;
    nodes.push(layout);
    let childTop =
      top + (layout.height - layout.childrenHeight) / 2;
    layout.children.forEach((child) => {
      place(child, x + layout.nodeWidth + gapX, childTop);
      links.push({
        x1: x + layout.nodeWidth,
        y1: layout.y + layout.nodeHeight / 2,
        x2: child.x,
        y2: child.y + child.nodeHeight / 2,
        color: layout.childTone
          ? MIND_MAP_TONE_COLORS[layout.childTone].accent
          : "#d6b1bd",
      });
      childTop += child.height + gapY;
    });
  }
  place(root, 0, 0);
  const width = Math.ceil(root.width + pad * 2);
  const height = Math.ceil(root.height + pad * 2);
  const parts = [
    '<?xml version="1.0" encoding="UTF-8"?>',
    `<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" ` +
      `viewBox="0 0 ${width} ${height}" role="img" ` +
      `aria-label="${escapeHtml("Mind map: " + tree.root.text)}">`,
    `<title>${escapeHtml(tree.root.text)}</title>`,
    '<defs><filter id="sm-shadow" x="-20%" y="-20%" width="140%" height="140%">' +
      '<feDropShadow dx="0" dy="2" stdDeviation="2" flood-color="#5b3543" flood-opacity="0.10"/>' +
      "</filter></defs>",
    `<rect width="${width}" height="${height}" rx="18" fill="#f7f2ef"/>`,
    '<g fill="none" stroke-width="1.4" stroke-linecap="round">',
    ...links.map((link) => {
      const mid = (link.x1 + link.x2) / 2;
      return (
        `<path d="M ${link.x1 + pad} ${link.y1 + pad} ` +
        `C ${mid + pad} ${link.y1 + pad}, ${mid + pad} ${link.y2 + pad}, ` +
        `${link.x2 + pad} ${link.y2 + pad}" stroke="${link.color}"/>`
      );
    }),
    "</g>",
  ];
  nodes.forEach((layout) => {
    const node = layout.node;
    const x = layout.x + pad;
    const y = layout.y + pad;
    const tone = MIND_MAP_TONE_COLORS[layout.effectiveTone];
    const fill = tone
      ? tone.fill
      : layout.depth === 0
        ? "#f7e2e9"
        : layout.depth === 1
          ? "#fff9fa"
          : "#fffdfb";
    const stroke = tone
      ? tone.accent
      : layout.depth === 0
        ? "#d08ca3"
        : layout.depth === 1
          ? "#d9b6c1"
          : "#e7d7d2";
    const textColor = tone
      ? tone.text
      : layout.depth === 0
        ? "#7b3146"
        : "#3b3234";
    const fontWeight =
      node.emphasis === true
        ? "800"
        : layout.depth <= 1
          ? "700"
          : "500";
    parts.push('<g class="sm-svg-node">');
    parts.push(
      `<rect x="${x}" y="${y}" width="${layout.nodeWidth}" ` +
        `height="${layout.nodeHeight}" rx="9" fill="${fill}" ` +
        `stroke="${stroke}" stroke-width="${
          node.emphasis === true ? "2" : "1.1"
        }" filter="url(#sm-shadow)"/>`,
    );
    let textX = x + 9;
    if (node.task === true) {
      parts.push(
        `<circle cx="${x + 12}" cy="${y + 14}" r="5.2" ` +
          `fill="${node.done ? "#f3d7e1" : "#ffffff"}" ` +
          `stroke="${node.done ? "#b85f7d" : "#c991a4"}"/>`,
      );
      if (node.done) {
        parts.push(
          `<path d="M ${x + 9.2} ${y + 14} l 2 2 l 3.6 -4.2" ` +
            'fill="none" stroke="#9b4e67" stroke-width="1.3" ' +
            'stroke-linecap="round" stroke-linejoin="round"/>',
        );
      }
      textX = x + 22;
    }
    if (node.image) {
      parts.push(
        `<image href="${escapeHtml(node.image.src)}" ` +
          `x="${textX}" y="${y + 4}" width="20" height="20" ` +
          'preserveAspectRatio="xMidYMid slice"/>',
        `<rect x="${textX}" y="${y + 4}" width="20" height="20" rx="5" ` +
          'fill="none" stroke="#d9b6c1" stroke-width="0.8"/>',
      );
      textX += 26;
    }
    const labelMax = layout.nodeWidth - (textX - x) - 10 -
      (node.href ? 12 : 0) -
      (layout.collapsed ? 18 : 0);
    const label = fitSvgText(node.text, Math.max(16, labelMax), 12);
    const textAttributes =
      `x="${textX}" y="${y + 18}" fill="${textColor}" ` +
      `font-size="12" font-weight="${fontWeight}" ` +
      'font-family="system-ui, -apple-system, Noto Sans SC, sans-serif"';
    if (node.href) {
      parts.push(
        `<a href="${escapeHtml(node.href)}" target="_blank">` +
          `<text ${textAttributes} text-decoration="underline">${escapeHtml(label)}</text></a>`,
      );
      parts.push(
        `<text x="${textX + approxTextWidth(label, 12) + 4}" ` +
          `y="${y + 17}" fill="#9b4e67" font-size="10">↗</text>`,
      );
    } else {
      const doneStyle = node.task === true && node.done === true
        ? ' text-decoration="line-through" opacity="0.56"'
        : "";
      parts.push(
        `<text ${textAttributes}${doneStyle}>${escapeHtml(label)}</text>`,
      );
    }
    if (layout.labelText) {
      parts.push(
        `<text x="${x + 10}" y="${y + 38}" ` +
          `fill="${tone ? tone.accent : "#a2677b"}" font-size="9" ` +
          'font-weight="650" ' +
          'font-family="system-ui, -apple-system, Noto Sans SC, sans-serif">' +
          `${escapeHtml(fitSvgText(layout.labelText, layout.nodeWidth - 20, 9))}</text>`,
      );
    }
    const secondaryOffset = layout.labelText ? 12 : 0;
    layout.noteLines.forEach((line, index) => {
      parts.push(
        `<text x="${x + 9}" y="${
          y + 34 + secondaryOffset + index * 13
        }" fill="#8d7a80" ` +
          'font-size="10" font-family="system-ui, -apple-system, Noto Sans SC, sans-serif">' +
          `${escapeHtml(fitSvgText(line, layout.nodeWidth - 18, 10))}</text>`,
      );
    });
    if (layout.hasProgress) {
      const trackWidth = Math.max(
        36,
        Math.min(120, layout.nodeWidth - 18),
      );
      const trackY =
        y + 29 + secondaryOffset + layout.noteLines.length * 13;
      const fillWidth =
        node.progress > 0
          ? Math.max(1, (trackWidth * node.progress) / 100)
          : 0;
      parts.push(
        `<rect x="${x + 9}" y="${trackY}" width="${trackWidth}" ` +
          'height="3" rx="1.5" fill="#eadfe2"/>',
      );
      if (fillWidth > 0) {
        parts.push(
          `<rect x="${x + 9}" y="${trackY}" width="${fillWidth}" ` +
            `height="3" rx="1.5" fill="${tone ? tone.accent : "#c97891"}"/>`,
        );
      }
    }
    if (layout.collapsed) {
      parts.push(
        `<circle cx="${x + layout.nodeWidth}" cy="${y + 1}" r="8" ` +
          'fill="#fff7f9" stroke="#d08ca3" stroke-width="1"/>',
        `<text x="${x + layout.nodeWidth}" y="${y + 4.5}" ` +
          'text-anchor="middle" fill="#9b4e67" font-size="9" ' +
          'font-weight="700">' +
          `${mindMapDescendantCount(node)}</text>`,
      );
    }
    parts.push("</g>");
  });
  parts.push("</svg>\n");
  return parts.join("\n");
}

export function mindMapExport(input, format) {
  const tree = normalizeMindMap(input);
  const cleanFormat = String(format || "").trim().toLowerCase();
  const slug = exportSlug(tree.root.text);
  if (cleanFormat === "outline") {
    return {
      format: "outline",
      fileName: slug + ".txt",
      mimeType: "text/plain",
      content: mindMapOutline(tree) + "\n",
    };
  }
  if (cleanFormat === "markdown") {
    return {
      format: cleanFormat,
      fileName: slug + ".md",
      mimeType: "text/markdown",
      content: exportMarkdown(tree),
    };
  }
  if (cleanFormat === "opml") {
    return {
      format: cleanFormat,
      fileName: slug + ".opml",
      mimeType: "text/x-opml",
      content: exportOpml(tree),
    };
  }
  if (cleanFormat === "freemind") {
    return {
      format: cleanFormat,
      fileName: slug + ".mm",
      mimeType: "application/x-freemind",
      content: exportFreeMind(tree),
    };
  }
  if (cleanFormat === "xmind") {
    return {
      format: cleanFormat,
      fileName: slug + ".xmind",
      mimeType: "application/vnd.xmind.workbook",
      content: exportXMind(tree),
    };
  }
  if (cleanFormat === "json") {
    return {
      format: cleanFormat,
      fileName: slug + ".map.json",
      mimeType: "application/json",
      content: JSON.stringify(tree, null, 2) + "\n",
    };
  }
  if (cleanFormat === "svg") {
    return {
      format: cleanFormat,
      fileName: slug + ".svg",
      mimeType: "image/svg+xml",
      content: exportSvg(tree),
    };
  }
  return null;
}

function cloneTree(input) {
  return normalizeMindMap(input);
}

function findNode(root, id) {
  if (root.id === id) return root;
  for (const child of root.children) {
    const found = findNode(child, id);
    if (found) return found;
  }
  return null;
}

function parentOf(root, id) {
  for (const child of root.children) {
    if (child.id === id) return root;
    const found = parentOf(child, id);
    if (found) return found;
  }
  return null;
}

function nodeDepth(root, id, depth = 0) {
  if (root.id === id) return depth;
  for (const child of root.children) {
    const found = nodeDepth(child, id, depth + 1);
    if (found >= 0) return found;
  }
  return -1;
}

function nodeHeight(node) {
  return node.children.length
    ? node.children.reduce(
        (maximum, child) => Math.max(maximum, 1 + nodeHeight(child)),
        0,
      )
    : 0;
}

function containsNode(parent, candidate) {
  return parent.children.some(
    (child) => child === candidate || containsNode(child, candidate),
  );
}

function maxNumericId(root) {
  let maximum = 0;
  function visit(node) {
    const value = Number(String(node.id || "").replace(/^n/, ""));
    if (Number.isInteger(value) && value > maximum) maximum = value;
    node.children.forEach(visit);
  }
  visit(root);
  return maximum;
}

export function applyMindMapOperations(input, operations) {
  if (
    !Array.isArray(operations) ||
    operations.length < 1 ||
    operations.length > 100
  ) {
    return {
      ok: false,
      error: "Mind-map update needs 1 to 100 operations.",
    };
  }
  const tree = cloneTree(input);
  let nextId = maxNumericId(tree.root) + 1;
  const changes = [];
  for (const operation of operations) {
    const action = String(operation?.action || "").trim().toLowerCase();
    if (action === "rename") {
      const node = findNode(tree.root, String(operation.nodeId || ""));
      if (!node) {
        return { ok: false, error: "Mind-map node not found." };
      }
      node.text = cleanText(operation.text);
      changes.push({
        action,
        nodeId: node.id,
        text: node.text,
      });
      continue;
    }
    if (action === "insert") {
      const parent = findNode(
        tree.root,
        String(operation.parentId || ""),
      );
      if (!parent) {
        return { ok: false, error: "Mind-map parent not found." };
      }
      if (nodeDepth(tree.root, parent.id) + 1 >= MIND_MAP_MAX_DEPTH) {
        return { ok: false, error: "Mind-map depth limit reached." };
      }
      const index = Number.isInteger(Number(operation.index))
        ? Number(operation.index)
        : parent.children.length;
      const safeIndex = Math.max(
        0,
        Math.min(parent.children.length, index),
      );
      const node = {
        id: "n" + nextId,
        text: cleanText(operation.text),
        children: [],
      };
      nextId += 1;
      parent.children.splice(safeIndex, 0, node);
      changes.push({
        action,
        nodeId: node.id,
        parentId: parent.id,
        index: safeIndex,
        text: node.text,
      });
      continue;
    }
    if (action === "delete") {
      const id = String(operation.nodeId || "");
      if (id === "root") {
        return { ok: false, error: "Mind-map root cannot be deleted." };
      }
      const node = findNode(tree.root, id);
      const parent = parentOf(tree.root, id);
      if (!node || !parent) {
        return { ok: false, error: "Mind-map node not found." };
      }
      parent.children = parent.children.filter((child) => child !== node);
      changes.push({
        action,
        nodeId: id,
        parentId: parent.id,
      });
      continue;
    }
    if (action === "set_note") {
      const id = String(operation.nodeId || "");
      const node = findNode(tree.root, id);
      if (!node) {
        return { ok: false, error: "Mind-map node not found." };
      }
      const note = cleanMindMapNote(operation.note);
      if (note) node.note = note;
      else delete node.note;
      changes.push({
        action,
        nodeId: id,
        note,
      });
      continue;
    }
    if (action === "set_link") {
      const id = String(operation.nodeId || "");
      const node = findNode(tree.root, id);
      if (!node) {
        return { ok: false, error: "Mind-map node not found." };
      }
      const requested = String(operation.href || "").trim();
      const href = safeMindMapHref(requested);
      if (requested && !href) {
        return {
          ok: false,
          error: "Mind-map links need an http(s), mailto or journal URL.",
        };
      }
      if (href) node.href = href;
      else delete node.href;
      changes.push({
        action,
        nodeId: id,
        href,
      });
      continue;
    }
    if (action === "set_image") {
      const id = String(operation.nodeId || "");
      const node = findNode(tree.root, id);
      if (!node) {
        return { ok: false, error: "Mind-map node not found." };
      }
      const requested = operation.image;
      const image = safeMindMapImage(requested);
      if (requested && !image) {
        return {
          ok: false,
          error:
            "Mind-map images must be compact JPEG, PNG or WebP data.",
        };
      }
      if (image) node.image = image;
      else delete node.image;
      changes.push({
        action,
        nodeId: id,
        hasImage: !!image,
      });
      continue;
    }
    if (action === "set_style") {
      const id = String(operation.nodeId || "");
      const node = findNode(tree.root, id);
      if (!node) {
        return { ok: false, error: "Mind-map node not found." };
      }
      const fields = ["tone", "branchTone"];
      for (const field of fields) {
        if (!Object.prototype.hasOwnProperty.call(operation, field)) {
          continue;
        }
        const requested = String(operation[field] ?? "").trim();
        const tone = cleanMindMapTone(requested);
        if (requested && !tone) {
          return {
            ok: false,
            error:
              "Unknown mind-map color. Choose a built-in topic tone.",
          };
        }
        if (tone) node[field] = tone;
        else delete node[field];
      }
      if (
        Object.prototype.hasOwnProperty.call(operation, "emphasis")
      ) {
        if (operation.emphasis === true) node.emphasis = true;
        else delete node.emphasis;
      }
      changes.push({
        action,
        nodeId: id,
        tone: node.tone || "",
        branchTone: node.branchTone || "",
        emphasis: node.emphasis === true,
      });
      continue;
    }
    if (action === "set_labels") {
      const id = String(operation.nodeId || "");
      const node = findNode(tree.root, id);
      if (!node) {
        return { ok: false, error: "Mind-map node not found." };
      }
      const labels = cleanMindMapLabels(operation.labels);
      if (labels.length) node.labels = labels;
      else delete node.labels;
      changes.push({
        action,
        nodeId: id,
        labels,
      });
      continue;
    }
    if (action === "set_progress") {
      const id = String(operation.nodeId || "");
      const node = findNode(tree.root, id);
      if (!node) {
        return { ok: false, error: "Mind-map node not found." };
      }
      const requested = operation.progress;
      if (
        requested === null ||
        requested === undefined ||
        requested === ""
      ) {
        delete node.progress;
      } else {
        const numeric = Number(requested);
        if (
          !Number.isFinite(numeric) ||
          numeric < 0 ||
          numeric > 100
        ) {
          return {
            ok: false,
            error: "Mind-map progress must be between 0 and 100.",
          };
        }
        node.progress = cleanMindMapProgress(numeric);
      }
      changes.push({
        action,
        nodeId: id,
        progress: Number.isInteger(node.progress)
          ? node.progress
          : null,
      });
      continue;
    }
    if (action === "set_layout") {
      const layout = String(operation.layout || "")
        .trim()
        .toLowerCase();
      if (!MIND_MAP_LAYOUT_IDS.has(layout)) {
        return {
          ok: false,
          error: "Unknown mind-map layout structure.",
        };
      }
      if (layout === "right") delete tree.root.layout;
      else tree.root.layout = layout;
      changes.push({
        action,
        layout,
      });
      continue;
    }
    if (action === "set_task") {
      const id = String(operation.nodeId || "");
      const node = findNode(tree.root, id);
      if (!node) {
        return { ok: false, error: "Mind-map node not found." };
      }
      const task = operation.task !== false;
      if (task) {
        node.task = true;
        if (operation.done === true) node.done = true;
        else delete node.done;
      } else {
        delete node.task;
        delete node.done;
      }
      changes.push({
        action,
        nodeId: id,
        task,
        done: node.done === true,
      });
      continue;
    }
    if (action === "collapse") {
      const id = String(operation.nodeId || "");
      const node = findNode(tree.root, id);
      if (!node || node.children.length === 0) {
        return {
          ok: false,
          error: "Only a topic with subtopics can collapse.",
        };
      }
      const collapsed =
        typeof operation.collapsed === "boolean"
          ? operation.collapsed
          : node.collapsed !== true;
      if (collapsed) node.collapsed = true;
      else delete node.collapsed;
      changes.push({
        action,
        nodeId: id,
        collapsed,
        hiddenCount: collapsed
          ? mindMapDescendantCount(node)
          : 0,
      });
      continue;
    }
    if (action === "move") {
      const id = String(operation.nodeId || "");
      if (id === "root") {
        return { ok: false, error: "Mind-map root cannot be moved." };
      }
      const node = findNode(tree.root, id);
      const oldParent = parentOf(tree.root, id);
      const newParent = findNode(
        tree.root,
        String(operation.parentId || ""),
      );
      if (!node || !oldParent || !newParent) {
        return { ok: false, error: "Mind-map node or parent not found." };
      }
      if (newParent === node || containsNode(node, newParent)) {
        return { ok: false, error: "A node cannot move below itself." };
      }
      const newDepth = nodeDepth(tree.root, newParent.id) + 1;
      if (newDepth + nodeHeight(node) >= MIND_MAP_MAX_DEPTH) {
        return { ok: false, error: "Mind-map depth limit reached." };
      }
      oldParent.children = oldParent.children.filter(
        (child) => child !== node,
      );
      const index = Math.max(
        0,
        Math.min(
          newParent.children.length,
          Number.isInteger(Number(operation.index))
            ? Number(operation.index)
            : newParent.children.length,
        ),
      );
      newParent.children.splice(index, 0, node);
      changes.push({
        action,
        nodeId: id,
        fromParentId: oldParent.id,
        parentId: newParent.id,
        index,
      });
      continue;
    }
    return {
      ok: false,
      error: "Unsupported mind-map action: " + action,
    };
  }
  return {
    ok: true,
    tree: normalizeMindMap(tree),
    changes,
  };
}
