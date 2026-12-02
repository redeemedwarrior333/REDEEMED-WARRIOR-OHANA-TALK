package com.example

import android.content.Context
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Captures any uncaught exception to a file so the crash can be read from the
 * app itself on the next launch (the OS often shows nothing useful on-device).
 */
object CrashReporter {
    private const val TAG = "CrashReporter"
    private const val FILE_NAME = "last_crash.txt"
    private const val MAX_READ = 8000

    fun crashFile(context: Context): File {
        val dir = context.getExternalFilesDir(null) ?: context.filesDir
        return File(dir, FILE_NAME)
    }

    fun install(context: Context) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { write(context, thread, throwable) }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun write(context: Context, thread: Thread, throwable: Throwable) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val text = buildString {
            append("Time: ")
            append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
            append('\n')
            append("Thread: ").append(thread.name).append('\n')
            append(sw.toString())
        }
        crashFile(context).writeText(text)
        Log.e(TAG, "Uncaught exception captured", throwable)
    }

    fun readLastCrash(context: Context): String? =
        crashFile(context).takeIf { it.exists() }?.readText()?.take(MAX_READ)

    fun clear(context: Context) {
        runCatching { crashFile(context).delete() }
    }
}
