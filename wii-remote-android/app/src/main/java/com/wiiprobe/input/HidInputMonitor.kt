package com.wiiprobe.input

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.wiiprobe.log.LogStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One input device that the system knows about. */
data class HidInputDeviceInfo(
    val id: Int,
    val name: String,
    val descriptor: String,
    val vendorId: Int,
    val productId: Int,
    val sources: String,
    val axes: List<String>,
    val looksLikeWiiRemote: Boolean,
)

/** One real event from a controller. */
data class HidEvent(val timeMs: Long, val text: String)

/**
 * Watches the normal Android input system.
 *
 * This is the second way to read a Wii Remote, and it needs no hidden method
 * and no root. If the phone pairs the remote and its own HID host takes
 * charge of it, the remote becomes an input device like any game controller.
 * The app then gets key events and motion events through the Activity.
 *
 * Two warnings about this path:
 *
 *  - It depends on the kernel. The Wii Remote does not use the standard HID
 *    report set, so the generic HID driver makes little sense of it. Linux has
 *    a driver called hid-wiimote that handles it, but most phone kernels,
 *    Samsung kernels included, are built without that driver. Then the remote
 *    pairs, connects, and sends nothing that the system can read.
 *  - Even where the driver is present, Android passes on the buttons only.
 *    The accelerometer does not reach an app this way.
 *
 * Everything this class shows comes from a real event. If no event arrives,
 * the list stays empty.
 */
class HidInputMonitor {

    private val _devices = MutableStateFlow<List<HidInputDeviceInfo>>(emptyList())
    val devices: StateFlow<List<HidInputDeviceInfo>> = _devices.asStateFlow()

    private val _events = MutableStateFlow<List<HidEvent>>(emptyList())
    val events: StateFlow<List<HidEvent>> = _events.asStateFlow()

    private var listener: InputManager.InputDeviceListener? = null

    /**
     * Watches for input devices arriving and going.
     *
     * This matters on a phone whose kernel holds the hid-wiimote driver. The
     * moment Android's HID host hands the remote over, the kernel builds an
     * input device for it, and the app should notice at once rather than when
     * somebody next opens a screen.
     */
    fun startWatching(context: Context) {
        if (listener != null) return
        val manager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: run {
            LogStore.warn(TAG, "No input manager, so the app cannot watch for new controllers.")
            return
        }
        val watcher = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                val name = InputDevice.getDevice(deviceId)?.name ?: "id $deviceId"
                LogStore.good(TAG, "An input device arrived: \"$name\".")
                refresh()
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                LogStore.info(TAG, "Input device $deviceId went away.")
                refresh()
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                refresh()
            }
        }
        runCatching { manager.registerInputDeviceListener(watcher, Handler(Looper.getMainLooper())) }
            .onSuccess {
                listener = watcher
                LogStore.info(TAG, "Watching for new controllers.")
            }
            .onFailure { LogStore.warn(TAG, "Cannot watch for controllers: ${LogStore.describe(it)}") }
    }

    fun stopWatching(context: Context) {
        val watcher = listener ?: return
        val manager = context.getSystemService(Context.INPUT_SERVICE) as? InputManager
        runCatching { manager?.unregisterInputDeviceListener(watcher) }
        listener = null
    }

    /** Reads the list of input devices that the system has now. */
    fun refresh() {
        val found = mutableListOf<HidInputDeviceInfo>()
        for (id in InputDevice.getDeviceIds()) {
            val device = InputDevice.getDevice(id) ?: continue
            val info = HidInputDeviceInfo(
                id = id,
                name = device.name ?: "(no name)",
                descriptor = device.descriptor ?: "",
                vendorId = device.vendorId,
                productId = device.productId,
                sources = describeSources(device.sources),
                axes = device.motionRanges.map { range ->
                    "%s [%.2f..%.2f]".format(
                        MotionEvent.axisToString(range.axis),
                        range.min,
                        range.max,
                    )
                },
                looksLikeWiiRemote = (device.name ?: "").contains("Nintendo", ignoreCase = true) ||
                    (device.name ?: "").contains("Wii", ignoreCase = true) ||
                    device.vendorId == NINTENDO_VENDOR_ID,
            )
            found += info
        }
        val changed = found.map { it.id to it.name } != _devices.value.map { it.id to it.name }
        _devices.value = found
        val interesting = found.filter { it.looksLikeWiiRemote }

        if (!changed) return

        LogStore.info(
            TAG,
            "The system has ${found.size} input device(s). " +
                if (interesting.isEmpty()) {
                    "None of them is a Wii Remote, so the system HID host has not taken one."
                } else {
                    "Nintendo device(s): ${interesting.joinToString { it.name }}."
                },
        )
        found.forEach {
            LogStore.trace(
                TAG,
                "  id=${it.id} \"${it.name}\" vendor=0x%04X product=0x%04X sources=${it.sources}"
                    .format(it.vendorId, it.productId),
            )
        }
    }

    /** Records a real key event. Returns true if it came from a controller. */
    fun onKeyEvent(event: KeyEvent): Boolean {
        val device = event.device
        val fromController = isController(event.source)
        add(
            "key ${KeyEvent.keyCodeToString(event.keyCode)} " +
                (if (event.action == KeyEvent.ACTION_DOWN) "down" else "up") +
                " from \"${device?.name ?: "unknown"}\" (source ${describeSources(event.source)})",
        )
        return fromController
    }

    /** Records a real motion event, with the value of every axis that moved. */
    fun onMotionEvent(event: MotionEvent): Boolean {
        if (!isController(event.source)) return false
        val device = event.device ?: return false
        val values = device.motionRanges
            .filter { kotlin.math.abs(event.getAxisValue(it.axis)) > 0.02f }
            .joinToString(" ") {
                "%s=%.3f".format(MotionEvent.axisToString(it.axis), event.getAxisValue(it.axis))
            }
        if (values.isNotEmpty()) {
            add("motion from \"${device.name}\": $values")
        }
        return true
    }

    fun clearEvents() {
        _events.value = emptyList()
    }

    private fun add(text: String) {
        val next = _events.value + HidEvent(System.currentTimeMillis(), text)
        _events.value = if (next.size > EVENT_LIMIT) next.takeLast(EVENT_LIMIT) else next
        LogStore.info(TAG, text)
    }

    private fun isController(source: Int): Boolean =
        (source and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
            (source and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK ||
            (source and InputDevice.SOURCE_DPAD) == InputDevice.SOURCE_DPAD ||
            (source and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD

    private fun describeSources(sources: Int): String {
        val names = mutableListOf<String>()
        fun check(mask: Int, name: String) {
            if ((sources and mask) == mask) names += name
        }
        check(InputDevice.SOURCE_GAMEPAD, "gamepad")
        check(InputDevice.SOURCE_JOYSTICK, "joystick")
        check(InputDevice.SOURCE_DPAD, "dpad")
        check(InputDevice.SOURCE_KEYBOARD, "keyboard")
        check(InputDevice.SOURCE_TOUCHSCREEN, "touchscreen")
        check(InputDevice.SOURCE_MOUSE, "mouse")
        check(InputDevice.SOURCE_SENSOR, "sensor")
        return if (names.isEmpty()) "0x%08X".format(sources) else names.joinToString("+")
    }

    private companion object {
        const val TAG = "HidInput"
        const val EVENT_LIMIT = 200

        /** The USB vendor identifier of Nintendo, which hid-wiimote reports. */
        const val NINTENDO_VENDOR_ID = 0x057E
    }
}
