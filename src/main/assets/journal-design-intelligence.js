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
        "Keep decoration subordinate to reading.",
        "Do not reuse fixed scene chrome from Roadbook, Daily Leaf, Moto Tour or Coffee Notes; Fusion composes only the modules this post has evidence for."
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
        "Do not turn every paragraph into a card.",
        "Do not reuse Roadbook's route strip or receipt, Daily Leaf's leaf cards, Moto Tour's road plate or Coffee Notes' tasting cards."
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
        "Use the app's current reading font, size, line height and paragraph gap; end with compact padding.",
        "Do not reuse Daily Leaf, Roadbook, Moto Tour or Coffee Notes scene chrome; every block belongs to the 31-block Fusion v2 vocabulary."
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
        "Let images mark scenes rather than repeat the prose.",
        "Do not reuse Daily Leaf soft cards, Moto Tour road plates or Coffee Notes tasting cards."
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
        "Do not reuse Moto Tour's road plate, Coffee Notes' tasting cards or Sakura Daybook's dense scene stack.",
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
        "Do not add a quote unless the ride already contains one.",
        "End with the original three-blossom divider centered at the bottom; no signature or footer."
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
    },
    "moto-tour":{
      id:"moto-tour",
      family:"App",
      label:"Moto Tour",
      purpose:"motorcycle touring posts built from the ride itself: road number, bike setup, mileage and fuel, climb profile, stops along the way and what broke",
      avoidWhen:"the post is a general diary day, a coffee tasting note, a city walking log, or a trip with no riding in it",
      density:"compact",
      warmth:"open",
      elements:[
        ["road","the post names a road, highway or route number"],
        ["bike","the motorcycle or its setup matters to the story"],
        ["odo","mileage, fuel or riding time was measured"],
        ["climb","the route has elevation that shaped the ride"],
        ["stops","two or more stops along the way carry the story"],
        ["photos","there are riding photos to place"],
        ["fuel","refuelling or fuel range is worth recording"],
        ["load","what was carried or worn is worth listing"],
        ["surface","road surface conditions changed the ride"],
        ["note","one mechanical detail or warning is worth keeping"],
        ["quote","the road or the rider says something memorable"]
      ],
      rules:[
        "Use the Moto Tour language: road-number plate, mileage strip, climb profile, stop timeline and fuel chips.",
        "Keep it open and road-bound; do not reuse Roadbook's precise route strip or Coffee Notes' tasting cards.",
        "Do not add a load list unless the carried items are actually part of the story.",
        "Do not fabricate fuel, elevation, surface percentages or mechanical facts; omit those blocks when the post has no evidence.",
        "End with the original three-blossom divider centered at the bottom; no signature or footer."
      ]
    },
    "coffee-notes":{
      id:"coffee-notes",
      family:"App",
      label:"Coffee Notes",
      purpose:"coffee-shop records built from tasting notes: brew method, bean origin, flavour notes, brewing parameters and what changed in the cup",
      avoidWhen:"the post is a route log, a long travelogue, a general diary day, or contains no coffee at all",
      density:"compact",
      warmth:"sensory",
      elements:[
        ["info","shop, date or drink metadata exists"],
        ["pour","the brewing method or bean is known"],
        ["flavour","tasting notes or a score can be written"],
        ["params","brew ratio, temperature or time were measured"],
        ["cups","two or more drinks can be compared"],
        ["beans","origin, process or roast level matters to the story"],
        ["gear","equipment used is worth remembering"],
        ["note","one thing worth remembering about the cup"],
        ["quote","the shop or the drink says something memorable"],
        ["fold","secondary tasting detail can stay quiet"]
      ],
      rules:[
        "Use the Coffee Notes language: pour card, flavour notes, parameter strip, cup comparison and bean cards.",
        "Keep it sensory and specific; do not reuse Daily Leaf's soft diary cards or Roadbook's route strip and metrics.",
        "Do not add a gear list unless equipment is actually part of the story.",
        "Do not fabricate percentages, flavour scores, temperatures or origins; omit those blocks when the post has no evidence.",
        "End with the closing note only; no signature or footer."
      ]
    }
  };

  var ALL_LAYOUT_INTENTS=[
    "balanced","restrained","compact","photo-first","text-first","redo"
  ];
  var READING_TYPOGRAPHY={
    fontFamily:"var(--reading-font-family, \"Xiaoying Sans\", \"Noto Sans SC\", sans-serif)",
    fontSize:"calc(var(--reading-base-font-size, 20px) * var(--reading-font-scale, 1))",
    lineHeight:"var(--reading-line-height, 1.68)",
    paragraphGap:"var(--paragraph-gap, 10px)"
  };
  var PHONE_LIMITS={
    container:"phone-first; verify at 375px and 412px",
    maxWidth:"100%",
    overflowX:"hidden on the page; only explicit media strips may scroll horizontally",
    minBodyFontPx:14,
    maxBodyFontPx:24,
    minLineHeightRatio:1.35,
    maxBottomGapPx:48,
    maxOrnaments:2,
    preserveAttachmentIds:true
  };
  var TEMPLATE_SKILL_SPECS={
    "fused-journal":{
      grammar:{
        order:["title","lead","contents","prose","semantic-modules","media","closing","three-blossom-end"],
        mixableModules:[
          "summary","lead","contents","quote","highlight","tip","steps",
          "callout","warning","timeline","route","dialogue","checklist",
          "budget","before-after","fold","word-card","closing","ornament","media-slot"
        ],
        lockedBlocks:["page-root","body-flow","three-blossom-end"],
        freeMix:true,
        mode:"free-canvas"
      },
      scope:".xy-fused-page / .xy-fused-page [data-fused-role]",
      variables:["--reading-*","--fj-*","--pink","--accent"],
      nativeDecor:["sp-svg-ornament","three-blossom-end","dropcap"],
      polish:{
        voice:"observant companion; keep the author's spoken rhythm and dry humor",
        rhythm:"vary paragraph length, put one vivid image or small turn where the scene earns it, then return to plain concrete detail",
        keep:["facts","names","numbers","quotes","attachment ids","inline marks"],
        avoid:["formulaic summaries","even essay cadence","stacked metaphors","forced uplift"]
      }
    },
    "sakura-fusion-v2":{
      grammar:{
        order:[
          "hero","stats","toc","h2","prose","quote","photos","side","dialog",
          "reflect","points","list","timeline","vs","bignum","relics","route",
          "vlog","gear","note","fold","capsule","budget","soundtrack",
          "bilingual","mood","weather","mappin","divider","sign","footer"
        ],
        mixableModules:[
          "summary","lead","contents","quote","timeline","route","dialogue",
          "checklist","budget","fold","callout","tip","warning","closing","ornament"
        ],
        lockedBlocks:["v2-page-root","divider"],
        freeMix:false,
        mode:"template-native-composer"
      },
      scope:".xy-sakura-fusion-v2 / @scope (.xy-sakura-fusion-v2)",
      variables:["--reading-*","--sec-*","--accent"],
      nativeDecor:["three-blossom-divider","section-number"],
      polish:{
        voice:"literary but restrained long-form narration with concrete scene detail",
        rhythm:"let long prose breathe between compact modules; use headings and quotes as pauses rather than decorating every paragraph",
        keep:["all original chapters","facts","numbers","photos","quotes"],
        avoid:["turning the post into a uniform card wall","demo prose","oversized headings","duplicate divider"]
      }
    },
    "long-journal":{
      grammar:{
        order:["cover","lead","prose","quote","dialogue","reflection","timeline","takeaway","photo","capsule","details","closing"],
        mixableModules:["lead","quote","dialogue","timeline","photo","fold","closing"],
        lockedBlocks:["littleh-page-root"],
        freeMix:false,
        mode:"fixed-reflective-story"
      },
      scope:".xy-littleh-page (long-journal family)",
      variables:["--reading-*","--font-serif","--fs-body","--lh-body","--gap-block"],
      nativeDecor:["quote","dialog","reflect","capsule"],
      polish:{
        voice:"candid, inward, reflective; let meaning emerge from remembered detail",
        rhythm:"allow slower sentences in reflection blocks, shorter plain sentences around dialogue and turning points",
        keep:["speaker names","real dialogue","timeline order","facts"],
        avoid:["lecturing","therapist language","invented epiphany","uniform paragraph length"]
      }
    },
    "travel-story":{
      grammar:{
        order:["cover","route","stats","prose","timeline","polaroid","gallery","vlog","quote","gear","warning","closing"],
        mixableModules:["route","timeline","photo","gear","warning","quote","closing"],
        lockedBlocks:["littleh-page-root"],
        freeMix:false,
        mode:"journey-sequence"
      },
      scope:".xy-littleh-page (travel-story family)",
      variables:["--reading-*","--font-serif","--fs-body","--lh-body","--gap-block"],
      nativeDecor:["route-card","stats","timeline","polaroid","vlog","gear","warning"],
      polish:{
        voice:"lively travel companion; motion, weather, road and small incidents",
        rhythm:"alternate movement, pause and image; put a short concrete beat after a longer scenic sentence",
        keep:["route order","times","distance","weather","place names","photos"],
        avoid:["tour-brochure prose","invented stops","unearned grand scenery"]
      }
    },
    "daily-leaf":{
      grammar:{
        order:["cover","opening","moments","photo","points","quote","word","recall","details","closing"],
        mixableModules:["lead","timeline","photo","quote","fold","closing"],
        lockedBlocks:["app-daily-leaf-root","cover"],
        freeMix:false,
        mode:"soft-day-fragments"
      },
      scope:".app-daily-leaf",
      variables:["--reading-*","--dl-*"],
      nativeDecor:["leaf-cover","dl-moment","dl-photo","dl-word","dl-recall"],
      polish:{
        voice:"soft, intimate, everyday; small sensory details over big statements",
        rhythm:"keep moments short and gently uneven; reserve one slightly longer reflective sentence for the ending",
        keep:["time fragments","weather","small objects","emotion already written"],
        avoid:["route-log language","harsh jokes","over-dramatic metaphors"]
      }
    },
    "roadbook":{
      grammar:{
        order:["cover","stats","intro","log","photos","conditions","gear","receipt","quote","warning","closing","three-blossom-divider"],
        mixableModules:["route","timeline","checklist","budget","warning","quote","closing"],
        lockedBlocks:["app-roadbook-root","cover","dashed-receipt"],
        freeMix:false,
        mode:"route-field-notes"
      },
      scope:".app-roadbook",
      variables:["--reading-*","--rb-*"],
      nativeDecor:["rb-route","rb-stats","rb-log","rb-conditions","rb-gear","rb-receipt","rb-warning"],
      polish:{
        voice:"precise, practical field-note voice with observed road detail",
        rhythm:"use compact factual beats for route, time and checks; keep only the quote or closing lyrical",
        keep:["distance","time","place order","weather","gear","cost","warning"],
        avoid:["fake metrics","generic essay transitions","overwriting the stop log"]
      }
    },
    "sakura-daybook":{
      grammar:{
        order:["head","meta","prose","scene","photos","aside-brace","route","quote","dialogue","list","budget","ticks","details","points","closing","three-blossom-divider"],
        mixableModules:["route","quote","dialogue","checklist","budget","fold","closing"],
        lockedBlocks:["sakura-daybook-root","three-blossom-divider"],
        freeMix:false,
        mode:"life-scenes-mix"
      },
      scope:".xy-sakura-daybook",
      variables:["--reading-*","--sdb-*"],
      nativeDecor:["sdb-brace","sdb-dialogue","sdb-budget","sdb-points","sdb-divider"],
      polish:{
        voice:"warm, observant everyday diary with light humor when natural",
        rhythm:"mix short scenes, one aside, one exchange and a quiet closing; avoid making every block a checklist",
        keep:["real dialogue","small costs","weather","place","objects","closing"],
        avoid:["fake dialogue","invented expenses","turning every scene into a quote"]
      }
    },
    "moto-tour":{
      grammar:{
        order:["cover","bike","odo","route","climb","story","photos","stops","fuel","load","surface","quote","details","closing","three-blossom-divider"],
        mixableModules:["route","timeline","checklist","quote","fold","closing"],
        lockedBlocks:["app-moto-tour-root","road-plate","three-blossom-divider"],
        freeMix:false,
        mode:"motorcycle-ride-journal"
      },
      scope:".app-moto-tour",
      variables:["--reading-*","--mt-*"],
      nativeDecor:["mt-plate","mt-odo","mt-route","mt-climb","mt-film","mt-stops","mt-fuel","mt-load","mt-surface"],
      polish:{
        voice:"road-wise riding companion; kinetic, lightly funny, specific about machine, weather and near misses",
        rhythm:"short action beats around movement; let longer sentences carry the landscape and return to plain speech",
        keep:["bike","road number","mileage","fuel","stops","gear","weather","actual incidents"],
        avoid:["fabricated elevation or surface percentages","fake fuel logs","demo route names","endless epic scenery"]
      }
    },
    "coffee-notes":{
      grammar:{
        order:["cover","pour","params","flavour","story","photos","cups","beans","aside","gear","quote","details","closing"],
        mixableModules:["quote","checklist","fold","closing"],
        lockedBlocks:["app-coffee-notes-root","cover"],
        freeMix:false,
        mode:"sensory-tasting-note"
      },
      scope:".app-coffee-notes",
      variables:["--reading-*","--cn-*"],
      nativeDecor:["cn-pour","cn-params","cn-wheel","cn-stickers","cn-cups","cn-beans","cn-gear"],
      polish:{
        voice:"sensory, curious, unpretentious tasting companion",
        rhythm:"short precise tasting clauses; one longer sentence for change between cups or brewing steps",
        keep:["measured parameters","flavour words","beans","gear","comparison","real reactions"],
        avoid:["invented percentages or scores","fake origins or temperatures","wine-snob jargon","demo drinks"]
      }
    }
  };

  function templateSkill(id){
    var key=String(id||"");
    var profile=PROFILES[key];
    var spec=TEMPLATE_SKILL_SPECS[key];
    if(!profile||!spec)return null;
    return JSON.parse(JSON.stringify({
      id:key,
      version:1,
      family:profile.family,
      label:profile.label,
      when:{
        use:profile.purpose,
        avoid:profile.avoidWhen
      },
      density:profile.density,
      warmth:profile.warmth,
      grammar:spec.grammar,
      elements:profile.elements.map(function(item){
        return {id:item[0],condition:item[1]};
      }),
      nativeDecor:spec.nativeDecor,
      css:{
        scope:spec.scope,
        variables:spec.variables,
        typography:READING_TYPOGRAPHY
      },
      mobile:PHONE_LIMITS,
      intents:ALL_LAYOUT_INTENTS.slice(),
      polish:spec.polish,
      rules:profile.rules.slice()
    }));
  }

  function templateSkills(ids){
    var items=Array.isArray(ids)?ids:Object.keys(PROFILES);
    return items.map(templateSkill).filter(Boolean);
  }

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
      moto:/摩托|摩旅|机车|踏板|油箱|换挡|油门|发动机|档位|排量|ADV\b|GS\b|PCX|升仕|Ninja/i.test(text),
      coffee:/咖啡|拿铁|美式|手冲|冷萃|浓缩|摩卡|卡布|咖啡豆|烘焙|粉水比|萃取|杯测/.test(text),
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
      moto:/摩托|摩旅|机车|踏板|油箱|换挡|油门|发动机|档位|排量|ADV\b|GS\b|PCX|升仕|Ninja/i.test(text),
      coffee:/咖啡|拿铁|美式|手冲|冷萃|浓缩|摩卡|卡布|咖啡豆|烘焙|粉水比|萃取|杯测/.test(text),
      reflection:/觉得|想起|明白|后来|如果|希望|记得|舍不得|最想/.test(text)
    };
  }

  function briefClip(value,max){
    var text=clean(value);
    return text.length>max?text.slice(0,max-1)+"…":text;
  }

  function briefSentences(value){
    return clean(value)
      .split(/[。！？!?；;\n]+/)
      .map(function(item){return clean(item)})
      .filter(function(item){return item.length>=6});
  }

  function briefQuoteScore(sentence){
    var text=clean(sentence);
    var length=text.length;
    if(length<10||length>56)return 0;
    var score=0;
    if(length>=14&&length<=40)score+=3;
    var sensory=(text.match(
      /风|雪|山|路|河|桥|车|火车|余晖|光|影|声|冷|暖|树|花|云|雾|雨|夜|灯|窗|手|脚|摩托|骑行|回家|回程|安静|远远|忽然|没想到|记得|觉得|狗|公鸡|麻雀|飞机/g
    )||[]).length;
    score+=Math.min(6,sensory*1.5);
    if(/[“「][^”」]{6,}[”」]/.test(text))score+=2;
    if(/^(首先|然后|最后|总之|因此|所以|另外|还有)/.test(text))score-=3;
    if(/仿佛|岁月|治愈|烟火气|小确幸|松弛感/.test(text))score-=2;
    if(/^(路线|时间)[：:]/.test(text))score-=3;
    return score;
  }

  function editorialBrief(blocks,options){
    var items=Array.isArray(blocks)?blocks:[];
    var metrics=analyzeBlocks(items);
    metrics.media=Math.max(
      Number(metrics.media)||0,
      Number(options&&options.mediaCount)||0
    );
    var excludedRoles={
      summary:true,contents:true,meta:true,ornament:true,
      "media-slot":true,closing:true
    };
    var textItems=items.filter(function(item){
      if(!item)return false;
      var type=String(item.type||"");
      if(["paragraph","heading","blockquote"].indexOf(type)<0)return false;
      if(excludedRoles[String(item.role||"")])return false;
      return clean(item.text).length>=6;
    });
    var existingModules={};
    items.forEach(function(item){
      if(!item)return;
      var component=String(item.component||"");
      var role=String(item.role||"");
      if(component)existingModules[component]=true;
      if(role==="quote")existingModules.quote=true;
      if(role==="summary")existingModules.summary=true;
    });
    var bodyText=textItems.map(function(item){
      return clean(item.text);
    }).join(" ");
    var quotePool=[];
    var timelineCandidates=[];
    var routeClauses=[];
    var checklistCandidates=[];
    var tipCandidates=[];
    var explicitStops=[];
    var timePattern=/(\d{1,2}[:：]\d{2}|\d{1,2}\s*点(?:左右|多|半)?|上午|中午|下午|傍晚|晚上|清晨|一早|凌晨|近中午|接近\s*\d+\s*点)/g;
    var routeVerb=/出发|途经|经过|穿过|沿着|驶入|骑往|前往|到达|折返|回程|返程|环岛|左转|右转|过[^，。]{1,12}|沿[^，。]{1,12}/;
    var gearPattern=/脚趾套|两双袜子|袜子|护甲|护膝|护腕|护腰|雨裤|神裤|手套|头盔|头套|全盔|靴|鞋|备用|装备/;
    var tipPattern=/堵|注意|小心|危险|结冰|积雪|减速|慢行|提醒|必堵|路况/;
    textItems.forEach(function(item){
      var text=clean(item.text);
      var id=String(item.id||"");
      briefSentences(text).forEach(function(sentence){
        var score=briefQuoteScore(sentence);
        if(score>0){
          quotePool.push({
            text:briefClip(sentence,72),
            blockId:id,
            score:Number(score.toFixed(2))
          });
        }
        if(routeVerb.test(sentence)&&sentence.length<=92){
          routeClauses.push({
            text:briefClip(sentence,86),
            blockId:id
          });
        }
        if(tipPattern.test(sentence)){
          tipCandidates.push({
            text:briefClip(sentence,64),
            blockId:id,
            kind:/危险|小心|注意|减速|慢行|结冰/.test(sentence)
              ?"warning":"tip"
          });
        }
        var gearHits=sentence.match(gearPattern)||[];
        if(gearHits.length){
          var parts=sentence
            .split(/[，,、；;]|然后|又|还|和/)
            .map(clean)
            .filter(function(part){
              return part.length>=2&&part.length<=26&&
                gearPattern.test(part)&&
                !/^换上|^有了|^即使|^这次$|准备$|开始.*准备/.test(part)&&
                /穿上|穿戴|套上|套了|带上|带了|备着|备用|增加|加了|护甲|护膝|护腕|护腰|脚趾套|手套|头盔|全盔|雨裤/.test(part);
            });
          if(parts.length){
            parts.forEach(function(part){
              if(checklistCandidates.indexOf(briefClip(part,20))<0){
                checklistCandidates.push(briefClip(part,20));
              }
            });
          }
        }
        if(/→|->/.test(sentence)){
          sentence.split(/→|->/).forEach(function(stop){
            var value=clean(stop);
            if(value.length>=2&&value.length<=18&&
               explicitStops.indexOf(value)<0){
              explicitStops.push(value);
            }
          });
        }
      });
      var match;
      timePattern.lastIndex=0;
      var markers=[];
      while((match=timePattern.exec(text))){
        markers.push({
          time:clean(match[0]),
          index:match.index
        });
      }
      markers.forEach(function(marker,index){
        var end=index+1<markers.length
          ?markers[index+1].index
          :Math.min(text.length,marker.index+72);
        var event=clean(text.slice(marker.index,end))
          .replace(/^[，,：:\s]+/,"");
        if(event.length>=4){
          timelineCandidates.push({
            time:marker.time,
            event:briefClip(event,66),
            blockId:id
          });
        }
      });
    });

    quotePool.sort(function(a,b){return b.score-a.score});
    var quoteCandidates=[];
    quotePool.forEach(function(candidate){
      if(quoteCandidates.length>=4)return;
      var key=clean(candidate.text).replace(/\s+/g,"");
      if(quoteCandidates.some(function(existing){
        return clean(existing.text).replace(/\s+/g,"")===key;
      }))return;
      quoteCandidates.push(candidate);
    });
    var routeUnique=[];
    routeClauses.forEach(function(clause){
      if(routeUnique.length>=5)return;
      if(routeUnique.some(function(item){
        return item.text===clause.text;
      }))return;
      routeUnique.push(clause);
    });
    var timelineUnique=[];
    timelineCandidates.forEach(function(candidate){
      if(timelineUnique.length>=10)return;
      if(timelineUnique.some(function(item){
        return item.blockId===candidate.blockId&&
          item.event===candidate.event;
      }))return;
      timelineUnique.push(candidate);
    });
    var experience={
      travel:/摩旅|骑行|路线|途经|公里|km|出发|回程|到达|前往|骑往/i.test(bodyText),
      time:timelineUnique.length>=2,
      route:routeUnique.length>=2||explicitStops.length>=3,
      gear:checklistCandidates.length>=2,
      reflection:/觉得|明白|想起|后来|希望|记得|舍不得|其实|或许/.test(bodyText),
      dialogue:metrics.dialogue,
      photos:metrics.media>=3
    };
    var serious=/去世|离世|病逝|癌|化疗|抢救|葬礼|安葬|火葬|重病|住院|疼痛|哭|泪|老爹走了|亲人/.test(bodyText);
    var contentType=experience.travel&&experience.route
      ?"journey"
      :(experience.time&&experience.photos
        ?"day-outing"
        :(experience.reflection?"reflection":"diary"));
    var tone=serious
      ?"serious, warm, restrained; no jokes"
      :(contentType==="journey"
        ?"observant, lively, lightly witty, colloquial"
        :"warm, candid, natural, lightly reflective");
    var preferences=loadPreferences();
    var suggestedModules=[];
    if(timelineUnique.length>=2){
      suggestedModules.push({
        component:"timeline",
        priority:"high",
        reason:"distinct time markers form a readable sequence",
        evidenceBlockIds:timelineUnique.slice(0,4).map(function(item){return item.blockId})
      });
    }
    if(experience.route){
      suggestedModules.push({
        component:"route",
        priority:"high",
        reason:"movement and place sequence carry the journey",
        evidenceBlockIds:routeUnique.slice(0,4).map(function(item){return item.blockId})
      });
    }
    if(quoteCandidates.length){
      suggestedModules.push({
        component:"quote",
        priority:"high",
        reason:"the draft contains a memorable verbatim sentence",
        evidenceBlockIds:quoteCandidates.slice(0,2).map(function(item){return item.blockId})
      });
    }
    if(experience.gear){
      suggestedModules.push({
        component:"checklist",
        priority:"medium",
        reason:"preparation or gear is explicitly listed",
        evidenceBlockIds:textItems.slice(0,2).map(function(item){return String(item.id||"")})
      });
    }
    if(tipCandidates.length){
      suggestedModules.push({
        component:tipCandidates[0].kind,
        priority:"medium",
        reason:"there is a grounded reminder or road condition",
        evidenceBlockIds:tipCandidates.slice(0,2).map(function(item){return item.blockId})
      });
    }
    if(metrics.dialogue){
      suggestedModules.push({
        component:"dialogue",
        priority:"low",
        reason:"the post contains spoken exchange"
      });
    }
    suggestedModules.forEach(function(item){
      item.preferenceBias=modulePreferenceBias(
        item.component,
        preferences
      );
    });
    suggestedModules.sort(function(a,b){
      var order={high:3,medium:2,low:1};
      var priority=(order[b.priority]||0)-(order[a.priority]||0);
      if(priority)return priority;
      return Number(b.preferenceBias||0)-Number(a.preferenceBias||0);
    });
    var rich=metrics.chars>=480||
      items.filter(function(item){
        return item&&item.type==="paragraph"&&clean(item.text).length>=12;
      }).length>=6;
    var requiredModules=suggestedModules
      .filter(function(item){
        return rich&&item.priority==="high"&&
          !existingModules[item.component]&&
          Number(item.preferenceBias||0)>=-4;
      })
      .map(function(item){return item.component});
    suggestedModules.forEach(function(item){
      item.present=!!existingModules[item.component];
    });
    var avoid=[];
    if(items.some(function(item){
      return item&&(item.role==="summary"||
        (item.role==="lead"&&clean(item.text).length>=24));
    })){
      avoid.push("do not add a second summary; the lead already summarizes");
    }
    if(items.some(function(item){
      return item&&item.role==="contents";
    })){
      avoid.push("do not duplicate the existing contents block");
    }
    var existingContentModules=Object.keys(existingModules).filter(function(name){
      return ["timeline","route","checklist","steps","quote","budget",
        "before-after","dialogue","tip","callout","warning","highlight",
        "fold","word-card"].indexOf(name)>=0;
    });
    if(existingContentModules.length){
      avoid.push(
        "existing "+existingContentModules.join(", ")+
        " modules are present; preserve them and do not insert duplicates"
      );
    }
    if(serious){
      avoid.push("no playful jokes or decorative excess on serious/grief content");
    }
    if(metrics.media>=6){
      avoid.push("keep all media in one horizontally scrollable strip; never wrap into rows or delete photos");
    }
    avoid.push("do not invent facts, numbers, places or fake chart values to fill modules");
    var polishFocus=[];
    textItems.forEach(function(item){
      var text=clean(item.text);
      var issues=[];
      if(text.length>=150){
        issues.push("long paragraph; vary sentence rhythm and paragraph flow without dropping facts");
      }
      if(/仿佛|似乎|宛如|不禁|岁月|时光|治愈|烟火气|小确幸|松弛感/.test(text)){
        issues.push("remove formulaic or exhausted phrasing");
      }
      if(/(.)\1{2,}/.test(text)){
        issues.push("trim repeated filler");
      }
      if(issues.length){
        polishFocus.push({
          blockId:String(item.id||""),
          issues:issues,
          excerpt:briefClip(text,46)
        });
      }
    });
    return {
      version:1,
      contentType:contentType,
      tone:tone,
      rich:rich,
      preferredIntent:preferredIntent(preferences),
      preferredMediaLayouts:preferredMediaLayouts(preferences),
      existingModules:Object.keys(existingModules),
      metrics:{
        chars:metrics.chars,
        paragraphs:metrics.paragraphs,
        headings:metrics.headings,
        media:metrics.media
      },
      signals:experience,
      candidateQuotes:quoteCandidates,
      candidateTimeline:timelineUnique.slice(0,8),
      candidateRouteClauses:routeUnique,
      explicitRouteStops:explicitStops.slice(0,10),
      candidateChecklist:checklistCandidates.slice(0,8),
      candidateTips:tipCandidates.slice(0,3),
      polishFocus:polishFocus.slice(0,6),
      suggestedModules:suggestedModules,
      requiredModules:requiredModules,
      layoutSequence:[
        "lead or existing summary",
        "contents and 2-4 natural H2 sections",
        "timeline near the chronological passage",
        "route after the approach/turning-point passage",
        "checklist near preparation or gear details",
        "quote beside the scene it belongs to",
        "one restrained ornament between sections when it helps rhythm",
        "media group with all attachments preserved"
      ],
      avoid:avoid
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
      if(!item)return false;
      var role=String(item.role||"");
      if(role==="summary")return true;
      return role==="lead"&&clean(item.text).length>=24;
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

  var PREFERENCE_DECAY_DAYS=45;
  var PREFERENCE_LAYOUTS=[
    "single","duo","grid","polaroid","filmstrip","carousel"
  ];

  function emptyPreferences(){
    return {
      version:1,
      templates:{},
      modules:{},
      mediaLayouts:{},
      intents:{},
      events:[]
    };
  }

  function normalizePreferences(parsed){
    var state=emptyPreferences();
    var source=parsed&&typeof parsed==="object"?parsed:{};
    if(source.version!==1)return state;
    state.templates=source.templates&&typeof source.templates==="object"
      ?source.templates:{};
    state.modules=source.modules&&typeof source.modules==="object"
      ?source.modules:{};
    state.mediaLayouts=source.mediaLayouts&&typeof source.mediaLayouts==="object"
      ?source.mediaLayouts:{};
    state.intents=source.intents&&typeof source.intents==="object"
      ?source.intents:{};
    Object.keys(state.intents).forEach(function(key){
      var value=state.intents[key];
      if(typeof value==="number"){
        state.intents[key]={accepted:value,rejected:0,lastAt:0};
      }else if(!value||typeof value!=="object"){
        state.intents[key]={accepted:0,rejected:0,lastAt:0};
      }
    });
    state.events=Array.isArray(source.events)?source.events.slice(-80):[];
    return state;
  }

  function loadPreferences(){
    try{
      var raw=root.localStorage&&root.localStorage.getItem(STORAGE_KEY);
      return normalizePreferences(raw?JSON.parse(raw):null);
    }catch(error){
      return emptyPreferences();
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

  function effectiveCount(value,lastAt,now){
    var raw=Math.max(0,Number(value)||0);
    if(!raw)return 0;
    if(!lastAt)return raw;
    var days=Math.max(0,(now-lastAt)/(24*60*60*1000));
    return raw*Math.pow(.5,days/PREFERENCE_DECAY_DAYS);
  }

  function preferenceEvent(state,kind,target,outcome,meta){
    state.events=Array.isArray(state.events)?state.events:[];
    state.events.push(Object.assign({
      kind:kind,
      target:String(target||""),
      outcome:String(outcome||""),
      at:Date.now()
    },meta||{}));
    state.events=state.events.slice(-80);
  }

  function remember(templateId,outcome){
    var id=clean(templateId);
    if(!PROFILES[id])return loadPreferences();
    var state=loadPreferences();
    var normal=outcome==="rejected"?"rejected":"selected";
    var metric=state.templates[id]||{
      selected:0,rejected:0,lastAt:0
    };
    metric[normal]=Number(metric[normal]||0)+1;
    metric.lastAt=Date.now();
    state.templates[id]=metric;
    preferenceEvent(state,"template",id,normal);
    savePreferences(state);
    return state;
  }

  function rememberIntent(intent,outcome){
    var value=normalizeIntent(intent);
    if(!value||value==="balanced")return loadPreferences();
    var state=loadPreferences();
    var normal=outcome==="rejected"?"rejected":"accepted";
    var metric=state.intents[value]||{
      accepted:0,rejected:0,lastAt:0
    };
    metric[normal]=Number(metric[normal]||0)+1;
    metric.lastAt=Date.now();
    state.intents[value]=metric;
    preferenceEvent(state,"intent",value,normal);
    savePreferences(state);
    return state;
  }

  function rememberModule(moduleId,outcome,templateId){
    var value=clean(moduleId).toLowerCase();
    if(!value)return loadPreferences();
    var field=outcome==="rejected"?"rejected":
      (outcome==="removed"?"removed":
        (outcome==="kept"?"kept":"accepted"));
    var state=loadPreferences();
    var metric=state.modules[value]||{
      accepted:0,rejected:0,kept:0,removed:0,lastAt:0
    };
    metric[field]=Number(metric[field]||0)+1;
    metric.lastAt=Date.now();
    state.modules[value]=metric;
    preferenceEvent(
      state,
      "module",
      value,
      field,
      {templateId:clean(templateId)}
    );
    savePreferences(state);
    return state;
  }

  function rememberMediaLayout(layout,outcome){
    var value=clean(layout).toLowerCase();
    if(PREFERENCE_LAYOUTS.indexOf(value)<0)return loadPreferences();
    var normal=outcome==="rejected"?"rejected":"accepted";
    var state=loadPreferences();
    var metric=state.mediaLayouts[value]||{
      accepted:0,rejected:0,lastAt:0
    };
    metric[normal]=Number(metric[normal]||0)+1;
    metric.lastAt=Date.now();
    state.mediaLayouts[value]=metric;
    preferenceEvent(state,"mediaLayout",value,normal);
    savePreferences(state);
    return state;
  }

  function rememberOperations(operations,outcome){
    var items=Array.isArray(operations)?operations:[];
    var state=loadPreferences();
    items.forEach(function(operation){
      if(!operation)return;
      var op=String(operation.op||operation.type||"");
      var rejected=outcome==="rejected";
      if(op==="insert_component"||op==="replace_with_component"){
        var component=clean(operation.component).toLowerCase();
        if(component)state=rememberModule(
          component,
          rejected?"rejected":"accepted"
        );
      }else if(op==="set_gallery_layout"){
        state=rememberMediaLayout(
          operation.layout,
          rejected?"rejected":"accepted"
        );
      }
    });
    return state;
  }

  function moduleCountsFromHtml(html){
    var counts={};
    String(html||"").replace(
      /\bdata-(?:moto|coffee|roadbook|daily-leaf|sakura-daybook|fusion(?:-v2)?)-block=["']([^"']+)["']|\bdata-(?:component-role|fused-role)=["']([^"']+)["']/gi,
      function(_match,blockRole,componentRole){
        var value=clean(blockRole||componentRole).toLowerCase();
        if(!value)return _match;
        counts[value]=Number(counts[value]||0)+1;
        return _match;
      }
    );
    return counts;
  }

  function mediaLayoutsFromHtml(html){
    var counts={};
    String(html||"").replace(
      /\bdata-media-layout=["']([^"']+)["']/gi,
      function(_match,layout){
        var value=clean(layout).toLowerCase();
        if(PREFERENCE_LAYOUTS.indexOf(value)<0)return _match;
        counts[value]=Number(counts[value]||0)+1;
        return _match;
      }
    );
    return counts;
  }

  function rememberAdjustment(templateId,beforeHtml,afterHtml){
    var before=moduleCountsFromHtml(beforeHtml);
    var after=moduleCountsFromHtml(afterHtml);
    var beforeLayouts=mediaLayoutsFromHtml(beforeHtml);
    var afterLayouts=mediaLayoutsFromHtml(afterHtml);
    var modulesChanged=JSON.stringify(before)!==JSON.stringify(after);
    var layoutsChanged=
      JSON.stringify(beforeLayouts)!==JSON.stringify(afterLayouts);
    if(!modulesChanged&&!layoutsChanged){
      return loadPreferences();
    }
    var eventStart=loadPreferences().events.length;
    var state=loadPreferences();
    if(modulesChanged){
      Object.keys(before).forEach(function(type){
        var beforeCount=Number(before[type]||0);
        var afterCount=Number(after[type]||0);
        if(afterCount<beforeCount){
          state=rememberModule(type,"removed",templateId);
        }else if(afterCount>0){
          state=rememberModule(type,"kept",templateId);
        }
      });
    }
    if(layoutsChanged){
      Object.keys(beforeLayouts).forEach(function(layout){
        if(
          Number(afterLayouts[layout]||0)<
          Number(beforeLayouts[layout]||0)
        ){
          state=rememberMediaLayout(layout,"rejected");
        }
      });
      Object.keys(afterLayouts).forEach(function(layout){
        if(
          Number(afterLayouts[layout]||0)>
          Number(beforeLayouts[layout]||0)
        ){
          state=rememberMediaLayout(layout,"accepted");
        }
      });
    }
    state=loadPreferences();
    var batchId="adjust-"+Date.now().toString(36)+"-"+
      Math.random().toString(36).slice(2,7);
    for(
      var eventIndex=eventStart;
      eventIndex<state.events.length;
      eventIndex+=1
    ){
      state.events[eventIndex].batchId=batchId;
    }
    savePreferences(state);
    return state;
  }

  function undoLastPreference(){
    var state=loadPreferences();
    var event=state.events&&state.events.length
      ?state.events[state.events.length-1]
      :null;
    if(!event)return state;
    var batchId=String(event.batchId||"");
    var undoEvents=[];
    while(state.events.length){
      var last=state.events[state.events.length-1];
      if(batchId&&String(last.batchId||"")!==batchId)break;
      undoEvents.push(state.events.pop());
      if(!batchId)break;
    }
    undoEvents.forEach(function(item){
      var field=item.outcome==="selected"?"selected":item.outcome;
      var metric=null;
      if(item.kind==="template")metric=state.templates[item.target];
      else if(item.kind==="module")metric=state.modules[item.target];
      else if(item.kind==="mediaLayout"){
        metric=state.mediaLayouts[item.target];
      }else if(item.kind==="intent")metric=state.intents[item.target];
      if(metric){
        metric[field]=Math.max(0,Number(metric[field]||0)-1);
      }
    });
    savePreferences(state);
    return state;
  }

  function forgetDesignPreferences(){
    var state=emptyPreferences();
    savePreferences(state);
    return state;
  }

  function preferenceBias(templateId,preferences){
    var metric=preferences&&preferences.templates&&
      preferences.templates[templateId]||{};
    var now=Date.now();
    return Math.min(
      10,
      effectiveCount(metric.selected,metric.lastAt,now)*2
    )-Math.min(
      20,
      effectiveCount(metric.rejected,metric.lastAt,now)*4
    );
  }

  function modulePreferenceBias(moduleId,preferences){
    var metric=preferences&&preferences.modules&&
      preferences.modules[clean(moduleId).toLowerCase()]||{};
    var now=Date.now();
    var positive=
      effectiveCount(metric.accepted,metric.lastAt,now)*1.5+
      effectiveCount(metric.kept,metric.lastAt,now)*.5;
    var negative=
      effectiveCount(metric.rejected,metric.lastAt,now)*2+
      effectiveCount(metric.removed,metric.lastAt,now)*2.5;
    return Number(
      (Math.min(8,positive)-Math.min(12,negative)).toFixed(2)
    );
  }

  function mediaLayoutPreferenceBias(layout,preferences){
    var metric=preferences&&preferences.mediaLayouts&&
      preferences.mediaLayouts[clean(layout).toLowerCase()]||{};
    var now=Date.now();
    return Math.min(
      8,
      effectiveCount(metric.accepted,metric.lastAt,now)*2
    )-Math.min(
      10,
      effectiveCount(metric.rejected,metric.lastAt,now)*2.5
    );
  }

  function intentPreferenceScore(intent,preferences){
    var key=normalizeIntent(intent);
    var metric=preferences&&preferences.intents&&
      preferences.intents[key]||{};
    var now=Date.now();
    return Math.min(
      6,
      effectiveCount(metric.accepted,metric.lastAt,now)*1.5
    )-Math.min(
      8,
      effectiveCount(metric.rejected,metric.lastAt,now)*2
    );
  }

  function preferredIntent(preferences){
    var state=preferences||loadPreferences();
    var best="balanced";
    var bestScore=0;
    ["restrained","compact","photo-first","text-first"].forEach(function(id){
      var score=intentPreferenceScore(id,state);
      if(score>bestScore){
        bestScore=score;
        best=id;
      }
    });
    return best;
  }

  function preferredMediaLayouts(preferences){
    var state=preferences||loadPreferences();
    return PREFERENCE_LAYOUTS.map(function(id){
      return {
        layout:id,
        score:mediaLayoutPreferenceBias(id,state)
      };
    }).filter(function(item){return item.score>0})
      .sort(function(a,b){return b.score-a.score})
      .map(function(item){return item.layout});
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
    }else if(profile.id==="moto-tour"){
      if(metrics.moto)score+=34;
      else score-=28;
      if(metrics.route)score+=12;
      if(metrics.chronology)score+=7;
      if(metrics.media>0)score+=5;
      if(metrics.coffee)score-=16;
      if(metrics.chars>1800)score-=6;
      if(metrics.moto)reasons.push("motorcycle ride record");
      if(metrics.route)reasons.push("route and road evidence");
      if(metrics.chronology)reasons.push("timed ride moments");
    }else if(profile.id==="coffee-notes"){
      if(metrics.coffee)score+=36;
      else score-=28;
      if(metrics.media>0)score+=7;
      if(metrics.chronology)score+=5;
      if(metrics.chars<=1200)score+=6;
      else if(metrics.chars>1800)score-=10;
      if(metrics.moto)score-=12;
      if(metrics.coffee)reasons.push("coffee tasting evidence");
      if(metrics.media>0)reasons.push("cup or cafe photos");
      if(metrics.chars<=1200)reasons.push("compact tasting note");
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
    var view=doc.defaultView;
    var computed=view&&typeof view.getComputedStyle==="function"
      ?function(node){return view.getComputedStyle(node)}
      :null;
    var pageRoot=article.querySelector(".xy-littleh-page")||article;
    var pageRect=pageRoot.getBoundingClientRect
      ?pageRoot.getBoundingClientRect()
      :{width:0,height:0,bottom:0};
    var viewportWidth=Number(doc.documentElement.clientWidth||0);
    var overflow=Math.max(
      0,
      Number(pageRoot.scrollWidth||article.scrollWidth||0)-
        Math.max(
          Number(pageRoot.clientWidth||pageRect.width||0),
          viewportWidth||0
        )
    );
    var bodyHost=
      pageRoot.querySelector("[data-app-body]")||
      pageRoot.querySelector(".app-body")||
      pageRoot.querySelector(".wrap")||
      pageRoot;
    var bodyCandidates=Array.prototype.slice.call(
      bodyHost.querySelectorAll("p")
    ).filter(function(node){
      if(node.closest("header,.cover,[data-editor-only]"))return false;
      if(node.closest("li")&&node.closest("li").querySelector("p"))return true;
      return !node.querySelector("p,h1,h2,h3,li");
    });
    var body=bodyCandidates[0]||article.querySelector("p")||article;
    var bodyStyle=computed?computed(body):null;
    var fontSize=bodyStyle?parseFloat(bodyStyle.fontSize)||0:0;
    var lineHeight=bodyStyle?parseFloat(bodyStyle.lineHeight)||0:0;
    var marginBottom=bodyStyle?parseFloat(bodyStyle.marginBottom)||0:0;
    var rowGap=bodyStyle?parseFloat(bodyStyle.rowGap)||0:0;
    var paragraphGap=Math.max(marginBottom,rowGap);
    var title=pageRoot.querySelector("h1");
    var titleStyle=title&&computed?computed(title):null;
    var titleFontSize=titleStyle?parseFloat(titleStyle.fontSize)||0:0;

    function visible(node){
      if(!node||!node.getBoundingClientRect||!computed)return false;
      var style=computed(node);
      if(!style||style.display==="none"||style.visibility==="hidden")return false;
      var rect=node.getBoundingClientRect();
      return rect.width>1&&rect.height>1;
    }
    function intersect(a,b){
      var x=Math.max(0,Math.min(a.right,b.right)-Math.max(a.left,b.left));
      var y=Math.max(0,Math.min(a.bottom,b.bottom)-Math.max(a.top,b.top));
      return {x:x,y:y};
    }

    var overlapPairs=[];
    var blocks=Array.prototype.slice.call(bodyHost.children||[])
      .filter(visible)
      .filter(function(node){
        var style=computed(node);
        return style&&style.position!=="absolute"&&style.position!=="fixed";
      });
    for(var blockIndex=1;blockIndex<blocks.length;blockIndex+=1){
      var previous=blocks[blockIndex-1];
      var current=blocks[blockIndex];
      var a=previous.getBoundingClientRect();
      var b=current.getBoundingClientRect();
      var hit=intersect(a,b);
      if(
        hit.y>4&&
        hit.x>Math.max(12,Math.min(a.width,b.width)*.2)
      ){
        overlapPairs.push({
          previous:String(
            previous.getAttribute("data-moto-block")||
            previous.getAttribute("data-coffee-block")||
            previous.getAttribute("data-roadbook-block")||
            previous.getAttribute("data-daily-leaf-block")||
            previous.getAttribute("data-sakura-daybook-block")||
            previous.getAttribute("data-fusion-v2-block")||
            previous.className||previous.tagName
          ).slice(0,40),
          current:String(
            current.getAttribute("data-moto-block")||
            current.getAttribute("data-coffee-block")||
            current.getAttribute("data-roadbook-block")||
            current.getAttribute("data-daily-leaf-block")||
            current.getAttribute("data-sakura-daybook-block")||
            current.getAttribute("data-fusion-v2-block")||
            current.className||current.tagName
          ).slice(0,40),
          vertical:Math.round(hit.y),
          horizontal:Math.round(hit.x)
        });
      }
    }

    var mediaNodes=Array.prototype.slice.call(
      pageRoot.querySelectorAll(
        "img[data-attachment-id],video[data-attachment-id]"
      )
    ).filter(function(node){return !node.closest("header,.cover")});
    var mediaStretched=[];
    mediaNodes.forEach(function(media){
      if(media.tagName==="IMG"&&media.complete&&media.naturalWidth&&
         media.naturalHeight&&visible(media)){
        var style=computed(media);
        var fit=String(style.objectFit||"fill");
        if(fit!=="cover"&&fit!=="contain"){
          var rect=media.getBoundingClientRect();
          var naturalRatio=media.naturalWidth/media.naturalHeight;
          var shownRatio=rect.width/Math.max(1,rect.height);
          var distortion=Math.abs(shownRatio-naturalRatio)/
            Math.max(.01,naturalRatio);
          if(distortion>.18){
            mediaStretched.push({
              id:String(media.getAttribute("data-attachment-id")||""),
              distortion:Number(distortion.toFixed(2))
            });
          }
        }
      }
    });
    var stripRows=[];
    var strips=Array.prototype.slice.call(
      pageRoot.querySelectorAll(
        ".mt-film,.cn-film,.filmstrip,.journal-gallery[data-media-layout='filmstrip'],.journal-gallery[data-media-layout='carousel']"
      )
    );
    strips.forEach(function(strip){
      var items=Array.prototype.slice.call(
        strip.querySelectorAll("img[data-attachment-id],video[data-attachment-id]")
      ).filter(visible);
      if(items.length<2)return;
      var rows={};
      items.forEach(function(item){
        var rect=item.getBoundingClientRect();
        rows[String(Math.round(rect.top/4))]=true;
      });
      var rowCount=Object.keys(rows).length;
      if(rowCount>1){
        stripRows.push({kind:"wrapped-strip",count:items.length,rows:rowCount});
      }
    });
    if(
      (templateId==="moto-tour"||templateId==="coffee-notes")&&
      mediaNodes.length>=4&&
      !strips.length
    ){
      stripRows.push({
        kind:"expected-horizontal-strip",
        count:mediaNodes.length,
        rows:Math.ceil(mediaNodes.length/3)
      });
    }

    var contentBlocks=Array.prototype.slice.call(bodyHost.children||[])
      .filter(visible);
    var lastContent=contentBlocks[contentBlocks.length-1]||bodyHost;
    var bottomGapPx=Math.max(
      0,
      pageRect.bottom-lastContent.getBoundingClientRect().bottom
    );
    var ornamentNodes=Array.prototype.slice.call(
      pageRoot.querySelectorAll(
        "[data-component-role='ornament'],[data-fused-role='ornament'],.sp-svg-ornament,.mt-divider,.sdb-divider,.sakura-divider"
      )
    ).filter(visible);
    var ornamentHeight=ornamentNodes.reduce(function(total,node){
      return total+node.getBoundingClientRect().height;
    },0);
    var ornamentRatio=pageRect.height>0
      ?ornamentHeight/pageRect.height
      :0;

    var rendered=evaluateRenderedMetrics({
      overflow:overflow,
      missingMediaCount:Array.isArray(result.missingMedia)
        ?result.missingMedia.length
        :0,
      bodyFontPx:fontSize,
      lineHeightRatio:fontSize?lineHeight/fontSize:0,
      titleFontPx:titleFontSize,
      paragraphGapPx:paragraphGap,
      mediaCount:mediaNodes.length,
      mediaStretched:mediaStretched,
      stripRows:stripRows,
      overlapPairs:overlapPairs,
      bottomGapPx:bottomGapPx,
      ornamentCount:ornamentNodes.length,
      ornamentRatio:ornamentRatio
    });
    rendered.findings.forEach(function(finding){
      if(result.findings.indexOf(finding)<0)result.findings.push(finding);
    });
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
    result.layoutChecks=rendered.checks;
    result.layout={
      titleFontPx:titleFontSize,
      paragraphGapPx:paragraphGap,
      mediaCount:mediaNodes.length,
      mediaStretched:mediaStretched,
      stripRows:stripRows,
      overlapPairs:overlapPairs,
      bottomGapPx:Number(bottomGapPx.toFixed(1)),
      ornamentCount:ornamentNodes.length,
      ornamentRatio:Number(ornamentRatio.toFixed(3))
    };
    return result;
  }

  function evaluateRenderedMetrics(input){
    var m=input&&typeof input==="object"?input:{};
    var checks=[];
    function check(id,ok,label,detail){
      checks.push({
        id:id,
        ok:!!ok,
        label:label,
        detail:detail||""
      });
      return !!ok;
    }
    var overflow=Math.max(0,Number(m.overflow)||0);
    var bodyFont=Number(m.bodyFontPx)||0;
    var lineRatio=Number(m.lineHeightRatio)||0;
    var titleFont=Number(m.titleFontPx)||0;
    var titleRatio=bodyFont&&titleFont?titleFont/bodyFont:0;
    var paragraphGap=Number(m.paragraphGapPx)||0;
    var bottomGap=Math.max(0,Number(m.bottomGapPx)||0);
    var ornaments=Math.max(0,Number(m.ornamentCount)||0);
    var ornamentRatio=Math.max(0,Number(m.ornamentRatio)||0);
    var stretched=Array.isArray(m.mediaStretched)?m.mediaStretched:[];
    var stripRows=Array.isArray(m.stripRows)?m.stripRows:[];
    var overlaps=Array.isArray(m.overlapPairs)?m.overlapPairs:[];
    var findings=[];
    if(!check("no_horizontal_overflow",overflow<=3,"No horizontal overflow",overflow+"px")){
      findings.push("horizontal overflow");
    }
    check(
      "media_complete",
      Number(m.missingMediaCount||0)===0,
      "Every attachment remains",
      Number(m.missingMediaCount||0)+" missing"
    );
    if(!check(
      "media_aspect",
      !stretched.length,
      "Photos keep their natural aspect or use intentional crop",
      stretched.map(function(item){return item.id+" "+item.distortion}).join(", ")
    )){
      findings.push("media stretched on the rendered page");
    }
    if(!check(
      "media_single_row",
      !stripRows.length,
      "Photo strips stay on one horizontal row",
      stripRows.map(function(item){return item.kind+" "+item.rows+" rows"}).join(", ")
    )){
      findings.push("photo strip wrapped into multiple rows");
    }
    if(
      titleFont>0&&bodyFont>0&&
      !check(
        "title_hierarchy",
        titleRatio>=1.12&&titleRatio<=2.6,
        "Title hierarchy is clear without becoming oversized",
        titleRatio.toFixed(2)+"x"
      )
    ){
      findings.push("title hierarchy is unclear or oversized");
    }
    if(bodyFont>0&&!check(
      "body_font_size",
      bodyFont>=13.5&&bodyFont<=26,
      "Body size matches the journal reading range",
      bodyFont.toFixed(1)+"px"
    )){
      findings.push(bodyFont<13.5?"body text is too small":"body text is oversized");
    }
    if(bodyFont>0&&lineRatio>0&&!check(
      "line_height",
      lineRatio>=1.35&&lineRatio<=2.2,
      "Line spacing stays readable",
      lineRatio.toFixed(2)+"x"
    )){
      findings.push(lineRatio<1.35?"line spacing is too tight":"line spacing is too loose");
    }
    if(
      bodyFont>0&&paragraphGap>0&&!check(
        "paragraph_rhythm",
        paragraphGap>=4&&paragraphGap<=bodyFont*1.2,
        "Paragraph rhythm matches body size",
        paragraphGap.toFixed(1)+"px"
      )
    ){
      findings.push("paragraph gap is out of rhythm");
    }
    if(!check(
      "component_overlap",
      !overlaps.length,
      "Adjacent components do not overlap",
      overlaps.map(function(item){return item.previous+" / "+item.current}).slice(0,2).join(" | ")
    )){
      findings.push("components overlap");
    }
    if(!check(
      "bottom_whitespace",
      bottomGap<=56,
      "Compact bottom spacing",
      bottomGap.toFixed(1)+"px"
    )){
      findings.push("bottom whitespace is too large");
    }
    if(!check(
      "ornament_restrained",
      ornaments<=2&&ornamentRatio<=.25,
      "Decoration stays subordinate to the body",
      ornaments+" ornaments, "+(ornamentRatio*100).toFixed(1)+"% height"
    )){
      findings.push("ornaments compete with the body");
    }
    return {
      ok:findings.length===0,
      findings:findings,
      checks:checks
    };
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
    skill:templateSkill,
    skills:templateSkills,
    analyze:analyzeHtml,
    analyzeBlocks:analyzeBlocks,
    editorialBrief:editorialBrief,
    finishGuidance:finishGuidance,
    wechatGuide:wechatGuide,
    recommendations:rank,
    gate:gate,
    applyIntent:applyIntent,
    plainFromPage:plainFromPage,
    review:review,
    reviewDocument:reviewDocument,
    evaluateRenderedMetrics:evaluateRenderedMetrics,
    jury:jury,
    preferences:loadPreferences,
    remember:remember,
    rememberIntent:rememberIntent,
    rememberModule:rememberModule,
    rememberMediaLayout:rememberMediaLayout,
    rememberOperations:rememberOperations,
    rememberAdjustment:rememberAdjustment,
    undoLastPreference:undoLastPreference,
    forgetDesignPreferences:forgetDesignPreferences,
    modulePreferenceBias:modulePreferenceBias,
    mediaLayoutPreferenceBias:mediaLayoutPreferenceBias,
    intentPreferenceScore:intentPreferenceScore,
    preferredIntent:preferredIntent,
    preferredMediaLayouts:preferredMediaLayouts,
    normalizeIntent:normalizeIntent
  };
})(typeof window!=="undefined"?window:globalThis);
