(function(root){
  function syncResult(payload){
    payload=payload||{};
    return payload.pendingSyncResult||payload.lastSyncResult||null;
  }
  function syncCounts(result){
    result=result||{};
    return [
      Number(result.receivedCount)||0,
      "received",
      Number(result.sentCount)||0,
      "sent",
      Number(result.conflictCount)||0,
      Number(result.conflictCount)===1?"conflict":"conflicts"
    ].join(" ");
  }
  function conflictLabel(conflict){
    return String(conflict&&conflict.reason||"")===
      "delete_edit_conflict"
      ?"Delete/edit conflict"
      :"Both devices edited this note";
  }
  function trustedDevices(payload){
    return Array.isArray(payload&&payload.trustedDevices)
      ?payload.trustedDevices
      :[];
  }
  root.XiaoyingSyncRules={
    syncResult:syncResult,
    syncCounts:syncCounts,
    conflictLabel:conflictLabel,
    trustedDevices:trustedDevices
  };
})(typeof window!=="undefined"?window:globalThis);
