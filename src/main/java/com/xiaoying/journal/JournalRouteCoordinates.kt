package com.xiaoying.journal

import org.json.JSONObject

object JournalRouteCoordinates {
    fun isGcj02(route: JSONObject): Boolean {
        val explicit = route.optString("coordinate_system")
            .trim()
            .lowercase()
        if (explicit.isNotEmpty()) return explicit == "gcj02"
        return route.optString("source").trim().equals("zontes", true)
    }
}
