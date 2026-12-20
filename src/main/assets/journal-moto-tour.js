/* =============================================================================
   Moto Tour · 摩旅手记 —— 场景档案 + 模板
   -----------------------------------------------------------------------------
   按 xiaoying-post-templates skill §12（B 路线）实现：
     §12.1 设计意图档案（六元组 profile）
     §12.2 双层变量体系（共享层跟宿主 / 场景层独立）
     §12.3 渲染器契约（数据驱动 + variant）
     §12.4 多场景组织（语义板块与 Roadbook / Coffee Notes 全不相同）
     §12.5 渲染器坑（同一段文字只渲染一次 / 伪元素不占格 / 底部收紧）
     §12.6 验收断言
   ========================================================================== */

/* -----------------------------------------------------------------------------
   §12.1 · 设计意图档案（taste 的载体）
   六个字段缺一不可 —— 见 skill references/design-profile-template.md
   -------------------------------------------------------------------------- */
var MOTO_PROFILE = {
  id: "moto-tour",
  family: "App",
  label: "Moto Tour",
  purpose:
    "motorcycle touring posts built from the ride itself: road number, bike " +
    "setup, mileage and fuel, climb profile, stops along the way and what broke",
  avoidWhen:
    "the post is a general diary day, a coffee tasting note, a city walking " +
    "log, or a trip with no riding in it",
  density: "compact",
  warmth: "open",
  elements: [
    ["road", "the post names a road, highway or route number"],
    ["bike", "the motorcycle or its setup matters to the story"],
    ["odo", "mileage, fuel or riding time was measured"],
    ["climb", "the route has elevation that shaped the ride"],
    ["stops", "two or more stops along the way carry the story"],
    ["photos", "there are riding photos to place"],
    ["fuel", "refuelling or fuel range is worth recording"],
    ["load", "what was carried or worn is worth listing"],
    ["surface", "road surface conditions changed the ride"],
    ["note", "one mechanical detail or warning is worth keeping"],
    ["quote", "the road or the rider says something memorable"]
  ],
  rules: [
    "Use the Moto Tour language: road-number plate, mileage strip, climb profile, stop timeline and fuel chips.",
    "Keep it open and road-bound; do not reuse Roadbook's precise route strip or Coffee Notes' tasting cards.",
    "Do not add a load list unless the carried items are actually part of the story.",
    "End with the original three-blossom divider centered at the bottom; no signature or footer."
  ]
};

/* -----------------------------------------------------------------------------
   §12.2 · 双层变量体系
   共享层（跟宿主阅读设置） + 场景层（沥青蓝灰 + 荧光黄绿）
   色相与 Daily Leaf 樱粉 / Roadbook 砖红钢蓝 / Coffee Notes 焦糖褐全部分离
   -------------------------------------------------------------------------- */
var baseCss = [
  '.journal-document .xy-littleh-page.app-page{',
  'display:block;width:100%;max-width:100%;min-width:0;box-sizing:border-box;',
  'margin:0;padding:0;background:transparent;color:var(--text);',
  '--fs:calc(var(--reading-base-font-size,20px)*var(--reading-font-scale,1));',
  '--lh:var(--reading-line-height,1.68);',
  '--gap:var(--paragraph-gap,10px);',
  'font-family:var(--reading-font-family,"Xiaoying Sans","Noto Sans SC",sans-serif);',
  'font-size:var(--fs);line-height:var(--lh);overflow-wrap:anywhere;}',
  '.app-page *{box-sizing:border-box;}',
  '.app-page .wrap{width:100%;max-width:100%;min-width:0;padding:8px 12px 14px;}',
  '.app-page p{margin:0 0 var(--gap);}',
  '.app-page p:last-child{margin-bottom:0;}',
  '.app-page h1,.app-page h2,.app-page h3{margin:0;font-weight:700;letter-spacing:-.015em;}',
  '.app-page img,.app-page video{display:block;max-width:100%;height:auto;}',
  '.app-page .caption,.app-page .small-note{font-size:.72em;line-height:1.45;color:var(--app-muted);}',
  '.app-page .app-body{display:flex;flex-direction:column;gap:var(--gap);}',
  '.app-page .app-body>*{margin:0;min-width:0;}',
  '.app-page details summary{cursor:pointer;outline:none;}',
  '.app-page details summary::-webkit-details-marker{display:none;}',
  '.app-page .app-photo{position:relative;overflow:hidden;}',
  '.app-page .app-photo>img,.app-page .app-photo>video{width:100%;height:100%;object-fit:cover;}'
].join("");

var motoCss = [
  /* ---- 场景层：沥青蓝灰 + 荧光黄绿 + 冷雾白 ---- */
  '.app-moto-tour{',
  '--app-muted:#63707a;--mt-ink:#222d34;',
  '--mt-accent:#2f4858;          /* 沥青蓝灰 accent */',
  '--mt-hivis:#c9d64b;          /* 荧光黄绿（骑行服高可视色） */',
  '--mt-soft:#eef1f2;           /* 冷雾白 */',
  '--mt-deep:#1b262d;           /* 夜路黑 */',
  '--mt-paper:rgba(255,255,255,.9);',
  '--mt-line:rgba(47,72,88,.16);',
  /* 三樱花分隔线沿用原版资产，颜色跟随 --accent（雾樱粉，浅色主题不会变黑） */
  '--accent:var(--mt-blossom,#e7a4b7);--mt-blossom:#d98fa8;',
  'color:var(--mt-ink);}',

  /* ---- 刊头：绿色公路牌 + 大标题 + 骑行条件胶囊 ---- */
  '.app-moto-tour .mt-cover{padding:3px 2px 9px;margin-bottom:10px;',
  'border-bottom:1px solid var(--mt-line);}',
  '.app-moto-tour .mt-kicker{display:flex;align-items:center;gap:7px;',
  'margin:0 0 6px;font-size:10px;font-weight:700;letter-spacing:.1em;',
  'text-transform:uppercase;color:var(--app-muted);}',
  /* 路牌 —— Moto Tour 的视觉签名（区别于 Daily Leaf 的叶片、Coffee 的圆点）
     用沥青底 + 荧光字，不再用第三种绿色，避免出现「两套绿」 */
  '.app-moto-tour .mt-plate{flex:0 0 auto;padding:2px 7px;border-radius:3px;',
  'background:var(--mt-accent);color:var(--mt-hivis);font-size:10px;',
  'letter-spacing:.06em;font-weight:700;line-height:1.4;}',
  '.app-moto-tour .mt-title{font-size:25px;line-height:1.18;letter-spacing:-.02em;',
  'color:var(--mt-ink);}',
  '.app-moto-tour .mt-lead{margin:5px 0 0;font-size:1em;line-height:var(--lh);',
  'color:var(--app-muted);}',
  /* 中文正文里的数字词组不要被拆行（「一百 / 二十公里」）——
     数字加 nowrap，浏览器就不能在词组内部断行 */
  '.app-moto-tour .mt-lead .nb{white-space:nowrap;}',
  '.app-moto-tour .mt-tags{display:flex;flex-wrap:wrap;gap:4px;margin:7px 0 0;',
  'padding:0;list-style:none;}',
  '.app-moto-tour .mt-tags li{padding:2px 8px;border-radius:4px;',
  'background:var(--mt-soft);font-size:10px;line-height:1.45;color:var(--app-muted);',
  'border-left:2px solid var(--mt-accent);}',
  '.app-moto-tour .mt-tags li:first-child{background:var(--mt-accent);',
  'color:#eef3f5;border-left-color:var(--mt-hivis);}',

  /* ---- 车辆卡：左侧车型文字 + 右侧高可视排量方块（横向 flex，不是深色左栏） ---- */
  '.app-moto-tour .mt-bike{display:flex;gap:10px;align-items:flex-start;}',
  '.app-moto-tour .mt-bike-main{flex:1 1 auto;min-width:0;}',
  '.app-moto-tour .mt-bike-main h3{font-size:1em;line-height:1.35;margin:0 0 2px;}',
  '.app-moto-tour .mt-bike-main p{margin:0;font-size:.83em;line-height:1.55;',
  'color:var(--app-muted);}',
  /* 车型名与排量牌之间留呼吸，窄屏时也不至于撞上 */
  '.app-moto-tour .mt-bike-main h3{padding-right:6px;}',
  '.app-moto-tour .mt-bike-tag{flex:0 0 54px;background:var(--mt-hivis);color:#26302f;',
  'border-radius:8px;padding:6px 0;text-align:center;font-size:17px;font-weight:700;',
  'line-height:1.05;font-variant-numeric:tabular-nums;}',
  '.app-moto-tour .mt-bike-tag em{display:block;font-style:normal;font-size:8px;',
  'letter-spacing:.08em;margin-top:2px;opacity:.7;}',

  /* ---- 里程条：两列大数字（不是四列指标） ---- */
  '.app-moto-tour .mt-odo{display:grid;grid-template-columns:1fr 1fr;gap:1px;',
  'background:var(--mt-line);border:1px solid var(--mt-line);border-radius:8px;',
  'overflow:hidden;}',
  '.app-moto-tour .mt-odo-cell{background:var(--mt-paper);padding:9px 8px;}',
  '.app-moto-tour .mt-odo-cell:nth-child(2){background:var(--mt-soft);}',
  '.app-moto-tour .mt-odo-cell b{display:block;font-size:26px;line-height:1;',
  'font-weight:700;color:var(--mt-accent);font-variant-numeric:tabular-nums;}',
  '.app-moto-tour .mt-odo-cell span{display:block;margin-top:3px;font-size:9px;',
  'letter-spacing:.04em;color:var(--app-muted);}',

  /* ---- 路线节点条：虚线连接 + 三个节点 + 里程刻度 ---- */
  '.app-moto-tour .mt-route{position:relative;padding:2px 0 0;}',
  '.app-moto-tour .mt-route-line{position:relative;display:flex;align-items:flex-start;}',
  /* 虚线是绝对定位，不占 flex 的一格 */
  '.app-moto-tour .mt-route-line:before{content:"";position:absolute;',
  'left:7px;right:7px;top:4px;height:2px;',
  'background:repeating-linear-gradient(90deg,var(--mt-line) 0 5px,transparent 5px 10px);}',
  '.app-moto-tour .mt-node{flex:1 1 0;min-width:0;position:relative;padding-top:15px;',
  'padding-right:10px;}',
  '.app-moto-tour .mt-node:last-child{padding-right:0;}',
  '.app-moto-tour .mt-node i{display:block;width:10px;height:10px;border-radius:50%;',
  'background:var(--mt-paper);border:2.5px solid var(--mt-accent);',
  'position:absolute;left:0;top:0;}',
  '.app-moto-tour .mt-node.is-start i{background:var(--mt-hivis);border-color:var(--mt-hivis);}',
  '.app-moto-tour .mt-node.is-end i{background:var(--mt-accent);border-color:var(--mt-accent);}',
  '.app-moto-tour .mt-node b{display:block;font-size:.78em;line-height:1.35;',
  'color:var(--mt-ink);}',
  '.app-moto-tour .mt-node em{display:block;font-style:normal;font-size:.68em;',
  'color:var(--app-muted);margin-top:1px;font-variant-numeric:tabular-nums;}',

  /* ---- 爬升剖面：竖直柱状条（与 Coffee 的横向比例条几何相反） ---- */
  '.app-moto-tour .mt-climb{padding:9px 11px;border-radius:9px;',
  'background:var(--mt-soft);}',
  '.app-moto-tour .mt-climb-head{display:flex;justify-content:space-between;',
  'align-items:baseline;gap:8px;margin-bottom:7px;}',
  '.app-moto-tour .mt-climb-head b{font-size:.78em;color:var(--mt-accent);',
  'letter-spacing:.06em;}',
  '.app-moto-tour .mt-climb-head i{font-style:normal;font-size:.7em;color:var(--app-muted);}',
  '.app-moto-tour .mt-climb-bars{display:flex;align-items:flex-end;gap:3px;height:56px;',
  'border-bottom:1px solid var(--mt-line);}',
  '.app-moto-tour .mt-climb-bars span{flex:1 1 0;min-height:3px;',
  'background:var(--mt-accent);border-radius:2px 2px 0 0;}',
  /* 垭口三段用高可视色 */
  '.app-moto-tour .mt-climb-bars span:nth-last-child(-n+3){background:var(--mt-hivis);}',
  '.app-moto-tour .mt-climb-scale{display:grid;grid-template-columns:1fr 1fr 1fr;',
  'margin-top:4px;font-size:.64em;color:var(--app-muted);}',
  /* 刻度与柱子对应：左端对齐起点、中端对齐最高点、右端对齐终点 */
  '.app-moto-tour .mt-climb-scale span:nth-child(2){text-align:center;}',
  '.app-moto-tour .mt-climb-scale span:nth-child(3){text-align:right;}',

  /* ---- 胶片条：横向滑动的骑行照片（每格固定 104×92） ---- */
  '.app-moto-tour .mt-photos{position:relative;}',
  /* 右侧渐隐 —— 提示「还能往右滑」，否则被误认为裁切错误。
     遮罩挂在 .mt-photos 上（不是 .mt-film）—— .mt-film 是 flex 容器，
     伪元素放上去会占掉一个格子（§12.5 坑 2）。 */
  '.app-moto-tour .mt-photos:after{content:"";position:absolute;right:0;top:0;',
  'width:30px;height:92px;pointer-events:none;',
  'background:linear-gradient(90deg,rgba(255,255,255,0),rgba(255,255,255,.97));}',
  /* 右下角箭头 —— 明确提示「还能往右滑」，别让露边被误认为裁切 */
  '.app-moto-tour .mt-photos .mt-slide{position:absolute;right:4px;bottom:2px;',
  'font-size:9px;line-height:1;color:var(--mt-accent);opacity:.55;}',
  '.app-moto-tour .mt-film{display:flex;gap:6px;overflow-x:auto;',
  '-webkit-overflow-scrolling:touch;padding-bottom:2px;scrollbar-width:none;}',
  '.app-moto-tour .mt-film::-webkit-scrollbar{display:none;}',
  '.app-moto-tour .mt-frame{flex:0 0 104px;margin:0;}',
  '.app-moto-tour .mt-frame .app-photo{width:104px;height:92px;border-radius:7px;',
  'background:var(--mt-soft);display:grid;place-items:center;font-size:1.15em;',
  'color:var(--mt-accent);}',
  '.app-moto-tour .mt-frame:nth-child(2n) .app-photo{background:var(--mt-deep);',
  'color:var(--mt-hivis);}',
  '.app-moto-tour .mt-frame figcaption{margin-top:3px;font-size:.64em;line-height:1.4;',
  'color:var(--app-muted);text-align:center;}',

  /* ---- 停靠时间轴：左侧竖线 + 荧光圆点 ---- */
  '.app-moto-tour .mt-stops{position:relative;padding-left:15px;}',
  '.app-moto-tour .mt-stops:before{content:"";position:absolute;left:3px;top:6px;',
  'bottom:6px;width:1.5px;background:var(--mt-line);}',
  '.app-moto-tour .mt-stop{position:relative;padding-bottom:9px;}',
  '.app-moto-tour .mt-stop:last-child{padding-bottom:0;}',
  '.app-moto-tour .mt-stop i{position:absolute;left:-15px;top:5px;width:8px;height:8px;',
  'border-radius:50%;background:var(--mt-hivis);box-shadow:0 0 0 3px var(--mt-paper);}',
  '.app-moto-tour .mt-stop b{display:block;font-size:.8em;line-height:1.4;}',
  /* 正文收窄，别顶到容器右沿 */
  '.app-moto-tour .mt-stop span{display:block;font-size:.76em;line-height:1.5;',
  'color:var(--app-muted);max-width:94%;}',

  /* ---- 加油记录：站名 + 油号 串珠 ---- */
  '.app-moto-tour .mt-label{display:block;font-size:.72em;letter-spacing:.08em;',
  'color:var(--mt-accent);margin-bottom:5px;}',
  '.app-moto-tour .mt-fuel-chips{display:flex;flex-wrap:wrap;gap:5px;}',
  '.app-moto-tour .mt-chip{display:inline-flex;align-items:center;gap:5px;',
  'padding:3px 8px;border-radius:999px;border:1px solid var(--mt-line);',
  'background:var(--mt-paper);font-size:.72em;line-height:1.5;color:var(--app-muted);}',
  '.app-moto-tour .mt-chip em{font-style:normal;font-weight:700;color:var(--mt-accent);}',

  /* ---- 装备清单：单色字形（不用彩色 emoji，避免与整体配色脱节） ---- */
  '.app-moto-tour .mt-load{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));',
  'gap:6px;}',
  '.app-moto-tour .mt-load-cell{background:var(--mt-paper);border:1px solid var(--mt-line);',
  'border-radius:8px;padding:7px 4px;text-align:center;}',
  /* 图标位：单色描边方块 + 单色字形，不用彩色 emoji */
  '.app-moto-tour .mt-load-ico{display:grid;place-items:center;width:auto;min-width:34px;',
  'height:22px;padding:0 5px;margin:0 auto;border:1.4px solid var(--mt-accent);',
  'border-radius:6px;font-size:.64em;font-weight:700;color:var(--mt-accent);line-height:1;',
  'white-space:nowrap;}',
  '.app-moto-tour .mt-load-cell b{display:block;margin-top:4px;font-size:.7em;',
  'font-weight:600;color:var(--mt-ink);line-height:1.35;}',

  /* ---- 路面构成：两条横向进度条 ---- */
  '.app-moto-tour .mt-surface-row{display:grid;',
  'grid-template-columns:38px minmax(0,1fr) 34px;gap:8px;align-items:center;',
  'margin-bottom:6px;}',
  '.app-moto-tour .mt-surface-row:last-child{margin-bottom:0;}',
  '.app-moto-tour .mt-surface-name{font-size:.74em;color:var(--app-muted);}',
  '.app-moto-tour .mt-surface-bar{display:block;height:7px;border-radius:4px;',
  'background:var(--mt-soft);overflow:hidden;}',
  '.app-moto-tour .mt-surface-bar i{display:block;height:100%;border-radius:4px;',
  'background:var(--mt-accent);}',
  '.app-moto-tour .mt-surface-row:nth-child(2) .mt-surface-bar i{',
  'background:var(--mt-hivis);}',
  '.app-moto-tour .mt-surface-val{font-size:.7em;text-align:right;color:var(--mt-ink);',
  'font-variant-numeric:tabular-nums;}',

  /* ---- 引用：夜路黑底反白 ---- */
  '.app-moto-tour .mt-quote{margin:0;padding:10px 12px;border-radius:10px;',
  'max-width:92%;background:var(--mt-deep);color:#e6edf0;',
  'font-size:.94em;line-height:1.55;position:relative;}',
  '.app-moto-tour .mt-quote:before{content:"“";position:absolute;left:8px;top:2px;',
  'font-family:Georgia,serif;font-size:34px;line-height:1;color:var(--mt-hivis);',
  'opacity:.65;}',
  '.app-moto-tour .mt-quote p{margin:0 0 0 18px;}',
  '.app-moto-tour .mt-quote .from{display:block;margin:5px 0 0 18px;font-style:normal;',
  'font-size:.72em;opacity:.66;}',

  /* ---- 折叠便签：机械细节 ---- */
  '.app-moto-tour .mt-fold{padding:7px 9px;border-radius:9px;',
  'background:var(--mt-paper);border:1px solid var(--mt-line);}',
  '.app-moto-tour .mt-fold summary{display:flex;align-items:center;',
  'justify-content:space-between;gap:8px;font-size:.82em;font-weight:650;',
  'line-height:1.45;color:var(--mt-ink);}',
  '.app-moto-tour .mt-fold summary:after{content:"＋";color:var(--mt-accent);',
  'font-size:1.1em;line-height:1;}',
  '.app-moto-tour .mt-fold[open] summary:after{content:"－";}',
  '.app-moto-tour .mt-fold p{margin:6px 0 0;font-size:.8em;line-height:1.55;',
  'color:var(--app-muted);}',

  /* ---- 收尾 ---- */
  '.app-moto-tour .mt-closing{padding:8px 10px;border-radius:8px;',
  'background:var(--mt-soft);font-size:.82em;line-height:1.55;color:#3a4750;}',

  /* ---- 三樱花分割线：原版 84×20 资产，15 条 path 全部直接写 fill ---- */
  '.app-moto-tour .mt-divider{display:flex;align-items:center;justify-content:center;',
  'gap:12px;padding:2px 0;}',
  '.app-moto-tour .mt-divider-line{flex:1 1 auto;height:1px;background:var(--mt-line);}',
  '.app-moto-tour .mt-divider-icon{line-height:0;opacity:.85;}',

  /* ---- 窄屏降级 ---- */
  '@media(max-width:350px){.app-moto-tour .mt-title{font-size:23px;}',
  '.app-moto-tour .mt-load{grid-template-columns:repeat(2,minmax(0,1fr));}',
  '.app-moto-tour .mt-route-line{flex-wrap:wrap;row-gap:8px;}}'
].join("");

/* -----------------------------------------------------------------------------
   §12.3 · 渲染器契约
   删块 = 从 blocks 数组删一项；未知 type 静默跳过；顺序 = 数组顺序
   -------------------------------------------------------------------------- */
function mtPage(coverHtml, modules) {
  return '<div class="xy-littleh-page app-page app-moto-tour" ' +
    'data-littleh-theme="light"><div class="wrap">' +
    coverHtml +
    '<div class="app-body" data-app-body>' +
    modules.map(function (module) { return module.replace(/></g, ">\n<"); }).join("\n") +
    '</div></div></div>';
}

/* §12.3 · variant 机制 —— 照片区两种构图 */
function mtPhotos(variant, items) {
  if (variant === "collage") {
    /* 错落贴纸：主图 + 两张偏移小图 */
    return '<div class="mt-stickers">' + items.map(function (item, index) {
      var cls = index === 0 ? "mt-sticker-main" : "mt-sticker-small" + index;
      return '<figure class="' + cls + '"><div class="app-photo">' +
        (item.emoji || "🏍") + "</div><figcaption>" + (item.cap || "") + "</figcaption></figure>";
    }).join("") + "</div>";
  }
  /* 默认：横向胶片条 */
  return '<div class="mt-film">' + items.map(function (item) {
    return '<figure class="mt-frame"><div class="app-photo">' + (item.emoji || "🏍") +
      '</div><figcaption>' + (item.cap || "") + "</figcaption></figure>";
  }).join("") + "</div>";
}

/* 照片区变体样式 */
var photoCss = [
  /* 胶片条 */
  '.app-moto-tour .mt-film{display:flex;gap:6px;overflow-x:auto;',
  '-webkit-overflow-scrolling:touch;padding-bottom:2px;scrollbar-width:none;}',
  '.app-moto-tour .mt-film::-webkit-scrollbar{display:none;}',
  '.app-moto-tour .mt-frame{flex:0 0 104px;margin:0;}',
  '.app-moto-tour .mt-frame .app-photo{width:104px;height:92px;border-radius:7px;',
  'background:var(--mt-soft);display:grid;place-items:center;font-size:1.15em;',
  'color:var(--mt-accent);}',
  '.app-moto-tour .mt-frame:nth-child(2n) .app-photo{background:var(--mt-deep);',
  'color:var(--mt-hivis);}',
  '.app-moto-tour .mt-frame figcaption{margin-top:3px;font-size:.64em;line-height:1.4;',
  'color:var(--app-muted);text-align:center;}',
  /* 错落贴纸变体 —— 整块高度 < 230px；小图直接给 height（aspect-ratio 与 max-height 不叠加） */
  '.app-moto-tour .mt-stickers{position:relative;display:grid;',
  'grid-template-columns:1.25fr 1fr;grid-template-rows:auto auto;gap:7px;',
  'padding:3px 4px 5px 2px;}',
  '.app-moto-tour .mt-sticker-main{grid-column:1;grid-row:1/3;margin:0;',
  'transform:rotate(-1.6deg);z-index:1;}',
  '.app-moto-tour .mt-sticker-main .app-photo{aspect-ratio:1/1;border-radius:8px;',
  'background:var(--mt-soft);display:grid;place-items:center;font-size:1.35em;}',
  '.app-moto-tour .mt-sticker-small1{grid-column:2;grid-row:1;margin:0;',
  'transform:rotate(2.2deg);z-index:2;}',
  '.app-moto-tour .mt-sticker-small2{grid-column:2;grid-row:2;margin:-4px 0 0 7px;',
  'transform:rotate(-2.4deg);z-index:2;}',
  '.app-moto-tour .mt-sticker-small1 .app-photo{height:84px;border-radius:7px;',
  'background:var(--mt-deep);display:grid;place-items:center;font-size:1em;',
  'color:var(--mt-hivis);}',
  '.app-moto-tour .mt-sticker-small2 .app-photo{height:84px;border-radius:7px;',
  'background:var(--mt-hivis);display:grid;place-items:center;font-size:.95em;',
  'color:#26302f;}',
  '.app-moto-tour .mt-stickers figcaption{margin-top:3px;font-size:.66em;',
  'line-height:1.4;color:var(--app-muted);text-align:center;}'
].join("");

/* -----------------------------------------------------------------------------
   §12.5 · 三樱花分割线 —— 原版 Sakura Fusion v2 资产（84×20，15 条 path）
   每条 path 直接写 fill，宿主清洗拆掉 <g> 也不会变黑。
   -------------------------------------------------------------------------- */
var BLOSSOM_PATHS = [
  ["M 12 10 C 8.03 8.83 7.03 6.77 10.33 4.53 L 12 6.49 L 13.67 4.53 C 16.97 6.77 15.97 8.83 12 10 Z", null],
  ["M 12 10 C 9.11 12.83 7.08 12.83 5.44 9.91 L 10.51 9.2 Z", null],
  ["M 12 10 C 12.29 13.66 11.03 15.19 7.74 15.22 L 10.51 9.2 Z", null],
  ["M 12 10 C 14.89 12.83 14.89 14.86 12 16.53 L 13.49 9.2 Z", null],
  ["M 12 10 C 12.29 6.34 13.81 5.1 16.95 6.21 L 13.49 9.2 Z", null],
  ["M 42 10 C 38.03 8.83 37.03 6.77 40.33 4.53 L 42 6.49 L 43.67 4.53 C 46.97 6.77 45.97 8.83 42 10 Z", "0.7"],
  ["M 42 10 C 39.11 12.83 37.08 12.83 35.44 9.91 L 40.51 9.2 Z", "0.7"],
  ["M 42 10 C 42.29 13.66 41.03 15.19 37.74 15.22 L 40.51 9.2 Z", "0.7"],
  ["M 42 10 C 44.89 12.83 44.89 14.86 42 16.53 L 43.49 9.2 Z", "0.7"],
  ["M 42 10 C 42.29 6.34 43.81 5.1 46.95 6.21 L 43.49 9.2 Z", "0.7"],
  ["M 72 10 C 68.03 8.83 67.03 6.77 70.33 4.53 L 72 6.49 L 73.67 4.53 C 76.97 6.77 75.97 8.83 72 10 Z", "0.4"],
  ["M 72 10 C 69.11 12.83 67.08 12.83 65.44 9.91 L 70.51 9.2 Z", "0.4"],
  ["M 72 10 C 72.29 13.66 71.03 15.19 67.74 15.22 L 70.51 9.2 Z", "0.4"],
  ["M 72 10 C 74.89 12.83 74.89 14.86 72 16.53 L 73.49 9.2 Z", "0.4"],
  ["M 72 10 C 72.29 6.34 73.81 5.1 76.95 6.21 L 73.49 9.2 Z", "0.4"]
];

function mtDivider() {
  var paths = BLOSSOM_PATHS.map(function (pair) {
    var opacity = pair[1] ? ' opacity="' + pair[1] + '"' : "";
    return '<path d="' + pair[0] + '" fill="var(--accent,#e7a4b7)"' + opacity + "/>";
  }).join("");
  return '<div class="mt-divider" data-moto-block="divider" aria-hidden="true">' +
    '<span class="mt-divider-line"></span>' +
    '<span class="mt-divider-icon">' +
    '<svg viewBox="0 0 84 20" aria-hidden="true" style="display:block;width:84px;height:20px">' +
    paths + "</svg></span>" +
    '<span class="mt-divider-line"></span></div>';
}

/* -----------------------------------------------------------------------------
   示例内容（原创，短而具体）
   -------------------------------------------------------------------------- */
var motoHtml = mtPage(
  '<header class="mt-cover" data-moto-block="cover">' +
    '<p class="mt-kicker"><span class="mt-plate">G318</span> Moto Tour · 摩旅手记</p>' +
    '<h1 class="mt-title">翻过云岭的第一天</h1>' +
    '<p class="mt-lead">早上六点从康定出发，到新都桥<span class="nb">一百二十公里</span>，膝盖有点抗议。</p>' +
    '<ul class="mt-tags"><li>川藏线</li><li>晴转多云</li><li>ADV 650</li>' +
    '<li>垭口 4300m</li></ul>' +
  '</header>',
  [
    '<section class="mt-bike" data-moto-block="bike">' +
      '<div class="mt-bike-main">' +
        '<h3>ADV 650 · 旅行版</h3>' +
        '<p>原厂护杠拆了，加装 45L 尾包和车载 12V 电源。胎压从 2.5 降到 2.2，后轮阻力小一点。</p>' +
      '</div>' +
      '<div class="mt-bike-tag">650<em>cc</em></div>' +
    '</section>',

    '<section class="mt-odo" data-moto-block="odo">' +
      '<div class="mt-odo-cell"><b>412</b><span>本日公里</span></div>' +
      '<div class="mt-odo-cell"><b>4.2</b><span>百公里油耗</span></div>' +
    '</section>',

    '<section class="mt-route" data-moto-block="route">' +
      '<div class="mt-route-line">' +
        '<span class="mt-node is-start"><i></i><b>康定</b><em>0 km</em></span>' +
        '<span class="mt-node"><i></i><b>云岭垭口</b><em>38 km</em></span>' +
        '<span class="mt-node is-end"><i></i><b>新都桥</b><em>120 km</em></span>' +
      '</div>' +
    '</section>',

    '<section class="mt-climb" data-moto-block="climb">' +
      '<div class="mt-climb-head"><b>爬升剖面</b><i>云岭 · 4300m</i></div>' +
      '<div class="mt-climb-bars">' +
        '<span style="height:18%"></span><span style="height:26%"></span>' +
        '<span style="height:34%"></span><span style="height:30%"></span>' +
        '<span style="height:48%"></span><span style="height:62%"></span>' +
        '<span style="height:74%"></span><span style="height:88%"></span>' +
        '<span style="height:96%"></span><span style="height:100%"></span>' +
        '<span style="height:92%"></span><span style="height:74%"></span>' +
      '</div>' +
      '<div class="mt-climb-scale"><span>康定 2560m</span><span>垭口 4300m</span>' +
      '<span>新都桥 3300m</span></div>' +
    '</section>',

    '<section class="mt-photos" data-moto-block="photos">' +
      '<div class="mt-film">' +
        '<figure class="mt-frame"><div class="app-photo">🏍</div><figcaption>康定出城</figcaption></figure>' +
        '<figure class="mt-frame"><div class="app-photo">⛰️</div><figcaption>云岭前</figcaption></figure>' +
        '<figure class="mt-frame"><div class="app-photo">🌫️</div><figcaption>垭口起雾</figcaption></figure>' +
        '<figure class="mt-frame"><div class="app-photo">🌾</div><figcaption>新都桥河谷</figcaption></figure>' +
      '</div>' +
      '<span class="mt-slide">›</span>' +
    '</section>',

    '<section class="mt-stops" data-moto-block="stops">' +
      '<div class="mt-stop"><i></i><div><b>08:40 · 塔公草原</b>' +
        '<span>风大到要按住帽子，云压得很低，红石经幡全被吹成一边。</span></div></div>' +
      '<div class="mt-stop"><i></i><div><b>11:20 · 新都桥</b>' +
        '<span>比预计早到一小时。午餐是便利店的泡面，水是温的。</span></div></div>' +
    '</section>',

    '<section class="mt-fuel" data-moto-block="fuel">' +
      '<b class="mt-label">加油记录</b>' +
      '<div class="mt-fuel-chips">' +
        '<span class="mt-chip"><em>康定</em>92#</span>' +
        '<span class="mt-chip"><em>云岭</em>95#</span>' +
        '<span class="mt-chip"><em>新都桥</em>92#</span>' +
      '</div>' +
    '</section>',

    '<section class="mt-load" data-moto-block="load">' +
      '<div class="mt-load-cell"><span class="mt-load-ico">尾包</span><b>45L 尾包</b></div>' +
      '<div class="mt-load-cell"><span class="mt-load-ico">补胎</span><b>补胎工具</b></div>' +
      '<div class="mt-load-cell"><span class="mt-load-ico">饮水</span><b>2L 水袋</b></div>' +
      '<div class="mt-load-cell"><span class="mt-load-ico">雨具</span><b>雨衣</b></div>' +
      '<div class="mt-load-cell"><span class="mt-load-ico">电源</span><b>12V 电源</b></div>' +
      '<div class="mt-load-cell"><span class="mt-load-ico">地图</span><b>离线地图</b></div>' +
    '</section>',

    '<section class="mt-surface" data-moto-block="surface">' +
      '<div class="mt-surface-row"><span class="mt-surface-name">铺装</span>' +
        '<span class="mt-surface-bar"><i style="width:72%"></i></span>' +
        '<span class="mt-surface-val">72%</span></div>' +
      '<div class="mt-surface-row"><span class="mt-surface-name">砂石</span>' +
        '<span class="mt-surface-bar"><i style="width:28%"></i></span>' +
        '<span class="mt-surface-val">28%</span></div>' +
    '</section>',

    '<blockquote class="mt-quote" data-moto-block="quote">' +
      '<p>山顶上零下两度，我的手机比我还紧张，直接冻关机了。</p>' +
      '<span class="from">—— 垭口停车时</span>' +
    '</blockquote>',

    '<details class="mt-fold" data-moto-block="details">' +
      '<summary>后胎在云岭之前扎过一次</summary>' +
      '<p>十点多在隧道口感觉车有点飘，停下来看是后胎慢慢漏气。补胎工具在尾包最外层，' +
      '三分钟换好，继续赶路。如果那次不是恰好带了工具，就得在四千米的路边等救援。</p>' +
    '</details>',

    '<p class="mt-closing" data-moto-block="closing">' +
      '到新都桥已经天黑。明天要去理塘，据说还有两个垭口。' +
    '</p>',

    mtDivider()
  ]
);

/* -----------------------------------------------------------------------------
   §12.6 · 验收断言的数据来源
   -------------------------------------------------------------------------- */
var motoBlocks = [
  { type: "cover", label: "刊头" },
  { type: "bike", label: "车辆卡" },
  { type: "odo", label: "里程条" },
  { type: "route", label: "路线节点" },
  { type: "climb", label: "爬升剖面" },
  { type: "photos", label: "胶片条" },
  { type: "stops", label: "停靠时间轴" },
  { type: "fuel", label: "加油串珠" },
  { type: "load", label: "装载清单" },
  { type: "surface", label: "路面构成" },
  { type: "quote", label: "引用" },
  { type: "details", label: "折叠" },
  { type: "closing", label: "收尾" },
  { type: "divider", label: "三樱花分割线" }
].map(Object.freeze);

var MOTO_TOUR = {
  profile: MOTO_PROFILE,
  blocks: motoBlocks,
  html: motoHtml,
  css: baseCss + motoCss + photoCss,
  blocksHtml: function () { return motoHtml; },
  blockCount: function () { return motoBlocks.length; }
};

if (typeof window !== "undefined") {
  window.XiaoyingMotoTour = MOTO_TOUR;
}
if (typeof module !== "undefined" && module.exports) {
  module.exports = MOTO_TOUR;
}
