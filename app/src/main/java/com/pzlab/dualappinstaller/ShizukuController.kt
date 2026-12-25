package com.pzlab.dualappinstaller

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import com.pzlab.dualappinstaller.core.CommandConsoleLogic
import com.pzlab.dualappinstaller.core.ShizukuStatus
import com.pzlab.dualappinstaller.core.ShellOutput
import com.pzlab.dualappinstaller.core.ShellResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

/**
 * Owns the Shizuku binder listeners, the permission request and the bound shell UserService.
 * All callbacks are marshalled to the main thread.
 */
class ShizukuController(
    private val context: Context,
    private val onStatusChanged: (ShizukuStatus, Int?) -> Unit,
    private val onServiceChanged: (Boolean) -> Unit,
) {
    companion object {
        const val REQUEST_CODE = 4721
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    private var service: IUserService? = null
    private var binding = false

    private val args: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(context.packageName, ShellUserService::class.java.name))
            .daemon(false)
            .processNameSuffix("shell")
            .tag("dualapp-installer-shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        mainHandler.post { evaluateStatus() }
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        mainHandler.post {
            service = null
            binding = false
            onServiceChanged(false)
            evaluateStatus()
        }
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { _, _ ->
        mainHandler.post { evaluateStatus() }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            mainHandler.post {
                service = if (binder != null && binder.pingBinder()) IUserService.Stub.asInterface(binder) else null
                binding = false
                onServiceChanged(service != null)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            mainHandler.post {
                service = null
                binding = false
                onServiceChanged(false)
            }
        }
    }

    fun start() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        evaluateStatus()
    }

    fun stop() {
        try {
            Shizuku.removeBinderReceivedListener(binderReceivedListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permissionResultListener)
        } catch (_: Throwable) {
        }
        try {
            if (service != null && Shizuku.pingBinder()) {
                Shizuku.unbindUserService(args, serviceConnection, true)
            }
        } catch (_: Throwable) {
        }
        service = null
        binding = false
    }

    fun refreshStatus() = evaluateStatus()

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                Shizuku.requestPermission(REQUEST_CODE)
            }
        } catch (_: Throwable) {
        }
    }

    private fun evaluateStatus() {
        var uid: Int? = null
        val status: ShizukuStatus = try {
            if (Shizuku.pingBinder()) {
                if (!Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                    uid = Shizuku.getUid()
                    ShizukuStatus.READY
                } else {
                    ShizukuStatus.PERMISSION_REQUIRED
                }
            } else {
                if (isShizukuInstalled()) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
            }
        } catch (_: Throwable) {
            if (isShizukuInstalled()) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
        }
        onStatusChanged(status, uid)
        if (status == ShizukuStatus.READY) bindServiceIfNeeded()
    }

    private fun bindServiceIfNeeded() {
        if (service != null || binding) return
        try {
            binding = true
            Shizuku.bindUserService(args, serviceConnection)
        } catch (_: Throwable) {
            binding = false
            onServiceChanged(false)
        }
    }

    private fun isShizukuInstalled(): Boolean = try {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    } catch (_: Throwable) {
        false
    }

    suspend fun run(command: String): ShellResult = withContext(Dispatchers.IO) {
        val svc = service
        if (svc == null) {
            return@withContext ShellResult(-1, "Shizuku 셸 서비스가 연결되지 않았습니다.")
        }
        try {
            ShellOutput.decode(svc.runCommand(command))
        } catch (t: Throwable) {
            ShellResult(-1, "명령 실행 오류: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    /**
     * One-off console command from the 실행 로그 panel: runs as uid=2000 with the 15 second
     * timeout enforced inside [ShellUserService.runCommandTimeout].
     */
    suspend fun runQuick(command: String): ShellResult = withContext(Dispatchers.IO) {
        val svc = service
        if (svc == null) {
            return@withContext ShellResult(-1, "Shizuku 셸 서비스가 연결되지 않았습니다.")
        }
        try {
            ShellOutput.decode(svc.runCommandTimeout(command, CommandConsoleLogic.TIMEOUT_SECONDS))
        } catch (t: Throwable) {
            ShellResult(-1, "명령 실행 오류: ${t.message ?: t.javaClass.simpleName}")
        }
    }
}
