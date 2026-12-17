package com.xiaoying.journal

import java.util.concurrent.ConcurrentHashMap
import org.json.JSONObject

object YingTelegramRuntime {
    @Volatile
    private var starter: ((String, String) -> Unit)? = null

    @Volatile
    private var controlHandler: ((JSONObject) -> JSONObject)? = null

    @Volatile
    private var canceller: ((String) -> Unit)? = null

    private val listeners =
        ConcurrentHashMap<String, (JSONObject) -> Unit>()

    fun attach(starter: (String, String) -> Unit) {
        this.starter = starter
    }

    fun attachControl(handler: (JSONObject) -> JSONObject) {
        controlHandler = handler
    }

    fun attachCanceller(cancel: (String) -> Unit) {
        canceller = cancel
    }

    fun cancel(requestId: String): Boolean {
        if (requestId.isBlank()) return false
        val cancel = canceller ?: return false
        return runCatching {
            cancel(requestId)
            true
        }.getOrDefault(false)
    }

    fun control(request: JSONObject): JSONObject =
        controlHandler?.invoke(JSONObject(request.toString()))
            ?: JSONObject()
                .put("ok", false)
                .put(
                    "error",
                    "Open 小樱随记 once to reconnect Telegram controls.",
                )

    fun submit(
        requestJson: String,
        requestId: String,
        listener: (JSONObject) -> Unit,
    ): Boolean {
        if (requestId.isBlank()) return false
        val launch = starter ?: return false
        listeners[requestId] = listener
        return runCatching {
            launch(requestJson, requestId)
            true
        }.getOrElse {
            listeners.remove(requestId)
            false
        }
    }

    fun dispatch(requestId: String, payload: JSONObject) {
        listeners[requestId]?.invoke(JSONObject(payload.toString()))
        if (
            payload.optString("type") == "error" ||
            payload.optString("type") == "cancelled" ||
            (
                payload.optString("type") == "result" &&
                    payload.optString("kind") in setOf(
                        "final",
                        "answer",
                        "error",
                    )
                )
        ) {
            listeners.remove(requestId)
        }
    }

    fun forget(requestId: String) {
        listeners.remove(requestId)
    }
}
