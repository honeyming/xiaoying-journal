(function(){
  "use strict";

  function componentCss(tokens){
    var extra=tokens.extra||"";
    return [
      ".journal-document{",
      "--paper:"+tokens.paper+";--ink:"+tokens.ink+";",
      "--ink-secondary:"+tokens.secondary+";--accent:"+tokens.accent+";",
      "--accent-soft:"+tokens.soft+";--line:"+tokens.line+";",
      "background:var(--paper);color:var(--ink);",
      'font-family:"Noto Sans SC","PingFang SC",sans-serif;',
      "font-size:calc(var(--reading-base-font-size,20px)*var(--reading-font-scale));",
      "line-height:1.78;padding:18px 16px;",
      "border:1px solid var(--line);border-radius:14px;",
      "}",
      ".journal-document h1{",
      "margin:0 0 18px;font-size:calc(30px*var(--reading-font-scale));",
      "line-height:1.28;",
      "font-weight:720;letter-spacing:-.02em;color:var(--ink)",
      "}",
      ".journal-document h2{",
      "margin:30px 0 12px;font-size:calc(23px*var(--reading-font-scale));",
      "line-height:1.38;",
      "font-weight:700;color:var(--accent)",
      "}",
      ".journal-document h3{",
      "margin:24px 0 10px;font-size:calc(19px*var(--reading-font-scale));",
      "line-height:1.5;",
      "font-weight:680;color:var(--ink)",
      "}",
      ".journal-document p{margin:0 0 .92em}",
      '.journal-document [data-component-role="lead"]{',
      "color:var(--ink-secondary);",
      "font-size:calc(17px*var(--reading-font-scale));line-height:1.76",
      "}",
      ".journal-document blockquote,",
      '.journal-document [data-component-role="callout"]{',
      "margin:18px 0;padding:13px 15px;background:var(--accent-soft);",
      "border:0;border-left:3px solid var(--accent);border-radius:9px;",
      "color:var(--ink)",
      "}",
      '.journal-document [data-component-role="quote-card"]{',
      "margin:22px 0;padding:14px 8px;text-align:center;",
      'font-family:"Noto Serif SC",Georgia,serif;',
      "font-size:calc(20px*var(--reading-font-scale));",
      "line-height:1.65;border:0;background:transparent",
      "}",
      '.journal-document [data-component-role="link-card"]{',
      "padding:12px 14px;border:1px solid var(--line);border-radius:10px",
      "}",
      ".journal-document ul,.journal-document ol{padding-left:1.35em}",
      ".journal-document li{margin:.32em 0}",
      ".journal-document table{width:100%;border-collapse:collapse;margin:18px 0}",
      ".journal-document th,.journal-document td{",
      "padding:8px 9px;border:1px solid var(--line);vertical-align:top",
      "}",
      ".journal-document th{background:var(--accent-soft);font-weight:700}",
      ".journal-document img,.journal-document video{",
      "display:block;width:100%;max-width:100%;height:auto;",
      "max-height:58vh;object-fit:contain;border-radius:10px",
      "}",
      ".journal-document figcaption{",
      "margin:7px 2px 0;color:var(--ink-secondary);",
      "font-size:calc(14px*var(--reading-font-scale));line-height:1.55",
      "}",
      ".journal-document hr{",
      "width:72%;margin:25px auto;border:0;border-top:1px solid var(--line)",
      "}",
      ".journal-document .journal-gallery{gap:10px}",
      extra
    ].join("\n");
  }

  var definitions=[
    {
      id:"white-tea",
      label:"White Tea",
      description:"Fresh, bright and restrained.",
      paper:"#fcfbf7",
      ink:"#30322e",
      secondary:"#70736b",
      accent:"#6f8067",
      soft:"#edf1e9",
      line:"#e1e4dc",
      extra:[
        ".journal-document h1{letter-spacing:-.03em;text-align:center}",
        '.journal-document h1::after{content:"";display:block;width:38px;height:1px;margin:14px auto 0;background:var(--accent)}',
        ".journal-document h2{font-weight:650;padding-bottom:6px;border-bottom:1px solid var(--line)}",
        ".journal-document p{line-height:1.76}",
        '.journal-document [data-component-role="callout"]{border-left:2px solid var(--accent)}'
      ].join("\n")
    },
    {
      id:"morning-mist",
      label:"Morning Mist",
      description:"Calm, airy and cool-toned.",
      paper:"#f7faf9",
      ink:"#293235",
      secondary:"#687579",
      accent:"#607b83",
      soft:"#eaf1f2",
      line:"#dbe5e7",
      extra:[
        ".journal-document{line-height:1.84}",
        ".journal-document h1{text-align:center;font-weight:640}",
        ".journal-document h2{margin-top:34px;padding-left:12px;border-left:2px solid var(--accent)}",
        ".journal-document p{margin-bottom:1.02em}",
        ".journal-document blockquote{border-left:0;border-top:1px solid var(--line);border-bottom:1px solid var(--line);border-radius:0}"
      ].join("\n")
    },
    {
      id:"rose-paper",
      label:"Rose Paper",
      description:"Warm paper with Xiaoying's quiet rose accent.",
      paper:"#fffaf7",
      ink:"#332d2f",
      secondary:"#76666a",
      accent:"#a04d67",
      soft:"#f8e8ed",
      line:"#eadbdd",
      extra:[
        '.journal-document h1,.journal-document h2{font-family:"Noto Serif SC",Georgia,serif}',
        ".journal-document h1{font-weight:680;text-align:center}",
        ".journal-document h2{padding-top:8px;border-top:1px solid var(--line)}",
        '.journal-document [data-component-role="lead"]{text-align:center;border-left:0;padding-left:0}',
        '.journal-document [data-component-role="quote-card"]{color:#8f455c}',
        ".journal-document blockquote{border-left:2px solid var(--accent)}"
      ].join("\n")
    },
    {
      id:"ink-garden",
      label:"Ink Garden",
      description:"Literary long-form treatment with green-black ink.",
      paper:"#fbfaf5",
      ink:"#2e302c",
      secondary:"#676c62",
      accent:"#4e6658",
      soft:"#e9eee8",
      line:"#dfe3da",
      extra:[
        '.journal-document{font-family:"Noto Serif SC",Georgia,serif;'+
          "font-size:calc(var(--reading-base-font-size,20px)*var(--reading-font-scale));"+
          "line-height:1.86}",
        ".journal-document h1,.journal-document h2,.journal-document h3{font-family:\"Noto Serif SC\",Georgia,serif}",
        ".journal-document p{max-width:42em;margin-left:auto;margin-right:auto}",
        ".journal-document h1{padding-bottom:12px;border-bottom:1px solid var(--line)}",
        ".journal-document h2{letter-spacing:.01em;padding-left:10px;border-left:1px solid var(--accent)}"
      ].join("\n")
    },
    {
      id:"photo-story",
      label:"Photo Story",
      description:"Photo-forward travel and everyday records.",
      paper:"#faf9f6",
      ink:"#2d2b29",
      secondary:"#706d68",
      accent:"#a35b4e",
      soft:"#f4e9e5",
      line:"#e4ddd8",
      extra:[
        ".journal-document{line-height:1.72}",
        ".journal-document img,.journal-document video{width:100%;max-height:68vh;margin:16px 0;border-radius:4px}",
        ".journal-document figcaption{font-size:calc(14px*var(--reading-font-scale));"+
          "letter-spacing:.01em;margin-left:2px;margin-right:2px}",
        ".journal-document h1{text-align:center}",
        ".journal-document h2{margin-top:26px}"
      ].join("\n")
    },
    {
      id:"quiet-night",
      label:"Quiet Night",
      description:"A lifted evening theme without pure black.",
      paper:"#242326",
      ink:"#eee8e2",
      secondary:"#b9afa9",
      accent:"#d59aad",
      soft:"#342e32",
      line:"#484147",
      extra:[
        '.journal-document{box-shadow:none}',
        ".journal-document blockquote{background:#302b2f}",
        '.journal-document h1::after{content:"";display:block;width:34px;height:1px;margin:14px auto 0;background:var(--accent)}',
        ".journal-document h2{padding-bottom:6px;border-bottom:1px solid var(--line)}",
        ".journal-document img,.journal-document video{background:#1f1e21}",
        ".journal-document table{color:#eee8e2}"
      ].join("\n")
    }
  ];

  var packs=definitions.map(function(item){
    return Object.assign({},item,{css:componentCss(item)});
  });

  function byId(id){
    return packs.find(function(pack){
      return pack.id===String(id||"");
    })||null;
  }

  function localLayout(structure){
    var value=structure||{};
    var blockCount=Math.max(1,Number(value.blockCount)||1);
    if(Number(value.imageCount)>=Math.max(3,blockCount/3)){
      return "photo-story";
    }
    if(Number(value.headingCount)>=3){
      return "ink-garden";
    }
    if(Number(value.quoteCount)>0){
      return "rose-paper";
    }
    return "white-tea";
  }

  window.XiaoyingSakuraStyle=Object.freeze({
    packs:Object.freeze(packs),
    byId:byId,
    localLayout:localLayout
  });
})();
