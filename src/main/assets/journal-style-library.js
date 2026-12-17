(function(){
  "use strict";

  var STORAGE_KEY="xiaoying-captured-styles-v1";
  var MAX_STYLES=30;
  var MAX_CSS=40000;
  var MAX_HTML=40000;
  var ID_PATTERN=/^[A-Za-z0-9][A-Za-z0-9_-]{2,79}$/;
  var KNOWN_KEYS={
    id:true,
    label:true,
    kind:true,
    css:true,
    html:true,
    summary:true,
    sourceUrl:true,
    sourceName:true,
    sourceType:true,
    builtInId:true,
    builtInVersion:true,
    createdAt:true,
    favorite:true,
    extensions:true
  };

  function extensionsOf(item){
    var extensions=Object.assign(
      {},
      item&&item.extensions&&typeof item.extensions==="object"
        ?item.extensions
        :{}
    );
    Object.keys(item||{}).forEach(function(key){
      if(
        KNOWN_KEYS[key]||
        key==="__proto__"||
        key==="prototype"||
        key==="constructor"
      ){
        return;
      }
      extensions[key]=item[key];
    });
    return extensions;
  }
  function displayLabel(item,label){
    var host="";
    try{
      host=new URL(String(item.sourceUrl||""))
        .hostname.replace(/^www\./,"");
    }catch(error){}
    if(label&&label!==host)return label;
    var sourceName=String(item.sourceName||"").trim();
    if(sourceName&&sourceName!==host)return sourceName;
    if(host==="mp.weixin.qq.com")return "WeChat article";
    return label||"Saved template";
  }

  function normalize(raw){
    var source=Array.isArray(raw)?raw:[];
    var seen={};
    var result=[];
    source.forEach(function(item){
      if(!item||typeof item!=="object")return;
      var id=String(item.id||"").trim();
      var css=String(item.css||"").trim();
      var html=String(item.html||"").trim();
      var label=displayLabel(
        item,
        String(item.label||"").trim()
      );
      var kind=String(item.kind||"template")==="component"
        ?"component":"template";
      if(
        !ID_PATTERN.test(id)||
        (kind==="template"?!css:!html)||
        css.length>MAX_CSS||
        html.length>MAX_HTML||
        seen[id]
      ){
        return;
      }
      seen[id]=true;
      result.push({
        id:id,
        label:label.slice(0,80),
        kind:kind,
        css:css,
        html:html,
        summary:String(item.summary||"").slice(0,500),
        sourceUrl:String(item.sourceUrl||"").slice(0,2000),
        sourceName:String(item.sourceName||"").slice(0,240),
        sourceType:String(item.sourceType||"").slice(0,40),
        builtInId:String(item.builtInId||"").slice(0,80),
        builtInVersion:String(item.builtInVersion||"").slice(0,40),
        createdAt:String(item.createdAt||""),
        favorite:!!item.favorite,
        extensions:extensionsOf(item)
      });
    });
    return result.slice(0,MAX_STYLES);
  }

  function styleTime(item){
    var value=Date.parse(String(item&&item.createdAt||""));
    return Number.isFinite(value)?value:0;
  }

  function ordered(raw){
    return normalize(raw).slice().sort(function(left,right){
      if(left.favorite!==right.favorite)return left.favorite?-1:1;
      return styleTime(right)-styleTime(left);
    });
  }

  function load(){
    try{
      return ordered(JSON.parse(localStorage.getItem(STORAGE_KEY)||"[]"));
    }catch(error){
      return [];
    }
  }

  function save(entries){
    var normalized=ordered(entries);
    try{
      localStorage.setItem(STORAGE_KEY,JSON.stringify(normalized));
    }catch(error){}
    return normalized;
  }

  function add(entries,preset){
    var normalized=normalize(entries).filter(function(item){
      return item.id!==String(preset&&preset.id||"");
    });
    normalized.unshift(preset);
    return save(normalized);
  }

  function merge(entries,incoming){
    return save(normalize(entries).concat(normalize(incoming)));
  }

  function filter(entries,view){
    var normalized=ordered(entries);
    if(view==="styles"){
      return normalized.filter(function(item){
        return item.kind==="template";
      });
    }
    if(view==="elements"){
      return normalized.filter(function(item){
        return item.kind==="component";
      });
    }
    if(view==="favorites"){
      return normalized.filter(function(item){
        return item.favorite;
      });
    }
    return normalized;
  }

  function remove(entries,id){
    return save(normalize(entries).filter(function(item){
      return item.id!==String(id||"");
    }));
  }

  function rename(entries,id,label){
    var next=String(label||"").trim().slice(0,80);
    if(!next)return normalize(entries);
    return save(normalize(entries).map(function(item){
      if(item.id!==String(id||""))return item;
      return Object.assign({},item,{label:next});
    }));
  }

  function updateCss(entries,id,css){
    var value=String(css||"").trim();
    if(!value)return normalize(entries);
    return save(normalize(entries).map(function(item){
      if(item.id!==String(id||""))return item;
      return Object.assign({},item,{css:value});
    }));
  }

  function toggleFavorite(entries,id){
    return save(normalize(entries).map(function(item){
      if(item.id!==String(id||""))return item;
      return Object.assign({},item,{favorite:!item.favorite});
    }));
  }

  function customIdForBuiltIn(id){
    var value=String(id||"").trim();
    return value?"custom-"+value:"";
  }

  function customForBuiltIn(entries,builtInId){
    var value=String(builtInId||"").trim();
    return ordered(entries).filter(function(item){
      return item.builtInId===value;
    })[0]||null;
  }

  function customize(entries,builtIn){
    var source=builtIn&&typeof builtIn==="object"?builtIn:null;
    var sourceId=String(source&&source.id||"").trim();
    if(!sourceId)return {ok:false,error:"Built-in template is unavailable."};
    var existing=customForBuiltIn(entries,sourceId);
    if(existing){
      return {
        ok:true,
        created:false,
        entries:normalize(entries),
        preset:existing
      };
    }
    var preset={
      id:customIdForBuiltIn(sourceId),
      label:String(source.label||"Built-in template")+" · Custom",
      kind:"template",
      css:String(source.css||""),
      html:"",
      summary:String(source.summary||""),
      sourceUrl:"",
      sourceName:String(source.sourceName||"Built-in"),
      sourceType:"builtin",
      builtInId:sourceId,
      builtInVersion:String(source.builtInVersion||"1"),
      createdAt:new Date().toISOString(),
      favorite:false
    };
    var next=add(entries,preset);
    var stored=next.filter(function(item){return item.id===preset.id})[0];
    return {
      ok:true,
      created:true,
      entries:next,
      preset:stored||normalize([preset])[0]
    };
  }

  function restoreBuiltIn(entries,customId,builtIn){
    var source=builtIn&&typeof builtIn==="object"?builtIn:null;
    var sourceId=String(source&&source.id||"").trim();
    var target=String(customId||"").trim();
    if(!sourceId||!target)return normalize(entries);
    return save(normalize(entries).map(function(item){
      if(
        item.id!==target||
        item.builtInId!==sourceId
      ){
        return item;
      }
      return Object.assign({},item,{
        css:String(source.css||""),
        summary:String(source.summary||""),
        sourceName:String(source.sourceName||"Built-in"),
        sourceType:"builtin",
        builtInVersion:String(source.builtInVersion||"1")
      });
    }));
  }

  window.XiaoyingStyleLibrary=Object.freeze({
    storageKey:STORAGE_KEY,
    add:add,
    customForBuiltIn:customForBuiltIn,
    customIdForBuiltIn:customIdForBuiltIn,
    customize:customize,
    filter:filter,
    load:load,
    merge:merge,
    normalize:normalize,
    ordered:ordered,
    remove:remove,
    rename:rename,
    restoreBuiltIn:restoreBuiltIn,
    save:save,
    toggleFavorite:toggleFavorite,
    updateCss:updateCss
  });
})();
