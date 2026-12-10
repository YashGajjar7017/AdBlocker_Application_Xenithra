package com.prismshield.adblocker.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.service.quicksettings.TileService
import android.system.OsConstants
import android.content.ComponentName
import java.net.InetAddress
import java.net.InetSocketAddress
import androidx.core.app.NotificationCompat
import com.prismshield.adblocker.PrismShieldApp
import com.prismshield.adblocker.R
import com.prismshield.adblocker.data.TrafficDecision
import com.prismshield.adblocker.data.TrafficSource
import com.prismshield.adblocker.ui.MainActivity
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class PrismVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var readerThread: Thread? = null
    private var workerPool: ExecutorService? = null
    private val running = AtomicBoolean(false)
    private val writeLock = Any()
    private val dnsCache = DnsCache()
    private lateinit var upstreamClient: UpstreamDnsClient
    private var lastNotificationUpdateMs = 0L

    override fun onCreate() {
        super.onCreate()
        upstreamClient = UpstreamDnsClient(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = PrismShieldApp.instance.repository
        val pinVerified = intent?.getBooleanExtra(EXTRA_PIN_VERIFIED, false) == true
        val pinLocked = repo.hasYtPin.value && repo.shieldPinLockEnabled.value

        when (intent?.action) {
            ACTION_EMERGENCY_STOP -> {
                repo.clearAllLocksEmergency()
                repo.setBlockAllServices(false)
                PrismScreenLockOverlayService.stop(this)
                stopVpn()
                return START_NOT_STICKY
            }
            ACTION_STOP -> {
                if (pinLocked && !pinVerified) {
                    launchPinGate("deactivate")
                    return START_STICKY
                }
                stopVpn()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                val nextPaused = !repo.isProtectionPaused.value
                if (nextPaused && pinLocked && !pinVerified) {
                    launchPinGate("pause")
                    return START_STICKY
                }
                repo.setProtectionPaused(nextPaused)
                updateNotification(force = true)
                return START_STICKY
            }
            ACTION_REBUILD -> {
                dnsCache.clear()
                if (running.get()) {
                    tearDownTunnel()
                    startVpnInternal()
                }
                return START_STICKY
            }
            else -> {
                if (!running.get()) {
                    startVpnInternal()
                }
                return START_STICKY
            }
        }
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }

    private fun startVpnInternal() {
        val repo = PrismShieldApp.instance.repository
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        try {
            val builder = Builder()
                .setSession("PrismShield DNS Shield")
                .setMtu(1500)
                .addAddress("10.111.222.1", 32)
                .addDnsServer("10.111.222.2")
                .addRoute("10.111.222.2", 32)
                .addAddress("fd00:1:fd00:1:fd00:1:fd00:1", 128)
                .addDnsServer("fd00:1:fd00:1:fd00:1:fd00:2")
                .addRoute("fd00:1:fd00:1:fd00:1:fd00:2", 128)

            // Always exclude self so DoH / UDP upstream queries never loop into the TUN
            runCatching { builder.addDisallowedApplication(packageName) }

            // Apply user-configured split-tunnel bypassed apps
            for (pkg in repo.bypassedApps.value) {
                runCatching { builder.addDisallowedApplication(pkg) }
            }

            vpnInterface = builder.establish()
            if (vpnInterface == null) {
                stopVpn()
                return
            }

            running.set(true)
            repo.setVpnRunning(true)
            requestTileUpdate()

            workerPool = Executors.newFixedThreadPool(8)
            readerThread = Thread({ runTunnelLoop() }, "PrismVpnTunnel").apply {
                isDaemon = true
                start()
            }
        } catch (_: Exception) {
            stopVpn()
        }
    }

    private fun runTunnelLoop() {
        val pfd = vpnInterface ?: return
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(32767)

        while (running.get()) {
            val readLen = try {
                input.read(buffer)
            } catch (_: Exception) {
                break
            }
            if (readLen <= 0) continue

            val packetCopy = buffer.copyOf(readLen)
            val parsed = DnsPacket.parse(packetCopy, readLen) ?: continue

            workerPool?.execute {
                handleDnsQuery(parsed, output)
            }
        }
    }

    private fun handleDnsQuery(query: DnsPacket.ParsedQuery, output: FileOutputStream) {
        val startNs = System.nanoTime()
        val repo = PrismShieldApp.instance.repository
        val paused = repo.isProtectionPaused.value
        val domain = query.queryDomain

        if (!paused) {
            // 0. Per-app Firewall UID check (Android 10+ / API 29+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val cm = getSystemService(ConnectivityManager::class.java)
                val transport = repo.firewallEngine.updateNetworkTransport(this)
                val uid = runCatching {
                    val local = InetSocketAddress(InetAddress.getByAddress(query.srcAddress), query.srcPort)
                    val remote = InetSocketAddress(InetAddress.getByAddress(query.dstAddress), query.dstPort)
                    cm?.getConnectionOwnerUid(OsConstants.IPPROTO_UDP, local, remote) ?: -1
                }.getOrDefault(-1)

                val blockedAppRule = repo.firewallEngine.checkAppBlockedByUid(uid, transport)
                if (blockedAppRule != null) {
                    val blockedPayload = DnsPacket.buildBlockedDnsResponse(query)
                    val responsePacket = DnsPacket.wrapResponsePacket(query, blockedPayload)
                    writePacket(output, responsePacket)

                    val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                    repo.recordTrafficEvent(
                        domain = domain,
                        decision = TrafficDecision.BLOCKED,
                        reason = "Firewall: ${blockedAppRule.appName} (${transport.label})",
                        latencyMs = elapsedMs,
                        source = TrafficSource.VPN_DNS,
                        queryType = query.qTypeName
                    )
                    updateNotification(force = false)
                    return
                }
            }

            val evaluation = repo.blockEngine.evaluateDomain(domain)
            if (evaluation.isBlocked) {
                val blockedPayload = DnsPacket.buildBlockedDnsResponse(query)
                val responsePacket = DnsPacket.wrapResponsePacket(query, blockedPayload)
                writePacket(output, responsePacket)

                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                repo.recordTrafficEvent(
                    domain = domain,
                    decision = TrafficDecision.BLOCKED,
                    reason = evaluation.reason,
                    latencyMs = elapsedMs,
                    source = TrafficSource.VPN_DNS,
                    queryType = query.qTypeName
                )
                updateNotification(force = false)
                return
            }

            // Check DNS cache for non-blocked queries
            dnsCache.get(domain, query.qType, query.transactionId)?.let { cachedPayload ->
                val responsePacket = DnsPacket.wrapResponsePacket(query, cachedPayload)
                writePacket(output, responsePacket)
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                repo.recordTrafficEvent(
                    domain = domain,
                    decision = TrafficDecision.CACHED,
                    reason = if (evaluation.isWhitelisted) evaluation.reason else "Cached DNS",
                    latencyMs = elapsedMs,
                    source = TrafficSource.VPN_DNS,
                    queryType = query.qTypeName
                )
                return
            }
        }

        // Resolve via upstream DNS (UDP or DoH)
        val provider = repo.selectedDnsProvider.value
        val upstreamIp = if (repo.useCustomDns.value && repo.customDnsIp.value.isNotBlank()) {
            repo.customDnsIp.value
        } else {
            provider.ipv4
        }
        val useDoh = repo.useDoh.value && !repo.useCustomDns.value
        val upstreamResponse = upstreamClient.resolve(
            dnsQueryWire = query.dnsPayload,
            udpServerIp = upstreamIp,
            dohUrl = provider.dohUrl,
            useDoh = useDoh
        )

        if (upstreamResponse != null) {
            dnsCache.put(domain, query.qType, upstreamResponse)
            val responsePacket = DnsPacket.wrapResponsePacket(query, upstreamResponse)
            writePacket(output, responsePacket)

            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
            val eval = if (!paused) repo.blockEngine.evaluateDomain(domain) else null
            repo.recordTrafficEvent(
                domain = domain,
                decision = if (eval?.isWhitelisted == true) TrafficDecision.WHITELISTED else TrafficDecision.ALLOWED,
                reason = when {
                    paused -> "Shield Paused"
                    eval?.isWhitelisted == true -> eval.reason
                    useDoh -> "DoH • ${provider.name}"
                    else -> "DNS • $upstreamIp"
                },
                latencyMs = elapsedMs,
                source = TrafficSource.VPN_DNS,
                queryType = query.qTypeName
            )
            updateNotification(force = false)
        }
    }

    private fun writePacket(output: FileOutputStream, packet: ByteArray) {
        synchronized(writeLock) {
            try {
                output.write(packet)
            } catch (_: Exception) {
            }
        }
    }

    private fun tearDownTunnel() {
        running.set(false)
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
        workerPool?.shutdownNow()
        workerPool = null
        readerThread?.interrupt()
        readerThread = null
    }

    private fun stopVpn() {
        tearDownTunnel()
        PrismShieldApp.instance.repository.setVpnRunning(false)
        requestTileUpdate()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(force: Boolean) {
        val now = System.currentTimeMillis()
        if (!force && now - lastNotificationUpdateMs < 2000L) return
        lastNotificationUpdateMs = now
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val repo = PrismShieldApp.instance.repository
        val stats = repo.stats.value
        val paused = repo.isProtectionPaused.value
        val level = repo.shieldLevel.value

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PrismVpnService::class.java).apply { action = ACTION_TOGGLE_PAUSE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, PrismVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val emergencyIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, PrismVpnService::class.java).apply { action = ACTION_EMERGENCY_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (paused) {
            "PrismShield Paused"
        } else {
            "PrismShield Active • ${level.label}"
        }
        val text = if (paused) {
            "Tap Resume to restore • Tap Stop or Emergency Stop anytime"
        } else {
            "${stats.blockedToday} blocked today • ${formatBytes(stats.estimatedBytesSaved)} saved"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_prism_shield)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .addAction(
                0,
                if (paused) "Resume" else "Pause",
                pauseIntent
            )
            .addAction(0, "Stop", stopIntent)
            .addAction(0, "Emergency Stop", emergencyIntent)
            .build()
    }

    private fun launchPinGate(actionType: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_PENDING_PIN_ACTION, actionType)
        }
        startActivity(intent)
    }

    private fun requestTileUpdate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                TileService.requestListeningState(
                    this,
                    ComponentName(this, PrismTileService::class.java)
                )
            }
        }
    }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            bytes < 1024L * 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    companion object {
        const val ACTION_START = "com.prismshield.adblocker.START_VPN"
        const val ACTION_STOP = "com.prismshield.adblocker.STOP_VPN"
        const val ACTION_EMERGENCY_STOP = "com.prismshield.adblocker.EMERGENCY_STOP_ALL"
        const val ACTION_TOGGLE_PAUSE = "com.prismshield.adblocker.TOGGLE_PAUSE"
        const val ACTION_REBUILD = "com.prismshield.adblocker.REBUILD_VPN"
        const val EXTRA_PIN_VERIFIED = "extra_pin_verified"
        const val EXTRA_PENDING_PIN_ACTION = "extra_pending_pin_action"

        private const val CHANNEL_ID = "prism_shield_vpn"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, PrismVpnService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context, pinVerified: Boolean = false) {
            val intent = Intent(context, PrismVpnService::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_PIN_VERIFIED, pinVerified)
            }
            context.startService(intent)
        }

        fun setPaused(context: Context, pinVerified: Boolean = false) {
            val intent = Intent(context, PrismVpnService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
                putExtra(EXTRA_PIN_VERIFIED, pinVerified)
            }
            context.startService(intent)
        }

        fun rebuildIfRunning(context: Context) {
            if (PrismShieldApp.instance.repository.isVpnRunning.value) {
                val intent = Intent(context, PrismVpnService::class.java).apply {
                    action = ACTION_REBUILD
                }
                context.startService(intent)
            }
        }

        fun emergencyStopNow(context: Context) {
            runCatching {
                val intent = Intent(context, PrismVpnService::class.java).apply {
                    action = ACTION_EMERGENCY_STOP
                }
                context.startService(intent)
            }
        }
    }
}
