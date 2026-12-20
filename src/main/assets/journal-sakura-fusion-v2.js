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
      '<svg viewBox="0 0 84 20" aria-hidden="true" '+
      'style="display:block;width:84px;height:20px">'+
      '<path d="M 12 10 C 8.03 8.83 7.03 6.77 10.33 4.53 L 12 6.49 L 13.67 4.53 C 16.97 6.77 15.97 8.83 12 10 Z" fill="var(--accent,#e7a4b7)"/>'+
      '<path d="M 12 10 C 9.11 12.83 7.08 12.83 5.44 9.91 L 10.51 9.2 Z" fill="var(--accent,#e7a4b7)"/>'+
      '<path d="M 12 10 C 12.29 13.66 11.03 15.19 7.74 15.22 L 10.51 9.2 Z" fill="var(--accent,#e7a4b7)"/>'+
      '<path d="M 12 10 C 14.89 12.83 14.89 14.86 12 16.53 L 13.49 9.2 Z" fill="var(--accent,#e7a4b7)"/>'+
      '<path d="M 12 10 C 12.29 6.34 13.81 5.1 16.95 6.21 L 13.49 9.2 Z" fill="var(--accent,#e7a4b7)"/>'+
      '<path d="M 42 10 C 38.03 8.83 37.03 6.77 40.33 4.53 L 42 6.49 L 43.67 4.53 C 46.97 6.77 45.97 8.83 42 10 Z" fill="var(--accent,#e7a4b7)" opacity="0.7"/>'+
      '<path d="M 42 10 C 39.11 12.83 37.08 12.83 35.44 9.91 L 40.51 9.2 Z" fill="var(--accent,#e7a4b7)" opacity="0.7"/>'+
      '<path d="M 42 10 C 42.29 13.66 41.03 15.19 37.74 15.22 L 40.51 9.2 Z" fill="var(--accent,#e7a4b7)" opacity="0.7"/>'+
      '<path d="M 42 10 C 44.89 12.83 44.89 14.86 42 16.53 L 43.49 9.2 Z" fill="var(--accent,#e7a4b7)" opacity="0.7"/>'+
      '<path d="M 42 10 C 42.29 6.34 43.81 5.1 46.95 6.21 L 43.49 9.2 Z" fill="var(--accent,#e7a4b7)" opacity="0.7"/>'+
      '<path d="M 72 10 C 68.03 8.83 67.03 6.77 70.33 4.53 L 72 6.49 L 73.67 4.53 C 76.97 6.77 75.97 8.83 72 10 Z" fill="var(--accent,#e7a4b7)" opacity="0.4"/>'+
      '<path d="M 72 10 C 69.11 12.83 67.08 12.83 65.44 9.91 L 70.51 9.2 Z" fill="var(--accent,#e7a4b7)" opacity="0.4"/>'+
      '<path d="M 72 10 C 72.29 13.66 71.03 15.19 67.74 15.22 L 70.51 9.2 Z" fill="var(--accent,#e7a4b7)" opacity="0.4"/>'+
      '<path d="M 72 10 C 74.89 12.83 74.89 14.86 72 16.53 L 73.49 9.2 Z" fill="var(--accent,#e7a4b7)" opacity="0.4"/>'+
      '<path d="M 72 10 C 72.29 6.34 73.81 5.1 76.95 6.21 L 73.49 9.2 Z" fill="var(--accent,#e7a4b7)" opacity="0.4"/>'+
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
      '<path d="'+path+'" fill="none" stroke="var(--accent,#e7a4b7)" '+
      'stroke-width="1.7" stroke-dasharray="5 4.5" opacity=".78"/>'+
      points.map(function(point,index){
        return '<circle cx="'+point[0].toFixed(1)+'" cy="'+point[1]+
          '" r="'+(index===0||index===points.length-1?"3.4":"2.6")+
          '" fill="var(--accent,#e7a4b7)" opacity="'+
          (index===0||index===points.length-1?"1":".7")+'"/>';
      }).join("")+"</svg>";
  }

  var STARTER_ARTICLE={
    theme:{mode:"light",accent:"pink"},
    meta:{
      date:"2026 · 10 · 11 — 10 · 16",
      title:"一路向西，<br>再回一趟家",
      lead:"六天，一千二百公里。",
      sub:"从成都的雨，骑到折多山以西的晴天，再拐进那条三年没走过的巷子。",
      facts:["阴，12℃","6 天 5 夜","1,240 km","3 台车"],
      route:["成都","雅安","康定","稻城","老家"]
    },
    sections:[
      {type:"hero",variant:"stamp",stamp:{d:"11",m:"OCT"}},
      {type:"stats",items:[
        {v:"6",u:"天",k:"DAYS"},
        {v:"1240",u:"km",k:"MILEAGE"},
        {v:"4298",u:"m",k:"MAX ALT"},
        {v:"3",u:"台",k:"RIDERS"}
      ]},
      {type:"toc",items:[
        "出城，雨没停",
        "折多山，4298 米",
        "箱子里的相册",
        "和妈的一段对话",
        "关于「留着」这件事",
        "写给一年后的自己"
      ]},
      {type:"h2",num:"DAY 01",title:"出城，雨没停"},
      {type:"prose",dropcap:true,html:
        "<p>出发那天成都下着雨。三环外一个加油站，三台车，三件雨衣，谁也没说话。雨点打在头盔镜片上，很快糊成一片，只能看见前面车尾灯的一团红。</p>"+
        "<p>骑长途的人都懂那种感觉：真正出发的那一刻，心里其实是空的。不是兴奋，是把自己交出去之后的安静。</p>"
      },
      {type:"photos",variant:"polaroid",items:[
        {emoji:"🌧",cap:"出发那天，成都下雨"},
        {emoji:"⛰",cap:"二郎山隧道出口",hand:"出来就亮了"},
        {emoji:"🍜",cap:"泸定的午饭"}
      ]},
      {type:"side",emoji:"📻",html:
        "<div>那台收音机是我爸的。红色的，旋钮松了，转起来有沙沙的声。我小时候每天晚上趴在他旁边听评书。</div>"+
        "<span class=\"cap\">红灯牌，具体哪年买的没人记得了</span>"
      },
      {type:"quote",variant:"big",text:"高原上最不缺的就是光。<br>缺的是能停下来，好好看一眼的时间。",from:"折多山垭口 · 10 月 12 日"},
      {type:"photos",variant:"film",items:[
        {emoji:"🛣"},
        {emoji:"⛰"},
        {emoji:"☁"},
        {emoji:"🌄"}
      ]},
      {type:"route",title:"本次路线",note:"6 DAYS",stops:["成都","雅安","康定","新都桥","稻城"]},
      {type:"h2",num:"DAY 03",title:"拐进那条巷子"},
      {type:"dialog",eyebrow:"对话 · 客厅",lines:[
        {who:"妈",say:"这些书你还看吗，不看卖废品吧，一毛八一斤。"},
        {who:"我",say:"先放着吧。"},
        {beat:"她没再说什么，蹲下去把书一本一本码整齐。"},
        {who:"妈",say:"你小时候一天能看一本，看到半夜，我还骂你。"},
        {who:"我",say:"那你现在还骂吗。"},
        {who:"妈",say:"……现在舍不得了。"}
      ]},
      {type:"reflect",title:"值得想一想",html:
        "<p>我一直以为「扔东西」是件干脆的事。不需要的就扔，腾出地方。但那天下午我蹲在储藏间，手里拿着一本 1999 年的旧课本，翻了二十分钟，最后还是放回了箱子里。</p>"+
        "<p>不是因为它有用。是因为它证明我曾经是那个会为了一本书看到半夜的人。</p>",
        sig:"四月十一日 · 储藏间"
      },
      {type:"points",eyebrow:"这次想明白的三件事",items:[
        "她问「你忙不忙」，其实是想让你回来。",
        "有些东西留着不是为了用，是为了记着自己是谁。",
        "要走的时候别急着走，多坐十分钟。"
      ]},
      {type:"list",variant:"dot",eyebrow:"这次回来注意到的变化",items:[
        "门口那棵梧桐被砍了，换成了一个小停车位。",
        "巷子口的小卖部变成了快递站，老板还是同一个人。",
        "妈把电视的音量调高了，说「现在听不清」。",
        "我的房间被改成了储物间，但床还在。"
      ]},
      {type:"timeline",variant:"dot",eyebrow:"四月十一日 · 一天",items:[
        {t:"11:20",d:"到县城，坐公交回去",small:"车上都是老人，我站在最后面"},
        {t:"12:40",d:"到家，妈在门口等",small:"那件枣红色的棉袄，还是我大三那年给她买的"},
        {t:"14:00",d:"收拾储藏间",small:"三个纸箱，一个相册袋，一台收音机"},
        {t:"17:30",d:"坐在门口晒太阳",small:"谁也没说话，妈在旁边择菜"},
        {t:"21:00",d:"在原来我的房间里睡",small:"床还在，只是四周堆满了东西"}
      ]},
      {type:"vs",eyebrow:"同一件事，隔了二十年",
        a:{k:"2003",t:"夏天晚上在院子里铺凉席，妈摇蒲扇，扇到我睡着。"},
        b:{k:"现在",t:"她开着空调，说「费电就费电吧，热得睡不着」。"}
      },
      {type:"bignum",n:"3",u:"年",label:"上一次回来，是二〇二三年的春节"},
      {type:"relics",eyebrow:"我带走了什么",items:[
        {emoji:"📻",t:"红灯牌收音机",d:"旋钮松了，插不了电，但我不想它被一毛八一斤卖掉。",yr:"约 1995"},
        {emoji:"📷",t:"相册第一册",d:"从出生到小学，塑料膜都发黏了，得重新装。",yr:"1992–2004"},
        {emoji:"📚",t:"那本 1999 年的课本",d:"扉页上有我写的「我要当科学家」，字很丑。",yr:"1999"}
      ]},
      {type:"budget",eyebrow:"这一趟花了多少",items:[
        {k:"加油 · 3 台车",v:"¥ 486"},
        {k:"住宿 · 5 晚",v:"¥ 640"},
        {k:"吃",v:"¥ 310"},
        {k:"门票 / 杂项",v:"¥ 96"}
      ],total:{k:"合计",v:"¥ 1,532"}},
      {type:"soundtrack",eyebrow:"路上循环的",items:[
        {t:"一路向北",a:"周杰伦",d:"4:32"},
        {t:"平凡之路",a:"朴树",d:"4:49"},
        {t:"Take Me Home",a:"John Denver",d:"3:09"}
      ]},
      {type:"vlog",title:"折多山垭口，4298 米的风",sub:"GoPro · 4K · 手持",dur:"06:24"},
      {type:"photos",variant:"grid",items:[
        {emoji:"🏔"},
        {emoji:"🛣"},
        {emoji:"☀"},
        {emoji:"🍜"},
        {emoji:"📷"}
      ]},
      {type:"photos",variant:"big",items:[
        {emoji:"🏔",cap:"风把云推过垭口的那一分钟"}
      ]},
      {type:"mappin",name:"折多山垭口",sub:"G318 · 四川省甘孜州",coord:"4298 m",dist:"距康定 32 km"},
      {type:"side",reverse:true,emoji:"🗺",html:
        "<div>地图上它只是 G318 的一个折点，真正到了这里才知道，路是往云里走的。</div>"+
        "<span class=\"cap\">山口的经幡被风吹得几乎没有停过</span>"
      },
      {type:"mood",eyebrow:"这六天的状态",scale:7,value:6,label:"累，但是清的"},
      {type:"weather",days:[
        {k:"DAY1",i:"🌧",t:"12°"},
        {k:"DAY2",i:"⛅",t:"9°"},
        {k:"DAY3",i:"☀",t:"16°"},
        {k:"DAY4",i:"☀",t:"18°"},
        {k:"DAY5",i:"🌤",t:"15°"}
      ]},
      {type:"bilingual",items:[
        {en:"The mountains do not care whether you arrive.",cn:"山不在乎你有没有到。"},
        {en:"But you will remember that you did.",cn:"但你会记得自己到过。"}
      ]},
      {type:"note",variant:"info",title:"路上记一笔",text:"高原反应不是玄学。前一天别熬夜，第一天别洗澡，到康定那晚我只喝热水就躺下了，第二天整个人是清的。"},
      {type:"note",variant:"warn",title:"下次注意",text:"折多山下午三点之后起雾，能见度不到 20 米。要么早上过，要么住山下等第二天。"},
      {type:"fold",title:"箱子底下还翻到的东西（点开）",html:
        "<p>一个铁皮饼干盒，里面是各种票据：粮票、布票、还有一张 1997 年的火车票，硬座，从县城到省城，票价 23 块。</p>"+
        "<p>妈说那是我爸第一次带我出远门。我不记得了，一点印象都没有。但她记得，她连票价都记得。</p>"
      },
      {type:"capsule",title:"写给一年后的自己",html:
        "<p>如果你现在还在忙，希望你看到这段字的时候，已经回去过一次了。</p>"+
        "<p>不用带什么，也不用说什么大道理。坐下来，吃一碗面，听她讲那些你听过很多遍的事。</p>",
        to:"—— 2026 年 4 月 11 日，于老家"
      },
      {type:"gear",eyebrow:"出发前打的勾",items:[
        {t:"骑行手套",note:"两副",done:true},
        {t:"雨衣",note:"分体式",done:true},
        {t:"保暖内层",done:true},
        {t:"补胎工具",done:true},
        {t:"高原药品",note:"红景天"},
        {t:"备用油壶",note:"2L"}
      ]},
      {type:"quote",variant:"verse",text:"我们都在等一个人，<br>等一个已经不会再回来的人。",from:"某首歌"},
      {type:"divider"}
    ]
  };

  function starterArticle(options){
    var settings=options||{};
    var article=JSON.parse(JSON.stringify(STARTER_ARTICLE));
    if(settings.theme)article.theme.mode=settings.theme;
    if(settings.accent)article.theme.accent=settings.accent;
    if(String(settings.date||"").trim()){
      article.meta.date=String(settings.date);
    }
    if(String(settings.title||"").trim()){
      article.meta.title=esc(String(settings.title));
    }
    return article;
  }

  var EDITORIAL_CSS=[
    '.xy-sakura-fusion-v2{',
    '--fs:calc(var(--reading-base-font-size,20px)*var(--reading-font-scale,1));',
    '--lh:var(--reading-line-height,1.68);',
    '--font-sans:var(--reading-font-family,"Xiaoying Sans","Noto Sans SC",sans-serif);',
    '--font-serif:var(--reading-font-family,"Xiaoying Sans","Noto Sans SC",sans-serif);',
    '--font-kai:var(--reading-font-family,"Xiaoying Sans","Noto Sans SC",sans-serif);',
    '--gap:max(10px,var(--paragraph-gap,10px));',
    '--pad-x:12px;--pad-top:8px;--pad-bottom:8px;--max:100%;',
    'background:transparent;color:inherit;border-radius:0;',
    'font-family:var(--reading-font-family,"Xiaoying Sans","Noto Sans SC",sans-serif);',
    'line-height:var(--lh)',
    '}',
    '@scope (.xy-sakura-fusion-v2){',
    '.wrap{max-width:100%;padding:var(--pad-top) var(--pad-x) var(--pad-bottom)}',
    '.sec{margin:0 0 var(--gap)}',
    '.sec:last-child{margin-bottom:0}',
    '.sec:empty{display:none}',
    '.hero{padding:0 0 7px;border-bottom:0;margin-bottom:calc(var(--gap) + 2px)}',
    '.hero .date{display:inline-flex;align-items:center;min-height:19px;padding:0 7px;border-radius:999px;background:var(--accent-soft);font-family:var(--font-sans);font-size:10px;line-height:1;letter-spacing:.05em;color:var(--accent);margin:0 0 7px}',
    '.hero h1{font-family:var(--font-sans);font-size:26px;line-height:1.18;font-weight:700;letter-spacing:-.02em;margin:0 0 7px;max-width:calc(100% - 58px)}',
    '.hero .lead{font-family:var(--font-sans);font-size:1em;line-height:var(--lh);color:var(--ink);margin:0 0 4px}',
    '.hero .sub{font-family:var(--font-sans);font-size:.78em;line-height:1.52;color:var(--ink2);margin:0 0 4px;max-width:34em}',
    '.hero .facts{display:flex;gap:4px;flex-wrap:wrap;margin-top:7px;font-size:10px;letter-spacing:0}',
    '.hero .facts span{padding:2px 7px;border:0;border-radius:999px;background:var(--panel);color:var(--ink2);font-family:var(--font-sans)}',
    '.hero .route{font-family:var(--font-sans);font-size:11px;gap:5px;margin-top:6px;color:var(--ink3)}',
    '.hero .stamp{width:46px;height:46px;top:2px;right:4px;background:var(--accent-soft);border:1px solid var(--accent);opacity:.9;transform:rotate(-4deg)}',
    '.hero .stamp .d{font-family:var(--font-sans);font-size:16px}',
    '.hero .stamp .m{font-size:7px;letter-spacing:.1em}',
    '.sec.stats{display:grid;grid-template-columns:repeat(4,minmax(0,1fr));gap:4px;background:transparent;border:0;border-radius:0;overflow:visible}',
    '.stats .t{padding:7px 4px 6px;border:0;border-radius:8px;background:var(--accent-soft)}',
    '.stats .t:nth-child(even){background:var(--panel)}',
    '.stats .v{font-family:var(--font-sans);font-size:16px;line-height:1.1;color:var(--accent);font-weight:700}',
    '.stats .k{font-family:var(--font-sans);font-size:8.5px;letter-spacing:.04em;color:var(--ink3);margin-top:2px}',
    '.toc{background:transparent;border:0;border-radius:0;padding:0}',
    '.toc .h{font-family:var(--font-sans);font-size:9.5px;letter-spacing:.08em;color:var(--ink3);margin-bottom:4px}',
    '.toc ol{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:1px 10px}',
    '.toc li{font-family:var(--font-sans);font-size:10.5px;line-height:1.55;color:var(--ink2);gap:5px}',
    '.toc li:before{min-width:15px;font-size:9px;color:var(--accent);opacity:.8}',
    '.toc a{color:inherit}',
    '.sec[data-fusion-v2-block="h2"]{margin-top:calc(var(--gap) + 4px);padding:1px 0 1px 9px;border-left:3px solid var(--accent)}',
    '.h2{display:flex;align-items:baseline;gap:7px;font-family:var(--font-sans);font-size:21px;line-height:1.28;font-weight:700;letter-spacing:-.015em;margin:0}',
    '.h2 .num{display:inline-flex;align-items:center;min-height:18px;padding:0 5px;border-radius:4px;background:var(--accent-soft);font-family:var(--font-sans);font-size:9px;letter-spacing:.06em;color:var(--accent);margin:0}',
    '.prose,.side .txt{font-family:var(--font-sans);font-size:var(--fs);line-height:var(--lh);color:var(--ink)}',
    '.prose p{margin:0 0 var(--paragraph-gap,10px)}',
    '.prose p:last-child{margin-bottom:0}',
    '.prose.drop > p:first-of-type:first-letter{float:left;font-family:var(--font-sans);font-size:2.7em;line-height:.86;padding:.06em .1em 0 0;color:var(--accent);font-weight:700}',
    '.photos{margin-top:2px}',
    '.photos::before{display:none}',
    '.photos.polaroid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:7px;align-items:start;padding:4px 5px 2px}',
    '.polaroid figure{width:100%;max-width:none;margin:0;padding:5px 5px 18px;background:#fff;border-radius:2px;box-shadow:0 2px 7px rgba(50,35,40,.14);transform:rotate(-.8deg)}',
    '.polaroid figure:nth-child(2){transform:rotate(1deg) translateY(3px)}',
    '.polaroid figure:nth-child(3){transform:rotate(-.4deg)}',
    '.polaroid .ph,.polaroid img{width:100%;height:auto;aspect-ratio:1/1;object-fit:cover;border-radius:1px}',
    '.polaroid .ph{display:grid;place-items:center;background:var(--accent-soft);color:var(--accent);font-size:22px}',
    '.polaroid .hand{top:-13px;right:-2px;max-width:78px;font-family:var(--font-kai);font-size:9px;line-height:1.2;color:var(--accent);background:rgba(255,250,247,.84);padding:1px 3px;border-radius:3px;transform:rotate(3deg)}',
    '.polaroid .cap{font-family:var(--font-sans);font-size:8px;line-height:1.25;margin-top:4px;color:#6f6460}',
    '.photos.grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:4px}',
    '.photos.grid .cell{position:relative;padding-top:0;aspect-ratio:1/1;border-radius:6px;overflow:hidden;background:var(--accent-soft)}',
    '.photos.grid .cell:first-child{grid-column:span 2;grid-row:span 2;aspect-ratio:auto}',
    '.photos.grid .cell:first-child .ph{font-size:28px}',
    '.photos.grid .cell:nth-child(4){grid-column:span 2;aspect-ratio:auto}',
    '.photos.film{gap:4px;padding:6px;background:#211a1e;border-radius:9px}',
    '.photos.film .fr{flex:0 0 104px;width:104px;height:92px;border-radius:2px;background:var(--accent-soft);font-size:20px}',
    '.photos.film img{height:100%;width:100%;object-fit:cover}',
    '.photos.big figure{margin:0;border-radius:10px;overflow:hidden;background:var(--accent-soft)}',
    '.photos.big .ph,.photos.big img{height:clamp(150px,42vw,220px);width:100%;object-fit:cover}',
    '.photos.big .ph{font-size:28px}',
    '.photos.big figcaption{padding:6px 10px;font-family:var(--font-sans);font-size:9.5px;color:var(--ink3);background:var(--panel)}',
    '.side{display:grid;grid-template-columns:92px minmax(0,1fr);gap:9px;align-items:center;padding:7px;border-radius:10px;background:var(--panel)}',
    '.side.rev{grid-template-columns:minmax(0,1fr) 92px}',
    '.side .pic{min-height:84px;border-radius:8px;overflow:hidden;background:var(--accent-soft);color:var(--accent);display:grid;place-items:center;font-size:24px}',
    '.side .pic img{width:100%;height:100%;object-fit:cover}',
    '.side .txt{font-family:var(--font-sans);font-size:var(--fs);line-height:var(--lh)}',
    '.side .txt .cap{display:block;font-family:var(--font-sans);font-size:10px;line-height:1.4;color:var(--ink3);margin-top:3px}',
    '.quote{margin:0;font-family:var(--font-sans)}',
    '.quote.big,.quote:not(.bar):not(.verse){padding:10px 12px 10px 44px;border-radius:11px;background:var(--accent-soft);font-size:1.02em;line-height:1.55;font-style:normal;color:var(--ink)}',
    '.quote.big:before,.quote:not(.bar):not(.verse):before{left:10px;top:3px;font-size:44px;line-height:1;color:var(--accent);opacity:.36}',
    '.quote.big .from,.quote:not(.bar):not(.verse) .from{display:block;margin-top:5px;font-size:.62em;font-family:var(--font-sans);color:var(--ink3)}',
    '.quote.bar{padding:7px 10px 7px 12px;border-left:3px solid var(--accent);border-radius:0 9px 9px 0;background:var(--panel);font-size:.94em;line-height:1.55;font-style:normal}',
    '.quote.verse{padding:10px 4px;text-align:center;font-size:.92em;line-height:1.7;letter-spacing:.02em;font-style:normal;background:transparent}',
    '.quote.verse .src{font-size:.7em;margin-top:5px}',
    '.dialog{gap:5px}',
    '.dialog .line{display:grid;grid-template-columns:34px minmax(0,1fr);gap:6px;align-items:start}',
    '.dialog .who{width:auto;text-align:right;font-family:var(--font-sans);font-size:10px;line-height:1.3;color:var(--accent);font-weight:700;padding-top:6px}',
    '.dialog .say{border-left:0;padding:6px 9px;border-radius:4px 10px 10px 10px;background:var(--panel);font-family:var(--font-sans);font-size:.92em;line-height:1.55}',
    '.dialog .line:nth-child(even) .say{background:var(--accent-soft);border-radius:10px 4px 10px 10px}',
    '.dialog .beat{font-family:var(--font-sans);font-size:.72em;line-height:1.5;color:var(--ink3);padding:0 0 0 40px;font-style:normal}',
    '.reflect{border:0;border-left:3px solid var(--accent);border-radius:0 10px 10px 0;background:var(--panel);padding:10px 12px}',
    '.reflect .h{font-family:var(--font-sans);font-size:10px;letter-spacing:.05em;text-transform:none;color:var(--accent);margin-bottom:5px}',
    '.reflect p{font-family:var(--font-sans);font-size:.94em;line-height:var(--lh);margin:0 0 var(--paragraph-gap,10px)}',
    '.reflect .sig{font-family:var(--font-sans);font-size:10px;margin-top:5px}',
    '.points{display:grid;gap:0;border-radius:10px;overflow:hidden;background:var(--panel)}',
    '.points .pt{display:grid;grid-template-columns:28px minmax(0,1fr);gap:7px;padding:8px 10px;border:0;border-bottom:1px solid var(--line);border-radius:0;background:transparent}',
    '.points .pt:last-child{border-bottom:0}',
    '.points .pt:nth-child(2){background:var(--accent-soft)}',
    '.points .pt .n{font-family:var(--font-sans);font-size:13px;letter-spacing:0;color:var(--accent);margin:0;line-height:1.4}',
    '.points .pt .t{font-family:var(--font-sans);font-size:.92em;line-height:1.55}',
    '.list li{padding:5px 0 5px 16px;font-family:var(--font-sans);font-size:.9em;line-height:1.55}',
    '.list li:before{top:12px;width:4px;height:4px}',
    '.list.num li{padding-left:24px}',
    '.list.num li:before{top:4px}',
    '.timeline{padding-left:18px}',
    '.timeline:before{left:3px;width:1px}',
    '.timeline .tl{padding-bottom:8px}',
    '.timeline .tl:before{left:-18px;top:4px;width:7px;height:7px}',
    '.timeline .t{font-family:var(--font-sans);font-size:10.5px;letter-spacing:.04em}',
    '.timeline .d{font-family:var(--font-sans);font-size:.9em;line-height:1.5}',
    '.vs{grid-template-columns:minmax(0,1fr) 18px minmax(0,1fr);gap:0}',
    '.vs .col{padding:9px 10px;border:0;border-radius:9px;background:var(--panel)}',
    '.vs .col:nth-child(3){background:var(--accent-soft)}',
    '.vs .mid{font-size:11px;color:var(--accent);opacity:.7}',
    '.bignum{display:grid;grid-template-columns:auto minmax(0,1fr);align-items:end;gap:8px;text-align:left;padding:9px 11px;border-radius:10px;background:var(--accent-soft)}',
    '.bignum .n{font-family:var(--font-sans);font-size:clamp(34px,10vw,42px);line-height:.95;letter-spacing:-.03em;color:var(--accent)}',
    '.bignum .n u{font-size:12px;margin-left:2px}',
    '.bignum .l{font-family:var(--font-sans);font-size:.78em;line-height:1.45;letter-spacing:0;margin:0 0 2px;color:var(--ink2)}',
    '.relics .r{gap:9px;padding:7px 0}',
    '.relics .ic{width:28px;height:28px;border-radius:7px;border:0;background:var(--accent-soft);font-size:14px}',
    '.relics .bd .t{font-family:var(--font-sans);font-size:.9em;line-height:1.45}',
    '.relics .bd .d{font-size:.7em;line-height:1.5}',
    '.relics .yr{font-family:var(--font-sans);font-size:9px}',
    '.route{background:var(--panel);border:0;border-radius:11px;padding:10px 11px 8px}',
    '.route .hd b{font-family:var(--font-sans);font-size:12px}',
    '.route .hd span{font-size:9px}',
    '.route svg{max-height:64px}',
    '.route .stops{font-family:var(--font-sans);font-size:9.5px;margin-top:3px}',
    '.budget{border:1px dashed var(--line);border-radius:7px;background:var(--panel);transform:rotate(-.2deg)}',
    '.budget .row{padding:5px 10px;font-family:var(--font-sans);font-size:.78em}',
    '.budget .row.total{background:var(--accent-soft)}',
    '.soundtrack .tr{padding:6px 0;gap:8px}',
    '.soundtrack .tr .n{width:16px;font-size:10px}',
    '.soundtrack .tr .t{font-family:var(--font-sans);font-size:.86em}',
    '.soundtrack .tr .d{font-size:10px}',
    '.vlog{border:0;border-radius:11px;background:var(--panel)}',
    '.vlog .meta{padding:7px 10px}',
    '.vlog .meta .ttl{font-family:var(--font-sans);font-size:.82em}',
    '.mappin{border:0;border-radius:11px;background:var(--accent-soft);padding:8px 10px}',
    '.mappin .pin{width:27px;height:27px}',
    '.mappin .bd .t{font-family:var(--font-sans);font-size:.9em}',
    '.mappin .meta{font-size:9.5px}',
    '.mood .lab{font-family:var(--font-sans);font-size:9.5px}',
    '.mood .val{font-size:11px}',
    '.weather{gap:3px;background:transparent;border:0;border-radius:0}',
    '.weather .d{border-radius:8px;background:var(--panel);padding:6px 3px}',
    '.weather .d:nth-child(even){background:var(--accent-soft)}',
    '.weather .d .k{font-size:8.5px}',
    '.weather .d .i{font-size:16px}',
    '.weather .d .t{font-family:var(--font-sans);font-size:10px}',
    '.bilingual .bi{padding-left:10px;border-left:2px solid var(--accent)}',
    '.bilingual .bi .en{font-family:var(--font-sans);font-size:.92em;line-height:1.55;font-style:normal}',
    '.bilingual .bi .cn{font-size:.74em;line-height:1.5}',
    '.note{border:0;border-left:3px solid var(--accent);border-radius:0 9px 9px 0;padding:9px 11px}',
    '.note .h{font-family:var(--font-sans);font-size:10.5px;margin-bottom:3px}',
    '.note p{font-family:var(--font-sans);font-size:.86em;line-height:1.55}',
    '.fold{border:1px solid var(--line);border-radius:9px;padding:8px 10px;background:var(--panel)}',
    '.fold summary{font-family:var(--font-sans);font-size:.84em;line-height:1.4}',
    '.fold .body{font-size:.8em;line-height:1.55;margin-top:6px;padding-top:6px}',
    '.capsule{border:1px dashed var(--accent);border-radius:11px;background:var(--accent-soft);padding:10px 12px}',
    '.capsule .h{font-family:var(--font-sans);font-size:10px;letter-spacing:.04em;margin-bottom:5px}',
    '.capsule p{font-family:var(--font-sans);font-size:.88em;line-height:1.6}',
    '.capsule .to{font-family:var(--font-sans);font-size:11px;margin-top:6px}',
    '.gear{grid-template-columns:repeat(2,minmax(0,1fr));gap:3px 12px}',
    '.gear .g{padding:4px 0;font-family:var(--font-sans);font-size:.82em;line-height:1.45}',
    '.gear .g .c{width:13px;height:13px;border-radius:3px}',
    '.sec[data-fusion-v2-block="divider"]{padding:2px 0 0;margin-top:calc(var(--gap) + 1px);margin-bottom:0}',
    '.divider{padding:0}',
    '.divider .ic{opacity:.9}',
    '@media(max-width:360px){',
    '.hero h1{font-size:24px}',
    '.polaroid .cap{font-size:7.5px}',
    '}',
    '}'
  ].join("\n");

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
      var media={
        src:block.src||"",
        alt:block.alt||"",
        emoji:block.emoji||"📷",
        attachmentId:block.attachmentId||""
      };
      var pic='<div class="pic">'+renderPhotoItem(media)+"</div>";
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
    if(block.type==="prose"){
      return "prose"+(block.dropcap?" drop":"")+(block.columns?" cols":"");
    }
    if(block.type==="side")return "side"+(block.reverse?" rev":"");
    if(block.type==="note")return "note"+(block.variant==="warn"?" warn":"");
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
    return stripEditorOnly(renderArticle(starterArticle(options||{})));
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

  function sourceHasContent(doc,source){
    if(doc&&doc.body){
      var probe=doc.cloneNode(true);
      Array.prototype.slice.call(
        probe.querySelectorAll(
          '[data-editor-placeholder="true"],[data-editor-only="true"]'
        )
      ).forEach(function(node){node.remove()});
      if(plain(probe.body.textContent))return true;
      return !!probe.querySelector("img,video,audio,table,figure,hr");
    }
    var cleaned=stripEditorOnly(source);
    return !!plain(cleaned)||/<(?:img|video|figure|hr)\b/i.test(cleaned);
  }

  function existingV2Html(doc,source,settings){
    var root=doc&&doc.querySelector('[data-fusion-v2-page="true"]');
    if(root){
      var clone=root.cloneNode(true);
      var classes=String(clone.className||"").split(/\s+/).filter(Boolean);
      ["xy-littleh-page",PAGE_CLASS].forEach(function(name){
        if(classes.indexOf(name)<0)classes.push(name);
      });
      clone.className=classes.join(" ");
      clone.setAttribute("data-fusion-v2-page","true");
      clone.setAttribute("data-littleh-theme","light");
      if(settings.theme)clone.setAttribute("data-theme",settings.theme);
      if(settings.accent)clone.setAttribute("data-accent",settings.accent);
      return stripEditorOnly(clone.outerHTML);
    }
    if(!doc&&/\bdata-fusion-v2-page\s*=\s*["']true["']/i.test(source)){
      return stripEditorOnly(source);
    }
    return "";
  }

  function adapt(sourceHtml,options){
    var source=String(sourceHtml||"");
    var settings=options||{};
    var doc=parseSource(source);
    var kept=existingV2Html(doc,source,settings);
    if(kept)return kept;
    if(!sourceHasContent(doc,source))return blankHtml(settings);
    if(!doc)return renderArticle({
      theme:{
        mode:settings.themeMode||"light",
        accent:settings.accent||"pink"
      },
      meta:{
        date:settings.date||"",
        title:esc(settings.title||"Untitled"),
        lead:""
      },
      sections:[
        {type:"hero"},
        {type:"prose",dropcap:true,
          html:"<p>"+esc(plain(source))+"</p>"},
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
      if(
        (tag==="ul"||tag==="ol")&&
        String(node.getAttribute("data-component-role")||"")==="contents"
      ){
        return;
      }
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
    return String(DATA.css||"")+"\n"+EDITORIAL_CSS;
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
        "The blank template is a rich 31-type showcase; keep only the sections the user wants and subtract the rest.",
        "When adapting a real post, use its own content and never import the showcase story.",
        "Use the app's reading font, current font size, line height and paragraph gap so the page matches the rest of the journal.",
        "End with the original three-blossom divider centered at the bottom; no signature or footer, only compact padding after it.",
        "Vary adjacent layouts: use quote bands, media strips/collages, inset notes, receipts, bubbles and timelines instead of repeating one vertical card pattern.",
        "Use 18 to 28 real blocks for a long post; never pad with demo content.",
        "Use one or two dividers at most.",
        "Do not add a route, stats, budget or timeline without source evidence."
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
