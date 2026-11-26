package com.example.data.shell

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.math.BigInteger
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import kotlin.coroutines.resume

/**
 * Pure Java/Android SDK ADB TCP/IP loopback client (`127.0.0.1:<port>`).
 * Persists a deterministic 2048-bit RSA keypair inside `filesDir`, speaks the ADB binary
 * framing protocol (`CNXN`, `AUTH` token/signature/pubkey, `OPEN`, `WRTE`, `OKAY`, `CLSE`),
 * and resolves `_adb-tls-connect._tcp.` on Android 11+ via NsdManager when available.
 */
class AdbLoopbackClient(private val context: Context) {

    @Volatile
    private var connectedPort: Int? = null

    fun isConnected(): Boolean = connectedPort != null
    fun currentPort(): Int? = connectedPort

    fun disconnect() {
        connectedPort = null
    }

    suspend fun discoverLocalAdbPort(timeoutMs: Long = 1500L): Int? = withContext(Dispatchers.IO) {
        val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager
            ?: return@withContext null
        withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                var settled = false
                fun finish(port: Int?) {
                    if (!settled && cont.isActive) {
                        settled = true
                        cont.resume(port)
                    }
                }
                val discoveryListener = object : NsdManager.DiscoveryListener {
                    override fun onDiscoveryStarted(regType: String?) {}
                    override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {
                        runCatching { nsd.stopServiceDiscovery(this) }
                        finish(null)
                    }

                    override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {
                        finish(null)
                    }

                    override fun onDiscoveryStopped(serviceType: String?) {}

                    @Suppress("DEPRECATION")
                    override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                        val listenerRef = this
                        if (!settled) {
                            runCatching {
                                nsd.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                                    override fun onResolveFailed(si: NsdServiceInfo?, errorCode: Int) {}
                                    override fun onServiceResolved(resolved: NsdServiceInfo) {
                                        val port = resolved.port
                                        if (port > 0) {
                                            runCatching { nsd.stopServiceDiscovery(listenerRef) }
                                            finish(port)
                                        }
                                    }
                                })
                            }
                        }
                    }

                    override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
                }

                // Avoid referencing `this@object` by keeping a local reference
                runCatching {
                    nsd.discoverServices(
                        ADB_NSD_SERVICE_TYPE,
                        NsdManager.PROTOCOL_DNS_SD,
                        discoveryListener,
                    )
                }.onFailure { finish(null) }

                cont.invokeOnCancellation {
                    runCatching { nsd.stopServiceDiscovery(discoveryListener) }
                }
            }
        }
    }

    suspend fun connectAndVerify(port: Int): ShellCommandResult = withContext(Dispatchers.IO) {
        if (port !in 1..65535) {
            return@withContext ShellCommandResult(
                success = false,
                stderr = "Invalid ADB port: $port",
                transportUsed = ShellTransport.NONE,
            )
        }
        val probeRes = runShellOnPort(port, "id", timeoutMs = 4500)
        if (probeRes.success) {
            connectedPort = port
        } else {
            connectedPort = null
        }
        probeRes
    }

    suspend fun execute(command: String, timeoutMs: Int = 5000): ShellCommandResult =
        withContext(Dispatchers.IO) {
            val port = connectedPort ?: return@withContext ShellCommandResult(
                success = false,
                stderr = "ADB loopback not connected",
                transportUsed = ShellTransport.NONE,
            )
            val result = runShellOnPort(port, command, timeoutMs)
            if (!result.success && result.exitCode == -1 && result.stderr.contains("refused", ignoreCase = true)) {
                connectedPort = null
            }
            result
        }

    private fun runShellOnPort(port: Int, command: String, timeoutMs: Int): ShellCommandResult {
        var socket: Socket? = null
        return try {
            val keyPair = loadOrGenerateRsaKeyPair()
            socket = Socket()
            socket.connect(InetSocketAddress("127.0.0.1", port), timeoutMs)
            socket.soTimeout = timeoutMs

            val output = DataOutputStream(socket.getOutputStream())
            val input = DataInputStream(socket.getInputStream())

            sendPacket(
                output = output,
                command = CMD_CNXN,
                arg0 = ADB_VERSION,
                arg1 = MAX_PAYLOAD,
                payload = "host::features=shell_v2,cmd\u0000".toByteArray(Charsets.UTF_8),
            )

            var authenticated = false
            var authSentSignature = false
            var authSentPublicKey = false

            while (!authenticated) {
                val pkt = readPacket(input)
                when (pkt.command) {
                    CMD_CNXN -> {
                        authenticated = true
                    }
                    CMD_AUTH -> {
                        when {
                            pkt.arg0 == AUTH_TYPE_TOKEN && !authSentSignature -> {
                                authSentSignature = true
                                val signedToken = signAdbToken(pkt.payload, keyPair.private)
                                sendPacket(output, CMD_AUTH, AUTH_TYPE_SIGNATURE, 0, signedToken)
                            }
                            pkt.arg0 == AUTH_TYPE_TOKEN && !authSentPublicKey -> {
                                authSentPublicKey = true
                                val pubPayload = encodeAdbPublicKey(
                                    keyPair.public as RSAPublicKey,
                                    "tvrescue@${Build.MODEL.ifBlank { "androidtv" }}",
                                )
                                sendPacket(output, CMD_AUTH, AUTH_TYPE_RSAPUBLICKEY, 0, pubPayload)
                            }
                            else -> {
                                return ShellCommandResult(
                                    success = false,
                                    stderr = "ADB authorization rejected; accept prompt on TV screen",
                                    transportUsed = ShellTransport.WIRELESS_ADB,
                                )
                            }
                        }
                    }
                    else -> {
                        return ShellCommandResult(
                            success = false,
                            stderr = "Unexpected ADB handshake packet: ${pkt.command}",
                            transportUsed = ShellTransport.WIRELESS_ADB,
                        )
                    }
                }
            }

            val localId = 1
            var remoteId = 0
            val wrappedCmd = "shell:$command; printf '\\n__EXIT:%d__' $?\u0000".toByteArray(Charsets.UTF_8)
            sendPacket(output, CMD_OPEN, localId, 0, wrappedCmd)

            val stdoutBuf = ByteArrayOutputStream()
            var closed = false
            while (!closed) {
                val pkt = readPacket(input)
                when (pkt.command) {
                    CMD_OKAY -> {
                        if (remoteId == 0) remoteId = pkt.arg0
                    }
                    CMD_WRTE -> {
                        if (remoteId == 0) remoteId = pkt.arg0
                        if (pkt.payload.isNotEmpty()) {
                            stdoutBuf.write(pkt.payload)
                        }
                        sendPacket(output, CMD_OKAY, localId, remoteId, ByteArray(0))
                    }
                    CMD_CLSE -> {
                        closed = true
                    }
                }
            }

            val rawOutput = stdoutBuf.toString("UTF-8")
            val markerMatch = EXIT_MARKER_REGEX.find(rawOutput)
            val exitCode = markerMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val cleanStdout = rawOutput.replace(EXIT_MARKER_REGEX, "").trim()

            ShellCommandResult(
                success = exitCode == 0,
                exitCode = exitCode,
                stdout = cleanStdout,
                stderr = if (exitCode != 0) cleanStdout else "",
                transportUsed = ShellTransport.WIRELESS_ADB,
            )
        } catch (t: Throwable) {
            ShellCommandResult(
                success = false,
                exitCode = -1,
                stderr = t.message ?: "ADB connection error",
                transportUsed = ShellTransport.WIRELESS_ADB,
            )
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun loadOrGenerateRsaKeyPair(): KeyPair {
        val privFile = File(context.filesDir, "adbkey.pkcs8")
        val pubFile = File(context.filesDir, "adbkey.pub.x509")
        if (privFile.exists() && pubFile.exists()) {
            val loaded = runCatching {
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privFile.readBytes()))
                val pub = kf.generatePublic(X509EncodedKeySpec(pubFile.readBytes()))
                KeyPair(pub, priv)
            }.getOrNull()
            if (loaded != null) return loaded
        }
        val gen = KeyPairGenerator.getInstance("RSA")
        gen.initialize(2048)
        val kp = gen.generateKeyPair()
        runCatching {
            privFile.writeBytes(kp.private.encoded)
            pubFile.writeBytes(kp.public.encoded)
        }
        return kp
    }

    private fun signAdbToken(token: ByteArray, privateKey: PrivateKey): ByteArray {
        val padded = ByteArray(256)
        // Standard PKCS#1 v1.5 DigestInfo prefix for SHA-1 + 20-byte ADB token
        val digestInfoPrefix = byteArrayOf(
            0x30, 0x21, 0x30, 0x09, 0x06, 0x05, 0x2b, 0x0e,
            0x03, 0x02, 0x1a, 0x05, 0x00, 0x04, 0x14,
        )
        val payloadLen = digestInfoPrefix.size + token.size
        padded[0] = 0x00
        padded[1] = 0x01
        val psEnd = padded.size - payloadLen - 1
        for (i in 2 until psEnd) padded[i] = 0xFF.toByte()
        padded[psEnd] = 0x00
        System.arraycopy(digestInfoPrefix, 0, padded, psEnd + 1, digestInfoPrefix.size)
        System.arraycopy(token, 0, padded, psEnd + 1 + digestInfoPrefix.size, token.size)

        val cipher = Cipher.getInstance("RSA/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, privateKey)
        return cipher.doFinal(padded)
    }

    /**
     * Converts an RSAPublicKey into Android ADB's 524-byte `RSAPublicKey` C struct,
     * Base64-encoded with a trailing label + null terminator.
     */
    private fun encodeAdbPublicKey(publicKey: RSAPublicKey, hostLabel: String): ByteArray {
        val modulusWords = 64 // 2048 bits / 32
        val r32 = BigInteger.ONE.shiftLeft(32)
        val n = publicKey.modulus
        val r = BigInteger.ONE.shiftLeft(modulusWords * 32)
        val rr = r.multiply(r).mod(n)
        val rem = n.remainder(r32)
        val n0inv = rem.modInverse(r32).negate()

        val buf = ByteBuffer.allocate(4 + 4 + modulusWords * 4 + modulusWords * 4 + 4)
            .order(ByteOrder.LITTLE_ENDIAN)
        buf.putInt(modulusWords)
        buf.putInt(n0inv.toInt())

        var tempN = n
        val mask32 = r32.subtract(BigInteger.ONE)
        for (i in 0 until modulusWords) {
            buf.putInt(tempN.and(mask32).toInt())
            tempN = tempN.shiftRight(32)
        }
        var tempRr = rr
        for (i in 0 until modulusWords) {
            buf.putInt(tempRr.and(mask32).toInt())
            tempRr = tempRr.shiftRight(32)
        }
        buf.putInt(publicKey.publicExponent.toInt())

        val b64 = Base64.encodeToString(buf.array(), Base64.NO_WRAP)
        return "$b64 $hostLabel\u0000".toByteArray(Charsets.UTF_8)
    }

    private data class AdbPacket(
        val command: Int,
        val arg0: Int,
        val arg1: Int,
        val payload: ByteArray,
    )

    private fun sendPacket(
        output: DataOutputStream,
        command: Int,
        arg0: Int,
        arg1: Int,
        payload: ByteArray,
    ) {
        var checksum = 0
        for (b in payload) {
            checksum += b.toInt() and 0xFF
        }
        val header = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        header.putInt(command)
        header.putInt(arg0)
        header.putInt(arg1)
        header.putInt(payload.size)
        header.putInt(checksum)
        header.putInt(command xor -0x1)
        output.write(header.array())
        if (payload.isNotEmpty()) {
            output.write(payload)
        }
        output.flush()
    }

    private fun readPacket(input: DataInputStream): AdbPacket {
        val headerBytes = ByteArray(24)
        input.readFully(headerBytes)
        val buf = ByteBuffer.wrap(headerBytes).order(ByteOrder.LITTLE_ENDIAN)
        val command = buf.getInt()
        val arg0 = buf.getInt()
        val arg1 = buf.getInt()
        val dataLength = buf.getInt().coerceIn(0, MAX_PAYLOAD)
        buf.getInt() // data_crc32
        buf.getInt() // magic
        val payload = ByteArray(dataLength)
        if (dataLength > 0) {
            input.readFully(payload)
        }
        return AdbPacket(command, arg0, arg1, payload)
    }

    companion object {
        private const val ADB_NSD_SERVICE_TYPE = "_adb-tls-connect._tcp."
        private const val ADB_VERSION = 0x01000000
        private const val MAX_PAYLOAD = 256 * 1024

        private const val CMD_CNXN = 0x4e584e43 // "CNXN"
        private const val CMD_AUTH = 0x48545541 // "AUTH"
        private const val CMD_OPEN = 0x4e45504f // "OPEN"
        private const val CMD_OKAY = 0x59414b4f // "OKAY"
        private const val CMD_WRTE = 0x45545257 // "WRTE"
        private const val CMD_CLSE = 0x45534c43 // "CLSE"

        private const val AUTH_TYPE_TOKEN = 1
        private const val AUTH_TYPE_SIGNATURE = 2
        private const val AUTH_TYPE_RSAPUBLICKEY = 3

        private val EXIT_MARKER_REGEX = Regex("\\n?__EXIT:(-?\\d+)__\\s*$")
    }
}
