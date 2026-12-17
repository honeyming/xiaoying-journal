(function(global){
  "use strict";

  var imagePattern=/^!\[([^\]]*)\]\(attachment:([^)]+)\)\s*$/;
  var linkPattern=/^\[([^\]]+)\]\(attachment:([^)]+)\)\s*$/;
  var galleryStart=/^:::gallery(?:\s+layout="(single|double|carousel)")?\s*$/;
  var calloutStart=/^:::callout\s*$/;

  function trimBlockLines(lines){
    while(lines.length&&!lines[0].trim())lines.shift();
    while(lines.length&&!lines[lines.length-1].trim())lines.pop();
    return lines;
  }

  function parseDocument(value){
    var lines=String(value||"").replace(/\r\n?/g,"\n").split("\n");
    var blocks=[];
    var pending=[];

    function flushText(){
      var textLines=trimBlockLines(pending.slice());
      pending=[];
      if(textLines.length){
        blocks.push({type:"text",text:textLines.join("\n")});
      }
    }

    for(var index=0;index<lines.length;index++){
      var line=lines[index];
      if(calloutStart.test(line.trim())){
        flushText();
        var calloutLines=[];
        index+=1;
        while(index<lines.length&&lines[index].trim()!==":::"){
          calloutLines.push(lines[index]);
          index+=1;
        }
        blocks.push({
          type:"callout",
          text:calloutLines.join("\n").trim()
        });
        continue;
      }
      if(line.trim()==="---"){
        flushText();
        blocks.push({type:"divider"});
        continue;
      }
      var gallery=galleryStart.exec(line);
      if(gallery){
        flushText();
        var items=[];
        index+=1;
        while(index<lines.length&&lines[index].trim()!==":::"){
          var nested=imagePattern.exec(lines[index].trim());
          if(nested){
            items.push({
              attachmentId:nested[2],
              caption:nested[1]
            });
          }else if(lines[index].trim()){
            items.push({
              attachmentId:"",
              caption:"",
              raw:lines[index]
            });
          }
          index+=1;
        }
        blocks.push({
          type:"gallery",
          layout:gallery[1]||"carousel",
          items:items
        });
        continue;
      }

      var image=imagePattern.exec(line.trim());
      if(image){
        flushText();
        blocks.push({
          type:"image",
          attachmentId:image[2],
          caption:image[1]
        });
        continue;
      }

      var attachment=linkPattern.exec(line.trim());
      if(attachment){
        flushText();
        blocks.push({
          type:"attachment",
          attachmentId:attachment[2],
          label:attachment[1]
        });
        continue;
      }

      pending.push(line);
    }
    flushText();
    return blocks.length?blocks:[{type:"text",text:""}];
  }

  function serializeDocument(blocks){
    return (blocks||[])
      .map(function(block){
        if(!block||block.type==="text")return String(block&&block.text||"");
        if(block.type==="image"){
          return attachmentMarkdown(
            "image",
            block.attachmentId,
            block.caption||""
          );
        }
        if(block.type==="attachment"){
          return attachmentMarkdown(
            "link",
            block.attachmentId,
            block.label||"Attachment"
          );
        }
        if(block.type==="gallery"){
          var layout=["single","double","carousel"].indexOf(block.layout)>=0
            ?block.layout
            :"carousel";
          var content=(block.items||[]).map(function(item){
            if(item&&item.attachmentId){
              return attachmentMarkdown(
                "image",
                item.attachmentId,
                item.caption||""
              );
            }
            return String(item&&item.raw||"");
          }).filter(Boolean).join("\n");
          return ':::gallery layout="'+layout+'"\n'+content+'\n:::';
        }
        if(block.type==="callout"){
          return ':::callout\n'+String(block.text||"").trim()+'\n:::';
        }
        if(block.type==="divider")return "---";
        return "";
      })
      .filter(function(value,index,list){
        return value.trim()||
          (index>0&&index<list.length-1&&value!=="");
      })
      .join("\n\n");
  }

  function attachmentMarkdown(kind,id,label){
    var safeId=String(id||"").trim();
    var safeLabel=String(label||"").replace(/[\r\n]+/g," ").trim();
    if(!safeId)return "";
    return kind==="image"
      ?"!["+safeLabel+"](attachment:"+safeId+")"
      :"["+safeLabel+"](attachment:"+safeId+")";
  }

  global.JournalEditorDocument={
    parse:parseDocument,
    serialize:serializeDocument,
    attachmentMarkdown:attachmentMarkdown
  };
})(typeof window!=="undefined"?window:this);
