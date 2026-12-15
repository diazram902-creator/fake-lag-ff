package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.LagConfig
import com.example.model.LagMode
import com.example.model.TrafficScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt
import kotlin.random.Random

class FakeLagVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"
        const val ACTION_RECONFIGURE = "com.example.vpn.ACTION_RECONFIGURE"
        private const val CHANNEL_ID = "spartan_vpn_channel"
        private const val NOTIFICATION_ID = 4002

        @Volatile
        private var activeInstance: FakeLagVpnService? = null

        fun stopNow(context: Context? = null) {
            activeInstance?.let { service ->
                service.shutdownTunnel()
                service.stopSelf()
            }
            if (context != null) {
                runCatching {
                    context.applicationContext.stopService(
                        Intent(context.applicationContext, FakeLagVpnService::class.java)
                    )
                }
            }
        }

        fun protectSocketIfActive(socket: Socket) {
            runCatching { activeInstance?.protect(socket) }
        }
    }

    private data class UdpFlowKey(
        val srcIpInt: Int,
        val srcPort: Int,
        val dstIpInt: Int,
        val dstPort: Int,
    )

    private data class TcpFlowKey(
        val srcIpInt: Int,
        val srcPort: Int,
        val dstIpInt: Int,
        val dstPort: Int,
    )

    private class UdpFlowEntry(
        val socket: DatagramSocket,
        val srcIp: ByteArray,
        val dstIp: ByteArray,
        val srcPort: Int,
        val dstPort: Int,
        @Volatile var lastActiveMs: Long = System.currentTimeMillis(),
    )

    private inner class TcpSession(
        val key: TcpFlowKey,
        val clientIp: ByteArray,
        val serverIp: ByteArray,
        val clientPort: Int,
        val serverPort: Int,
        initialClientSeq: Long,
    ) {
        var socket: Socket? = null
        var clientNextSeq: Long = (initialClientSeq + 1) and 0xFFFFFFFFL
        var serverSeq: Long = Random.nextLong(10_000L, 1_000_000L)
        val connected = AtomicBoolean(false)
        val closed = AtomicBoolean(false)
        val outboundChannel = Channel<ByteArray>(capacity = 32)
        @Volatile var lastActiveMs: Long = System.currentTimeMillis()
    }

    private var serviceScope: CoroutineScope? = null
    private var tunJob: Job? = null
    private var vpnInterface: ParcelFileDescriptor? = null
    private val isTunnelRunning = AtomicBoolean(false)

    private val udpFlows = ConcurrentHashMap<UdpFlowKey, UdpFlowEntry>()
    private val tcpFlows = ConcurrentHashMap<TcpFlowKey, TcpSession>()
    private val tunWriteLock = Any()

    private val frozenInboundQueue = ArrayDeque<ByteArray>(64)
    private val frozenQueueLock = Any()
    private val processedCounter = AtomicLong(0)
    private val delayedCounter = AtomicLong(0)
    private val droppedCounter = AtomicLong(0)
    private val txBytesCounter = AtomicLong(0)
    private val rxBytesCounter = AtomicLong(0)

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                ensureForeground()
                LagSimulationManager.emergencyShutdownAll(applicationContext)
                shutdownTunnel()
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_RECONFIGURE -> {
                ensureForeground()
                shutdownTunnel()
                startTunnel()
                return START_NOT_STICKY
            }

            else -> {
                ensureForeground()
                if (!isTunnelRunning.get()) {
                    startTunnel()
                }
                return START_NOT_STICKY
            }
        }
    }

    private fun ensureForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // Guarantee network is never left locked if app is swiped away unexpectedly
        LagSimulationManager.emergencyShutdownAll(applicationContext)
        shutdownTunnel()
        stopSelf()
    }

    override fun onRevoke() {
        super.onRevoke()
        LagSimulationManager.emergencyShutdownAll(applicationContext)
        shutdownTunnel()
        stopSelf()
    }

    override fun onDestroy() {
        shutdownTunnel()
        if (activeInstance === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    private fun startTunnel() {
        if (prepare(this) != null) {
            LagSimulationManager.reportVpnError("Se requiere autorización VPN del sistema.")
            stopSelf()
            return
        }

        val cfg = LagSimulationManager.config.value
        val route = LagSimulationManager.getSelectedVpnRoute()
        val builder = Builder()
            .setSession("${getString(R.string.vpn_service_name)} • ${route.name}")
            .addAddress("10.10.0.2", 32)
            .addRoute("0.0.0.0", 0)
            .addDnsServer(route.dnsPrimary)
            .addDnsServer(route.dnsSecondary)
            .setMtu(1500)

        var appliedAllowedList = false
        if (cfg.trafficScope == TrafficScope.SELECTED_APPS && cfg.selectedPackages.isNotEmpty()) {
            for (pkg in cfg.selectedPackages) {
                if (pkg == packageName) continue
                try {
                    packageManager.getPackageInfo(pkg, 0)
                    builder.addAllowedApplication(pkg)
                    appliedAllowedList = true
                } catch (_: PackageManager.NameNotFoundException) {
                } catch (_: Exception) {
                }
            }
        }
        if (!appliedAllowedList) {
            runCatching { builder.addDisallowedApplication(packageName) }
        }

        val pfd = try {
            builder.establish()
        } catch (e: Exception) {
            LagSimulationManager.reportVpnError("No se pudo iniciar la interfaz VPN local: ${e.message}")
            stopSelf()
            return
        }

        if (pfd == null) {
            LagSimulationManager.reportVpnError("La interfaz VPN local devolvió nulo.")
            stopSelf()
            return
        }

        vpnInterface = pfd
        isTunnelRunning.set(true)
        serviceScope?.cancel()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        serviceScope = scope

        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)

        // Telemetry & throughput ticker (250ms window -> accurate bytes/sec + freeze flush)
        scope.launch {
            var lastWindowTime = System.currentTimeMillis()
            while (isActive && isTunnelRunning.get()) {
                delay(250L)
                val now = System.currentTimeMillis()
                val elapsedMs = (now - lastWindowTime).coerceAtLeast(1L)
                lastWindowTime = now

                val activeCfg = LagSimulationManager.config.value
                val fakeLagEnabled = LagSimulationManager.runtimeState.value.isRunning
                val condition = if (fakeLagEnabled) {
                    evaluateLagCondition(activeCfg, now)
                } else {
                    LagConditionSnapshot(
                        delayMs = 0L,
                        effectivePingMs = 0,
                        effectiveLossPercent = 0,
                        shouldDrop = false,
                        freezeNow = false,
                    )
                }

                if (!condition.freezeNow) {
                    flushFrozenQueue(scope, output)
                }

                val proc = processedCounter.getAndSet(0)
                val del = delayedCounter.getAndSet(0)
                val drp = droppedCounter.getAndSet(0)
                val txDelta = txBytesCounter.getAndSet(0)
                val rxDelta = rxBytesCounter.getAndSet(0)

                val uploadBps = (txDelta * 1000L) / elapsedMs
                val downloadBps = (rxDelta * 1000L) / elapsedMs

                LagSimulationManager.updateTelemetry(
                    simulatedPingMs = condition.effectivePingMs,
                    packetLossPercent = condition.effectiveLossPercent,
                    isFreezeHolding = condition.freezeNow,
                    processedDelta = proc,
                    delayedDelta = del,
                    droppedDelta = drp,
                    txDeltaBytes = txDelta,
                    rxDeltaBytes = rxDelta,
                    uploadBps = uploadBps,
                    downloadBps = downloadBps,
                )
                cleanupIdleFlows()
            }
        }

        tunJob = scope.launch {
            val readBuffer = ByteArray(4096)
            try {
                while (isActive && isTunnelRunning.get()) {
                    val bytesRead = input.read(readBuffer)
                    if (bytesRead <= 0) {
                        if (bytesRead < 0) break
                        delay(5L)
                        continue
                    }
                    val packetCopy = readBuffer.copyOf(bytesRead)
                    processedCounter.incrementAndGet()
                    txBytesCounter.addAndGet(bytesRead.toLong())

                    val runtime = LagSimulationManager.runtimeState.value
                    if (!runtime.isRunning) {
                        // Clean Spartan VPN pass-through mode without artificial lag
                        flushFrozenQueue(scope, output)
                        dispatchPacket(scope, packetCopy, output)
                        continue
                    }

                    val activeCfg = LagSimulationManager.config.value
                    val condition = evaluateLagCondition(activeCfg, System.currentTimeMillis())

                    if (condition.freezeNow) {
                        if (activeCfg.enableFullFreeze && !activeCfg.enableConnectionFreeze) {
                            droppedCounter.incrementAndGet()
                        } else {
                            synchronized(frozenQueueLock) {
                                if (frozenInboundQueue.size < 48) {
                                    frozenInboundQueue.addLast(packetCopy)
                                } else {
                                    droppedCounter.incrementAndGet()
                                }
                            }
                        }
                        continue
                    }

                    if (condition.shouldDrop) {
                        droppedCounter.incrementAndGet()
                        continue
                    }

                    if (condition.delayMs > 12L) {
                        delayedCounter.incrementAndGet()
                        scope.launch {
                            delay(condition.delayMs)
                            if (isTunnelRunning.get()) {
                                dispatchPacket(scope, packetCopy, output)
                            }
                        }
                    } else {
                        dispatchPacket(scope, packetCopy, output)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }

    private data class LagConditionSnapshot(
        val delayMs: Long,
        val effectivePingMs: Int,
        val effectiveLossPercent: Int,
        val shouldDrop: Boolean,
        val freezeNow: Boolean,
    )

    private fun evaluateLagCondition(cfg: LagConfig, nowMs: Long): LagConditionSnapshot {
        val scale = (cfg.intensityPercent / 100f).coerceIn(0.01f, 1.0f)

        val randomSpikeFactor = if (cfg.mode == LagMode.RANDOM_LAG) {
            val bucket = (nowMs / 1100L)
            val seeded = Random(bucket).nextFloat()
            0.45f + seeded * 0.95f
        } else {
            1.0f
        }

        val freezeNow = when {
            cfg.enableFullFreeze -> true
            cfg.enableConnectionFreeze -> {
                val cycle = nowMs % 3600L
                cycle < (2200L * scale.coerceAtLeast(0.4f)).toLong()
            }
            cfg.enableMicroCuts -> {
                val cycle = nowMs % 1350L
                cycle < (420L * scale.coerceAtLeast(0.4f)).toLong()
            }
            else -> false
        }

        val baseDelay = if (cfg.enablePingAlto) {
            (cfg.basePingMs * scale * randomSpikeFactor).roundToInt()
        } else {
            0
        }

        val jitterOffset = if (cfg.enableJitter && cfg.jitterMs > 0) {
            val maxJit = (cfg.jitterMs * scale * randomSpikeFactor).roundToInt().coerceAtLeast(1)
            Random.nextInt(0, maxJit + 1)
        } else {
            0
        }

        val totalDelay = (baseDelay + jitterOffset).coerceIn(0, 2600).toLong()

        val effectiveLoss = if (cfg.enablePacketLoss) {
            (cfg.packetLossPercent * scale * randomSpikeFactor).roundToInt().coerceIn(0, 98)
        } else {
            0
        }

        val shouldDrop = effectiveLoss > 0 && Random.nextInt(100) < effectiveLoss
        val displayPing = if (freezeNow) 999 else totalDelay.toInt().coerceAtLeast(24)

        return LagConditionSnapshot(
            delayMs = totalDelay,
            effectivePingMs = displayPing,
            effectiveLossPercent = if (freezeNow) 100 else effectiveLoss,
            shouldDrop = shouldDrop,
            freezeNow = freezeNow,
        )
    }

    private fun flushFrozenQueue(
        scope: CoroutineScope,
        output: FileOutputStream,
    ) {
        val drained = mutableListOf<ByteArray>()
        synchronized(frozenQueueLock) {
            while (frozenInboundQueue.isNotEmpty()) {
                drained.add(frozenInboundQueue.removeFirst())
            }
        }
        if (drained.isEmpty()) return
        for (pkt in drained) {
            if (!isTunnelRunning.get()) break
            dispatchPacket(scope, pkt, output)
        }
    }

    private fun dispatchPacket(
        scope: CoroutineScope,
        packet: ByteArray,
        output: FileOutputStream,
    ) {
        val ipInfo = PacketUtils.parseIpHeader(packet, packet.size) ?: return
        when (ipInfo.protocol) {
            PacketUtils.PROTOCOL_UDP -> handleUdpPacket(scope, packet, ipInfo, output)
            PacketUtils.PROTOCOL_TCP -> handleTcpPacket(scope, packet, ipInfo, output)
        }
    }

    private fun handleUdpPacket(
        scope: CoroutineScope,
        packet: ByteArray,
        ipInfo: PacketUtils.IpPacketInfo,
        output: FileOutputStream,
    ) {
        val udp = PacketUtils.parseUdpHeader(packet, ipInfo) ?: return
        val key = UdpFlowKey(ipInfo.srcIpInt, udp.srcPort, ipInfo.dstIpInt, udp.dstPort)

        var entry = udpFlows[key]
        if (entry == null) {
            if (udpFlows.size > 128) {
                cleanupIdleFlows(forceOldest = true)
            }
            val socket = try {
                DatagramSocket().apply {
                    soTimeout = 15_000
                    protect(this)
                }
            } catch (_: Exception) {
                return
            }

            val created = UdpFlowEntry(
                socket = socket,
                srcIp = ipInfo.srcIpBytes,
                dstIp = ipInfo.dstIpBytes,
                srcPort = udp.srcPort,
                dstPort = udp.dstPort,
            )
            val existing = udpFlows.putIfAbsent(key, created)
            if (existing != null) {
                runCatching { socket.close() }
                entry = existing
            } else {
                entry = created
                startUdpReader(scope, key, created, output)
            }
        }

        entry.lastActiveMs = System.currentTimeMillis()
        val payload = ByteArray(udp.payloadLength)
        if (udp.payloadLength > 0) {
            System.arraycopy(packet, udp.payloadOffset, payload, 0, udp.payloadLength)
        }

        try {
            val dstAddr = PacketUtils.ipBytesToAddress(ipInfo.dstIpBytes)
            val datagram = DatagramPacket(payload, payload.size, dstAddr, udp.dstPort)
            entry.socket.send(datagram)
        } catch (_: Exception) {
            udpFlows.remove(key)?.let { runCatching { it.socket.close() } }
        }
    }

    private fun startUdpReader(
        scope: CoroutineScope,
        key: UdpFlowKey,
        entry: UdpFlowEntry,
        output: FileOutputStream,
    ) {
        scope.launch {
            val recvBuf = ByteArray(4096)
            val dgram = DatagramPacket(recvBuf, recvBuf.size)
            try {
                while (isActive && isTunnelRunning.get() && !entry.socket.isClosed) {
                    entry.socket.receive(dgram)
                    entry.lastActiveMs = System.currentTimeMillis()

                    val fakeLagEnabled = LagSimulationManager.runtimeState.value.isRunning
                    if (fakeLagEnabled) {
                        val activeCfg = LagSimulationManager.config.value
                        val condition = evaluateLagCondition(activeCfg, System.currentTimeMillis())
                        if (condition.shouldDrop || condition.freezeNow) {
                            droppedCounter.incrementAndGet()
                            continue
                        }
                        val respLen = dgram.length
                        val respData = recvBuf.copyOf(respLen)
                        val writeBlock = suspend {
                            val ipReply = PacketUtils.buildUdpPacket(
                                srcIp = entry.dstIp,
                                dstIp = entry.srcIp,
                                srcPort = entry.dstPort,
                                dstPort = entry.srcPort,
                                payload = respData,
                                payloadLength = respLen,
                            )
                            rxBytesCounter.addAndGet(ipReply.size.toLong())
                            writeToTun(output, ipReply)
                        }
                        if (condition.delayMs > 12L) {
                            launch {
                                delay(condition.delayMs)
                                if (isTunnelRunning.get()) writeBlock()
                            }
                        } else {
                            writeBlock()
                        }
                    } else {
                        val respLen = dgram.length
                        val respData = recvBuf.copyOf(respLen)
                        val ipReply = PacketUtils.buildUdpPacket(
                            srcIp = entry.dstIp,
                            dstIp = entry.srcIp,
                            srcPort = entry.dstPort,
                            dstPort = entry.srcPort,
                            payload = respData,
                            payloadLength = respLen,
                        )
                        rxBytesCounter.addAndGet(ipReply.size.toLong())
                        writeToTun(output, ipReply)
                    }
                }
            } catch (_: Exception) {
            } finally {
                udpFlows.remove(key)
                runCatching { entry.socket.close() }
            }
        }
    }

    private fun handleTcpPacket(
        scope: CoroutineScope,
        packet: ByteArray,
        ipInfo: PacketUtils.IpPacketInfo,
        output: FileOutputStream,
    ) {
        val tcp = PacketUtils.parseTcpHeader(packet, ipInfo) ?: return
        val key = TcpFlowKey(ipInfo.srcIpInt, tcp.srcPort, ipInfo.dstIpInt, tcp.dstPort)

        val isSyn = (tcp.flags and PacketUtils.TCP_SYN) != 0
        val isFin = (tcp.flags and PacketUtils.TCP_FIN) != 0
        val isRst = (tcp.flags and PacketUtils.TCP_RST) != 0

        if (isSyn && (tcp.flags and PacketUtils.TCP_ACK) == 0) {
            tcpFlows.remove(key)?.let { closeTcpSession(it) }
            val session = TcpSession(
                key = key,
                clientIp = ipInfo.srcIpBytes,
                serverIp = ipInfo.dstIpBytes,
                clientPort = tcp.srcPort,
                serverPort = tcp.dstPort,
                initialClientSeq = tcp.seqNum,
            )
            tcpFlows[key] = session

            scope.launch {
                try {
                    val sock = Socket()
                    protect(sock)
                    sock.tcpNoDelay = true
                    sock.soTimeout = 20_000
                    sock.connect(
                        InetSocketAddress(PacketUtils.ipBytesToAddress(session.serverIp), session.serverPort),
                        8_000,
                    )
                    session.socket = sock
                    session.connected.set(true)

                    val synAck = PacketUtils.buildTcpPacket(
                        srcIp = session.serverIp,
                        dstIp = session.clientIp,
                        srcPort = session.serverPort,
                        dstPort = session.clientPort,
                        seqNum = session.serverSeq,
                        ackNum = session.clientNextSeq,
                        flags = PacketUtils.TCP_SYN or PacketUtils.TCP_ACK,
                    )
                    session.serverSeq = (session.serverSeq + 1) and 0xFFFFFFFFL
                    writeToTun(output, synAck)

                    startTcpLoops(scope, session, sock, output)
                } catch (_: Exception) {
                    val rst = PacketUtils.buildTcpPacket(
                        srcIp = session.serverIp,
                        dstIp = session.clientIp,
                        srcPort = session.serverPort,
                        dstPort = session.clientPort,
                        seqNum = session.serverSeq,
                        ackNum = session.clientNextSeq,
                        flags = PacketUtils.TCP_RST or PacketUtils.TCP_ACK,
                    )
                    writeToTun(output, rst)
                    tcpFlows.remove(key)
                    closeTcpSession(session)
                }
            }
            return
        }

        val session = tcpFlows[key] ?: return
        session.lastActiveMs = System.currentTimeMillis()

        if (isRst) {
            tcpFlows.remove(key)
            closeTcpSession(session)
            return
        }

        if (tcp.payloadLength > 0) {
            val expectedSeq = session.clientNextSeq
            val seqDelta = (tcp.seqNum - expectedSeq) and 0xFFFFFFFFL
            // Ignore retransmitted bytes already acknowledged; only advance on expected or forward segment
            if (seqDelta < 0x80000000L) {
                val payload = ByteArray(tcp.payloadLength)
                System.arraycopy(packet, tcp.payloadOffset, payload, 0, tcp.payloadLength)
                session.clientNextSeq = (tcp.seqNum + tcp.payloadLength) and 0xFFFFFFFFL
                session.outboundChannel.trySend(payload)
            }

            val ackPkt = PacketUtils.buildTcpPacket(
                srcIp = session.serverIp,
                dstIp = session.clientIp,
                srcPort = session.serverPort,
                dstPort = session.clientPort,
                seqNum = session.serverSeq,
                ackNum = session.clientNextSeq,
                flags = PacketUtils.TCP_ACK,
            )
            writeToTun(output, ackPkt)
        }

        if (isFin) {
            session.clientNextSeq = (session.clientNextSeq + 1) and 0xFFFFFFFFL
            val finAck = PacketUtils.buildTcpPacket(
                srcIp = session.serverIp,
                dstIp = session.clientIp,
                srcPort = session.serverPort,
                dstPort = session.clientPort,
                seqNum = session.serverSeq,
                ackNum = session.clientNextSeq,
                flags = PacketUtils.TCP_FIN or PacketUtils.TCP_ACK,
            )
            writeToTun(output, finAck)
            tcpFlows.remove(key)
            closeTcpSession(session)
        }
    }

    private fun startTcpLoops(
        scope: CoroutineScope,
        session: TcpSession,
        sock: Socket,
        output: FileOutputStream,
    ) {
        scope.launch {
            try {
                val outStream = sock.getOutputStream()
                for (chunk in session.outboundChannel) {
                    if (!isTunnelRunning.get() || session.closed.get()) break
                    outStream.write(chunk)
                    outStream.flush()
                }
            } catch (_: Exception) {
                tcpFlows.remove(session.key)
                closeTcpSession(session)
            }
        }

        scope.launch {
            val inBuf = ByteArray(1400)
            try {
                val inStream = sock.getInputStream()
                while (isActive && isTunnelRunning.get() && !session.closed.get()) {
                    val read = inStream.read(inBuf)
                    if (read <= 0) break
                    session.lastActiveMs = System.currentTimeMillis()

                    if (LagSimulationManager.runtimeState.value.isRunning) {
                        val activeCfg = LagSimulationManager.config.value
                        val condition = evaluateLagCondition(activeCfg, System.currentTimeMillis())
                        if (condition.delayMs > 12L) {
                            delay(condition.delayMs)
                        }
                    }
                    if (!isTunnelRunning.get() || session.closed.get()) break

                    val chunk = inBuf.copyOf(read)
                    val seg = PacketUtils.buildTcpPacket(
                        srcIp = session.serverIp,
                        dstIp = session.clientIp,
                        srcPort = session.serverPort,
                        dstPort = session.clientPort,
                        seqNum = session.serverSeq,
                        ackNum = session.clientNextSeq,
                        flags = PacketUtils.TCP_PSH or PacketUtils.TCP_ACK,
                        payload = chunk,
                        payloadLength = read,
                    )
                    session.serverSeq = (session.serverSeq + read) and 0xFFFFFFFFL
                    rxBytesCounter.addAndGet(seg.size.toLong())
                    writeToTun(output, seg)
                }
            } catch (_: Exception) {
            } finally {
                if (!session.closed.get() && isTunnelRunning.get()) {
                    val fin = PacketUtils.buildTcpPacket(
                        srcIp = session.serverIp,
                        dstIp = session.clientIp,
                        srcPort = session.serverPort,
                        dstPort = session.clientPort,
                        seqNum = session.serverSeq,
                        ackNum = session.clientNextSeq,
                        flags = PacketUtils.TCP_FIN or PacketUtils.TCP_ACK,
                    )
                    writeToTun(output, fin)
                }
                tcpFlows.remove(session.key)
                closeTcpSession(session)
            }
        }
    }

    private fun writeToTun(output: FileOutputStream, packet: ByteArray) {
        if (!isTunnelRunning.get()) return
        synchronized(tunWriteLock) {
            runCatching { output.write(packet) }
        }
    }

    private fun closeTcpSession(session: TcpSession) {
        if (session.closed.compareAndSet(false, true)) {
            session.outboundChannel.close()
            runCatching { session.socket?.close() }
        }
    }

    private fun cleanupIdleFlows(forceOldest: Boolean = false) {
        val now = System.currentTimeMillis()
        val udpIterator = udpFlows.entries.iterator()
        while (udpIterator.hasNext()) {
            val item = udpIterator.next()
            if (now - item.value.lastActiveMs > 30_000L || forceOldest) {
                runCatching { item.value.socket.close() }
                udpIterator.remove()
                if (forceOldest) break
            }
        }
        val tcpIterator = tcpFlows.entries.iterator()
        while (tcpIterator.hasNext()) {
            val item = tcpIterator.next()
            if (now - item.value.lastActiveMs > 45_000L) {
                closeTcpSession(item.value)
                tcpIterator.remove()
            }
        }
    }

    private fun shutdownTunnel() {
        if (!isTunnelRunning.compareAndSet(true, false)) {
            runCatching { vpnInterface?.close() }
            vpnInterface = null
            return
        }
        tunJob?.cancel()
        tunJob = null
        serviceScope?.cancel()
        serviceScope = null

        synchronized(frozenQueueLock) {
            frozenInboundQueue.clear()
        }

        udpFlows.values.forEach { runCatching { it.socket.close() } }
        udpFlows.clear()

        tcpFlows.values.forEach { closeTcpSession(it) }
        tcpFlows.clear()

        runCatching { vpnInterface?.close() }
        vpnInterface = null

        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_vpn_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_vpn_desc)
                setShowBadge(false)
            }
            nm.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FakeLagVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("HACK SPARTAN XMX • Motor VPN Coordinador")
            .setContentText("Gestión local activa. Toca DETENER para restaurar la red.")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.action_stop_lag), stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
