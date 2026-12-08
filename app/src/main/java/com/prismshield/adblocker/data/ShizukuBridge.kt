package com.prismshield.adblocker.data

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.prismshield.adblocker.BuildConfig
import com.prismshield.adblocker.IPrismPrivilegedService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

data class ShizukuStatus(
    val isInstalled: Boolean = false,
    val isBinderAlive: Boolean = false,
    val hasPermission: Boolean = false,
    val serviceUid: Int = -1,
    val detail: String = "Shizuku not active"
)

/**
 * Manages Shizuku binder availability, permission grants, and UserService binding
 * so PrismShield can execute ADB-level (`uid=2000`) or root (`uid=0`) package operations on-device.
 */
object ShizukuBridge {

    private const val REQ_CODE_SHIZUKU = 8421
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    private val _status = MutableStateFlow(ShizukuStatus())
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    @Volatile
    private var boundService: IPrismPrivilegedService? = null

    @Volatile
    private var pendingBindDeferred: CompletableDeferred<IPrismPrivilegedService?>? = null

    private var listenersRegistered = false

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshStatusOnly()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        boundService = null
        refreshStatusOnly()
    }

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQ_CODE_SHIZUKU) {
            refreshStatusOnly()
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                // Service will bind on next command or explicit connect
            }
        }
    }

    fun ensureInitialized(context: Context) {
        if (!listenersRegistered) {
            listenersRegistered = true
            runCatching { Shizuku.addBinderReceivedListenerSticky(binderReceivedListener) }
            runCatching { Shizuku.addBinderDeadListener(binderDeadListener) }
            runCatching { Shizuku.addRequestPermissionResultListener(permissionListener) }
        }
        refreshStatus(context)
    }

    fun isShizukuInstalled(context: Context): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            true
        }.getOrDefault(false)
    }

    fun refreshStatus(context: Context): ShizukuStatus {
        val installed = isShizukuInstalled(context)
        val binder = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val perm = if (binder) {
            runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        } else false
        val uid = runCatching { boundService?.uid ?: -1 }.getOrDefault(-1)

        val detail = when {
            uid >= 0 -> "Shizuku Connected (UID $uid • ${if (uid == 0) "Root" else "ADB Shell"})"
            binder && perm -> "Shizuku Ready (Tap Connect / Run Action)"
            binder && !perm -> "Shizuku Running — Tap Grant Shizuku Permission"
            installed -> "Shizuku Installed — Open Shizuku & Start via Wireless Debugging"
            else -> "Install Shizuku (or use Inbuilt ADB / Root)"
        }
        val st = ShizukuStatus(
            isInstalled = installed,
            isBinderAlive = binder,
            hasPermission = perm,
            serviceUid = uid,
            detail = detail
        )
        _status.value = st
        return st
    }

    private fun refreshStatusOnly() {
        val binder = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        val perm = if (binder) {
            runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        } else false
        val uid = runCatching { boundService?.uid ?: -1 }.getOrDefault(-1)
        val cur = _status.value
        _status.value = cur.copy(
            isBinderAlive = binder,
            hasPermission = perm,
            serviceUid = uid,
            detail = when {
                uid >= 0 -> "Shizuku Connected (UID $uid • ${if (uid == 0) "Root" else "ADB Shell"})"
                binder && perm -> "Shizuku Ready (ADB Shell / Root)"
                binder -> "Shizuku Running — Permission Needed"
                cur.isInstalled -> "Shizuku Installed — Start Service in Shizuku App"
                else -> "Shizuku Not Installed"
            }
        )
    }

    fun requestPermission(context: Context): Boolean {
        ensureInitialized(context)
        val binder = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binder) {
            refreshStatus(context)
            return false
        }
        val granted = runCatching { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED }.getOrDefault(false)
        if (!granted) {
            runCatching { Shizuku.requestPermission(REQ_CODE_SHIZUKU) }
            return false
        }
        return true
    }

    private fun userServiceArgs(): Shizuku.UserServiceArgs {
        return Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, PrismPrivilegedUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("shizuku_priv")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val stub = IPrismPrivilegedService.Stub.asInterface(service)
            boundService = stub
            pendingBindDeferred?.complete(stub)
            refreshStatusOnly()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            boundService = null
            pendingBindDeferred?.complete(null)
            refreshStatusOnly()
        }
    }

    suspend fun bindIfNeeded(context: Context): IPrismPrivilegedService? = withContext(Dispatchers.Main) {
        ensureInitialized(context)
        val existing = boundService
        if (existing != null && runCatching { existing.asBinder().isBinderAlive }.getOrDefault(false)) {
            return@withContext existing
        }
        val st = refreshStatus(context)
        if (!st.isBinderAlive || !st.hasPermission) return@withContext null

        val deferred = CompletableDeferred<IPrismPrivilegedService?>()
        pendingBindDeferred = deferred
        val boundOk = runCatching {
            Shizuku.bindUserService(userServiceArgs(), connection)
            true
        }.getOrDefault(false)
        if (!boundOk) return@withContext null

        withTimeoutOrNull(4500L) {
            deferred.await()
        }
    }

    suspend fun runShell(context: Context, command: String): RootShellResult = withContext(Dispatchers.IO) {
        val svc = bindIfNeeded(context)
            ?: return@withContext RootShellResult(false, "Shizuku service not connected or permission denied")
        return@withContext try {
            val raw = svc.execShell(command)
            val lines = raw.lines()
            val exitLine = lines.firstOrNull { it.startsWith("EXIT:") }
            val code = exitLine?.removePrefix("EXIT:")?.trim()?.toIntOrNull() ?: 1
            val body = lines.drop(1).joinToString("\n").trim()
            RootShellResult(success = code == 0, output = body)
        } catch (t: Throwable) {
            boundService = null
            RootShellResult(false, t.localizedMessage ?: "Shizuku binder error")
        }
    }
}
