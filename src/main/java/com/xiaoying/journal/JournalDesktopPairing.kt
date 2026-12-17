package com.xiaoying.journal

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import org.json.JSONObject

internal data class JournalDesktopPairingInvite(
    val serverUrl: String,
    val code: String,
)

internal data class JournalDesktopPairingClaim(
    val serverUrl: String,
    val token: String,
    val deviceId: String,
    val deviceName: String,
)

internal object JournalDesktopPairing {
    fun parseInvite(raw: String): JournalDesktopPairingInvite {
        val uri = runCatching { URI(raw.trim()) }.getOrNull()
            ?: throw IllegalArgumentException("Paste a valid pairing invite.")
        if (
            uri.scheme?.lowercase() !in setOf("xiaoying", "xiaoyingjournal") ||
            uri.host?.lowercase() != "pair"
        ) {
            throw IllegalArgumentException(
                "This is not a Xiaoying desktop pairing link.",
            )
        }
        val parameters = uri.rawQuery
            .orEmpty()
            .split("&")
            .mapNotNull { pair ->
                val separator = pair.indexOf('=')
                if (separator <= 0) return@mapNotNull null
                val key = runCatching {
                    URLDecoder.decode(
                        pair.substring(0, separator),
                        Charsets.UTF_8.name(),
                    )
                }.getOrNull() ?: return@mapNotNull null
                val value = runCatching {
                    URLDecoder.decode(
                        pair.substring(separator + 1),
                        Charsets.UTF_8.name(),
                    )
                }.getOrNull() ?: return@mapNotNull null
                key to value
            }
            .toMap()
        val serverUrl = parameters["url"].orEmpty().trim().trimEnd('/')
        require(JournalLocalSecurity.isAllowedTransportUrl(serverUrl)) {
            "Pairing server must use HTTPS or a private/local network address."
        }
        val code = parameters["code"].orEmpty()
            .uppercase()
            .filter(Char::isLetterOrDigit)
        require(code.length == 8) { "The pairing code is invalid." }
        return JournalDesktopPairingInvite(serverUrl, code)
    }

    fun claim(
        invite: JournalDesktopPairingInvite,
        deviceName: String,
        connectTimeoutMs: Int = 6_000,
        readTimeoutMs: Int = 12_000,
    ): JournalDesktopPairingClaim {
        val connection = URL(
            "${invite.serverUrl}/v1/journal/pair/claim",
        ).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.instanceFollowRedirects = false
        connection.connectTimeout = connectTimeoutMs
        connection.readTimeout = readTimeoutMs
        connection.doOutput = true
        connection.setRequestProperty(
            "Content-Type",
            "application/json; charset=utf-8",
        )
        connection.setRequestProperty("Accept", "application/json")
        val name = deviceName.trim().take(80).ifBlank { "Phone" }
        val body = JSONObject()
            .put("code", invite.code)
            .put("device_name", name)
            .toString()
            .toByteArray(Charsets.UTF_8)
        try {
            connection.outputStream.use { it.write(body) }
            val status = connection.responseCode
            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val text = stream?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                .orEmpty()
            if (status != HttpURLConnection.HTTP_OK) {
                val detail = runCatching {
                    JSONObject(text).optString("detail")
                }.getOrNull().orEmpty()
                throw IllegalArgumentException(
                    detail.ifBlank {
                        "Desktop pairing failed (HTTP $status)."
                    },
                )
            }
            val payload = JSONObject(text)
            val token = payload.optString("token").trim()
            val device = payload.optJSONObject("device")
            if (token.isBlank() || device == null) {
                throw IllegalStateException(
                    "The desktop returned an incomplete pairing response.",
                )
            }
            return JournalDesktopPairingClaim(
                serverUrl = invite.serverUrl,
                token = token,
                deviceId = device.optString("id"),
                deviceName = device.optString("name").ifBlank { name },
            )
        } catch (error: IOException) {
            throw IOException(
                "Could not reach the Windows service at ${invite.serverUrl}.",
                error,
            )
        } finally {
            connection.disconnect()
        }
    }
}
