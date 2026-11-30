package com.wiiprobe.log

import android.content.Context
import android.os.Build
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Keeps the stack trace of a crash, so the next start can show it.
 *
 * A diagnostic app that dies without a word is worse than useless. Android
 * throws the stack trace into logcat, which needs a computer and a cable to
 * read. This writes it to a file instead, and the app puts it on the screen
 * the next time it opens.
 */
object CrashLog {

    private const val FILE = "last-crash.txt"
    private const val TAG = "Crash"

    /** Catches anything that would end the process, and writes it down. */
    fun install(context: Context) {
        // Read the version now, while the process is healthy. A crash report
        // that does not say which build produced it is half a report.
        val version = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        } catch (t: Throwable) {
            null
        }
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val text = buildString {
                    append("Wii Remote Probe crashed\n")
                    append(SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
                    append("\n")
                    append("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} ")
                    append("(API ${Build.VERSION.SDK_INT})\n")
                    append("App version: ${version ?: "unknown"}\n")
                    append("App targets API ${context.applicationInfo.targetSdkVersion}\n")
                    append("Thread: ${thread.name}\n\n")
                    append(android.util.Log.getStackTraceString(error))
                }
                File(context.filesDir, FILE).writeText(text)
            } catch (ignored: Throwable) {
                // Nothing useful is left to do while the process is dying.
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The stack trace of the last crash, or null if there was none. */
    fun read(context: Context): String? = try {
        val file = File(context.filesDir, FILE)
        if (file.exists()) file.readText() else null
    } catch (t: Throwable) {
        null
    }

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE).delete() }
        LogStore.info(TAG, "Cleared the stored crash.")
    }

    /** Puts a stored crash into the log, so Save and Send carry it too. */
    fun reportIfAny(context: Context): String? {
        val text = read(context) ?: return null
        LogStore.fail(
            TAG,
            "The app crashed the last time it ran. The stack trace is below and on the " +
                "Devices screen.",
            text,
        )
        return text
    }
}
