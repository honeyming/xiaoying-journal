(function(root){
  function sortEntries(items,order){
    return (items||[]).slice().sort(function(left,right){
      var pinned=Number(right&&right.is_pinned===true)-
        Number(left&&left.is_pinned===true);
      if(pinned)return pinned;
      var leftTime=Date.parse(left&&left.created_at_utc||"")||0;
      var rightTime=Date.parse(right&&right.created_at_utc||"")||0;
      return order==="oldest"
        ?leftTime-rightTime
        :rightTime-leftTime;
    });
  }
  function entryTextLength(item){
    var text=String(item&&item.body||"").trim();
    if(!text){
      text=String(item&&item.body_html||"").replace(/<[^>]*>/g," ");
    }
    return text
      .replace(/:::[^\n]*/g," ")
      .replace(/!\[[^\]]*]\([^)]*\)/g," ")
      .replace(/attachment:[^\s)]+/g," ")
      .replace(/[#>*_`~\-\[\]()]/g," ")
      .replace(/\s+/g,"")
      .length;
  }
  function latestByDate(items, order, minimumTextLength){
    var latest={};
    var candidates=(items||[]).slice();
    if(Number(minimumTextLength||0)>0){
      var textItems=candidates.filter(function(item){
        return entryTextLength(item)>=Number(minimumTextLength);
      });
      if(textItems.length)candidates=textItems;
    }
    candidates.forEach(function(item,index){
      var date=String(item&&item.local_date||"");
      if(!date)return;
      var time=Date.parse(item.created_at_utc||"")||0;
      var current=latest[date];
      if(
        !current||
        time>current.time||
        (
          time===current.time&&
          (
            order==="newest"
              ?index<current.index
              :order==="oldest"
                ?index>current.index
                :String(item.id||"")>String(current.id||"")
          )
        )
      ){
        latest[date]={
          id:String(item&&item.id||""),
          time:time,
          index:index
        };
      }
    });
    return Object.keys(latest).reduce(function(result,date){
      result[date]={
        id:latest[date].id,
        time:latest[date].time
      };
      return result;
    },{});
  }
  root.XiaoyingTimelineRules={
    sortEntries:sortEntries,
    entryTextLength:entryTextLength,
    latestByDate:latestByDate
  };
})(typeof window!=="undefined"?window:globalThis);
