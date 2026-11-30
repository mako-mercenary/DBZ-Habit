package com.wiiprobe.bt

import android.bluetooth.BluetoothDevice
import com.wiiprobe.log.LogStore
import com.wiiprobe.protocol.AccelCalibration
import com.wiiprobe.protocol.ReadDataReport
import com.wiiprobe.protocol.StatusReport
import com.wiiprobe.protocol.WiiProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How far the app has got with one remote. */
enum class LinkStage { IDLE, OPENING, OPEN, CLOSED, FAILED }

/** Everything the screens show about the remote. All of it comes from the remote. */
data class RemoteState(
    val stage: LinkStage = LinkStage.IDLE,
    val deviceAddress: String? = null,
    val strategy: String? = null,
    val hasControlChannel: Boolean = false,
    val buttons: Int = 0,
    val accelRaw: IntArray? = null,
    val accelG: FloatArray? = null,
    val calibration: AccelCalibration = AccelCalibration.UNCALIBRATED,
    val status: StatusReport? = null,
    val lastReportId: Int? = null,
    val lastPacketHex: String? = null,
    val packets: Long = 0,
    val reportsPerSecond: Int = 0,
    val ledMask: Int = 0,
    val rumble: Boolean = false,
    val attempts: List<AttemptResult> = emptyList(),
    val failureReason: String? = null,
) {
    val pressed: List<String> get() = WiiProtocol.namesOf(buttons)

    override fun equals(other: Any?): Boolean = this === other || (
        other is RemoteState &&
            stage == other.stage && deviceAddress == other.deviceAddress &&
            strategy == other.strategy && hasControlChannel == other.hasControlChannel &&
            buttons == other.buttons &&
            (accelRaw?.contentEquals(other.accelRaw) ?: (other.accelRaw == null)) &&
            (accelG?.contentEquals(other.accelG) ?: (other.accelG == null)) &&
            calibration == other.calibration && status == other.status &&
            lastReportId == other.lastReportId && lastPacketHex == other.lastPacketHex &&
            packets == other.packets && reportsPerSecond == other.reportsPerSecond &&
            ledMask == other.ledMask && rumble == other.rumble &&
            attempts == other.attempts && failureReason == other.failureReason
        )

    override fun hashCode(): Int {
        var result = stage.hashCode()
        result = 31 * result + (deviceAddress?.hashCode() ?: 0)
        result = 31 * result + buttons
        result = 31 * result + packets.hashCode()
        result = 31 * result + (accelRaw?.contentHashCode() ?: 0)
        return result
    }
}

/**
 * Talks to one Wii Remote over an open L2CAP link.
 *
 * The order of work after the link opens:
 *  1. Light player light 1, so the user can see the app reached the remote.
 *  2. Ask for a status report, which carries the battery level.
 *  3. Read the calibration block from the remote's EEPROM at 0x16.
 *  4. Set the report mode to 0x31, which is buttons and accelerometer.
 *  5. Read packets until the link closes.
 *
 * If step 1 fails, nothing after it runs, and the app says the link failed.
 * The app shows no button state and no motion value that did not come out of
 * a packet from the remote.
 */
class WiiRemoteSession(private val scope: CoroutineScope) {

    private val _state = MutableStateFlow(RemoteState())
    val state: StateFlow<RemoteState> = _state.asStateFlow()

    private var link: WiiLink? = null
    private var opening = false
    private var readJob: Job? = null
    private var rateJob: Job? = null

    /** Opens the link and starts reading. Returns when the link is open or has failed. */
    suspend fun connect(device: BluetoothDevice) {
        // One attempt at a time. Two at once fight over the same two channels
        // and write every line of the log twice.
        if (opening) {
            LogStore.warn(TAG, "A connection attempt is already running. Ignoring this one.")
            return
        }
        opening = true
        try {
            connectInternal(device)
        } finally {
            opening = false
        }
    }

    private suspend fun connectInternal(device: BluetoothDevice) {
        disconnect()
        _state.value = RemoteState(stage = LinkStage.OPENING, deviceAddress = device.address)

        val outcome = withContext(Dispatchers.IO) { L2capTransport(device).open() }
        val opened = outcome.link
        if (opened == null) {
            _state.value = _state.value.copy(
                stage = LinkStage.FAILED,
                attempts = outcome.attempts,
                failureReason = "Android did not let the app open a classic L2CAP channel. " +
                    "See the Diagnostics screen for each attempt.",
            )
            return
        }

        link = opened
        _state.value = _state.value.copy(
            stage = LinkStage.OPEN,
            strategy = opened.strategy,
            hasControlChannel = opened.hasControlChannel,
            attempts = outcome.attempts,
        )

        startReading(opened)
        startRateCounter()
        initialise()
    }

    fun disconnect() {
        readJob?.let { it.cancel(); readJob = null }
        rateJob?.let { it.cancel(); rateJob = null }
        link?.close()
        link = null
        if (_state.value.stage == LinkStage.OPEN) {
            _state.value = _state.value.copy(stage = LinkStage.CLOSED)
        }
    }

    /** Sets the four player lights. [mask] holds bits 0 to 3. */
    fun setLeds(mask: Int) = sendSafely("player lights") {
        _state.value = _state.value.copy(ledMask = mask)
        WiiProtocol.setPlayerLeds(mask, _state.value.rumble)
    }

    fun setRumble(on: Boolean) = sendSafely("motor") {
        _state.value = _state.value.copy(rumble = on)
        WiiProtocol.setRumble(on)
    }

    fun requestStatus() = sendSafely("status request") {
        WiiProtocol.requestStatus(_state.value.rumble)
    }

    fun requestCalibration() = sendSafely("calibration read") {
        WiiProtocol.readMemory(
            WiiProtocol.EEPROM_CALIBRATION,
            WiiProtocol.EEPROM_CALIBRATION_SIZE,
            fromRegisters = false,
            rumble = _state.value.rumble,
        )
    }

    fun setReportMode(mode: Int, continuous: Boolean) = sendSafely("report mode 0x%02X".format(mode)) {
        WiiProtocol.setReportMode(mode, continuous, _state.value.rumble)
    }

    private fun initialise() {
        scope.launch(Dispatchers.IO) {
            setLeds(0x01)
            delay(60)
            requestStatus()
            delay(60)
            requestCalibration()
            delay(120)
            setReportMode(WiiProtocol.MODE_BUTTONS_ACCEL, continuous = true)
            LogStore.info(
                TAG,
                "Asked for report mode 0x31, buttons and accelerometer, sent all the time.",
            )
        }
    }

    private fun sendSafely(what: String, build: () -> ByteArray) {
        val active = link
        if (active == null) {
            LogStore.warn(TAG, "Cannot send the $what: no link is open.")
            return
        }
        // The report is built here, so the caller's state change is immediate,
        // but the write itself goes to a worker thread because a socket write
        // blocks.
        val report = build()
        scope.launch(Dispatchers.IO) {
            try {
                active.send(report)
            } catch (t: Throwable) {
                LogStore.fail(TAG, "Sending the $what failed", t)
                onLinkBroken(t)
            }
        }
    }

    private fun startReading(active: WiiLink) {
        readJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(64)
            LogStore.info(TAG, "Reading packets from the remote.")
            try {
                while (true) {
                    val count = active.receive(buffer)
                    if (count <= 0) {
                        LogStore.warn(TAG, "The remote closed the channel (read returned $count).")
                        break
                    }
                    handlePacket(buffer, count)
                }
                _state.value = _state.value.copy(stage = LinkStage.CLOSED)
            } catch (t: Throwable) {
                if (t is kotlinx.coroutines.CancellationException) throw t
                LogStore.fail(TAG, "The read loop stopped", t)
                onLinkBroken(t)
            }
        }
    }

    /** Counts the packets of the last second, so the UI can show a real rate. */
    private fun startRateCounter() {
        rateJob = scope.launch {
            var previous = _state.value.packets
            while (true) {
                delay(1000)
                val now = _state.value.packets
                _state.value = _state.value.copy(reportsPerSecond = (now - previous).toInt())
                if (now == previous && _state.value.stage == LinkStage.OPEN) {
                    LogStore.warn(TAG, "No packet in the last second. The remote may have switched off.")
                }
                previous = now
            }
        }
    }

    private fun handlePacket(buffer: ByteArray, count: Int) {
        // Strip the HIDP header byte, if the packet has one.
        var offset = 0
        if ((buffer[0].toInt() and 0xFF) == WiiProtocol.HIDP_DATA_INPUT) offset = 1
        if (count <= offset) return

        val reportId = buffer[offset].toInt() and 0xFF
        val payload = buffer.copyOfRange(offset + 1, count)
        val hexDump = WiiLink.hex(buffer, count)

        var next = _state.value.copy(
            lastReportId = reportId,
            lastPacketHex = hexDump,
            packets = _state.value.packets + 1,
        )

        if (WiiProtocol.reportHasButtons(reportId) && payload.size >= 2) {
            next = next.copy(
                buttons = WiiProtocol.parseButtons(
                    payload[0].toInt() and 0xFF,
                    payload[1].toInt() and 0xFF,
                ),
            )
        }

        if (WiiProtocol.reportHasAccel(reportId)) {
            val raw = WiiProtocol.parseAccel(payload)
            if (raw != null) {
                next = next.copy(accelRaw = raw, accelG = next.calibration.toG(raw))
            }
        }

        when (reportId) {
            WiiProtocol.IN_STATUS -> {
                val status = WiiProtocol.parseStatus(payload)
                if (status != null) {
                    next = next.copy(status = status, ledMask = status.ledMask)
                    LogStore.info(
                        TAG,
                        "Status: battery ${status.batteryPercent}% (raw 0x%02X), lights 0x%X, "
                            .format(status.batteryRaw, status.ledMask) +
                            "extension ${if (status.extensionConnected) "yes" else "no"}, " +
                            "battery low ${if (status.batteryLow) "yes" else "no"}.",
                    )
                    // A status report makes the remote drop back to its old
                    // report mode, so ask for the mode again.
                    scope.launch(Dispatchers.IO) {
                        delay(30)
                        setReportMode(WiiProtocol.MODE_BUTTONS_ACCEL, continuous = true)
                    }
                }
            }

            WiiProtocol.IN_READ_DATA -> {
                val read = WiiProtocol.parseReadData(payload)
                if (read != null) next = applyReadData(read, next)
            }

            WiiProtocol.IN_ACK -> {
                if (payload.size >= 4) {
                    val reportThatWasAcked = payload[2].toInt() and 0xFF
                    val error = payload[3].toInt() and 0xFF
                    if (error == 0) {
                        LogStore.trace(TAG, "The remote accepted report 0x%02X.".format(reportThatWasAcked))
                    } else {
                        LogStore.warn(
                            TAG,
                            "The remote refused report 0x%02X with error 0x%02X."
                                .format(reportThatWasAcked, error),
                        )
                    }
                }
            }
        }

        _state.value = next
    }

    private fun applyReadData(read: ReadDataReport, current: RemoteState): RemoteState {
        if (read.error != 0) {
            LogStore.warn(
                TAG,
                "The remote could not read its memory at 0x%04X. Error %d."
                    .format(read.offset, read.error),
            )
            return current
        }
        LogStore.trace(
            TAG,
            "Memory at 0x%04X: %s".format(read.offset, WiiLink.hex(read.data)),
        )
        if (read.offset != WiiProtocol.EEPROM_CALIBRATION) return current

        val calibration = AccelCalibration.fromEeprom(read.data)
        if (calibration == null) {
            LogStore.warn(
                TAG,
                "The calibration block does not look right, so the Motion screen stays " +
                    "uncalibrated and shows raw counts only.",
            )
            return current
        }
        LogStore.good(
            TAG,
            "Calibration from the remote: zero=${calibration.zero.joinToString(",")} " +
                "one-g=${calibration.gravity.joinToString(",")}.",
        )
        val raw = current.accelRaw
        return current.copy(
            calibration = calibration,
            accelG = if (raw != null) calibration.toG(raw) else null,
        )
    }

    private fun onLinkBroken(t: Throwable) {
        link = null
        _state.value = _state.value.copy(
            stage = LinkStage.FAILED,
            failureReason = "The link broke: ${LogStore.describe(t)}",
        )
    }

    private companion object {
        const val TAG = "Session"
    }
}
