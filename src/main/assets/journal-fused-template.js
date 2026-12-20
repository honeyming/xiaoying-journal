(function (root) {
  "use strict";

  var PAGE_CSS = [
    ".xy-littleh-page.xy-fused-page{",
    "--fj-page-pad-x:12px;",
    "--fj-page-pad-top:10px;",
    "--fj-page-pad-bottom:10px;",
    "--fj-body-size:calc(var(--reading-base-font-size,20px)*var(--reading-font-scale,1));",
    "--fj-body-leading:var(--reading-line-height,1.68);",
    "--fj-para-gap:var(--paragraph-gap,10px);",
    "--fj-section-gap-top:15px;",
    "--fj-section-gap-bottom:5px;",
    "--fj-media-gap:8px;",
    "--fj-accent:var(--pink,#a55366);",
    "--fj-accent-soft:var(--pink-field,#f8ecef);",
    "--fj-paper:var(--paper,var(--bg,#fffdfb));",
    "--fj-ink:inherit;",
    "--fj-ink-soft:var(--muted,#7f736f);",
    "--fj-line:var(--line,#e4dcd8);",
    "background:transparent;color:inherit;",
    "font-family:var(--reading-font-family,inherit);",
    "line-height:var(--reading-line-height,1.68);",
    "}",
    ".xy-fused-page .wrap{",
    "padding:var(--fj-page-pad-top) var(--fj-page-pad-x) var(--fj-page-pad-bottom);",
    "max-width:100%;overflow-wrap:anywhere;",
    "}",
    ".xy-fused-page svg{display:block;max-width:100%;height:auto;}",
    ".xy-fused-page .journal-app-accessory{max-width:100%;box-sizing:border-box;}",
    ".xy-fused-page [data-fused-block]{margin:0 0 var(--fj-media-gap);}",
    ".xy-fused-page[data-layout='journey']{--fj-accent:#8d5969;}",
    ".xy-fused-page[data-layout='photo-led']{--fj-media-gap:10px;}",
    ".xy-fused-page [data-fused-block][data-layout='two-column']{",
    "display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:8px;",
    "}",
    ".xy-fused-page [data-fused-block][data-layout='side-left'],",
    ".xy-fused-page [data-fused-block][data-layout='side-right']{",
    "display:grid;grid-template-columns:minmax(86px,38%) minmax(0,1fr);",
    "gap:9px;align-items:start;",
    "}",
    ".xy-fused-page [data-fused-block][data-layout='side-left']>figure,",
    ".xy-fused-page [data-fused-block][data-layout='side-left']>img,",
    ".xy-fused-page [data-fused-block][data-layout='side-left']>video{",
    "grid-row:1/span 2;",
    "}",
    ".xy-fused-page [data-fused-block][data-layout='side-right']>figure,",
    ".xy-fused-page [data-fused-block][data-layout='side-right']>img,",
    ".xy-fused-page [data-fused-block][data-layout='side-right']>video{",
    "grid-column:2;grid-row:1/span 2;",
    "}",
    ".xy-fused-page [data-fused-block][data-layout='side-right']>p{",
    "grid-column:1;",
    "}",
    ".xy-fused-page [data-fused-block][data-layout='full-width']{",
    "margin-left:calc(-1 * var(--fj-page-pad-x));",
    "margin-right:calc(-1 * var(--fj-page-pad-x));",
    "width:auto;max-width:none;",
    "}",
    ".xy-fused-page [data-fused-preset='soft']{",
    "padding:9px;border:1px solid var(--fj-line);border-radius:10px;background:#fbf7f5;",
    "}",
    ".xy-fused-page [data-fused-preset='accent']{",
    "padding:9px;border-radius:10px;background:var(--fj-accent-soft);",
    "}",
    ".xy-fused-page [data-fused-preset='compact']{margin-bottom:5px;}",
    ".xy-fused-page [data-fused-preset='bubble'] p{",
    "border-radius:3px 9px 9px 9px;",
    "}",
    ".xy-fused-page [data-fused-preset='line']{border-top:1px solid var(--fj-line);}",
    ".xy-fused-page [data-fused-preset='straight'] figure{transform:none!important;}",
    ".xy-fused-page [data-fused-preset='tilt'] figure:nth-child(odd){transform:rotate(-2deg)!important;}",
    ".xy-fused-page [data-fused-preset='light']{background:#f0ece9!important;}",
    ".xy-fused-page [data-fused-role='title'] h1,",
    ".xy-fused-page [data-fused-role='title'] h2{",
    "font-size:25px;line-height:1.14;letter-spacing:-.025em;",
    "margin:0 0 5px;color:var(--fj-ink);",
    "}",
    ".xy-fused-page [data-fused-role='lead']{",
    "font-size:14px;line-height:1.52;color:#685c58;margin:0;",
    "}",
    ".xy-fused-page [data-fused-role='meta']{display:flex;flex-wrap:wrap;gap:5px;margin-top:7px;}",
    ".xy-fused-page [data-fused-role='meta'] span{",
    "display:inline-flex;align-items:center;min-height:20px;padding:0 7px;",
    "border-radius:999px;background:#f5eeeb;color:#8b5662;",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:10px;",
    "}",
    ".xy-fused-page [data-fused-role='contents']{",
    "padding:7px 9px;border:1px solid var(--fj-line);border-radius:9px;",
    "background:#fbf8f6;margin-bottom:10px;",
    "}",
    ".xy-fused-page [data-fused-role='contents'] b{",
    "display:block;font-family:'Noto Sans SC',system-ui,sans-serif;",
    "font-size:9px;letter-spacing:.12em;color:var(--fj-accent);",
    "text-transform:uppercase;margin-bottom:5px;",
    "}",
    ".xy-fused-page [data-fused-role='contents'] ol{",
    "display:grid;grid-template-columns:1fr 1fr;gap:3px 8px;",
    "padding:0;margin:0;list-style:none;counter-reset:fj-toc;",
    "}",
    ".xy-fused-page [data-fused-role='contents'] li{",
    "counter-increment:fj-toc;font-family:'Noto Sans SC',system-ui,sans-serif;",
    "font-size:10px;line-height:1.3;color:#6f6460;",
    "}",
    ".xy-fused-page [data-fused-role='contents'] li:before{",
    "content:counter(fj-toc,decimal-leading-zero);",
    "font-size:8px;color:var(--fj-accent);margin-right:4px;",
    "}",
    ".xy-fused-page p{font-size:var(--fj-body-size);line-height:inherit;",
    "margin:0 0 var(--fj-para-gap);color:inherit;",
    "letter-spacing:var(--reading-letter-spacing,0px);}",
    ".xy-fused-page h2,.xy-fused-page h3{",
    "font-size:19px;line-height:1.25;margin:var(--fj-section-gap-top) 0 var(--fj-section-gap-bottom);",
    "letter-spacing:-.012em;color:var(--fj-ink);",
    "}",
    ".xy-fused-page [data-fused-dropcap='true']>p:first-of-type::first-letter{",
    "float:left;font-family:Georgia,'Noto Serif SC',serif;font-size:3.1em;",
    "line-height:.78;padding:.08em .12em 0 0;color:var(--fj-accent);font-weight:700;",
    "}",
    ".xy-fused-page [data-media-preset]{margin:var(--fj-media-gap) 0;}",
    ".xy-fused-page [data-media-preset='wide'],",
    ".xy-fused-page [data-media-preset='video-16-9']{",
    "border-radius:9px;overflow:hidden;background:#e8e0dc;",
    "}",
    ".xy-fused-page [data-media-preset='wide'] img,",
    ".xy-fused-page [data-media-preset='wide'] video{",
    "display:block;width:100%;max-height:62vh;object-fit:cover;",
    "}",
    ".xy-fused-page [data-media-preset='pair']{",
    "display:grid;grid-template-columns:1fr 1fr;gap:4px;",
    "}",
    ".xy-fused-page [data-media-preset='pair']>*{min-width:0;}",
    ".xy-fused-page [data-media-preset='pair'] img,",
    ".xy-fused-page [data-media-preset='pair'] video{",
    "display:block;width:100%;height:100%;object-fit:cover;border-radius:7px;",
    "}",
    ".xy-fused-page [data-media-preset='collage']{",
    "display:grid;grid-template-columns:repeat(3,1fr);gap:4px;",
    "}",
    ".xy-fused-page [data-media-preset='collage'] img,",
    ".xy-fused-page [data-media-preset='collage'] video{",
    "display:block;width:100%;height:100%;object-fit:cover;border-radius:6px;",
    "}",
    ".xy-fused-page [data-media-preset='collage']>:first-child{",
    "grid-column:span 2;grid-row:span 2;",
    "}",
    ".xy-fused-page [data-media-preset='side']{",
    "display:grid;grid-template-columns:minmax(86px,40%) 1fr;gap:9px;align-items:start;",
    "}",
    ".xy-fused-page [data-media-preset='side'] img,",
    ".xy-fused-page [data-media-preset='side'] video{",
    "width:100%;height:100%;object-fit:cover;border-radius:7px;",
    "}",
    ".xy-fused-page [data-media-preset='video-caption']{",
    "border-radius:9px;overflow:hidden;background:#181517;",
    "}",
    ".xy-fused-page [data-media-preset='video-caption'] video{",
    "display:block;width:100%;aspect-ratio:16/9;object-fit:cover;",
    "}",
    ".xy-fused-page [data-media-preset='strip'],",
    ".xy-fused-page [data-media-preset='polaroids'],",
    ".xy-fused-page [data-media-preset='filmstrip']{",
    "display:flex;gap:7px;overflow-x:auto;scrollbar-width:none;",
    "}",
    ".xy-fused-page [data-media-preset='strip']>*,",
    ".xy-fused-page [data-media-preset='polaroids']>*,",
    ".xy-fused-page [data-media-preset='filmstrip']>*{flex:0 0 30%;}",
    ".xy-fused-page [data-media-preset='polaroids']{align-items:flex-start;padding:8px 1px 5px;}",
    ".xy-fused-page [data-media-preset='polaroids'] figure{",
    "background:#fff;border:1px solid #e8e1dd;padding:5px 5px 8px;",
    "transform:rotate(-1.2deg);box-shadow:0 3px 10px rgba(52,39,42,.09);",
    "}",
    ".xy-fused-page [data-media-preset='polaroids'] figure:nth-child(2n){transform:rotate(1.5deg);}",
    ".xy-fused-page [data-media-preset='polaroids'] img,",
    ".xy-fused-page [data-media-preset='polaroids'] video{",
    "display:block;width:100%;aspect-ratio:1;object-fit:cover;",
    "}",
    ".xy-fused-page [data-media-preset='filmstrip']{",
    "padding:7px;border-radius:9px;background:#181517;",
    "}",
    ".xy-fused-page [data-media-preset='filmstrip'] img,",
    ".xy-fused-page [data-media-preset='filmstrip'] video{",
    "display:block;height:68px;width:100%;object-fit:cover;border-radius:2px;",
    "}",
    ".xy-fused-page [data-fused-role='caption']{",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:10px;",
    "line-height:1.4;color:#8c817c;margin:-3px 0 8px;",
    "}",
    ".xy-fused-page .xy-fused-placeholder{",
    "display:grid;place-items:center;min-height:72px;background:#f8f4f1;",
    "color:#9b6a76;font-size:26px;line-height:1;",
    "}",
    ".xy-fused-page [data-media-preset='polaroids'] .xy-fused-placeholder{",
    "width:100%;aspect-ratio:1;min-height:0;border-radius:3px;",
    "}",
    ".xy-fused-page [data-media-preset='polaroids'] figcaption{",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:9px;",
    "line-height:1.35;color:#6f6460;margin-top:4px;text-align:center;",
    "}",
    ".xy-fused-page [data-media-preset='collage'] .xy-fused-placeholder{",
    "min-height:76px;border-radius:6px;",
    "}",
    ".xy-fused-page [data-fused-role='quote'],",
    ".xy-fused-page [data-component-role='quote']{",
    "display:grid;grid-template-columns:32px 1fr;gap:6px;align-items:start;",
    "padding:8px 10px;background:var(--fj-accent-soft);border-radius:9px;",
    "}",
    ".xy-fused-page [data-fused-role='quote']>span{",
    "font-family:Georgia,serif;font-size:42px;line-height:.8;color:#bf7688;",
    "}",
    ".xy-fused-page [data-fused-role='quote'] p,",
    ".xy-fused-page [data-component-role='quote'] p{margin:0;}",
    ".xy-fused-page [data-fused-role='brace-note']{",
    "display:grid;grid-template-columns:22px 1fr;gap:8px;align-items:center;",
    "padding:7px 9px;background:#fbf7f4;border-radius:9px;",
    "}",
    ".xy-fused-page [data-fused-role='brace-note']>span{",
    "font-family:Georgia,serif;font-size:42px;line-height:1;color:#bd7a88;",
    "}",
    ".xy-fused-page [data-fused-role='brace-note'] p{margin:0;}",
    ".xy-fused-page [data-fused-role='dashed-frame']{",
    "padding:8px 10px;border:1px dashed rgba(173,120,132,.55);",
    "border-radius:9px;background:rgba(255,255,255,.72);",
    "}",
    ".xy-fused-page [data-fused-role='dashed-frame'] p{margin:0;}",
    ".xy-fused-page [data-fused-role='arrow-note']{",
    "display:grid;grid-template-columns:20px 1fr;gap:7px;align-items:start;",
    "padding:7px 9px;background:#fbf7f4;border-radius:9px;",
    "}",
    ".xy-fused-page [data-fused-role='arrow-note']>span{",
    "font-size:22px;line-height:1;color:#bd7a88;text-align:center;",
    "}",
    ".xy-fused-page [data-fused-role='arrow-note'] p{margin:0;}",
    ".xy-fused-page [data-fused-role='thumb-note']{",
    "display:grid;grid-template-columns:58px 1fr;gap:8px;align-items:center;",
    "padding:7px;border-radius:9px;background:#fbf7f5;",
    "}",
    ".xy-fused-page [data-fused-role='thumb-note']>img,",
    ".xy-fused-page [data-fused-role='thumb-note']>figure,",
    ".xy-fused-page [data-fused-role='thumb-note']>[data-media-item]{",
    "width:58px;height:58px;object-fit:cover;border-radius:6px;overflow:hidden;",
    "}",
    ".xy-fused-page [data-fused-role='thumb-note'] p{margin:0;}",
    ".xy-fused-page [data-fused-role='thumb-note']>[data-media-item]{",
    "display:grid;place-items:center;background:#f5eeeb;color:#9b6a76;font-size:26px;",
    "}",
    ".xy-fused-page [data-fused-role='dialogue']{display:grid;gap:5px;}",
    ".xy-fused-page [data-speech]{",
    "display:grid;grid-template-columns:32px 1fr;gap:7px;align-items:start;",
    "}",
    ".xy-fused-page [data-speech] b{",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:9px;",
    "line-height:1.3;color:var(--fj-accent);text-align:right;padding-top:4px;",
    "}",
    ".xy-fused-page [data-speech] p{",
    "padding:6px 8px;border-radius:3px 8px 8px 8px;background:#f6f0ed;",
    "font-size:13px;line-height:1.42;margin:0;",
    "}",
    ".xy-fused-page [data-fused-role='details']{",
    "border:1px solid var(--fj-line);border-radius:9px;background:#fbf8f6;overflow:hidden;",
    "}",
    ".xy-fused-page [data-fused-role='details'] summary{",
    "padding:8px 10px;font-family:'Noto Sans SC',system-ui,sans-serif;",
    "font-size:11px;font-weight:700;color:#6a5d58;",
    "}",
    ".xy-fused-page [data-fused-role='details']>div{padding:0 10px 9px;}",
    ".xy-fused-page [data-editor-only='true']{",
    "border:1px dashed #cebfc1;border-radius:9px;background:#fffaf9;",
    "min-height:58px;display:grid;place-items:center;color:#aa6877;",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:11px;",
    "}",
    ".xy-fused-page [data-fused-role='route']{",
    "padding:8px 9px;border:1px solid var(--fj-line);border-radius:9px;background:#fbf8f5;",
    "}",
    ".xy-fused-page [data-fused-role='stats']{",
    "display:grid;grid-template-columns:repeat(3,1fr);gap:5px;",
    "}",
    ".xy-fused-page [data-fused-role='stats']>*{",
    "padding:6px 4px;border-radius:8px;background:#f8f4f1;text-align:center;",
    "}",
    ".xy-fused-page [data-fused-role='stats'] strong{",
    "display:block;font-size:18px;line-height:1.15;color:var(--fj-accent);",
    "}",
    ".xy-fused-page [data-fused-role='stats'] span{",
    "display:block;font-family:'Noto Sans SC',system-ui,sans-serif;",
    "font-size:9px;line-height:1.3;color:var(--fj-ink-soft);margin-top:2px;",
    "}",
    ".xy-fused-page [data-fused-role='timeline']{",
    "position:relative;margin-left:5px;padding-left:14px;",
    "}",
    ".xy-fused-page [data-fused-role='timeline']:before{",
    "content:'';position:absolute;left:3px;top:4px;bottom:4px;width:1px;background:#e2d4d7;",
    "}",
    ".xy-fused-page [data-timeline-item]{position:relative;margin-bottom:6px;}",
    ".xy-fused-page [data-timeline-item]:before{",
    "content:'';position:absolute;left:-14px;top:4px;width:5px;height:5px;",
    "border-radius:50%;border:1px solid var(--fj-accent);background:var(--fj-paper);",
    "}",
    ".xy-fused-page [data-timeline-item] time,",
    ".xy-fused-page [data-timeline-item] .xy-fused-timeline-time{",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:9px;",
    "font-weight:700;color:var(--fj-accent);margin-right:6px;",
    "}",
    ".xy-fused-page [data-fused-role='callout']{",
    "padding:8px 9px;border-radius:8px;background:#f8f1ed;",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:11px;line-height:1.5;",
    "color:#6f5c57;",
    "}",
    ".xy-fused-page [data-component-role='callout'],",
    ".xy-fused-page [data-component-role='warning']{",
    "padding:8px 10px;border-radius:9px;background:#f8f1ed;",
    "border-left:2px solid var(--fj-accent);margin:5px 0 8px;",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:12px;line-height:1.52;",
    "color:#6f5c57;",
    "}",
    ".xy-fused-page [data-component-role='warning']{background:#faf0ec;border-left-color:#c9826f;}",
    ".xy-fused-page [data-component-role='ornament'],",
    ".xy-fused-page [data-fused-role='ornament']{",
    "display:block!important;margin:7px auto!important;text-align:center;",
    "color:var(--fj-accent);opacity:.82;max-width:100%;overflow:hidden;",
    "}",
    ".xy-fused-page [data-component-role='ornament']>svg,",
    ".xy-fused-page [data-fused-role='ornament']>svg{",
    "display:block;margin:0 auto;max-width:100%;",
    "}",
    ".xy-fused-page [data-component-role='ornament'][data-ornament-variant]{",
    "opacity:.9;",
    "}",
    ".xy-fused-page .sp-svg-ornament{display:block;width:min(100%,var(--svg-ornament-width,180px));margin:6px auto;color:var(--fj-accent,#a55366);line-height:0;opacity:.82}",
    ".xy-fused-page .sp-svg-ornament svg{display:block;width:100%;height:auto;max-width:100%;overflow:visible;fill:none;stroke:var(--fj-accent,#a55366);stroke-width:1.5;stroke-linecap:round;stroke-linejoin:round}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='sprig']{--svg-ornament-width:120px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='petals']{--svg-ornament-width:96px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='leaves']{--svg-ornament-width:132px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='flourish']{--svg-ornament-width:170px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='tape']{--svg-ornament-width:150px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='bookmark']{--svg-ornament-width:56px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='moon']{--svg-ornament-width:150px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='stars']{--svg-ornament-width:150px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='paperclip']{--svg-ornament-width:54px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='stamp']{--svg-ornament-width:78px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='arrow']{--svg-ornament-width:140px}",
    ".xy-fused-page .sp-svg-ornament[data-svg-ornament='bracket']{--svg-ornament-width:44px}",
    ".xy-fused-page [data-component-role='media-slot']{",
    "display:grid;place-items:center;min-height:64px;padding:10px;",
    "border:1px dashed var(--fj-line);border-radius:9px;",
    "background:rgba(255,255,255,.42);color:var(--fj-ink-soft);",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:10.5px;",
    "text-align:center;margin:5px 0 8px;",
    "}",
    ".xy-fused-page [data-component-role='summary'],",
    ".xy-fused-page [data-component-role='lead']{",
    "padding:8px 10px;border-left:2px solid var(--fj-accent);border-radius:0 9px 9px 0;",
    "background:rgba(248,241,237,.82);color:#685955;",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:12px;line-height:1.55;",
    "}",
    ".xy-fused-page [data-component-role='highlight'],",
    ".xy-fused-page [data-component-role='tip'],",
    ".xy-fused-page [data-component-role='closing']{",
    "padding:8px 10px;border:1px dashed var(--fj-line);border-radius:9px;",
    "background:rgba(255,252,250,.7);color:#6b5a56;font-size:12px;line-height:1.52;",
    "}",
    ".xy-fused-page [data-component-role='timeline'],",
    ".xy-fused-page [data-component-role='route'],",
    ".xy-fused-page [data-component-role='dialogue'],",
    ".xy-fused-page [data-component-role='checklist'],",
    ".xy-fused-page [data-component-role='budget'],",
    ".xy-fused-page [data-component-role='before-after'],",
    ".xy-fused-page [data-component-role='steps']{",
    "margin:5px 0 8px;padding:8px 10px;border:1px solid var(--fj-line);",
    "border-radius:9px;background:rgba(251,248,245,.86);display:grid;gap:5px;",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:11.5px;line-height:1.48;",
    "}",
    ".xy-fused-page [data-component-role='route']{",
    "display:flex;flex-wrap:wrap;align-items:center;gap:5px;color:#6d5559;",
    "}",
    ".xy-fused-page [data-component-role='route'] li{display:inline-flex;align-items:center;gap:5px;}",
    ".xy-fused-page [data-component-role='route'] li+li:before{content:'→';color:var(--fj-accent);}",
    ".xy-fused-page [data-component-role='timeline']{border-left:2px solid #dec9cf;padding-left:16px;}",
    ".xy-fused-page [data-component-role='timeline'] li{position:relative;margin:0;}",
    ".xy-fused-page [data-component-role='timeline'] li:before{",
    "content:'';position:absolute;left:-16px;top:.45em;width:6px;height:6px;",
    "border-radius:50%;border:1px solid var(--fj-accent);background:var(--fj-paper);",
    "}",
    ".xy-fused-page [data-component-role='timeline'] p,",
    ".xy-fused-page [data-component-role='route'] p,",
    ".xy-fused-page [data-component-role='dialogue'] p,",
    ".xy-fused-page [data-component-role='checklist'] p,",
    ".xy-fused-page [data-component-role='budget'] p,",
    ".xy-fused-page [data-component-role='before-after'] p,",
    ".xy-fused-page [data-component-role='steps'] p{margin:0;}",
    ".xy-fused-page [data-component-role='before-after']{grid-template-columns:repeat(2,minmax(0,1fr));}",
    ".xy-fused-page [data-component-role='checklist'] li:before{content:'✓';margin-right:6px;color:var(--fj-accent);font-weight:700;}",
    ".xy-fused-page [data-component-role='budget'] li{border-bottom:1px dashed var(--fj-line);padding-bottom:3px;}",
    ".xy-fused-page [data-component-role='fold'],",
    ".xy-fused-page [data-component-role='word-card']{",
    "padding:7px 10px;border:1px solid var(--fj-line);border-radius:9px;background:#fbf8f6;",
    "font-family:'Noto Sans SC',system-ui,sans-serif;font-size:11.5px;line-height:1.48;",
    "}",
    ".xy-fused-page [data-component-role='fold'] summary,",
    ".xy-fused-page [data-component-role='word-card'] strong{font-weight:700;color:var(--fj-accent);}",
    ".xy-fused-page [data-fused-role='end']{",
    "display:flex;align-items:center;gap:8px;padding:12px 0 1px;margin-bottom:0;",
    "}",
    ".xy-fused-page [data-fused-role='end'] i{",
    "height:1px;flex:1;background:linear-gradient(90deg,transparent,#e4d7d9,transparent);",
    "}",
    ".xy-fused-page [data-fused-role='end'] .sakura-divider{",
    "display:block;flex:0 0 120px;width:120px;height:26px;line-height:0;",
    "color:var(--fj-accent,#a5534f);opacity:.85;",
    "}",
    ".xy-fused-page [data-fused-role='end'] .sakura-divider svg{",
    "display:block;width:120px;height:26px;max-width:100%;overflow:visible;",
    "}",
    ".xy-fused-page [data-fused-role='end']>b{display:none;}"
  ].join("");

  function escapeHtml(value) {
    return String(value == null ? "" : value)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function plainText(value) {
    return String(value == null ? "" : value)
      .replace(/<br\s*\/?>/gi, "\n")
      .replace(/<[^>]*>/g, " ")
      .replace(/&nbsp;/gi, " ")
      .replace(/&amp;/gi, "&")
      .replace(/&lt;/gi, "<")
      .replace(/&gt;/gi, ">")
      .replace(/&quot;/gi, '"')
      .replace(/&#39;/gi, "'")
      .replace(/\s+/g, " ")
      .trim();
  }

  function attr(tag, name) {
    var match = String(tag || "").match(
      new RegExp("\\b" + name + "\\s*=\\s*([\"'])(.*?)\\1", "i")
    );
    return match ? match[2] : "";
  }

  function pageCss() {
    return PAGE_CSS;
  }

  function endMark() {
    return [
      '<footer data-fused-role="end" aria-label="End">',
      "<i></i>",
      '<span class="sakura-divider" aria-hidden="true" ' +
      'style="color:var(--fj-accent,var(--pink,#a5534f))">',
      '<svg viewBox="0 0 120 26" style="display:block;width:120px;height:26px">',
      '<path d="M 18 13 C 12.05 11.25 10.55 8.15 15.5 4.8 L 18 7.73 L 20.5 4.8 C 25.45 8.15 23.95 11.25 18 13 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path d="M 18 13 C 13.67 17.24 10.62 17.24 8.17 12.86 L 15.77 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path d="M 18 13 C 18.43 18.49 16.55 20.79 11.61 20.83 L 15.77 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path d="M 18 13 C 22.33 17.24 22.33 20.29 18 22.79 L 20.23 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path d="M 18 13 C 18.43 7.51 20.72 5.65 25.43 7.32 L 20.23 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path opacity="0.72" d="M 60 13 C 54.05 11.25 52.55 8.15 57.5 4.8 L 60 7.73 L 62.5 4.8 C 67.45 8.15 65.95 11.25 60 13 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path opacity="0.72" d="M 60 13 C 55.67 17.24 52.62 17.24 50.17 12.86 L 57.77 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path opacity="0.72" d="M 60 13 C 60.43 18.49 58.55 20.79 53.61 20.83 L 57.77 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path opacity="0.72" d="M 60 13 C 64.33 17.24 64.33 20.29 60 22.79 L 62.23 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path opacity="0.72" d="M 60 13 C 60.43 7.51 62.72 5.65 67.43 7.32 L 62.23 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path opacity="0.42" d="M 102 13 C 96.05 11.25 94.55 8.15 99.5 4.8 L 102 7.73 L 104.5 4.8 C 109.45 8.15 107.95 11.25 102 13 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path opacity="0.42" d="M 102 13 C 97.67 17.24 94.62 17.24 92.17 12.86 L 99.77 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path opacity="0.42" d="M 102 13 C 102.43 18.49 100.55 20.79 95.61 20.83 L 99.77 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path opacity="0.42" d="M 102 13 C 106.33 17.24 106.33 20.29 102 22.79 L 104.23 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      '<path opacity="0.42" d="M 102 13 C 102.43 7.51 104.72 5.65 109.43 7.32 L 104.23 11.8 Z" fill="var(--fj-accent,var(--pink,#a5534f))"/>',
      "</svg>",
      "</span>",
      "<i></i>",
      "</footer>"
    ].join("");
  }

  function normalizeEndMarks(sourceHtml) {
    return String(sourceHtml || "").replace(
      /<footer\b[^>]*\bdata-fused-role=["']end["'][^>]*>[\s\S]*?<\/footer>/gi,
      endMark()
    );
  }

  function starterHtml(options) {
    var title = plainText(options && options.title) ||
      "一路向西，再回一趟家";
    return [
      '<div class="xy-littleh-page xy-fused-page" data-fused-page="true" data-littleh-theme="light">',
      '<div class="wrap">',
      '<header data-fused-block="title" data-fused-role="title">',
      "<h1>" + escapeHtml(title) + "</h1>",
      '<p class="lead" data-fused-role="lead">六天，一千二百公里。从成都的雨，骑到折多山以西的晴天，再拐进那条三年没走过的巷子。</p>',
      '<div data-fused-role="meta"><span>阴，12℃</span><span>6 天 5 夜</span><span>1,240 km</span><span>3 台车</span></div>',
      "</header>",
      '<nav data-fused-block="contents" data-fused-role="contents"><b>Contents</b><ol>',
      "<li>出城，雨没停</li><li>折多山，4298 米</li><li>箱子里的相册</li>",
      "<li>和妈的一段对话</li><li>关于「留着」这件事</li><li>写给一年后的自己</li>",
      "</ol></nav>",
      '<div data-fused-block="stats-1" data-fused-role="stats">',
      "<div><strong>6</strong><span>DAYS</span></div>",
      "<div><strong>1240</strong><span>MILEAGE</span></div>",
      "<div><strong>4298</strong><span>MAX ALT</span></div>",
      "</div>",
      '<div data-fused-block="body-1" data-fused-role="body" data-fused-dropcap="true">',
      "<h2>DAY 01 · 出城，雨没停</h2>",
      "<p>出发那天成都下着雨。三环外一个加油站，三台车，三件雨衣，谁也没说话。雨点打在头盔镜片上，很快糊成一片，只能看见前面车尾灯的一团红。</p>",
      "<p>骑长途的人都懂那种感觉：真正出发的那一刻，心里其实是空的。不是兴奋，是把自己交出去之后的安静。</p>",
      "</div>",
      '<div data-fused-block="media-1" data-media-preset="polaroids">',
      '<figure><div class="xy-fused-placeholder">🌧</div><figcaption>出发那天，成都下雨</figcaption></figure>',
      '<figure><div class="xy-fused-placeholder">⛰</div><figcaption>二郎山隧道出口</figcaption></figure>',
      '<figure><div class="xy-fused-placeholder">🍜</div><figcaption>泸定的午饭</figcaption></figure>',
      "</div>",
      '<blockquote data-fused-block="quote-1" data-fused-role="quote">',
      '<span aria-hidden="true">“</span><p>高原上最不缺的就是光。缺的是能停下来，好好看一眼的时间。</p>',
      "</blockquote>",
      '<div data-fused-block="brace-1" data-fused-role="brace-note">',
      '<span aria-hidden="true">{</span><p>有些东西留着不是为了用，是为了记着自己是谁。</p>',
      "</div>",
      '<div data-fused-block="thumb-1" data-fused-role="thumb-note">',
      '<span data-media-item="radio-note">📻</span><p>那台红灯牌收音机是我爸的。旋钮松了，转起来还有沙沙的声。</p>',
      "</div>",
      '<div data-fused-block="dashed-1" data-fused-role="dashed-frame">',
      "<p>我一直以为「扔东西」是件干脆的事。不需要的就扔，腾出地方。</p>",
      "</div>",
      '<div data-fused-block="arrow-1" data-fused-role="arrow-note">',
      '<span aria-hidden="true">→</span><p>要走的时候别急着走，多坐十分钟。</p>',
      "</div>",
      '<div data-fused-block="dialogue-1" data-fused-role="dialogue">',
      '<div data-speech><b>妈</b><p>这些书你还看吗，不看卖废品吧，一毛八一斤。</p></div>',
      '<div data-speech><b>我</b><p>先放着吧。</p></div>',
      '<div data-speech><b>妈</b><p>你小时候一天能看一本，看到半夜，我还骂你。</p></div>',
      '<div data-speech><b>妈</b><p>……现在舍不得了。</p></div>',
      "</div>",
      '<div data-fused-block="media-2" data-media-preset="collage">',
      '<div class="xy-fused-placeholder">🏔</div>',
      '<div class="xy-fused-placeholder">🛣</div>',
      '<div class="xy-fused-placeholder">☀</div>',
      '<div class="xy-fused-placeholder">🍜</div>',
      "</div>",
      '<div data-fused-block="timeline-1" data-fused-role="timeline">',
      '<div data-timeline-item><b class="xy-fused-timeline-time">11:20</b><p>到县城，坐公交回去</p></div>',
      '<div data-timeline-item><b class="xy-fused-timeline-time">12:40</b><p>到家，妈在门口等</p></div>',
      '<div data-timeline-item><b class="xy-fused-timeline-time">14:00</b><p>收拾储藏间</p></div>',
      '<div data-timeline-item><b class="xy-fused-timeline-time">17:30</b><p>坐在门口晒太阳</p></div>',
      '<div data-timeline-item><b class="xy-fused-timeline-time">21:00</b><p>在原来我的房间里睡</p></div>',
      "</div>",
      '<div data-fused-block="route-1" data-fused-role="route">',
      "<p>成都 → 雅安 → 康定 → 新都桥 → 稻城</p>",
      "</div>",
      '<details data-fused-block="details-1" data-fused-role="details">',
      "<summary>箱子底下还翻到的东西（点开）</summary>",
      "<div><p>一个铁皮饼干盒，里面是粮票、布票，还有一张 1997 年的火车票，硬座，票价 23 块。</p>",
      "<p>妈说那是我爸第一次带我出远门。我不记得了，但她连票价都记得。</p></div>",
      "</details>",
      '<div data-fused-block="callout-1" data-fused-role="callout">',
      "<p>路上记一笔：第一天别熬夜，别洗澡，多喝热水。折多山下午三点之后容易起雾。</p>",
      "</div>",
      '<div data-fused-block="ornament-1" data-fused-role="ornament">',
      '<span aria-hidden="true">✦</span>',
      "</div>",
      endMark(),
      "</div>",
      "</div>"
    ].join("");
  }

  function blankHtml(options) {
    return starterHtml(options || {});
  }

  function narrativeHtml(kind, text, attachmentId) {
    var clean = escapeHtml(plainText(text));
    if (kind === "brace") {
      return '<div data-fused-role="brace-note"><span aria-hidden="true">{</span><p>' +
        clean +
        "</p></div>";
    }
    if (kind === "dashed") {
      return '<div data-fused-role="dashed-frame"><p>' +
        clean +
        "</p></div>";
    }
    if (kind === "arrow") {
      return '<div data-fused-role="arrow-note"><span aria-hidden="true">→</span><p>' +
        clean +
        "</p></div>";
    }
    if (kind === "thumb") {
      return '<div data-fused-role="thumb-note"><span data-media-item="' +
        escapeHtml(attachmentId || "photo") +
        '"></span><p>' +
        clean +
        "</p></div>";
    }
    return '<blockquote data-fused-role="quote"><span aria-hidden="true">“</span><p>' +
      clean +
      "</p></blockquote>";
  }

  function stripEditorOnly(html) {
    var next = String(html || "");
    var pattern =
      /<([a-z0-9]+)\b[^>]*\bdata-editor-placeholder\s*=\s*["']true["'][^>]*>[\s\S]*?<\/\1>/gi;
    var prior;
    do {
      prior = next;
      next = next.replace(pattern, "");
    } while (next !== prior);
    return next
      .replace(/<[^>]*\bdata-editor-only\s*=\s*["']true["'][^>]*>/gi, "")
      .replace(/<[^>]*\bdata-editor-placeholder\s*=\s*["']true["'][^>]*\/?>/gi, "");
  }

  function elementHtml(value,text,attachmentId) {
    var kind=String(value||"quote");
    var clean=plainText(text);
    var lines=clean
      ?clean.split(/\n+/).map(function(line){return line.trim()}).filter(Boolean)
      :[];
    if(
      kind==="quote"||kind==="brace"||kind==="thumb"||
      kind==="dashed"||kind==="arrow"
    ){
      return narrativeHtml(kind,clean,attachmentId);
    }
    if(kind==="code"){
      return "<pre><code>"+escapeHtml(clean||"Code")+"</code></pre>";
    }
    if(kind==="divider"){
      return '<hr data-fused-role="divider">';
    }
    if(kind==="ordered-list"||kind==="unordered-list"){
      var listTag=kind==="ordered-list"?"ol":"ul";
      var items=(lines.length?lines:["List item"]);
      return "<"+listTag+">"+items.map(function(line){
        return "<li>"+escapeHtml(line)+"</li>";
      }).join("")+"</"+listTag+">";
    }
    if(kind==="table"){
      var rows=(lines.length?lines:["Column 1\tColumn 2","Value 1\tValue 2"])
        .map(function(line){
          return line.split(/\t|,/).map(function(cell){
            return "<td>"+escapeHtml(cell.trim())+"</td>";
          }).join("");
        });
      return '<table class="journal-simple-table" data-simple-table="true"><tbody>'+
        rows.map(function(row){return "<tr>"+row+"</tr>"}).join("")+
        "</tbody></table>";
    }
    if(kind==="heading"){
      return "<h2>"+escapeHtml(clean||"Heading")+"</h2>";
    }
    if(kind==="timeline"){
      return '<div data-fused-role="timeline">'+
        '<div data-timeline-item><time>--:--</time><p>Timeline item</p></div>'+
        '<div data-timeline-item><time>--:--</time><p>Timeline item</p></div>'+
        "</div>";
    }
    if(kind==="route"){
      return '<div data-fused-role="route"><p>A → B → C</p></div>';
    }
    if(kind==="callout"){
      return '<aside data-fused-role="callout"><p>'+
        escapeHtml(clean||"Callout")+"</p></aside>";
    }
    if(kind==="details"){
      var first=lines.shift()||"Details";
      return '<details data-fused-role="details"><summary>'+
        escapeHtml(first)+"</summary><div><p>"+
        escapeHtml(lines.join("\n")||"More detail")+
        "</p></div></details>";
    }
    if(kind==="dialogue"){
      var speech=(lines.length?lines:["A：First line","B：Second line"])
        .slice(0,3)
        .map(function(line){
          var match=line.match(/^([^：:]{1,10})\s*[：:]\s*(.*)$/);
          return '<div data-speech><b>'+
            escapeHtml(match?match[1]:"A")+
            "</b><p>"+
            escapeHtml(match?match[2]:line)+
            "</p></div>";
        });
      return '<div data-fused-role="dialogue">'+speech.join("")+"</div>";
    }
    if(kind==="contents"){
      return '<nav data-fused-role="contents"><b>Contents</b><ol>'+
        (lines.length?lines:["Section"]).slice(0,8)
          .map(function(line){return "<li><a href=\"#\">"+escapeHtml(line)+"</a></li>"})
          .join("")+
        "</ol></nav>";
    }
    return "<p>"+escapeHtml(clean||"Paragraph")+"</p>";
  }

  function setMediaPreset(html,preset) {
    var allowed=[
      "wide","pair","strip","collage","polaroids",
      "filmstrip","side","video","video-caption"
    ];
    var next=allowed.indexOf(String(preset||""))>=0
      ?String(preset)
      :"wide";
    return String(html||"").replace(
      /data-media-preset="[^"]*"/g,
      'data-media-preset="'+next+'"'
    );
  }

  function collectImages(source) {
    return (String(source || "").match(/<img\b[^>]*>/gi) || []).map(function (
      image,
    ) {
      var id =
        attr(image, "data-attachment-id") ||
        attr(image, "data-media-item") ||
        "photo-" + (arguments[1] + 1);
      return { html: image, id: id };
    });
  }

  function collectHeadings(source) {
    var headings = [];
    String(source || "").replace(
      /<h([23])\b[^>]*>([\s\S]*?)<\/h\1>/gi,
      function (match, level, inner, offset) {
        var text = plainText(inner);
        if (text) {
          var anchorId = "fused-section-" + (headings.length + 1);
          var open = match.slice(0, match.indexOf(">") + 1);
          var anchoredOpen = open
            .replace(/\s+id=(?:"[^"]*"|'[^']*')/i, "")
            .replace(/>$/, ' id="' + anchorId + '">');
          headings.push({
            html:
              anchoredOpen +
              match.slice(
                open.length,
                match.length - (3 + Number(level))
              ) +
              "</h" + level + ">",
            text: text,
            index: offset,
            heading: true
          });
        }
        return match;
      },
    );
    return headings;
  }

  function collectQuotes(source) {
    var quotes = [];
    String(source || "").replace(
      /<blockquote\b[^>]*>([\s\S]*?)<\/blockquote>/gi,
      function (match, inner) {
        var text = plainText(inner);
        if (text) quotes.push({ html: match, text: text });
        return match;
      },
    );
    return quotes;
  }

  function collectDialogue(paragraphs) {
    var lines = [];
    paragraphs.forEach(function (paragraph) {
      var text =
        typeof paragraph === "string"
          ? plainText(paragraph)
          : String(paragraph && paragraph.text || "");
      var match = text.match(
        /^(我|她|他|妈|爸|骑友|朋友|[^：:]{1,8})\s*(?:说\s*)?[：:]\s*(.+)$/,
      );
      if (match) lines.push({ speaker: match[1], text: match[2] });
    });
    if (lines.length < 2) return [];
    return lines.slice(0, 3);
  }

  function mediaGroup(images) {
    if (!images.length) return "";
    var preset = images.length >= 3
      ? "polaroids"
      : images.length === 2
        ? "pair"
        : "wide";
    return (
      '<div data-fused-block="media-' +
      escapeHtml(images[0].id) +
      '" data-media-preset="' +
      preset +
      '">' +
      images
        .map(function (image) {
          return preset === "polaroids"
            ? '<figure data-media-item="' +
                escapeHtml(image.id) +
                '">' +
                image.html +
                "</figure>"
            : image.html;
        })
        .join("") +
      "</div>"
    );
  }

  function dialogueHtml(lines) {
    return (
      '<div data-fused-block="dialogue-1" data-fused-role="dialogue">' +
      lines
        .map(function (line) {
          return (
            "<div data-speech><b>" +
            escapeHtml(line.speaker) +
            "</b><p>" +
            escapeHtml(line.text) +
            "</p></div>"
          );
        })
        .join("") +
      "</div>"
    );
  }

  function contentsHtml(headings) {
    if (headings.length < 2) return "";
    return (
      '<nav data-fused-block="contents" data-fused-role="contents"><b>Contents</b><ol>' +
      headings
        .slice(0, 8)
        .map(function (heading, index) {
          return (
            '<li><a href="#fused-section-' +
            (index + 1) +
            '">' +
            escapeHtml(heading.text) +
            "</a></li>"
          );
        })
        .join("") +
      "</ol></nav>"
    );
  }

  function adaptWithStrings(sourceHtml, options) {
    var source = String(sourceHtml || "");
    if (/\bdata-fused-page\s*=\s*["']true["']/i.test(source)) {
      return normalizeEndMarks(
        stripEditorOnly(repairDegradedPage(source, options || {}))
      );
    }
    var stripped = stripEditorOnly(source);
    if (
      !plainText(stripped) &&
      !/<(?:img|video|figure|hr)\b/i.test(stripped)
    ) {
      return starterHtml(options || {});
    }
    var titleMatch = source.match(/<h1\b[^>]*>([\s\S]*?)<\/h1>/i);
    var title = plainText(titleMatch && titleMatch[1]);
    var contentSource = source.replace(
      /<(?:ul|ol)\b[^>]*\bdata-component-role=["']contents["'][^>]*>[\s\S]*?<\/(?:ul|ol)>/gi,
      "",
    );
    var headings = collectHeadings(contentSource);
    var images = collectImages(source);
    var portraits = [];
    source.replace(
      /<div\b[^>]*\bdata-journal-accessory="portrait"[^>]*>[\s\S]*?<\/svg>\s*<\/div>/gi,
      function (portrait) {
        portraits.push(portrait);
        return portrait;
      },
    );
    var composablePattern =
      /<(ul|ol|details|div|blockquote)\b[^>]*\bdata-component-role=["']([^"']+)["'][^>]*>[\s\S]*?<\/\1>/gi;
    var composableRoles = {
      steps:true,
      timeline:true,
      route:true,
      dialogue:true,
      checklist:true,
      budget:true,
      "before-after":true,
      fold:true,
      "word-card":true,
      quote:true,
      callout:true,
      warning:true,
      ornament:true
    };
    var componentBlocks = [];
    var remainingSource = contentSource.replace(
      composablePattern,
      function (match, tag, role, offset) {
        var normalizedRole = String(role || "").toLowerCase();
        if (!composableRoles[normalizedRole]) {
          return match;
        }
        var componentHtml = match;
        if (normalizedRole === "quote") {
          componentHtml = narrativeHtml("quote", plainText(match));
          var blockIdMatch = match.match(
            /\bdata-block-id=["']([^"']+)["']/i,
          );
          if (blockIdMatch) {
            componentHtml = componentHtml.replace(
              "<blockquote ",
              '<blockquote data-block-id="' +
                escapeHtml(blockIdMatch[1]) +
                '" ',
            );
          }
        }
        componentBlocks.push({
          html: componentHtml,
          text: plainText(match),
          index: offset,
          heading: false,
          component: normalizedRole
        });
        return match.replace(/[^\n]/g, " ");
      }
    );
    var quotes = collectQuotes(remainingSource);
    var paragraphSource = remainingSource.replace(
      /<blockquote\b[^>]*>[\s\S]*?<\/blockquote>/gi,
      "",
    );
    var paragraphMatches = [];
    paragraphSource.replace(/<p\b[^>]*>([\s\S]*?)<\/p>/gi, function (match, inner, offset) {
      var text = plainText(inner);
      if (
        text &&
        !/^20\d{2}[.\-/年]/.test(text) &&
        !/^~?Ma(?:\s|$)/.test(text) &&
        !/^小樱随记(?:\s|$)/.test(text)
      ) {
        paragraphMatches.push({ html: match, text: text, index: offset });
      }
      return match;
    });
    var dialogue = collectDialogue(paragraphMatches);
    var body = paragraphMatches
      .concat(headings)
      .concat(componentBlocks)
      .filter(function (paragraph) {
        return paragraph.heading || !dialogue.some(function (line) {
          return paragraph.text.indexOf(line.text) >= 0;
        });
      })
      .sort(function (left, right) {
        return left.index - right.index;
      });
    var leadIndex = body.findIndex(function (entry) {
      return !entry.heading;
    });
    var lead = leadIndex >= 0 ? body.splice(leadIndex, 1)[0].html : "";
    var leadKey = plainText(lead).replace(/\s+/g, "");
    if (leadKey) {
      body = body.filter(function (entry) {
        if (!entry || entry.heading) return true;
        if (
          leadKey.length >= 24 &&
          /\bdata-component-role=["']summary["']/i.test(entry.html)
        ) {
          return false;
        }
        var key = plainText(entry.html).replace(/\s+/g, "");
        return !key || key !== leadKey;
      });
    }
    var metadata =
      options && options.place
        ? '<div data-fused-role="meta"><span>' + escapeHtml(options.place) + "</span></div>"
        : "";
    var leadPortraitMatch =
      lead && /\bdata-journal-accessory="portrait"/i.test(lead)
        ? lead.match(/^<p\b[^>]*>([\s\S]*)<\/p>$/i)
        : null;
    var leadContent = leadPortraitMatch
      ? leadPortraitMatch[1]
      : escapeHtml(plainText(lead));
    var header = title
      ? '<header data-fused-block="title" data-fused-role="title"><h1>' +
        escapeHtml(title) +
        "</h1>" +
        (lead ? '<p class="lead" data-fused-role="lead">' + leadContent + "</p>" : "") +
        metadata +
        "</header>"
      : "";
    var bodyHtml = title
      ? body.map(function (entry) { return entry.html; }).join("")
      : [
          "<p>" + plainText(lead) + "</p>",
          body.map(function (entry) { return entry.html; }).join("")
        ].join("");
    var output = [
      '<div class="xy-littleh-page xy-fused-page" data-fused-page="true" data-littleh-theme="light">',
      '<div class="wrap">',
      header,
      contentsHtml(headings),
      '<div data-fused-block="body-1" data-fused-role="body" data-fused-dropcap="true">' +
        bodyHtml +
        "</div>"
    ];
    if (quotes.length) {
      output.push(
        quotes
          .slice(0, 2)
          .map(function (quote) {
            return narrativeHtml("quote", quote.text);
          })
          .join(""),
      );
    }
    if (dialogue.length >= 2) output.push(dialogueHtml(dialogue));
    if (images.length) output.push(mediaGroup(images));
    if (portraits.length) {
      output.push(
        portraits
          .map(function (portrait, index) {
            return (
              '<div data-fused-block="portrait-' +
              (index + 1) +
              '" data-fused-role="accessory">' +
              portrait +
              "</div>"
            );
          })
          .join(""),
      );
    }
    output.push(endMark());
    output.push("</div></div>");
    return stripEditorOnly(output.join(""));
  }

  function adapt(sourceHtml, options) {
    return adaptWithStrings(sourceHtml, options || {});
  }

  function repairDegradedPage(sourceHtml, options) {
    var source = String(sourceHtml || "");
    if (
      !/data-fused-page="true"/i.test(source) ||
      /data-fused-role="title"/i.test(source) ||
      /data-fused-role="contents"/i.test(source)
    ) {
      return source;
    }
    var blocks = source.match(/data-fused-block=/gi) || [];
    if (blocks.length > 1) return source;
    var bodyMatch = source.match(
      /<div\b[^>]*data-fused-role="body"[^>]*>([\s\S]*?)<\/div>/i,
    );
    if (!bodyMatch) return source;
    var bodyRaw = bodyMatch[1];
    var images = collectImages(source.replace(bodyMatch[0], ""));
    var paragraphs = [];
    bodyMatch[1].replace(
      /<p\b[^>]*>[\s\S]*?<\/p>/gi,
      function (paragraph) {
        paragraphs.push({
          html: paragraph,
          text: plainText(paragraph),
        });
        return paragraph;
      },
    );
    if (paragraphs.length < 2) return source;
    var title = paragraphs[0].text;
    var lead = paragraphs[1].text;
    var contentsIndex = paragraphs.findIndex(function (paragraph) {
      return /^contents$/i.test(paragraph.text);
    });
    if (contentsIndex < 0) return source;
    var headings = [];
    var omitted = new Set([0, 1]);
    if (contentsIndex >= 0) {
      omitted.add(contentsIndex);
      for (
        var index = contentsIndex + 1;
        index < paragraphs.length;
        index += 1
      ) {
        var item = paragraphs[index];
        if (item.text.length > 72) break;
        omitted.add(index);
        headings.push({
          id: "fused-section-" + (headings.length + 1),
          text: item.text,
          level: 2,
        });
      }
    }
    omitted.forEach(function (index) {
      if (paragraphs[index]) {
        bodyRaw = bodyRaw.replace(paragraphs[index].html, "");
      }
    });
    var body = bodyRaw.trim();
    if (!body) body = "<p>" + escapeHtml(lead) + "</p>";
    var meta =
      options && options.place
        ? '<div data-fused-role="meta"><span>' +
          escapeHtml(options.place) +
          "</span></div>"
        : "";
    return stripEditorOnly(
      [
        '<div class="xy-littleh-page xy-fused-page" data-fused-page="true" data-littleh-theme="light">',
        '<div class="wrap">',
        '<header data-fused-block="title" data-fused-role="title">',
        "<h1>" + escapeHtml(title) + "</h1>",
        '<p class="lead" data-fused-role="lead">' +
          escapeHtml(lead) +
          "</p>",
        meta,
        "</header>",
        contentsHtml(headings),
        '<div data-fused-block="body-1" data-fused-role="body" data-fused-dropcap="true">' +
          body +
          "</div>",
        images.length ? mediaGroup(images) : "",
        endMark(),
        "</div></div>",
      ].join(""),
    );
  }

  root.XiaoyingFusedTemplate = {
    id: "fused-journal",
    label: "Long Story",
    pageCss: pageCss,
    blankHtml: blankHtml,
    adapt: adapt,
    repair: repairDegradedPage,
    normalizeEndMarks: normalizeEndMarks,
    narrativeHtml: narrativeHtml,
    stripEditorOnly: stripEditorOnly,
    elementHtml: elementHtml,
    setMediaPreset: setMediaPreset
  };
})(typeof window !== "undefined" ? window : globalThis);
