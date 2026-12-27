package com.ricardo.dastan.data
import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
/** 崩溃日志：未捕获异常落盘，下次启动在应用内直接显示原因，不再盲猜闪退。 */
object CrashLog {
    @Volatile private var installed = false
    fun install(context: Context) {
        if (installed) return; installed = true
        val dir = context.applicationContext.filesDir
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                val sw = StringWriter(); e.printStackTrace(PrintWriter(sw))
                File(dir, "last-crash.txt").writeText(
                    "thread=" + thread.name + "\n" + sw.toString().take(6000))
            }
            if (prev != null) prev.uncaughtException(thread, e)
            else { android.os.Process.killProcess(android.os.Process.myPid()) }
        }
    }
    /** 读走上次崩溃首行原因（读后删除，只提示一次）。 */
    fun consume(context: Context): String? = runCatching {
        val f = File(context.filesDir, "last-crash.txt")
        if (!f.exists()) return null
        val text = f.readText(); f.delete()
        text.lineSequence().drop(1).firstOrNull { it.isNotBlank() }?.trim()?.take(160)
    }.getOrNull()
}
