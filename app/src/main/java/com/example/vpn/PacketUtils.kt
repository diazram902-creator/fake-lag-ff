package com.example.vpn

import java.net.InetAddress
import java.nio.ByteBuffer

object PacketUtils {

    const val PROTOCOL_TCP = 6
    const val PROTOCOL_UDP = 17

    const val TCP_FIN = 0x01
    const val TCP_SYN = 0x02
    const val TCP_RST = 0x04
    const val TCP_PSH = 0x08
    const val TCP_ACK = 0x10

    data class IpPacketInfo(
        val version: Int,
        val ihlBytes: Int,
        val totalLength: Int,
        val protocol: Int,
        val srcIpBytes: ByteArray,
        val dstIpBytes: ByteArray,
        val srcIpInt: Int,
        val dstIpInt: Int,
    )

    data class UdpHeader(
        val srcPort: Int,
        val dstPort: Int,
        val length: Int,
        val payloadOffset: Int,
        val payloadLength: Int,
    )

    data class TcpHeader(
        val srcPort: Int,
        val dstPort: Int,
        val seqNum: Long,
        val ackNum: Long,
        val dataOffsetBytes: Int,
        val flags: Int,
        val windowSize: Int,
        val payloadOffset: Int,
        val payloadLength: Int,
    )

    fun parseIpHeader(buffer: ByteArray, length: Int): IpPacketInfo? {
        if (length < 20) return null
        val verIhl = buffer[0].toInt() and 0xFF
        val version = verIhl ushr 4
        if (version != 4) return null
        val ihlBytes = (verIhl and 0x0F) * 4
        if (ihlBytes < 20 || length < ihlBytes) return null
        val totalLen = ((buffer[2].toInt() and 0xFF) shl 8) or (buffer[3].toInt() and 0xFF)
        val effectiveLen = minOf(totalLen, length)
        val protocol = buffer[9].toInt() and 0xFF
        val srcIpBytes = buffer.copyOfRange(12, 16)
        val dstIpBytes = buffer.copyOfRange(16, 20)
        return IpPacketInfo(
            version = version,
            ihlBytes = ihlBytes,
            totalLength = effectiveLen,
            protocol = protocol,
            srcIpBytes = srcIpBytes,
            dstIpBytes = dstIpBytes,
            srcIpInt = bytesToInt(srcIpBytes),
            dstIpInt = bytesToInt(dstIpBytes),
        )
    }

    fun parseUdpHeader(buffer: ByteArray, ipInfo: IpPacketInfo): UdpHeader? {
        val offset = ipInfo.ihlBytes
        if (ipInfo.totalLength < offset + 8) return null
        val srcPort = ((buffer[offset].toInt() and 0xFF) shl 8) or (buffer[offset + 1].toInt() and 0xFF)
        val dstPort = ((buffer[offset + 2].toInt() and 0xFF) shl 8) or (buffer[offset + 3].toInt() and 0xFF)
        val udpLen = ((buffer[offset + 4].toInt() and 0xFF) shl 8) or (buffer[offset + 5].toInt() and 0xFF)
        val payloadOffset = offset + 8
        val payloadLength = (ipInfo.totalLength - payloadOffset).coerceAtLeast(0)
        return UdpHeader(
            srcPort = srcPort,
            dstPort = dstPort,
            length = udpLen,
            payloadOffset = payloadOffset,
            payloadLength = payloadLength,
        )
    }

    fun parseTcpHeader(buffer: ByteArray, ipInfo: IpPacketInfo): TcpHeader? {
        val offset = ipInfo.ihlBytes
        if (ipInfo.totalLength < offset + 20) return null
        val srcPort = ((buffer[offset].toInt() and 0xFF) shl 8) or (buffer[offset + 1].toInt() and 0xFF)
        val dstPort = ((buffer[offset + 2].toInt() and 0xFF) shl 8) or (buffer[offset + 3].toInt() and 0xFF)
        val seqNum = readUInt32(buffer, offset + 4)
        val ackNum = readUInt32(buffer, offset + 8)
        val dataOffsetBytes = ((buffer[offset + 12].toInt() and 0xF0) ushr 4) * 4
        if (dataOffsetBytes < 20 || ipInfo.totalLength < offset + dataOffsetBytes) return null
        val flags = buffer[offset + 13].toInt() and 0x3F
        val windowSize = ((buffer[offset + 14].toInt() and 0xFF) shl 8) or (buffer[offset + 15].toInt() and 0xFF)
        val payloadOffset = offset + dataOffsetBytes
        val payloadLength = (ipInfo.totalLength - payloadOffset).coerceAtLeast(0)
        return TcpHeader(
            srcPort = srcPort,
            dstPort = dstPort,
            seqNum = seqNum,
            ackNum = ackNum,
            dataOffsetBytes = dataOffsetBytes,
            flags = flags,
            windowSize = windowSize,
            payloadOffset = payloadOffset,
            payloadLength = payloadLength,
        )
    }

    fun buildUdpPacket(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
        payloadLength: Int,
    ): ByteArray {
        val ipHeaderLen = 20
        val udpHeaderLen = 8
        val totalLen = ipHeaderLen + udpHeaderLen + payloadLength
        val packet = ByteArray(totalLen)

        writeIpHeader(packet, totalLen, PROTOCOL_UDP, srcIp, dstIp)

        // UDP header
        packet[20] = (srcPort ushr 8).toByte()
        packet[21] = (srcPort and 0xFF).toByte()
        packet[22] = (dstPort ushr 8).toByte()
        packet[23] = (dstPort and 0xFF).toByte()
        val udpLen = udpHeaderLen + payloadLength
        packet[24] = (udpLen ushr 8).toByte()
        packet[25] = (udpLen and 0xFF).toByte()
        packet[26] = 0
        packet[27] = 0

        if (payloadLength > 0) {
            System.arraycopy(payload, 0, packet, 28, payloadLength)
        }

        val udpChecksum = computeTransportChecksum(srcIp, dstIp, PROTOCOL_UDP, packet, 20, udpLen)
        val finalChecksum = if (udpChecksum == 0) 0xFFFF else udpChecksum
        packet[26] = (finalChecksum ushr 8).toByte()
        packet[27] = (finalChecksum and 0xFF).toByte()

        return packet
    }

    fun buildTcpPacket(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        seqNum: Long,
        ackNum: Long,
        flags: Int,
        windowSize: Int = 32768,
        payload: ByteArray? = null,
        payloadLength: Int = 0,
    ): ByteArray {
        val ipHeaderLen = 20
        val tcpHeaderLen = 20
        val totalLen = ipHeaderLen + tcpHeaderLen + payloadLength
        val packet = ByteArray(totalLen)

        writeIpHeader(packet, totalLen, PROTOCOL_TCP, srcIp, dstIp)

        // TCP header
        packet[20] = (srcPort ushr 8).toByte()
        packet[21] = (srcPort and 0xFF).toByte()
        packet[22] = (dstPort ushr 8).toByte()
        packet[23] = (dstPort and 0xFF).toByte()
        writeUInt32(packet, 24, seqNum)
        writeUInt32(packet, 28, ackNum)
        packet[32] = ((tcpHeaderLen / 4) shl 4).toByte()
        packet[33] = (flags and 0x3F).toByte()
        packet[34] = (windowSize ushr 8).toByte()
        packet[35] = (windowSize and 0xFF).toByte()
        packet[36] = 0
        packet[37] = 0
        packet[38] = 0
        packet[39] = 0

        if (payload != null && payloadLength > 0) {
            System.arraycopy(payload, 0, packet, 40, payloadLength)
        }

        val tcpLen = tcpHeaderLen + payloadLength
        val checksum = computeTransportChecksum(srcIp, dstIp, PROTOCOL_TCP, packet, 20, tcpLen)
        packet[36] = (checksum ushr 8).toByte()
        packet[37] = (checksum and 0xFF).toByte()

        return packet
    }

    private fun writeIpHeader(
        packet: ByteArray,
        totalLen: Int,
        protocol: Int,
        srcIp: ByteArray,
        dstIp: ByteArray,
    ) {
        packet[0] = 0x45.toByte()
        packet[1] = 0x00
        packet[2] = (totalLen ushr 8).toByte()
        packet[3] = (totalLen and 0xFF).toByte()
        packet[4] = 0x00
        packet[5] = 0x01
        packet[6] = 0x40
        packet[7] = 0x00
        packet[8] = 64
        packet[9] = protocol.toByte()
        packet[10] = 0
        packet[11] = 0
        System.arraycopy(srcIp, 0, packet, 12, 4)
        System.arraycopy(dstIp, 0, packet, 16, 4)

        val ipChecksum = computeChecksum(packet, 0, 20)
        packet[10] = (ipChecksum ushr 8).toByte()
        packet[11] = (ipChecksum and 0xFF).toByte()
    }

    private fun computeChecksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i < end - 1) {
            val word = ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += (data[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return (sum.inv() and 0xFFFF).toInt()
    }

    private fun computeTransportChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        protocol: Int,
        packet: ByteArray,
        transportOffset: Int,
        transportLen: Int,
    ): Int {
        var sum = 0L
        // Pseudo-header
        sum += ((srcIp[0].toInt() and 0xFF) shl 8) or (srcIp[1].toInt() and 0xFF)
        sum += ((srcIp[2].toInt() and 0xFF) shl 8) or (srcIp[3].toInt() and 0xFF)
        sum += ((dstIp[0].toInt() and 0xFF) shl 8) or (dstIp[1].toInt() and 0xFF)
        sum += ((dstIp[2].toInt() and 0xFF) shl 8) or (dstIp[3].toInt() and 0xFF)
        sum += protocol
        sum += transportLen

        var i = transportOffset
        val end = transportOffset + transportLen
        while (i < end - 1) {
            val word = ((packet[i].toInt() and 0xFF) shl 8) or (packet[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += (packet[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return (sum.inv() and 0xFFFF).toInt()
    }

    fun ipBytesToAddress(bytes: ByteArray): InetAddress = InetAddress.getByAddress(bytes)

    private fun bytesToInt(b: ByteArray): Int {
        return ByteBuffer.wrap(b).int
    }

    private fun readUInt32(b: ByteArray, offset: Int): Long {
        return ((b[offset].toLong() and 0xFF) shl 24) or
            ((b[offset + 1].toLong() and 0xFF) shl 16) or
            ((b[offset + 2].toLong() and 0xFF) shl 8) or
            (b[offset + 3].toLong() and 0xFF)
    }

    private fun writeUInt32(b: ByteArray, offset: Int, value: Long) {
        b[offset] = ((value ushr 24) and 0xFF).toByte()
        b[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        b[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        b[offset + 3] = (value and 0xFF).toByte()
    }
}
