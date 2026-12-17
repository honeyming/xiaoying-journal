package com.xiaoying.journal

import org.json.JSONObject

object JournalTimelineVisibility {
    fun filter(payload: JSONObject): JSONObject {
        val items = payload.optJSONArray("items") ?: return payload
        val visible = org.json.JSONArray()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (hasContent(item)) visible.put(item)
        }
        return JSONObject(payload.toString()).put("items", visible)
    }

    private fun hasContent(item: JSONObject): Boolean {
        if (item.optString("body").isNotBlank()) return true
        if (item.optString("transcript").isNotBlank()) return true
        if ((item.optJSONArray("tags")?.length() ?: 0) > 0) return true
        if ((item.optJSONArray("attachments")?.length() ?: 0) > 0) return true
        if (item.optString("place_name").isNotBlank()) return true
        return item.optJSONObject("route") != null
    }
}
