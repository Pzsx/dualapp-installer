package com.pzlab.dualappinstaller

import android.content.Context
import android.os.RemoteException
import androidx.annotation.Keep
import com.pzlab.dualappinstaller.core.ShellOutput
import java.util.concurrent.TimeUnit

/**
 * Shizuku UserService: runs inside Shizuku's shell process (uid=2000) and executes
 * shell commands with [Runtime.exec]-style ProcessBuilder. No terminal involved.
 */
class ShellUserService : IUserService.Stub {

    constructor() : super()

    /** Shizuku v13 tries the Context constructor first; annotated to survive shrinking. */
    @Keep
    @Suppress("unused")
    constructor(context: Context?) : super()

    override fun destroy() {
        System.exit(0)
    }

    override fun exit() {
        destroy()
    }

    @Throws(RemoteException::class)
    override fun runCommand(command: String?): String = exec(command ?: "", COMMAND_TIMEOUT_SECONDS)

    /** Console command from the 실행 로그 panel: same `sh -c` run, timeout chosen by the app (15s). */
    @Throws(RemoteException::class)
    override fun runCommandTimeout(command: String?, timeoutSeconds: Int): String =
        exec(command ?: "", timeoutSeconds.coerceIn(1, MAX_TIMEOUT_SECONDS).toLong())

    private fun exec(command: String, timeoutSeconds: Long): String {
        var process: Process? = null
        return try {
            process = ProcessBuilder("/system/bin/sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            val output = StringBuilder()
            val reader = Thread {
                try {
                    process.inputStream.bufferedReader().use { input ->
                        output.append(input.readText())
                    }
                } catch (_: Throwable) {
                }
            }
            reader.start()
            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                reader.join(1000)
                ShellOutput.encode(-2, output.toString() + "\n[시간 초과 ${timeoutSeconds}초 — 프로세스를 종료했습니다]")
            } else {
                reader.join(2000)
                ShellOutput.encode(process.exitValue(), output.toString())
            }
        } catch (t: Throwable) {
            try {
                process?.destroyForcibly()
            } catch (_: Throwable) {
            }
            ShellOutput.encode(-1, "실행 오류: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    companion object {
        private const val COMMAND_TIMEOUT_SECONDS = 30L
        private const val MAX_TIMEOUT_SECONDS = 60
    }
}
