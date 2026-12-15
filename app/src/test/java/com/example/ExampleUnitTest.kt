package com.example

import com.example.model.VpnRouteOption
import com.example.overlay.formatBytesCompact
import com.example.overlay.formatMmSs
import com.example.overlay.formatSpeedCompact
import com.example.vpn.PacketUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun udpPacketRoundTrip_preservesPortsAndPayload() {
        val srcIp = byteArrayOf(10, 10, 0, 2)
        val dstIp = byteArrayOf(8, 8, 8, 8)
        val payload = byteArrayOf(1, 2, 3, 4, 5, 6)

        val packet = PacketUtils.buildUdpPacket(
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = 51234,
            dstPort = 53,
            payload = payload,
            payloadLength = payload.size,
        )

        val ipInfo = PacketUtils.parseIpHeader(packet, packet.size)
        assertNotNull(ipInfo)
        assertEquals(PacketUtils.PROTOCOL_UDP, ipInfo!!.protocol)
        assertArrayEquals(srcIp, ipInfo.srcIpBytes)
        assertArrayEquals(dstIp, ipInfo.dstIpBytes)

        val udpInfo = PacketUtils.parseUdpHeader(packet, ipInfo)
        assertNotNull(udpInfo)
        assertEquals(51234, udpInfo!!.srcPort)
        assertEquals(53, udpInfo.dstPort)
        assertEquals(payload.size, udpInfo.payloadLength)
    }

    @Test
    fun tcpPacketRoundTrip_preservesFlagsAndSeqAck() {
        val srcIp = byteArrayOf(10, 10, 0, 2)
        val dstIp = byteArrayOf(1, 1, 1, 1)
        val packet = PacketUtils.buildTcpPacket(
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = 443,
            dstPort = 55000,
            seqNum = 123456L,
            ackNum = 789012L,
            flags = PacketUtils.TCP_SYN or PacketUtils.TCP_ACK,
        )

        val ipInfo = PacketUtils.parseIpHeader(packet, packet.size)
        assertNotNull(ipInfo)
        assertEquals(PacketUtils.PROTOCOL_TCP, ipInfo!!.protocol)

        val tcpInfo = PacketUtils.parseTcpHeader(packet, ipInfo)
        assertNotNull(tcpInfo)
        assertEquals(443, tcpInfo!!.srcPort)
        assertEquals(55000, tcpInfo.dstPort)
        assertEquals(123456L, tcpInfo.seqNum)
        assertEquals(789012L, tcpInfo.ackNum)
        assertEquals(PacketUtils.TCP_SYN or PacketUtils.TCP_ACK, tcpInfo.flags)
    }

    @Test
    fun telemetryFormattersAndRoutes_areValid() {
        assertEquals("00:30", formatMmSs(30))
        assertEquals("02:00", formatMmSs(120))
        assertEquals("512 B", formatBytesCompact(512))
        assertEquals("2.0 KB/s", formatSpeedCompact(2048))
        assertTrue(VpnRouteOption.defaultRoutes.size >= 4)
    }

    @Test
    fun lagModesAndRuntimeDefaults_areConsistent() {
        val extreme = com.example.model.LagMode.EXTREME_LAG
        assertTrue(extreme.defaultPingMs >= 500)
        assertTrue(extreme.connectionFreeze)
        val initial = com.example.model.LagRuntimeState()
        assertEquals(false, initial.isAnyEngineActive)
        assertEquals(false, initial.isAnyBubbleActive)
    }
}
