package com.prismshield.adblocker.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Ultra-lightweight crash diagnostic & safe-recovery screen running in a separate ":crash" process
 * without Compose or PreferencesRepository so it ALWAYS opens even if the main app crashes on launch.
 */
class CrashReportActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val logFile = File(filesDir, CRASH_FILE_NAME)
        val crashText = runCatching {
            if (logFile.exists()) logFile.readText() else null
        }.getOrNull()
            ?: intent?.getStringExtra(EXTRA_CRASH_TRACE)
            ?: "No crash trace recorded yet."

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0D12"))
            val pad = dp(18)
            setPadding(pad, dp(42), pad, dp(24))
        }

        val title = TextView(this).apply {
            text = "PrismShield Crash Inspector"
            setTextColor(Color.parseColor("#FF453A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            typeface = Typeface.DEFAULT_BOLD
        }
        root.addView(title)

        val subtitle = TextView(this).apply {
            text = "The app hit an error. Copy this log and share it, or try Safe Reset & Reopen."
            setTextColor(Color.parseColor("#939AA8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setPadding(0, dp(6), 0, dp(12))
        }
        root.addView(subtitle)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val copyBtn = makeActionButton("Copy Crash Log", "#0A84FF", "#FFFFFF").apply {
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("PrismShield Crash", crashText))
                Toast.makeText(this@CrashReportActivity, "Crash log copied", Toast.LENGTH_SHORT).show()
            }
        }
        btnRow.addView(copyBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(8)
        })

        val resetBtn = makeActionButton("Safe Reset & Open", "#30D158", "#0B0D12").apply {
            setOnClickListener {
                runCatching {
                    getSharedPreferences("prism_shield_prefs", Context.MODE_PRIVATE)
                        .edit()
                        .putLong("screen_time_lock_until_ms", 0L)
                        .putBoolean("screen_time_enabled", false)
                        .putBoolean("was_vpn_enabled", false)
                        .commit()
                    logFile.delete()
                }
                val relaunch = Intent(this@CrashReportActivity, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(relaunch)
                finish()
            }
        }
        btnRow.addView(resetBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(btnRow)

        val reopenBtn = makeActionButton("Relaunch App", "#1E2536", "#F4F6FA").apply {
            setOnClickListener {
                val relaunch = Intent(this@CrashReportActivity, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                }
                startActivity(relaunch)
                finish()
            }
        }
        root.addView(
            reopenBtn,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
                bottomMargin = dp(12)
            }
        )

        val scroll = ScrollView(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#131824"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.parseColor("#2A3248"))
            }
            val p = dp(12)
            setPadding(p, p, p, p)
        }
        val traceView = TextView(this).apply {
            text = crashText
            setTextColor(Color.parseColor("#E5E9F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        scroll.addView(traceView)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        setContentView(root)
    }

    private fun makeActionButton(label: String, bgHex: String, fgHex: String): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.parseColor(fgHex))
            typeface = Typeface.DEFAULT_BOLD
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        const val CRASH_FILE_NAME = "last_crash.txt"
        const val EXTRA_CRASH_TRACE = "extra_crash_trace"
    }
}
