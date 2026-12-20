(function(){
  "use strict";

  var root=window;
  var STORAGE_KEY="xiaoying-expression-style-v1";
  var MAX_EVENTS=80;
  var CLICHES=["在这个快节奏的时代","不禁让人","值得一提","流连忘返","岁月静好","治愈一切"];
  var COMPONENT_LABELS={
    timeline:"时间线",
    route:"路线",
    dialogue:"对话",
    checklist:"清单",
    budget:"花费",
    fold:"折叠补充",
    "word-card":"词卡",
    "before-after":"前后对照",
    warning:"提醒",
    tip:"小建议",
    highlight:"重点句",
    quote:"引用",
    closing:"短收尾",
    summary:"摘要",
    lead:"导语",
    contents:"目录",
    steps:"步骤"
  };

  function emptyState(){
    return {
      version:1,
      events:[],
      styles:{},
      sentence:{
        acceptedCount:0,
        rejectedCount:0,
        acceptedLength:0,
        rejectedLength:0,
        acceptedShort:0,
        rejectedShort:0,
        acceptedLong:0,
        rejectedLong:0
      },
      humor:{
        acceptedCount:0,
        rejectedCount:0,
        acceptedScore:0,
        rejectedScore:0
      },
      reflection:{
        acceptedCount:0,
        rejectedCount:0,
        acceptedScore:0,
        rejectedScore:0
      },
      modules:{},
      avoidedCliches:{},
      title:{
        samples:0,
        totalLength:0,
        concise:0,
        question:0,
        lyrical:0
      }
    };
  }

  function load(){
    try{
      var raw=root.localStorage&&
        root.localStorage.getItem(STORAGE_KEY);
      var parsed=raw?JSON.parse(raw):null;
      if(!parsed||parsed.version!==1)return emptyState();
      var base=emptyState();
      return Object.assign(base,parsed,{
        events:Array.isArray(parsed.events)?parsed.events:[],
        styles:parsed.styles&&typeof parsed.styles==="object"
          ?parsed.styles
          :{},
        modules:parsed.modules&&typeof parsed.modules==="object"
          ?parsed.modules
          :{},
        avoidedCliches:parsed.avoidedCliches&&
          typeof parsed.avoidedCliches==="object"
          ?parsed.avoidedCliches
          :{},
        sentence:Object.assign(base.sentence,parsed.sentence||{}),
        humor:Object.assign(base.humor,parsed.humor||{}),
        reflection:Object.assign(base.reflection,parsed.reflection||{}),
        title:Object.assign(base.title,parsed.title||{})
      });
    }catch(error){
      return emptyState();
    }
  }

  function save(state){
    try{
      if(root.localStorage)root.localStorage.setItem(
        STORAGE_KEY,
        JSON.stringify(state)
      );
    }catch(error){}
  }

  function plain(value){
    return String(value||"")
      .replace(/<style\b[\s\S]*?<\/style>/gi," ")
      .replace(/<script\b[\s\S]*?<\/script>/gi," ")
      .replace(/<[^>]+>/g," ")
      .replace(/&nbsp;|&#160;/gi," ")
      .replace(/&amp;/gi,"&")
      .replace(/&lt;/gi,"<")
      .replace(/&gt;/gi,">")
      .replace(/\s+/g," ")
      .trim();
  }

  function operationText(operations){
    return (operations||[]).map(function(operation){
      if(!operation||typeof operation!=="object")return "";
      var parts=[String(operation.text||"")];
      if(Array.isArray(operation.items)){
        parts=parts.concat(operation.items.map(String));
      }
      return parts.filter(Boolean).join(" ");
    }).filter(Boolean).join(" ");
  }

  function features(text){
    var clean=plain(text);
    var sentences=clean
      .split(/[。！？!?；;\n]+/)
      .map(function(sentence){return sentence.trim();})
      .filter(Boolean);
    var lengths=sentences.map(function(sentence){
      return Array.from(sentence).length;
    });
    var average=lengths.length
      ?lengths.reduce(function(sum,value){return sum+value;},0)/
        lengths.length
      :0;
    var shortCount=lengths.filter(function(value){
      return value<=14;
    }).length;
    var longCount=lengths.filter(function(value){
      return value>=35;
    }).length;
    var humorMatches=clean.match(
      /哈哈|嘿嘿|居然|竟然|倒是|偏偏|俏皮|偷笑|好玩|有趣|[!！]/g
    );
    var reflectionMatches=clean.match(
      /后来|原来|其实|发现|觉得|也许|或许|明白|才懂|想起|回味|余韵/g
    );
    var cliches=CLICHES.filter(function(phrase){
      return clean.indexOf(phrase)>=0;
    });
    return {
      text:clean,
      sentenceCount:sentences.length,
      averageLength:Number(average.toFixed(2)),
      shortRatio:sentences.length
        ?Number((shortCount/sentences.length).toFixed(3))
        :0,
      longRatio:sentences.length
        ?Number((longCount/sentences.length).toFixed(3))
        :0,
      humorScore:Number(
        (humorMatches?humorMatches.length:0)/
          Math.max(1,sentences.length)
      ).toFixed(3),
      reflectionScore:Number(
        (reflectionMatches?reflectionMatches.length:0)/
          Math.max(1,sentences.length)
      ).toFixed(3),
      cliches:cliches
    };
  }

  function ensureModule(state,key){
    state.modules[key]=state.modules[key]||{
      accepted:0,
      rejected:0
    };
    return state.modules[key];
  }

  function updateStyle(state,styleId,outcome){
    var id=String(styleId||"").trim();
    if(!id)return;
    state.styles[id]=state.styles[id]||{
      accepted:0,
      rejected:0
    };
    if(outcome==="rejected")state.styles[id].rejected+=1;
    else state.styles[id].accepted+=1;
  }

  function updateTitle(state,titleText){
    var title=plain(titleText);
    if(!title)return;
    var length=Array.from(title).length;
    state.title.samples+=1;
    state.title.totalLength+=length;
    if(length<=10)state.title.concise+=1;
    if(/[？?]/.test(title))state.title.question+=1;
    if(/[，,]|像|似|风|光|夜|雨|花|海|河|山|云|月|日|路|梦/.test(title)){
      state.title.lyrical+=1;
    }
  }

  function recordDecision(input){
    var options=input&&typeof input==="object"?input:{};
    var outcome=options.outcome==="rejected"?"rejected":"accepted";
    var state=load();
    var operations=Array.isArray(options.operations)
      ?options.operations
      :[];
    var beforeText=plain(options.beforeHtml||options.beforeText||"");
    var afterCandidate=plain(options.afterHtml||options.afterText||"");
    var afterText=afterCandidate||operationText(operations);
    var sample=features(afterText||beforeText);
    if(sample.sentenceCount){
      var key=outcome==="rejected"?"rejected":"accepted";
      state.sentence[key+"Count"]+=1;
      state.sentence[key+"Length"]+=sample.averageLength;
      state.sentence[key+"Short"]+=sample.shortRatio;
      state.sentence[key+"Long"]+=sample.longRatio;
      state.humor[key+"Count"]+=1;
      state.humor[key+"Score"]+=Number(sample.humorScore)||0;
      state.reflection[key+"Count"]+=1;
      state.reflection[key+"Score"]+=Number(sample.reflectionScore)||0;
    }
    updateStyle(state,options.styleId,outcome);
    (operations||[]).forEach(function(operation){
      if(!operation||typeof operation!=="object")return;
      var component=String(
        operation.component||
        (operation.op==="set_component_role"?operation.role:"")
      );
      if(!component)return;
      var metric=ensureModule(state,component);
      if(outcome==="rejected")metric.rejected+=1;
      else metric.accepted+=1;
    });
    if(outcome==="rejected"){
      sample.cliches.forEach(function(phrase){
        state.avoidedCliches[phrase]=
          Number(state.avoidedCliches[phrase]||0)+1;
      });
    }
    updateTitle(state,options.titleText);
    state.events.push({
      at:Date.now(),
      outcome:outcome,
      styleId:String(options.styleId||""),
      averageLength:sample.averageLength,
      shortRatio:sample.shortRatio,
      longRatio:sample.longRatio,
      humorScore:Number(sample.humorScore)||0,
      reflectionScore:Number(sample.reflectionScore)||0,
      modules:operations.map(function(operation){
        return String(operation&&operation.component||"");
      }).filter(Boolean)
    });
    if(state.events.length>MAX_EVENTS){
      state.events=state.events.slice(-MAX_EVENTS);
    }
    save(state);
    return result(state);
  }

  function ratio(sum,count,fallback){
    return count>0?sum/count:fallback;
  }

  function result(state){
    var accepted=state.events.filter(function(event){
      return event&&event.outcome!=="rejected";
    }).length;
    var rejected=state.events.filter(function(event){
      return event&&event.outcome==="rejected";
    }).length;
    var acceptedSamples=Number(state.sentence.acceptedCount||0);
    var rejectedSamples=Number(state.sentence.rejectedCount||0);
    var averageAccepted=ratio(
      Number(state.sentence.acceptedLength||0),
      acceptedSamples,
      0
    );
    var averageRejected=ratio(
      Number(state.sentence.rejectedLength||0),
      rejectedSamples,
      0
    );
    var humorAccepted=ratio(
      Number(state.humor.acceptedScore||0),
      Number(state.humor.acceptedCount||0),
      0
    );
    var humorRejected=ratio(
      Number(state.humor.rejectedScore||0),
      Number(state.humor.rejectedCount||0),
      0
    );
    var reflectionAccepted=ratio(
      Number(state.reflection.acceptedScore||0),
      Number(state.reflection.acceptedCount||0),
      0
    );
    var reflectionRejected=ratio(
      Number(state.reflection.rejectedScore||0),
      Number(state.reflection.rejectedCount||0),
      0
    );
    var preferredModules=Object.keys(state.modules).filter(function(key){
      var value=state.modules[key]||{};
      return Number(value.accepted||0)>Number(value.rejected||0);
    }).sort(function(left,right){
      var a=state.modules[left]||{};
      var b=state.modules[right]||{};
      return Number(b.accepted||0)-Number(a.accepted||0);
    });
    var avoidedModules=Object.keys(state.modules).filter(function(key){
      var value=state.modules[key]||{};
      return Number(value.rejected||0)>=2&&
        Number(value.rejected||0)>Number(value.accepted||0);
    });
    var avoidedCliches=Object.keys(state.avoidedCliches||{})
      .filter(function(key){
        return Number(state.avoidedCliches[key]||0)>0;
      });
    return {
      samples:state.events.length,
      accepted,
      rejected,
      averageAcceptedLength:Number(averageAccepted.toFixed(1)),
      averageRejectedLength:Number(averageRejected.toFixed(1)),
      humorAccepted:Number(humorAccepted.toFixed(3)),
      humorRejected:Number(humorRejected.toFixed(3)),
      reflectionAccepted:Number(reflectionAccepted.toFixed(3)),
      reflectionRejected:Number(reflectionRejected.toFixed(3)),
      preferredModules:preferredModules,
      avoidedModules:avoidedModules,
      avoidedCliches:avoidedCliches,
      styles:state.styles,
      title:{
        samples:Number(state.title.samples||0),
        averageLength:Number(ratio(
          Number(state.title.totalLength||0),
          Number(state.title.samples||0),
          0
        ).toFixed(1)),
        conciseRatio:Number(ratio(
          Number(state.title.concise||0),
          Number(state.title.samples||0),
          0
        ).toFixed(2)),
        questionRatio:Number(ratio(
          Number(state.title.question||0),
          Number(state.title.samples||0),
          0
        ).toFixed(2)),
        lyricalRatio:Number(ratio(
          Number(state.title.lyrical||0),
          Number(state.title.samples||0),
          0
        ).toFixed(2))
      }
    };
  }

  function guidance(){
    var state=load();
    if(!state.events.length)return "";
    var value=result(state);
    var notes=[];
    if(value.accepted>0){
      if(value.averageAcceptedLength&&value.averageAcceptedLength<18){
        notes.push("句子偏短、利落");
      }else if(value.averageAcceptedLength>32){
        notes.push("更能接受较长、舒展的句子");
      }else{
        notes.push("长短句节奏较均衡");
      }
      if(value.humorAccepted>=0.12&&
         value.humorAccepted>=value.humorRejected){
        notes.push("可以少量俏皮幽默");
      }
      if(value.humorRejected>=0.18&&
         value.humorRejected>value.humorAccepted){
        notes.push("少用俏皮话，保持克制");
      }
      if(value.reflectionAccepted>=0.2&&
         value.reflectionAccepted>=value.reflectionRejected){
        notes.push("可保留一点有根据的思考余韵");
      }
      if(value.reflectionRejected>=0.2&&
         value.reflectionRejected>value.reflectionAccepted){
        notes.push("更偏具体平实，少讲道理");
      }
    }
    var styles=Object.keys(value.styles||{}).map(function(id){
      var metric=value.styles[id]||{};
      return {
        id:id,
        score:Number(metric.accepted||0)-Number(metric.rejected||0)
      };
    }).filter(function(item){return item.score!==0;})
      .sort(function(left,right){return right.score-left.score;});
    if(styles.length){
      notes.push("风格反馈："+styles.slice(0,3).map(function(item){
        return item.id+(item.score>0?" +"+item.score:" "+item.score);
      }).join("、"));
    }
    if(value.preferredModules.length){
      notes.push("常用模块："+value.preferredModules.slice(0,4).map(function(id){
        return COMPONENT_LABELS[id]||id;
      }).join("、"));
    }
    if(value.avoidedModules.length){
      notes.push("少用模块："+value.avoidedModules.slice(0,3).map(function(id){
        return COMPONENT_LABELS[id]||id;
      }).join("、"));
    }
    if(value.avoidedCliches.length){
      notes.push("避用套话："+value.avoidedCliches.slice(0,4).join("、"));
    }
    if(value.title.samples>0){
      if(value.title.conciseRatio>=0.6)notes.push("标题偏简洁");
      if(value.title.questionRatio>=0.5)notes.push("标题可用自然问句");
      if(value.title.lyricalRatio>=0.5)notes.push("标题可带一点画面感");
    }
    return notes.length
      ?"作者表达偏好（只来自用户明确的 Apply / Cancel 选择，与本次明确指令冲突时以本次指令为准）："+
        notes.join("；")+"。不要直接说出这些偏好，也不要机械模仿。"
      :"";
  }

  function summary(){
    var state=load();
    return result(state);
  }

  function forget(){
    var state=emptyState();
    save(state);
    return result(state);
  }

  root.XiaoyingExpressionStyle={
    recordDecision:recordDecision,
    guidance:guidance,
    summary:summary,
    forget:forget,
    storageKey:STORAGE_KEY
  };
})();
