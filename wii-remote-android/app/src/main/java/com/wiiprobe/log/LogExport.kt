package com.wiiprobe.log

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Saves and shares the log. */
object LogExport {

    private val STAMP = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)

    /**
     * Writes the log to the Downloads folder of the phone, so the user can
     * open it with any file app and send it on.
     *
     * @return the name of the file, or null with the reason in the log.
     */
    fun save(context: Context, text: String): String? {
        val name = "wii-remote-probe-${STAMP.format(Date())}.txt"
        return try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: error("The media store gave no place to write.")
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                    ?: error("The media store would not open the file.")
            } else {
                @Suppress("DEPRECATION")
                val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                File(dir, name).writeText(text)
            }
            LogStore.good(TAG, "Saved the log as Downloads/$name.")
            name
        } catch (t: Throwable) {
            LogStore.fail(TAG, "Could not save the log", t)
            null
        }
    }

    /** Opens the normal share sheet with the log as text. */
    fun share(context: Context, text: String) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Wii Remote Probe log")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(intent, "Send the log").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (t: Throwable) {
            LogStore.fail(TAG, "Could not open the share sheet", t)
        }
    }

    private const val TAG = "Export"
}
