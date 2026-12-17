package com.xiaoying.journal

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import org.json.JSONArray
import org.json.JSONObject

class JournalLocalDiscoveryBeacon(
    private val port: Int = DEFAULT_PORT,
    private val endpointsProvider: () -> List<String>,
) {
    @Volatile private var running = false
    private var thread: Thread? = null

    fun start() {
        if (running) return
        running = true
        thread = Thread({
            val socket = runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(0))
                }
            }.getOrNull() ?: run {
                running = false
                return@Thread
            }
            socket.use {
                while (running) {
                    sendOnce(socket)
                    Thread.sleep(REFRESH_MS)
                }
            }
        }, "xiaoying-lan-discovery").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
    }

    private fun sendOnce(socket: DatagramSocket) {
        val endpoints = endpointsProvider()
        if (endpoints.isEmpty()) return
        val bytes = payload(endpoints).toByteArray(Charsets.UTF_8)
        broadcastAddresses().forEach { address ->
            runCatching {
                socket.send(
                    DatagramPacket(
                        bytes,
                        bytes.size,
                        address,
                        port,
                    ),
                )
            }
        }
    }

    private fun broadcastAddresses(): Set<InetAddress> = buildSet {
        runCatching {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.interfaceAddresses }
                .mapNotNull { it.broadcast }
                .forEach(::add)
        }
        runCatching {
            add(InetAddress.getByName("255.255.255.255"))
        }
    }

    companion object {
        const val DEFAULT_PORT = 8788
        private const val REFRESH_MS = 5_000L

        fun payload(
            endpoints: List<String>,
            now: Long = System.currentTimeMillis(),
        ): String = JSONObject()
            .put("service", "xiaoying-journal")
            .put("version", 1)
            .put("sentAt", now)
            .put("endpoints", JSONArray(endpoints.distinct()))
            .toString()
    }
}
