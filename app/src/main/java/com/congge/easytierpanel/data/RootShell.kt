package com.congge.easytierpanel.data

import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

data class CommandOutput(
    val stdout: String,
    val stderr: String,
    val code: Int,
)

open class EasyTierPanelException(message: String) : Exception(message)
class RootUnavailableException : EasyTierPanelException("未获得 Root 权限")
class EasyTierCommandException(message: String) : EasyTierPanelException(message)

/**
 * The only bridge to the phone: libsu asks Magisk for a root shell once, then every
 * command is a read-only query. No user supplied text is ever put into a shell command.
 */
class RootShell {
    suspend fun ensureRoot(): Boolean = withContext(Dispatchers.IO) {
        try {
            val shell = Shell.getShell()
            shell.isRoot
        } catch (t: Throwable) {
            false
        }
    }

    /** Best effort release of a previously denied cached shell before asking again. */
    fun resetSession() {
        runCatching { Shell.getCachedShell()?.close() }
    }

    suspend fun run(label: String, command: String, timeoutMs: Long = COMMAND_TIMEOUT_MS): CommandOutput =
        withContext(Dispatchers.IO) {
            val cached = Shell.getCachedShell()
            if (cached == null || !cached.isRoot) throw RootUnavailableException()
            val future = try {
                Shell.cmd(command).enqueue()
            } catch (t: Throwable) {
                throw EasyTierCommandException("$label 查询无法启动")
            }
            try {
                val result = future.get(timeoutMs, TimeUnit.MILLISECONDS)
                CommandOutput(
                    stdout = result.out.joinToString("\n"),
                    stderr = result.err.joinToString("\n"),
                    code = result.code,
                )
            } catch (e: TimeoutException) {
                future.cancel(true)
                throw EasyTierCommandException("$label 查询超时（${timeoutMs / 1000} 秒）")
            } catch (e: ExecutionException) {
                throw EasyTierCommandException("$label 查询执行失败")
            } catch (e: InterruptedException) {
                future.cancel(true)
                Thread.currentThread().interrupt()
                throw EasyTierCommandException("$label 查询已中断")
            }
        }

    companion object {
        const val COMMAND_TIMEOUT_MS = 5_000L
    }
}
