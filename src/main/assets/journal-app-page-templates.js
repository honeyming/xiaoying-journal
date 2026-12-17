(function(){
  "use strict";

  function page(style,title,meta,modules){
    var body=modules.map(function(module){
      return module.replace(/></g,">\n<");
    }).join("\n");
    return '<div class="xy-littleh-page app-page '+style+'" '+
      'data-littleh-theme="light"><div class="wrap">'+
      '<header class="cover"><p class="date">小樱随记</p>'+
      '<h1>'+title+'</h1><p class="sub lead"></p>'+
      '<div class="meta"><span>'+meta+'</span></div></header>'+
      body+
      '<footer class="sign">小樱随记 · 给自己留下一页</footer>'+
      '</div></div>';
  }

  var commonCss=[
    '.journal-document .xy-littleh-page[data-littleh-theme="light"].app-page{',
    'display:block;min-width:0;box-sizing:border-box;',
    '--xy-page-pad:12px;--xy-header-gap:10px;',
    '--xy-para-gap:7px;--xy-body-size:15px;',
    '--xy-body-leading:1.65;',
    'padding:var(--xy-page-pad);font-size:var(--xy-body-size);',
    'line-height:var(--xy-body-leading);color:#342f2d;',
    'background:#fffdfb;border-radius:12px;overflow:hidden;}',
    '.app-page .wrap{width:100%;max-width:100%;min-width:0;}',
    '.app-page .cover{display:grid;gap:3px;',
    'padding-bottom:var(--xy-header-gap);',
    'margin-bottom:var(--xy-header-gap);',
    'border-bottom:1px solid #eadfd9;}',
    '.app-page .cover:after{content:"";width:32px;height:1px;',
    'margin-top:5px;background:#c87788;opacity:.55;}',
    '.app-page .date{margin:0;color:#a86f7d;font-size:.76em;',
    'font-weight:700;letter-spacing:.1em;text-transform:uppercase;}',
    '.app-page h1{margin:0;font-size:1.75em;line-height:1.18;',
    'font-weight:720;letter-spacing:-.035em;text-wrap:balance;}',
    '.app-page .lead{margin:4px 0 0;font-size:1.01em;',
    'line-height:1.55;color:#5c504c;}',
    '.app-page .meta{display:flex;flex-wrap:wrap;gap:4px;',
    'margin-top:3px;color:#806e68;font-size:.78em;}',
    '.app-page h2{font-size:1.08em;line-height:1.3;',
    'margin:11px 0 4px;color:#3d3331;}',
    '.app-page h3{font-size:.96em;line-height:1.35;',
    'margin:8px 0 3px;}',
    '.app-page p,.app-page ul,.app-page ol,.app-page table,',
    '.app-page blockquote,.app-page details{margin:0 0 var(--xy-para-gap);}',
    '.app-page ul,.app-page ol{padding-left:1.15em;}',
    '.app-page li{margin:2px 0;}',
    '.app-page .info{display:flex;flex-wrap:wrap;gap:4px;}',
    '.app-page .info span{padding:2px 6px;border:1px solid #eadfd9;',
    'border-radius:999px;font-size:.78em;background:#fff;}',
    '.app-page .quote{margin:8px 0;padding:6px 9px;',
    'border-left:2px solid #c87788;border-radius:0 7px 7px 0;',
    'background:linear-gradient(90deg,#fff5f7,#fffafb);}',
    '.app-page .quote p{margin:0;}',
    '.app-page .caption,.app-page .small-note{font-size:.78em;',
    'line-height:1.5;color:#8d7972;}',
    '.app-page .timeline{display:grid;gap:5px;padding-left:12px;',
    'border-left:1px solid #decac3;}',
    '.app-page .timeline p{position:relative;margin:0;}',
    '.app-page .timeline p:before{content:"";position:absolute;',
    'left:-16px;top:.48em;width:5px;height:5px;border-radius:50%;',
    'background:#c87788;}',
    '.app-page table{width:100%;border-collapse:collapse;font-size:.9em;}',
    '.app-page td,.app-page th{padding:4px 5px;',
    'border-bottom:1px solid #eadfd9;text-align:left;}',
    '.app-page .photo-big,.app-page .photo-note{display:grid;gap:4px;}',
    '.app-page .ph,.app-page .photo-slot{min-height:118px;display:grid;',
    'place-items:center;border-radius:8px;background:#f4efeb;',
    'color:#a58e87;text-align:center;font-size:.82em;}',
    '.app-page .photo-big{padding:5px;border-radius:10px;',
    'background:#fff;box-shadow:0 7px 20px rgba(82,55,50,.08);}',
    '.app-page .photo-big .caption{margin:0;padding:0 3px 2px;}',
    '.app-page .photo-big img,.app-page .photo-big video,',
    '.app-page .photo-note img,.app-page .photo-note video,',
    '.app-page .polaroids img,.app-page .polaroids video{display:block;',
    'width:100%;max-width:100%;height:auto;border-radius:7px;}',
    '.app-page .points{display:grid;gap:5px;}',
    '.app-page .pt{display:grid;grid-template-columns:22px minmax(0,1fr);',
    'gap:6px;padding-bottom:5px;border-bottom:1px solid #f0e7e2;}',
    '.app-page .pt b{color:#b25f73;}',
    '.app-page .recall{display:grid;grid-template-columns:1fr 1fr;',
    'gap:8px;padding:7px 8px;background:#f8f4f1;border-radius:8px;}',
    '.app-page .recall p{margin:0;}',
    '.app-page .word-card{padding:6px 8px;border:1px solid #eadfd9;',
    'border-radius:7px;background:linear-gradient(135deg,#fff,#fff9f7);}',
    '.app-page .fold{padding:5px 7px;border:1px solid #eadfd9;',
    'border-radius:7px;}',
    '.app-page .fold summary{cursor:pointer;font-weight:650;}',
    '.app-page .sign{margin-top:12px;padding-top:8px;',
    'border-top:1px solid #eadfd9;text-align:right;',
    'font-size:.76em;color:#8d7972;font-style:italic;}',
    '.app-page img,.app-page video,.app-page table{max-width:100%;}',
    '@media(max-width:360px){.app-page .recall{grid-template-columns:1fr;}}'
  ].join("");

  var roadCss=[
    '.app-roadbook{background:#fcfaf7;}',
    '.app-roadbook .cover{border-bottom-color:#dccfc7;}',
    '.app-roadbook .route{display:grid;gap:3px;padding:7px 9px;',
    'border-radius:8px;background:#f3ece6;}',
    '.app-roadbook .route strong{font-size:.94em;}',
    '.app-roadbook .stats{display:grid;',
    'grid-template-columns:repeat(4,minmax(0,1fr));gap:4px;}',
    '.app-roadbook .stats span{display:grid;place-items:center;',
    'min-height:42px;padding:4px;border-radius:7px;',
    'background:#fff;border:1px solid #e7ddd6;font-size:.7em;}',
    '.app-roadbook .stats b{font-size:1.35em;line-height:1;}',
    '.app-roadbook .gear{display:grid;',
    'grid-template-columns:1fr 1fr;gap:4px 8px;}',
    '.app-roadbook .gear p{margin:0;padding:4px 0;',
    'border-bottom:1px solid #efe6e0;}',
    '.app-roadbook .warning{padding:6px 8px;border-radius:7px;',
    'background:#fff4e8;border-left:2px solid #c79b5f;}',
    '.app-roadbook .polaroids{display:flex;gap:7px;overflow-x:auto;',
    'padding:2px 1px 7px;scrollbar-width:none;}',
    '.app-roadbook .polaroids::-webkit-scrollbar{display:none;}',
    '.app-roadbook .polaroids .ph{flex:0 0 78%;min-height:108px;}',
    '@media(max-width:360px){.app-roadbook .stats{',
    'grid-template-columns:1fr 1fr;}}'
  ].join("");

  var dailyCss=[
    '.app-daily-leaf{background:#fffdfb;}',
    '.app-daily-leaf .cover h1{max-width:12em;}',
    '.app-daily-leaf .cover .date{color:#a56577;}',
    '.app-daily-leaf .info span{background:#fffaf8;}',
    '.app-daily-leaf .timeline{border-left-color:#e1c4ca;}',
    '.app-daily-leaf .timeline p:before{background:#c77789;}',
    '.app-daily-leaf .points .pt{border-bottom:0;padding-bottom:3px;}',
    '.app-daily-leaf .recall{background:linear-gradient(135deg,#faf4f1,#fffafa);}',
    '.app-daily-leaf .fold{background:#fcf9f6;}'
  ].join("");

  var dailyHtml=page(
    "app-daily-leaf",
    "今天留下的这一页",
    "2026.05.16 · 晴 · 平静 · 青岚湖畔",
    [
      '<p class="info"><span>08:30</span><span>晴</span>'+
      '<span>平静</span><span>青岚湖畔</span></p>',
      '<section data-app-body>'+
      '<p class="lead">从今天最想留下的一件事开始。</p>'+
      '<h2>清晨</h2><p>写下醒来时的光线、声音，'+
      '以及最先想到的事。</p>'+
      '<h2>事情经过</h2><p>把真正发生的事按顺序写下。'+
      '这一段可以直接替换成今天的正文。</p></section>',
      '<h2>时间线</h2><div class="timeline">'+
      '<p><strong>上午</strong> 一个具体片段</p>'+
      '<p><strong>午后</strong> 变化发生</p>'+
      '<p><strong>夜晚</strong> 最后的感受</p></div>',
      '<div class="photo-big"><p class="ph">照片位：点击插入图片</p>'+
      '<p class="caption">时间 · 地点 · 一句旁注</p></div>',
      '<h2>值得记住</h2><div class="points">'+
      '<div class="pt"><b>01</b><span>第一件想留下的事。</span></div>'+
      '<div class="pt"><b>02</b><span>第二件想留下的事。</span></div>'+
      '<div class="pt"><b>03</b><span>第三件想留下的事。</span></div></div>',
      '<blockquote class="quote"><p>语音摘录或今天最想留下的一句话。</p>'+
      '<p class="caption">语音 · 00:32 · 08:42</p></blockquote>',
      '<div class="word-card"><strong>词义卡</strong>'+
      '<p>词语 · 读音 · 简明释义。</p></div>',
      '<div class="recall"><p><strong>当时</strong><br>原来的想法。</p>'+
      '<p><strong>后来</strong><br>现在的变化。</p></div>',
      '<details class="fold"><summary>一个舍不得忘的小细节</summary>'+
      '<p>把较长但不适合打断正文的细节放在这里。</p></details>',
      '<p><strong>写给以后：</strong>如果以后再读到这里，'+
      '我希望自己仍然记得今天的光线。</p>',
      '<p>这一天给未来留下了什么。</p>'
    ]
  );

  var roadbookHtml=page(
    "app-roadbook",
    "沿青岚湖慢行",
    "2026.05.16 · 12 km · 38 min",
    [
      '<p class="info"><span>08:30 出发</span>'+
      '<span>柳岸小区</span><span>10:30 返回</span></p>',
      '<div class="route"><strong>柳岸小区 → 青岚湖 → 家</strong>'+
      '<span class="caption">湖滨路 · 旧桥口 · 湖畔驿站</span></div>',
      '<div class="stats"><span><b>12</b>km</span>'+
      '<span><b>38</b>min</span><span><b>3</b>站</span>'+
      '<span><b>1</b>人</span></div>',
      '<section data-app-body><h2>这一路</h2>'+
      '<p>从出发时的天气、第一段路和路上最想留下的场景开始。'+
      '这一段可以直接替换成今天的正文。</p></section>',
      '<h2>时间线</h2><div class="timeline">'+
      '<p><strong>08:30</strong> 出发</p>'+
      '<p><strong>09:05</strong> 青岚湖</p>'+
      '<p><strong>10:30</strong> 返回</p></div>',
      '<h2>沿途画面</h2><div class="polaroids">'+
      '<div class="ph">主照片</div><div class="ph">第二张照片</div>'+
      '<div class="ph">第三张照片</div></div>'+
      '<p class="caption">地点 · 光线 · 当时正在发生什么</p>',
      '<h2>路况与补给</h2><p>天气、积雪、交通、加油与休息点。</p>',
      '<h2>装备</h2><div class="gear">'+
      '<p>护具</p><p>水与补给</p><p>充电与保暖</p><p>补胎工具</p></div>',
      '<h2>花费</h2><table><tr><td>交通</td><td>—</td></tr>'+
      '<tr><td>饮食</td><td>—</td></tr><tr><td>补给</td><td>—</td></tr></table>',
      '<blockquote class="quote"><p>这次真正记住的画面或一句话。</p></blockquote>',
      '<p class="warning"><strong>安全与下次：</strong>'+
      '写下需要避免的路况、天气或时段。</p>',
      '<p class="caption">最后修订 · 2026.05.16</p>'
    ]
  );

  window.XiaoyingAppPageTemplates=Object.freeze({
    templates:Object.freeze({
      "daily-leaf":Object.freeze({
        id:"daily-leaf",
        label:"Daily Leaf",
        pageStyleId:"app-daily-leaf",
        pageTemplate:true,
        html:dailyHtml,
        fullPageCss:commonCss+dailyCss
      }),
      roadbook:Object.freeze({
        id:"roadbook",
        label:"Roadbook",
        pageStyleId:"app-roadbook",
        pageTemplate:true,
        html:roadbookHtml,
        fullPageCss:commonCss+roadCss
      })
    })
  });
})();
