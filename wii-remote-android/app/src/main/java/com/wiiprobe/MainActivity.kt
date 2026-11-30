package com.wiiprobe

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.wiiprobe.ui.ProbeTheme
import com.wiiprobe.ui.WiiProbeApp

/**
 * The one screen of the app.
 *
 * The Activity also catches key and motion events. That is the second way to
 * read a Wii Remote: if the system HID host takes the remote, its buttons
 * arrive here as normal controller events. The Activity passes them to the
 * input monitor and then lets the system have them as usual.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: WiiProbeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ProbeTheme {
                WiiProbeApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshPermissions()
        viewModel.hidInput.refresh()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        viewModel.hidInput.onKeyEvent(event)
        return super.dispatchKeyEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        viewModel.hidInput.onMotionEvent(event)
        return super.onGenericMotionEvent(event)
    }
}
