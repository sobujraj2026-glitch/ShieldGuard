package com.shieldguard.app.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.shieldguard.app.MainActivity
import com.shieldguard.app.R
import com.shieldguard.app.data.BlockCategory
import com.shieldguard.app.data.Blocklist
import com.shieldguard.app.data.ShieldPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class ShieldVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.shieldguard.app.START"
        const val ACTION_STOP = "com.shieldguard.app.STOP"
        const val ACTION_PAUSE_10M = "com.shieldguard.app.PAUSE_10M"
        const val ACTION_RELOAD = "com.shieldguard.app.RELOAD"

        private const val CHANNEL_SHIELD = "shield_status"
        private const val CHANNEL_ALERTS = "shield_scam_alerts"
        private const val NOTIF_ID_SHIELD = 101
        private const val NOTIF_ID_SCAM = 202

        private const val LOCAL_VPN_IP = "10.111.222.1"
        private const val VIRTUAL_DNS_IP = "10.111.222.2"
        private const val UPSTREAM_DNS = "1.1.1.1"
        private const val PAUSE_DURATION_MS = 10 * 60 * 1000L

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, ShieldVpnService::class.java).setAction(action)
            if (action == ACTION_START && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private var vpnInterface: ParcelFileDescriptor? = null
    private var scope: CoroutineScope? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var resumeRunnable: Runnable? = null

    override fun onCreate() {
        super.onCreate()
        ShieldPrefs.init(applicationContext)
        ensureChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                cancelPendingResume()
                stopTunnel()
                ShieldPrefs.setRunning(false, 0L)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            ACTION_PAUSE_10M -> {
                stopTunnel()
                val resumeAt = System.currentTimeMillis() + PAUSE_DURATION_MS
                ShieldPrefs.setRunning(false, resumeAt)
                stopForeground(STOP_FOREGROUND_REMOVE)
                scheduleResume(PAUSE_DURATION_MS)
            }
            ACTION_RELOAD -> {
                if (ShieldPrefs.state.value.isRunning) {
                    stopTunnel()
                    startTunnel()
                }
            }
            else -> {
                cancelPendingResume()
                startForeground(NOTIF_ID_SHIELD, buildShieldNotification())
                startTunnel()
            }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        cancelPendingResume()
        stopTunnel()
        ShieldPrefs.setRunning(false, 0L)
        super.onRevoke()
    }

    override fun onDestroy() {
        cancelPendingResume()
        stopTunnel()
        super.onDestroy()
    }

    private fun scheduleResume(delayMs: Long) {
        cancelPendingResume()
        val task = Runnable {
            sendAction(applicationContext, ACTION_START)
        }
        resumeRunnable = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun cancelPendingResume() {
        resumeRunnable?.let { mainHandler.removeCallbacks(it) }
        resumeRunnable = null
    }

    private fun startTunnel() {
        if (vpnInterface != null) return

        val builder = Builder()
            .setSession("ShieldGuard On-Device DNS")
            .setMtu(1500)
            .addAddress(LOCAL_VPN_IP, 32)
            .addDnsServer(VIRTUAL_DNS_IP)
            .addRoute(VIRTUAL_DNS_IP, 32) // Only intercept DNS queries

        // Always exclude ourselves to avoid loops
        try {
            builder.addDisallowedApplication(packageName)
        } catch (_: PackageManager.NameNotFoundException) {}

        // Exclude paused apps (bKash, Nagad, Rocket, and user-paused apps)
        for (pkg in ShieldPrefs.state.value.pausedPackages) {
            try {
                builder.addDisallowedApplication(pkg)
            } catch (_: PackageManager.NameNotFoundException) {}
        }

        val pfd = builder.establish()
        if (pfd == null) {
            ShieldPrefs.setRunning(false, 0L)
            stopSelf()
            return
        }

        vpnInterface = pfd
        ShieldPrefs.setRunning(true, 0L)

        val tunnelScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = tunnelScope

        tunnelScope.launch {
            runDnsLoop(pfd)
        }
    }

    private fun stopTunnel() {
        scope?.cancel()
        scope = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {}
        vpnInterface = null
    }

    private fun runDnsLoop(pfd: ParcelFileDescriptor) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(4096)

        while (scope?.isActive == true) {
            val bytesRead = try {
                input.read(buffer)
            } catch (_: Exception) {
                break
            }
            if (bytesRead <= 0) continue

            val parsed = DnsPacketParser.parseIpv4UdpDns(buffer, bytesRead) ?: continue
            val match = Blocklist.match(parsed.queryDomain)

            val dnsResponse: ByteArray = if (match != null) {
                ShieldPrefs.recordBlocked(applicationContext, parsed.queryDomain, match)
                if (match.category == BlockCategory.SCAM) {
                    showScamNotification(parsed.queryDomain)
                }
                DnsPacketParser.buildBlockedDnsResponse(parsed.dnsPayload, parsed.queryType)
            } else {
                forwardToUpstreamDns(parsed.dnsPayload) ?: continue
            }

            val replyPacket = DnsPacketParser.wrapUdpIpv4Packet(
                srcIp = parsed.dstIp,
                dstIp = parsed.srcIp,
                srcPort = parsed.dstPort,
                dstPort = parsed.srcPort,
                payload = dnsResponse
            )
            try {
                output.write(replyPacket)
            } catch (_: Exception) {
                break
            }
        }
    }

    private fun forwardToUpstreamDns(query: ByteArray): ByteArray? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            protect(socket)
            socket.soTimeout = 3000
            val upstreamAddr = InetAddress.getByName(UPSTREAM_DNS)
            socket.send(DatagramPacket(query, query.size, upstreamAddr, 53))
            val respBuf = ByteArray(2048)
            val respPacket = DatagramPacket(respBuf, respBuf.size)
            socket.receive(respPacket)
            respBuf.copyOf(respPacket.length)
        } catch (_: Exception) {
            null
        } finally {
            try { socket?.close() } catch (_: Exception) {}
        }
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val statusChannel = NotificationChannel(
                CHANNEL_SHIELD,
                "On-Device Shield Status",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                setShowBadge(false)
            }
            val alertChannel = NotificationChannel(
                CHANNEL_ALERTS,
                "Scam & Phishing Alerts",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(statusChannel)
            nm.createNotificationChannel(alertChannel)
        }
    }

    private fun buildShieldNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_SHIELD)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("ShieldGuard is protecting you")
            .setContentText("On-device DNS filter active • Nothing leaves your phone")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .build()
    }

    private fun showScamNotification(domain: String) {
        val nm = getSystemService(NotificationManager::class.java)
        val notif = NotificationCompat.Builder(this, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_shield)
            .setContentTitle("Dangerous site blocked")
            .setContentText("Blocked $domain — Don't enter your PIN or OTP.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIF_ID_SCAM, notif)
    }
}
