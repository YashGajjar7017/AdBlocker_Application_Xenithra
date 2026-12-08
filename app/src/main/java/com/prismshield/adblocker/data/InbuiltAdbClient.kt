package com.prismshield.adblocker.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec

data class InbuiltAdbStatus(
    val connected: Boolean = false,
    val host: String = "127.0.0.1",
    val port: Int = 5555,
    val detail: String = "Not connected (enable Wireless/TCP ADB or use Shizuku)"
)

/**
 * Pure-Kotlin local ADB TCP client (`127.0.0.1:<port>`) using Android's standard RSA-authenticated
 * ADB wire protocol (CNXN / AUTH / OPEN / OKAY / WRTE / CLSE).
 */
object InbuiltAdbClient {

    private const val A_CNXN = 0x4e584e43
    private const val A_AUTH = 0x48545541
    private const val A_OPEN = 0x4e45504f
    private const val A_OKAY = 0x59414b4f
    private const val A_CLSE = 0x45534c43
    private const val A_WRTE = 0x45545257

    private const val AUTH_TOKEN = 1
    private const val AUTH_SIGNATURE = 2
    private const val AUTH_RSAPUBLICKEY = 3

    private const val ADB_VERSION = 0x01000000
    private const val ADB_MAXDATA = 256 * 1024

    // ASN.1 DigestInfo prefix for SHA-1 (RFC 3447 Section 9.2)
    private val SHA1_DIGEST_INFO_PREFIX = byteArrayOf(
        0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
        0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14
    )

    private const val BASE64_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    private val _status = MutableStateFlow(InbuiltAdbStatus())
    val status: StateFlow<InbuiltAdbStatus> = _status.asStateFlow()

    private val adbMutex = Mutex()
    private var localIdCounter = 10

    data class AdbFrame(
        val command: Int,
        val arg0: Int,
        val arg1: Int,
        val payload: ByteArray
    )

    suspend fun connectAndTest(
        context: Context,
        host: String = "127.0.0.1",
        port: Int = 5555
    ): RootShellResult = withContext(Dispatchers.IO) {
        val res = runShell(context, "id", host, port, authTimeoutMs = 15_000)
        if (res.success && res.output.contains("uid=")) {
            _status.value = InbuiltAdbStatus(
                connected = true,
                host = host,
                port = port,
                detail = "Inbuilt ADB Connected ($host:$port • ${res.output.lines().firstOrNull().orEmpty()})"
            )
        } else {
            _status.value = InbuiltAdbStatus(
                connected = false,
                host = host,
                port = port,
                detail = "ADB $host:$port: ${res.output.take(80)}"
            )
        }
        res
    }

    suspend fun runShell(
        context: Context,
        command: String,
        host: String = _status.value.host,
        port: Int = _status.value.port,
        authTimeoutMs: Int = 12_000
    ): RootShellResult = withContext(Dispatchers.IO) {
        adbMutex.withLock {
            var socket: Socket? = null
            try {
                val keyPair = loadOrCreateKeyPair(context.filesDir)
                val priv = keyPair.private as RSAPrivateKey
                val pub = keyPair.public as RSAPublicKey

                socket = Socket()
                socket.connect(InetSocketAddress(host, port), 3000)
                socket.soTimeout = authTimeoutMs

                val input = DataInputStream(socket.getInputStream())
                val output = socket.getOutputStream()

                // 1. Handshake: CNXN
                writeFrame(
                    output,
                    A_CNXN,
                    ADB_VERSION,
                    ADB_MAXDATA,
                    "host::features=shell_v2,cmd\u0000".toByteArray(Charsets.UTF_8)
                )

                var sentSignature = false
                var sentPublicKey = false
                var banner = ""

                while (true) {
                    val frame = readFrame(input)
                    when (frame.command) {
                        A_AUTH -> {
                            if (frame.arg0 == AUTH_TOKEN) {
                                if (!sentSignature) {
                                    sentSignature = true
                                    val sig = signTokenPkcs1Sha1(priv, frame.payload)
                                    writeFrame(output, A_AUTH, AUTH_SIGNATURE, 0, sig)
                                } else if (!sentPublicKey) {
                                    sentPublicKey = true
                                    _status.value = InbuiltAdbStatus(
                                        connected = false,
                                        host = host,
                                        port = port,
                                        detail = "Tap 'Allow' on the Android Debugging dialog ($host:$port)..."
                                    )
                                    val pubPayload = encodeAdbPublicKeyPayload(pub)
                                    writeFrame(output, A_AUTH, AUTH_RSAPUBLICKEY, 0, pubPayload)
                                } else {
                                    return@withLock RootShellResult(false, "ADB debugging permission rejected")
                                }
                            }
                        }
                        A_CNXN -> {
                            banner = String(frame.payload, Charsets.UTF_8).trimEnd('\u0000')
                            break
                        }
                        else -> {
                            return@withLock RootShellResult(false, "Unexpected ADB handshake frame 0x${frame.command.toString(16)}")
                        }
                    }
                }

                // 2. Execute shell command cleanly and append exit code marker
                socket.soTimeout = 10_000
                val localId = localIdCounter++
                val marker = "__PRISM_EC__:"
                val wrapped = "($command) 2>&1; echo $marker$?"
                val openDest = "shell:$wrapped\u0000".toByteArray(Charsets.UTF_8)
                writeFrame(output, A_OPEN, localId, 0, openDest)

                var remoteId = 0
                val collected = ByteArrayOutputStream()

                while (true) {
                    val frame = readFrame(input)
                    when (frame.command) {
                        A_OKAY -> {
                            if (frame.arg1 == localId && remoteId == 0) {
                                remoteId = frame.arg0
                            }
                        }
                        A_WRTE -> {
                            if (frame.arg1 == localId) {
                                collected.write(frame.payload)
                                val ackTarget = if (remoteId != 0) remoteId else frame.arg0
                                writeFrame(output, A_OKAY, localId, ackTarget, ByteArray(0))
                            }
                        }
                        A_CLSE -> {
                            if (frame.arg1 == localId) {
                                if (remoteId != 0) {
                                    writeFrame(output, A_CLSE, localId, remoteId, ByteArray(0))
                                }
                                break
                            }
                        }
                    }
                }

                val rawText = String(collected.toByteArray(), Charsets.UTF_8)
                val markerIdx = rawText.lastIndexOf(marker)
                val (cleanOutput, exitCode) = if (markerIdx >= 0) {
                    val body = rawText.substring(0, markerIdx).trim()
                    val code = rawText.substring(markerIdx + marker.length).trim().toIntOrNull() ?: 0
                    body to code
                } else {
                    rawText.trim() to 0
                }

                _status.value = InbuiltAdbStatus(
                    connected = true,
                    host = host,
                    port = port,
                    detail = "Inbuilt ADB Ready ($host:$port • ${banner.substringBefore(';')})"
                )

                RootShellResult(success = exitCode == 0, output = cleanOutput)
            } catch (e: Throwable) {
                val msg = e.localizedMessage ?: "Connection failed"
                _status.value = InbuiltAdbStatus(
                    connected = false,
                    host = host,
                    port = port,
                    detail = "ADB $host:$port disconnected ($msg)"
                )
                RootShellResult(false, msg)
            } finally {
                runCatching { socket?.close() }
            }
        }
    }

    fun buildPacket(command: Int, arg0: Int, arg1: Int, payload: ByteArray): ByteArray {
        val crc = payloadUnsignedSum(payload)
        val magic = command xor -1
        val buf = ByteBuffer.allocate(24 + payload.size).order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(command)
        buf.putInt(arg0)
        buf.putInt(arg1)
        buf.putInt(payload.size)
        buf.putInt(crc)
        buf.putInt(magic)
        if (payload.isNotEmpty()) {
            buf.put(payload)
        }
        return buf.array()
    }

    fun payloadUnsignedSum(payload: ByteArray): Int {
        var sum = 0
        for (b in payload) {
            sum += (b.toInt() and 0xFF)
        }
        return sum
    }

    private fun writeFrame(out: OutputStream, command: Int, arg0: Int, arg1: Int, payload: ByteArray) {
        out.write(buildPacket(command, arg0, arg1, payload))
        out.flush()
    }

    private fun readFrame(input: InputStream): AdbFrame {
        val header = ByteArray(24)
        readExact(input, header)
        val bb = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val cmd = bb.getInt()
        val arg0 = bb.getInt()
        val arg1 = bb.getInt()
        val len = bb.getInt().coerceIn(0, 1024 * 1024)
        bb.getInt() // crc
        bb.getInt() // magic
        val payload = ByteArray(len)
        if (len > 0) {
            readExact(input, payload)
        }
        return AdbFrame(cmd, arg0, arg1, payload)
    }

    private fun readExact(input: InputStream, dest: ByteArray) {
        var offset = 0
        while (offset < dest.size) {
            val read = input.read(dest, offset, dest.size - offset)
            if (read < 0) throw java.io.EOFException("ADB stream closed")
            offset += read
        }
    }

    fun loadOrCreateKeyPair(dir: File): KeyPair {
        val privFile = File(dir, "prism_adb_key.pkcs8")
        val pubFile = File(dir, "prism_adb_key.x509")
        if (privFile.exists() && pubFile.exists()) {
            val loaded = runCatching {
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privFile.readBytes()))
                val pub = kf.generatePublic(X509EncodedKeySpec(pubFile.readBytes()))
                KeyPair(pub, priv)
            }.getOrNull()
            if (loaded != null) return loaded
        }
        val gen = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val kp = gen.generateKeyPair()
        runCatching {
            dir.mkdirs()
            privFile.writeBytes(kp.private.encoded)
            pubFile.writeBytes(kp.public.encoded)
        }
        return kp
    }

    fun signTokenPkcs1Sha1(privateKey: RSAPrivateKey, token: ByteArray): ByteArray {
        val digestInfo = ByteArray(SHA1_DIGEST_INFO_PREFIX.size + token.size)
        System.arraycopy(SHA1_DIGEST_INFO_PREFIX, 0, digestInfo, 0, SHA1_DIGEST_INFO_PREFIX.size)
        System.arraycopy(token, 0, digestInfo, SHA1_DIGEST_INFO_PREFIX.size, token.size)
        val sig = Signature.getInstance("NONEwithRSA")
        sig.initSign(privateKey)
        sig.update(digestInfo)
        return sig.sign()
    }

    /**
     * Encodes an RSA 2048-bit public key into the exact 524-byte ADB RSA struct + Base64 + comment + NUL.
     */
    fun encodeAdbPublicKeyPayload(publicKey: RSAPublicKey, comment: String = "prismshield@android"): ByteArray {
        val words = 64 // 2048 bits / 32 bits
        val n = publicKey.modulus
        val two32 = BigInteger.ONE.shiftLeft(32)
        val n0inv = two32.subtract(n.mod(two32).modInverse(two32)).toLong().toInt()
        val r = BigInteger.ONE.shiftLeft(2048)
        val rr = r.multiply(r).mod(n)

        val struct = ByteBuffer.allocate(524).order(ByteOrder.LITTLE_ENDIAN)
        struct.putInt(words)
        struct.putInt(n0inv)
        putBigIntWordsLe(struct, n, words)
        putBigIntWordsLe(struct, rr, words)
        struct.putInt(publicKey.publicExponent.toInt())

        val b64 = encodeBase64NoWrap(struct.array())
        return "$b64 $comment\u0000".toByteArray(Charsets.UTF_8)
    }

    private fun putBigIntWordsLe(buf: ByteBuffer, value: BigInteger, words: Int) {
        var cur = value
        val mask = BigInteger.valueOf(0xFFFFFFFFL)
        for (i in 0 until words) {
            buf.putInt(cur.and(mask).toInt())
            cur = cur.shiftRight(32)
        }
    }

    fun encodeBase64NoWrap(data: ByteArray): String {
        val out = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val has1 = i + 1 < data.size
            val has2 = i + 2 < data.size
            val b1 = if (has1) data[i + 1].toInt() and 0xFF else 0
            val b2 = if (has2) data[i + 2].toInt() and 0xFF else 0
            val triplet = (b0 shl 16) or (b1 shl 8) or b2
            out.append(BASE64_ALPHABET[(triplet ushr 18) and 0x3F])
            out.append(BASE64_ALPHABET[(triplet ushr 12) and 0x3F])
            out.append(if (has1) BASE64_ALPHABET[(triplet ushr 6) and 0x3F] else '=')
            out.append(if (has2) BASE64_ALPHABET[triplet and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }
}
