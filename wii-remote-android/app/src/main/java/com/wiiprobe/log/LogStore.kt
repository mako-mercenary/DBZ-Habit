package com.wiiprobe.log

import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

enum class LogLevel { TRACE, INFO, GOOD, WARN, FAIL }

/**
 * One line of the log.
 *
 * @param detail the full text of an error, such as a stack trace. The list
 *        shows it only when the user opens the line.
 */
data class LogEntry(
    val seq: Long,
    val timeMs: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val detail: String? = null,
) {
    fun clockTime(): String = TIME_FORMAT.format(Date(timeMs))

    fun oneLine(): String = "${clockTime()} ${level.name.padEnd(5)} [$tag] $message"

    companion object {
        private val TIME_FORMAT = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    }
}

/**
 * The log of the whole app. Every Bluetooth step writes here, and the Log
 * screen reads from here. The app keeps the last [LIMIT] lines.
 *
 * This log holds facts only. If a step fails, the failure stays in the log.
 * The app does not hide a failure and does not put a made-up result in its
 * place.
 */
object LogStore {
    private const val LIMIT = 4000
    private const val ANDROID_TAG = "WiiProbe"

    private val seq = AtomicLong(0)
    private val _entries = MutableStateFlow<List<LogEntry>>(emptyList())
    val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

    fun trace(tag: String, message: String) = add(LogLevel.TRACE, tag, message, null)
    fun info(tag: String, message: String) = add(LogLevel.INFO, tag, message, null)
    fun good(tag: String, message: String) = add(LogLevel.GOOD, tag, message, null)
    fun warn(tag: String, message: String, detail: String? = null) =
        add(LogLevel.WARN, tag, message, detail)

    fun fail(tag: String, message: String, detail: String? = null) =
        add(LogLevel.FAIL, tag, message, detail)

    /** Writes a failure line and keeps the full class name and stack of [t]. */
    fun fail(tag: String, message: String, t: Throwable) =
        add(LogLevel.FAIL, tag, "$message -> ${describe(t)}", Log.getStackTraceString(t))

    fun clear() {
        _entries.value = emptyList()
    }

    /** The whole log as text, for the Share button. */
    fun export(header: String): String = buildString {
        append(header)
        append("\n\n")
        for (e in _entries.value) {
            append(e.oneLine()).append('\n')
            e.detail?.let { d -> d.lineSequence().forEach { append("    ").append(it).append('\n') } }
        }
    }

    /** Turns an exception into one short line, with the cause chain. */
    fun describe(t: Throwable): String {
        val parts = mutableListOf<String>()
        var cur: Throwable? = t
        var depth = 0
        while (depth < 5) {
            val current = cur ?: break
            parts += "${current.javaClass.name}: ${current.message ?: "(no message)"}"
            val cause = current.cause
            cur = if (cause === current) null else cause
            depth++
        }
        return parts.joinToString(" <- ")
    }

    private fun add(level: LogLevel, tag: String, message: String, detail: String?) {
        val entry = LogEntry(seq.incrementAndGet(), System.currentTimeMillis(), level, tag, message, detail)
        val next = _entries.value + entry
        _entries.value = if (next.size > LIMIT) next.subList(next.size - LIMIT, next.size) else next
        when (level) {
            LogLevel.FAIL -> Log.e(ANDROID_TAG, entry.oneLine())
            LogLevel.WARN -> Log.w(ANDROID_TAG, entry.oneLine())
            LogLevel.TRACE -> Log.d(ANDROID_TAG, entry.oneLine())
            else -> Log.i(ANDROID_TAG, entry.oneLine())
        }
    }
}
