import sakuraData from "../data/sakura_svg_accessories.json" with {
  type: "json",
};

const ITEMS = [
  ["sprig", "细枝", 120, '<path d="M8 42C30 39 56 28 112 8"/><path d="M32 36c-8-2-13-8-14-15 8 1 13 6 14 15Z"/><path d="M56 27c-7-4-10-11-8-18 7 3 11 9 8 18Z"/><path d="M80 18c3-9 9-14 17-15-1 8-6 14-17 15Z"/>'],
  ["petals", "樱花瓣", 96, '<path d="M48 7c8 9 9 18 1 25-8-7-8-16-1-25Z"/><path d="M19 31c11 3 17 9 17 19-11-1-18-7-17-19Z"/><path d="M77 31c1 12-6 18-17 19 0-10 6-16 17-19Z"/><path d="M48 31v20"/>'],
  ["leaves", "叶脉", 132, '<path d="M7 42C32 38 59 23 119 10"/><path d="M33 34C27 22 29 12 39 6c8 8 7 19-6 28Z"/><path d="M60 26C58 15 63 7 74 5c4 10-1 18-14 21Z"/><path d="M88 19c2-10 9-16 20-17 1 10-7 16-20 17Z"/>'],
  ["flourish", "花体线", 170, '<path d="M5 25c18-19 34-18 43 0 8 16 23 18 39 4 15-14 32-15 43 1 10 14 25 15 35 5"/><circle cx="13" cy="25" r="3"/><circle cx="157" cy="35" r="3"/>'],
  ["tape", "纸胶带", 150, '<path d="m23 17 112-8 7 29-112 8Z"/><path d="m34 20 9 1m8 2 23-2m11-1 28-2m8-1 11-1" stroke-dasharray="5 4"/>'],
  ["bookmark", "书签", 56, '<path d="M10 4h36v48L28 41 10 52V4Z"/><path d="M20 14h16M20 22h12"/>'],
  ["moon", "月相", 150, '<circle cx="22" cy="24" r="13"/><path d="M75 11a13 13 0 1 0 0 26 10 13 0 0 1 0-26Z"/><circle cx="128" cy="24" r="13"/><path d="M128 11v26" opacity=".45"/>'],
  ["stars", "星轨", 150, '<path d="M6 35c28 0 47-21 70-21s38 15 68 10"/><path d="m45 8 2 5 5 2-5 2-2 5-2-5-5-2 5-2 2-5Zm55 9 1.5 4 4 1.5-4 1.5-1.5 4-1.5-4-4-1.5 4-1.5 1.5-4Z"/>'],
  ["paperclip", "回形针", 54, '<path d="M38 14 17 35c-7 7 2 18 10 10l24-24c5-5-1-13-7-7L21 37"/>'],
  ["stamp", "邮戳", 78, '<circle cx="39" cy="39" r="30"/><circle cx="39" cy="39" r="23" stroke-dasharray="3 4"/><path d="m39 24 4.5 9 10 1.5-7.3 7 1.8 10-9-4.8-9 4.8 1.8-10-7.3-7 10-1.5L39 24Z"/>'],
  ["arrow", "手绘箭头", 140, '<path d="M5 32c27-17 59-20 122-9"/><path d="m112 12 18 11-21 7"/>'],
  ["bracket", "大括号", 44, '<path d="M35 5c-13 0-13 12-13 18s0 12-12 12c12 0 12 6 12 12s0 18 13 18"/>'],
];

const WIDTH_CSS = ITEMS.map(
  ([id, , width]) =>
    `.sp-svg-ornament[data-svg-ornament="${id}"]{--svg-ornament-width:${width}px}`,
).join("\n");

const EUROPEAN_CATEGORY_NAMES = {
  "G1 楣饰": "欧式楣饰",
  "G2 缎带": "欧式缎带",
  "G3 徽章": "欧式徽章",
  "G4 铜版排线": "铜版排线",
};

function europeanCategory(group) {
  return EUROPEAN_CATEGORY_NAMES[group] ||
    String(group || "欧式装饰").replace(/^\d+\s+/, "");
}

const CSS = `
.sp-svg-ornament{display:block;width:min(100%,var(--svg-ornament-width,180px));margin:var(--svg-ornament-gap,8px) auto;color:var(--fj-accent,#a55366);line-height:0}
.sp-svg-ornament svg{display:block;width:100%;height:auto;max-width:100%;overflow:visible;fill:none;stroke:currentColor;stroke-width:1.5;stroke-linecap:round;stroke-linejoin:round}
.sp-svg-ornament svg *{vector-effect:non-scaling-stroke}
.sp-svg-ornament[data-ornament-align="left"]{margin-left:0}
.sp-svg-ornament[data-ornament-align="right"]{margin-right:0}
${WIDTH_CSS}
`;

export const SVG_ACCESSORIES = Object.freeze(
  [
    ...ITEMS.map(([id, label, width, content]) => ({
      id,
      key: `structure:svg:${id}`,
      mode: "structure",
      category: "SVG",
      label,
      html:
        `<div class="sp-svg-ornament" data-svg-ornament="${id}">` +
        '<svg viewBox="0 0 180 56" aria-hidden="true">' +
        content +
        "</svg></div>",
      css: CSS,
    })),
    ...sakuraData.items.map((item) => ({
      id: item.id,
      key: `structure:svg:${item.id}`,
      mode: "structure",
      category: europeanCategory(item.group),
      label: String(item.name || item.id).replace(/^[^·]+·\s*/, ""),
      html: item.html,
      css: "",
    })),
  ].map((item) => Object.freeze(item)),
);

const SAFE_ORNAMENT_IDS = new Set([
  ...ITEMS.map(([id]) => id),
  ...Array.from({ length: 10 }, (_, index) => `eu-${11 + index}`),
  "eu-35",
  "eu-36",
  "eu-37",
  "eu-38",
  "eu-39",
  "eu-40",
  "v5-04",
  "k2-w5",
  "k2-w7",
  "k2-p4",
  "k2-p5",
  "k2-a1",
  "k2-m1",
  "k2-m2",
]);

export const SAFE_ORNAMENTS = Object.freeze(
  SVG_ACCESSORIES.filter((item) => SAFE_ORNAMENT_IDS.has(item.id)).map(
    (item) =>
      Object.freeze({
        id: item.id,
        key: item.key,
        label: item.label,
        category: item.category,
      }),
  ),
);

export function safeOrnaments() {
  return SAFE_ORNAMENTS;
}

export function findSafeOrnament(value) {
  const id = String(value || "")
    .trim()
    .replace(/^structure:svg:/, "");
  if (!SAFE_ORNAMENT_IDS.has(id)) return null;
  return SVG_ACCESSORIES.find((item) => item.id === id) || null;
}
