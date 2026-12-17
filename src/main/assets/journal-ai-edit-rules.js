(function(root){
  "use strict";

  function blockKey(block){
    if(!block||typeof block!=="object")return [];
    return [
      String(block.id||""),
      String(block.type||""),
      Number(block.headingLevel)||0,
      String(block.role||""),
      String(block.text||"").replace(/\s+/g," ").trim()
    ];
  }

  function fallbackFingerprint(snapshot){
    var source=snapshot&&typeof snapshot==="object"?snapshot:{};
    var blocks=Array.isArray(source.blocks)?source.blocks:[];
    return JSON.stringify({
      documentId:String(source.documentId||""),
      title:String(source.title||"").replace(/\s+/g," ").trim(),
      blocks:blocks.map(blockKey)
    });
  }

  function snapshotFingerprint(snapshot){
    if(!snapshot||typeof snapshot!=="object")return "";
    var hash=String(snapshot.documentHash||"").trim();
    return hash?("hash:"+hash):("content:"+fallbackFingerprint(snapshot));
  }

  function snapshotMatches(expected,current){
    if(!expected||!current)return false;
    var expectedHash=String(expected.documentHash||"").trim();
    var currentHash=String(current.documentHash||"").trim();
    if(expectedHash||currentHash){
      if(!expectedHash||!currentHash||expectedHash!==currentHash)return false;
    }
    var expectedId=String(expected.documentId||"").trim();
    var currentId=String(current.documentId||"").trim();
    if(expectedId&&currentId&&expectedId!==currentId)return false;
    if(!expectedHash&&!currentHash){
      return fallbackFingerprint(expected)===fallbackFingerprint(current);
    }
    return true;
  }

  function receiptVerified(payload){
    if(!payload||payload.success!==true)return false;
    var receipt=payload.receipt;
    return Boolean(
      receipt&&
      receipt.verified===true&&
      receipt.bodyMatches===true&&
      receipt.htmlMatches===true&&
      receipt.themeMatches!==false
    );
  }

  root.XiaoyingAiEditRules={
    snapshotFingerprint:snapshotFingerprint,
    snapshotMatches:snapshotMatches,
    receiptVerified:receiptVerified
  };
})(typeof window!=="undefined"?window:globalThis);
