package com.wiiprobe.bt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import com.wiiprobe.log.LogStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** One device the app knows about, found by a scan or already paired. */
data class FoundDevice(
    val address: String,
    val name: String?,
    val deviceClass: Int,
    val majorClass: Int,
    val rssi: Int?,
    val bonded: Boolean,
    val likelyWiiRemote: Boolean,
    val whyWiiRemote: String,
) {
    val label: String get() = name ?: "(no name)"
}

/**
 * Finds Wii Remotes.
 *
 * A Wii Remote answers a scan only while it is in pairing mode, so the user
 * must press SYNC, or 1 and 2 together, and then start the scan. The lights
 * blink for about 20 seconds.
 *
 * The app marks a device as a likely Wii Remote on three signs:
 *   - the name, which is "Nintendo RVL-CNT-01" on the original remote,
 *   - the class of device, which is 0x002504, "peripheral, gamepad",
 *   - the first three bytes of the address, which Nintendo owns.
 */
class WiiScanner(
    private val context: Context,
    private val adapter: BluetoothAdapter?,
) {
    private val _devices = MutableStateFlow<List<FoundDevice>>(emptyList())
    val devices: StateFlow<List<FoundDevice>> = _devices.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private var receiver: BroadcastReceiver? = null

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        val a = adapter ?: run {
            LogStore.fail(TAG, "This phone reports no Bluetooth adapter.")
            return false
        }
        if (!a.isEnabled) {
            LogStore.fail(TAG, "Bluetooth is off. Turn it on and scan again.")
            return false
        }
        register()
        loadBonded()
        return try {
            if (a.isDiscovering) {
                a.cancelDiscovery()
                LogStore.trace(TAG, "Stopped a scan that was already running.")
            }
            val started = a.startDiscovery()
            if (started) {
                _scanning.value = true
                LogStore.info(TAG, "Scan started. Put the remote in pairing mode now.")
            } else {
                LogStore.fail(
                    TAG,
                    "startDiscovery() returned false. The usual cause is a missing " +
                        "BLUETOOTH_SCAN permission, or a missing location permission on " +
                        "Android 11 and earlier.",
                )
            }
            started
        } catch (t: Throwable) {
            LogStore.fail(TAG, "startDiscovery() threw", t)
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        try {
            adapter?.takeIf { it.isDiscovering }?.cancelDiscovery()
        } catch (t: Throwable) {
            LogStore.warn(TAG, "cancelDiscovery() threw: ${LogStore.describe(t)}")
        }
        _scanning.value = false
    }

    fun release() {
        stop()
        receiver?.let {
            runCatching { context.unregisterReceiver(it) }
            receiver = null
        }
    }

    /** Adds the devices that are already paired with this phone. */
    @SuppressLint("MissingPermission")
    fun loadBonded() {
        val a = adapter ?: return
        try {
            val bonded = a.bondedDevices ?: emptySet()
            LogStore.info(TAG, "This phone has ${bonded.size} paired device(s).")
            bonded.forEach { add(it, rssi = null) }
        } catch (t: Throwable) {
            LogStore.fail(TAG, "getBondedDevices() threw", t)
        }
    }

    private fun register() {
        if (receiver != null) return
        val r = object : BroadcastReceiver() {
            @SuppressLint("MissingPermission")
            override fun onReceive(c: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device = intent.deviceExtra() ?: return
                        val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                            .takeIf { it != Short.MIN_VALUE }?.toInt()
                        add(device, rssi)
                    }

                    BluetoothDevice.ACTION_NAME_CHANGED -> {
                        intent.deviceExtra()?.let { add(it, rssi = null) }
                    }

                    BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                        _scanning.value = true
                        LogStore.trace(TAG, "The system reports the scan is running.")
                    }

                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        _scanning.value = false
                        LogStore.info(TAG, "The scan finished. ${_devices.value.size} device(s) in the list.")
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_NAME_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        ContextCompat.registerReceiver(context, r, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiver = r
        LogStore.trace(TAG, "Registered the scan receiver.")
    }

    @SuppressLint("MissingPermission")
    private fun add(device: BluetoothDevice, rssi: Int?) {
        val name = try {
            device.name
        } catch (t: Throwable) {
            LogStore.warn(TAG, "getName() threw for ${device.address}: ${LogStore.describe(t)}")
            null
        }
        val cls = try {
            device.bluetoothClass
        } catch (t: Throwable) {
            null
        }
        val deviceClass = cls?.deviceClass ?: 0
        val majorClass = cls?.majorDeviceClass ?: 0
        val reasons = wiiRemoteReasons(name, deviceClass, device.address)
        val bonded = try {
            device.bondState == BluetoothDevice.BOND_BONDED
        } catch (t: Throwable) {
            false
        }

        val found = FoundDevice(
            address = device.address,
            name = name,
            deviceClass = deviceClass,
            majorClass = majorClass,
            rssi = rssi,
            bonded = bonded,
            likelyWiiRemote = reasons.isNotEmpty(),
            whyWiiRemote = if (reasons.isEmpty()) "No sign of a Wii Remote." else reasons.joinToString("; "),
        )

        val current = _devices.value
        val existing = current.indexOfFirst { it.address == found.address }
        _devices.value = if (existing >= 0) {
            current.toMutableList().apply {
                // Keep a name and an RSSI that an earlier report already gave.
                val old = this[existing]
                this[existing] = found.copy(
                    name = found.name ?: old.name,
                    rssi = found.rssi ?: old.rssi,
                )
            }
        } else {
            LogStore.info(
                TAG,
                "Found ${found.address} \"${found.label}\" class=0x%06X rssi=%s %s".format(
                    deviceClass,
                    rssi?.toString() ?: "-",
                    if (found.likelyWiiRemote) "LIKELY WII REMOTE (${found.whyWiiRemote})" else "",
                ),
            )
            current + found
        }
    }

    @Suppress("DEPRECATION")
    private fun Intent.deviceExtra(): BluetoothDevice? =
        getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)

    companion object {
        private const val TAG = "Scan"

        /** The class of device that an original Wii Remote reports. */
        const val WII_REMOTE_CLASS = 0x002504

        /** The names that Nintendo remotes and the balance board report. */
        val KNOWN_NAMES = listOf(
            "Nintendo RVL-CNT-01",      // original Wii Remote
            "Nintendo RVL-CNT-01-TR",   // Wii Remote Plus, motion plus inside
            "Nintendo RVL-WBC-01",      // Wii Balance Board
            "Nintendo RVL-CNT-01-UC",   // Wii U Pro Controller
        )

        /**
         * Address blocks that Nintendo owns. A Wii Remote always starts with
         * one of these. The list is not complete, so it only adds weight.
         */
        val NINTENDO_OUIS = listOf(
            "0009BF", "001656", "0017AB", "00191D", "001AE9", "001B7A", "001BEA",
            "001CBE", "001DBC", "001E35", "001EA9", "001F32", "001FC5", "002147",
            "0021BD", "00224C", "0022AA", "0022D7", "002331", "0023CC", "00241E",
            "002444", "0024F3", "0025A3", "002659", "002709", "0403D6", "0CFE45",
            "182A7B", "2C10C1", "34AF2C", "40D28A", "58BDA3", "5C521E", "7CBB8A",
            "78A2A0", "8C56C5", "9CE635", "A45C27", "B8AE6E", "CC9E00", "D86BF7",
            "E0E751", "E84ECE",
        )

        /** Lists the signs that a device is a Wii Remote. */
        fun wiiRemoteReasons(name: String?, deviceClass: Int, address: String): List<String> {
            val reasons = mutableListOf<String>()
            if (name != null && KNOWN_NAMES.any { name.startsWith(it) }) {
                reasons += "the name matches \"$name\""
            } else if (name != null && name.contains("RVL", ignoreCase = true)) {
                reasons += "the name holds \"RVL\""
            }
            if (deviceClass == WII_REMOTE_CLASS) {
                reasons += "the class of device is 0x002504 (peripheral, gamepad)"
            }
            val oui = address.replace(":", "").uppercase().take(6)
            if (NINTENDO_OUIS.contains(oui)) {
                reasons += "the address block $oui belongs to Nintendo"
            }
            return reasons
        }
    }
}
