package com.wiiprobe.bt

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Handler
import android.os.Looper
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
    val fromScan: Boolean,
    val likelyWiiRemote: Boolean,
    val whyWiiRemote: String,
) {
    val label: String get() = name ?: "(no name)"
}

/**
 * Everything the app can measure about the last scan.
 *
 * A scan that finds nothing looks the same as a scan that was never allowed
 * to run. This report tells the two apart, so the user does not have to
 * guess, and neither does anyone reading the log.
 */
data class ScanReport(
    val scanPermission: Boolean = false,
    val connectPermission: Boolean = false,
    val locationPermission: Boolean = false,
    val neverForLocation: Boolean = false,
    val locationServicesOn: Boolean = true,
    val startResult: String = "not tried yet",
    val passes: Int = 0,
    val foundBroadcasts: Int = 0,
    val newAddresses: Int = 0,
    val running: Boolean = false,
) {
    /**
     * The reason a scan can be expected to find nothing, or null if the app
     * can see no reason and the remote is simply not answering.
     */
    val blocker: String?
        get() = when {
            !scanPermission ->
                "The Nearby devices permission is not granted, so Android will not scan."
            !locationServicesOn && !neverForLocation ->
                "Location is switched off, and this build asks to scan without the " +
                    "neverForLocation flag, so Android hands back no results."
            !locationServicesOn && !locationPermission && Build.VERSION.SDK_INT < 31 ->
                "Location is switched off. Android 11 and earlier need it for a classic scan."
            else -> null
        }
}

/**
 * Finds Wii Remotes.
 *
 * A Wii Remote answers a scan only while it is in pairing mode, so the user
 * must press SYNC, or 1 and 2 together, and then start the scan. The lights
 * blink for about 20 seconds.
 *
 * One classic scan runs for about 12 seconds, which is shorter than the
 * window the remote gives. So the app runs the scan again, up to [MAX_PASSES]
 * times, until the user stops it or a Wii Remote appears.
 */
class WiiScanner(
    private val context: Context,
    private val adapter: BluetoothAdapter?,
) {
    private val _devices = MutableStateFlow<List<FoundDevice>>(emptyList())
    val devices: StateFlow<List<FoundDevice>> = _devices.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _report = MutableStateFlow(ScanReport())
    val report: StateFlow<ScanReport> = _report.asStateFlow()

    private var receiver: BroadcastReceiver? = null
    private var wantScan = false

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        val a = adapter ?: run {
            LogStore.fail(TAG, "This phone reports no Bluetooth adapter.")
            return false
        }
        val enabled = try {
            a.isEnabled
        } catch (t: Throwable) {
            LogStore.fail(TAG, "isEnabled() was refused", t)
            false
        }
        if (!enabled) {
            LogStore.fail(TAG, "Bluetooth is off, or the app may not ask. Turn it on and scan again.")
            return false
        }

        wantScan = true
        _report.value = readConditions().copy(running = true)
        reportConditions()
        register()
        loadBonded()
        return beginPass(a, first = true)
    }

    @SuppressLint("MissingPermission")
    private fun beginPass(a: BluetoothAdapter, first: Boolean): Boolean {
        // Every call below reaches the Bluetooth service over Binder, and each
        // one throws SecurityException when a permission is missing. None of
        // them may be left outside a try block: a missing permission is a
        // thing to report, never a reason to kill the app.
        val busy = try {
            a.isDiscovering
        } catch (t: Throwable) {
            _report.value = _report.value.copy(
                startResult = "isDiscovering() refused: ${LogStore.describe(t)}",
            )
            LogStore.fail(
                TAG,
                "isDiscovering() was refused. The app does not hold the Nearby devices " +
                    "permission. Grant it on the Devices screen",
                t,
            )
            wantScan = false
            _scanning.value = false
            return false
        }

        if (busy) {
            runCatching { a.cancelDiscovery() }
            LogStore.trace(
                TAG,
                "A scan was already running. The app stopped it and waits " +
                    "${CANCEL_SETTLE_MS} ms, because cancelDiscovery() does not finish at once " +
                    "and a new scan started too early is cancelled with the old one.",
            )
            Handler(Looper.getMainLooper()).postDelayed({
                if (wantScan) startPass(a, first)
            }, CANCEL_SETTLE_MS)
            return true
        }
        return startPass(a, first)
    }

    @SuppressLint("MissingPermission")
    private fun startPass(a: BluetoothAdapter, first: Boolean): Boolean = try {
        val started = a.startDiscovery()
        val pass = _report.value.passes + 1
        _report.value = _report.value.copy(
            startResult = if (started) "startDiscovery() returned true" else "startDiscovery() returned false",
            passes = pass,
        )
        if (started) {
            _scanning.value = true
            if (first) {
                LogStore.info(TAG, "Scan pass $pass started. Put the remote in pairing mode now.")
            } else {
                LogStore.info(TAG, "Scan pass $pass started.")
            }
        } else {
            _scanning.value = false
            wantScan = false
            LogStore.fail(
                TAG,
                "startDiscovery() returned false. The usual causes are a missing Nearby " +
                    "devices permission, or another app holding the radio.",
            )
        }
        started
    } catch (t: Throwable) {
        wantScan = false
        _scanning.value = false
        _report.value = _report.value.copy(startResult = "startDiscovery() threw: ${LogStore.describe(t)}")
        LogStore.fail(TAG, "startDiscovery() threw", t)
        false
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        wantScan = false
        try {
            adapter?.takeIf { it.isDiscovering }?.cancelDiscovery()
        } catch (t: Throwable) {
            LogStore.warn(TAG, "cancelDiscovery() threw: ${LogStore.describe(t)}")
        }
        _scanning.value = false
        _report.value = _report.value.copy(running = false)
    }

    fun release() {
        stop()
        receiver?.let {
            runCatching { context.unregisterReceiver(it) }
            receiver = null
        }
    }

    /** Re-reads the permissions and the Location switch, without scanning. */
    fun refreshReport() {
        _report.value = readConditions().copy(
            startResult = _report.value.startResult,
            passes = _report.value.passes,
            foundBroadcasts = _report.value.foundBroadcasts,
            newAddresses = _report.value.newAddresses,
            running = _report.value.running,
        )
    }

    /** Adds the devices that are already paired with this phone. */
    @SuppressLint("MissingPermission")
    fun loadBonded() {
        val a = adapter ?: return
        try {
            val bonded = a.bondedDevices ?: emptySet()
            LogStore.info(TAG, "This phone has ${bonded.size} paired device(s).")
            bonded.forEach { add(it, rssi = null, fromScan = false) }
        } catch (t: Throwable) {
            LogStore.fail(TAG, "getBondedDevices() threw", t)
        }
    }

    // ---- conditions ------------------------------------------------------

    private fun readConditions(): ScanReport = ScanReport(
        scanPermission = granted(
            if (Build.VERSION.SDK_INT >= 31) Manifest.permission.BLUETOOTH_SCAN else PERMISSION_BLUETOOTH_ADMIN,
        ),
        connectPermission = granted(
            if (Build.VERSION.SDK_INT >= 31) Manifest.permission.BLUETOOTH_CONNECT else PERMISSION_BLUETOOTH,
        ),
        locationPermission = granted(Manifest.permission.ACCESS_FINE_LOCATION),
        neverForLocation = neverForLocationDeclared(),
        locationServicesOn = locationServicesOn(),
    )

    private fun granted(permission: String): Boolean =
        context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    /**
     * True if this build asks for BLUETOOTH_SCAN with the neverForLocation
     * flag. The app reads its own manifest rather than assuming, because the
     * answer decides whether the Location switch matters.
     */
    private fun neverForLocationDeclared(): Boolean = try {
        val info: PackageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val names = info.requestedPermissions
        val flags = info.requestedPermissionsFlags
        var result = false
        if (names != null && flags != null) {
            for (i in names.indices) {
                if (names[i] == Manifest.permission.BLUETOOTH_SCAN && i < flags.size) {
                    result = (flags[i] and FLAG_NEVER_FOR_LOCATION) != 0
                }
            }
        }
        result
    } catch (t: Throwable) {
        LogStore.trace(TAG, "Cannot read the app's own permission flags: ${LogStore.describe(t)}")
        false
    }

    private fun locationServicesOn(): Boolean = try {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        when {
            manager == null -> true
            Build.VERSION.SDK_INT >= 28 -> manager.isLocationEnabled
            else -> manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    } catch (t: Throwable) {
        LogStore.trace(TAG, "Cannot read the Location switch: ${LogStore.describe(t)}")
        true
    }

    /** The result of the last scan, in one line a person can read. */
    fun summary(): String = summaryOf(_report.value, _devices.value)

    private fun reportConditions() {
        val r = _report.value
        LogStore.info(
            TAG,
            "Scan conditions: scan permission=${r.scanPermission}, connect permission=" +
                "${r.connectPermission}, location permission=${r.locationPermission}, " +
                "neverForLocation=${r.neverForLocation}, Location switch=" +
                if (r.locationServicesOn) "on." else "OFF.",
        )
        r.blocker?.let { LogStore.fail(TAG, "A scan cannot work now. $it") }
    }

    // ---- the receiver ----------------------------------------------------

    private fun register() {
        if (receiver != null) return
        val r = object : BroadcastReceiver() {
            @SuppressLint("MissingPermission")
            override fun onReceive(c: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        _report.value = _report.value.copy(
                            foundBroadcasts = _report.value.foundBroadcasts + 1,
                        )
                        val device = intent.deviceExtra() ?: return
                        val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, Short.MIN_VALUE)
                            .takeIf { it != Short.MIN_VALUE }?.toInt()
                        add(device, rssi, fromScan = true)
                    }

                    BluetoothDevice.ACTION_NAME_CHANGED -> {
                        intent.deviceExtra()?.let { add(it, rssi = null, fromScan = true) }
                    }

                    BluetoothAdapter.ACTION_DISCOVERY_STARTED -> {
                        _scanning.value = true
                        LogStore.trace(TAG, "The system reports the scan is running.")
                    }

                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> onPassFinished()
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothDevice.ACTION_NAME_CHANGED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        // RECEIVER_EXPORTED, not RECEIVER_NOT_EXPORTED, on purpose.
        //
        // Every action in this filter is a protected system broadcast, which
        // only the system is allowed to send, so an exported receiver cannot
        // be reached by another app anyway. RECEIVER_NOT_EXPORTED is the
        // tighter choice on paper, but under the hood it adds a permission of
        // the app's own on Android 13 and earlier, and that is one more thing
        // that can stop a system broadcast from arriving. There is nothing to
        // gain here and something to lose.
        ContextCompat.registerReceiver(context, r, filter, ContextCompat.RECEIVER_EXPORTED)
        receiver = r
        LogStore.trace(TAG, "Registered the scan receiver.")
    }

    @SuppressLint("MissingPermission")
    private fun onPassFinished() {
        val r = _report.value
        val wii = _devices.value.count { it.likelyWiiRemote && it.fromScan }
        LogStore.info(
            TAG,
            "Scan pass ${r.passes} finished. ${r.foundBroadcasts} device report(s) arrived, " +
                "${r.newAddresses} different address(es), $wii of them look like a Wii Remote.",
        )

        if (r.foundBroadcasts == 0 && r.passes == 1) {
            LogStore.warn(
                TAG,
                "Not one device answered, not even a phone or a pair of headphones. That " +
                    "points at the scan itself, not at the remote. " +
                    (r.blocker ?: "Check the Scan report on the Devices screen."),
            )
        }

        val a = adapter
        if (wantScan && wii == 0 && r.passes < MAX_PASSES && a != null) {
            LogStore.info(
                TAG,
                "No Wii Remote yet, so the app scans again. One pass lasts about 12 seconds, " +
                    "and the remote blinks for about 20.",
            )
            beginPass(a, first = false)
            return
        }

        wantScan = false
        _scanning.value = false
        _report.value = _report.value.copy(running = false)
        if (wii == 0) {
            LogStore.warn(
                TAG,
                "The scan found no Wii Remote. Press SYNC, or 1 and 2 together, so the four " +
                    "lights blink, and scan again while they are still blinking.",
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun add(device: BluetoothDevice, rssi: Int?, fromScan: Boolean) {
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
            fromScan = fromScan,
            likelyWiiRemote = reasons.isNotEmpty(),
            whyWiiRemote = if (reasons.isEmpty()) "No sign of a Wii Remote." else reasons.joinToString("; "),
        )

        val current = _devices.value
        val existing = current.indexOfFirst { it.address == found.address }
        if (existing >= 0) {
            val old = current[existing]
            _devices.value = current.toMutableList().apply {
                this[existing] = found.copy(
                    name = found.name ?: old.name,
                    rssi = found.rssi ?: old.rssi,
                    fromScan = found.fromScan || old.fromScan,
                )
            }
            return
        }

        if (fromScan) {
            _report.value = _report.value.copy(newAddresses = _report.value.newAddresses + 1)
        }
        LogStore.info(
            TAG,
            "Found %s \"%s\" class=0x%06X rssi=%s %s".format(
                found.address,
                found.label,
                deviceClass,
                rssi?.toString() ?: "-",
                if (found.likelyWiiRemote) "LIKELY WII REMOTE (${found.whyWiiRemote})" else "",
            ),
        )
        _devices.value = current + found
    }

    @Suppress("DEPRECATION")
    private fun Intent.deviceExtra(): BluetoothDevice? =
        getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)

    companion object {
        private const val TAG = "Scan"

        /** How many times in a row the app runs the scan before it gives up. */
        const val MAX_PASSES = 3

        /** How long to wait after cancelDiscovery() before starting a scan. */
        const val CANCEL_SETTLE_MS = 600L

        /**
         * The result of a scan in one line. This is the first thing to read
         * when a remote does not appear, because it separates "the scan found
         * nothing" from "the scan was never allowed to run".
         */
        fun summaryOf(r: ScanReport, devices: List<FoundDevice>): String {
            val wii = devices.count { it.likelyWiiRemote && it.fromScan }
            return when {
                r.running -> "Scanning now. Pass ${r.passes} of $MAX_PASSES."
                r.passes == 0 -> "No scan has run yet."
                r.foundBroadcasts == 0 ->
                    "NOTHING answered the scan, not one device. The scan itself is blocked, " +
                        "so the remote is not the cause."
                wii > 0 -> "$wii Wii Remote(s) answered, out of ${r.newAddresses} device(s)."
                else ->
                    "${r.newAddresses} device(s) answered, and none is a Wii Remote. The scan " +
                        "works, so the remote did not answer it."
            }
        }

        /** PackageInfo.REQUESTED_PERMISSION_NEVER_FOR_LOCATION, added in API 31. */
        private const val FLAG_NEVER_FOR_LOCATION = 0x00010000

        private const val PERMISSION_BLUETOOTH = "android.permission.BLUETOOTH"
        private const val PERMISSION_BLUETOOTH_ADMIN = "android.permission.BLUETOOTH_ADMIN"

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
