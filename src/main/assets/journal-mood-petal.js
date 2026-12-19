/* Adapted from Hermes' 小樱 mood 花瓣标签 v2.
 * Keeps the full peony petal outline, 72-point Catmull-Rom curves and
 * width-adaptive lobes; text is measured against the app's chosen face.
 */
(function(global){
  "use strict";

  var PAPER="#FFFDFC";
  var TAG32={
    style:"peony",
    height:32,
    fontSize:12,
    padX:15,
    letterSpacing:.04
  };
  var SHAPE={
    n:3.8,
    lobes:7,
    phase:-Math.PI/2,
    amp:.072
  };
  var PATHS={};
  var measureContext=null;
  var NOTE_LIMIT_CHINESE=8;
  var NOTE_LIMIT_ENGLISH=160;

  function hasChinese(value){
    return /[\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff]/.test(
      String(value==null?"":value)
    );
  }

  function clampNoteInput(value){
    var text=String(value==null?"":value);
    var chars=Array.from(text);
    return chars.slice(
      0,
      hasChinese(text)?NOTE_LIMIT_CHINESE:NOTE_LIMIT_ENGLISH
    ).join("");
  }

  function normalizeNote(value){
    return clampNoteInput(String(value==null?"":value).trim());
  }

  function fallbackTextWidth(text,fontSize,letterSpacing){
    var chars=Array.from(String(text==null?"":text));
    var width=0;
    chars.forEach(function(char){
      width+=char.codePointAt(0)>0x2e80?fontSize:fontSize*.56;
    });
    width+=(letterSpacing||0)*fontSize*chars.length;
    return Math.ceil(width)+2;
  }

  function textWidth(text,fontSize,letterSpacing){
    var value=String(text==null?"":text);
    try{
      if(!measureContext){
        measureContext=document.createElement("canvas").getContext("2d");
      }
      measureContext.font=fontSize+"px 'Xiaoying Cute',"+
        "'Noto Sans SC','PingFang SC',sans-serif";
      var width=measureContext.measureText(value).width;
      width+=(letterSpacing||0)*fontSize*value.length;
      return Math.ceil(width)+2;
    }catch(error){
      return fallbackTextWidth(value,fontSize,letterSpacing);
    }
  }

  function wrappedLineCount(text,maxTextWidth,fontSize,letterSpacing){
    var words=String(text==null?"":text).trim().split(/\s+/).filter(Boolean);
    if(!words.length||maxTextWidth<=0)return 1;
    var lines=1;
    var current="";
    words.forEach(function(word){
      var joined=current?current+" "+word:word;
      if(textWidth(joined,fontSize,letterSpacing)<=maxTextWidth){
        current=joined;
        return;
      }
      if(current){
        lines+=1;
        current="";
      }
      if(textWidth(word,fontSize,letterSpacing)<=maxTextWidth){
        current=word;
        return;
      }
      Array.from(word).forEach(function(char){
        if(
          current&&
          textWidth(current+char,fontSize,letterSpacing)>maxTextWidth
        ){
          lines+=1;
          current=char;
        }else{
          current+=char;
        }
      });
    });
    return lines;
  }

  function superellipseR(theta,rx,ry,n){
    var c=Math.abs(Math.cos(theta));
    var s=Math.abs(Math.sin(theta));
    var distance=Math.pow(c/rx,n)+Math.pow(s/ry,n);
    return Math.pow(distance,-1/n);
  }

  function adaptiveLobes(rx){
    var extra=Math.floor((rx-90)/60);
    return SHAPE.lobes+Math.max(0,Math.min(4,extra));
  }

  function shapeRadius(theta,rx,ry,lobes){
    var base=superellipseR(theta,rx,ry,SHAPE.n);
    return base*(1+SHAPE.amp*Math.cos(lobes*theta+SHAPE.phase));
  }

  function boundaryPoints(rx,ry,samples,cx,cy,lobes){
    var points=[];
    for(var i=0;i<samples;i+=1){
      var theta=2*Math.PI*i/samples;
      var radius=shapeRadius(theta,rx,ry,lobes);
      points.push([
        cx+radius*Math.cos(theta),
        cy+radius*Math.sin(theta)
      ]);
    }
    return points;
  }

  function fixed(value){
    return value.toFixed(1);
  }

  function catmullRom(points){
    var count=points.length;
    var path=[
      "M "+fixed(points[0][0])+","+fixed(points[0][1])
    ];
    for(var i=0;i<count;i+=1){
      var p0=points[(i-1+count)%count];
      var p1=points[i];
      var p2=points[(i+1)%count];
      var p3=points[(i+2)%count];
      var c1x=p1[0]+(p2[0]-p0[0])/6;
      var c1y=p1[1]+(p2[1]-p0[1])/6;
      var c2x=p2[0]-(p3[0]-p1[0])/6;
      var c2y=p2[1]-(p3[1]-p1[1])/6;
      path.push(
        "C "+fixed(c1x)+","+fixed(c1y)+" "+
        fixed(c2x)+","+fixed(c2y)+" "+
        fixed(p2[0])+","+fixed(p2[1])
      );
    }
    path.push("Z");
    return path.join(" ");
  }

  function geometry(width,height){
    var w=Math.max(1,Math.round(Number(width)||1));
    var h=Math.max(1,Math.round(Number(height)||TAG32.height));
    var key=w+"|"+h;
    if(PATHS[key])return PATHS[key];
    var cx=w/2;
    var cy=h/2;
    var margin=3;
    var border=3;
    var rx=w/2-margin;
    var ry=h/2-margin;
    var lobes=adaptiveLobes(rx);
    var outer=boundaryPoints(rx,ry,72,cx,cy,lobes);
    var inner=boundaryPoints(
      Math.max(rx-border,1),
      Math.max(ry-border,1),
      72,
      cx,
      cy,
      lobes
    );
    var result={
      width:w,
      height:h,
      lobes:lobes,
      outer:catmullRom(outer),
      inner:catmullRom(inner)
    };
    PATHS[key]=result;
    return result;
  }

  function layout(text,options){
    options=options||{};
    var baseHeight=Math.max(24,Number(options.height)||TAG32.height);
    var fontSize=Math.max(9,Number(options.fontSize)||TAG32.fontSize);
    var padX=Math.max(8,Number(options.padX)||TAG32.padX);
    var letterSpacing=options.letterSpacing===undefined
      ?TAG32.letterSpacing
      :Number(options.letterSpacing)||0;
    var natural=textWidth(text,fontSize,letterSpacing)+padX*2;
    var width=Math.round(natural);
    var maxWidth=Number(options.maxWidth)||0;
    if(maxWidth>0){
      width=Math.min(width,Math.max(40,Math.floor(maxWidth)));
    }
    var wraps=!hasChinese(text)&&natural>width+.5;
    var lines=wraps
      ?wrappedLineCount(
        text,
        Math.max(1,width-padX*2),
        fontSize,
        letterSpacing
      )
      :1;
    var height=options.height
      ?baseHeight
      :Math.max(baseHeight,lines*15+16);
    var paths=geometry(width,height);
    return {
      width:paths.width,
      height:paths.height,
      lines:lines,
      fontSize:fontSize,
      padX:padX,
      letterSpacing:letterSpacing,
      lobes:paths.lobes,
      paper:PAPER,
      outer:paths.outer,
      inner:paths.inner
    };
  }

  global.XiaoyingMoodPetal={
    tag32:TAG32,
    noteLimits:{
      chinese:NOTE_LIMIT_CHINESE,
      english:NOTE_LIMIT_ENGLISH
    },
    clampNoteInput:clampNoteInput,
    normalizeNote:normalizeNote,
    layout:layout,
    geometry:geometry,
    textWidth:textWidth
  };
})(typeof window!=="undefined"?window:this);
