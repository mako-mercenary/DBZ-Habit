package com.wiiprobe.bt

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.provider.Settings
import com.wiiprobe.log.LogStore
import java.io.File

/** The result of one way of reading the phone's own Bluetooth address. */
data class AddressProbe(
    val method: String,
    val value: String?,
    val usable: Boolean,
    val note: String,
)

/** The address the app will use, and the list of everything it tried. */
data class HostAddressResult(
    val address: ByteArray?,
    val source: String,
    val probes: List<AddressProbe>,
) {
    val formatted: String? = address?.let { WiiPin.formatAddress(it) }
}

/**
 * Finds the Bluetooth address of this phone.
 *
 * A SYNC-button pair needs this address, because it is the PIN. Android does
 * not give it to an app:
 *
 *  - Since Android 6, BluetoothAdapter.getAddress() returns the fixed value
 *    02:00:00:00:00:00 to every app that is not a system app.
 *  - Settings.Secure "bluetooth_address" needs the LOCAL_MAC_ADDRESS
 *    permission, which only a system app can hold.
 *  - The files that hold the address are not readable without root. On a
 *    Samsung phone the address lives in /efs/bluetooth/bt_addr, and /efs is
 *    closed to apps.
 *
 * So the app tries each way, writes the result of each one in the log, and
 * falls back to a value that the user types once. The user reads the real
 * address on a Samsung phone under:
 *   Settings > About phone > Status information > Bluetooth address
 *
 * The app never invents an address. If it has none, it says so and it refuses
 * to start a SYNC-button pair.
 */
class HostAddressProvider(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The address the user typed, or null. */
    fun manualAddress(): String? = prefs.getString(KEY_MANUAL, null)

    /** Stores an address that the user typed. Returns false if it is not valid. */
    fun saveManualAddress(text: String): Boolean {
        val parsed = WiiPin.parseAddress(text)
        if (!WiiPin.isUsableAddress(parsed)) {
            LogStore.warn(TAG, "Rejected the address \"$text\": it is not six valid bytes.")
            return false
        }
        val clean = WiiPin.formatAddress(parsed!!)
        prefs.edit().putString(KEY_MANUAL, clean).apply()
        LogStore.good(TAG, "Saved the phone address $clean, typed by the user.")
        return true
    }

    fun clearManualAddress() {
        prefs.edit().remove(KEY_MANUAL).apply()
        LogStore.info(TAG, "Removed the stored phone address.")
    }

    /**
     * Tries every way, in order, and returns the first usable address.
     * A value that the user typed wins, because it is known to be right.
     */
    fun read(adapter: BluetoothAdapter?): HostAddressResult {
        val probes = mutableListOf<AddressProbe>()

        probes += probeManual()
        probes += probeAdapter(adapter)
        probes += probeSettingsSecure()
        probes += probeSystemProperties()
        probes += probeFiles()

        val winner = probes.firstOrNull { it.usable }
        val address = WiiPin.parseAddress(winner?.value)
        if (address == null) {
            LogStore.warn(
                TAG,
                "No way of reading the phone's Bluetooth address worked. " +
                    "Type it in the Pairing screen to use the SYNC-button mode.",
            )
        } else {
            LogStore.good(TAG, "Phone Bluetooth address ${WiiPin.formatAddress(address)} from ${winner?.method}.")
        }
        return HostAddressResult(address, winner?.method ?: "none", probes)
    }

    private fun probeManual(): AddressProbe {
        val value = manualAddress()
        return AddressProbe(
            method = "Typed by the user",
            value = value,
            usable = WiiPin.isUsableAddress(WiiPin.parseAddress(value)),
            note = if (value == null) "Nothing stored yet." else "Stored in the app settings.",
        )
    }

    @Suppress("MissingPermission")
    private fun probeAdapter(adapter: BluetoothAdapter?): AddressProbe {
        if (adapter == null) {
            return AddressProbe("BluetoothAdapter.getAddress()", null, false, "No Bluetooth adapter.")
        }
        return try {
            val value = adapter.address
            val placeholder = value == WiiPin.ANDROID_PLACEHOLDER_ADDRESS
            AddressProbe(
                method = "BluetoothAdapter.getAddress()",
                value = value,
                usable = !placeholder && WiiPin.isUsableAddress(WiiPin.parseAddress(value)),
                note = if (placeholder) {
                    "Returned the fixed placeholder. Android 6 and later hide the real address from apps."
                } else {
                    "Returned a real value. This phone is less strict than most."
                },
            )
        } catch (t: Throwable) {
            AddressProbe("BluetoothAdapter.getAddress()", null, false, LogStore.describe(t))
        }
    }

    private fun probeSettingsSecure(): AddressProbe = try {
        val value = Settings.Secure.getString(context.contentResolver, "bluetooth_address")
        AddressProbe(
            method = "Settings.Secure \"bluetooth_address\"",
            value = value,
            usable = WiiPin.isUsableAddress(WiiPin.parseAddress(value)),
            note = if (value == null) {
                "Returned null. Reading this value needs the LOCAL_MAC_ADDRESS permission, which is for system apps."
            } else {
                "Returned a value."
            },
        )
    } catch (t: Throwable) {
        AddressProbe("Settings.Secure \"bluetooth_address\"", null, false, LogStore.describe(t))
    }

    /**
     * Some phones keep the address in a system property. SystemProperties is
     * a hidden class, so this needs reflection, and the runtime can block it.
     */
    private fun probeSystemProperties(): AddressProbe {
        val keys = listOf(
            "persist.service.bdroid.bdaddr",
            "ro.boot.btmacaddr",
            "persist.sys.bluetooth.mac",
            "ro.bt.bdaddr_path",
        )
        return try {
            val cls = Class.forName("android.os.SystemProperties")
            val get = cls.getMethod("get", String::class.java)
            for (key in keys) {
                val value = get.invoke(null, key) as? String
                if (WiiPin.isUsableAddress(WiiPin.parseAddress(value))) {
                    return AddressProbe("SystemProperties \"$key\"", value, true, "Returned a real address.")
                }
            }
            AddressProbe(
                method = "SystemProperties (${keys.size} keys)",
                value = null,
                usable = false,
                note = "Every key was empty or held something that is not an address.",
            )
        } catch (t: Throwable) {
            AddressProbe(
                method = "SystemProperties (${keys.size} keys)",
                value = null,
                usable = false,
                note = "Reflection failed: ${LogStore.describe(t)}",
            )
        }
    }

    /** Reads the files that can hold the address. Normally all are closed. */
    private fun probeFiles(): AddressProbe {
        val paths = listOf(
            "/sys/class/bluetooth/hci0/address",
            "/efs/bluetooth/bt_addr",
            "/efs/imei/bt.txt",
            "/persist/bluetooth/.bdaddr",
            "/data/misc/bluetooth/bdaddr",
        )
        val notes = mutableListOf<String>()
        for (path in paths) {
            try {
                val file = File(path)
                if (!file.exists()) {
                    notes += "$path: not there"
                    continue
                }
                if (!file.canRead()) {
                    notes += "$path: there, but closed to apps"
                    continue
                }
                val text = file.readText().trim()
                val parsed = WiiPin.parseAddress(text)
                if (WiiPin.isUsableAddress(parsed)) {
                    return AddressProbe("File $path", WiiPin.formatAddress(parsed!!), true, "Read the file.")
                }
                notes += "$path: read \"${text.take(32)}\", not an address"
            } catch (t: Throwable) {
                notes += "$path: ${LogStore.describe(t)}"
            }
        }
        return AddressProbe("Files (${paths.size} paths)", null, false, notes.joinToString("; "))
    }

    private companion object {
        const val TAG = "HostAddr"
        const val PREFS = "wiiprobe"
        const val KEY_MANUAL = "manual_host_address"
    }
}
