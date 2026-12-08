package com.prismshield.adblocker.data

import android.os.Process
import androidx.annotation.Keep
import com.prismshield.adblocker.IPrismPrivilegedService
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * Shizuku UserService executed in Shizuku's privileged process (shell UID 2000 or root UID 0).
 * Allows PrismShield to run `pm uninstall --user 0`, `pm disable-user`, `pm clear`, `am force-stop`,
 * and `cmd package install-existing` directly on-device without a PC.
 */
@Keep
class PrismPrivilegedUserService : IPrismPrivilegedService.Stub() {

    override fun getUid(): Int = Process.myUid()

    override fun execShell(command: String?): String {
        val cmd = command?.trim().orEmpty()
        if (cmd.isEmpty()) return "EXIT:1\nEmpty command"
        var proc: java.lang.Process? = null
        return try {
            proc = ProcessBuilder("sh", "-c", cmd)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText().trim()
            val done = proc.waitFor(12, TimeUnit.SECONDS)
            if (!done) {
                proc.destroyForcibly()
                "EXIT:124\nCommand timed out"
            } else {
                "EXIT:${proc.exitValue()}\n$out"
            }
        } catch (t: Throwable) {
            "EXIT:1\n${t.localizedMessage ?: "Execution error"}"
        } finally {
            runCatching { proc?.destroy() }
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}
