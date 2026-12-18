(function (root) {
  "use strict";

  function text(value) {
    return String(value == null ? "" : value).trim();
  }

  function matchesEntry(session, entry) {
    if (!session || !entry) return false;
    var entryId = text(entry.id);
    var clientEntryId = text(
      entry.client_entry_id || entry.clientEntryId,
    );
    return Boolean(
      (entryId &&
        session.entryId &&
        entryId === session.entryId) ||
      (clientEntryId &&
        session.clientEntryId &&
        clientEntryId === session.clientEntryId),
    );
  }

  function snapshot(session) {
    if (!session) return null;
    return {
      token: session.token,
      surface: session.surface,
      entryId: session.entryId,
      clientEntryId: session.clientEntryId,
      draftId: session.draftId,
      revision: session.revision,
      startedAt: session.startedAt,
      dirty: session.dirty,
      conflict: session.conflict,
      externalRevision: session.externalRevision,
    };
  }

  function createEditingSessionRegistry(options) {
    var settings = options || {};
    var clock =
      typeof settings.now === "function"
        ? settings.now
        : function () {
            return Date.now();
          };
    var sequence = 0;
    var active = null;

    return {
      begin: function (input) {
        var source = input || {};
        var entryId = text(source.entryId);
        var clientEntryId = text(source.clientEntryId);
        var draftId = text(source.draftId);
        if (!entryId && !clientEntryId && !draftId) return "";
        sequence += 1;
        var startedAt = Number(clock()) || 0;
        active = {
          token:
            "edit-" + String(startedAt) + "-" + String(sequence),
          surface: text(source.surface) || "editor",
          entryId: entryId,
          clientEntryId: clientEntryId,
          draftId: draftId,
          revision: text(source.revision),
          startedAt: startedAt,
          dirty: source.dirty === true,
          conflict: false,
          externalRevision: "",
        };
        return active.token;
      },
      update: function (token, patch) {
        if (!active || active.token !== text(token)) return false;
        if (patch && typeof patch.dirty === "boolean") {
          active.dirty = patch.dirty;
        }
        if (patch && patch.revision !== undefined) {
          active.revision = text(patch.revision);
        }
        return true;
      },
      end: function (token) {
        if (!active) return false;
        if (token && active.token !== text(token)) return false;
        active = null;
        return true;
      },
      current: function () {
        return snapshot(active);
      },
      isActive: function () {
        return Boolean(active);
      },
      isEditing: function (entry) {
        return matchesEntry(active, entry);
      },
      observeTimeline: function (items) {
        if (!active || !Array.isArray(items)) {
          return {
            active: Boolean(active),
            found: false,
            changed: false,
            conflict: false,
            firstConflict: false,
          };
        }
        var incomingEntry = null;
        for (var index = 0; index < items.length; index += 1) {
          if (matchesEntry(active, items[index])) {
            incomingEntry = items[index];
            break;
          }
        }
        if (!incomingEntry) {
          return {
            active: true,
            found: false,
            changed: false,
            conflict: false,
            firstConflict: false,
          };
        }
        var incomingRevision = text(
          incomingEntry.markdown_revision ||
            incomingEntry.revision,
        );
        if (
          !incomingRevision ||
          !active.revision ||
          incomingRevision === active.revision
        ) {
          return {
            active: true,
            found: true,
            changed: false,
            conflict: false,
            firstConflict: false,
          };
        }
        var firstConflict = !active.conflict;
        active.conflict = true;
        active.externalRevision = incomingRevision;
        return {
          active: true,
          found: true,
          changed: true,
          conflict: true,
          firstConflict: firstConflict,
          expectedRevision: active.revision,
          incomingRevision: incomingRevision,
        };
      },
    };
  }

  root.XiaoyingEditingSession = {
    createEditingSessionRegistry: createEditingSessionRegistry,
  };
})(
  typeof window !== "undefined" ? window : globalThis,
);
