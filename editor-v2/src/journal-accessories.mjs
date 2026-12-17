import {
  expandSnippetHtml,
  wrapInlineSnippetHtml,
  wrapSnippetHtml,
} from "./snippet-code.mjs";

const DEFINITIONS = [
  {
    type: "info-strip",
    label: "随记信息",
    category: "文字",
    tags: ["meta", "place", "route"],
    variants: [
      [
        "capsule",
        "胶囊",
        "<ul><li>08:30</li><li>晴</li>" +
        "<li>平静</li><li>青岚湖</li></ul>",
        true,
      ],
      [
        "rule",
        "横线",
        "<p>08:30 · 晴 · 平静 · 青岚湖</p>",
      ],
      [
        "two-line",
        "双行",
        "<p>08:30 · 晴 · 平静</p><p>青岚湖</p>",
      ],
    ],
  },
  {
    type: "photo-note",
    label: "照片旁注",
    category: "图文",
    tags: ["photo"],
    needsPhoto: true,
    variants: [
      [
        "below",
        "图下小注",
        '<img src="[1].jpg" alt="照片"><p>这一刻发生了什么。</p>',
        true,
      ],
      [
        "side",
        "左图右注",
        '<img src="[1].jpg" alt="照片"><p>照片旁的一两句补充。</p>',
      ],
      [
        "polaroid",
        "拍立得",
        '<img src="[1].jpg" alt="照片"><p>时间 · 地点 · 一句话</p>',
      ],
    ],
  },
  {
    type: "voice-excerpt",
    label: "语音摘录",
    category: "文字",
    tags: ["voice"],
    variants: [
      [
        "inline",
        "行内引文",
        "<blockquote><p>“这里放转写后最值得保留的一句。”</p></blockquote>",
        true,
      ],
      [
        "timeline",
        "时间条",
        "<p><strong>08:42 · 我</strong></p>" +
        "<blockquote><p>这里放一句语音摘录。</p></blockquote>",
      ],
      [
        "transcript",
        "转写卡",
        "<p><strong>语音摘录</strong></p><p>转写内容。</p>" +
        "<p>00:32 · 2026-12-11</p>",
      ],
    ],
  },
  {
    type: "route-summary",
    label: "路线摘要",
    category: "旅途",
    tags: ["place", "route"],
    variants: [
      [
        "line",
        "路线条",
        "<p><strong>柳岸小区 → 青岚湖 → 家</strong></p>" +
        "<p>16 km · 29 min</p>",
        true,
      ],
      [
        "stage",
        "分段路书",
        "<ol><li>08:30 出发</li><li>09:05 青岚湖</li>" +
        "<li>10:00 返回</li></ol>",
      ],
      [
        "dashboard",
        "数据面板",
        "<ul><li><strong>16</strong> km</li>" +
        "<li><strong>29</strong> min</li>" +
        "<li><strong>3</strong> stops</li></ul>",
      ],
    ],
  },
  {
    type: "word-card",
    label: "词义卡",
    category: "词典",
    tags: ["word"],
    variants: [
      [
        "gloss",
        "行内释义",
        "<p><strong>词语</strong> <span>读音</span></p><p>简明释义。</p>",
        true,
      ],
      [
        "study",
        "学习卡",
        "<p><strong>词语</strong></p><p>释义</p>" +
        "<p>例句与来源</p>",
      ],
      [
        "margin",
        "页边注",
        "<p><strong>词语</strong>：页边小注。</p>",
      ],
    ],
  },
  {
    type: "recall-card",
    label: "回想卡",
    category: "回忆",
    tags: ["memory", "related"],
    variants: [
      [
        "before-after",
        "当时 / 后来",
        "<ul><li><p><strong>当时</strong></p>" +
        "<p>原来的事。</p></li>" +
        "<li><p><strong>后来</strong></p>" +
        "<p>现在的想法。</p></li></ul>",
        true,
      ],
      [
        "three-moments",
        "三个时刻",
        "<ol><li>那时</li><li>后来</li><li>现在</li></ol>",
      ],
      [
        "letter",
        "写给以后",
        "<p><strong>写给以后的自己</strong></p>" +
        "<p>如果以后再读到这里……</p>",
      ],
    ],
  },
];

export const PORTRAIT_SIZES = Object.freeze([
  Object.freeze({ id: "signature", label: "签名", width: 48 }),
  Object.freeze({ id: "small", label: "小", width: 84 }),
  Object.freeze({ id: "medium", label: "中", width: 120 }),
  Object.freeze({ id: "large", label: "大", width: 168 }),
  Object.freeze({ id: "xlarge", label: "特大", width: 216 }),
]);
export const DEFAULT_PORTRAIT_SIZE = "medium";

export const PORTRAIT_ALIGNMENTS = Object.freeze([
  Object.freeze({ id: "left", label: "左" }),
  Object.freeze({ id: "center", label: "中" }),
  Object.freeze({ id: "right", label: "右" }),
  Object.freeze({ id: "inline", label: "光标" }),
]);
export const DEFAULT_PORTRAIT_ALIGNMENT = "center";

function normalizePortraitSize(sizeId) {
  const value = String(sizeId || "");
  return PORTRAIT_SIZES.some((size) => size.id === value)
    ? value
    : DEFAULT_PORTRAIT_SIZE;
}

function normalizePortraitAlignment(alignmentId) {
  const value = String(alignmentId || "");
  return PORTRAIT_ALIGNMENTS.some((item) => item.id === value)
    ? value
    : DEFAULT_PORTRAIT_ALIGNMENT;
}

export function resizePortraitAccessoryHtml(html, sizeId) {
  const size = normalizePortraitSize(sizeId);
  const source = String(html || "");
  if (!/\bdata-journal-accessory="portrait"/i.test(source)) return source;
  if (/\bdata-accessory-size="[^"]*"/i.test(source)) {
    return source.replace(
      /\bdata-accessory-size="[^"]*"/i,
      `data-accessory-size="${size}"`,
    );
  }
  return source.replace(
    /\bdata-accessory-variant="[^"]+"/i,
    `$& data-accessory-size="${size}"`,
  );
}

export function alignPortraitAccessoryHtml(html, alignmentId) {
  const alignment = normalizePortraitAlignment(alignmentId);
  const source = String(html || "");
  if (!/\bdata-journal-accessory="portrait"/i.test(source)) return source;
  let next = /\bdata-accessory-align="[^"]*"/i.test(source)
    ? source.replace(
        /\bdata-accessory-align="[^"]*"/i,
        `data-accessory-align="${alignment}"`,
      )
    : source.replace(
        /\bdata-accessory-variant="[^"]+"/i,
        `$& data-accessory-align="${alignment}"`,
      );
  const tag = alignment === "inline" ? "span" : "div";
  next = next
    .replace(
      /^(\s*)<(?:div|span)(\b[^>]*\bdata-journal-accessory="portrait"[^>]*)>/i,
      `$1<${tag}$2>`,
    )
    .replace(
      /<\/svg>\s*<\/(?:div|span)>(\s*)$/i,
      `</svg></${tag}>$1`,
    );
  return next;
}

export const APP_ACCESSORY_STYLE_KEY = "app:accessories";

export const APP_ACCESSORY_CSS = `
.journal-app-accessory{display:flow-root;max-width:100%;box-sizing:border-box;margin:10px 0;color:inherit;overflow-wrap:anywhere}
.journal-app-accessory svg{display:block;max-width:100%;height:auto}
.journal-app-accessory>p:first-child{margin-top:0}
.journal-app-accessory>p:last-child{margin-bottom:0}
.journal-app-accessory[data-journal-accessory="info-strip"][data-accessory-variant="capsule"]>ul{display:flex;flex-wrap:wrap;gap:4px;padding:0;list-style:none}
.journal-app-accessory[data-journal-accessory="info-strip"][data-accessory-variant="capsule"] li{display:inline-block;padding:2px 7px;border:1px solid rgba(120,90,90,.2);border-radius:999px;font-size:.8em}
.journal-app-accessory[data-journal-accessory="info-strip"][data-accessory-variant="rule"]>p{font-size:.82em;opacity:.72}
.journal-app-accessory[data-journal-accessory="info-strip"][data-accessory-variant="two-line"]>p:first-child{font-size:.82em;opacity:.72}
.journal-app-accessory[data-journal-accessory="info-strip"][data-accessory-variant="two-line"]>p:last-child{font-weight:600}
.journal-app-accessory img,.journal-app-accessory video{display:block;width:100%;height:auto;border-radius:6px}
.journal-app-accessory[data-journal-accessory="photo-note"]{display:grid;gap:5px}
.journal-app-accessory[data-journal-accessory="photo-note"][data-accessory-variant="side"]{grid-template-columns:minmax(88px,38%) minmax(0,1fr);align-items:start}
.journal-app-accessory[data-journal-accessory="photo-note"][data-accessory-variant="polaroid"]{width:min(76%,220px);padding:7px 7px 16px;background:#fff;box-shadow:0 4px 12px rgba(0,0,0,.12)}
.journal-app-accessory[data-journal-accessory="voice-excerpt"][data-accessory-variant="inline"] blockquote{margin:6px 0;padding:6px 9px;border-left:2px solid #c87788;background:#fff7f8}
.journal-app-accessory[data-journal-accessory="voice-excerpt"][data-accessory-variant="timeline"]>p{font-size:.82em;opacity:.72}
.journal-app-accessory[data-journal-accessory="route-summary"][data-accessory-variant="line"]>p:last-child{font-size:.82em;opacity:.72}
.journal-app-accessory[data-journal-accessory="route-summary"][data-accessory-variant="dashboard"]>ul{display:flex;flex-wrap:wrap;gap:10px;padding:0;list-style:none}
.journal-app-accessory[data-journal-accessory="route-summary"][data-accessory-variant="dashboard"] li{font-size:.86em}
.journal-app-accessory[data-journal-accessory="route-summary"][data-accessory-variant="dashboard"] strong{font-size:1.2em}
.journal-app-accessory[data-journal-accessory="word-card"]{padding:6px 8px;border:1px solid #eadfd9;border-radius:7px;background:#fff}
.journal-app-accessory[data-journal-accessory="word-card"][data-accessory-variant="margin"]{padding-left:8px;border:0;border-left:2px solid rgba(170,90,110,.45);border-radius:0;background:transparent}
.journal-app-accessory[data-journal-accessory="recall-card"][data-accessory-variant="before-after"]>ul{display:grid;grid-template-columns:repeat(auto-fit,minmax(120px,1fr));gap:9px;padding:8px 9px;background:rgba(120,90,90,.05);border-radius:7px;list-style:none}
.journal-app-accessory[data-journal-accessory="recall-card"][data-accessory-variant="before-after"] li p{margin:0}
.journal-app-accessory[data-journal-accessory="portrait"]{width:min(100%,120px);margin:10px auto;line-height:0}
.journal-app-accessory[data-journal-accessory="portrait"][data-accessory-size="signature"]{width:min(100%,48px)}
.journal-app-accessory[data-journal-accessory="portrait"][data-accessory-size="small"]{width:min(100%,84px)}
.journal-app-accessory[data-journal-accessory="portrait"][data-accessory-size="large"]{width:min(100%,168px)}
.journal-app-accessory[data-journal-accessory="portrait"][data-accessory-size="xlarge"]{width:min(100%,216px)}
.journal-app-accessory[data-journal-accessory="portrait"][data-accessory-align="left"]{margin-left:0;margin-right:auto}
.journal-app-accessory[data-journal-accessory="portrait"][data-accessory-align="center"]{margin-left:auto;margin-right:auto}
.journal-app-accessory[data-journal-accessory="portrait"][data-accessory-align="right"]{margin-left:auto;margin-right:0}
.journal-app-accessory[data-journal-accessory="portrait"][data-accessory-align="inline"]{display:inline-block;margin:1px .36em 2px 0;vertical-align:middle;line-height:0}
.journal-app-accessory[data-journal-accessory="portrait"] svg{width:100%;height:auto;border-radius:20%;box-shadow:0 4px 14px rgba(85,60,45,.16)}
.journal-app-accessory[data-journal-accessory="portrait"][data-accessory-size="signature"] svg{border-radius:12px;box-shadow:0 2px 7px rgba(85,60,45,.16)}
`;

export const APP_ACCESSORIES = Object.freeze(
  [
    ...DEFINITIONS.flatMap((definition) => definition.variants.map(
      ([variant, variantLabel, body, common = false]) => Object.freeze({
        key: `app:${definition.type}:${variant}`,
        type: definition.type,
        variant,
        variantLabel,
        label: `${definition.label} · ${variantLabel}`,
        category: definition.category,
        tags: Object.freeze([...definition.tags]),
        needsPhoto: definition.needsPhoto === true,
        common: common === true,
        html:
          `<div data-journal-accessory="${definition.type}" ` +
          `data-accessory-variant="${variant}" ` +
          `class="journal-app-accessory xy-app-accessory">${body}</div>`,
      }),
    )),
  ],
);

const PORTRAIT_HTML_PATTERN =
  /<(?:div|span)\b[^>]*\bdata-journal-accessory="portrait"[^>]*>[\s\S]*?<\/svg>\s*<\/(?:div|span)>/gi;

export function wrapPortraitSnippets(html) {
  return String(html || "").replace(PORTRAIT_HTML_PATTERN, (markup) => {
    const variant =
      markup.match(/\bdata-accessory-variant="([^"]+)"/i)?.[1] || "portrait";
    const inline =
      /^<span\b/i.test(markup.trim()) ||
      /\bdata-accessory-align="inline"/i.test(markup);
    return (inline ? wrapInlineSnippetHtml : wrapSnippetHtml)({
      key: `app:portrait:${variant}`,
      html: markup,
    });
  });
}

export function expandPortraitSnippets(html) {
  return String(html || "").replace(
    /<(div|span)\b[^>]*\bdata-(?:html|inline)-snippet="true"[^>]*>\s*<\/\1>/gi,
    (wrapper) => {
      if (!/\bdata-snippet-id="app:portrait:/i.test(wrapper)) return wrapper;
      const expanded = expandSnippetHtml(wrapper);
      return /\bdata-journal-accessory="portrait"/i.test(expanded)
        ? expanded
        : wrapper;
    },
  );
}

export function normalizeAccessoryContext(input = {}) {
  return {
    hasPhoto: input.hasPhoto === true,
    hasVoice: input.hasVoice === true,
    hasPlace: input.hasPlace === true,
    hasRoute: input.hasRoute === true,
    selectedWord: String(input.selectedWord || "").trim(),
    hasRelatedPost: input.hasRelatedPost === true,
  };
}

export function accessoryRecommendations(context, limit = 4) {
  const value = normalizeAccessoryContext(context);
  const types = [];
  if (value.hasPhoto) types.push("photo-note");
  if (value.hasVoice) types.push("voice-excerpt");
  if (value.hasPlace || value.hasRoute) types.push("info-strip");
  if (value.hasRoute) types.push("route-summary");
  if (value.selectedWord) types.push("word-card");
  if (value.hasRelatedPost) types.push("recall-card");
  return [...new Set(types)]
    .slice(0, Math.max(0, Number(limit) || 0))
    .map((type) => APP_ACCESSORIES.find(
      (item) => item.type === type && item.common,
    ))
    .filter(Boolean);
}

export function findAccessory(key) {
  return APP_ACCESSORIES.find((item) => item.key === key) || null;
}
