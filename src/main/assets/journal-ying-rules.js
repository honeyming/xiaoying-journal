(function(root){
  var pendingStatuses=Object.freeze([
    "queued",
    "running",
    "blocked"
  ]);
  var actions=Object.freeze({
    create_reminder:"Set reminder",
    create_task:"Create task",
    export_html:"Export HTML",
    export_markdown:"Export Markdown",
    stage_new_note:"Open draft",
    create_memory_album:"Create Memory",
    capture_web_style:"Save link template",
    capture_style_reference:"Save reference",
    stage_delete_note:"Delete note",
    create_calendar_event:"Add calendar event",
    delete_calendar_event:"Delete calendar event",
    complete_task:"Complete task",
    delete_task:"Delete task",
    image_edit:"Edit image",
    image_extract_text:"Extract text",
    image_ai:"Process with AI",
    image_enhance:"Enhance image",
    image_sticker:"Create sticker",
    image_remember:"Remember image",
    media_transcribe:"Transcribe media",
    workspace_delete:"Delete workspace item",
    workspace_terminal:"Run terminal command",
    knowledge_remove:"Remove knowledge source",
    experience_forget:"Delete working rule",
    memory_forget:"Forget memory",
    skill_remove:"Uninstall Skill",
    mcp_remove:"Remove MCP server"
  });
  function isPendingTask(task){
    return !!task&&pendingStatuses.indexOf(String(task.status||""))>=0;
  }
  function tasksForDisplay(tasks){
    var values=Array.isArray(tasks)?tasks.slice():[];
    return values.filter(isPendingTask).concat(values.filter(function(task){
      return !isPendingTask(task);
    }));
  }
  function toolLabel(tool){
    return String(tool||"Tool")
      .replace(/_/g," ")
      .replace(/\b\w/g,function(letter){return letter.toUpperCase()});
  }
  function stagedActionLabel(tool){
    return actions[String(tool||"")]||"";
  }
  function qualityLabel(metrics){
    if(!metrics||!Number(metrics.samples))return "No history";
    var success=Math.round((Number(metrics.successRate)||0)*100);
    var seconds=Math.max(0,Number(metrics.averageSeconds)||0);
    var duration=seconds<1
      ?"<1s"
      :(seconds<60
        ?Math.round(seconds)+"s"
        :Math.floor(seconds/60)+"m "+
          Math.round(seconds%60)+"s");
    return success+"% · "+duration;
  }
  function versionParts(value){
    return String(value||"")
      .split(/[^0-9]+/)
      .filter(Boolean)
      .map(function(part){return Number(part)||0});
  }
  function catalogUpdateAvailable(candidate,installed){
    if(!String(candidate||"").trim()||!String(installed||"").trim()){
      return false;
    }
    if(String(candidate).trim()===String(installed).trim())return false;
    var left=versionParts(candidate);
    var right=versionParts(installed);
    if(!left.length||!right.length)return false;
    var count=Math.max(left.length,right.length);
    for(var index=0;index<count;index+=1){
      var a=left[index]||0;
      var b=right[index]||0;
      if(a!==b)return a>b;
    }
    return false;
  }
  root.XiaoyingYingRules={
    pendingStatuses:pendingStatuses,
    isPendingTask:isPendingTask,
    tasksForDisplay:tasksForDisplay,
    toolLabel:toolLabel,
    stagedActionLabel:stagedActionLabel,
    qualityLabel:qualityLabel,
    catalogUpdateAvailable:catalogUpdateAvailable
  };
})(typeof window!=="undefined"?window:globalThis);
