package com.xiaoying.journal

import java.net.URI
import java.util.concurrent.ConcurrentHashMap

internal object JournalLocalSecurity {
    private const val APP_ASSET_ORIGIN =
        "https://appassets.androidplatform.net"

    fun normalizedCorsOrigin(origin: String?): String? {
        val value = origin?.trim().orEmpty()
        if (value.isEmpty() || value.any(Char::isWhitespace)) return null
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        if (
            uri.userInfo != null ||
            !uri.path.isNullOrEmpty() ||
            !uri.query.isNullOrEmpty() ||
            !uri.fragment.isNullOrEmpty()
        ) {
            return null
        }
        val scheme = uri.scheme?.lowercase()
        val host = uri.host?.lowercase().orEmpty()
        val port = uri.port
        if (port != -1 && port !in 1..65535) return null
        if (scheme == "https" && port == -1 && host == "appassets.androidplatform.net") {
            return APP_ASSET_ORIGIN
        }
        if (
            scheme == "http" &&
            host in setOf("localhost", "127.0.0.1", "[::1]")
        ) {
            return if (port == -1) {
                "http://$host"
            } else {
                "http://$host:$port"
            }
        }
        return null
    }

    fun isAllowedCorsOrigin(origin: String?): Boolean =
        origin.isNullOrBlank() || normalizedCorsOrigin(origin) != null

    fun isAllowedLocalInterface(
        interfaceName: String?,
        loopback: Boolean,
    ): Boolean {
        if (loopback) return true
        val name = interfaceName?.trim()?.lowercase().orEmpty()
        if (name.isEmpty()) return false
        return !JournalLocalServer.isCarrierInterface(name)
    }

    fun isAllowedTransportUrl(value: String): Boolean {
        val uri = runCatching { URI(value.trim()) }.getOrNull() ?: return false
        if (uri.userInfo != null) return false
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return false
        return when (uri.scheme?.lowercase()) {
            "https" -> true
            "http" -> isPrivateOrLocalHost(host)
            else -> false
        }
    }

    fun isPrivateOrLocalHost(rawHost: String): Boolean {
        val host = rawHost.trim()
            .lowercase()
            .removePrefix("[")
            .removeSuffix("]")
            .trimEnd('.')
        if (host.isEmpty()) return false
        if (
            host == "localhost" ||
            host.endsWith(".localhost") ||
            host.endsWith(".local") ||
            host.endsWith(".lan") ||
            host.endsWith(".home") ||
            host.endsWith(".internal") ||
            (!host.contains('.') && !host.contains(':'))
        ) {
            return true
        }
        val ipv4 = host.split('.').mapNotNull(String::toIntOrNull)
        if (ipv4.size == 4 && ipv4.all { it in 0..255 }) {
            return when {
                ipv4[0] == 10 -> true
                ipv4[0] == 127 -> true
                ipv4[0] == 169 && ipv4[1] == 254 -> true
                ipv4[0] == 172 && ipv4[1] in 16..31 -> true
                ipv4[0] == 192 && ipv4[1] == 168 -> true
                ipv4[0] == 100 && ipv4[1] in 64..127 -> true
                else -> false
            }
        }
        if (!host.contains(':')) return false
        return host == "::1" ||
            host.startsWith("fc") ||
            host.startsWith("fd") ||
            host.startsWith("fe8") ||
            host.startsWith("fe9") ||
            host.startsWith("fea") ||
            host.startsWith("feb")
    }
}

internal class JournalAuthThrottle(
    private val maxFailures: Int = 5,
    private val windowMs: Long = 5 * 60_000L,
    private val blockMs: Long = 30_000L,
    private val clockMs: () -> Long = System::currentTimeMillis,
) {
    private data class FailureState(
        var failures: Int,
        var windowStartedAt: Long,
        var blockedUntil: Long,
    )

    private val states = ConcurrentHashMap<String, FailureState>()
    private val lock = Any()

    fun retryAfterSeconds(key: String): Long = synchronized(lock) {
        val now = clockMs()
        val state = activeState(key, now) ?: return 0L
        secondsUntil(state.blockedUntil, now)
    }

    fun recordFailure(key: String): Long = synchronized(lock) {
        val now = clockMs()
        val state = activeState(key, now)
            ?: FailureState(0, now, 0L)
        state.failures += 1
        if (state.failures >= maxFailures) {
            state.failures = 0
            state.windowStartedAt = now
            state.blockedUntil = now + blockMs
        }
        states[key] = state
        secondsUntil(state.blockedUntil, now)
    }

    fun recordSuccess(key: String) {
        states.remove(key)
    }

    private fun activeState(
        key: String,
        now: Long,
    ): FailureState? {
        val state = states[key] ?: return null
        if (state.blockedUntil > 0L) {
            if (now < state.blockedUntil) return state
            states.remove(key, state)
            return null
        }
        if (now - state.windowStartedAt > windowMs) {
            states.remove(key, state)
            return null
        }
        return state
    }

    private fun secondsUntil(deadline: Long, now: Long): Long {
        if (deadline <= now) return 0L
        return ((deadline - now + 999L) / 1000L).coerceAtLeast(1L)
    }
}
