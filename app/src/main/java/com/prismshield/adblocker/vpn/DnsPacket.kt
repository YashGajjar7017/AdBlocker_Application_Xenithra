package com.prismshield.adblocker.vpn

import java.nio.ByteBuffer

/**
 * Pure Kotlin IPv4 / IPv6 + UDP + DNS wire packet parser and builder.
 * Designed for local Android VpnService DNS interception with zero external native dependencies.
 */
object DnsPacket {

    const val PROTO_UDP = 17
    const val QTYPE_A = 1
    const val QTYPE_AAAA = 28
    const val QTYPE_HTTPS = 65
    const val QTYPE_SVCB = 64

    data class ParsedQuery(
        val ipVersion: Int,
        val ipHeaderLength: Int,
        val srcAddress: ByteArray,
        val dstAddress: ByteArray,
        val srcPort: Int,
        val dstPort: Int,
        val dnsPayload: ByteArray,
        val transactionId: Int,
        val queryDomain: String,
        val qType: Int,
        val qClass: Int,
        val questionEndOffset: Int
    ) {
        val qTypeName: String
            get() = when (qType) {
                1 -> "A"
                28 -> "AAAA"
                5 -> "CNAME"
                16 -> "TXT"
                64 -> "SVCB"
                65 -> "HTTPS"
                else -> "TYPE$qType"
            }
    }

    fun parse(packet: ByteArray, length: Int): ParsedQuery? {
        if (length < 28) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        return when (version) {
            4 -> parseIpv4(packet, length)
            6 -> parseIpv6(packet, length)
            else -> null
        }
    }

    private fun parseIpv4(packet: ByteArray, length: Int): ParsedQuery? {
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || length < ihl + 8 + 12) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != PROTO_UDP) return null

        val srcAddr = packet.copyOfRange(12, 16)
        val dstAddr = packet.copyOfRange(16, 20)

        val srcPort = ((packet[ihl].toInt() and 0xFF) shl 8) or (packet[ihl + 1].toInt() and 0xFF)
        val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
        if (dstPort != 53) return null

        val udpLength = ((packet[ihl + 4].toInt() and 0xFF) shl 8) or (packet[ihl + 5].toInt() and 0xFF)
        val dnsStart = ihl + 8
        val dnsLen = minOf(length - dnsStart, udpLength - 8)
        if (dnsLen < 12) return null

        val dnsPayload = packet.copyOfRange(dnsStart, dnsStart + dnsLen)
        return parseDnsHeaderAndQuestion(
            ipVersion = 4,
            ipHeaderLength = ihl,
            srcAddr = srcAddr,
            dstAddr = dstAddr,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload
        )
    }

    private fun parseIpv6(packet: ByteArray, length: Int): ParsedQuery? {
        if (length < 40 + 8 + 12) return null
        val nextHeader = packet[6].toInt() and 0xFF
        if (nextHeader != PROTO_UDP) return null

        val srcAddr = packet.copyOfRange(8, 24)
        val dstAddr = packet.copyOfRange(24, 40)

        val ihl = 40
        val srcPort = ((packet[ihl].toInt() and 0xFF) shl 8) or (packet[ihl + 1].toInt() and 0xFF)
        val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
        if (dstPort != 53) return null

        val udpLength = ((packet[ihl + 4].toInt() and 0xFF) shl 8) or (packet[ihl + 5].toInt() and 0xFF)
        val dnsStart = ihl + 8
        val dnsLen = minOf(length - dnsStart, udpLength - 8)
        if (dnsLen < 12) return null

        val dnsPayload = packet.copyOfRange(dnsStart, dnsStart + dnsLen)
        return parseDnsHeaderAndQuestion(
            ipVersion = 6,
            ipHeaderLength = ihl,
            srcAddr = srcAddr,
            dstAddr = dstAddr,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload
        )
    }

    private fun parseDnsHeaderAndQuestion(
        ipVersion: Int,
        ipHeaderLength: Int,
        srcAddr: ByteArray,
        dstAddr: ByteArray,
        srcPort: Int,
        dstPort: Int,
        dnsPayload: ByteArray
    ): ParsedQuery? {
        if (dnsPayload.size < 12) return null
        val flags = ((dnsPayload[2].toInt() and 0xFF) shl 8) or (dnsPayload[3].toInt() and 0xFF)
        val isResponse = (flags and 0x8000) != 0
        if (isResponse) return null

        val qdCount = ((dnsPayload[4].toInt() and 0xFF) shl 8) or (dnsPayload[5].toInt() and 0xFF)
        if (qdCount < 1) return null

        val txId = ((dnsPayload[0].toInt() and 0xFF) shl 8) or (dnsPayload[1].toInt() and 0xFF)
        val (domain, offsetAfterName) = readDomainName(dnsPayload, 12) ?: return null
        if (offsetAfterName + 4 > dnsPayload.size) return null

        val qType = ((dnsPayload[offsetAfterName].toInt() and 0xFF) shl 8) or
            (dnsPayload[offsetAfterName + 1].toInt() and 0xFF)
        val qClass = ((dnsPayload[offsetAfterName + 2].toInt() and 0xFF) shl 8) or
            (dnsPayload[offsetAfterName + 3].toInt() and 0xFF)

        return ParsedQuery(
            ipVersion = ipVersion,
            ipHeaderLength = ipHeaderLength,
            srcAddress = srcAddr,
            dstAddress = dstAddr,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload,
            transactionId = txId,
            queryDomain = domain.lowercase(),
            qType = qType,
            qClass = qClass,
            questionEndOffset = offsetAfterName + 4
        )
    }

    private fun readDomainName(buf: ByteArray, startOffset: Int): Pair<String, Int>? {
        val sb = StringBuilder()
        var offset = startOffset
        var jumped = false
        var endOffset = startOffset
        var steps = 0

        while (offset < buf.size && steps < 128) {
            steps++
            val len = buf[offset].toInt() and 0xFF
            if (len == 0) {
                if (!jumped) endOffset = offset + 1
                return sb.toString() to endOffset
            }
            if ((len and 0xC0) == 0xC0) {
                if (offset + 1 >= buf.size) return null
                val pointer = ((len and 0x3F) shl 8) or (buf[offset + 1].toInt() and 0xFF)
                if (!jumped) endOffset = offset + 2
                jumped = true
                offset = pointer
            } else {
                offset++
                if (offset + len > buf.size) return null
                if (sb.isNotEmpty()) sb.append('.')
                for (i in 0 until len) {
                    sb.append((buf[offset + i].toInt() and 0xFF).toChar())
                }
                offset += len
            }
        }
        return null
    }

    /**
     * Synthesizes a fast local blocked DNS wire payload:
     * - A (1): returns 0.0.0.0 with 60s TTL
     * - AAAA (28): returns :: with 60s TTL
     * - Other types (HTTPS/SVCB/etc.): returns NXDOMAIN (RCODE=3)
     */
    fun buildBlockedDnsResponse(query: ParsedQuery): ByteArray {
        val questionSection = query.dnsPayload.copyOfRange(12, query.questionEndOffset)
        val rdBit = query.dnsPayload[2].toInt() and 0x01

        val isA = query.qType == QTYPE_A
        val isAaaa = query.qType == QTYPE_AAAA

        if (isA || isAaaa) {
            val rdataLen = if (isA) 4 else 16
            // Header (12) + Question + Answer (Name ptr 2 + Type 2 + Class 2 + TTL 4 + RDLength 2 + RData)
            val totalLen = 12 + questionSection.size + 12 + rdataLen
            val out = ByteArray(totalLen)
            // TxID
            out[0] = query.dnsPayload[0]
            out[1] = query.dnsPayload[1]
            // Flags: QR=1, AA=0, TC=0, RD=copied | RA=1, Z=0, RCODE=0
            out[2] = (0x80 or rdBit).toByte()
            out[3] = 0x80.toByte()
            // QDCOUNT = 1, ANCOUNT = 1
            out[4] = 0; out[5] = 1
            out[6] = 0; out[7] = 1
            // Question
            System.arraycopy(questionSection, 0, out, 12, questionSection.size)
            var p = 12 + questionSection.size
            // Answer: pointer to offset 12 (0xC00C)
            out[p++] = 0xC0.toByte(); out[p++] = 0x0C
            // TYPE
            out[p++] = (query.qType ushr 8).toByte(); out[p++] = (query.qType and 0xFF).toByte()
            // CLASS = IN (1)
            out[p++] = 0; out[p++] = 1
            // TTL = 60 seconds
            out[p++] = 0; out[p++] = 0; out[p++] = 0; out[p++] = 60
            // RDLENGTH
            out[p++] = 0; out[p++] = rdataLen.toByte()
            // RDATA is already all zeros (0.0.0.0 or ::)
            return out
        } else {
            // NXDOMAIN
            val out = ByteArray(12 + questionSection.size)
            out[0] = query.dnsPayload[0]
            out[1] = query.dnsPayload[1]
            out[2] = (0x80 or rdBit).toByte()
            out[3] = 0x83.toByte() // RA=1, RCODE=3 (NXDOMAIN)
            out[4] = 0; out[5] = 1
            System.arraycopy(questionSection, 0, out, 12, questionSection.size)
            return out
        }
    }

    /**
     * Wraps a DNS response payload back into an IPv4 or IPv6 UDP packet addressed to the original sender.
     */
    fun wrapResponsePacket(query: ParsedQuery, dnsResponse: ByteArray): ByteArray {
        return if (query.ipVersion == 4) {
            wrapIpv4Udp(
                srcIp = query.dstAddress,
                dstIp = query.srcAddress,
                srcPort = query.dstPort,
                dstPort = query.srcPort,
                payload = dnsResponse
            )
        } else {
            wrapIpv6Udp(
                srcIp = query.dstAddress,
                dstIp = query.srcAddress,
                srcPort = query.dstPort,
                dstPort = query.srcPort,
                payload = dnsResponse
            )
        }
    }

    fun wrapIpv4Udp(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 20 + udpLen
        val packet = ByteArray(totalLen)

        // IPv4 Header (20 bytes)
        packet[0] = 0x45.toByte() // Version 4, IHL 5
        packet[1] = 0x00
        packet[2] = (totalLen ushr 8).toByte()
        packet[3] = (totalLen and 0xFF).toByte()
        packet[4] = 0x00; packet[5] = 0x01 // ID
        packet[6] = 0x40.toByte(); packet[7] = 0x00 // Don't Fragment
        packet[8] = 64 // TTL
        packet[9] = PROTO_UDP.toByte()
        // Checksum initially 0 at [10..11]
        System.arraycopy(srcIp, 0, packet, 12, 4)
        System.arraycopy(dstIp, 0, packet, 16, 4)

        val ipChecksum = computeChecksum(packet, 0, 20)
        packet[10] = (ipChecksum ushr 8).toByte()
        packet[11] = (ipChecksum and 0xFF).toByte()

        // UDP Header (8 bytes)
        packet[20] = (srcPort ushr 8).toByte()
        packet[21] = (srcPort and 0xFF).toByte()
        packet[22] = (dstPort ushr 8).toByte()
        packet[23] = (dstPort and 0xFF).toByte()
        packet[24] = (udpLen ushr 8).toByte()
        packet[25] = (udpLen and 0xFF).toByte()
        // UDP checksum initially 0 at [26..27]
        System.arraycopy(payload, 0, packet, 28, payload.size)

        val udpChecksum = computeIpv4UdpChecksum(srcIp, dstIp, packet, 20, udpLen)
        packet[26] = (udpChecksum ushr 8).toByte()
        packet[27] = (udpChecksum and 0xFF).toByte()

        return packet
    }

    fun wrapIpv6Udp(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 40 + udpLen
        val packet = ByteArray(totalLen)

        // IPv6 Header (40 bytes)
        packet[0] = 0x60.toByte()
        packet[4] = (udpLen ushr 8).toByte()
        packet[5] = (udpLen and 0xFF).toByte()
        packet[6] = PROTO_UDP.toByte()
        packet[7] = 64 // Hop limit
        System.arraycopy(srcIp, 0, packet, 8, 16)
        System.arraycopy(dstIp, 0, packet, 24, 16)

        // UDP Header
        packet[40] = (srcPort ushr 8).toByte()
        packet[41] = (srcPort and 0xFF).toByte()
        packet[42] = (dstPort ushr 8).toByte()
        packet[43] = (dstPort and 0xFF).toByte()
        packet[44] = (udpLen ushr 8).toByte()
        packet[45] = (udpLen and 0xFF).toByte()
        System.arraycopy(payload, 0, packet, 48, payload.size)

        val udpChecksum = computeIpv6UdpChecksum(srcIp, dstIp, packet, 40, udpLen)
        packet[46] = (udpChecksum ushr 8).toByte()
        packet[47] = (udpChecksum and 0xFF).toByte()

        return packet
    }

    fun computeChecksum(buf: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            val word = ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += (buf[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        return (sum.inv() and 0xFFFFL).toInt()
    }

    private fun computeIpv4UdpChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        packet: ByteArray,
        udpOffset: Int,
        udpLen: Int
    ): Int {
        val pseudo = ByteBuffer.allocate(12 + udpLen)
        pseudo.put(srcIp, 0, 4)
        pseudo.put(dstIp, 0, 4)
        pseudo.put(0.toByte())
        pseudo.put(PROTO_UDP.toByte())
        pseudo.putShort(udpLen.toShort())
        pseudo.put(packet, udpOffset, udpLen)
        val checksum = computeChecksum(pseudo.array(), 0, pseudo.capacity())
        return if (checksum == 0) 0xFFFF else checksum
    }

    private fun computeIpv6UdpChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        packet: ByteArray,
        udpOffset: Int,
        udpLen: Int
    ): Int {
        val pseudo = ByteBuffer.allocate(40 + udpLen)
        pseudo.put(srcIp, 0, 16)
        pseudo.put(dstIp, 0, 16)
        pseudo.putInt(udpLen)
        pseudo.put(0.toByte()); pseudo.put(0.toByte()); pseudo.put(0.toByte())
        pseudo.put(PROTO_UDP.toByte())
        pseudo.put(packet, udpOffset, udpLen)
        val checksum = computeChecksum(pseudo.array(), 0, pseudo.capacity())
        return if (checksum == 0) 0xFFFF else checksum
    }
}
