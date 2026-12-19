package com.xiaoying.journal

import org.json.JSONArray
import org.json.JSONObject

object JournalAiAccessPolicy {
    fun isExcluded(entry: JSONObject): Boolean {
        if (entry.has("ai_excluded")) {
            return entry.optBoolean("ai_excluded", false)
        }
        return entry.optBoolean("is_private", false)
    }

    fun safeEntry(entry: JSONObject): JSONObject =
        JSONObject(entry.toString()).put("ai_excluded", false)

    fun safePayload(payload: JSONObject): JSONObject {
        val source = payload.optJSONArray("items") ?: return JSONObject(payload.toString())
        val safeItems = JSONArray()
        for (index in 0 until source.length()) {
            val entry = source.optJSONObject(index) ?: continue
            if (!isExcluded(entry)) safeItems.put(entry)
        }
        return JSONObject(payload.toString()).put("items", safeItems)
    }

    fun excludedCount(payload: JSONObject): Int =
        items(payload).count(::isExcluded)

    fun items(payload: JSONObject): List<JSONObject> {
        val source = payload.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (index in 0 until source.length()) {
                source.optJSONObject(index)?.let(::add)
            }
        }
    }
}
