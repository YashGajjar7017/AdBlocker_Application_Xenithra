package com.prismshield.adblocker

import com.prismshield.adblocker.vpn.DnsCache
import com.prismshield.adblocker.vpn.DnsPacket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class DnsPacketTest {

    private fun buildDnsQueryWire(txId: Int, domain: String, qType: Int): ByteArray {
        val out = ByteArrayOutputStream()
        out.write((txId ushr 8) and 0xFF)
        out.write(txId and 0xFF)
        out.write(0x01); out.write(0x00) // Standard query RD=1
        out.write(0x00); out.write(0x01) // QDCOUNT=1
        out.write(0x00); out.write(0x00) // ANCOUNT=0
        out.write(0x00); out.write(0x00) // NSCOUNT=0
        out.write(0x00); out.write(0x00) // ARCOUNT=0
        for (label in domain.split('.')) {
            out.write(label.length)
            out.write(label.toByteArray(Charsets.US_ASCII))
        }
        out.write(0)
        out.write((qType ushr 8) and 0xFF)
        out.write(qType and 0xFF)
        out.write(0x00); out.write(0x01) // QCLASS=IN
        return out.toByteArray()
    }

    @Test
    fun `parses ipv4 udp dns query and builds valid 0_0_0_0 blocked response`() {
        val dnsWire = buildDnsQueryWire(0x1234, "ads.doubleclick.net", DnsPacket.QTYPE_A)
        val packet = DnsPacket.wrapIpv4Udp(
            srcIp = byteArrayOf(10, 111, 222.toByte(), 1),
            dstIp = byteArrayOf(10, 111, 222.toByte(), 2),
            srcPort = 54321,
            dstPort = 53,
            payload = dnsWire
        )

        val parsed = DnsPacket.parse(packet, packet.size)
        assertNotNull(parsed)
        assertEquals("ads.doubleclick.net", parsed!!.queryDomain)
        assertEquals(0x1234, parsed.transactionId)
        assertEquals(DnsPacket.QTYPE_A, parsed.qType)

        val blockedDns = DnsPacket.buildBlockedDnsResponse(parsed)
        // QR=1, ANCOUNT=1, last 4 bytes are 0.0.0.0
        assertTrue((blockedDns[2].toInt() and 0x80) != 0)
        assertEquals(1, blockedDns[7].toInt() and 0xFF)
        val len = blockedDns.size
        assertEquals(0, blockedDns[len - 4].toInt())
        assertEquals(0, blockedDns[len - 3].toInt())
        assertEquals(0, blockedDns[len - 2].toInt())
        assertEquals(0, blockedDns[len - 1].toInt())

        val wrappedResponse = DnsPacket.wrapResponsePacket(parsed, blockedDns)
        // Verify IPv4 header checksum validates to 0
        assertEquals(0, DnsPacket.computeChecksum(wrappedResponse, 0, 20))
    }

    @Test
    fun `dns cache rewrites transaction id on hit`() {
        val cache = DnsCache()
        val wire = byteArrayOf(0x11, 0x22, 0x81.toByte(), 0x80.toByte(), 0, 1, 0, 1, 0, 0, 0, 0)
        cache.put("example.com", DnsPacket.QTYPE_A, wire)

        val hit = cache.get("example.com", DnsPacket.QTYPE_A, 0xABCD)
        assertNotNull(hit)
        assertEquals(0xAB, hit!![0].toInt() and 0xFF)
        assertEquals(0xCD, hit[1].toInt() and 0xFF)
    }
}
