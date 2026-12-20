(function(root){
  "use strict";

  var STORAGE_KEY="xiaoying-design-preferences-v1";
  var VALID_INTENTS=[
    "balanced",
    "restrained",
    "compact",
    "photo-first",
    "text-first",
    "redo"
  ];
  var SAKURA_FUSION_V2_ELEMENTS=(
    root.XiaoyingSakuraFusionV2&&
    typeof root.XiaoyingSakuraFusionV2.blocks==="function"
      ?root.XiaoyingSakuraFusionV2.blocks().map(function(block){
        return [block.type,"use only when the post contains the facts or structure for this block"];
      })
      :[
        ["hero","the post has a title or opening scene"],
        ["toc","two or more real sections exist"],
        ["prose","the main narrative should remain in reading order"],
        ["photos","existing media supports the story"],
        ["route","real places form a journey"],
        ["timeline","chronology carries the story"],
        ["reflect","the author explains meaning or change"],
        ["divider","a rare visual pause helps the ending"]
      ]
  );
  var PROFILES={
    "fused-journal":{
      id:"fused-journal",
      family:"Sakura Fusion",
      label:"Sakura Fusion",
      purpose:"long phone-first journal pages that mix prose, reflection and media",
      avoidWhen:"a short note needs no page structure",
      density:"compact",
      warmth:"gentle",
      elements:[
        ["title","the post has a natural title"],
        ["lead","one opening sentence can orient the reader"],
        ["contents","there are two or more real sections"],
        ["quote","the author wrote a memorable line or quoted speech"],
        ["dialogue","people actually speak in the post"],
        ["timeline","chronology carries the story"],
        ["route","multiple places form a journey"],
        ["stats","distance, duration or stops are known"],
        ["photo","existing media supports the narrative"]
      ],
      rules:[
        "Preserve every fact, name, date, number and attachment.",
        "Use no more than two narrative accents beyond the body.",
        "Use contents only for two or more real sections.",
        "Pair two photos, use a filmstrip for three or more.",
        "Use the app's current reading font, size, line height and paragraph gap.",
        "End after the content with compact padding; do not add a signature or footer.",
        "Keep decoration subordinate to reading."
      ]
    },
    "long-journal":{
      id:"long-journal",
      family:"Hermes",
      label:"Long journal",
      purpose:"reflective long-form diary with dialogue, memory and quiet conclusions",
      avoidWhen:"the post is a short daily update or route log",
      density:"compact",
      warmth:"reflective",
      elements:[
        ["reflection","the author explains meaning or change"],
        ["dialogue","an exchange carries the scene"],
        ["timeline","dated moments structure the memory"],
        ["takeaway","two to four conclusions are present"],
        ["photo","photos support a remembered scene"],
        ["details","secondary material can fold away"]
      ],
      rules:[
        "Keep the narrative dominant.",
        "Prefer one strong quote and one reflective aside.",
        "Match the app's current reading font, size, line height and paragraph gap.",
        "Keep the distinctive Long Journal long-form modules; remove only trailing signature, footer and divider chrome.",
        "Do not turn every paragraph into a card."
      ]
    },
    "sakura-fusion-v2":{
      id:"sakura-fusion-v2",
      family:"Sakura Fusion",
      label:"Sakura Fusion v2",
      purpose:"the supplied 31-block fusion page for long mixed diary and travel stories",
      avoidWhen:"a short note only needs plain typography or one media item",
      density:"compact",
      warmth:"literary",
      elements:SAKURA_FUSION_V2_ELEMENTS,
      rules:[
        "Use only facts, quotations and media already present in the post.",
        "Choose 18 to 28 real sections for a long post and never pad with demo text.",
        "Add route, stats, timeline, gear, budget or weather only when evidence exists.",
        "Use the original three-blossom Sakura Fusion divider once at the bottom center; never add a signature or footer.",
        "Vary adjacent compositions: media strips, side notes, quote bands, receipt rows, chat bubbles and timelines.",
        "Use the app's current reading font, size, line height and paragraph gap; end with compact padding."
      ]
    },
    "travel-story":{
      id:"travel-story",
      family:"Hermes",
      label:"Travel story",
      purpose:"journeys, rides and photo/video-heavy experiential records",
      avoidWhen:"there is no movement, place sequence or journey",
      density:"compact",
      warmth:"open",
      elements:[
        ["route","places form a journey"],
        ["stats","distance, duration or altitude exists"],
        ["timeline","departure and arrival define the day"],
        ["photo","several images record stages"],
        ["vlog","video captures a real moment"],
        ["gear","preparation materially matters"],
        ["warning","road or safety context matters"]
      ],
      rules:[
        "Organize by movement, not by decoration.",
        "Use route and statistics only from real content.",
        "Match the app's current reading font, size, line height and paragraph gap.",
        "Keep the distinctive Travel Story route, stats, timeline, vlog and photo modules; remove only trailing signature, footer and divider chrome.",
        "Let images mark scenes rather than repeat the prose."
      ]
    },
    "daily-leaf":{
      id:"daily-leaf",
      family:"App",
      label:"Daily leaf",
      purpose:"soft one-day diary page with leaf rhythm, timed moments, one framed photo and a small reflection",
      avoidWhen:"the post is a route log, a long travelogue or a multi-place journey",
      density:"compact",
      warmth:"intimate",
      elements:[
        ["info","weather, mood or place metadata exists"],
        ["lead","one sentence can orient the day"],
        ["photo","a photo belongs to the memory"],
        ["moments","two or three timed fragments carry the day"],
        ["points","two or three small realizations are scannable"],
        ["quote","one sentence is worth isolating"],
        ["word","one word can be glossed briefly"],
        ["recall","a then-versus-now note fits"],
        ["fold","secondary detail can stay quiet"]
      ],
      rules:[
        "Use the soft Daily Leaf language: leaf cover, tinted moments, framed photo, word card and before/after note.",
        "Keep the day short and personal; do not reuse Roadbook's route strip, metrics or receipt.",
        "End with the closing note only; no signature or footer."
      ]
    },
    roadbook:{
      id:"roadbook",
      family:"App",
      label:"Roadbook",
      purpose:"field-notebook route records with route strip, metrics, stop log, conditions, gear and cost receipt",
      avoidWhen:"there is no route, movement or road context",
      density:"compact",
      warmth:"precise",
      elements:[
        ["route","two or more places form a route"],
        ["stats","distance, duration, stops or riders are known"],
        ["log","departure, stops and return define the ride"],
        ["photos","roadside moments form a three-frame strip"],
        ["condition","weather, road or traffic matters"],
        ["gear","equipment and preparation are useful to remember"],
        ["receipt","fuel, food or supply cost should be retained"],
        ["warning","there is a safety or next-time lesson"]
      ],
      rules:[
        "Use the angular Roadbook language: route strip, four metrics, stop log, gear checks and dashed receipt.",
        "Keep it operational; do not reuse Daily Leaf's soft diary cards or leaf motif.",
        "Do not add a quote unless the ride already contains one."
      ]
    },
    "sakura-daybook":{
      id:"sakura-daybook",
      family:"Sakura",
      label:"Sakura Daybook",
      purpose:"common life-record pages built from mixed short scenes: food, cafés, walks, shopping, home and small gatherings",
      avoidWhen:"the post is a route-only ride log or a very long single narrative",
      density:"compact",
      warmth:"gentle",
      elements:[
        ["scene","two to four short parts of the day can be separated"],
        ["photos","two or three memories form a small photo row"],
        ["quote","one line can anchor the mood"],
        ["aside-brace","one short aside adds rhythm"],
        ["dialogue","an actual exchange exists in the day"],
        ["list","two to four light items can be checked"],
        ["budget","two to four small costs exist"],
        ["ticks","weather, pace or small measures exist"],
        ["details","secondary notes can fold away"],
        ["closing","one short sentence closes the page"]
      ],
      rules:[
        "Use only facts, photos and short quotes already in the post.",
        "Mix text, photo row, aside, dialogue, checklist and receipt deliberately; remove unused blocks.",
        "End with the original three-blossom divider centered at the bottom; no signature or footer."
      ]
    }
  };

  function clean(value){
    return String(value||"").replace(/\s+/g," ").trim();
  }

  function plainText(value){
    return clean(
      String(value||"")
        .replace(/<style\b[\s\S]*?<\/style>/gi," ")
        .replace(/<script\b[\s\S]*?<\/script>/gi," ")
        .replace(/<[^>]*>/g," ")
        .replace(/&nbsp;/gi," ")
        .replace(/&amp;/gi,"&")
        .replace(/&lt;/gi,"<")
        .replace(/&gt;/gi,">")
        .replace(/&quot;/gi,'"')
        .replace(/&#39;/gi,"'")
    );
  }

  function count(value,pattern){
    return (String(value||"").match(pattern)||[]).length;
  }

  function mediaIds(value){
    var ids=[];
    String(value||"").replace(
      /\b(?:data-attachment-id|data-media-item)="([^"]+)"/gi,
      function(_,id){if(id&&ids.indexOf(id)<0)ids.push(id);return _}
    );
    return ids;
  }

  function analyzeHtml(value){
    var source=String(value||"");
    var text=plainText(source);
    return {
      text:text,
      chars:text.length,
      paragraphs:count(source,/<p\b/gi),
      headings:count(source,/<h[1-3]\b/gi),
      quotes:count(source,/<blockquote\b/gi),
      media:count(source,/<(?:img|video|audio|figure)\b/gi),
      mediaIds:mediaIds(source),
      dialogue:/[“「][^”」]{4,}[”」]|(?:^|[\n。！？])(?:我|他|她|妈|爸|朋友)[：:]/m
        .test(text),
      chronology:/\b\d{1,2}[:：]\d{2}\b|上午|中午|下午|傍晚|晚上|第[一二三四五六七八九十]+天/.test(text),
      route:/路线|途经|出发|回程|公里|km|到达|前往|骑往|沿着|穿过/i.test(text),
      reflection:/觉得|想起|明白|后来|如果|希望|记得|舍不得|最想/.test(text)
    };
  }

  function analyzeBlocks(blocks){
    var items=Array.isArray(blocks)?blocks:[];
    var text=items.map(function(item){return clean(item&&item.text)})
      .filter(Boolean).join(" ");
    var media=items.reduce(function(total,item){
      if(!item)return total;
      if(item.type==="mediaGallery")return total+Math.max(1,Number(item.mediaCount)||1);
      if(["image","video","audio","videoAttachment","attachmentMedia"]
        .indexOf(String(item.type||""))>=0)return total+1;
      return total;
    },0);
    return {
      text:text,
      chars:text.length,
      paragraphs:items.filter(function(item){return item&&item.type==="paragraph"}).length,
      headings:items.filter(function(item){
        if(!item)return false;
        var type=String(item.type||"");
        if(/^heading[1-3]$/.test(type))return true;
        var level=Number(item.headingLevel)||0;
        return type==="heading"&&level>=1&&level<=3;
      }).length,
      quotes:items.filter(function(item){return item&&item.type==="blockquote"}).length,
      media:media,
      mediaIds:items.reduce(function(ids,item){
        if(item&&item.attachmentId)ids.push(String(item.attachmentId));
        return ids;
      },[]),
      dialogue:/[“「][^”」]{4,}[”」]|(?:^|[\n。！？])(?:我|他|她|妈|爸|朋友)[：:]/m.test(text),
      chronology:/\b\d{1,2}[:：]\d{2}\b|上午|中午|下午|傍晚|晚上|第[一二三四五六七八九十]+天/.test(text),
      route:/路线|途经|出发|回程|公里|km|到达|前往|骑往|沿着|穿过/i.test(text),
      reflection:/觉得|想起|明白|后来|如果|希望|记得|舍不得|最想/.test(text)
    };
  }

  function finishGuidance(blocks){
    var items=Array.isArray(blocks)?blocks:[];
    var metrics=analyzeBlocks(items);
    var substantiveParagraphs=items.filter(function(item){
      return item&&item.type==="paragraph"&&clean(item.text).length>=12;
    }).length;
    var bodyChars=items.reduce(function(total,item){
      if(!item)return total;
      var type=String(item.type||"");
      if(type!=="paragraph"&&type!=="blockquote")return total;
      return total+clean(item.text).length;
    },0);
    var bodyHeadings=items.filter(function(item){
      if(!item)return false;
      var type=String(item.type||"");
      var level=Number(item.headingLevel)||0;
      return (type==="heading"&&level>=2&&level<=3)||
        /^heading[2-3]$/.test(type);
    }).length;
    var hasSummary=items.some(function(item){
      return item&&String(item.role||"")==="summary";
    });
    var hasContents=items.some(function(item){
      return item&&String(item.role||"")==="contents";
    });
    var structureLevel=
      substantiveParagraphs>=6||bodyChars>=480
        ?"full"
        :(substantiveParagraphs>=3||bodyChars>=120||metrics.media>0
          ?"gentle"
          :"minimal");
    var allowSummary=structureLevel!=="minimal"&&
      bodyChars>=120&&!hasSummary;
    var allowContents=structureLevel==="full"&&!hasContents;
    var allowNewHeadings=structureLevel==="full"&&bodyHeadings<2;
    var outlineMode=allowContents
      ?(allowNewHeadings
        ?"contents-and-headings"
        :"contents-from-existing-headings")
      :(hasContents?"preserve-existing":"none");
    return {
      structureLevel:structureLevel,
      bodyChars:bodyChars,
      substantiveParagraphs:substantiveParagraphs,
      bodyHeadings:bodyHeadings,
      mediaCount:metrics.media,
      hasSummary:hasSummary,
      hasContents:hasContents,
      allowSummary:allowSummary,
      allowContents:allowContents,
      allowNewHeadings:allowNewHeadings,
      outlineMode:outlineMode
    };
  }

  function loadPreferences(){
    var fallback={version:1,templates:{},intents:{}};
    try{
      var raw=root.localStorage&&root.localStorage.getItem(STORAGE_KEY);
      var parsed=raw?JSON.parse(raw):fallback;
      return parsed&&parsed.version===1?parsed:fallback;
    }catch(error){
      return fallback;
    }
  }

  function savePreferences(value){
    try{
      if(root.localStorage)root.localStorage.setItem(
        STORAGE_KEY,
        JSON.stringify(value)
      );
    }catch(error){}
  }

  function remember(templateId,outcome){
    var id=clean(templateId);
    if(!PROFILES[id])return loadPreferences();
    var state=loadPreferences();
    state.templates=state.templates||{};
    var metric=state.templates[id]||{selected:0,rejected:0,lastAt:0};
    if(outcome==="rejected")metric.rejected=Number(metric.rejected||0)+1;
    else metric.selected=Number(metric.selected||0)+1;
    metric.lastAt=Date.now();
    state.templates[id]=metric;
    savePreferences(state);
    return state;
  }

  function rememberIntent(intent){
    var value=normalizeIntent(intent);
    if(!value||value==="balanced")return loadPreferences();
    var state=loadPreferences();
    state.intents=state.intents||{};
    state.intents[value]=Number(state.intents[value]||0)+1;
    savePreferences(state);
    return state;
  }

  function preferenceBias(templateId,preferences){
    var metric=preferences&&preferences.templates&&
      preferences.templates[templateId]||{};
    return Math.min(10,Number(metric.selected||0)*2)-
      Math.min(20,Number(metric.rejected||0)*4);
  }

  function scoreProfile(profile,metrics,preferences){
    var score=35;
    var reasons=[];
    if(profile.id==="fused-journal"){
      if(metrics.chars>=260)score+=18;
      if(metrics.chars>=900)score+=8;
      if(metrics.paragraphs>=3)score+=8;
      if(metrics.media)score+=8;
      if(metrics.quotes||metrics.dialogue)score+=7;
      if(metrics.headings>=2)score+=6;
      if(
        metrics.chars>=260&&
        metrics.media&&
        (metrics.quotes||metrics.dialogue)
      )score+=10;
      if(metrics.chars>=260)reasons.push("long mixed prose");
      if(metrics.media)reasons.push(metrics.media+" media items");
      if(metrics.quotes||metrics.dialogue)reasons.push("quotable narrative");
    }else if(profile.id==="sakura-fusion-v2"){
      if(metrics.chars>=260)score+=16;
      if(metrics.chars>=900)score+=7;
      if(metrics.paragraphs>=3)score+=7;
      if(metrics.media)score+=7;
      if(metrics.quotes||metrics.dialogue)score+=6;
      if(metrics.headings>=2)score+=6;
      if(metrics.route)score+=6;
      if(metrics.chars>=260)reasons.push("long mixed fusion story");
      if(metrics.headings>=2)reasons.push("multi-section structure");
      if(metrics.media)reasons.push(metrics.media+" media items");
    }else if(profile.id==="long-journal"){
      if(metrics.chars>=700)score+=22;
      if(metrics.reflection)score+=13;
      if(metrics.dialogue)score+=9;
      if(metrics.media<=3)score+=4;
      if(metrics.route)score-=8;
      if(metrics.reflection)reasons.push("reflective narrative");
      if(metrics.dialogue)reasons.push("dialogue");
    }else if(profile.id==="travel-story"){
      if(metrics.route)score+=24;
      if(metrics.media>=2)score+=12;
      if(metrics.chronology)score+=10;
      if(metrics.headings>=2)score+=5;
      if(!metrics.route&&metrics.media<2)score-=16;
      if(metrics.route)reasons.push("journey structure");
      if(metrics.media>=2)reasons.push("multiple scenes");
    }else if(profile.id==="daily-leaf"){
      if(metrics.chars<=450)score+=28;
      if(metrics.media<=2)score+=8;
      if(metrics.chars>900)score-=22;
      if(metrics.chars<=450)reasons.push("compact daily note");
    }else if(profile.id==="roadbook"){
      if(metrics.route)score+=26;
      if(metrics.chronology)score+=12;
      if(metrics.media<=3)score+=5;
      if(metrics.chars>1400)score-=8;
      if(metrics.route)reasons.push("route-first content");
    }else if(profile.id==="sakura-daybook"){
      if(metrics.chars>=140&&metrics.chars<=1200)score+=18;
      if(metrics.media>=1&&metrics.media<=4)score+=10;
      if(metrics.chronology)score+=8;
      if(metrics.dialogue||metrics.quotes)score+=6;
      if(metrics.headings>=2)score+=5;
      if(metrics.route)score-=10;
      if(metrics.chars>1600)score-=14;
      if(metrics.media)reasons.push("mixed everyday scenes");
      if(metrics.chronology)reasons.push("small timed fragments");
    }
    var bias=preferenceBias(profile.id,preferences);
    score+=bias;
    if(bias>0)reasons.push("your earlier choices");
    if(bias<0)reasons.push("less like your rejected pages");
    return {
      score:Math.max(0,Math.min(100,Math.round(score))),
      reasons:reasons.slice(0,3)
    };
  }

  function rank(available,source,currentTemplateId,preferences){
    var metrics=Array.isArray(source)
      ?analyzeBlocks(source)
      :typeof source==="object"&&source
      ?source
      :analyzeHtml(source);
    var ids=Array.isArray(available)?available:Object.keys(PROFILES);
    var stored=preferences||loadPreferences();
    return ids.map(function(id){
      var profile=PROFILES[id];
      if(!profile)return null;
      var result=scoreProfile(profile,metrics,stored);
      return {
        templateId:id,
        family:profile.family,
        label:profile.label,
        score:result.score,
        reasons:result.reasons,
        density:profile.density,
        warmth:profile.warmth,
        current:id===String(currentTemplateId||"")
      };
    }).filter(Boolean).sort(function(a,b){
      if(b.score!==a.score)return b.score-a.score;
      if(a.current!==b.current)return a.current?-1:1;
      return a.templateId.localeCompare(b.templateId);
    });
  }

  function gate(recommendations){
    var items=Array.isArray(recommendations)?recommendations:[];
    var first=items[0]||null;
    var second=items[1]||null;
    var margin=first&&second?first.score-second.score:100;
    return {
      topTemplateId:first?first.templateId:"",
      topScore:first?first.score:0,
      margin:margin,
      requiresModelChoice:!!first&&(
        first.score<65||margin<8
      ),
      reason:!first
        ?"no page profile fit"
        :first.score<65
        ?"no strong local match"
        :margin<8
        ?"top profiles are close"
        :"clear local fit"
    };
  }

  function normalizeIntent(value){
    var intent=clean(value).toLowerCase();
    return VALID_INTENTS.indexOf(intent)>=0?intent:"balanced";
  }

  function wechatGuide(source,templateId){
    var safe=root.XiaoyingWechatSafe;
    if(!safe||typeof safe.guide!=="function")return null;
    var metrics=Array.isArray(source)
      ?analyzeBlocks(source)
      :source&&typeof source==="object"
        ?source
        :analyzeHtml(source);
    return safe.guide(metrics,String(templateId||""));
  }

  function applyIntent(value,templateId,intent){
    var source=String(value||"");
    var mode=normalizeIntent(intent);
    if(!source||!PROFILES[templateId]||mode==="balanced"){
      return source;
    }
    var pageTag=/<div\b[^>]*\bclass="[^"]*\bxy-littleh-page\b[^"]*"[^>]*>/i;
    return source.replace(pageTag,function(tag){
      var next=tag.replace(/\sdata-design-intent="[^"]*"/i,"");
      return next.replace(/>$/, ' data-design-intent="'+mode+'">');
    });
  }

  function plainFromPage(value){
    var source=String(value||"");
    if(!source)return "";
    if(typeof root.DOMParser!=="function"){
      return source;
    }
    var parsed=new root.DOMParser().parseFromString(
      source,
      "text/html"
    );
    var page=parsed.querySelector(".xy-littleh-page")||parsed.body;
    if(!page)return source;
    var skip=[
      "script",
      "style",
      "nav",
      "footer",
      "[data-editor-only]",
      "[data-fused-role='end']",
      "[data-fused-role='meta']",
      "[data-component-role='signature']",
      ".contents",
      ".foot",
      ".sign"
    ].join(",");
    var blockSelector=[
      "h1","h2","h3","h4","p","blockquote","ul","ol",
      "table","pre","figure","img","video","audio","details","hr"
    ].join(",");
    var output=[];
    function collect(node){
      Array.prototype.slice.call(node.children||[]).forEach(function(child){
        if(child.matches&&child.matches(skip))return;
        if(child.matches&&child.matches(blockSelector)){
          var text=clean(child.textContent);
          if(text||/^(?:IMG|VIDEO|AUDIO|HR)$/.test(child.tagName)){
            output.push(child.outerHTML);
          }
          return;
        }
        collect(child);
      });
    }
    collect(page);
    return output.join("\n");
  }

  function review(beforeHtml,afterHtml,templateId,intent){
    var before=analyzeHtml(beforeHtml);
    var after=analyzeHtml(afterHtml);
    var beforeIds=before.mediaIds;
    var afterIds=after.mediaIds;
    var missingMedia=beforeIds.filter(function(id){
      return afterIds.indexOf(id)<0;
    });
    var textDelta=after.chars-before.chars;
    var moduleCount=count(
      afterHtml,
      /\bdata-(?:fusion-block|fused-block|fusion-v2-block|component-role|canvas-block)=/gi
    );
    var findings=[];
    if(missingMedia.length)findings.push(
      missingMedia.length+" media item(s) missing"
    );
    if(before.chars>=120&&after.chars<before.chars*.72)findings.push(
      "text retention looks low"
    );
    if(moduleCount>14)findings.push("too many structural blocks");
    if(before.chars<260&&moduleCount>6)findings.push(
      "compact post is over-structured"
    );
    if(normalizeIntent(intent)==="restrained"&&moduleCount>10)findings.push(
      "restrained pass still feels busy"
    );
    var score=100;
    score-=missingMedia.length*25;
    if(before.chars>=120&&after.chars<before.chars*.72)score-=30;
    if(moduleCount>14)score-=12;
    if(before.chars<260&&moduleCount>6)score-=10;
    return {
      templateId:String(templateId||""),
      intent:normalizeIntent(intent),
      score:Math.max(0,score),
      moduleCount:moduleCount,
      textDelta:textDelta,
      missingMedia:missingMedia,
      findings:findings,
      ok:findings.length===0
    };
  }

  function reviewDocument(doc,beforeHtml,templateId,intent){
    var article=doc&&doc.querySelector("main.journal-document");
    var result=review(
      beforeHtml,
      article?article.innerHTML:"",
      templateId,
      intent
    );
    if(!article||!doc.documentElement)return result;
    var overflow=Math.max(
      0,
      Number(article.scrollWidth||0)-
        Number(doc.documentElement.clientWidth||0)
    );
    if(overflow>3)result.findings.push("horizontal overflow");
    var body=article.querySelector("p")||article;
    var style=doc.defaultView&&doc.defaultView.getComputedStyle
      ?doc.defaultView.getComputedStyle(body)
      :null;
    var fontSize=style?parseFloat(style.fontSize):0;
    var lineHeight=style?parseFloat(style.lineHeight):0;
    if(fontSize&&fontSize<13)result.findings.push("body text is too small");
    if(fontSize&&lineHeight&&lineHeight/fontSize<1.35){
      result.findings.push("line spacing is too tight");
    }
    if(result.findings.length){
      result.score=Math.max(
        0,
        result.score-
          result.findings.length*8-
          Math.min(12,Math.ceil(overflow/8))
      );
    }
    result.ok=result.findings.length===0;
    result.overflow=overflow;
    result.fontSize=fontSize;
    result.lineHeightRatio=fontSize?lineHeight/fontSize:0;
    return result;
  }

  function jury(sourceHtml,available,currentTemplateId){
    var source=String(sourceHtml||"");
    var recommendations=rank(
      available,
      source,
      currentTemplateId
    ).slice(0,3);
    var candidates=recommendations.map(function(recommendation){
      var adapted=source;
      var canvas=root.XiaoyingNoteCanvas;
      if(canvas&&typeof canvas.adaptPageTemplate==="function"){
        adapted=canvas.adaptPageTemplate(
          source,
          recommendation.templateId,
          {}
        )||source;
      }
      adapted=applyIntent(
        adapted,
        recommendation.templateId,
        "restrained"
      );
      var integrity=review(
        source,
        adapted,
        recommendation.templateId,
        "restrained"
      );
      var visual=Math.max(
        0,
        100-
          Math.max(0,integrity.moduleCount-10)*4-
          (recommendation.density==="compact"?0:2)
      );
      return {
        templateId:recommendation.templateId,
        label:recommendation.label,
        intent:"restrained",
        fitScore:recommendation.score,
        visualScore:visual,
        integrityScore:integrity.score,
        total:Math.round(
          recommendation.score*.5+
          visual*.2+
          integrity.score*.3
        ),
        reasons:recommendation.reasons,
        findings:integrity.findings
      };
    }).sort(function(a,b){return b.total-a.total});
    var winner=candidates[0]||null;
    var runnerUp=candidates[1]||null;
    return {
      version:1,
      winner:winner,
      roles:{
        layoutDirector:winner?{
          choice:winner.templateId,
          score:winner.fitScore,
          reason:winner.reasons.join(" · ")
        }:null,
        visualCritic:winner?{
          score:winner.visualScore,
          verdict:winner.visualScore>=85
            ?"clear and restrained"
            :"needs simplification"
        }:null,
        integrityGuard:winner?{
          score:winner.integrityScore,
          ok:winner.findings.length===0,
          findings:winner.findings
        }:null
      },
      requiresModelChoice:!!(
        winner&&runnerUp&&
        winner.total-runnerUp.total<5
      ),
      alternatives:candidates
    };
  }

  function profile(id){
    var value=PROFILES[String(id||"")];
    return value?JSON.parse(JSON.stringify(value)):null;
  }

  function guide(id){
    var value=PROFILES[String(id||"")];
    if(!value)return null;
    return {
      id:value.id,
      label:value.label,
      family:value.family,
      bestFor:value.purpose,
      avoidWhen:value.avoidWhen,
      density:value.density,
      warmth:value.warmth,
      elements:value.elements.map(function(item){
        return {id:item[0],useWhen:item[1]};
      }),
      layoutRules:value.rules.slice()
    };
  }

  function guides(ids){
    var items=Array.isArray(ids)?ids:Object.keys(PROFILES);
    return items.map(guide).filter(Boolean);
  }

  root.XiaoyingDesignIntelligence={
    version:1,
    profiles:PROFILES,
    profile:profile,
    guide:guide,
    guides:guides,
    analyze:analyzeHtml,
    analyzeBlocks:analyzeBlocks,
    finishGuidance:finishGuidance,
    wechatGuide:wechatGuide,
    recommendations:rank,
    gate:gate,
    applyIntent:applyIntent,
    plainFromPage:plainFromPage,
    review:review,
    reviewDocument:reviewDocument,
    jury:jury,
    preferences:loadPreferences,
    remember:remember,
    rememberIntent:rememberIntent,
    normalizeIntent:normalizeIntent
  };
})(typeof window!=="undefined"?window:globalThis);
