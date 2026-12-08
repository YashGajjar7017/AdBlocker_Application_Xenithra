package com.prismshield.adblocker

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import com.prismshield.adblocker.data.PreferencesRepository
import com.prismshield.adblocker.ui.CrashReportActivity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

class PrismShieldApp : Application() {
    lateinit var repository: PreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        // Never initialize heavy repositories or crash handlers inside the isolated :crash UI process
        if (isCrashInspectorProcess()) {
            return
        }

        installCrashRecorder()
        try {
            repository = PreferencesRepository(this)
        } catch (t: Throwable) {
            recordAndLaunchCrashActivity(Thread.currentThread(), t)
        }
    }

    private fun isCrashInspectorProcess(): Boolean {
        val procName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            runCatching {
                File("/proc/self/cmdline").readText().trim('\u0000', ' ', '\n')
            }.getOrDefault("")
        }
        return procName.endsWith(":crash")
    }

    private fun installCrashRecorder() {
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            recordAndLaunchCrashActivity(thread, throwable)
        }
    }

    fun recordAndLaunchCrashActivity(thread: Thread, throwable: Throwable) {
        val fullReport = buildString {
            val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            appendLine("PrismShield Crash Report ($ts)")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, SDK ${Build.VERSION.SDK_INT})")
            appendLine("Thread: ${thread.name}")
            appendLine("Exception: ${throwable::class.java.name}: ${throwable.message}")
            appendLine()
            appendLine(Log.getStackTraceString(throwable))
        }

        runCatching {
            Log.e("PrismShieldCrash", fullReport)
            File(filesDir, CrashReportActivity.CRASH_FILE_NAME).writeText(fullReport)
            getSharedPreferences("prism_shield_prefs", Context.MODE_PRIVATE)
                .edit()
                .putString("last_crash_summary", "${throwable::class.java.simpleName}: ${throwable.message ?: "error"}")
                .commit()
        }

        runCatching {
            val intent = Intent(this, CrashReportActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                putExtra(CrashReportActivity.EXTRA_CRASH_TRACE, fullReport.take(12_000))
            }
            startActivity(intent)
        }

        Process.killProcess(Process.myPid())
        exitProcess(10)
    }

    companion object {
        @Volatile
        lateinit var instance: PrismShieldApp
            private set
    }
}
