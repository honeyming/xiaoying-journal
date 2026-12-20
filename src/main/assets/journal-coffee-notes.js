/* =============================================================================
   Coffee Notes · 咖啡手札 —— 场景档案 + 模板
   -----------------------------------------------------------------------------
   按 xiaoying-post-templates skill §12（B 路线）实现：
     §12.1 设计意图档案（六元组 profile）
     §12.2 双层变量体系（共享层跟宿主 / 场景层独立）
     §12.3 渲染器契约（数据驱动 + variant）
     §12.4 多场景组织
     §12.5 三次返工的根因（已规避）
     §12.6 验收断言
   ========================================================================== */

/* -----------------------------------------------------------------------------
   §12.1 · 设计意图档案（taste 的载体）
   六个字段缺一不可 —— 见 skill references/design-profile-template.md
   -------------------------------------------------------------------------- */
var COFFEE_PROFILE = {
  id: "coffee-notes",
  family: "App",
  label: "Coffee Notes",
  purpose:
    "coffee-shop records built from tasting notes: brew method, bean origin, " +
    "flavour wheel, brewing parameters and what changed in the cup",
  avoidWhen:
    "the post is a route log, a long travelogue, a general diary day, " +
    "or contains no coffee at all",
  density: "compact",
  warmth: "sensory",
  elements: [
    ["info", "shop, date or drink metadata exists"],
    ["pour", "the brewing method or bean is known"],
    ["flavour", "tasting notes or a score can be written"],
    ["params", "brew ratio, temperature or time were measured"],
    ["cups", "two or more drinks can be compared"],
    ["beans", "origin, process or roast level matters to the story"],
    ["gear", "equipment used is worth remembering"],
    ["note", "one thing worth remembering about the cup"],
    ["quote", "the shop or the drink says something memorable"],
    ["fold", "secondary tasting detail can stay quiet"]
  ],
  rules: [
    "Use the Coffee Notes language: pour card, flavour wheel, parameter strip, cup comparison and bean cards.",
    "Keep it sensory and specific; do not reuse Daily Leaf's soft diary cards or Roadbook's route strip and metrics.",
    "Do not add a gear list unless equipment is actually part of the story.",
    "End with the original three-blossom divider centered at the bottom; no signature or footer."
  ]
};

/* -----------------------------------------------------------------------------
   §12.2 · 双层变量体系
   共享层（跟宿主阅读设置） + 场景层（咖啡色系，与 Daily Leaf / Roadbook 分离）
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

var coffeeCss = [
  /* ---- 场景层：焦糖褐 + 奶咖米 + 摩卡深 ---- */
  '.app-coffee-notes{',
  '--app-muted:#6f6154;--cn-ink:#2b2420;',
  '--cn-accent:#8a5a3b;          /* 焦糖褐 accent */',
  '--cn-crema:#c9884f;          /* 油脂橙 */',
  '--cn-soft:#f4ebe0;           /* 奶咖米 */',
  '--cn-deep:#4a3428;           /* 摩卡深 */',
  '--cn-paper:rgba(255,252,247,.86);',
  '--cn-line:rgba(74,52,40,.14);',
  'color:var(--cn-ink);}',

  /* ---- 刊头：冒泡标记 + 短标题 + 咖啡信息条 ---- */
  '.app-coffee-notes .cn-cover{padding:3px 2px 9px;margin-bottom:10px;',
  'border-bottom:1px solid var(--cn-line);}',
  '.app-coffee-notes .cn-kicker{display:inline-flex;align-items:center;gap:6px;',
  'margin:0 0 5px;color:var(--cn-accent);font-size:9.5px;font-weight:700;',
  'letter-spacing:.13em;text-transform:uppercase;}',
  /* 冒泡标记 —— Coffee Notes 的视觉签名（区别于 Daily Leaf 的叶片、Roadbook 的横线） */
  '.app-coffee-notes .cn-kicker:before{content:"";width:11px;height:11px;',
  'border:1.6px solid var(--cn-accent);border-radius:50%;',
  'box-shadow:inset 0 0 0 2px var(--cn-soft);background:var(--cn-accent);}',
  '.app-coffee-notes .cn-title{font-size:25px;line-height:1.18;letter-spacing:-.02em;',
  'color:var(--cn-ink);}',
  '.app-coffee-notes .cn-lead{margin:5px 0 0;font-size:1em;line-height:var(--lh);',
  'color:var(--app-muted);}',

  /* 咖啡信息条 —— 横向紧凑标签，不是徽章墙 */
  '.app-coffee-notes .cn-info{display:flex;flex-wrap:wrap;gap:4px;margin:7px 0 0;',
  'padding:0;list-style:none;}',
  '.app-coffee-notes .cn-info li{padding:2px 8px;border-radius:4px;',
  'background:var(--cn-soft);font-size:10px;line-height:1.45;color:var(--app-muted);',
  'border-left:2px solid var(--cn-crema);}',
  '.app-coffee-notes .cn-info li:first-child{background:var(--cn-accent);',
  'color:#fffaf5;border-left-color:var(--cn-crema);}',

  /* ---- 冲煮卡：主构图，左侧深色参数块 + 右侧描述 ---- */
  '.app-coffee-notes .cn-pour{display:grid;grid-template-columns:96px minmax(0,1fr);',
  'gap:11px;align-items:stretch;}',
  '.app-coffee-notes .cn-pour-badge{background:var(--cn-deep);color:var(--cn-soft);',
  'border-radius:9px;padding:9px 7px;display:flex;flex-direction:column;',
  'justify-content:center;align-items:center;text-align:center;gap:2px;}',
  '.app-coffee-notes .cn-pour-badge b{font-size:20px;line-height:1;font-weight:700;',
  'color:var(--cn-crema);font-variant-numeric:tabular-nums;}',
  '.app-coffee-notes .cn-pour-badge span{font-size:8.5px;letter-spacing:.08em;',
  'opacity:.72;}',
  '.app-coffee-notes .cn-pour-body{min-width:0;}',
  '.app-coffee-notes .cn-pour-body h3{font-size:1.02em;line-height:1.35;margin:0 0 2px;}',
  '.app-coffee-notes .cn-pour-body p{margin:0;font-size:.84em;line-height:1.55;',
  'color:var(--app-muted);}',

  /* ---- 参数条：四列紧凑指标 ---- */
  '.app-coffee-notes .cn-params{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));',
  'gap:1px;background:var(--cn-line);border:1px solid var(--cn-line);border-radius:8px;',
  'overflow:hidden;}',
  '.app-coffee-notes .cn-param{background:var(--cn-paper);padding:6px 3px;text-align:center;}',
  '.app-coffee-notes .cn-param b{display:block;font-size:15px;line-height:1.1;',
  'color:var(--cn-accent);font-variant-numeric:tabular-nums;}',
  '.app-coffee-notes .cn-param span{display:block;margin-top:2px;font-size:8px;',
  'letter-spacing:.04em;color:var(--app-muted);}',

  /* ---- 风味构成：横向比例条 + 与色段一一对应的图例 ---- */
  '.app-coffee-notes .cn-wheel{padding:9px 11px;border-radius:9px;',
  'background:var(--cn-soft);}',
  '.app-coffee-notes .cn-wheel-head{display:flex;justify-content:space-between;',
  'align-items:baseline;gap:8px;margin-bottom:6px;}',
  '.app-coffee-notes .cn-wheel-head b{font-size:.78em;color:var(--cn-accent);',
  'letter-spacing:.06em;}',
  '.app-coffee-notes .cn-wheel-head i{font-style:normal;font-size:.72em;color:var(--app-muted);}',
  /* 风味比例条 —— 分段比例用 flex:权重 */
  '.app-coffee-notes .cn-wheel-bar{display:flex;height:9px;border-radius:5px;',
  'overflow:hidden;margin-bottom:8px;}',
  '.app-coffee-notes .cn-wheel-bar i{display:block;height:100%;',
  'border-right:1px solid var(--cn-soft);}',
  '.app-coffee-notes .cn-wheel-bar i:last-child{border-right:0;}',
  '.app-coffee-notes .cn-wheel-bar i:nth-child(1){background:var(--cn-deep);}',
  '.app-coffee-notes .cn-wheel-bar i:nth-child(2){background:var(--cn-accent);}',
  '.app-coffee-notes .cn-wheel-bar i:nth-child(3){background:var(--cn-crema);}',
  '.app-coffee-notes .cn-wheel-bar i:nth-child(4){background:#b78a6a;}',
  '.app-coffee-notes .cn-wheel-bar i:nth-child(5){background:#d3b89c;}',
  /* 图例：色块与比例条一一对应（不是统一橙点） */
  '.app-coffee-notes .cn-notes{display:flex;flex-wrap:wrap;gap:4px 12px;',
  'font-size:.76em;color:var(--app-muted);}',
  '.app-coffee-notes .cn-notes span{display:inline-flex;align-items:center;gap:5px;}',
  '.app-coffee-notes .cn-notes span:before{content:"";width:8px;height:8px;',
  'border-radius:2px;flex:0 0 auto;}',
  '.app-coffee-notes .cn-notes span:nth-child(1):before{background:var(--cn-deep);}',
  '.app-coffee-notes .cn-notes span:nth-child(2):before{background:var(--cn-accent);}',
  '.app-coffee-notes .cn-notes span:nth-child(3):before{background:var(--cn-crema);}',
  '.app-coffee-notes .cn-notes span:nth-child(4):before{background:#b78a6a;}',
  '.app-coffee-notes .cn-notes span:nth-child(5):before{background:#d3b89c;}',
  '.app-coffee-notes .cn-notes span > b{font-weight:600;color:var(--cn-ink);}',
  '.app-coffee-notes .cn-notes span > i{font-style:normal;font-size:.86em;color:var(--cn-ink);}',

  /* ---- 杯测对比：两栏 ---- */
  '.app-coffee-notes .cn-cups{display:grid;grid-template-columns:1fr 1fr;gap:8px;}',
  '.app-coffee-notes .cn-cup{padding:8px 9px;border-radius:9px;',
  'background:var(--cn-paper);border:1px solid var(--cn-line);}',
  '.app-coffee-notes .cn-cup:nth-child(2){background:var(--cn-soft);border-color:transparent;}',
  '.app-coffee-notes .cn-cup b{display:block;font-size:.82em;margin-bottom:1px;}',
  '.app-coffee-notes .cn-cup span{display:block;font-size:.72em;line-height:1.5;',
  'color:var(--app-muted);}',

  /* ---- 豆卡：豆种 + 处理法 + 烘焙度 ---- */
  '.app-coffee-notes .cn-beans{display:flex;flex-direction:column;gap:6px;}',
  '.app-coffee-notes .cn-bean{display:grid;grid-template-columns:30px minmax(0,1fr) auto;',
  'gap:8px;align-items:center;padding:7px 9px;border-radius:8px;',
  'background:var(--cn-paper);}',
  '.app-coffee-notes .cn-bean:nth-child(even){background:var(--cn-soft);}',
  '.app-coffee-notes .cn-bean-dot{width:26px;height:26px;border-radius:50%;',
  'background:var(--cn-deep);display:grid;place-items:center;',
  'font-size:.72em;color:var(--cn-crema);font-weight:700;}',
  '.app-coffee-notes .cn-bean b{font-size:.84em;display:block;}',
  '.app-coffee-notes .cn-bean span{font-size:.7em;color:var(--app-muted);}',
  /* 烘焙度标签 —— 两条都必须同一套组件（不要被 nth-child 误伤） */
  '.app-coffee-notes .cn-bean em{font-style:normal;font-size:.68em;color:var(--cn-accent);',
  'background:var(--cn-soft);padding:2px 6px;border-radius:3px;white-space:nowrap;}',
  '.app-coffee-notes .cn-bean:nth-child(even) em{background:var(--cn-paper);',
  'color:var(--cn-accent);}',

  /* ---- 器具清单：双列方框勾选 ---- */
  '.app-coffee-notes .cn-gear{display:grid;grid-template-columns:1fr 1fr;gap:3px 10px;}',
  '.app-coffee-notes .cn-gear-item{display:grid;grid-template-columns:15px minmax(0,1fr);',
  'gap:6px;align-items:start;padding:4px 0;font-size:.8em;line-height:1.45;}',
  '.app-coffee-notes .cn-gear-item:before{content:"";width:13px;height:13px;margin-top:1px;',
  'border:1.5px solid var(--cn-line);border-radius:2px;background:var(--cn-paper);}',
  '.app-coffee-notes .cn-gear-item.is-done:before{background:var(--cn-accent);',
  'border-color:var(--cn-accent);}',
  '.app-coffee-notes .cn-gear-item.is-done span{color:var(--app-muted);}',

  /* ---- 旁注：左侧虚线，且收窄（不是满宽）—— 制造宽度层次 ---- */
  '.app-coffee-notes .cn-aside{padding:3px 0 3px 10px;max-width:88%;',
  'border-left:1px dashed var(--cn-crema);font-size:.84em;line-height:1.6;',
  'color:var(--app-muted);}',
  '.app-coffee-notes .cn-aside b{display:block;margin-bottom:1px;font-size:.74em;',
  'color:var(--cn-accent);}',

  /* ---- 折叠便签 ---- */
  '.app-coffee-notes .cn-fold{padding:7px 9px;border-radius:9px;',
  'background:var(--cn-paper);border:1px solid var(--cn-line);}',
  '.app-coffee-notes .cn-fold summary{display:flex;align-items:center;',
  'justify-content:space-between;gap:8px;font-size:.82em;font-weight:650;',
  'line-height:1.45;color:var(--cn-ink);}',
  '.app-coffee-notes .cn-fold summary:after{content:"＋";color:var(--cn-accent);',
  'font-size:1.1em;line-height:1;}',
  '.app-coffee-notes .cn-fold[open] summary:after{content:"－";}',
  '.app-coffee-notes .cn-fold p{margin:6px 0 0;font-size:.8em;line-height:1.55;',
  'color:var(--app-muted);}',

  /* ---- 引用：摩卡深底反白（略窄，制造宽度层次） ---- */
  '.app-coffee-notes .cn-quote{margin:0;padding:10px 12px;border-radius:10px;',
  'max-width:92%;background:var(--cn-deep);color:var(--cn-soft);',
  'font-size:.94em;line-height:1.55;position:relative;}',
  '.app-coffee-notes .cn-quote:before{content:"“";position:absolute;left:8px;top:2px;',
  'font-family:Georgia,serif;font-size:34px;line-height:1;color:var(--cn-crema);',
  'opacity:.5;}',
  '.app-coffee-notes .cn-quote p{margin:0 0 0 18px;}',
  '.app-coffee-notes .cn-quote .from{display:block;margin:5px 0 0 18px;font-style:normal;',
  'font-size:.72em;opacity:.68;}',

  /* ---- 收尾 ---- */
  '.app-coffee-notes .cn-closing{padding:8px 10px;border-radius:8px;',
  'background:var(--cn-soft);font-size:.82em;line-height:1.55;color:#5a463a;}',

  /* ---- 窄屏 ---- */
  '@media(max-width:350px){.app-coffee-notes .cn-title{font-size:23px;}',
  '.app-coffee-notes .cn-cups{grid-template-columns:1fr;}',
  '.app-coffee-notes .cn-gear{grid-template-columns:1fr;}',
  '.app-coffee-notes .cn-params{grid-template-columns:repeat(2,minmax(0,1fr));}}'
].join("");

/* -----------------------------------------------------------------------------
   §12.3 · 渲染器契约
   删块 = 从 blocks 数组删一项；未知 type 静默跳过；顺序 = 数组顺序
   -------------------------------------------------------------------------- */
function cnPage(coverHtml, modules) {
  return '<div class="xy-littleh-page app-page app-coffee-notes" ' +
    'data-littleh-theme="light"><div class="wrap">' +
    coverHtml +
    '<div class="app-body" data-app-body>' +
    modules.map(function (module) { return module.replace(/></g, ">\n<"); }).join("\n") +
    '</div></div></div>';
}

/* -----------------------------------------------------------------------------
   §12.3 · variant 机制 —— 照片区两种构图
   同一 type + variant，不是每个组合一个 type
   -------------------------------------------------------------------------- */
function cnPhotos(variant, items) {
  if (variant === "strip") {
    /* 横向胶片条 —— 每格固定宽，可横向滑动 */
    return '<div class="cn-film">' + items.map(function (item) {
      return '<figure class="cn-frame"><div class="app-photo">' + (item.emoji || "☕") +
        '</div><figcaption>' + (item.cap || "") + "</figcaption></figure>";
    }).join("") + "</div>";
  }
  /* 默认：错落贴纸组 —— 主图 + 两张偏移小图 */
  return '<div class="cn-stickers">' + items.map(function (item, index) {
    var cls = index === 0 ? "cn-sticker-main" : "cn-sticker-small" + index;
    return '<figure class="' + cls + '"><div class="app-photo">' + (item.emoji || "☕") +
      '</div><figcaption>' + (item.cap || "") + "</figcaption></figure>";
  }).join("") + "</div>";
}

/* 照片区样式 —— 跟渲染器配套 */
var photoCss = [
  /* 错落贴纸组：主图 + 两张偏移小图，右下偏移叠压
     构图约束：整块高度必须 < 230px，否则照片区独吞一屏。
     做法：主图 4:5（≈215px），右侧两张限高 104/72px，网格行由内容定高。 */
  '.app-coffee-notes .cn-stickers{position:relative;display:grid;',
  'grid-template-columns:1.25fr 1fr;grid-template-rows:auto auto;gap:7px;',
  'padding:3px 4px 5px 2px;}',
  '.app-coffee-notes .cn-sticker-main{grid-column:1;grid-row:1/3;margin:0;',
  'transform:rotate(-1.6deg);z-index:1;}',
  '.app-coffee-notes .cn-sticker-main .app-photo{aspect-ratio:1/1;',
  'border-radius:8px;background:var(--cn-soft);display:grid;place-items:center;',
  'font-size:1.35em;}',
  '.app-coffee-notes .cn-sticker-small1{grid-column:2;grid-row:1;margin:0;',
  'transform:rotate(2.2deg);z-index:2;}',
  '.app-coffee-notes .cn-sticker-small2{grid-column:2;grid-row:2;margin:-4px 0 0 7px;',
  'transform:rotate(-2.4deg);z-index:2;}',
  /* 小图限高 —— aspect-ratio + max-height 不生效（宽由比例定，max-height 被忽略），
     必须直接给 height，宽度交给 grid */
  '.app-coffee-notes .cn-sticker-small1 .app-photo{',
  'height:84px;border-radius:7px;background:var(--cn-deep);',
  'display:grid;place-items:center;font-size:1em;color:var(--cn-crema);}',
  '.app-coffee-notes .cn-sticker-small2 .app-photo{',
  'height:84px;border-radius:7px;background:var(--cn-accent);',
  'display:grid;place-items:center;font-size:.95em;color:#fdf3e7;}',
  '.app-coffee-notes .cn-stickers figcaption{margin-top:3px;font-size:.66em;',
  'line-height:1.4;color:var(--app-muted);text-align:center;}',

  /* 胶片条：每格固定 104×92，横向滑动 */
  '.app-coffee-notes .cn-film{display:flex;gap:6px;overflow-x:auto;',
  '-webkit-overflow-scrolling:touch;padding-bottom:2px;scrollbar-width:none;}',
  '.app-coffee-notes .cn-film::-webkit-scrollbar{display:none;}',
  '.app-coffee-notes .cn-frame{flex:0 0 104px;margin:0;}',
  '.app-coffee-notes .cn-frame .app-photo{width:104px;height:92px;border-radius:7px;',
  'background:var(--cn-soft);display:grid;place-items:center;font-size:1.15em;',
  'color:var(--cn-accent);}',
  '.app-coffee-notes .cn-frame:nth-child(2n) .app-photo{background:var(--cn-deep);',
  'color:var(--cn-crema);}',
  '.app-coffee-notes .cn-frame figcaption{margin-top:3px;font-size:.64em;line-height:1.4;',
  'color:var(--app-muted);text-align:center;}'
].join("");

/* -----------------------------------------------------------------------------
   示例内容（原创，短而具体）
   -------------------------------------------------------------------------- */
var coffeeHtml = cnPage(
  '<header class="cover cn-cover" data-coffee-block="cover">' +
    '<p class="cn-kicker">Coffee Notes · 咖啡手札</p>' +
    '<h1 class="cn-title">第三杯才是那杯</h1>' +
    '<p class="cn-lead">同一家店，换了两次粉水比，才喝到它本来的样子。</p>' +
    '<ul class="cn-info"><li>云栖 · 手冲</li><li>埃塞 · 日晒</li>' +
    '<li>92℃ / 1:16</li><li>浅烘</li></ul>' +
  '</header>',
  [
    '<section class="cn-pour" data-coffee-block="pour">' +
      '<div class="cn-pour-badge"><b>1:16</b><span>粉水比</span></div>' +
      '<div class="cn-pour-body">' +
        '<h3>耶加雪菲 · 孔加</h3>' +
        '<p>前两杯按店里推荐的 1:15 冲，酸得很直接，像没熟的柑橘。第三杯把粉水比放到 1:16，' +
        '水温降到 92℃，柑橘退到后面，剩下的是茉莉和一点点蜂蜜。</p>' +
      '</div>' +
    '</section>',

    '<section class="cn-params" data-coffee-block="params">' +
      '<div class="cn-param"><b>15</b><span>粉量 g</span></div>' +
      '<div class="cn-param"><b>240</b><span>注水 mL</span></div>' +
      '<div class="cn-param"><b>92</b><span>水温 ℃</span></div>' +
      '<div class="cn-param"><b>2:40</b><span>总时间</span></div>' +
    '</section>',

    '<section class="cn-wheel" data-coffee-block="flavour">' +
      '<div class="cn-wheel-head"><b>风味构成</b><i>第三杯</i></div>' +
      '<div class="cn-wheel-bar">' +
        '<i style="flex:40"></i><i style="flex:27"></i><i style="flex:17"></i>' +
        '<i style="flex:9"></i><i style="flex:7"></i>' +
      '</div>' +
      '<div class="cn-notes">' +
        '<span><b>柑橘</b><i>40%</i></span>' +
        '<span><b>茉莉</b><i>27%</i></span>' +
        '<span><b>蜂蜜</b><i>17%</i></span>' +
        '<span><b>可可</b><i>9%</i></span>' +
        '<span><b>余韵</b><i>7%</i></span>' +
      '</div>' +
    '</section>',

    '<section class="cn-stickers" data-coffee-block="photos">' +
      '<figure class="cn-sticker-main"><div class="app-photo">☕</div>' +
      '<figcaption>第三杯 · 放凉以后更甜</figcaption></figure>' +
      '<figure class="cn-sticker-small1"><div class="app-photo">🫘</div>' +
      '<figcaption>当天的豆子</figcaption></figure>' +
      '<figure class="cn-sticker-small2"><div class="app-photo">🫖</div>' +
      '<figcaption>续了半壶</figcaption></figure>' +
    '</section>',

    '<section class="cn-cups" data-coffee-block="cups">' +
      '<div class="cn-cup"><b>第二杯 · 1:15</b>' +
      '<span>酸在前面，收得很快。不好喝，但让我知道了要改。</span></div>' +
      '<div class="cn-cup"><b>第三杯 · 1:16</b>' +
      '<span>花香先出来，甜在中段。凉掉以后柑橘才回来一点。</span></div>' +
    '</section>',

    '<section class="cn-beans" data-coffee-block="beans">' +
      '<div class="cn-bean"><div class="cn-bean-dot">Y</div>' +
      '<div><b>耶加雪菲 · 孔加</b><span>日晒 · G1</span></div>' +
      '<em>浅烘</em></div>' +
      '<div class="cn-bean"><div class="cn-bean-dot">B</div>' +
      '<div><b>巴西 · 喜拉多</b><span>水洗 · 拼配基底</span></div>' +
      '<em>中深</em></div>' +
    '</section>',

    '<section class="cn-aside" data-coffee-block="aside">' +
      '<b>下次带自己的滤杯</b>' +
      '<p>店里的 V60 是 02 号，纸厚，流速比我的慢。同一包豆子在家里反而冲出更高的甜度。</p>' +
    '</section>',

    '<section class="cn-gear" data-coffee-block="gear">' +
      '<div class="cn-gear-item is-done"><span>手冲壶 · 400ml</span></div>' +
      '<div class="cn-gear-item is-done"><span>电子秤</span></div>' +
      '<div class="cn-gear-item is-done"><span>V60 02 滤杯</span></div>' +
      '<div class="cn-gear-item"><span>磨豆机 · 该换了</span></div>' +
    '</section>',

    '<blockquote class="cn-quote" data-coffee-block="quote">' +
      '<p>第三杯才甜，说明前两杯没白喝。</p>' +
      '<span class="from">—— 店员看我重冲时说的</span>' +
    '</blockquote>',

    '<details class="cn-fold" data-coffee-block="details">' +
      '<summary>关于闷蒸那 30 秒</summary>' +
      '<p>我总是闷太短，20 秒就开注，水段之间断了一下。今天跟着店员的节奏数到 30，' +
      '排气更稳，后面两段的水也走得顺。第三杯的好喝可能有一半是这 30 秒的功劳。</p>' +
    '</details>',

    '<p class="cn-closing" data-coffee-block="closing">' +
      '走的时候买了两包耶加，一包自己喝，一包塞给下周的自己。' +
    '</p>'
  ]
);

/* -----------------------------------------------------------------------------
   §12.6 · 验收断言 —— 见 references/renderer-contract.md §四
   -------------------------------------------------------------------------- */
var coffeeBlocks = [
  { type: "cover", label: "刊头" },
  { type: "pour", label: "冲煮卡" },
  { type: "params", label: "参数条" },
  { type: "flavour", label: "风味轮" },
  { type: "photos", label: "照片区" },
  { type: "cups", label: "杯测对比" },
  { type: "beans", label: "豆卡" },
  { type: "aside", label: "旁注" },
  { type: "gear", label: "器具清单" },
  { type: "quote", label: "引用" },
  { type: "details", label: "折叠" },
  { type: "closing", label: "收尾" }
].map(Object.freeze);

var COFFEE_NOTES = {
  profile: COFFEE_PROFILE,
  blocks: coffeeBlocks,
  html: coffeeHtml,
  css: baseCss + coffeeCss + photoCss,
  blocksHtml: function () { return coffeeHtml; },
  blockCount: function () { return coffeeBlocks.length; }
};

if (typeof window !== "undefined") {
  window.XiaoyingCoffeeNotes = COFFEE_NOTES;
}
if (typeof module !== "undefined" && module.exports) {
  module.exports = COFFEE_NOTES;
}
