(function(){
  "use strict";

  var ROLES={
    image:"image",
    video:"video",
    voice:"voice",
    music:"music",
    file:"file"
  };
  var FILTER_ROLES={
    photos:"image",
    videos:"video",
    voice:"voice",
    music:"music",
    files:"file"
  };

  function text(value){
    return String(value==null?"":value);
  }

  function inferRole(entry,file){
    var declared=text(file.media_role).trim().toLowerCase();
    if(ROLES[declared])return declared;
    var mime=text(file.mime_type).trim().toLowerCase();
    if(mime.indexOf("image/")===0)return "image";
    if(mime.indexOf("video/")===0)return "video";
    if(mime.indexOf("audio/")===0){
      var name=text(file.file_name).toLowerCase();
      if(
        text(entry.kind).toLowerCase()==="voice"||
        /(^|[-_ ])(voice|recording|record|录音)([-_. ]|$)/.test(name)
      ){
        return "voice";
      }
      return "music";
    }
    return "file";
  }

  function referenceLocations(file){
    var locations=file&&Array.isArray(file.media_reference_locations)
      ?file.media_reference_locations
      :[];
    return locations.map(text).filter(Boolean);
  }

  function dimensions(file){
    var width=Math.max(0,Number(file&&file.width)||0);
    var height=Math.max(0,Number(file&&file.height)||0);
    return width>0&&height>0?width+" x "+height:"";
  }

  function needsCheck(item,options){
    var includeDeferred=options&&options.includeDeferred===true;
    return item.duplicateContent ||
      item.transferState==="needs_attention" ||
      item.transferState==="failed" ||
      (includeDeferred&&item.transferState==="local");
  }

  function collect(entries){
    var items=[];
    (Array.isArray(entries)?entries:[]).forEach(function(entry){
      var attachments=Array.isArray(entry&&entry.attachments)
        ?entry.attachments
        :[];
      attachments.forEach(function(file){
        var id=text(file&&file.id).trim();
        if(!id)return;
        var localPath=text(
          file.cached_path||file.local_path
        ).trim();
        var name=text(file.file_name||"Attachment");
        var mime=text(file.mime_type||"application/octet-stream");
        var tags=Array.isArray(entry.tags)
          ?entry.tags.map(text).join(" ")
          :text(entry.tags);
        var transferState=text(file.transfer_state).trim().toLowerCase();
        var duplicateContent=file.duplicate_content===true;
        var entryText=text(
          entry&&(entry.transcript||entry.body)
        ).trim();
        var entryTitle=text(entry&&entry.title).trim()||
          entryText.split(/\r?\n/)[0].trim().slice(0,80)||
          name;
        items.push({
          id:id,
          entryId:text(entry.id),
          clientEntryId:text(entry.client_entry_id),
          date:text(entry.local_date),
          createdAt:Date.parse(text(entry.created_at_utc))||0,
          role:inferRole(entry,file),
          name:name,
          mime:mime,
          file:file,
          localPath:localPath,
          local:!!localPath,
          size:Math.max(0,Number(file.byte_size)||0),
          width:Math.max(0,Number(file.width)||0),
          height:Math.max(0,Number(file.height)||0),
          orientation:Number(file.orientation)||0,
          sha256:text(file.content_sha256||file.sha256),
          transferState:transferState,
          uploadedBytes:Math.max(
            0,
            Number(file.uploaded_bytes)||0
          ),
          duplicateContent:duplicateContent,
          duplicateOfAttachmentId:text(
            file.duplicate_of_attachment_id
          ),
          deferred:transferState==="local",
          referenceCount:Math.max(
            0,
            Number(file.media_reference_count)||0
          ),
          referenceLocations:referenceLocations(file),
          entryKind:text(entry.kind),
          entryTitle:entryTitle,
          entryText:entryText,
          searchText:[
            entry.body,
            entry.transcript,
            tags,
            name,
            mime,
            file.media_role
          ].map(text).join(" ").toLowerCase()
        });
      });
    });
    return items.sort(function(left,right){
      if(left.createdAt!==right.createdAt){
        return right.createdAt-left.createdAt;
      }
      return left.name.localeCompare(right.name);
    });
  }

  function filter(items,role,query,options){
    var wanted=FILTER_ROLES[text(role).toLowerCase()]||
      text(role).toLowerCase();
    var needle=text(query).trim().toLowerCase();
    return (Array.isArray(items)?items:[]).filter(function(item){
      if(wanted==="attention"){
        if(!needsCheck(item,options))return false;
        return !needle||item.searchText.indexOf(needle)!==-1;
      }
      if(wanted&&wanted!=="all"&&item.role!==wanted)return false;
      return !needle||item.searchText.indexOf(needle)!==-1;
    });
  }

  function voiceQueue(items,query,options){
    return filter(items,"voice",query,options);
  }

  function adjacent(items,currentId,delta){
    var queue=Array.isArray(items)?items:[];
    var id=text(currentId);
    var current=queue.findIndex(function(item){
      return text(item.id)===id;
    });
    if(current<0||!queue.length){
      return {index:-1,item:null};
    }
    var next=current+(Number(delta)<0?-1:1);
    if(next<0||next>=queue.length){
      return {index:-1,item:null};
    }
    return {index:next,item:queue[next]};
  }

  function group(items){
    var grouped=Object.create(null);
    (Array.isArray(items)?items:[]).forEach(function(item){
      var date=item.date||"Undated";
      if(!grouped[date])grouped[date]=[];
      grouped[date].push(item);
    });
    return Object.keys(grouped).sort(function(left,right){
      if(left==="Undated")return 1;
      if(right==="Undated")return -1;
      return right.localeCompare(left);
    }).map(function(date){
      return {date:date,items:grouped[date]};
    });
  }

  function summary(items,options){
    var counts={image:0,video:0,voice:0,music:0,file:0};
    var bytes=0;
    var local=0;
    var attention=0;
    (Array.isArray(items)?items:[]).forEach(function(item){
      counts[item.role]=(counts[item.role]||0)+1;
      bytes+=item.size||0;
      if(item.local)local+=1;
      if(needsCheck(item,options))attention+=1;
    });
    return {
      total:Array.isArray(items)?items.length:0,
      local:local,
      attention:attention,
      bytes:bytes,
      counts:counts
    };
  }

  function provenance(items){
    var locations=[];
    var seen=Object.create(null);
    var references=0;
    (Array.isArray(items)?items:[]).forEach(function(item){
      references+=Math.max(0,Number(item.referenceCount)||0);
      (item.referenceLocations||[]).forEach(function(location){
        var value=text(location).trim();
        if(!value||seen[value])return;
        seen[value]=true;
        locations.push(value);
      });
    });
    return {references:references,locations:locations};
  }

  window.XiaoyingMediaCenter=Object.freeze({
    adjacent:adjacent,
    collect:collect,
    dimensions:dimensions,
    filter:filter,
    group:group,
    inferRole:inferRole,
    provenance:provenance,
    referenceLocations:referenceLocations,
    summary:summary,
    voiceQueue:voiceQueue
  });
})();
