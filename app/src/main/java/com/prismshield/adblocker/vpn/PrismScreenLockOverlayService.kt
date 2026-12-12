package com.prismshield.adblocker.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.prismshield.adblocker.PrismShieldApp
import com.prismshield.adblocker.R
import com.prismshield.adblocker.ui.MainActivity

/**
 * Foreground service that:
 * 1) Displays a live PUBLIC Lockscreen notification showing the Respawn Countdown Timer
 * 2) When SYSTEM_ALERT_WINDOW is granted, pins an un-escapable full-screen WindowManager overlay
 *    over ANY other app or launcher until the Respawn timer ends or PIN unlocks.
 */
class PrismScreenLockOverlayService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var titleView: TextView? = null
    private var subtitleView: TextView? = null
    private var timerView: TextView? = null

    private val tickRunnable = object : Runnable {
        override fun run() {
            val repo = runCatching { PrismShieldApp.instance.repository }.getOrNull()
            if (repo == null) {
                stopSelfClean()
                return
            }
            val now = System.currentTimeMillis()
            val lockUntil = repo.screenTimeLockUntilMs.value
            val blockedApp = repo.blockedAppRule.value
            val isPhoneLocked = lockUntil > now

            if (!isPhoneLocked && blockedApp == null) {
                stopSelfClean()
                return
            }

            attachOverlayIfPermitted()
            updateOverlayAndLockscreenNotification(
                isPhoneLocked = isPhoneLocked,
                lockUntilMs = lockUntil,
                blockedAppName = blockedApp?.appName,
                nowMs = now
            )
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        createChannel()
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfClean()
            return START_NOT_STICKY
        }

        val notif = buildLockscreenNotification("YOU DIED BY ENTERING BLACKHOLE", "Wait for Respawn...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }

        attachOverlayIfPermitted()
        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
        return START_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        detachOverlay()
        super.onDestroy()
    }

    private fun stopSelfClean() {
        isRunning = false
        pinPromptGraceUntilMs = 0L
        handler.removeCallbacks(tickRunnable)
        detachOverlay()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun attachOverlayIfPermitted() {
        if (overlayView != null) return
        if (System.currentTimeMillis() < pinPromptGraceUntilMs) return
        if (!Settings.canDrawOverlays(this)) return

        val wm = windowManager ?: return
        val layoutType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        @Suppress("DEPRECATION")
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            layoutType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.TRANSLUCENT
        )

        val container = object : LinearLayout(this) {
            override fun dispatchKeyEvent(event: KeyEvent?): Boolean {
                // Prevent hardware Back/Menu keys from dismissing the Respawn / App Lock overlay
                return if (event?.keyCode == KeyEvent.KEYCODE_BACK || event?.keyCode == KeyEvent.KEYCODE_APP_SWITCH) {
                    true
                } else {
                    super.dispatchKeyEvent(event)
                }
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#F4070914"))
            val p = dp(26)
            setPadding(p, p, p, p)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#161932"))
                cornerRadius = dp(24).toFloat()
                setStroke(dp(1), Color.parseColor("#6638BDF8"))
            }
            val cp = dp(24)
            setPadding(cp, cp, cp, cp)
        }

        val tView = TextView(this).apply {
            text = "YOU DIED BY ENTERING INTO BLACKHOLE"
            setTextColor(Color.parseColor("#F8FAFC"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        titleView = tView
        card.addView(tView)

        val subView = TextView(this).apply {
            text = "Wait for Respawn"
            setTextColor(Color.parseColor("#2DD4BF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(10))
        }
        subtitleView = subView
        card.addView(subView)

        val timeTxt = TextView(this).apply {
            text = "--:--"
            setTextColor(Color.parseColor("#FFFFFF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 44f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(16))
        }
        timerView = timeTxt
        card.addView(timeTxt)

        val unlockBtn = Button(this).apply {
            text = "Unlock with 10-Digit PIN"
            isAllCaps = false
            setTextColor(Color.parseColor("#08101E"))
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#38BDF8"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setOnClickListener {
                // Keep overlay detached for 30s so user can enter 10-digit PIN without race re-attach
                pinPromptGraceUntilMs = System.currentTimeMillis() + 30_000L
                detachOverlay()
                val pinIntent = Intent(this@PrismScreenLockOverlayService, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(EXTRA_OPEN_PIN_UNLOCK, true)
                }
                runCatching { startActivity(pinIntent) }
            }
        }
        card.addView(unlockBtn, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

        container.addView(card, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        runCatching {
            wm.addView(container, params)
            overlayView = container
        }
    }

    private fun detachOverlay() {
        overlayView?.let { v ->
            runCatching { windowManager?.removeViewImmediate(v) }
        }
        overlayView = null
    }

    private fun updateOverlayAndLockscreenNotification(
        isPhoneLocked: Boolean,
        lockUntilMs: Long,
        blockedAppName: String?,
        nowMs: Long
    ) {
        val (title, body, timerTxt) = if (isPhoneLocked) {
            val remSec = ((lockUntilMs - nowMs) / 1000L).coerceAtLeast(0L)
            val mmss = String.format("%02d:%02d", remSec / 60L, remSec % 60L)
            Triple(
                "YOU DIED BY ENTERING INTO BLACKHOLE",
                "Wait for Respawn • Phone Locked",
                mmss
            )
        } else {
            Triple(
                "${blockedAppName ?: "App"} Time Exceeded",
                "Enter 10-Digit PIN 3x to unlock this app",
                "LOCKED"
            )
        }

        titleView?.text = title
        subtitleView?.text = body
        timerView?.text = timerTxt

        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIF_ID, buildLockscreenNotification(title, "$body • $timerTxt"))
    }

    private fun buildLockscreenNotification(title: String, text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            51,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(EXTRA_OPEN_PIN_UNLOCK, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val emergencyIntent = PendingIntent.getService(
            this,
            52,
            Intent(this, PrismVpnService::class.java).apply { action = PrismVpnService.ACTION_EMERGENCY_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_prism_shield)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setContentIntent(openIntent)
            .addAction(0, "Unlock PIN", openIntent)
            .addAction(0, "Emergency Stop", emergencyIntent)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Respawn Lockscreen Timer",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(null, null)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
    }

    companion object {
        const val ACTION_START = "com.prismshield.adblocker.START_LOCK_OVERLAY"
        const val ACTION_STOP = "com.prismshield.adblocker.STOP_LOCK_OVERLAY"
        const val EXTRA_OPEN_PIN_UNLOCK = "extra_open_pin_unlock"

        private const val CHANNEL_ID = "prism_respawn_lockscreen"
        private const val NOTIF_ID = 2002

        @Volatile
        var isRunning: Boolean = false

        @Volatile
        var pinPromptGraceUntilMs: Long = 0L

        fun start(context: Context) {
            if (isRunning) return
            runCatching {
                val intent = Intent(context, PrismScreenLockOverlayService::class.java).apply {
                    action = ACTION_START
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            isRunning = false
            pinPromptGraceUntilMs = 0L
            runCatching {
                context.stopService(Intent(context, PrismScreenLockOverlayService::class.java))
            }
        }
    }
}
