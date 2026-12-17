(function(root){
  var tasks=Object.freeze([
    Object.freeze({
      id:"editor",
      label:"Post editor",
      required:Object.freeze(["structured_output"])
    }),
    Object.freeze({
      id:"summary",
      label:"Quick summary",
      required:Object.freeze(["structured_output"])
    }),
    Object.freeze({
      id:"document",
      label:"Documents",
      required:Object.freeze(["structured_output"])
    }),
    Object.freeze({
      id:"ying",
      label:"Ying tools",
      required:Object.freeze(["structured_output","tool_calling"])
    }),
    Object.freeze({
      id:"ying_vision",
      label:"Ying with images",
      required:Object.freeze([
        "structured_output",
        "tool_calling",
        "vision"
      ])
    }),
    Object.freeze({
      id:"image",
      label:"Image tasks",
      required:Object.freeze(["vision"])
    })
  ]);
  function taskById(id){
    var needle=String(id||"");
    return tasks.find(function(task){return task.id===needle})||null;
  }
  function capabilityLabels(profile){
    var values=Array.isArray(profile&&profile.capabilities)
      ?profile.capabilities
      :[];
    var labels=[];
    if(values.indexOf("structured_output")>=0)labels.push("Structured");
    if(values.indexOf("tool_calling")>=0)labels.push("Tools");
    if(values.indexOf("vision")>=0)labels.push("Vision");
    return labels;
  }
  function supportsTask(profile,task){
    if(!profile||profile.available!==true||!task)return false;
    var capabilities=Array.isArray(profile.capabilities)
      ?profile.capabilities
      :[];
    return task.required.every(function(capability){
      return capabilities.indexOf(capability)>=0;
    });
  }
  function runtimeModels(catalog,runtime){
    runtime=runtime||{};
    var profiles=Array.isArray(catalog&&catalog.profiles)
      ?catalog.profiles.slice()
      :[];
    var locals=[];
    if(runtime.localModel&&typeof runtime.localModel==="object"){
      locals.push(runtime.localModel);
    }
    if(Array.isArray(runtime.localModels)){
      locals=locals.concat(runtime.localModels);
    }
    locals.forEach(function(model){
      if(!model||typeof model!=="object")return;
      var id=String(model.id||"");
      if(!id||profiles.some(function(profile){
        return String(profile&&profile.id||"")===id;
      }))return;
      profiles.push(model);
    });
    return profiles;
  }
  function effectiveProfileForTask(catalog,id,runtime){
    var task=taskById(id);
    if(!task)return null;
    catalog=catalog||{};
    var profiles=runtimeModels(catalog,runtime);
    var routes=catalog.taskRoutes||{};
    var explicitId=String(routes[task.id]||"");
    var explicit=profiles.find(function(profile){
      return String(profile&&profile.id||"")===explicitId;
    });
    if(explicit&&supportsTask(explicit,task))return explicit;
    var preferredId=String(catalog.preferredProfileId||"");
    var preferred=profiles.find(function(profile){
      return String(profile&&profile.id||"")===preferredId;
    });
    if(preferred&&supportsTask(preferred,task))return preferred;
    return profiles.find(function(profile){
      return supportsTask(profile,task);
    })||null;
  }
  function enabledSkill(item){
    return !!item&&item.enabled===true&&item.revoked!==true;
  }
  function enabledMcp(item){
    return !!item&&item.enabled!==false&&item.revoked!==true;
  }
  function toolCount(item){
    if(Number(item&&item.toolCount)>0)return Number(item.toolCount);
    return Array.isArray(item&&item.allowedTools)
      ?item.allowedTools.length
      :0;
  }
  function runtimeCapabilityState(runtime,catalog){
    runtime=runtime||{};
    var profiles=runtimeModels(catalog,runtime);
    var skills=Array.isArray(runtime.skills)?runtime.skills:[];
    var mcp=Array.isArray(runtime.mcp)?runtime.mcp:[];
    var activeSkills=skills.filter(enabledSkill);
    var activeMcp=mcp.filter(enabledMcp);
    var yingProfile=effectiveProfileForTask(catalog,"ying",runtime);
    return {
      modelsAvailable:profiles.filter(function(profile){
        return profile&&profile.available===true;
      }).length,
      modelsTotal:profiles.length,
      yingReady:!!yingProfile,
      yingProfileId:yingProfile?String(yingProfile.id||""):"",
      yingProfileLabel:yingProfile
        ?String(yingProfile.label||yingProfile.id||"")
        :"",
      skillsEnabled:activeSkills.length,
      skillsTotal:skills.length,
      mcpEnabled:activeMcp.length,
      mcpTotal:mcp.length,
      enabledTools:activeSkills.reduce(function(total,item){
        return total+toolCount(item);
      },0)+activeMcp.reduce(function(total,item){
        return total+toolCount(item);
      },0)
    };
  }
  function resolveTaskCapabilities(catalog,runtime,id){
    var task=taskById(id);
    if(!task){
      return {
        task:null,
        profile:null,
        modelReady:false,
        toolSources:0,
        blockers:["task"]
      };
    }
    var profile=effectiveProfileForTask(catalog,id,runtime);
    var capabilities=Array.isArray(profile&&profile.capabilities)
      ?profile.capabilities
      :[];
    var blockers=task.required.filter(function(capability){
      return capabilities.indexOf(capability)<0;
    });
    runtime=runtime||{};
    var skills=(Array.isArray(runtime.skills)?runtime.skills:[])
      .filter(enabledSkill);
    var mcp=(Array.isArray(runtime.mcp)?runtime.mcp:[])
      .filter(enabledMcp);
    var toolSources=skills.length+mcp.length+
      (runtime.builtinTools===true?1:0);
    if(
      task.required.indexOf("tool_calling")>=0&&
      toolSources===0
    ){
      blockers.push("tools");
    }
    var modelReady=!!profile&&task.required.every(function(capability){
      return capabilities.indexOf(capability)>=0;
    });
    return {
      task:task,
      profile:profile,
      modelReady:modelReady,
      toolSources:toolSources,
      blockers:blockers,
      ready:modelReady&&blockers.length===0
    };
  }
  root.XiaoyingCapabilityRules={
    tasks:tasks,
    taskById:taskById,
    capabilityLabels:capabilityLabels,
    supportsTask:supportsTask,
    runtimeModels:runtimeModels,
    effectiveProfileForTask:effectiveProfileForTask,
    runtimeCapabilityState:runtimeCapabilityState,
    resolveTaskCapabilities:resolveTaskCapabilities
  };
})(typeof window!=="undefined"?window:globalThis);
