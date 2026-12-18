(function(global){
  "use strict";

  var PREF_KEY="xiaoying-ui-language";
  var ONBOARD_KEY="xiaoying-public-onboarding-v1";
  var CATALOG={
    "小樱随记":{zh:"小樱随记",en:"Xiaoying Journal"},
    "Notes, moments, and memories":{zh:"记录日常、片段与回忆",en:"Notes, moments, and memories"},
    "Mood check-in":{zh:"记录心情",en:"Mood check-in"},
    "Mood":{zh:"心情",en:"Mood"},
    "Write":{zh:"写",en:"Write"},
    "Settings":{zh:"设置",en:"Settings"},
    "Calendar":{zh:"日历",en:"Calendar"},
    "Capture":{zh:"采集",en:"Capture"},
    "AI Chats":{zh:"AI 对话",en:"AI Chats"},
    "Unfinished":{zh:"未完成",en:"Unfinished"},
    "Search":{zh:"搜索",en:"Search"},
    "Photos":{zh:"照片",en:"Photos"},
    "Audio":{zh:"语音",en:"Audio"},
    "Map":{zh:"地图",en:"Map"},
    "Files":{zh:"文件",en:"Files"},
    "Media":{zh:"媒体",en:"Media"},
    "More":{zh:"更多",en:"More"},
    "Favorite":{zh:"收藏",en:"Favorite"},
    "Select":{zh:"选择",en:"Select"},
    "Edit":{zh:"编辑",en:"Edit"},
    "Favorites":{zh:"收藏",en:"Favorites"},
    "Pinned":{zh:"置顶",en:"Pinned"},
    "All":{zh:"全部",en:"All"},
    "Cancel":{zh:"取消",en:"Cancel"},
    "Save":{zh:"保存",en:"Save"},
    "Apply":{zh:"应用",en:"Apply"},
    "Delete":{zh:"删除",en:"Delete"},
    "Undo":{zh:"撤销",en:"Undo"},
    "Open":{zh:"打开",en:"Open"},
    "Close":{zh:"关闭",en:"Close"},
    "Done":{zh:"完成",en:"Done"},
    "Send":{zh:"发送",en:"Send"},
    "Preview":{zh:"预览",en:"Preview"},
    "Clear":{zh:"清除",en:"Clear"},
    "Start":{zh:"启动",en:"Start"},
    "Test":{zh:"测试",en:"Test"},
    "Prepare":{zh:"准备",en:"Prepare"},

    "Xiaoying Settings":{zh:"小樱设置",en:"Xiaoying Settings"},
    "Close settings":{zh:"关闭设置",en:"Close settings"},
    "Appearance":{zh:"外观",en:"Appearance"},
    "System":{zh:"跟随系统",en:"System"},
    "Light":{zh:"浅色",en:"Light"},
    "Dark":{zh:"深色",en:"Dark"},
    "Language":{zh:"语言",en:"Language"},
    "Follow system":{zh:"跟随系统",en:"Follow system"},
    "简体中文":{zh:"简体中文",en:"简体中文"},
    "English":{zh:"English",en:"English"},
    "Accent":{zh:"强调色",en:"Accent"},
    "Sakura":{zh:"樱花",en:"Sakura"},
    "Sage":{zh:"鼠尾草",en:"Sage"},
    "Sky":{zh:"天空",en:"Sky"},
    "Amber":{zh:"琥珀",en:"Amber"},
    "Graphite":{zh:"石墨",en:"Graphite"},
    "Font":{zh:"字体",en:"Font"},
    "Reading font size":{zh:"阅读字号",en:"Reading font size"},
    "Body font":{zh:"正文字体",en:"Body font"},
    "Serif":{zh:"衬线",en:"Serif"},
    "Round":{zh:"圆体",en:"Round"},
    "Line height":{zh:"行高",en:"Line height"},
    "Paragraph gap":{zh:"段间距",en:"Paragraph gap"},
    "Paragraph spacing":{zh:"段落间距",en:"Paragraph spacing"},
    "Cards":{zh:"卡片",en:"Cards"},
    "Comfortable":{zh:"舒适",en:"Comfortable"},
    "Compact":{zh:"紧凑",en:"Compact"},
    "Reading type":{zh:"阅读排版",en:"Reading type"},
    "Natural images":{zh:"自然比例图片",en:"Natural images"},
    "Uniform images":{zh:"统一比例图片",en:"Uniform images"},
    "Post card style":{zh:"帖子卡片样式",en:"Post card style"},
    "Flow":{zh:"流动",en:"Flow"},
    "Paper":{zh:"纸张",en:"Paper"},
    "Minimal":{zh:"极简",en:"Minimal"},
    "Journal":{zh:"手账",en:"Journal"},
    "Magazine":{zh:"杂志",en:"Magazine"},
    "Heading contents":{zh:"标题目录",en:"Heading contents"},
    "Remember reading position":{zh:"记住阅读位置",en:"Remember reading position"},
    "Reset appearance":{zh:"重置外观",en:"Reset appearance"},
    "Undo reset":{zh:"撤销重置",en:"Undo reset"},
    "Privacy":{zh:"隐私",en:"Privacy"},
    "Hide in background":{zh:"切到后台时隐藏内容",en:"Hide in background"},
    "Block screenshots":{zh:"阻止截图",en:"Block screenshots"},
    "App lock":{zh:"应用锁",en:"App lock"},
    "Passcode lock":{zh:"密码锁",en:"Passcode lock"},
    "Off":{zh:"关闭",en:"Off"},
    "Enabled":{zh:"已启用",en:"Enabled"},
    "Require a passcode":{zh:"需要密码",en:"Require a passcode"},
    "Set passcode":{zh:"设置密码",en:"Set passcode"},
    "Lock now":{zh:"立即锁定",en:"Lock now"},
    "4–8 digit passcode":{zh:"4–8 位数字密码",en:"4–8 digit passcode"},
    "Repeat passcode":{zh:"再次输入密码",en:"Repeat passcode"},
    "Save passcode":{zh:"保存密码",en:"Save passcode"},
    "The passcode is checked on this phone using a salted hash. Forgetting it cannot be recovered from a server.":{zh:"密码只在本机用加盐哈希校验，忘记后无法从服务器找回。",en:"The passcode is checked on this phone using a salted hash. Forgetting it cannot be recovered from a server."},
    "Device compatibility":{zh:"设备兼容性",en:"Device compatibility"},
    "Device":{zh:"设备",en:"Device"},
    "System WebView":{zh:"系统 WebView",en:"System WebView"},
    "Background tasks":{zh:"后台任务",en:"Background tasks"},
    "Checking…":{zh:"检查中…",en:"Checking…"},
    "Unrestricted":{zh:"不受限制",en:"Unrestricted"},
    "System optimized":{zh:"系统优化",en:"System optimized"},
    "Battery settings":{zh:"电池设置",en:"Battery settings"},
    "App settings":{zh:"应用设置",en:"App settings"},
    "Update recommended":{zh:"建议更新",en:"Update recommended"},
    "Background restrictions may delay sync and scheduled tasks. Local notes and media still work offline.":{zh:"后台限制可能延迟同步和定时任务，但本地笔记与媒体仍可离线使用。",en:"Background restrictions may delay sync and scheduled tasks. Local notes and media still work offline."},
    "Update the system WebView for full visual effects. Notes and SVG still work without it.":{zh:"更新系统 WebView 可获得完整视觉效果；笔记和 SVG 在旧版本中仍可使用。",en:"Update the system WebView for full visual effects. Notes and SVG still work without it."},
    "Allow Autostart and set Battery saver to No restrictions if scheduled sync is delayed.":{zh:"如果定时同步延迟，请在小米系统中允许自启动，并把省电策略设为“无限制”。",en:"Allow Autostart and set Battery saver to No restrictions if scheduled sync is delayed."},
    "Allow background activity and Auto launch if scheduled sync is delayed.":{zh:"如果定时同步延迟，请在 OPPO/一加/realme 系统中允许后台活动与自动启动。",en:"Allow background activity and Auto launch if scheduled sync is delayed."},
    "If scheduled tasks are delayed, allow manual app launch and background activity in system settings.":{zh:"如果定时任务延迟，请在华为/荣耀系统设置中允许手动管理启动和后台活动。",en:"If scheduled tasks are delayed, allow manual app launch and background activity in system settings."},
    "If scheduled sync is delayed, set Battery to Unrestricted.":{zh:"如果定时同步延迟，请把电池策略设为“不受限制”。",en:"If scheduled sync is delayed, set Battery to Unrestricted."},

    "Devices & sync":{zh:"设备与同步",en:"Devices & sync"},
    "This phone":{zh:"这台手机",en:"This phone"},
    "Preparing device identity…":{zh:"正在准备设备身份…",en:"Preparing device identity…"},
    "Create pairing code":{zh:"创建配对码",en:"Create pairing code"},
    "One-time pairing invite":{zh:"一次性配对邀请",en:"One-time pairing invite"},
    "Copy invite":{zh:"复制邀请",en:"Copy invite"},
    "Share invite":{zh:"分享邀请",en:"Share invite"},
    "Pairing invite from the other phone":{zh:"来自另一台手机的一次性邀请",en:"Pairing invite from the other phone"},
    "Six-digit pairing code":{zh:"六位配对码",en:"Six-digit pairing code"},
    "Pair device":{zh:"配对新设备",en:"Pair device"},
    "Apply with both versions":{zh:"保留双方版本并应用",en:"Apply with both versions"},
    "Cancel sync":{zh:"取消同步",en:"Cancel sync"},
    "A one-time listener runs only for the active two-minute pairing code. Background sync stays off until a verified device exists.":{zh:"一次性监听只在两分钟配对码有效期内运行；验证设备前不会后台同步。",en:"A one-time listener runs only for the active two-minute pairing code. Background sync stays off until a verified device exists."},
    "MCP access":{zh:"MCP 访问",en:"MCP access"},
    "Read only":{zh:"只读",en:"Read only"},
    "Enable":{zh:"启用",en:"Enable"},
    "Disable":{zh:"停用",en:"Disable"},
    "Copy endpoint":{zh:"复制端点",en:"Copy endpoint"},
    "Copy token":{zh:"复制令牌",en:"Copy token"},
    "New token":{zh:"新令牌",en:"New token"},
    "MCP client name":{zh:"MCP 客户端名称",en:"MCP client name"},
    "Client name, e.g. Codex":{zh:"客户端名称，例如 Codex",en:"Client name, e.g. Codex"},
    "New client":{zh:"新客户端",en:"New client"},
    "Pair":{zh:"配对",en:"Pair"},
    "MCP client presets":{zh:"MCP 客户端预设",en:"MCP client presets"},
    "Agent drafts":{zh:"Agent 草稿",en:"Agent drafts"},
    "Draft only":{zh:"仅草稿",en:"Draft only"},
    "Recent access":{zh:"最近访问",en:"Recent access"},
    "Last 20":{zh:"最近 20 条",en:"Last 20"},
    "Phone service":{zh:"手机服务",en:"Phone service"},
    "Checking":{zh:"检查中",en:"Checking"},
    "Port 8789":{zh:"端口 8789",en:"Port 8789"},
    "Copy address":{zh:"复制地址",en:"Copy address"},
    "Windows sync · optional":{zh:"Windows 同步 · 可选",en:"Windows sync · optional"},
    "Desktop pairing invite":{zh:"桌面配对邀请",en:"Desktop pairing invite"},
    "Pair with Windows":{zh:"与 Windows 配对",en:"Pair with Windows"},
    "Pairing with Windows…":{zh:"正在与 Windows 配对…",en:"Pairing with Windows…"},
    "Paired with Windows":{zh:"已与 Windows 配对",en:"Paired with Windows"},
    "Paste the one-time invite from Windows first.":{zh:"请先粘贴 Windows 生成的一次性邀请。",en:"Paste the one-time invite from Windows first."},
    "Desktop pairing is not available in this version.":{zh:"此版本不支持桌面配对。",en:"Desktop pairing is not available in this version."},
    "Could not pair with Windows.":{zh:"无法与 Windows 配对。",en:"Could not pair with Windows."},
    "Review and tap Pair with Windows.":{zh:"请确认后点击“与 Windows 配对”。",en:"Review and tap Pair with Windows."},
    "Windows LAN address":{zh:"Windows 局域网地址",en:"Windows LAN address"},
    "Tailscale address (optional)":{zh:"Tailscale 地址（可选）",en:"Tailscale address (optional)"},
    "Device token":{zh:"设备令牌",en:"Device token"},
    "Pairing token":{zh:"配对令牌",en:"Pairing token"},
    "Device name":{zh:"设备名称",en:"Device name"},
    "Save connection":{zh:"保存连接",en:"Save connection"},

    "Weather · optional":{zh:"天气 · 可选",en:"Weather · optional"},
    "No coordinates are sent until you save a location. Open-Meteo receives only the place name and coordinates below.":{zh:"保存位置前不会发送任何坐标。Open-Meteo 只会收到下方的地点名称和经纬度。",en:"No coordinates are sent until you save a location. Open-Meteo receives only the place name and coordinates below."},
    "Place name":{zh:"地点名称",en:"Place name"},
    "Latitude":{zh:"纬度",en:"Latitude"},
    "Longitude":{zh:"经度",en:"Longitude"},
    "Save weather":{zh:"保存天气位置",en:"Save weather"},

    "Phone AI":{zh:"手机 AI",en:"Phone AI"},
    "AI features":{zh:"AI 功能",en:"AI features"},
    "Off keeps notes, local search, MCP and manual actions available.":{zh:"关闭后仍可使用笔记、本地搜索、MCP 和手动操作。",en:"Off keeps notes, local search, MCP and manual actions available."},
    "Enable AI features":{zh:"启用 AI 功能",en:"Enable AI features"},
    "Gemini Nano":{zh:"Gemini Nano",en:"Gemini Nano"},
    "Checking this phone…":{zh:"正在检查这台手机…",en:"Checking this phone…"},
    "Model presets":{zh:"模型预设",en:"Model presets"},
    "Task routing":{zh:"任务模型路由",en:"Task routing"},
    "Profile":{zh:"配置",en:"Profile"},
    "Name":{zh:"名称",en:"Name"},
    "Model profile name":{zh:"模型配置名称",en:"Model profile name"},
    "API base":{zh:"API 地址",en:"API base"},
    "Model":{zh:"模型",en:"Model"},
    "Model or endpoint ID":{zh:"模型或端点 ID",en:"Model or endpoint ID"},
    "Provider":{zh:"服务商",en:"Provider"},
    "Compatible API":{zh:"兼容 API",en:"Compatible API"},
    "Protocol":{zh:"协议",en:"Protocol"},
    "OpenAI-compatible Chat":{zh:"OpenAI 兼容 Chat",en:"OpenAI-compatible Chat"},
    "OpenAI Responses":{zh:"OpenAI Responses",en:"OpenAI Responses"},
    "Anthropic Messages":{zh:"Anthropic Messages",en:"Anthropic Messages"},
    "Context window":{zh:"上下文长度",en:"Context window"},
    "Max output":{zh:"最大输出",en:"Max output"},
    "API key":{zh:"API Key",en:"API key"},
    "Saved securely; leave blank to keep it":{zh:"已安全保存；留空表示保持不变",en:"Saved securely; leave blank to keep it"},
    "Structured":{zh:"结构化输出",en:"Structured"},
    "Tools":{zh:"工具调用",en:"Tools"},
    "Vision":{zh:"图片理解",en:"Vision"},
    "Key optional":{zh:"Key 可选",en:"Key optional"},
    "Save profile":{zh:"保存配置",en:"Save profile"},
    "Clear key":{zh:"清除 Key",en:"Clear key"},
    "Model health":{zh:"模型健康",en:"Model health"},
    "Close model health details":{zh:"关闭模型健康详情",en:"Close model health details"},

    "Maps":{zh:"地图",en:"Maps"},
    "Amap key":{zh:"高德地图 Key",en:"Amap key"},
    "Web service key":{zh:"Web 服务 Key",en:"Web service key"},
    "Save map key":{zh:"保存地图 Key",en:"Save map key"},
    "Data & backup":{zh:"数据与备份",en:"Data & backup"},
    "Check storage":{zh:"检查存储",en:"Check storage"},
    "Repair sync & media":{zh:"修复同步与媒体",en:"Repair sync & media"},
    "Export sync diagnostics":{zh:"导出同步诊断",en:"Export sync diagnostics"},
    "Export encrypted backup":{zh:"导出加密备份",en:"Export encrypted backup"},
    "Export portable archive":{zh:"导出便携归档",en:"Export portable archive"},
    "Preview import":{zh:"预览导入",en:"Preview import"},
    "Preview Markdown folder":{zh:"预览 Markdown 文件夹",en:"Preview Markdown folder"},
    "Import backup":{zh:"导入备份",en:"Import backup"},
    "Restore latest safety backup":{zh:"恢复最近安全备份",en:"Restore latest safety backup"},
    "Recycle bin":{zh:"回收站",en:"Recycle bin"},
    "About":{zh:"关于",en:"About"},
    "Version":{zh:"版本",en:"Version"},
    "A phone-first journal. Notes, media and Ying work stay on this phone unless you explicitly connect an online service.":{zh:"手机优先的随记。除非你明确连接在线服务，否则笔记、媒体和 Ying 工作都留在这台手机上。",en:"A phone-first journal. Notes, media and Ying work stay on this phone unless you explicitly connect an online service."},
    "Check for updates":{zh:"检查更新",en:"Check for updates"},
    "Update":{zh:"更新",en:"Update"},
    "Download & verify":{zh:"下载并校验",en:"Download & verify"},
    "Install update":{zh:"安装更新",en:"Install update"},
    "GitHub releases":{zh:"GitHub Releases",en:"GitHub releases"},

    "Local-first · Private by default":{zh:"本地优先 · 默认私密",en:"Local-first · Private by default"},
    "Welcome to Xiaoying Journal":{zh:"欢迎使用小樱随记",en:"Welcome to Xiaoying Journal"},
    "Your journal stays on this phone. No account, telemetry, or default server is included.":{zh:"你的随记保存在这台手机上，不内置账号、遥测或默认服务器。",en:"Your journal stays on this phone. No account, telemetry, or default server is included."},
    "Offline journal, media, search, templates and backups":{zh:"离线日记、媒体、搜索、模板与备份",en:"Offline journal, media, search, templates and backups"},
    "Optional AI, weather, Telegram and self-hosted sync are off until you configure them":{zh:"AI、天气、Telegram 与自托管同步均为可选，配置前不会启用",en:"Optional AI, weather, Telegram and self-hosted sync are off until you configure them"},
    "You can change language and every connection later in Settings":{zh:"之后可在设置中更改语言和所有连接",en:"You can change language and every connection later in Settings"},
    "Start local journal":{zh:"开始使用本地随记",en:"Start local journal"}
  };

  var textOriginals=typeof WeakMap==="function"?new WeakMap():null;
  var textApplied=typeof WeakMap==="function"?new WeakMap():null;
  var attrOriginals=typeof WeakMap==="function"?new WeakMap():null;
  var attrApplied=typeof WeakMap==="function"?new WeakMap():null;
  var currentPreference="system";
  var observer=null;

  function normalizeSpace(value){
    return String(value==null?"":value).replace(/\s+/g," ").trim();
  }

  function normalizePreference(value){
    var clean=String(value||"").trim().toLowerCase();
    if(clean==="zh"||clean==="zh-cn"||clean==="zh_cn")return "zh-CN";
    if(clean==="en"||clean==="en-us"||clean==="en_us")return "en";
    return "system";
  }

  function resolveLanguage(preference,navigatorLanguage){
    var clean=normalizePreference(preference);
    if(clean!=="system")return clean;
    var language=String(navigatorLanguage||"en").toLowerCase();
    return language.indexOf("zh")===0?"zh-CN":"en";
  }

  function translateText(text,preference,navigatorLanguage){
    var raw=String(text==null?"":text);
    var clean=normalizeSpace(raw);
    if(!clean||!CATALOG[clean])return raw;
    var language=resolveLanguage(preference,navigatorLanguage);
    var bundle=CATALOG[clean];
    var translated=bundle[language==="zh-CN"?"zh":"en"]||
      bundle.en||clean;
    var lead=(raw.match(/^\s*/)||[""])[0];
    var trail=(raw.match(/\s*$/)||[""])[0];
    return lead+translated+trail;
  }

  function translateTextNode(node){
    if(!node||node.nodeType!==3)return;
    var parent=node.parentNode;
    if(parent&&parent.nodeType===1){
      var tag=parent.tagName;
      if(tag==="SCRIPT"||tag==="STYLE"||tag==="TEXTAREA"||
        tag==="CODE"||tag==="PRE")return;
    }
    var original=textOriginals?textOriginals.get(node):undefined;
    var last=textApplied?textApplied.get(node):undefined;
    var current=node.nodeValue;
    if(original===undefined||
      (last!==undefined&&current!==last&&current!==original)){
      original=current;
      if(textOriginals)textOriginals.set(node,original);
    }
    var next=translateText(
      original,
      currentPreference,
      global.navigator&&global.navigator.language
    );
    if(current!==next)node.nodeValue=next;
    if(textApplied)textApplied.set(node,next);
  }

  function translateAttribute(element,name){
    if(!element||element.nodeType!==1)return;
    var originalMap=attrOriginals?attrOriginals.get(element):null;
    var appliedMap=attrApplied?attrApplied.get(element):null;
    if(!originalMap){originalMap={};if(attrOriginals)attrOriginals.set(element,originalMap);}
    if(!appliedMap){appliedMap={};if(attrApplied)attrApplied.set(element,appliedMap);}
    var current=element.getAttribute(name);
    if(current===null)return;
    var original=originalMap[name];
    var last=appliedMap[name];
    if(original===undefined||
      (last!==undefined&&current!==last&&current!==original)){
      original=current;
      originalMap[name]=original;
    }
    var next=translateText(
      original,
      currentPreference,
      global.navigator&&global.navigator.language
    );
    if(current!==next)element.setAttribute(name,next);
    appliedMap[name]=next;
  }

  function applyScope(root){
    if(!root||!global.document)return;
    if(root.nodeType===3){
      translateTextNode(root);
      return;
    }
    if(root.nodeType!==1&&root.nodeType!==9)return;
    var walker=document.createTreeWalker(root,NodeFilter.SHOW_TEXT,null);
    var nodes=[];
    var node;
    while((node=walker.nextNode()))nodes.push(node);
    nodes.forEach(translateTextNode);
    var elements=root.querySelectorAll?
      root.querySelectorAll("[aria-label],[placeholder],[title]"):[];
    Array.prototype.forEach.call(elements,function(element){
      ["aria-label","placeholder","title"].forEach(function(name){
        if(element.hasAttribute(name))translateAttribute(element,name);
      });
    });
  }

  function updateSelectors(){
    if(!global.document)return;
    Array.prototype.forEach.call(
      document.querySelectorAll("[data-language-select]"),
      function(select){
        try{select.value=currentPreference;}catch(error){}
      }
    );
  }

  function apply(){
    if(!global.document)return;
    var scopes=document.querySelectorAll("[data-i18n-scope], #setup");
    Array.prototype.forEach.call(scopes,applyScope);
    document.documentElement.lang=resolveLanguage(
      currentPreference,
      global.navigator&&global.navigator.language
    );
    document.documentElement.dataset.uiLanguage=currentPreference;
    updateSelectors();
  }

  function scheduleApply(){
    if(!global.document||global.__xiaoyingI18nQueued)return;
    global.__xiaoyingI18nQueued=true;
    var flush=function(){
      global.__xiaoyingI18nQueued=false;
      apply();
    };
    if(global.requestAnimationFrame)global.requestAnimationFrame(flush);
    else global.setTimeout(flush,0);
  }

  function setLanguage(preference,options){
    options=options||{};
    currentPreference=normalizePreference(preference);
    if(options.persist!==false){
      try{global.localStorage.setItem(PREF_KEY,currentPreference);}catch(error){}
    }
    if(options.saveNative!==false&&global.JournalBridge&&
      typeof global.JournalBridge.saveLanguage==="function"){
      try{global.JournalBridge.saveLanguage(currentPreference);}catch(error){}
    }
    apply();
  }

  function bindSelectors(){
    Array.prototype.forEach.call(
      document.querySelectorAll("[data-language-select]"),
      function(select){
        if(select.dataset.languageBound==="1")return;
        select.dataset.languageBound="1";
        select.addEventListener("change",function(){
          setLanguage(select.value,{persist:true,saveNative:true});
        });
      }
    );
    updateSelectors();
  }

  function bindOnboarding(){
    var overlay=document.getElementById("publicOnboarding");
    if(!overlay)return;
    var done=false;
    try{done=global.localStorage.getItem(ONBOARD_KEY)==="done";}catch(error){}
    overlay.hidden=done;
    var start=overlay.querySelector("[data-onboarding-start]");
    if(start&&start.dataset.onboardingBound!=="1"){
      start.dataset.onboardingBound="1";
      start.addEventListener("click",function(){
        overlay.hidden=true;
        try{global.localStorage.setItem(ONBOARD_KEY,"done");}catch(error){}
      });
    }
  }

  function init(){
    if(!global.document)return;
    try{
      var stored=global.localStorage.getItem(PREF_KEY);
      currentPreference=normalizePreference(stored||"system");
    }catch(error){
      currentPreference="system";
    }
    bindSelectors();
    bindOnboarding();
    apply();
    if(global.MutationObserver&&document.body&&!observer){
      observer=new MutationObserver(scheduleApply);
      observer.observe(document.body,{
        subtree:true,
        childList:true,
        characterData:true,
        attributes:true,
        attributeFilter:["aria-label","placeholder","title"]
      });
    }
  }

  global.XiaoyingI18n={
    catalog:CATALOG,
    normalizePreference:normalizePreference,
    resolveLanguage:resolveLanguage,
    translateText:translateText,
    setLanguage:setLanguage,
    apply:apply,
    current:function(){return currentPreference;}
  };

  if(global.document){
    if(document.readyState==="loading"){
      document.addEventListener("DOMContentLoaded",init,{once:true});
    }else{
      init();
    }
  }
})(typeof window!=="undefined"?window:this);
