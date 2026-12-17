(function(root){
  function mimeType(value){
    if(value&&typeof value==="object"){
      return String(value.mime_type||"");
    }
    return String(value||"");
  }
  function isImage(value){
    return mimeType(value).startsWith("image/");
  }
  function isAudio(value){
    return mimeType(value).startsWith("audio/");
  }
  function isVideo(value){
    return mimeType(value).startsWith("video/");
  }
  function isMedia(value){
    var mime=mimeType(value);
    return mime.startsWith("image/")||
      mime.startsWith("audio/")||
      mime.startsWith("video/");
  }
  function fileUrl(value){
    var path=String(value||"").trim();
    if(!path)return "";
    if(/^(?:content:\/\/|data:)/i.test(path))return path;
    if(/^https?:\/\//i.test(path))return path;
    if(/^file:\/\/\//i.test(path))return path;
    if(/^file:\/\//i.test(path))return "";
    if(path.charAt(0)!=="/"){
      if(/^(?:data|sdcard|storage)\//i.test(path))path="/"+path;
      else return "";
    }
    return "file://"+path;
  }
  function attachmentIds(container){
    if(!container||typeof container.querySelectorAll!=="function")return [];
    var ids={};
    Array.prototype.forEach.call(
      container.querySelectorAll(
        "[data-file-menu][data-attachment-id],"+
        "[data-audio-menu][data-attachment-id]"
      ),
      function(node){
        var id=String(node.getAttribute("data-attachment-id")||"");
        if(id)ids[id]=true;
      }
    );
    return Object.keys(ids);
  }
  function shouldDeleteWholePostFromPhoto(
    container,
    attachmentId,
    mime
  ){
    var selectedId=String(attachmentId||"");
    if(!selectedId||!isImage(mime))return false;
    var body=container&&typeof container.querySelector==="function"
      ?container.querySelector(".entry-body")
      :null;
    if(!body)return false;
    if(String(body.textContent||"").replace(/\s+/g," ").trim())return false;
    var ids=attachmentIds(container);
    return ids.length===1&&ids[0]===selectedId;
  }
  function partitionAttachments(files, referenced, coverId){
    var used=referenced instanceof Set ? referenced : new Set(referenced||[]);
    var images=(files||[]).filter(function(file){
      return !used.has(String(file&&file.id||""))&&
        isImage(file);
    });
    var selectedId=String(coverId||"");
    if(selectedId){
      images.sort(function(left,right){
        var leftCover=String(left&&left.id||"")===selectedId?0:1;
        var rightCover=String(right&&right.id||"")===selectedId?0:1;
        return leftCover-rightCover;
      });
    }
    return {
      images:images,
      others:(files||[]).filter(function(file){
        return !used.has(String(file&&file.id||""))&&
          !isImage(file);
      })
    };
  }
  root.XiaoyingMediaRules={
    mimeType:mimeType,
    isImage:isImage,
    isAudio:isAudio,
    isVideo:isVideo,
    isMedia:isMedia,
    fileUrl:fileUrl,
    attachmentIds:attachmentIds,
    shouldDeleteWholePostFromPhoto:shouldDeleteWholePostFromPhoto,
    partitionAttachments:partitionAttachments
  };
})(typeof window!=="undefined"?window:globalThis);
