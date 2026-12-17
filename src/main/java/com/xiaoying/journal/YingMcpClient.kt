package com.xiaoying.journal

import java.util.concurrent.TimeUnit
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class YingMcpClient(
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build(),
    private val tokenResolver:
        (YingMcpServerConfig, Boolean) -> YingMcpServerConfig = { server, _ ->
            server
        },
) {
    private val ids = AtomicLong(0)
    private val sessions = ConcurrentHashMap<String, String>()
    private val capabilities = ConcurrentHashMap<String, JSONObject>()

    fun refreshCatalog(server: YingMcpServerConfig): JSONObject {
        initialize(server)
        val serverCapabilities = capabilities[server.id] ?: JSONObject()
        val tools = if (serverCapabilities.has("tools")) {
            rpc(server, "tools/list", JSONObject())
                .optJSONObject("result")
                ?.optJSONArray("tools")
                ?: JSONArray()
        } else {
            JSONArray()
        }
        val resources = if (serverCapabilities.has("resources")) {
            rpc(server, "resources/list", JSONObject())
                .optJSONObject("result")
                ?.optJSONArray("resources")
                ?: JSONArray()
        } else {
            JSONArray()
        }
        val prompts = if (serverCapabilities.has("prompts")) {
            rpc(server, "prompts/list", JSONObject())
                .optJSONObject("result")
                ?.optJSONArray("prompts")
                ?: JSONArray()
        } else {
            JSONArray()
        }
        return JSONObject()
            .put("tools", tools)
            .put("resources", resources)
            .put("prompts", prompts)
    }

    fun readResource(
        server: YingMcpServerConfig,
        uri: String,
    ): JSONObject {
        initialize(server)
        return rpc(
            server,
            "resources/read",
            JSONObject().put("uri", uri),
        ).optJSONObject("result") ?: JSONObject()
            .put("available", false)
    }

    fun getPrompt(
        server: YingMcpServerConfig,
        name: String,
        arguments: JSONObject,
    ): JSONObject {
        initialize(server)
        return rpc(
            server,
            "prompts/get",
            JSONObject()
                .put("name", name)
                .put("arguments", arguments),
        ).optJSONObject("result") ?: JSONObject()
            .put("available", false)
    }

    fun call(
        server: YingMcpServerConfig,
        toolName: String,
        arguments: JSONObject,
    ): JSONObject {
        initialize(server)
        val response = rpc(
            server,
            "tools/call",
            JSONObject()
                .put("name", toolName)
                .put("arguments", arguments),
        )
        return response.optJSONObject("result") ?: JSONObject()
            .put("available", false)
    }

    private fun initialize(server: YingMcpServerConfig) {
        if (sessions.containsKey(server.id)) return
        val response = rpc(
            server,
            "initialize",
            JSONObject()
                .put("protocolVersion", "2025-06-18")
                .put("capabilities", JSONObject())
                .put(
                    "clientInfo",
                    JSONObject()
                        .put("name", "Ying")
                        .put("version", "0.14"),
                ),
            allowMissingSession = true,
        )
        require(response.has("result")) {
            "MCP server did not complete initialization."
        }
        capabilities[server.id] = response.optJSONObject("result")
            ?.optJSONObject("capabilities")
            ?: JSONObject()
        runCatching {
            rpc(
                server,
                "notifications/initialized",
                JSONObject(),
                notification = true,
            )
        }
    }

    private fun rpc(
        server: YingMcpServerConfig,
        method: String,
        params: JSONObject,
        allowMissingSession: Boolean = false,
        notification: Boolean = false,
        authRetry: Boolean = true,
    ): JSONObject {
        val activeServer = runCatching {
            tokenResolver(server, false)
        }.getOrDefault(server)
        val payload = JSONObject()
            .put("jsonrpc", "2.0")
            .put("method", method)
            .put("params", params)
        if (!notification) {
            payload.put("id", ids.incrementAndGet())
        }
        val builder = Request.Builder()
            .url(activeServer.url)
            .post(
                payload.toString()
                    .toRequestBody("application/json".toMediaType()),
            )
            .header("Accept", "application/json, text/event-stream")
        activeServer.headers.keys().forEach { name ->
            builder.header(name, activeServer.headers.optString(name))
        }
        sessions[activeServer.id]?.let { session ->
            builder.header("Mcp-Session-Id", session)
        }
        http.newCall(builder.build()).execute().use { response ->
            if (
                response.code == 401 &&
                authRetry &&
                activeServer.oauth != null
            ) {
                sessions.remove(activeServer.id)
                val refreshed = runCatching {
                    tokenResolver(activeServer, true)
                }.getOrNull()
                if (refreshed != null) {
                    return rpc(
                        refreshed,
                        method,
                        params,
                        allowMissingSession,
                        notification,
                        authRetry = false,
                    )
                }
            }
            if (!response.isSuccessful) {
                throw IllegalStateException(
                    "MCP request failed with HTTP ${response.code}.",
                )
            }
            response.header("Mcp-Session-Id")?.takeIf(String::isNotBlank)
                ?.let { sessions[activeServer.id] = it }
            if (notification) return JSONObject()
            val body = response.body?.string().orEmpty()
            require(body.length <= 2_000_000) {
                "MCP response is too large."
            }
            val jsonText = if (body.trimStart().startsWith("{")) {
                body
            } else {
                body.lineSequence()
                    .filter { it.startsWith("data:") }
                    .map { it.removePrefix("data:").trim() }
                    .lastOrNull { it.startsWith("{") }
                    .orEmpty()
            }
            require(jsonText.isNotBlank()) {
                "MCP server returned no JSON response."
            }
            val json = JSONObject(jsonText)
            json.optJSONObject("error")?.let { error ->
                throw IllegalStateException(
                    error.optString("message").ifBlank {
                        "MCP server returned an error."
                    },
                )
            }
            if (
                !allowMissingSession &&
                !sessions.containsKey(activeServer.id) &&
                response.header("Mcp-Session-Id").isNullOrBlank()
            ) {
                // Session headers are optional for stateless MCP servers.
            }
            return json
        }
    }
}
