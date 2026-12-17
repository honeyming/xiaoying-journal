(function(root){
  "use strict";

  var DATA=root.XiaoyingSakuraFusionV2Data||{};
  var BLOCKS=Array.isArray(DATA.blocks)?DATA.blocks:[];
  var PAGE_CLASS="xy-sakura-fusion-v2";

  function esc(value){
    return String(value==null?"":value)
      .replace(/&/g,"&amp;")
      .replace(/</g,"&lt;")
      .replace(/>/g,"&gt;")
      .replace(/"/g,"&quot;")
      .replace(/'/g,"&#39;");
  }

  function plain(value){
    return String(value==null?"":value)
      .replace(/<br\s*\/?>/gi,"\n")
      .replace(/<[^>]*>/g," ")
      .replace(/&nbsp;/gi," ")
      .replace(/&amp;/gi,"&")
      .replace(/&lt;/gi,"<")
      .replace(/&gt;/gi,">")
      .replace(/&quot;/gi,'"')
      .replace(/&#39;/gi,"'")
      .replace(/\s+/g," ")
      .trim();
  }

  function attr(tag,name){
    var match=String(tag||"").match(
      new RegExp("\\b"+name+"\\s*=\\s*([\"'])(.*?)\\1","i")
    );
    return match?match[2]:"";
  }

  function hint(value){
    return value?'<p class="eyebrow">'+esc(value)+"</p>":"";
  }

  function section(type,kind,inner,index){
    return '<section class="sec '+(kind||"")+'" '+
      'data-fusion-block="'+esc(type)+"-"+(index+1)+'" '+
      'data-fusion-v2-block="'+esc(type)+'" id="xy-fusion-'+
      (index+1)+'">'+inner+"</section>";
  }

  function svgDivider(){
    return '<div class="divider"><span class="ln"></span><span class="ic">'+
      '<svg viewBox="0 0 84 20" aria-hidden="true">'+
      '<path d="M12 10C8 8.8 7 6.8 10.3 4.5L12 6.5l1.7-2c3.3 2.3 2.3 4.3-1.7 5.5Z"/>'+
      '<path d="M45 10c-4-1.2-5-3.2-1.7-5.5L45 6.5l1.7-2c3.3 2.3 2.3 4.3-1.7 5.5Z" opacity=".7"/>'+
      '<path d="M75 10c-4-1.2-5-3.2-1.7-5.5L75 6.5l1.7-2c3.3 2.3 2.3 4.3-1.7 5.5Z" opacity=".4"/>'+
      "</svg></span><span class=\"ln\"></span></div>";
  }

  function routeSvg(stops){
    var points=stops.map(function(stop,index){
      return [
        16+(268*index/Math.max(1,stops.length-1)),
        [58,40,48,26,34,16][index%6]
      ];
    });
    var path=points.map(function(point,index){
      return (index?"L":"M")+" "+point[0].toFixed(1)+" "+point[1];
    }).join(" ");
    return '<svg viewBox="0 0 300 76" aria-hidden="true">'+
      '<path d="'+path+'" fill="none" stroke="currentColor" '+
      'stroke-width="1.7" stroke-dasharray="5 4.5" opacity=".78"/>'+
      points.map(function(point,index){
        return '<circle cx="'+point[0].toFixed(1)+'" cy="'+point[1]+
          '" r="'+(index===0||index===points.length-1?"3.4":"2.6")+
          '" fill="currentColor" opacity="'+
          (index===0||index===points.length-1?"1":".7")+'"/>';
      }).join("")+"</svg>";
  }

  function renderPhotoItem(item){
    if(item&&item.html)return item.html;
    if(item&&item.src){
      return '<img src="'+esc(item.src)+'" alt="'+esc(item.alt||"")+'" loading="lazy" decoding="async">';
    }
    return '<div class="ph">'+esc(item&&item.emoji||"📷")+"</div>";
  }

  var RENDER={
    hero:function(block,meta){
      var facts=Array.isArray(meta.facts)&&meta.facts.length
        ?'<div class="facts">'+meta.facts.map(function(item){
          return "<span>"+esc(item)+"</span>";
        }).join("")+"</div>"
        :"";
      var route=Array.isArray(meta.route)&&meta.route.length
        ?'<div class="route">'+meta.route.map(function(item,index){
          return (index?"<i>→</i>":"")+"<span>"+esc(item)+"</span>";
        }).join("")+"</div>"
        :"";
      var stamp=block.variant==="stamp"&&block.stamp
        ?'<div class="stamp"><div class="d">'+esc(block.stamp.d)+
          '</div><div class="m">'+esc(block.stamp.m)+"</div></div>"
        :"";
      return '<div class="date">'+esc(meta.date||"")+"</div>"+
        "<h1"+(meta.titlePlaceholder?' data-editor-placeholder="true"':"")+
        ">"+String(meta.title||"")+"</h1>"+
        (meta.lead?'<p class="lead"'+
          (meta.leadPlaceholder?' data-editor-placeholder="true"':"")+
          ">"+esc(meta.lead)+"</p>":"")+
        (meta.sub?'<p class="sub">'+esc(meta.sub)+"</p>":"")+
        facts+route+stamp;
    },
    stats:function(block){
      return (block.items||[]).map(function(item){
        return '<div class="t"><div class="v">'+esc(item.v)+
          (item.u?"<u>"+esc(item.u)+"</u>":"")+
          '</div><div class="k">'+esc(item.k||"")+"</div></div>";
      }).join("");
    },
    toc:function(block){
      return '<div class="h">Contents</div><ol>'+
        (block.items||[]).map(function(item,index){
          return '<li><a href="#xy-fusion-'+(index+1)+'">'+
            esc(item)+"</a></li>";
        }).join("")+"</ol>";
    },
    h2:function(block){
      return '<h2 class="h2">'+
        (block.num?'<span class="num">'+esc(block.num)+"</span>":"")+
        esc(block.title||"")+"</h2>";
    },
    prose:function(block){
      return block.html||"";
    },
    quote:function(block){
      var variant=block.variant||"big";
      return '<blockquote class="quote'+
        (variant==="big"?"":" "+variant)+'">'+
        String(block.text||"")+
        (block.from?'<span class="'+(variant==="verse"?"src":"from")+
          '">'+esc(block.from)+"</span>":"")+
        "</blockquote>";
    },
    photos:function(block){
      var variant=block.variant||"polaroid";
      var items=Array.isArray(block.items)?block.items:[];
      if(variant==="polaroid"){
        return items.map(function(item){
          return "<figure"+(item.attachmentId?
            ' data-media-item="'+esc(item.attachmentId)+'"':"")+">"+
            (item.hand?'<div class="hand">'+esc(item.hand)+"</div>":"")+
            renderPhotoItem(item)+
            '<div class="cap">'+esc(item.cap||"")+"</div></figure>";
        }).join("");
      }
      if(variant==="grid"){
        return items.map(function(item){
          return '<div class="cell"'+(item.attachmentId?
            ' data-media-item="'+esc(item.attachmentId)+'"':"")+">"+
            renderPhotoItem(item)+"</div>";
        }).join("");
      }
      if(variant==="film"){
        return items.map(function(item){
          return '<div class="fr"'+(item.attachmentId?
            ' data-media-item="'+esc(item.attachmentId)+'"':"")+">"+
            renderPhotoItem(item)+"</div>";
        }).join("");
      }
      var first=items[0]||{};
      return "<figure"+(first.attachmentId?
        ' data-media-item="'+esc(first.attachmentId)+'"':"")+">"+
        renderPhotoItem(first)+"<figcaption>"+
        esc(first.cap||"")+"</figcaption></figure>";
    },
    side:function(block){
      var pic='<div class="pic">'+renderPhotoItem(block)+"</div>";
      var text='<div class="txt">'+String(block.html||"")+"</div>";
      return block.reverse?text+pic:pic+text;
    },
    dialog:function(block){
      return hint(block.eyebrow)+'<div class="dialog">'+
        (block.lines||[]).map(function(line){
          if(line.beat)return '<div class="beat">'+esc(line.beat)+"</div>";
          return '<div class="line"><div class="who">'+esc(line.who||"")+
            '</div><div class="say">'+esc(line.say||"")+"</div></div>";
        }).join("")+"</div>";
    },
    reflect:function(block){
      return (block.title?'<div class="h">'+esc(block.title)+"</div>":"")+
        String(block.html||"")+
        (block.sig?'<span class="sig">'+esc(block.sig)+"</span>":"");
    },
    points:function(block){
      return hint(block.eyebrow)+'<div class="points">'+
        (block.items||[]).map(function(item,index){
          return '<div class="pt"><div class="n">0'+(index+1)+
            '</div><div class="t">'+esc(item)+"</div></div>";
        }).join("")+"</div>";
    },
    list:function(block){
      var variant=block.variant||"dot";
      var tag=variant==="num"?"ol":"ul";
      return hint(block.eyebrow)+"<"+tag+' class="list'+
        (variant==="dot"?"":" "+variant)+'">'+
        (block.items||[]).map(function(item){
          var value=typeof item==="string"?item:item&&item.t;
          var done=typeof item==="object"&&item&&item.done;
          return "<li"+(done?' class="done"':"")+">"+esc(value||"")+"</li>";
        }).join("")+"</"+tag+">";
    },
    timeline:function(block){
      var variant=block.variant||"dot";
      if(variant==="lane"){
        return hint(block.eyebrow)+'<div class="lane">'+
          (block.items||[]).map(function(item){
            return '<div class="stop"><div class="t">'+esc(item.t||"")+
              '</div><div class="d">'+esc(item.d||"")+"</div></div>";
          }).join("")+"</div>";
      }
      return hint(block.eyebrow)+'<div class="timeline'+
        (variant==="card"?" card":"")+'">'+
        (block.items||[]).map(function(item){
          return '<div class="tl"><div class="t">'+esc(item.t||"")+
            '</div><div class="d">'+esc(item.d||"")+
            (item.small?"<small>"+esc(item.small)+"</small>":"")+
            "</div></div>";
        }).join("")+"</div>";
    },
    vs:function(block){
      return hint(block.eyebrow)+'<div class="vs">'+
        '<div class="col"><div class="k">'+esc(block.a&&block.a.k||"")+
        '</div><div class="t">'+esc(block.a&&block.a.t||"")+"</div></div>"+
        '<div class="mid">→</div>'+
        '<div class="col"><div class="k">'+esc(block.b&&block.b.k||"")+
        '</div><div class="t">'+esc(block.b&&block.b.t||"")+"</div></div></div>";
    },
    bignum:function(block){
      return '<div class="n">'+esc(block.n||"")+
        (block.u?"<u>"+esc(block.u)+"</u>":"")+
        '</div><div class="l">'+esc(block.label||"")+"</div>";
    },
    relics:function(block){
      return hint(block.eyebrow)+'<div class="relics">'+
        (block.items||[]).map(function(item){
          return '<div class="r"><div class="ic">'+esc(item.emoji||"📦")+
            '</div><div class="bd"><div class="t">'+esc(item.t||"")+
            '</div><div class="d">'+esc(item.d||"")+"</div></div>"+
            '<div class="yr">'+esc(item.yr||"")+"</div></div>";
        }).join("")+"</div>";
    },
    route:function(block){
      var stops=Array.isArray(block.stops)?block.stops:[];
      if(stops.length<2)return "";
      return '<div class="hd"><b>'+esc(block.title||"路线")+
        "</b><span>"+esc(block.note||"")+"</span></div>"+
        routeSvg(stops)+'<div class="stops">'+
        stops.map(function(stop,index){
          return "<span>"+(index===0?"<b>"+esc(stop)+"</b>":esc(stop))+
            "</span>";
        }).join("")+"</div>";
    },
    vlog:function(block){
      var media=block.src
        ?'<video src="'+esc(block.src)+'" controls playsinline'+
          (block.poster?' poster="'+esc(block.poster)+'"':"")+"></video>"
        :'<div class="ph"><div class="play"></div><span>VLOG · '+
          esc(block.dur||"")+"</span></div>";
      return '<div class="player">'+media+'</div><div class="meta">'+
        '<span class="dur">'+esc(block.dur||"")+"</span>"+
        '<div class="ttl">'+esc(block.title||"")+
        (block.sub?'<div class="sub">'+esc(block.sub)+"</div>":"")+
        "</div></div>";
    },
    gear:function(block){
      return hint(block.eyebrow)+'<div class="gear">'+
        (block.items||[]).map(function(item){
          return '<div class="g'+(item.done?" done":"")+'"><div class="c"></div>'+
            '<div class="t">'+esc(item.t||"")+
            (item.note?"<em>"+esc(item.note)+"</em>":"")+"</div></div>";
        }).join("")+"</div>";
    },
    note:function(block){
      return (block.title?'<div class="h">'+esc(block.title)+"</div>":"")+
        "<p>"+esc(block.text||"")+"</p>";
    },
    fold:function(block){
      return '<details class="fold"><summary>'+esc(block.title||"Details")+
        '</summary><div class="body">'+String(block.html||"")+"</div></details>";
    },
    capsule:function(block){
      return (block.title?'<div class="h">'+esc(block.title)+"</div>":"")+
        String(block.html||"")+
        (block.to?'<span class="to">'+esc(block.to)+"</span>":"");
    },
    budget:function(block){
      return hint(block.eyebrow)+'<div class="budget">'+
        (block.items||[]).map(function(item){
          return '<div class="row"><span class="k">'+esc(item.k||"")+
            '</span><span class="v">'+esc(item.v||"")+"</span></div>";
        }).join("")+
        (block.total?'<div class="row total"><span class="k">'+
          esc(block.total.k||"")+'</span><span class="v">'+
          esc(block.total.v||"")+"</span></div>":"")+
        "</div>";
    },
    soundtrack:function(block){
      return hint(block.eyebrow)+'<div class="soundtrack">'+
        (block.items||[]).map(function(item,index){
          return '<div class="tr"><div class="n">0'+(index+1)+
            '</div><div class="t">'+esc(item.t||item.n||"")+
            (item.a?"<small>"+esc(item.a)+"</small>":"")+
            '</div><div class="d">'+esc(item.d||"")+"</div></div>";
        }).join("")+"</div>";
    },
    bilingual:function(block){
      return (block.items||[]).map(function(item){
        return '<div class="bi"><div class="en">'+esc(item.en||"")+
          '</div><div class="cn">'+esc(item.cn||"")+"</div></div>";
      }).join("");
    },
    mood:function(block){
      var total=Math.max(1,Number(block.scale)||7);
      var value=Math.max(0,Math.min(total,Number(block.value)||0));
      var bars=[];
      for(var index=0;index<total;index+=1){
        bars.push('<div class="b'+(index<value?" on":"")+
          '" style="height:'+(10+index*4)+'px"></div>');
      }
      return hint(block.eyebrow)+'<div class="mood">'+bars.join("")+
        '</div><div class="lab"><span>'+esc(block.label||"")+
        '</span><span class="val">'+value+"/"+total+"</span></div>";
    },
    weather:function(block){
      return (block.days||[]).map(function(item){
        return '<div class="d"><div class="k">'+esc(item.k||"")+
          '</div><div class="i">'+esc(item.i||"")+
          '</div><div class="t">'+esc(item.t||"")+"</div></div>";
      }).join("");
    },
    mappin:function(block){
      return '<div class="pin">⌖</div><div class="bd"><div class="t">'+
        esc(block.name||"")+'</div><div class="s">'+esc(block.sub||"")+
        '</div></div><div class="meta">'+esc(block.coord||"")+
        (block.dist?"<br>"+esc(block.dist):"")+"</div>";
    },
    divider:function(){
      return svgDivider();
    },
    sign:function(block){
      return '<div class="rule"></div><div class="name">'+
        esc(block.name||"")+'</div><div class="date">'+
        esc(block.date||"")+"</div>";
    },
    footer:function(){
      return '<div class="footer"><span class="brand">小樱随记</span></div>';
    }
  };

  var KINDS={
    hero:"hero",stats:"stats",toc:"toc",h2:"",prose:"prose",
    quote:"",photos:"photos",side:"side",dialog:"",reflect:"reflect",
    points:"",list:"",timeline:"",vs:"",bignum:"bignum",relics:"",
    route:"route",vlog:"vlog",gear:"",note:"note",capsule:"capsule",
    budget:"",soundtrack:"",bilingual:"bilingual",mood:"",weather:"weather",
    mappin:"mappin",divider:"",sign:"sign",footer:"footer"
  };

  function variants(block){
    if(block.type==="photos")return "photos "+(block.variant||"polaroid");
    if(block.type==="route")return "route";
    return KINDS[block.type]||"";
  }

  function renderArticle(article){
    var value=article||{meta:{},sections:[]};
    var meta=value.meta||{};
    var theme=value.theme||{};
    var sections=Array.isArray(value.sections)?value.sections:[];
    var html=[];
    sections.forEach(function(block,index){
      var draw=RENDER[block&&block.type];
      if(!draw)return;
      var inner=draw(block,meta,index);
      if(inner)html.push(section(block.type,variants(block),inner,index));
    });
    return '<div class="xy-littleh-page '+PAGE_CLASS+'" '+
      'data-fusion-v2-page="true" data-littleh-theme="light" '+
      'data-theme="'+esc(theme.mode||"light")+'" '+
      'data-accent="'+esc(theme.accent||"pink")+'">'+
      '<div class="wrap">'+html.join("")+"</div></div>";
  }

  function stripEditorOnly(source){
    var next=String(source||"");
    return next
      .replace(/<[^>]*\bdata-editor-placeholder\s*=\s*["']true["'][^>]*>[\s\S]*?<\/[^>]+>/gi,"")
      .replace(/<[^>]*\bdata-editor-placeholder\s*=\s*["']true["'][^>]*\/?>/gi,"");
  }

  function blankHtml(options){
    var meta=options||{};
    return renderArticle({
      theme:{mode:meta.theme||"light",accent:meta.accent||"pink"},
      meta:{
        date:meta.date||"",
        title:esc(meta.title||"").replace(/&lt;br\s*\/?&gt;/gi,"<br>"),
        titlePlaceholder:!meta.title,
        lead:meta.lead||"Short introduction",
        leadPlaceholder:!meta.lead,
        facts:meta.facts||[]
      },
      sections:[
        {type:"hero",variant:"stamp",stamp:{d:"",m:""}},
        {type:"prose",dropcap:true,
          html:'<p data-editor-placeholder="true">Start writing here, or paste your post.</p>'},
        {type:"divider"}
      ]
    });
  }

  function collectMedia(source){
    var items=[];
    String(source||"").replace(
      /<(img|video)\b[^>]*>/gi,
      function(tag,name){
        var id=attr(tag,"data-attachment-id")||attr(tag,"data-media-item");
        items.push({
          html:tag,
          attachmentId:id,
          cap:attr(tag,"alt")||"",
          emoji:name.toLowerCase()==="video"?"🎬":"📷"
        });
        return tag;
      }
    );
    return items;
  }

  function parseSource(sourceHtml){
    if(typeof DOMParser!=="function")return null;
    try{
      return new DOMParser().parseFromString(sourceHtml,"text/html");
    }catch(error){
      return null;
    }
  }

  function adapt(sourceHtml,options){
    var source=String(sourceHtml||"");
    var doc=parseSource(source);
    var settings=options||{};
    if(!doc)return renderArticle({
      meta:{
        date:settings.date||"",
        title:settings.title||"Untitled",
        lead:""
      },
      sections:[
        {type:"hero"},
        {type:"prose",html:"<p>"+esc(plain(source))+"</p>"},
        {type:"divider"}
      ]
    });
    var root=doc.querySelector("main.journal-document")||
      doc.querySelector(".xy-littleh-page .wrap")||doc.body;
    var titleNode=root.querySelector("h1");
    var title=plain(titleNode&&titleNode.textContent)||
      String(settings.title||"Untitled");
    if(titleNode)titleNode.remove();
    var paragraphs=[];
    var headings=[];
    var sections=[];
    var quoteCount=0;
    var prose=[];
    var leadText=String(settings.lead||"").trim();
    function flushProse(){
      if(!prose.length)return;
      sections.push({
        type:"prose",
        html:prose.join(""),
        dropcap:sections.filter(function(item){return item.type==="prose"}).length===0
      });
      prose=[];
    }
    var nodes=Array.prototype.slice.call(root.querySelectorAll(
      "h1,h2,h3,p,blockquote,ul,ol,details,hr"
    ));
    nodes.forEach(function(node){
      if(node.closest("header,footer,nav"))return;
      if(node.parentElement&&node.parentElement.closest(
        "blockquote,li,details"
      ))return;
      var tag=String(node.tagName||"").toLowerCase();
      if(tag==="h1")return;
      if(tag==="h2"||tag==="h3"){
        flushProse();
        var heading=plain(node.textContent);
        headings.push(heading);
        sections.push({type:"h2",num:"",title:heading});
        return;
      }
      if(tag==="p"){
        var text=plain(node.textContent);
        if(
          !text||
          /^20\d{2}[.\-/年]/.test(text)||
          /^~?Ma(?:\s|$)/.test(text)||
          /^小樱随记(?:\s|$)/.test(text)
        )return;
        paragraphs.push(text);
        if(!leadText){
          leadText=text;
        }else{
          prose.push(node.outerHTML);
        }
        return;
      }
      if(tag==="blockquote"){
        flushProse();
        if(quoteCount<2){
          sections.push({
            type:"quote",
            variant:"bar",
            text:esc(plain(node.textContent))
          });
          quoteCount+=1;
        }
        return;
      }
      if(tag==="ul"||tag==="ol"){
        flushProse();
        sections.push({
          type:"list",
          variant:tag==="ol"?"num":"dot",
          items:Array.prototype.map.call(
            node.querySelectorAll(":scope > li"),
            function(item){return plain(item.textContent)}
          ).filter(Boolean)
        });
        return;
      }
      if(tag==="details"){
        flushProse();
        sections.push({
          type:"fold",
          title:plain(node.querySelector("summary")&&
            node.querySelector("summary").textContent)||"Details",
          html:Array.prototype.map.call(node.children,function(child){
            return child.tagName.toLowerCase()==="summary"?"":child.outerHTML;
          }).join("")
        });
        return;
      }
      if(tag==="hr"){
        flushProse();
        sections.push({type:"divider"});
      }
    });
    flushProse();
    var media=collectMedia(source);
    if(media.length){
      var variant=media.length===1?"big":media.length===2?"grid":
        "film";
      sections.push({
        type:"photos",
        variant:variant,
        items:media.slice(0,12)
      });
    }
    var bodySections=[];
    if(headings.length>=2){
      bodySections.push({type:"toc",items:headings.slice(0,8)});
    }
    bodySections=bodySections.concat(sections);
    var facts=[];
    if(settings.weather)facts.push(settings.weather);
    if(settings.mood)facts.push(settings.mood);
    if(settings.place)facts.push(settings.place);
    if(settings.distance)facts.push(settings.distance);
    return renderArticle({
      theme:{
        mode:settings.themeMode||"light",
        accent:settings.accent||"pink"
      },
      meta:{
        date:settings.date||"",
        title:esc(title).replace(/&lt;br\s*\/?&gt;/gi,"<br>"),
        lead:leadText,
        sub:settings.sub||"",
        facts:facts,
        route:settings.route||[]
      },
      sections:[{type:"hero"}].concat(bodySections).concat([
        {type:"divider"}
      ])
    });
  }

  function pageCss(){
    return String(DATA.css||"")+
      "\n@scope (.xy-sakura-fusion-v2){"+
      ".prose p{margin-bottom:var(--xy-fusion-para-gap,.68em)}"+
      ".sec{margin-bottom:var(--gap,18px)}"+
      ".photos,.side,.vlog,.mappin{margin-bottom:var(--xy-fusion-media-gap,var(--gap,18px))}"+
      "}";
  }

  function guide(){
    return {
      id:"sakura-fusion-v2",
      label:"Sakura Fusion v2",
      family:"Sakura Fusion",
      bestFor:"long mixed diary, travel story and reflective posts that need the supplied 31-block fusion system",
      avoidWhen:"a short note only needs typography or a single image",
      density:"compact",
      warmth:"literary",
      elements:BLOCKS.map(function(block){
        return {
          id:block.type,
          useWhen:"use only when the post already supports this section type"
        };
      }),
      layoutRules:[
        "Preserve every fact, name, date, number, quotation and attachment.",
        "Use 18 to 28 real blocks for a long post; never pad with demo content.",
        "Use one or two dividers at most.",
        "Do not add a route, stats, budget or timeline without source evidence.",
        "Keep the supplied compact 20px body, 1.68 line height and 18px section rhythm."
      ]
    };
  }

  root.XiaoyingSakuraFusionV2=Object.freeze({
    id:"sakura-fusion-v2",
    label:"Sakura Fusion v2",
    pageCss:pageCss,
    blankHtml:blankHtml,
    adapt:adapt,
    render:function(article){return stripEditorOnly(renderArticle(article))},
    stripEditorOnly:stripEditorOnly,
    guide:guide,
    spec:function(){return String(DATA.spec||"")},
    blocks:function(){return BLOCKS.slice()}
  });
})(typeof window!=="undefined"?window:globalThis);
