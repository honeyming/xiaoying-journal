package com.xiaoying.journal

import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class JournalDesktopPairingTest {
    @Test
    fun parsesDesktopPairingInviteForPrivateAndLocalServers() {
        val invite = JournalDesktopPairing.parseInvite(
            "xiaoying://pair?url=http%3A%2F%2F100.64.0.10%3A8788" +
                "&code=abcd-2345",
        )

        assertEquals("http://100.64.0.10:8788", invite.serverUrl)
        assertEquals("ABCD2345", invite.code)
        assertEquals(
            "https://journal.example.test",
            JournalDesktopPairing.parseInvite(
                "xiaoyingjournal://pair?url=" +
                    "https%3A%2F%2Fjournal.example.test&code=ABCD2345",
            ).serverUrl,
        )
    }

    @Test
    fun rejectsUntrustedOrMalformedPairingInvites() {
        assertThrows(IllegalArgumentException::class.java) {
            JournalDesktopPairing.parseInvite(
                "https://pair?url=http%3A%2F%2F100.64.0.10%3A8788" +
                    "&code=ABCD2345",
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            JournalDesktopPairing.parseInvite(
                "xiaoying://pair?url=http%3A%2F%2F8.8.8.8%3A8788" +
                    "&code=ABCD2345",
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            JournalDesktopPairing.parseInvite(
                "xiaoying://pair?url=http%3A%2F%2F192.168.1.2%3A8788",
            )
        }
    }

    @Test
    fun claimsOneTimeCodeAndReturnsDeviceToken() {
        val server = ServerSocket(
            0,
            50,
            InetAddress.getByName("127.0.0.1"),
        )
        var receivedPath = ""
        var receivedCode = ""
        val worker = thread(isDaemon = true) {
            server.accept().use { socket ->
                val input = socket.getInputStream()
                    .bufferedReader(Charsets.UTF_8)
                val requestLine = input.readLine().orEmpty().split(" ")
                receivedPath = requestLine.getOrElse(1) { "" }
                var contentLength = 0
                while (true) {
                    val line = input.readLine() ?: break
                    if (line.isEmpty()) break
                    if (
                        line.startsWith(
                            "Content-Length:",
                            ignoreCase = true,
                        )
                    ) {
                        contentLength = line.substringAfter(":")
                            .trim()
                            .toIntOrNull() ?: 0
                    }
                }
                val body = CharArray(contentLength)
                var read = 0
                while (read < contentLength) {
                    val count = input.read(
                        body,
                        read,
                        contentLength - read,
                    )
                    if (count < 0) break
                    read += count
                }
                val request = JSONObject(
                    String(body, 0, read),
                )
                receivedCode = request.optString("code")
                val response = JSONObject()
                    .put("token", "device-token")
                    .put(
                        "device",
                        JSONObject()
                            .put("id", "device-test")
                            .put("name", "Test Phone"),
                    )
                    .toString()
                    .toByteArray(Charsets.UTF_8)
                val header = (
                    "HTTP/1.1 200 OK\r\n" +
                        "Content-Type: application/json\r\n" +
                        "Content-Length: ${response.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    ).toByteArray(Charsets.US_ASCII)
                socket.getOutputStream().use { output ->
                    output.write(header)
                    output.write(response)
                    output.flush()
                }
            }
        }
        try {
            val port = server.localPort
            val claim = JournalDesktopPairing.claim(
                JournalDesktopPairingInvite(
                    serverUrl = "http://127.0.0.1:$port",
                    code = "ABCD2345",
                ),
                "Test Phone",
            )

            assertEquals("/v1/journal/pair/claim", receivedPath)
            assertEquals("ABCD2345", receivedCode)
            assertEquals("device-token", claim.token)
            assertEquals("device-test", claim.deviceId)
            assertEquals("Test Phone", claim.deviceName)
        } finally {
            server.close()
            worker.join(2_000)
        }
    }
}
