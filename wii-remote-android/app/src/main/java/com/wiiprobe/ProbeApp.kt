package com.wiiprobe

import android.app.Application
import com.wiiprobe.log.CrashLog

/**
 * Exists for one reason: to catch a crash before the process dies, so the
 * next start can show what happened. See [CrashLog].
 */
class ProbeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
    }
}
