package com.example.data.system

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import com.example.data.shell.PrivilegedShellGateway
import com.example.domain.model.DnsServerProbe
import com.example.domain.model.NetworkDiagnostics
import com.example.domain.model.StreamingVerdict
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import kotlin.math.abs

class NetworkDiagnosticsService(
    private val context: Context,
    private val privilegedShell: PrivilegedShellGateway,
) {

    @Suppress("DEPRECATION")
    suspend fun inspectPassiveState(): NetworkDiagnostics = withContext(Dispatchers.IO) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { runCatching { cm.getNetworkCapabilities(it) }.getOrNull() }
        val isEthernet = caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isConnected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true || isEthernet || isWifi

        var rssiDbm: Int? = null
        var linkSpeedMbps: Int? = null
        var wifiBandLabel: String? = null

        if (isWifi) {
            runCatching {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val info = wm?.connectionInfo
                if (info != null) {
                    if (info.rssi in -120..-1) rssiDbm = info.rssi
                    if (info.linkSpeed > 0) linkSpeedMbps = info.linkSpeed
                    val freq = info.frequency
                    wifiBandLabel = when {
                        freq in 2400..2500 -> "2.4 GHz"
                        freq in 4900..5900 -> "5 GHz"
                        freq in 5925..7125 -> "6 GHz"
                        else -> null
                    }
                }
            }
        }

        val privateDnsMode = runCatching {
            Settings.Global.getString(context.contentResolver, "private_dns_mode")
        }.getOrNull()
        val privateDnsSpec = runCatching {
            Settings.Global.getString(context.contentResolver, "private_dns_specifier")
        }.getOrNull()

        val transportLabel = when {
            !isConnected -> "Offline"
            isEthernet -> "Ethernet"
            isWifi -> "Wi-Fi ${wifiBandLabel ?: ""}".trim()
            else -> "Connected"
        }

        NetworkDiagnostics(
            isConnected = isConnected,
            isEthernet = isEthernet,
            isWifi = isWifi,
            transportLabel = transportLabel,
            wifiBandLabel = wifiBandLabel,
            rssiDbm = rssiDbm,
            linkSpeedMbps = linkSpeedMbps,
            privateDnsMode = privateDnsMode,
            privateDnsSpecifier = privateDnsSpec,
        )
    }

    suspend fun runFullDiagnostics(): NetworkDiagnostics = withContext(Dispatchers.IO) {
        val base = inspectPassiveState()
        if (!base.isConnected) {
            return@withContext base.copy(
                streamingVerdict = StreamingVerdict.OFFLINE,
                lastMeasuredMillis = System.currentTimeMillis(),
            )
        }

        val (dnsProbes, httpLatencyPair, downloadMbps) = coroutineScope {
            val dnsDef = async {
                listOf(
                    Triple("cloudflare", "Cloudflare 1.1.1.1", "one.one.one.one" to "1.1.1.1"),
                    Triple("google", "Google 8.8.8.8", "dns.google" to "8.8.8.8"),
                    Triple("quad9", "Quad9 9.9.9.9", "dns.quad9.net" to "9.9.9.9"),
                ).map { (id, name, pair) ->
                    async {
                        val ms = probeDnsLatencyMs(pair.second)
                        DnsServerProbe(
                            id = id,
                            name = name,
                            ipAddress = pair.second,
                            privateDnsHostname = pair.first,
                            latencyMs = ms,
                            reachable = ms != null,
                        )
                    }
                }.awaitAll()
            }
            val latencyDef = async { measureHttpLatencyAndJitter() }
            val speedDef = async { measureHttpThroughputMbps() }
            Triple(dnsDef.await(), latencyDef.await(), speedDef.await())
        }

        val latencyMs = httpLatencyPair.first
        val jitterMs = httpLatencyPair.second
        val verdict = when {
            downloadMbps == null && latencyMs == null -> StreamingVerdict.BUFFER_RISK
            (downloadMbps ?: 0.0) >= 22.0 && (latencyMs ?: 0L) <= 75L -> StreamingVerdict.READY_4K
            (downloadMbps ?: 0.0) >= 5.0 || (base.linkSpeedMbps ?: 0) >= 25 -> StreamingVerdict.HD_ONLY
            else -> StreamingVerdict.BUFFER_RISK
        }

        base.copy(
            latencyMs = latencyMs,
            jitterMs = jitterMs,
            downloadMbps = downloadMbps,
            streamingVerdict = verdict,
            dnsProbes = dnsProbes.sortedBy { it.latencyMs ?: Long.MAX_VALUE },
            isMeasuring = false,
            lastMeasuredMillis = System.currentTimeMillis(),
        )
    }

    suspend fun applyPrivateDns(hostname: String?): Boolean = withContext(Dispatchers.IO) {
        val mode = if (hostname.isNullOrBlank()) "opportunistic" else "hostname"
        val wroteDirect = runCatching {
            val m1 = Settings.Global.putString(context.contentResolver, "private_dns_mode", mode)
            val m2 = if (!hostname.isNullOrBlank()) {
                Settings.Global.putString(context.contentResolver, "private_dns_specifier", hostname)
            } else {
                true
            }
            m1 && m2
        }.getOrDefault(false)
        if (wroteDirect) return@withContext true

        val r1 = privilegedShell.putGlobalSetting("private_dns_mode", mode)
        val r2 = if (!hostname.isNullOrBlank()) {
            privilegedShell.putGlobalSetting("private_dns_specifier", hostname)
        } else {
            r1
        }
        r1.success && r2.success
    }

    private fun probeDnsLatencyMs(ipAddress: String): Long? {
        // Standard minimal A-record DNS query for "example.com"
        val query = buildDnsQueryBytes("example.com")
        // Attempt UDP DNS probe first, then TCP port 53 fallback
        val udpMs = runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = 1500
                val addr = InetAddress.getByName(ipAddress)
                val packet = DatagramPacket(query, query.size, addr, 53)
                val respBuf = ByteArray(512)
                val respPacket = DatagramPacket(respBuf, respBuf.size)
                val start = System.nanoTime()
                socket.send(packet)
                socket.receive(respPacket)
                ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
            }
        }.getOrNull()
        if (udpMs != null) return udpMs

        return runCatching {
            Socket().use { sock ->
                val start = System.nanoTime()
                sock.connect(InetSocketAddress(ipAddress, 53), 1500)
                ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
            }
        }.getOrNull()
    }

    private fun buildDnsQueryBytes(host: String): ByteArray {
        val out = ByteArrayOutputStream()
        // Transaction ID + standard recursive query flags
        out.write(byteArrayOf(0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        host.split('.').forEach { part ->
            val bytes = part.toByteArray(Charsets.US_ASCII)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0x00) // terminator
        out.write(byteArrayOf(0x00, 0x01, 0x00, 0x01)) // Type A, Class IN
        return out.toByteArray()
    }

    private fun measureHttpLatencyAndJitter(): Pair<Long?, Long?> {
        val samples = mutableListOf<Long>()
        repeat(3) {
            val ms = runCatching {
                val url = URL("https://www.gstatic.com/generate_204")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2500
                    readTimeout = 2500
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                }
                val start = System.nanoTime()
                val code = conn.responseCode
                conn.disconnect()
                if (code in 200..399) ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L) else null
            }.getOrNull()
            if (ms != null) samples += ms
        }
        if (samples.isEmpty()) return null to null
        val avg = samples.average().toLong()
        val jitter = if (samples.size >= 2) {
            samples.zipWithNext { a, b -> abs(a - b) }.average().toLong()
        } else 0L
        return avg to jitter
    }

    private fun measureHttpThroughputMbps(): Double? {
        return runCatching {
            val url = URL("https://speed.cloudflare.com/__down?bytes=1500000")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 4500
                requestMethod = "GET"
            }
            val start = System.nanoTime()
            var totalBytes = 0L
            conn.inputStream.use { stream ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = stream.read(buf)
                    if (read <= 0) break
                    totalBytes += read
                }
            }
            val elapsedSec = ((System.nanoTime() - start) / 1_000_000_000.0).coerceAtLeast(0.02)
            conn.disconnect()
            if (totalBytes < 16_000L) return@runCatching null
            (totalBytes * 8.0) / (elapsedSec * 1_000_000.0)
        }.getOrNull()
    }
}
