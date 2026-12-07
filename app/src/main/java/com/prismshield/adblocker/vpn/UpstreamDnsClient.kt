package com.prismshield.adblocker.vpn

import android.net.VpnService
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * Resolves allowed DNS queries upstream either via Encrypted DNS-over-HTTPS (DoH)
 * or direct UDP DNS over a VpnService-protected socket.
 */
class UpstreamDnsClient(private val vpnService: VpnService) {

    fun resolve(
        dnsQueryWire: ByteArray,
        udpServerIp: String,
        dohUrl: String,
        useDoh: Boolean
    ): ByteArray? {
        if (useDoh && dohUrl.isNotBlank()) {
            resolveViaDoh(dnsQueryWire, dohUrl)?.let { return it }
        }
        return resolveViaUdp(dnsQueryWire, udpServerIp)
    }

    private fun resolveViaUdp(dnsQueryWire: ByteArray, serverIp: String): ByteArray? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            vpnService.protect(socket)
            socket.soTimeout = 3500

            val address = InetAddress.getByName(serverIp)
            val requestPacket = DatagramPacket(dnsQueryWire, dnsQueryWire.size, address, 53)
            socket.send(requestPacket)

            val responseBuf = ByteArray(4096)
            val responsePacket = DatagramPacket(responseBuf, responseBuf.size)
            socket.receive(responsePacket)
            responseBuf.copyOf(responsePacket.length)
        } catch (_: Exception) {
            null
        } finally {
            socket?.close()
        }
    }

    private fun resolveViaDoh(dnsQueryWire: ByteArray, dohUrl: String): ByteArray? {
        var connection: HttpsURLConnection? = null
        return try {
            val url = URL(dohUrl)
            connection = (url.openConnection() as HttpsURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 3500
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/dns-message")
                setRequestProperty("Accept", "application/dns-message")
            }
            connection.outputStream.use { out ->
                out.write(dnsQueryWire)
                out.flush()
            }
            if (connection.responseCode !in 200..299) {
                return null
            }
            connection.inputStream.use { input ->
                val baos = ByteArrayOutputStream()
                val buf = ByteArray(2048)
                var read = input.read(buf)
                while (read != -1) {
                    baos.write(buf, 0, read)
                    read = input.read(buf)
                }
                baos.toByteArray().takeIf { it.size >= 12 }
            }
        } catch (_: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
