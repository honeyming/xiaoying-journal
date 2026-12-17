(function(root){
  var feedbackKey="xiaoying-related-memory-feedback-v1";
  function loadFeedback(storage,now){
    var parsed={};
    try{
      parsed=JSON.parse(
        storage&&storage.getItem(feedbackKey)||"{}"
      );
    }catch(error){}
    if(!parsed||typeof parsed!=="object")parsed={};
    var cutoff=Number(now||Date.now())-180*24*60*60*1000;
    var kept={};
    Object.keys(parsed).forEach(function(key){
      if(Number(parsed[key])>=cutoff)kept[key]=Number(parsed[key]);
    });
    return kept;
  }
  function saveFeedback(storage,feedback){
    var entries=Object.keys(feedback||{})
      .map(function(key){return [key,Number(feedback[key])||0]})
      .sort(function(left,right){return right[1]-left[1]})
      .slice(0,500);
    var kept={};
    entries.forEach(function(entry){kept[entry[0]]=entry[1]});
    try{
      storage&&storage.setItem(feedbackKey,JSON.stringify(kept));
    }catch(error){}
    return kept;
  }
  function pairKey(entryId,candidateId){
    return String(entryId||"")+"|"+String(candidateId||"");
  }
  function nearestCardIndex(cards,scrollLeft,clientWidth){
    if(!cards||!cards.length)return 0;
    var viewportCenter=Number(scrollLeft||0)+Number(clientWidth||0)/2;
    var closest=0;
    var closestDistance=Infinity;
    Array.prototype.forEach.call(cards,function(card,index){
      var center=Number(card.offsetLeft||0)+Number(card.offsetWidth||0)/2;
      var distance=Math.abs(center-viewportCenter);
      if(distance<closestDistance){
        closest=index;
        closestDistance=distance;
      }
    });
    return closest;
  }
  root.XiaoyingRelatedMemoryRules={
    feedbackKey:feedbackKey,
    loadFeedback:loadFeedback,
    saveFeedback:saveFeedback,
    pairKey:pairKey,
    nearestCardIndex:nearestCardIndex
  };
})(typeof window!=="undefined"?window:globalThis);
