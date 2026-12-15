package com.example.vpn

import com.example.model.VpnRouteOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.roundToInt

object RouteProbeEngine {

    /**
     * Measures genuine TCP connect RTT (in milliseconds) to a route endpoint.
     * Uses FakeLagVpnService.protectSocket(socket) when the local VPN is active
     * so we always report the real physical network latency, never a fake reduced number.
     */
    suspend fun measureSingleRouteLatencyMs(
        host: String,
        port: Int,
        timeoutMs: Int = 1800,
    ): Int? = withContext(Dispatchers.IO) {
        val samples = mutableListOf<Long>()
        repeat(2) {
            var socket: Socket? = null
            try {
                socket = Socket()
                FakeLagVpnService.protectSocketIfActive(socket)
                val startNs = System.nanoTime()
                socket.connect(InetSocketAddress(host, port), timeoutMs)
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
                samples.add(elapsedMs.coerceAtLeast(1L))
            } catch (_: Throwable) {
                // Unreachable or timed out; do not fabricate latency
            } finally {
                runCatching { socket?.close() }
            }
        }
        if (samples.isEmpty()) {
            null
        } else {
            samples.average().roundToInt().coerceAtLeast(1)
        }
    }

    suspend fun probeAllRoutes(routes: List<VpnRouteOption>): List<VpnRouteOption> =
        withContext(Dispatchers.IO) {
            routes.map { route ->
                async {
                    val rtt = measureSingleRouteLatencyMs(route.probeHost, route.probePort)
                    route.copy(
                        measuredPingMs = rtt,
                        isReachable = rtt != null,
                    )
                }
            }.awaitAll()
        }
}
