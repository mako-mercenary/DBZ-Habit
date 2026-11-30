package com.wiiprobe.ui

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wiiprobe.WiiProbeViewModel
import com.wiiprobe.bt.AttemptResult
import com.wiiprobe.bt.Finding
import com.wiiprobe.bt.FoundDevice
import com.wiiprobe.bt.LinkStage
import com.wiiprobe.bt.PairingMode
import com.wiiprobe.bt.Verdict
import com.wiiprobe.log.LogEntry
import com.wiiprobe.log.LogExport
import com.wiiprobe.log.LogLevel
import com.wiiprobe.log.LogStore
import com.wiiprobe.protocol.WiiProtocol

private enum class Screen(val title: String) {
    DEVICES("Devices"),
    PAIR("Pair"),
    BUTTONS("Buttons"),
    MOTION("Motion"),
    CHECKS("Checks"),
    LOG("Log"),
}

@Composable
fun WiiProbeApp(vm: WiiProbeViewModel) {
    var screen by remember { mutableStateOf(Screen.DEVICES) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize()) {
            Header(vm)
            TabBar(screen) { screen = it }
            Box(Modifier.weight(1f)) {
                when (screen) {
                    Screen.DEVICES -> DevicesScreen(vm)
                    Screen.PAIR -> PairScreen(vm)
                    Screen.BUTTONS -> ButtonsScreen(vm)
                    Screen.MOTION -> MotionScreen(vm)
                    Screen.CHECKS -> ChecksScreen(vm)
                    Screen.LOG -> LogScreen(vm)
                }
            }
        }
    }
}

@Composable
private fun Header(vm: WiiProbeViewModel) {
    val link by vm.session.state.collectAsStateWithLifecycle()
    val stageColor = when (link.stage) {
        LinkStage.OPEN -> StatusColors.good
        LinkStage.OPENING -> StatusColors.warn
        LinkStage.FAILED -> StatusColors.fail
        else -> StatusColors.trace
    }
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text("Wii Remote Probe", style = MaterialTheme.typography.titleLarge)
            Text(
                vm.appVersion(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = link.stage.name,
            style = MaterialTheme.typography.labelLarge,
            color = stageColor,
        )
    }
}

@Composable
private fun TabBar(current: Screen, onPick: (Screen) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Screen.entries.forEach { screen ->
            val chosen = screen == current
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .background(
                        if (chosen) MaterialTheme.colorScheme.primary else Color(0x14FFFFFF),
                        RoundedCornerShape(16.dp),
                    )
                    .clickable { onPick(screen) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = screen.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (chosen) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }
    }
}

// =========================================================================
// Devices
// =========================================================================

@Composable
private fun DevicesScreen(vm: WiiProbeViewModel) {
    val context = LocalContext.current
    val crash by vm.lastCrash.collectAsStateWithLifecycle()
    val permissions by vm.permissions.collectAsStateWithLifecycle()
    val devices by vm.scanner.devices.collectAsStateWithLifecycle()
    val scanning by vm.scanner.scanning.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val scan by vm.scanner.report.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { vm.refreshPermissions() }

    val bluetoothLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { vm.refreshPermissions() }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { vm.refreshPermissions() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // A diagnostic app that dies without a word is worse than useless.
        crash?.let { text ->
            Section("The app crashed the last time it ran") {
                Note(
                    "The stack trace is below. Send it, and the fault can be found instead of " +
                        "guessed at.",
                )
                Mono(text.take(1600), StatusColors.fail)
                Row(Modifier.padding(top = 6.dp)) {
                    Button(onClick = { LogExport.share(context, text) }) { Text("Send the crash") }
                    Spacer(Modifier.padding(horizontal = 4.dp))
                    OutlinedButton(onClick = { vm.clearCrash() }) { Text("Clear") }
                }
            }
        }

        if (!permissions.ready) {
            Section("Before you start") {
                if (permissions.missing.isNotEmpty()) {
                    KeyValue(
                        "Missing",
                        permissions.missing.joinToString { it.substringAfterLast('.') },
                        StatusColors.warn,
                    )
                    Button(onClick = { permissionLauncher.launch(vm.requiredPermissions()) }) {
                        Text("Give the app its permissions")
                    }
                }
                if (!permissions.bluetoothOn) {
                    KeyValue("Bluetooth", "off", StatusColors.warn)
                    Button(onClick = {
                        bluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                    }) { Text("Turn Bluetooth on") }
                }
            }
        }

        Section("Scan") {
            Note(
                "Put the remote in pairing mode first, then scan. The four lights blink for " +
                    "about 20 seconds, and the remote answers a scan only while they blink. " +
                    "One Android scan lasts about 12 seconds, so the app runs up to " +
                    "${com.wiiprobe.bt.WiiScanner.MAX_PASSES} in a row to cover the whole window.",
            )
            Row {
                Button(
                    onClick = { if (scanning) vm.stopScan() else vm.startScan() },
                    enabled = permissions.ready,
                ) { Text(if (scanning) "Stop the scan" else "Scan") }
                Spacer(Modifier.padding(horizontal = 4.dp))
                OutlinedButton(onClick = { vm.scanner.loadBonded() }) { Text("Show paired") }
            }
            // The whole diagnosis in one line, directly under the button.
            Spacer(Modifier.height(10.dp))
            val summary = com.wiiprobe.bt.WiiScanner.summaryOf(scan, devices)
            Text(
                text = summary,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    scan.running -> StatusColors.warn
                    scan.passes == 0 -> StatusColors.trace
                    scan.foundBroadcasts == 0 -> StatusColors.fail
                    devices.any { it.likelyWiiRemote && it.fromScan } -> StatusColors.good
                    else -> StatusColors.warn
                },
            )
        }

        // A scan that finds nothing looks the same as a scan Android never
        // allowed to run. This block tells the two apart.
        Section("Scan report") {
            KeyValue(
                "Nearby devices",
                if (scan.scanPermission) "granted" else "DENIED",
                if (scan.scanPermission) StatusColors.good else StatusColors.fail,
            )
            KeyValue(
                "neverForLocation",
                if (scan.neverForLocation) "yes, Location is not needed" else "no",
                if (scan.neverForLocation) StatusColors.good else StatusColors.warn,
            )
            KeyValue(
                "Location switch",
                if (scan.locationServicesOn) "on" else "OFF",
                if (scan.locationServicesOn) StatusColors.good else StatusColors.warn,
            )
            KeyValue(
                "Location permission",
                if (scan.locationPermission) "granted" else "not granted",
            )
            KeyValue("Last startDiscovery", scan.startResult)
            KeyValue("Scan passes", "${scan.passes} of ${com.wiiprobe.bt.WiiScanner.MAX_PASSES}")
            KeyValue(
                "Devices that answered",
                "${scan.foundBroadcasts} report(s), ${scan.newAddresses} new address(es)",
                if (scan.foundBroadcasts > 0) StatusColors.good else StatusColors.warn,
            )

            scan.blocker?.let {
                Note(it)
            }

            if (scan.passes > 0 && scan.foundBroadcasts == 0) {
                Note(
                    "Not one device answered the scan, not even headphones or another phone. " +
                        "That points at the scan itself, not at the remote. Try the two " +
                        "buttons below, then scan again.",
                )
            }

            Row(Modifier.padding(top = 6.dp)) {
                if (!scan.locationServicesOn) {
                    OutlinedButton(onClick = { vm.openLocationSettings() }) { Text("Location settings") }
                    Spacer(Modifier.padding(horizontal = 4.dp))
                }
                if (!scan.locationPermission) {
                    OutlinedButton(onClick = { locationLauncher.launch(vm.fallbackPermissions()) }) {
                        Text("Also grant location")
                    }
                }
            }
        }

        Section("Devices (${devices.size})") {
            if (devices.isEmpty()) {
                Note("Nothing found yet.")
            } else if (devices.none { it.fromScan }) {
                Note(
                    "Every device below is one this phone already knows. None of them " +
                        "answered the scan.",
                )
            }
            devices.sortedByDescending { it.likelyWiiRemote }.forEach { device ->
                DeviceRow(device, device.address == selected) { vm.select(device) }
                Line()
            }
        }

        Section("What the app looks for") {
            Note(
                "An original Wii Remote reports the name \"Nintendo RVL-CNT-01\" and the class " +
                    "of device 0x002504, which means peripheral, gamepad. A Wii Remote Plus " +
                    "reports \"Nintendo RVL-CNT-01-TR\". The app also checks the first three " +
                    "bytes of the address against the blocks that Nintendo owns.",
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun DeviceRow(device: FoundDevice, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .background(if (selected) Color(0x1A7FD1FF) else Color.Transparent)
            .padding(vertical = 8.dp, horizontal = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = device.label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (device.likelyWiiRemote) StatusColors.good else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.weight(1f))
            val marks = buildList {
                if (device.fromScan) add("seen in scan")
                if (device.bonded) add("paired")
            }
            if (marks.isNotEmpty()) {
                Text(
                    marks.joinToString(", "),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (device.fromScan) StatusColors.good else StatusColors.warn,
                )
            }
        }
        Mono(
            "${device.address}  class=0x%06X  rssi=%s".format(
                device.deviceClass,
                device.rssi?.let { "$it dBm" } ?: "-",
            ),
        )
        Note(device.whyWiiRemote)
    }
}

// =========================================================================
// Pair
// =========================================================================

@Composable
private fun PairScreen(vm: WiiProbeViewModel) {
    val selected by vm.selected.collectAsStateWithLifecycle()
    val mode by vm.mode.collectAsStateWithLifecycle()
    val host by vm.hostAddress.collectAsStateWithLifecycle()
    val pairing by vm.pairingState.collectAsStateWithLifecycle()
    val forgetFirst by vm.forgetFirst.collectAsStateWithLifecycle()
    val link by vm.session.state.collectAsStateWithLifecycle()
    val hidHost by vm.hidHostResult.collectAsStateWithLifecycle()
    var typed by remember { mutableStateOf(host?.formatted ?: "") }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Section("Chosen remote") {
            if (selected == null) {
                Note("No device chosen. Go to the Devices screen and tap one.")
            } else {
                Mono(selected!!)
            }
        }

        Section("Pairing mode") {
            PairingMode.entries.forEach { option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { vm.setMode(option) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .padding(end = 10.dp)
                            .background(
                                if (option == mode) MaterialTheme.colorScheme.primary else Color(0x22FFFFFF),
                                RoundedCornerShape(9.dp),
                            )
                            .height(18.dp)
                            .padding(horizontal = 9.dp),
                    ) {}
                    Column {
                        Text(option.label, style = MaterialTheme.typography.bodyLarge)
                        Note(option.hint)
                    }
                }
            }
        }

        Section("This phone's Bluetooth address") {
            KeyValue("In use", host?.formatted ?: "unknown", if (host?.address == null) StatusColors.fail else StatusColors.good)
            KeyValue("Source", host?.source ?: "none")
            Note(
                "The SYNC-button mode needs this address, because the PIN is built from it. " +
                    "Android hides the real address from apps, so you may have to type it. " +
                    "On a Samsung phone, read it under Settings > About phone > Status " +
                    "information > Bluetooth address.",
            )
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text("Type the address, for example 11:22:33:AA:BB:CC") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            )
            Row {
                Button(onClick = { if (vm.saveHostAddress(typed)) typed = typed.uppercase() }) {
                    Text("Save")
                }
                Spacer(Modifier.padding(horizontal = 4.dp))
                OutlinedButton(onClick = { vm.clearHostAddress(); typed = "" }) { Text("Clear") }
                Spacer(Modifier.padding(horizontal = 4.dp))
                OutlinedButton(onClick = { vm.refreshHostAddress() }) { Text("Read again") }
            }
        }

        Section("The PIN the app will use") {
            val pin = vm.currentPinHex()
            if (pin == null) {
                Note(
                    "The app cannot build a PIN yet. Choose a remote, and for the SYNC-button " +
                        "mode give the phone's address as well.",
                )
            } else {
                Mono(pin, StatusColors.good)
                val source = if (mode == PairingMode.SYNC_BUTTON) "this phone" else "the remote"
                Note(
                    "These are six raw bytes: the Bluetooth address of $source with its bytes " +
                        "in reverse order. They are not characters that a keypad can type, " +
                        "which is why the Android Bluetooth settings screen cannot pair a Wii " +
                        "Remote. The app sends them with BluetoothDevice.setPin().",
                )
            }
        }

        Section("Pair and connect") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = forgetFirst, onCheckedChange = { vm.setForgetFirst(it) })
                Column(Modifier.padding(start = 8.dp)) {
                    Text("Forget the remote first", style = MaterialTheme.typography.bodyMedium)
                    Note(
                        "A Wii Remote throws its link key away often. When the phone keeps an " +
                            "old key and the remote does not, no pair can work until the phone " +
                            "forgets it too.",
                    )
                }
            }
            val canPair = selected != null &&
                (mode == PairingMode.ONE_TWO || host?.address != null)
            if (selected != null && !canPair) {
                Note(
                    "The SYNC-button mode cannot start without this phone's Bluetooth address. " +
                        "Type it above, or change the mode to buttons 1 + 2.",
                )
            }
            Row(Modifier.padding(top = 8.dp)) {
                Button(onClick = { vm.pairAndConnect() }, enabled = canPair) {
                    Text("Pair, then connect")
                }
                Spacer(Modifier.padding(horizontal = 4.dp))
                OutlinedButton(onClick = { vm.connectOnly() }, enabled = selected != null) {
                    Text("Connect only")
                }
            }
            Row(Modifier.padding(top = 6.dp)) {
                OutlinedButton(onClick = { vm.forget() }, enabled = selected != null) { Text("Forget") }
                Spacer(Modifier.padding(horizontal = 4.dp))
                OutlinedButton(onClick = { vm.disconnect() }) { Text("Close the link") }
            }
            Spacer(Modifier.height(8.dp))
            KeyValue("Bond state", pairing.bondState)
            KeyValue("Last request", pairing.lastVariant ?: "none yet")
            KeyValue("PIN sent", if (pairing.pinApplied) "yes" else "no",
                if (pairing.pinApplied) StatusColors.good else StatusColors.trace)
            if (pairing.message.isNotEmpty()) Note(pairing.message)
            KeyValue("Data link", link.stage.name)
            link.failureReason?.let { Note(it) }

            if (pairing.bondState == "BONDED" && link.stage == LinkStage.FAILED) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "The pair worked. This is the known wall.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusColors.good,
                )
                Note(
                    "The phone computed the six PIN bytes and the remote accepted them. What " +
                        "Android refused is the second step: a classic L2CAP channel to the " +
                        "remote, which is the only way to reach the motion data. You did " +
                        "nothing wrong. Two things are worth trying now:",
                )
                Note(
                    "1. Install the legacy APK. It holds the same code but targets API 27, and " +
                        "the Android runtime lets an app of that age reach hidden parts of the " +
                        "Bluetooth classes that this build cannot. It installs beside this one.",
                )
                Note(
                    "2. Open the Buttons screen and look at the bottom section. The remote is " +
                        "paired now, so Android's own HID host may take it. Press a button on " +
                        "the remote and watch for an event. That route gives buttons but never " +
                        "motion, and it works only if this phone's kernel knows a Wii Remote.",
                )
                Note("The Checks screen lists each channel attempt with the exact refusal.")
            }
        }

        Section("Direct route: no pairing at all") {
            Note(
                "This is how a desktop Wii Remote program works, and it may be the only route " +
                    "that reaches the motion data on a phone.",
            )
            Note(
                "A paired Wii Remote is a problem, not a help. Android connects any paired HID " +
                    "device to its own HID host by itself. You can see that in the phone's " +
                    "Bluetooth settings, where the remote reads \"Connected\". That host then " +
                    "holds PSM 0x11 and 0x13, which are the two channels this app needs, so a " +
                    "direct attempt is refused while the remote stays paired. The lights keep " +
                    "blinking because nothing ever tells the remote which player it is.",
            )
            Note(
                "A remote in 1+2 mode accepts a channel with no pairing and no PIN. So this " +
                    "button removes the pair first, then opens a channel straight away. Press " +
                    "1 and 2 so the lights blink, then tap it.",
            )
            Button(onClick = { vm.forgetThenConnectDirectly() }, enabled = selected != null) {
                Text("Forget, then connect directly")
            }
        }

        Section("The privileged route, for the record") {
            Note(
                "Android keeps its own HID host in BluetoothHidHost. That class is a system " +
                    "API and its connect() method needs BLUETOOTH_PRIVILEGED, which the system " +
                    "gives only to apps that are part of the firmware. The button below asks " +
                    "anyway and writes the exact refusal in the log, so the limit is a measured " +
                    "fact and not a guess.",
            )
            Button(onClick = { vm.tryHidHost() }, enabled = selected != null) {
                Text("Ask the system HID host to connect")
            }
            hidHost?.let { Mono(it, StatusColors.warn) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// =========================================================================
// Buttons
// =========================================================================

@Composable
private fun ButtonsScreen(vm: WiiProbeViewModel) {
    val link by vm.session.state.collectAsStateWithLifecycle()
    val inputDevices by vm.hidInput.devices.collectAsStateWithLifecycle()
    val inputEvents by vm.hidInput.events.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Section("Link") {
            KeyValue("State", link.stage.name)
            KeyValue("Transport", link.strategy ?: "none")
            KeyValue("Control channel", if (link.hasControlChannel) "open" else "closed")
            KeyValue("Packets", link.packets.toString())
            KeyValue("Reports a second", link.reportsPerSecond.toString())
            KeyValue("Last report", link.lastReportId?.let { "0x%02X".format(it) } ?: "none")
            link.status?.let {
                KeyValue("Battery", "${it.batteryPercent}% (raw 0x%02X)".format(it.batteryRaw))
                KeyValue("Extension", if (it.extensionConnected) "yes" else "no")
            }
        }

        Section("Buttons from the remote") {
            if (link.stage != LinkStage.OPEN) {
                Note(
                    "No link is open, so there is nothing to show. This screen fills only with " +
                        "bytes that arrive from the remote.",
                )
            } else if (link.packets == 0L) {
                Note("The link is open, but no packet has arrived yet.")
            }
            WiiProtocol.BUTTON_NAMES.chunked(4).forEach { row ->
                Row(Modifier.padding(vertical = 2.dp)) {
                    row.forEach { (name, mask) ->
                        ButtonLamp(name, (link.buttons and mask) != 0)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Mono("buttons = 0x%04X".format(link.buttons))
            Mono("pressed: " + if (link.pressed.isEmpty()) "none" else link.pressed.joinToString(" "))
        }

        Section("Last packet") {
            Mono(link.lastPacketHex ?: "nothing yet")
            Note(
                "The first byte is the HIDP header 0xA1. The second is the report number. " +
                    "Report 0x31 is two button bytes and three accelerometer bytes.",
            )
        }

        Section("Lights and motor") {
            Note("These commands go to the remote, so they prove the link works in both directions.")
            Row {
                (1..4).forEach { n ->
                    OutlinedButton(
                        onClick = { vm.session.setLeds(1 shl (n - 1)) },
                        enabled = link.stage == LinkStage.OPEN,
                        modifier = Modifier.padding(end = 4.dp),
                    ) { Text("$n") }
                }
            }
            Row(Modifier.padding(top = 6.dp)) {
                OutlinedButton(
                    onClick = { vm.session.setRumble(!link.rumble) },
                    enabled = link.stage == LinkStage.OPEN,
                ) { Text(if (link.rumble) "Motor off" else "Motor on") }
                Spacer(Modifier.padding(horizontal = 4.dp))
                OutlinedButton(
                    onClick = { vm.session.requestStatus() },
                    enabled = link.stage == LinkStage.OPEN,
                ) { Text("Ask for status") }
            }
        }

        Section("The other route: the system input path") {
            Note(
                "If Android pairs the remote and its own HID host takes charge of it, the " +
                    "remote becomes an input device and its buttons arrive as normal key " +
                    "events. That needs the kernel driver hid-wiimote, which most phone " +
                    "kernels leave out. Everything below is a real event.",
            )
            Row {
                OutlinedButton(onClick = { vm.hidInput.refresh() }) { Text("Read the device list") }
                Spacer(Modifier.padding(horizontal = 4.dp))
                OutlinedButton(onClick = { vm.hidInput.clearEvents() }) { Text("Clear events") }
            }
            Spacer(Modifier.height(6.dp))
            val controllers = inputDevices.filter { it.looksLikeWiiRemote }
            if (controllers.isEmpty()) {
                Note("No Nintendo input device. The system HID host has not taken a remote.")
            } else {
                controllers.forEach {
                    Mono("id=${it.id} \"${it.name}\" vendor=0x%04X sources=${it.sources}".format(it.vendorId))
                    it.axes.forEach { axis -> Mono("    axis $axis", StatusColors.trace) }
                }
            }
            Spacer(Modifier.height(6.dp))
            if (inputEvents.isEmpty()) {
                Note("No key or motion event has arrived from a controller.")
            } else {
                inputEvents.takeLast(12).reversed().forEach { Mono(it.text) }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// =========================================================================
// Motion
// =========================================================================

@Composable
private fun MotionScreen(vm: WiiProbeViewModel) {
    val link by vm.session.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Section("The sensor bar has nothing to do with this screen") {
            Note(
                "The Wii Remote holds a three-axis accelerometer inside it. Tilt, shake and " +
                    "swing all come from that chip, and it needs nothing outside the remote. " +
                    "This screen reads it directly, through report 0x31.",
            )
            Note(
                "The sensor bar is not a sensor. It is two small groups of infrared lights and " +
                    "nothing else. The camera in the NOSE of the remote looks at those lights " +
                    "and works out where the remote is aimed. So the bar gives POINTING, the " +
                    "cursor on the screen. It gives no motion at all. Two candles do the same " +
                    "job, which is a well-known party trick.",
            )
            Note(
                "So: tilt the remote now, with no bar anywhere near it, and the numbers below " +
                    "must change. If they do not, the fault is in the link or the report mode, " +
                    "not in missing hardware. This app does not read the camera yet, so it " +
                    "cannot do pointing.",
            )
        }

        Section("Accelerometer") {
            if (link.stage != LinkStage.OPEN) {
                Note(
                    "No link is open. Motion needs the app's own data channel to the remote; " +
                        "Android does not pass accelerometer data of a Wii Remote to an app " +
                        "through the normal input system.",
                )
            }
            val raw = link.accelRaw
            val g = link.accelG
            if (raw == null || g == null) {
                Note("No accelerometer bytes have arrived yet.")
            } else {
                listOf("X" to 0, "Y" to 1, "Z" to 2).forEach { (name, i) ->
                    KeyValue(
                        "$name axis",
                        "raw %4d    %+.3f g".format(raw[i], g[i]),
                    )
                    SignedBar(g[i], StatusColors.pressed)
                    Spacer(Modifier.height(6.dp))
                }
                val total = kotlin.math.sqrt((g[0] * g[0] + g[1] * g[1] + g[2] * g[2]).toDouble())
                KeyValue("Total force", "%.3f g".format(total))
                Note(
                    "A remote at rest on a table reads about 1.0 g in total, almost all of it " +
                        "on one axis.",
                )
            }
        }

        Section("Calibration") {
            KeyValue(
                "Source",
                if (link.calibration.fromDevice) "the remote's own EEPROM" else "not read yet",
                if (link.calibration.fromDevice) StatusColors.good else StatusColors.warn,
            )
            Mono("zero    " + link.calibration.zero.joinToString(", "))
            Mono("one g   " + link.calibration.gravity.joinToString(", "))
            Note(
                "The remote keeps two reference points in its memory at offset 0x16: the " +
                    "reading of each axis at rest, and the reading under one g. The app reads " +
                    "that block with report 0x17. Until the read answers, the numbers above are " +
                    "a rough guess and the g values are only approximate.",
            )
            OutlinedButton(
                onClick = { vm.session.requestCalibration() },
                enabled = link.stage == LinkStage.OPEN,
            ) { Text("Read the calibration again") }
        }

        Section("Report mode") {
            Note(
                "Mode 0x31 sends buttons and the accelerometer. Mode 0x30 sends buttons only, " +
                    "and the remote then sends a packet only when a button changes.",
            )
            Row {
                OutlinedButton(
                    onClick = { vm.session.setReportMode(WiiProtocol.MODE_BUTTONS_ACCEL, true) },
                    enabled = link.stage == LinkStage.OPEN,
                ) { Text("0x31 buttons + motion") }
                Spacer(Modifier.padding(horizontal = 4.dp))
                OutlinedButton(
                    onClick = { vm.session.setReportMode(WiiProtocol.MODE_BUTTONS, false) },
                    enabled = link.stage == LinkStage.OPEN,
                ) { Text("0x30 buttons only") }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

// =========================================================================
// Checks
// =========================================================================

@Composable
private fun ChecksScreen(vm: WiiProbeViewModel) {
    val findings by vm.findings.collectAsStateWithLifecycle()
    val link by vm.session.state.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Section("What this phone allows") {
            Button(onClick = { vm.runDiagnostics() }) { Text("Run the checks again") }
            Spacer(Modifier.height(8.dp))
            findings.forEach { FindingRow(it); Line() }
        }

        Section("Channel attempts (${link.attempts.size})") {
            if (link.attempts.isEmpty()) {
                Note("No attempt yet. Use \"Connect only\" or \"Pair, then connect\".")
            }
            link.attempts.forEach { AttemptRow(it); Line() }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FindingRow(finding: Finding) {
    val color = when (finding.verdict) {
        Verdict.YES -> StatusColors.good
        Verdict.NO -> StatusColors.fail
        Verdict.UNKNOWN -> StatusColors.warn
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row {
            Text(
                text = finding.verdict.name,
                style = MaterialTheme.typography.labelLarge,
                color = color,
                modifier = Modifier.padding(end = 8.dp),
            )
            Text(finding.title, style = MaterialTheme.typography.bodyMedium)
        }
        Note(finding.detail)
    }
}

@Composable
private fun AttemptRow(attempt: AttemptResult) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row {
            Text(
                text = if (attempt.opened) "OPEN" else "FAIL",
                style = MaterialTheme.typography.labelLarge,
                color = if (attempt.opened) StatusColors.good else StatusColors.fail,
                modifier = Modifier.padding(end = 8.dp),
            )
            Text(
                "${attempt.strategy} @ PSM 0x%02X".format(attempt.psm),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Note(attempt.detail)
    }
}

// =========================================================================
// Log
// =========================================================================

@Composable
private fun LogScreen(vm: WiiProbeViewModel) {
    val context = LocalContext.current
    val entries by LogStore.entries.collectAsStateWithLifecycle()
    var saved by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            OutlinedButton(onClick = { LogStore.clear(); saved = null }) { Text("Clear") }
            Spacer(Modifier.padding(horizontal = 4.dp))
            OutlinedButton(onClick = { LogExport.share(context, vm.exportLog()) }) { Text("Send") }
            Spacer(Modifier.padding(horizontal = 4.dp))
            OutlinedButton(onClick = { saved = LogExport.save(context, vm.exportLog()) }) {
                Text("Save")
            }
        }
        saved?.let {
            Text(
                "Saved as Downloads/$it",
                style = MaterialTheme.typography.bodySmall,
                color = StatusColors.good,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            items(entries.reversed(), key = { it.seq }) { entry -> LogRow(entry) }
        }
    }
}

@Composable
private fun LogRow(entry: LogEntry) {
    var open by remember { mutableStateOf(false) }
    val color = when (entry.level) {
        LogLevel.GOOD -> StatusColors.good
        LogLevel.WARN -> StatusColors.warn
        LogLevel.FAIL -> StatusColors.fail
        LogLevel.TRACE -> StatusColors.trace
        LogLevel.INFO -> StatusColors.info
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clickable { open = !open }
            .padding(vertical = 3.dp),
    ) {
        Text(
            text = "${entry.clockTime()} [${entry.tag}] ${entry.message}",
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = color,
        )
        if (open && entry.detail != null) {
            Text(
                text = entry.detail,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = StatusColors.trace,
                modifier = Modifier.padding(start = 8.dp, top = 2.dp),
            )
        }
    }
}
