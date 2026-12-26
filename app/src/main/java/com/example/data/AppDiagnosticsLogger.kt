package com.example.data

import android.content.Context
import android.util.Log
import com.example.domain.PersianDateUtils
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

object AppDiagnosticsLogger {
    private const val FILE_NAME = "risco_diagnostics.log"
    private const val MAX_BYTES = 40_000
    private const val TAG = "RiscoDiagnostics"
    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                recordException(appContext, "CRASH (${thread.name})", throwable)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun recordError(context: Context, tag: String, message: String) {
        runCatching {
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            val stamp = PersianDateUtils.formatDateTimeShamsi(System.currentTimeMillis())
            val sanitized = message
                .replace(Regex("<!DOCTYPE[\\s\\S]*", RegexOption.IGNORE_CASE), "[HTML_RESPONSE_OMITTED]")
                .take(400)
            val entry = "[$stamp] $tag: $sanitized\n"
            appendCapped(file, entry)
        }.onFailure {
            Log.w(TAG, "Failed writing diagnostic entry: ${it.message}")
        }
    }

    fun recordException(context: Context, tag: String, throwable: Throwable) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val stack = sw.toString().lines().take(10).joinToString(" | ")
        recordError(context, tag, "${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()} :: $stack")
    }

    fun readLogs(context: Context): String = runCatching {
        val file = File(context.applicationContext.filesDir, FILE_NAME)
        if (!file.exists()) "" else file.readText(Charsets.UTF_8).trim()
    }.getOrDefault("")

    fun clearLogs(context: Context) {
        runCatching {
            val file = File(context.applicationContext.filesDir, FILE_NAME)
            if (file.exists()) file.delete()
        }
    }

    private fun appendCapped(file: File, text: String) {
        val existing = if (file.exists()) file.readText(Charsets.UTF_8) else ""
        val combined = existing + text
        val finalContent = if (combined.length > MAX_BYTES) {
            combined.takeLast(MAX_BYTES)
        } else {
            combined
        }
        file.writeText(finalContent, Charsets.UTF_8)
    }
}
