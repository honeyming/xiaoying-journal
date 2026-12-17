package com.xiaoying.journal

import java.io.Closeable
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.Collections
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YingMcpClientTest {
    @Test
    fun refreshesToolsResourcesAndUserSelectedPrompts() {
        StubMcpServer().use { server ->
            val client = YingMcpClient()
            val config = YingMcpServerConfig(
                id = "stub",
                name = "Stub",
                url = server.url,
                enabled = true,
                headers = JSONObject(),
                tools = JSONArray(),
            )

            val catalog = client.refreshCatalog(config)
            assertEquals(1, catalog.getJSONArray("tools").length())
            assertEquals(1, catalog.getJSONArray("resources").length())
            assertEquals(1, catalog.getJSONArray("prompts").length())

            val resource = client.readResource(
                config,
                "https://example.com/report",
            )
            assertEquals(
                "Current river report",
                resource.getJSONArray("contents")
                    .getJSONObject(0)
                    .getString("text"),
            )

            val prompt = client.getPrompt(
                config,
                "summarize",
                JSONObject().put("topic", "river"),
            )
            assertEquals(
                "Summarize river",
                prompt.getJSONArray("messages")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getString("text"),
            )
            assertTrue(
                server.requests.any {
                    it.optString("method") == "prompts/get" &&
                        it.optJSONObject("params")
                            ?.optJSONObject("arguments")
                            ?.optString("topic") == "river"
                },
            )
        }
    }

    private class StubMcpServer : Closeable {
        private val server = ServerSocket(0)
        val requests = Collections.synchronizedList(
            mutableListOf<JSONObject>(),
        )
        val url = "http://127.0.0.1:${server.localPort}/mcp"
        private val thread = Thread(::serve, "stub-mcp").apply {
            isDaemon = true
            start()
        }

        override fun close() {
            server.close()
            thread.join(2_000)
        }

        private fun serve() {
            while (!server.isClosed) {
                val socket = try {
                    server.accept()
                } catch (_: SocketException) {
                    return
                }
                socket.use(::handle)
            }
        }

        private fun handle(socket: Socket) {
            val reader = socket.getInputStream()
                .bufferedReader(Charsets.UTF_8)
            reader.readLine() ?: return
            var contentLength = 0
            while (true) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) break
                if (line.startsWith("Content-Length:", true)) {
                    contentLength = line.substringAfter(':')
                        .trim()
                        .toIntOrNull() ?: 0
                }
            }
            val body = CharArray(contentLength)
            var offset = 0
            while (offset < body.size) {
                val read = reader.read(body, offset, body.size - offset)
                if (read < 0) break
                offset += read
            }
            val request = JSONObject(String(body, 0, offset))
            requests += request
            val method = request.optString("method")
            val response = when (method) {
                "initialize" -> result(
                    request,
                    JSONObject()
                        .put("protocolVersion", "2025-06-18")
                        .put(
                            "capabilities",
                            JSONObject()
                                .put("tools", JSONObject())
                                .put("resources", JSONObject())
                                .put("prompts", JSONObject()),
                        )
                        .put(
                            "serverInfo",
                            JSONObject().put("name", "stub"),
                        ),
                )
                "tools/list" -> result(
                    request,
                    JSONObject().put(
                        "tools",
                        JSONArray().put(
                            JSONObject()
                                .put("name", "search")
                                .put("inputSchema", JSONObject()),
                        ),
                    ),
                )
                "resources/list" -> result(
                    request,
                    JSONObject().put(
                        "resources",
                        JSONArray().put(
                            JSONObject()
                                .put("uri", "https://example.com/report")
                                .put("name", "report")
                                .put("mimeType", "text/plain"),
                        ),
                    ),
                )
                "prompts/list" -> result(
                    request,
                    JSONObject().put(
                        "prompts",
                        JSONArray().put(
                            JSONObject()
                                .put("name", "summarize")
                                .put(
                                    "arguments",
                                    JSONArray().put(
                                        JSONObject()
                                            .put("name", "topic")
                                            .put("required", true),
                                    ),
                                ),
                        ),
                    ),
                )
                "resources/read" -> result(
                    request,
                    JSONObject().put(
                        "contents",
                        JSONArray().put(
                            JSONObject()
                                .put("uri", "https://example.com/report")
                                .put("type", "text")
                                .put("text", "Current river report"),
                        ),
                    ),
                )
                "prompts/get" -> result(
                    request,
                    JSONObject().put(
                        "messages",
                        JSONArray().put(
                            JSONObject()
                                .put("role", "user")
                                .put(
                                    "content",
                                    JSONObject()
                                        .put("type", "text")
                                        .put("text", "Summarize river"),
                                ),
                        ),
                    ),
                )
                else -> ""
            }
            writeResponse(socket, response)
        }

        private fun result(
            request: JSONObject,
            result: JSONObject,
        ): String = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", request.opt("id"))
            .put("result", result)
            .toString()

        private fun writeResponse(socket: Socket, json: String) {
            val bytes = json.toByteArray(Charsets.UTF_8)
            val headers = if (json.isBlank()) {
                "HTTP/1.1 202 Accepted\r\nContent-Length: 0\r\n"
            } else {
                "HTTP/1.1 200 OK\r\n" +
                    "Content-Type: application/json\r\n" +
                    "Content-Length: ${bytes.size}\r\n"
            }
            socket.getOutputStream().apply {
                write(headers.toByteArray(Charsets.US_ASCII))
                write("\r\n".toByteArray(Charsets.US_ASCII))
                write(bytes)
                flush()
            }
        }
    }
}
