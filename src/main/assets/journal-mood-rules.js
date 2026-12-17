(function(root){
  "use strict";

  var SLOTS=Object.freeze([
    {id:"morning",en:"Morning",start:300,end:659},
    {id:"noon",en:"Noon",start:660,end:839},
    {id:"afternoon",en:"Afternoon",start:840,end:1079},
    {id:"evening",en:"Evening",start:1080,end:1319},
    {id:"bedtime",en:"Bedtime",start:1320,end:299}
  ]);
  var SCALE=Object.freeze([
    {value:-3,en:"Deeply low"},
    {value:-2,en:"Heavy"},
    {value:-1,en:"Low"},
    {value:0,en:"Baseline"},
    {value:1,en:"Light"},
    {value:2,en:"Uplifted"},
    {value:3,en:"Thriving"}
  ]);
  var FEEDBACK=Object.freeze({
    above:[
      "Let this one stay.",
      "A small lift for today.",
      "Stay with this good moment.",
      "A little light, just for now."
    ],
    baseline:[
      "Steady is good too.",
      "Right where you are is okay.",
      "A calm middle is still yours.",
      "Nothing to force today."
    ],
    below:[
      "Take it slow.",
      "Be a little gentler with now.",
      "Small steps still count.",
      "You can pause here."
    ],
    veryLow:[
      "You don’t have to rush.",
      "Just breathe for now.",
      "Stay close to something soft.",
      "This moment can be heavy."
    ],
    anxiety:[
      "One thing at a time.",
      "Slow the next breath.",
      "Not every thought needs solving now.",
      "Stay with what is in front of you."
    ],
    tired:[
      "Rest is allowed.",
      "You can do less for now.",
      "Tired is not a failure.",
      "Let your body set the pace."
    ],
    bedtime:[
      "Let today settle.",
      "Set the day down gently.",
      "You did enough for today.",
      "Let the night be soft."
    ],
    bedtimeLow:[
      "Be gentle with tonight.",
      "Let the day end here.",
      "You don’t have to fix tonight.",
      "Rest first, the rest can wait."
    ]
  });

  function pad2(value){
    return String(value).padStart(2,"0");
  }

  function localDateKey(date){
    var effective=new Date(date.getTime());
    return effective.getFullYear()+"-"+pad2(effective.getMonth()+1)+"-"+
      pad2(effective.getDate());
  }

  function localTimeKey(date){
    return pad2(date.getHours())+":"+pad2(date.getMinutes());
  }

  function slotForDate(date){
    var minutes=date.getHours()*60+date.getMinutes();
    for(var i=0;i<SLOTS.length;i+=1){
      var slot=SLOTS[i];
      if(slot.start<=slot.end){
        if(minutes>=slot.start&&minutes<=slot.end)return slot;
      }else if(minutes>=slot.start||minutes<=slot.end){
        return slot;
      }
    }
    return SLOTS[0];
  }

  function slotById(id){
    return SLOTS.find(function(slot){return slot.id===id;})||SLOTS[0];
  }

  function scaleForValue(value){
    var level=levelForValue(value);
    return SCALE.find(function(item){return item.value===level;})||SCALE[3];
  }

  function levelForValue(value){
    var numeric=Number(value);
    if(!Number.isFinite(numeric))return 0;
    return Math.max(-3,Math.min(3,Math.round(numeric)));
  }

  function median(values){
    var clean=(values||[]).map(Number).filter(Number.isFinite)
      .sort(function(a,b){return a-b;});
    if(!clean.length)return null;
    var middle=Math.floor(clean.length/2);
    return clean.length%2
      ?clean[middle]
      :(clean[middle-1]+clean[middle])/2;
  }

  function shiftDateKey(dateKey,days){
    var parts=String(dateKey||"").split("-").map(Number);
    var value=new Date(Date.UTC(parts[0],parts[1]-1,parts[2]+days));
    return value.getUTCFullYear()+"-"+pad2(value.getUTCMonth()+1)+"-"+
      pad2(value.getUTCDate());
  }

  function canonicalItem(item){
    if(!item||typeof item!=="object")return item;
    var normalized=Object.assign({},item);
    var recorded=Number(item.recorded_at_ms);
    if(Number.isFinite(recorded)&&recorded>0){
      var date=new Date(recorded);
      var naturalDate=localDateKey(date);
      var storedDate=String(item.local_date||"");
      var storedTime=String(item.local_time||"");
      var legacyEarly=storedDate===shiftDateKey(naturalDate,-1)&&
        /^0[0-4]:\d{2}$/.test(storedTime);
      if(!storedDate||legacyEarly){
        normalized.local_date=naturalDate;
        normalized.local_time=localTimeKey(date);
        normalized.slot=slotForDate(date).id;
      }
    }
    return normalized;
  }

  function normalizedItems(items){
    return (Array.isArray(items)?items:[]).map(canonicalItem).filter(function(item){
      return item&&Number(item.value)>=-5&&Number(item.value)<=5&&
        /^\d{4}-\d{2}-\d{2}$/.test(String(item.local_date||""))&&
        SLOTS.some(function(slot){return slot.id===item.slot;});
    }).map(function(item){
      return Object.assign({},item,{value:levelForValue(item.value)});
    });
  }

  function baselineFor(items,beforeDateKey,slotId){
    var start=shiftDateKey(beforeDateKey,-28);
    var selected=normalizedItems(items).filter(function(item){
      return item.local_date>=start&&item.local_date<beforeDateKey&&
        (!slotId||item.slot===slotId);
    });
    var days=new Set(selected.map(function(item){
      return item.local_date;
    })).size;
    if(days<3){
      return {value:null,days:days,samples:selected.length,confidence:"forming"};
    }
    return {
      value:median(selected.map(function(item){return Number(item.value);})),
      days:days,
      samples:selected.length,
      confidence:days>=7?"steady":"early"
    };
  }

  function overallBaseline(items,beforeDateKey){
    return baselineFor(items,beforeDateKey,"");
  }

  function statusFor(value,baseline){
    if(baseline===null||baseline===undefined)return "forming";
    var difference=Number(value)-Number(baseline);
    if(difference>=0.75)return "above";
    if(difference<=-0.75)return "below";
    return "baseline";
  }

  function statusCopy(status){
    if(status==="above")return "above your baseline";
    if(status==="below")return "below your baseline";
    if(status==="baseline")return "near your baseline";
    return "baseline is taking shape";
  }

  function buildDayModel(items,dateKey,nowMillis){
    var clean=normalizedItems(items);
    var now=new Date(Number(nowMillis)||Date.now());
    var todayDateKey=localDateKey(now);
    var selectedDateKey=/^\d{4}-\d{2}-\d{2}$/.test(String(dateKey||""))
      ?String(dateKey)
      :todayDateKey;
    var currentSlot=selectedDateKey===todayDateKey
      ?slotForDate(now).id
      :"";
    var today=clean.filter(function(item){
      return item.local_date===selectedDateKey;
    });
    var events=today.slice().sort(function(a,b){
      return Number(a.recorded_at_ms)-Number(b.recorded_at_ms);
    }).map(function(item){
      var baseline=baselineFor(clean,selectedDateKey,item.slot).value;
      return {
        id:String(item.id||""),
        value:Number(item.value),
        slot:String(item.slot||""),
        localDate:String(item.local_date||""),
        localTime:String(item.local_time||""),
        recordedAt:Number(item.recorded_at_ms)||0,
        note:String(item.note||""),
        baseline:baseline,
        status:statusFor(Number(item.value),baseline)
      };
    });
    var points=SLOTS.map(function(slot){
      var rows=today.filter(function(item){return item.slot===slot.id;})
        .sort(function(a,b){
          return Number(a.recorded_at_ms)-Number(b.recorded_at_ms);
        });
      var values=rows.map(function(item){return Number(item.value);});
      var baseline=baselineFor(clean,selectedDateKey,slot.id);
      var value=values.length?median(values):null;
      return {
        slot:slot.id,
        labelEn:slot.en,
        value:value,
        samples:values.length,
        values:values,
        baseline:baseline.value,
        confidence:baseline.confidence,
        status:value===null?"empty":statusFor(value,baseline.value),
        current:slot.id===currentSlot
      };
    });
    return {
      dateKey:selectedDateKey,
      currentSlot:currentSlot,
      points:points,
      events:events,
      overallBaseline:overallBaseline(clean,selectedDateKey),
      todayCount:today.length,
      count:today.length
    };
  }

  function buildTodayModel(items,nowMillis){
    var now=new Date(Number(nowMillis)||Date.now());
    return buildDayModel(items,localDateKey(now),nowMillis);
  }

  function relativeDayLabel(dateKey,endDateKey){
    var selected=String(dateKey||"").split("-").map(Number);
    var end=String(endDateKey||"").split("-").map(Number);
    if(selected.length!==3||end.length!==3)return "";
    var offset=Math.round((
      Date.UTC(end[0],end[1]-1,end[2])-
      Date.UTC(selected[0],selected[1]-1,selected[2])
    )/86400000);
    if(offset===0)return "Today";
    if(offset===1)return "Yesterday";
    if(offset===2)return "2 days ago";
    return "";
  }

  function localMinutes(timeKey){
    var parts=String(timeKey||"00:00").split(":").map(Number);
    return Math.max(0,Math.min(1439,(parts[0]||0)*60+(parts[1]||0)));
  }

  function buildTrendModel(items,nowMillis,rangeDays){
    var clean=normalizedItems(items);
    var days=Math.max(3,Math.min(30,Number(rangeDays)||3));
    var endKey=localDateKey(new Date(Number(nowMillis)||Date.now()));
    var lanes=[];
    for(var offset=days-1;offset>=0;offset-=1){
      var dateKey=shiftDateKey(endKey,-offset);
      var dayItems=clean.filter(function(item){
        return item.local_date===dateKey;
      });
      dayItems.sort(function(a,b){
        return Number(a.recorded_at_ms)-Number(b.recorded_at_ms);
      });
      var baseline=overallBaseline(clean,dateKey);
      var points=dayItems.map(function(item){
        var value=levelForValue(item.value);
        var slotBaseline=baselineFor(clean,dateKey,item.slot).value;
        var personalBaseline=slotBaseline===null?baseline.value:slotBaseline;
        return {
          id:String(item.id||""),
          value:value,
          localTime:String(item.local_time||""),
          progress:localMinutes(item.local_time)/1440,
          recordedAt:Number(item.recorded_at_ms)||0,
          note:String(item.note||""),
          status:statusFor(value,personalBaseline)
        };
      });
      lanes.push({
        dateKey:dateKey,
        labelEn:relativeDayLabel(dateKey,endKey),
        count:points.length,
        points:points,
        raw:points.length?median(points.map(function(point){
          return point.value;
        })):null,
        baseline:baseline.value,
        confidence:baseline.confidence
      });
    }
    return {
      days:days,
      endDateKey:endKey,
      lanes:lanes,
      hasData:lanes.some(function(lane){return lane.points.length>0;}),
      overallBaseline:overallBaseline(clean,endKey)
    };
  }

  function phraseIndex(seed,length){
    var text=String(seed||"");
    var hash=0;
    for(var i=0;i<text.length;i+=1){
      hash=((hash*31)+text.charCodeAt(i))>>>0;
    }
    return hash%length;
  }

  function feedbackFor(item,baselineValue,seed){
    var value=Number(item&&item.value);
    var slot=String(item&&item.slot||"morning");
    var slotBaseline=baselineValue&&typeof baselineValue==="object"
      ?baselineValue.value
      :baselineValue;
    var state=statusFor(value,slotBaseline===undefined?null:slotBaseline);
    var hasBaseline=slotBaseline!==null&&slotBaseline!==undefined;
    var pool="baseline";
    var words=String(item&&item.note||"").toLowerCase();
    if(/anxiet|anxious|\banx\b|\bpanic\b/.test(words)){
      pool="anxiety";
    }else if(slot==="bedtime"&&value<0){
      pool="bedtimeLow";
    }else if(slot==="bedtime"){
      pool="bedtime";
    }else if(/tired|exhaust/.test(words)){
      pool="tired";
    }else if(value<=-3&&(!hasBaseline||state==="below")){
      pool="veryLow";
    }else if(state==="above"||(state==="forming"&&value>0)){
      pool="above";
    }else if(state==="below"||(state==="forming"&&value<0)){
      pool="below";
    }
    var phrases=FEEDBACK[pool]||FEEDBACK.baseline;
    var index=phraseIndex(
      seed||[item&&item.id,item&&item.recorded_at_ms,value,slot].join(":"),
      phrases.length
    );
    return {
      pool:pool,
      state:state,
      english:phrases[index]
    };
  }

  root.XiaoyingMoodRules=Object.freeze({
    SLOTS:SLOTS,
    SCALE:SCALE,
    FEEDBACK:FEEDBACK,
    localDateKey:localDateKey,
    localTimeKey:localTimeKey,
    slotForDate:slotForDate,
    slotById:slotById,
    canonicalItem:canonicalItem,
    levelForValue:levelForValue,
    scaleForValue:scaleForValue,
    shiftDateKey:shiftDateKey,
    median:median,
    baselineFor:baselineFor,
    overallBaseline:overallBaseline,
    statusFor:statusFor,
    statusCopy:statusCopy,
    buildDayModel:buildDayModel,
    buildTodayModel:buildTodayModel,
    buildTrendModel:buildTrendModel,
    relativeDayLabel:relativeDayLabel,
    feedbackFor:feedbackFor
  });
})(typeof window!=="undefined"?window:globalThis);
