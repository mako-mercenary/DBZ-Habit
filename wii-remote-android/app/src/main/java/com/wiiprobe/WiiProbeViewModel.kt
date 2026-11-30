package com.wiiprobe

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothDevice
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wiiprobe.bt.CapabilityProbe
import com.wiiprobe.bt.Finding
import com.wiiprobe.bt.FoundDevice
import com.wiiprobe.bt.HostAddressProvider
import com.wiiprobe.bt.HostAddressResult
import com.wiiprobe.bt.PairingAutomator
import com.wiiprobe.bt.PairingMode
import com.wiiprobe.bt.WiiPin
import com.wiiprobe.bt.WiiRemoteSession
import com.wiiprobe.bt.WiiScanner
import com.wiiprobe.input.HidInputMonitor
import com.wiiprobe.log.CrashLog
import com.wiiprobe.log.LogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Which Bluetooth permissions the app still needs. */
data class PermissionState(
    val missing: List<String> = emptyList(),
    val bluetoothOn: Boolean = false,
) {
    val ready: Boolean get() = missing.isEmpty() && bluetoothOn
}

class WiiProbeViewModel(app: Application) : AndroidViewModel(app) {

    private val context: Context get() = getApplication()

    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private val hostAddresses = HostAddressProvider(context)
    private val probe = CapabilityProbe(context, adapter)

    val scanner = WiiScanner(context, adapter)
    val session = WiiRemoteSession(viewModelScope)
    val hidInput = HidInputMonitor()

    private val pairing = PairingAutomator(context) { device ->
        viewModelScope.launch {
            LogStore.info(TAG, "The pair finished, so the app now opens a data channel.")
            session.connect(device)
            hidInput.refresh()
        }
    }
    val pairingState get() = pairing.state

    private val _permissions = MutableStateFlow(PermissionState())
    val permissions: StateFlow<PermissionState> = _permissions.asStateFlow()

    private val _hostAddress = MutableStateFlow<HostAddressResult?>(null)
    val hostAddress: StateFlow<HostAddressResult?> = _hostAddress.asStateFlow()

    private val _mode = MutableStateFlow(PairingMode.SYNC_BUTTON)
    val mode: StateFlow<PairingMode> = _mode.asStateFlow()

    private val _selected = MutableStateFlow<String?>(null)
    val selected: StateFlow<String?> = _selected.asStateFlow()

    private val _findings = MutableStateFlow<List<Finding>>(emptyList())
    val findings: StateFlow<List<Finding>> = _findings.asStateFlow()

    private val _forgetFirst = MutableStateFlow(true)
    val forgetFirst: StateFlow<Boolean> = _forgetFirst.asStateFlow()

    private val _hidHostResult = MutableStateFlow<String?>(null)
    val hidHostResult: StateFlow<String?> = _hidHostResult.asStateFlow()

    private val _lastCrash = MutableStateFlow<String?>(null)
    val lastCrash: StateFlow<String?> = _lastCrash.asStateFlow()

    fun clearCrash() {
        CrashLog.clear(context)
        _lastCrash.value = null
    }

    init {
        LogStore.info(TAG, "Wii Remote Probe started.")
        LogStore.info(
            TAG,
            "Phone: ${Build.MANUFACTURER} ${Build.MODEL}. Android ${Build.VERSION.RELEASE} " +
                "(API ${Build.VERSION.SDK_INT}). This app targets API " +
                "${context.applicationInfo.targetSdkVersion}.",
        )
        _lastCrash.value = CrashLog.reportIfAny(context)
        if (adapter == null) LogStore.fail(TAG, "This phone reports no Bluetooth adapter.")
        refreshPermissions()
        refreshHostAddress()
        runDiagnostics()
        hidInput.refresh()
        hidInput.startWatching(context)
    }

    // ---- permissions -----------------------------------------------------

    /**
     * The permissions to ask the user for.
     *
     * Two things decide the list: the Android version of the phone, and the
     * API level this build of the app targets.
     *
     *  - Android 12 or later: BLUETOOTH_SCAN and BLUETOOTH_CONNECT are
     *    runtime permissions and the app must ask for both, whatever API it
     *    targets. An app that targets API 30 or lower gets them written into
     *    its manifest by a split-permission rule, which is not the same as
     *    being granted them.
     *  - Android 11 or earlier, or any phone where the app targets API 30 or
     *    lower: a classic scan also needs a location permission.
     */
    fun requiredPermissions(): Array<String> {
        val target = context.applicationInfo.targetSdkVersion
        val wanted = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= 31) {
            // These two exist on this phone, so the app must ask for them,
            // whatever API it targets. A split-permission rule puts them in
            // the manifest of an app that targets API 30 or lower, but it
            // does not grant them.
            wanted += Manifest.permission.BLUETOOTH_SCAN
            wanted += Manifest.permission.BLUETOOTH_CONNECT
        }

        if (Build.VERSION.SDK_INT <= 30 || target < 31) {
            // A classic scan needs a location permission on Android 11 and
            // earlier, and on any phone when the app targets API 30 or lower.
            wanted += Manifest.permission.ACCESS_FINE_LOCATION
        }

        return wanted.toTypedArray()
    }

    /**
     * A permission the app does not need on a modern phone, but which some
     * phones still want before they hand back any scan result. The Devices
     * screen offers it only when a scan has found nothing.
     */
    fun fallbackPermissions(): Array<String> = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    /**
     * The version of this build, shown in the title bar. It is the only sure
     * way to tell which APK is on the phone.
     */
    fun appVersion(): String = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "v${info.versionName}"
    } catch (t: Throwable) {
        "version unknown"
    }

    /** Opens the system Location screen, so the user can switch Location on. */
    fun openLocationSettings() {
        try {
            val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (t: Throwable) {
            LogStore.fail(TAG, "Could not open the Location settings", t)
        }
    }

    fun refreshPermissions() {
        scanner.refreshReport()
        val missing = requiredPermissions().filter {
            context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        val on = try {
            adapter?.isEnabled == true
        } catch (t: Throwable) {
            LogStore.warn(TAG, "isEnabled() was refused: ${LogStore.describe(t)}")
            false
        }
        _permissions.value = PermissionState(missing, on)
        if (missing.isEmpty()) {
            LogStore.good(TAG, "Every permission the app needs is granted.")
        } else {
            LogStore.warn(TAG, "Missing permission(s): ${missing.joinToString()}.")
        }
        if (!on) LogStore.warn(TAG, "Bluetooth is off.")
    }

    // ---- scanning --------------------------------------------------------

    fun startScan() {
        refreshPermissions()
        if (!_permissions.value.ready) {
            LogStore.fail(TAG, "The app cannot scan: permissions or Bluetooth are not ready.")
            return
        }
        scanner.start()
    }

    fun stopScan() = scanner.stop()

    fun select(device: FoundDevice) {
        _selected.value = device.address
        LogStore.info(TAG, "Chose ${device.address} \"${device.label}\".")
        showPinFor(device.address)
    }

    // ---- pairing and connecting -----------------------------------------

    fun setMode(mode: PairingMode) {
        _mode.value = mode
        LogStore.info(TAG, "Pairing mode: ${mode.label}.")
        _selected.value?.let { showPinFor(it) }
    }

    fun setForgetFirst(value: Boolean) {
        _forgetFirst.value = value
    }

    /** The PIN the app would use now, as hex, or null if it cannot work one out. */
    fun currentPinHex(): String? {
        val address = _selected.value?.let { WiiPin.parseAddress(it) } ?: return null
        val pin = WiiPin.pinBytes(_mode.value, address, _hostAddress.value?.address) ?: return null
        return WiiPin.pinAsHex(pin)
    }

    private fun showPinFor(address: String) {
        val pin = currentPinHex()
        if (pin == null) {
            LogStore.warn(
                TAG,
                "The app cannot work out a PIN for $address in ${_mode.value.label} mode yet.",
            )
        } else {
            LogStore.info(TAG, "The PIN for $address in ${_mode.value.label} mode is $pin.")
        }
    }

    fun pairAndConnect() {
        val device = selectedDevice() ?: return
        pairing.start(device, _mode.value, _hostAddress.value?.address, _forgetFirst.value)
    }

    /**
     * Removes the bond first, then opens a channel with no pairing at all.
     *
     * This is the route a desktop Wii Remote library uses. A Wii Remote in
     * 1+2 mode accepts a plain L2CAP connection and needs no link key. It
     * also keeps Android's own HID host out of the way: that host grabs any
     * bonded HID device by itself and then holds PSM 0x11 and 0x13, which are
     * the channels this app needs.
     */
    @SuppressLint("MissingPermission")
    fun forgetThenConnectDirectly() {
        val device = selectedDevice() ?: return
        viewModelScope.launch {
            val bonded = try {
                device.bondState != BluetoothDevice.BOND_NONE
            } catch (t: Throwable) {
                false
            }
            if (bonded) {
                LogStore.info(
                    TAG,
                    "Removing the pair first, so Android's HID host lets go of the remote.",
                )
                pairing.removeBond(device)
                delay(2500)
            }
            LogStore.info(
                TAG,
                "Press 1 and 2 on the remote now if the lights are not blinking. An unbonded " +
                    "remote answers a channel only while it is in pairing mode.",
            )
            // Opening a channel can make the stack ask for a PIN by itself.
            // Have the answer ready, or Android shows its own PIN box.
            pairing.arm(device, _mode.value, _hostAddress.value?.address)
            session.connect(device)
            hidInput.refresh()
        }
    }

    /** Skips pairing and goes straight to the data channel. */
    fun connectOnly() {
        val device = selectedDevice() ?: return
        viewModelScope.launch {
            pairing.arm(device, _mode.value, _hostAddress.value?.address)
            session.connect(device)
            hidInput.refresh()
        }
    }

    fun forget() {
        val device = selectedDevice() ?: return
        pairing.removeBond(device)
    }

    fun disconnect() {
        session.disconnect()
        LogStore.info(TAG, "The user closed the link.")
    }

    fun tryHidHost() {
        val device = selectedDevice() ?: return
        viewModelScope.launch {
            _hidHostResult.value = "Asking the system HID host ..."
            _hidHostResult.value = probe.tryHidHostConnect(device)
            hidInput.refresh()
        }
    }

    private fun selectedDevice(): BluetoothDevice? {
        val address = _selected.value
        if (address == null) {
            LogStore.warn(TAG, "Choose a device first.")
            return null
        }
        val a = adapter
        if (a == null) {
            LogStore.fail(TAG, "No Bluetooth adapter.")
            return null
        }
        return try {
            a.getRemoteDevice(address)
        } catch (t: Throwable) {
            LogStore.fail(TAG, "getRemoteDevice(\"$address\") threw", t)
            null
        }
    }

    // ---- the phone's own address ----------------------------------------

    fun refreshHostAddress() {
        viewModelScope.launch(Dispatchers.IO) {
            _hostAddress.value = hostAddresses.read(adapter)
        }
    }

    fun saveHostAddress(text: String): Boolean {
        val ok = hostAddresses.saveManualAddress(text)
        if (ok) refreshHostAddress()
        return ok
    }


    fun clearHostAddress() {
        hostAddresses.clearManualAddress()
        refreshHostAddress()
    }

    // ---- diagnostics -----------------------------------------------------

    fun runDiagnostics() {
        viewModelScope.launch(Dispatchers.IO) { _findings.value = probe.run() }
    }

    fun exportLog(): String = LogStore.export(
        "Wii Remote Probe log\n" +
            "Phone: ${Build.MANUFACTURER} ${Build.MODEL}\n" +
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), build ${Build.DISPLAY}\n" +
            "App target API: ${context.applicationInfo.targetSdkVersion}\n" +
            "Phone Bluetooth address: ${_hostAddress.value?.formatted ?: "unknown"} " +
            "(from ${_hostAddress.value?.source ?: "nothing"})",
    )

    override fun onCleared() {
        hidInput.stopWatching(context)
        session.disconnect()
        scanner.release()
        pairing.release()
        super.onCleared()
    }

    private companion object {
        const val TAG = "App"
    }
}
