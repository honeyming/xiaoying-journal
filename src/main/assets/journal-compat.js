(function(root){
  "use strict";

  var states=typeof WeakMap==="function"?new WeakMap():null;
  var styleList=[];
  var observer=null;
  var pendingTimer=0;
  var started=false;

  function clamp(value,min,max){
    return Math.max(min,Math.min(max,value));
  }

  function parseHex(value){
    var hex=value.slice(1);
    if(hex.length===3||hex.length===4){
      hex=hex.split("").map(function(part){return part+part}).join("");
    }
    if(hex.length!==6&&hex.length!==8)return null;
    var red=parseInt(hex.slice(0,2),16);
    var green=parseInt(hex.slice(2,4),16);
    var blue=parseInt(hex.slice(4,6),16);
    var alpha=hex.length===8?parseInt(hex.slice(6,8),16)/255:1;
    if(![red,green,blue,alpha].every(Number.isFinite))return null;
    return {r:red,g:green,b:blue,a:alpha};
  }

  function parseAlpha(value){
    var clean=String(value||"").trim();
    if(!clean)return 1;
    if(clean.slice(-1)==="%"){
      return clamp(parseFloat(clean)/100,0,1);
    }
    return clamp(parseFloat(clean),0,1);
  }

  function parseColor(value){
    var clean=String(value||"").trim().toLowerCase();
    if(!clean)return null;
    if(clean==="transparent")return {r:0,g:0,b:0,a:0};
    if(clean==="#")return null;
    if(clean.charAt(0)==="#")return parseHex(clean);
    var rgb=clean.match(/^rgba?\(([^)]+)\)$/);
    if(!rgb)return null;
    var body=rgb[1].replace(/\//g," ");
    var parts=body.split(/[,\s]+/).filter(Boolean);
    if(parts.length<3)return null;
    var channels=parts.slice(0,3).map(function(part){
      if(part.slice(-1)==="%")return clamp(parseFloat(part)*2.55,0,255);
      return clamp(parseFloat(part),0,255);
    });
    if(!channels.every(Number.isFinite))return null;
    return {
      r:channels[0],
      g:channels[1],
      b:channels[2],
      a:parseAlpha(parts[3])
    };
  }

  function formatColor(color){
    var red=Math.round(clamp(color.r,0,255));
    var green=Math.round(clamp(color.g,0,255));
    var blue=Math.round(clamp(color.b,0,255));
    var alpha=Math.round(clamp(color.a,0,1)*1000)/1000;
    if(alpha>=0.999)return "rgb("+red+", "+green+", "+blue+")";
    return "rgba("+red+", "+green+", "+blue+", "+alpha+")";
  }

  function mixColors(first,second,firstPercent,secondPercent){
    var firstWeight=Number.isFinite(firstPercent)?firstPercent:50;
    var secondWeight=Number.isFinite(secondPercent)?
      secondPercent:
      100-firstWeight;
    var total=firstWeight+secondWeight;
    if(!(total>0)){
      firstWeight=50;
      secondWeight=50;
      total=100;
    }
    var w1=firstWeight/total;
    var w2=secondWeight/total;
    var alpha=first.a*w1+second.a*w2;
    if(alpha<=0.00001)return {r:0,g:0,b:0,a:0};
    return {
      r:(first.r*first.a*w1+second.r*second.a*w2)/alpha,
      g:(first.g*first.a*w1+second.g*second.a*w2)/alpha,
      b:(first.b*first.a*w1+second.b*second.a*w2)/alpha,
      a:alpha
    };
  }

  function splitTopLevel(value){
    var parts=[];
    var depth=0;
    var start=0;
    for(var index=0;index<value.length;index+=1){
      var character=value.charAt(index);
      if(character==="(")depth+=1;
      else if(character===")"&&depth>0)depth-=1;
      else if(character===","&&depth===0){
        parts.push(value.slice(start,index));
        start=index+1;
      }
    }
    parts.push(value.slice(start));
    return parts;
  }

  function defaultResolver(name,fallback){
    if(!root.document||!root.getComputedStyle)return fallback||"";
    var style=root.getComputedStyle(root.document.documentElement);
    var value=String(style.getPropertyValue(name)||"").trim();
    return value||fallback||"";
  }

  function resolveVariables(value,resolver){
    var current=String(value||"");
    for(var pass=0;pass<6;pass+=1){
      var changed=false;
      current=current.replace(
        /var\(\s*(--[A-Za-z0-9_-]+)\s*(?:,\s*([^)]*))?\)/g,
        function(_all,name,fallback){
          var resolved=resolver(name,fallback||"");
          if(resolved!==name+fallback)changed=true;
          return resolved||"transparent";
        }
      );
      if(!changed)break;
    }
    return current;
  }

  function parseMixPart(value,resolver){
    var clean=String(value||"").trim();
    var match=clean.match(/^(.*?)(?:\s+([0-9.]+)%)?$/);
    if(!match)return null;
    var colorText=resolveVariables(match[1],resolver).trim();
    return {
      color:parseColor(colorText),
      percent:match[2]===undefined?null:parseFloat(match[2])
    };
  }

  function rewriteExpression(expression,resolver){
    var inside=expression.slice("color-mix(".length,-1).trim();
    var parts=splitTopLevel(inside);
    if(parts.length!==3)return null;
    if(parts[0].trim().toLowerCase()!=="in srgb")return null;
    var first=parseMixPart(parts[1],resolver);
    var second=parseMixPart(parts[2],resolver);
    if(!first||!second||!first.color||!second.color)return null;
    return formatColor(mixColors(
      first.color,
      second.color,
      first.percent,
      second.percent
    ));
  }

  function rewriteCss(css,resolver){
    var source=String(css||"");
    if(source.indexOf("color-mix(")<0)return source;
    resolver=typeof resolver==="function"?resolver:defaultResolver;
    var output="";
    var cursor=0;
    while(cursor<source.length){
      var start=source.indexOf("color-mix(",cursor);
      if(start<0){
        output+=source.slice(cursor);
        break;
      }
      output+=source.slice(cursor,start);
      var depth=0;
      var end=-1;
      for(var index=start;index<source.length;index+=1){
        var character=source.charAt(index);
        if(character==="(")depth+=1;
        else if(character===")"){
          depth-=1;
          if(depth===0){
            end=index+1;
            break;
          }
        }
      }
      if(end<0){
        output+=source.slice(start);
        break;
      }
      var expression=source.slice(start,end);
      var replacement=rewriteExpression(expression,resolver);
      output+=replacement===null?expression:replacement;
      cursor=end;
    }
    return output;
  }

  function supportsColorMix(){
    try{
      return !!(root.CSS&&typeof root.CSS.supports==="function"&&
        root.CSS.supports("color","color-mix(in srgb, red 50%, blue)"));
    }catch(error){
      return false;
    }
  }

  function processStyle(style){
    if(!style||!states)return;
    var current=String(style.textContent||"");
    var state=states.get(style);
    if(!state){
      if(current.indexOf("color-mix(")<0)return;
      state={original:current,last:current};
      states.set(style,state);
      styleList.push(style);
    }else if(current!==state.last){
      state.original=current;
    }
    if(state.original.indexOf("color-mix(")<0)return;
    var rewritten=rewriteCss(state.original,defaultResolver);
    if(rewritten!==current){
      state.last=rewritten;
      style.textContent=rewritten;
    }else{
      state.last=current;
    }
  }

  function refresh(){
    if(!root.document||supportsColorMix())return false;
    var styles=root.document.querySelectorAll("style");
    for(var index=0;index<styles.length;index+=1){
      processStyle(styles[index]);
    }
    return true;
  }

  function scheduleRefresh(){
    if(pendingTimer)return;
    pendingTimer=root.setTimeout(function(){
      pendingTimer=0;
      refresh();
    },16);
  }

  function start(){
    if(started||!root.document)return;
    started=true;
    if(supportsColorMix())return;
    refresh();
    if(root.MutationObserver&&root.document.documentElement&&!observer){
      observer=new root.MutationObserver(scheduleRefresh);
      observer.observe(root.document.documentElement,{
        attributes:true,
        attributeFilter:["data-theme","data-accent","class","style"]
      });
    }
    root.addEventListener("load",scheduleRefresh);
  }

  var api={
    version:1,
    supportsColorMix:supportsColorMix,
    parseColor:parseColor,
    formatColor:formatColor,
    mixColors:mixColors,
    rewriteCss:rewriteCss,
    refresh:refresh
  };
  root.XiaoyingCompat=api;
  if(typeof module!=="undefined"&&module.exports)module.exports=api;

  if(root.document){
    if(root.document.readyState==="loading"){
      root.document.addEventListener("DOMContentLoaded",start);
    }else{
      start();
    }
  }
})(typeof window!=="undefined"?window:globalThis);
