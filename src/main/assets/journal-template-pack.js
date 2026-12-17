(function(){
  "use strict";

  var FORMAT="xiaoying-pack";
  var FORMAT_STYLE="xiaoying-style-pack";
  var VERSION=2;
  var MANIFEST_SCHEMA=1;
  var FILE_EXTENSION=".xiaoyingpack";
  var MIME_TYPE="application/vnd.xiaoying.pack+json";
  var LEGACY_FORMATS={
    "journal-template-pack":true,
    "journal-style-pack":true,
    "journal-template-pack-v0":true,
    "journal-style-pack-v0":true
  };
  var MAX_TEXT=1024*1024;
  var MAX_ENTRIES=30;
  var KNOWN_PACK_KEYS={
    format:true,
    version:true,
    kind:true,
    id:true,
    name:true,
    author:true,
    createdAt:true,
    minAppVersion:true,
    description:true,
    entries:true,
    manifest:true,
    extensions:true
  };
  var KNOWN_ENTRY_KEYS={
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
  var VARIABLE_PATTERN=/\{\{\s*([A-Za-z][A-Za-z0-9_-]*)\s*\}\}/g;
  var ALLOWED_VARIABLES={
    date:true,
    time:true,
    weather:true,
    mood:true
  };

  function objectValue(value){
    return value&&typeof value==="object"&&!Array.isArray(value)
      ?value
      :{};
  }
  function extensionsOf(value,known){
    var source=objectValue(value);
    var extensions=Object.assign({},objectValue(source.extensions));
    Object.keys(source).forEach(function(key){
      if(
        known[key]||
        key==="__proto__"||
        key==="prototype"||
        key==="constructor"
      ){
        return;
      }
      extensions[key]=source[key];
    });
    return extensions;
  }
  function stableStringify(value){
    if(value===null||typeof value!=="object"){
      return JSON.stringify(value);
    }
    if(Array.isArray(value)){
      return "["+value.map(stableStringify).join(",")+"]";
    }
    return "{"+Object.keys(value).sort().map(function(key){
      return JSON.stringify(key)+":"+stableStringify(value[key]);
    }).join(",")+"}";
  }
  function utf8Bytes(value){
    var text=String(value||"");
    var bytes=[];
    for(var index=0;index<text.length;index+=1){
      var code=text.charCodeAt(index);
      if(code<0x80){
        bytes.push(code);
      }else if(code<0x800){
        bytes.push(0xc0|(code>>6),0x80|(code&0x3f));
      }else if(
        code>=0xd800&&code<=0xdbff&&
        index+1<text.length
      ){
        var next=text.charCodeAt(index+1);
        var point=0x10000+((code-0xd800)<<10)+(next-0xdc00);
        bytes.push(
          0xf0|(point>>18),
          0x80|((point>>12)&0x3f),
          0x80|((point>>6)&0x3f),
          0x80|(point&0x3f)
        );
        index+=1;
      }else{
        bytes.push(
          0xe0|(code>>12),
          0x80|((code>>6)&0x3f),
          0x80|(code&0x3f)
        );
      }
    }
    return bytes;
  }
  function sha256(value){
    var bytes=utf8Bytes(value);
    var words=[];
    for(var index=0;index<bytes.length;index+=1){
      words[index>>2]=(words[index>>2]||0)|
        (bytes[index]<<(24-(index%4)*8));
    }
    words[bytes.length>>2]=(words[bytes.length>>2]||0)|
      (0x80<<(24-(bytes.length%4)*8));
    var wordCount=(((bytes.length+8)>>6)+1)*16;
    words[wordCount-1]=bytes.length*8;
    var hash=[
      0x6a09e667,0xbb67ae85,0x3c6ef372,0xa54ff53a,
      0x510e527f,0x9b05688c,0x1f83d9ab,0x5be0cd19
    ];
    var constants=[
      0x428a2f98,0x71374491,0xb5c0fbcf,0xe9b5dba5,
      0x3956c25b,0x59f111f1,0x923f82a4,0xab1c5ed5,
      0xd807aa98,0x12835b01,0x243185be,0x550c7dc3,
      0x72be5d74,0x80deb1fe,0x9bdc06a7,0xc19bf174,
      0xe49b69c1,0xefbe4786,0x0fc19dc6,0x240ca1cc,
      0x2de92c6f,0x4a7484aa,0x5cb0a9dc,0x76f988da,
      0x983e5152,0xa831c66d,0xb00327c8,0xbf597fc7,
      0xc6e00bf3,0xd5a79147,0x06ca6351,0x14292967,
      0x27b70a85,0x2e1b2138,0x4d2c6dfc,0x53380d13,
      0x650a7354,0x766a0abb,0x81c2c92e,0x92722c85,
      0xa2bfe8a1,0xa81a664b,0xc24b8b70,0xc76c51a3,
      0xd192e819,0xd6990624,0xf40e3585,0x106aa070,
      0x19a4c116,0x1e376c08,0x2748774c,0x34b0bcb5,
      0x391c0cb3,0x4ed8aa4a,0x5b9cca4f,0x682e6ff3,
      0x748f82ee,0x78a5636f,0x84c87814,0x8cc70208,
      0x90befffa,0xa4506ceb,0xbef9a3f7,0xc67178f2
    ];
    function rotate(value,bits){
      return (value>>>bits)|(value<<(32-bits));
    }
    for(var offset=0;offset<words.length;offset+=16){
      var schedule=new Array(64);
      for(var round=0;round<64;round+=1){
        if(round<16){
          schedule[round]=words[offset+round]||0;
        }else{
          var s0=rotate(schedule[round-15],7)^
            rotate(schedule[round-15],18)^
            (schedule[round-15]>>>3);
          var s1=rotate(schedule[round-2],17)^
            rotate(schedule[round-2],19)^
            (schedule[round-2]>>>10);
          schedule[round]=(
            schedule[round-16]+s0+
            schedule[round-7]+s1
          )|0;
        }
      }
      var a=hash[0],b=hash[1],c=hash[2],d=hash[3];
      var e=hash[4],f=hash[5],g=hash[6],h=hash[7];
      for(var round=0;round<64;round+=1){
        var sum1=rotate(e,6)^rotate(e,11)^rotate(e,25);
        var choice=(e&f)^((~e)&g);
        var temp1=(h+sum1+choice+constants[round]+schedule[round])|0;
        var sum0=rotate(a,2)^rotate(a,13)^rotate(a,22);
        var majority=(a&b)^(a&c)^(b&c);
        var temp2=(sum0+majority)|0;
        h=g;g=f;f=e;e=(d+temp1)|0;
        d=c;c=b;b=a;a=(temp1+temp2)|0;
      }
      hash[0]=(hash[0]+a)|0;hash[1]=(hash[1]+b)|0;
      hash[2]=(hash[2]+c)|0;hash[3]=(hash[3]+d)|0;
      hash[4]=(hash[4]+e)|0;hash[5]=(hash[5]+f)|0;
      hash[6]=(hash[6]+g)|0;hash[7]=(hash[7]+h)|0;
    }
    return hash.map(function(item){
      return ("00000000"+(item>>>0).toString(16)).slice(-8);
    }).join("");
  }
  function packDigest(pack){
    var comparable=Object.assign({},pack);
    delete comparable.manifest;
    return sha256(stableStringify(comparable));
  }
  function safeId(value){
    var id=String(value||"").trim();
    return /^[A-Za-z0-9][A-Za-z0-9_-]{2,79}$/.test(id)?id:"";
  }
  function unsafeCss(value){
    return /@import|@font-face|@namespace|url\s*\(|javascript\s*:|expression\s*\(|behavior\s*:/i
      .test(String(value||""));
  }
  function unsafeHtml(value){
    var html=String(value||"");
    return /<(?:script|iframe|object|embed|link|meta)\b|\son[a-z]+\s*=|javascript\s*:|url\s*\(|position\s*:\s*fixed|\ssrc\s*=\s*["'](?:https?:|file:|content:|\/data\/|\/storage\/)|\shref\s*=\s*["'](?:file:|content:|\/data\/|\/storage\/)/i
      .test(html);
  }
  function normalizeHtml(value){
    return String(value||"")
      .replace(/<\s*(\/?)\s*(?:section|article)\b/gi,"<$1div")
      .replace(/<\s*(\/?)\s*figcaption\b/gi,"<$1div");
  }
  function normalizeEntry(raw){
    var source=objectValue(raw);
    var id=safeId(source.id);
    var label=String(
      source.label||source.title||source.name||""
    ).trim().slice(0,80);
    var kind=String(source.kind||"template")==="component"
      ?"component"
      :"template";
    var css=String(source.css||source.styleCss||"")
      .trim().slice(0,40000);
    var html=normalizeHtml(source.html||source.contentHtml)
      .trim().slice(0,40000);
    if(!id)return {ok:false,error:"A pack item has an invalid id."};
    if(!label)return {ok:false,error:"A pack item has no name."};
    if(kind==="template"&&!css){
      return {ok:false,error:label+" has no style CSS."};
    }
    if(kind==="component"&&!html){
      return {ok:false,error:label+" has no reusable HTML."};
    }
    if(unsafeCss(css))return {ok:false,error:label+" contains unsafe CSS."};
    if(unsafeHtml(html))return {ok:false,error:label+" contains unsafe HTML."};
    return {
      ok:true,
      entry:{
        id:id,
        label:label,
        kind:kind,
        css:css,
        html:html,
        summary:String(source.summary||"").slice(0,500),
        sourceUrl:String(source.sourceUrl||"").slice(0,2000),
        sourceName:String(source.sourceName||"").slice(0,240),
        sourceType:String(source.sourceType||"").slice(0,40),
        builtInId:String(source.builtInId||"").slice(0,80),
        builtInVersion:String(source.builtInVersion||"").slice(0,40),
        createdAt:String(source.createdAt||""),
        favorite:!!source.favorite,
        extensions:extensionsOf(source,KNOWN_ENTRY_KEYS)
      }
    };
  }
  function normalizeEntries(raw){
    var seen={};
    var entries=[];
    var source=Array.isArray(raw)?raw:[];
    for(var index=0;index<source.length;index+=1){
      var normalized=normalizeEntry(source[index]);
      if(!normalized.ok)return normalized;
      if(seen[normalized.entry.id])continue;
      seen[normalized.entry.id]=true;
      entries.push(normalized.entry);
      if(entries.length>=MAX_ENTRIES)break;
    }
    return {ok:true,entries:entries};
  }
  function versionParts(value){
    return String(value||"0").split(".").map(function(part){
      return Math.max(0,parseInt(part.replace(/\D/g,""),10)||0);
    });
  }
  function versionGreater(left,right){
    var a=versionParts(left);
    var b=versionParts(right);
    var length=Math.max(a.length,b.length);
    for(var index=0;index<length;index+=1){
      var av=a[index]||0;
      var bv=b[index]||0;
      if(av!==bv)return av>bv;
    }
    return false;
  }
  function packKind(entries){
    var styles=entries.some(function(entry){return entry.kind==="template"});
    var elements=entries.some(function(entry){return entry.kind==="component"});
    if(styles&&elements)return "mixed";
    return styles?"style":"template";
  }
  function migrateLegacyPack(source){
    var pack=Object.assign({},source);
    if(!Array.isArray(pack.entries)){
      var entries=[];
      (Array.isArray(pack.styles)?pack.styles:[]).forEach(function(entry){
        entries.push(Object.assign({},entry,{kind:"template"}));
      });
      (Array.isArray(pack.elements)?pack.elements:[]).forEach(function(entry){
        entries.push(Object.assign({},entry,{kind:"component"}));
      });
      pack.entries=entries;
    }
    return pack;
  }
  function create(entries,options){
    var optionsValue=objectValue(options);
    var normalized=normalizeEntries(entries);
    if(!normalized.ok)return normalized;
    if(!normalized.entries.length){
      return {ok:false,error:"There are no saved items to export."};
    }
    var kind=packKind(normalized.entries);
    var createdAt=String(
      optionsValue.createdAt||new Date().toISOString()
    );
    var pack={
      format:kind==="style"?FORMAT_STYLE:FORMAT,
      version:VERSION,
      kind:kind,
      id:String(
        optionsValue.id||
        ("pack-"+Date.now().toString(36)+"-"+
          Math.random().toString(36).slice(2,7))
      ).slice(0,120),
      name:String(optionsValue.name||"小樱样式库").trim().slice(0,80),
      author:String(optionsValue.author||"小樱随记").trim().slice(0,80),
      createdAt:createdAt,
      minAppVersion:String(
        optionsValue.minAppVersion||"0.16.8"
      ).slice(0,40),
      description:String(optionsValue.description||"").slice(0,500),
      entries:normalized.entries,
      extensions:objectValue(optionsValue.extensions)
    };
    pack.manifest={
      schema:MANIFEST_SCHEMA,
      algorithm:"sha256",
      digest:"sha256:"+packDigest(pack),
      itemCount:normalized.entries.length,
      generatedAt:createdAt
    };
    return {
      ok:true,
      pack:pack,
      text:JSON.stringify(pack,null,2)
    };
  }
  function parse(text,options){
    var optionsValue=objectValue(options);
    var raw=String(text||"").trim();
    if(!raw)return {ok:false,error:"The pack is empty."};
    if(raw.length>MAX_TEXT)return {ok:false,error:"The pack is too large."};
    var pack;
    try{
      pack=JSON.parse(raw);
    }catch(error){
      return {ok:false,error:"This is not a valid template pack."};
    }
    if(!pack||typeof pack!=="object"||Array.isArray(pack)){
      return {ok:false,error:"This is not a valid template pack."};
    }
    var sourceVersion=pack.version==null?0:Number(pack.version);
    if(
      !Number.isFinite(sourceVersion)||
      sourceVersion<0||
      sourceVersion>VERSION
    ){
      return {ok:false,error:"This pack version is not supported."};
    }
    var knownFormat=
      pack.format===FORMAT||
      pack.format===FORMAT_STYLE||
      !!LEGACY_FORMATS[String(pack.format)];
    if(!knownFormat&&!(sourceVersion===0&&!pack.format)){
      return {ok:false,error:"Unsupported template pack format."};
    }
    var sourceManifest=objectValue(pack.manifest);
    if(sourceVersion>=2){
      var declaredDigest=String(sourceManifest.digest||"");
      var actualDigest="sha256:"+packDigest(pack);
      if(
        Number(sourceManifest.schema)!==MANIFEST_SCHEMA||
        String(sourceManifest.algorithm||"sha256")!=="sha256"||
        declaredDigest!==actualDigest
      ){
        return {
          ok:false,
          error:"This template pack failed its integrity check."
        };
      }
    }
    var migrated=false;
    if(sourceVersion<VERSION){
      pack=migrateLegacyPack(pack);
      migrated=true;
    }
    var currentVersion=String(
      optionsValue.currentVersion||"0.16.8"
    );
    var minimum=String(pack.minAppVersion||"0.0.0");
    if(versionGreater(minimum,currentVersion)){
      return {
        ok:false,
        error:"Requires Xiaoying "+minimum+" or newer."
      };
    }
    var normalized=normalizeEntries(pack.entries);
    if(!normalized.ok)return normalized;
    if(!normalized.entries.length){
      return {ok:false,error:"The pack contains no reusable items."};
    }
    var warnings=[];
    if(migrated){
      warnings.push(
        "Migrated a version "+sourceVersion+" template pack."
      );
    }
    if(String(pack.description||"").trim()){
      warnings.push(String(pack.description).trim().slice(0,500));
    }
    if(pack.kind&&pack.kind!==packKind(normalized.entries)){
      warnings.push("The pack label was corrected from its contents.");
    }
    var normalizedPack={
      format:
        pack.format===FORMAT||pack.format===FORMAT_STYLE
          ?pack.format
          :(packKind(normalized.entries)==="style"
            ?FORMAT_STYLE
            :FORMAT),
      version:VERSION,
      kind:packKind(normalized.entries),
      id:String(pack.id||"").slice(0,120),
      name:String(pack.name||"Imported pack").trim().slice(0,80),
      author:String(pack.author||"").trim().slice(0,80),
      createdAt:String(pack.createdAt||""),
      minAppVersion:minimum,
      description:String(pack.description||"").slice(0,500),
      entries:normalized.entries,
      extensions:extensionsOf(pack,KNOWN_PACK_KEYS)
    };
    normalizedPack.manifest={
      schema:MANIFEST_SCHEMA,
      algorithm:"sha256",
      digest:"sha256:"+packDigest(normalizedPack),
      itemCount:normalized.entries.length,
      generatedAt:String(
        sourceManifest.generatedAt||
        normalizedPack.createdAt||
        new Date().toISOString()
      )
    };
    return {
      ok:true,
      pack:normalizedPack,
      warnings:warnings
    };
  }
  function expandVariables(value,context){
    var values=objectValue(context);
    return String(value||"").replace(
      VARIABLE_PATTERN,
      function(match,name){
        if(!ALLOWED_VARIABLES[name])return match;
        var replacement=values[name];
        return replacement==null||replacement===""
          ?match
          :String(replacement);
      }
    );
  }
  function count(entries){
    var normalized=normalizeEntries(entries);
    var styles=0;
    var elements=0;
    if(normalized.ok){
      normalized.entries.forEach(function(entry){
        if(entry.kind==="component")elements+=1;
        else styles+=1;
      });
    }
    return {styles:styles,elements:elements,total:styles+elements};
  }

  window.XiaoyingTemplatePack=Object.freeze({
    format:FORMAT,
    styleFormat:FORMAT_STYLE,
    fileExtension:FILE_EXTENSION,
    mimeType:MIME_TYPE,
    manifestSchema:MANIFEST_SCHEMA,
    version:VERSION,
    allowedVariables:Object.freeze(Object.keys(ALLOWED_VARIABLES)),
    count:count,
    create:create,
    digest:packDigest,
    expandVariables:expandVariables,
    normalizeHtml:normalizeHtml,
    parse:parse
  });
})();
