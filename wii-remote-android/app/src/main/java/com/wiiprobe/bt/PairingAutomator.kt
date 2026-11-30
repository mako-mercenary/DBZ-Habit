package com.wiiprobe.bt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.wiiprobe.log.LogStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the app knows about the pairing attempt that is running. */
data class PairingState(
    val running: Boolean = false,
    val deviceAddress: String? = null,
    val mode: PairingMode = PairingMode.SYNC_BUTTON,
    val pinHex: String? = null,
    val bondState: String = "none",
    val lastVariant: String? = null,
    val pinApplied: Boolean = false,
    val message: String = "",
)

/**
 * Pairs a Wii Remote without the user typing anything.
 *
 * How it works:
 *  1. The app registers a receiver for the pairing-request broadcast.
 *  2. The app calls createBond() on the remote.
 *  3. The Bluetooth stack asks for a PIN and sends the broadcast.
 *  4. The receiver answers with setPin(), which takes the six raw bytes.
 *
 * Step 4 is the only way to give a Wii Remote its PIN on Android. The
 * Bluetooth settings screen cannot do it, because the six bytes are not
 * characters that a keypad can produce.
 *
 * Two things can still stop this:
 *  - The Android docs say setPin() needs BLUETOOTH_ADMIN, but the platform
 *    source also marks it BLUETOOTH_PRIVILEGED, which an installed app cannot
 *    hold. On a build that checks the second one, setPin() returns false.
 *  - The pairing-request broadcast is not always an ordered broadcast now, so
 *    abortBroadcast() cannot always stop the system PIN dialog. The dialog
 *    may appear for a moment. It closes by itself if the PIN works.
 *
 * The app reports exactly what happened. It never reports a pair as done
 * unless the bond state really became BONDED.
 */
class PairingAutomator(
    private val context: Context,
    private val onBonded: (BluetoothDevice) -> Unit,
) {
    private val _state = MutableStateFlow(PairingState())
    val state: StateFlow<PairingState> = _state.asStateFlow()

    private var receiver: BroadcastReceiver? = null
    private var target: BluetoothDevice? = null
    private var pin: ByteArray? = null

    /**
     * Gets ready to answer a PIN request, without starting a pair.
     *
     * Opening an L2CAP channel can make the Bluetooth stack authenticate the
     * remote by itself, and the stack then asks for a PIN exactly as it does
     * during a pair. If nothing is listening, Android puts its own PIN box on
     * the screen, which asks for "0000 or 1234" and can never be right for a
     * Wii Remote.
     *
     * So every connection attempt arms this first. Then the answer is already
     * in hand if the stack asks.
     *
     * @return false if the app cannot work out a PIN at all.
     */
    fun arm(device: BluetoothDevice, mode: PairingMode, hostAddress: ByteArray?): Boolean {
        val remoteAddress = WiiPin.parseAddress(device.address)
        if (remoteAddress == null) {
            LogStore.fail(TAG, "Cannot read the address of the remote: \"${device.address}\".")
            return false
        }

        var chosen = mode
        var computed = WiiPin.pinBytes(mode, remoteAddress, hostAddress)

        // A direct channel runs against an unpaired remote in 1+2 mode, and
        // that mode's PIN is the remote's own address, which the app always
        // has. So fall back to it rather than hold no answer at all.
        if (computed == null) {
            chosen = PairingMode.ONE_TWO
            computed = WiiPin.pinBytes(chosen, remoteAddress, hostAddress)
            LogStore.warn(
                TAG,
                "No PIN for ${mode.label}, so the app will answer with the ${chosen.label} " +
                    "PIN instead, which is the remote's own address. Press 1 and 2 on the " +
                    "remote, not the SYNC button.",
            )
        }

        if (computed == null) {
            LogStore.fail(TAG, "The app cannot work out any PIN for ${device.address}.")
            return false
        }

        pin = computed
        target = device
        register()
        _state.value = _state.value.copy(
            deviceAddress = device.address,
            mode = chosen,
            pinHex = WiiPin.pinAsHex(computed),
            message = "Ready to answer a PIN request with ${WiiPin.pinAsHex(computed)}.",
        )
        LogStore.info(
            TAG,
            "Armed to answer a PIN request for ${device.address} with " +
                "${WiiPin.pinAsHex(computed)} (${chosen.label}).",
        )
        return true
    }

    /**
     * Starts a pairing attempt.
     *
     * @param hostAddress the phone's own address. The SYNC-button mode needs
     *        it. The 1+2 mode does not.
     * @return false if the app cannot even start, with the reason in the log.
     */
    @SuppressLint("MissingPermission")
    fun start(
        device: BluetoothDevice,
        mode: PairingMode,
        hostAddress: ByteArray?,
        forgetFirst: Boolean,
    ): Boolean {
        val remoteAddress = WiiPin.parseAddress(device.address)
        if (remoteAddress == null) {
            LogStore.fail(TAG, "Cannot read the address of the remote: \"${device.address}\".")
            return false
        }

        val computed = WiiPin.pinBytes(mode, remoteAddress, hostAddress)
        if (computed == null) {
            val why = when (mode) {
                PairingMode.SYNC_BUTTON ->
                    "The SYNC-button mode needs this phone's own Bluetooth address, and the app " +
                        "does not have it. Type it in the Pairing screen, or use the 1+2 mode."
                PairingMode.ONE_TWO ->
                    "The address of the remote is not usable."
            }
            LogStore.fail(TAG, "No PIN. $why")
            _state.value = _state.value.copy(message = why)
            return false
        }

        pin = computed
        target = device
        register()

        val sourceName = if (mode == PairingMode.SYNC_BUTTON) "this phone" else "the remote"
        LogStore.info(
            TAG,
            "Pairing ${device.address} in ${mode.label} mode. " +
                "The PIN is the address of $sourceName in reverse: ${WiiPin.pinAsHex(computed)}.",
        )
        LogStore.trace(
            TAG,
            "Only ${WiiPin.typeableBytes(computed)} of the 6 PIN bytes are digits, " +
                "so a person cannot type this PIN.",
        )

        _state.value = PairingState(
            running = true,
            deviceAddress = device.address,
            mode = mode,
            pinHex = WiiPin.pinAsHex(computed),
            bondState = bondStateName(safeBondState(device)),
            message = "Waiting for the stack to ask for the PIN.",
        )

        if (forgetFirst && safeBondState(device) != BluetoothDevice.BOND_NONE) {
            removeBond(device)
            // removeBond() returns long before the stack has finished. Reading
            // the bond state now gives the old value, and the app used to take
            // that as "already paired" and never call createBond() at all.
            LogStore.info(
                TAG,
                "Waiting ${REMOVE_SETTLE_MS} ms for the stack to finish removing the pair.",
            )
            Handler(Looper.getMainLooper()).postDelayed({ beginBond(device) }, REMOVE_SETTLE_MS)
            return true
        }
        return beginBond(device)
    }

    /** Starts the bond itself, once any old pair is really gone. */
    @SuppressLint("MissingPermission")
    private fun beginBond(device: BluetoothDevice): Boolean {
        return try {
            val state = safeBondState(device)
            _state.value = _state.value.copy(bondState = bondStateName(state))
            if (state == BluetoothDevice.BOND_BONDED) {
                LogStore.info(TAG, "The remote is already paired. Going straight to the connection step.")
                _state.value = _state.value.copy(running = false, message = "Already paired.")
                onBonded(device)
                return true
            }
            val started = device.createBond()
            LogStore.info(TAG, "createBond() returned $started.")
            if (!started) {
                LogStore.fail(
                    TAG,
                    "createBond() returned false. The remote is probably no longer in pairing " +
                        "mode. The lights stop blinking after about 20 seconds. Press SYNC, or " +
                        "1 and 2, and try again.",
                )
                _state.value = _state.value.copy(
                    running = false,
                    message = "createBond() refused. Put the remote back in pairing mode.",
                )
            }
            started
        } catch (t: Throwable) {
            LogStore.fail(TAG, "createBond() threw", t)
            _state.value = _state.value.copy(running = false, message = "createBond() threw.")
            false
        }
    }

    /**
     * Reads the bond state without ever throwing. getBondState() reaches the
     * Bluetooth service, and it refuses an app that does not hold
     * BLUETOOTH_CONNECT.
     */
    @SuppressLint("MissingPermission")
    private fun safeBondState(device: BluetoothDevice): Int = try {
        device.bondState
    } catch (t: Throwable) {
        LogStore.warn(TAG, "getBondState() was refused: ${LogStore.describe(t)}")
        -1
    }

    fun stop() {
        _state.value = _state.value.copy(running = false)
        target = null
    }

    fun release() {
        stop()
        receiver?.let {
            runCatching { context.unregisterReceiver(it) }
            receiver = null
        }
    }

    /**
     * Removes the stored link key. A Wii Remote forgets its own key often, and
     * then the phone and the remote disagree. The pair cannot work again until
     * the phone forgets the remote too.
     *
     * removeBond() is a hidden method, so this needs reflection.
     */
    @SuppressLint("MissingPermission")
    fun removeBond(device: BluetoothDevice): Boolean = try {
        val method = device.javaClass.getMethod("removeBond")
        val result = method.invoke(device) as? Boolean ?: false
        LogStore.info(TAG, "removeBond() on ${device.address} returned $result.")
        result
    } catch (t: Throwable) {
        LogStore.fail(TAG, "removeBond() failed. The user must forget the remote in the Bluetooth settings", t)
        false
    }

    private fun register() {
        if (receiver != null) return
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_PAIRING_REQUEST -> onPairingRequest(intent)
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> onBondStateChanged(intent)
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_PAIRING_REQUEST)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
            // A high priority asks the system to call this receiver before the
            // Settings app, if the broadcast is an ordered broadcast.
            priority = IntentFilter.SYSTEM_HIGH_PRIORITY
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
        LogStore.trace(TAG, "Registered the pairing receiver at high priority.")
    }

    @SuppressLint("MissingPermission")
    private fun BroadcastReceiver.onPairingRequest(intent: Intent) {
        @Suppress("DEPRECATION")
        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE) as? BluetoothDevice
        val variant = intent.getIntExtra(BluetoothDevice.EXTRA_PAIRING_VARIANT, -1)
        val variantName = variantName(variant)
        // These two extras are new in API 37. An older phone does not send
        // them, and then getIntExtra returns the -1 default.
        val algorithm = intent.getIntExtra(BluetoothDevice.EXTRA_PAIRING_ALGORITHM, -1)
        val pairingContext = intent.getIntExtra(BluetoothDevice.EXTRA_PAIRING_CONTEXT, -1)
        LogStore.info(
            TAG,
            "The stack asks to pair ${device?.address}. Variant: $variantName. " +
                "Algorithm: ${algorithmName(algorithm)}. Context: ${contextName(pairingContext)}.",
        )
        if (algorithm == BluetoothDevice.PAIRING_ALGORITHM_BREDR_SSP) {
            LogStore.warn(
                TAG,
                "The stack chose Secure Simple Pairing. A Wii Remote is Bluetooth 2.0 and " +
                    "knows only the old BR/EDR legacy pairing, so a PIN may not reach it.",
            )
        }
        _state.value = _state.value.copy(lastVariant = variantName)

        val wanted = target
        if (device == null || wanted == null || !device.address.equals(wanted.address, ignoreCase = true)) {
            LogStore.trace(TAG, "The request is for another device. The app does not answer it.")
            return
        }
        val pinBytes = pin
        if (pinBytes == null) {
            LogStore.fail(TAG, "The stack asked for a PIN but the app has none.")
            return
        }

        when (variant) {
            VARIANT_PIN, VARIANT_PIN_16_DIGITS -> applyPin(device, pinBytes)
            VARIANT_PASSKEY_CONFIRMATION, VARIANT_CONSENT -> confirm(device)
            else -> {
                LogStore.warn(
                    TAG,
                    "The stack asked for $variantName, not a PIN. A Wii Remote uses old " +
                        "Bluetooth 2.0 pairing and must ask for a PIN. The app tries the PIN anyway.",
                )
                applyPin(device, pinBytes)
            }
        }

        // Stop the system PIN dialog, if this broadcast allows it.
        try {
            if (isOrderedBroadcast) {
                abortBroadcast()
                LogStore.trace(TAG, "Stopped the broadcast, so the system PIN dialog does not open.")
            } else {
                LogStore.trace(
                    TAG,
                    "This is not an ordered broadcast, so the app cannot stop the system PIN " +
                        "dialog. Ignore the dialog; it closes by itself if the PIN works.",
                )
            }
        } catch (t: Throwable) {
            LogStore.warn(TAG, "abortBroadcast() threw: ${LogStore.describe(t)}")
        }
    }

    @SuppressLint("MissingPermission")
    private fun applyPin(device: BluetoothDevice, pinBytes: ByteArray) {
        // First try: the public method. It takes raw bytes, which is what a
        // Wii Remote needs.
        //
        // API 37 marks this method deprecated and tells the reader to use
        // setPin(String) instead. There is no setPin(String) in the public
        // SDK 37: that overload is for system apps. So the deprecated method
        // below is still the only public way to give the stack a PIN, and the
        // app keeps using it on purpose. A String form would be worse in any
        // case: about half of the six PIN bytes are above 0x7F on a normal
        // address, and a String has to be turned back into bytes with some
        // character set, which can change them. Raw bytes cannot go wrong.
        @Suppress("DEPRECATION")
        val okBytes = try {
            val result = device.setPin(pinBytes)
            LogStore.info(TAG, "setPin(byte[6]) with ${WiiPin.pinAsHex(pinBytes)} returned $result.")
            result
        } catch (t: Throwable) {
            LogStore.fail(TAG, "setPin(byte[]) threw", t)
            false
        }

        if (okBytes) {
            _state.value = _state.value.copy(pinApplied = true, message = "PIN accepted by the stack.")
            return
        }

        LogStore.warn(
            TAG,
            "setPin(byte[]) returned false. The platform marks this method " +
                "BLUETOOTH_PRIVILEGED, which an installed app cannot hold. Trying the hidden " +
                "String form next.",
        )

        // Second try: the hidden String form. Latin-1 keeps one byte per
        // character, so the six bytes survive the conversion.
        val okString = try {
            val method = device.javaClass.getMethod("setPin", String::class.java)
            val result = method.invoke(device, WiiPin.pinAsLatin1(pinBytes)) as? Boolean ?: false
            LogStore.info(TAG, "setPin(String) returned $result.")
            result
        } catch (t: Throwable) {
            LogStore.fail(TAG, "setPin(String) failed", t)
            false
        }

        _state.value = _state.value.copy(
            pinApplied = okString,
            message = if (okString) {
                "PIN accepted through the hidden method."
            } else {
                "Both forms of setPin() failed. The system cannot pair this remote without a privileged app."
            },
        )
    }

    @SuppressLint("MissingPermission")
    private fun confirm(device: BluetoothDevice) {
        val result = try {
            device.setPairingConfirmation(true)
        } catch (t: Throwable) {
            LogStore.fail(TAG, "setPairingConfirmation() threw. It needs BLUETOOTH_PRIVILEGED", t)
            false
        }
        LogStore.info(TAG, "setPairingConfirmation(true) returned $result.")
    }

    private fun onBondStateChanged(intent: Intent) {
        @Suppress("DEPRECATION")
        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE) as? BluetoothDevice ?: return
        val now = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, -1)
        val before = intent.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, -1)
        // The REASON extra has never been in the SDK, but the stack has always
        // sent it. EXTRA_BOND_LOSS_REASON is the documented one, new in API 37.
        val reason = intent.getIntExtra("android.bluetooth.device.extra.REASON", -1)
        val lossReason = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_LOSS_REASON, -1)
        LogStore.info(
            TAG,
            "Bond state of ${device.address}: ${bondStateName(before)} -> ${bondStateName(now)}" +
                (if (reason >= 0) " because ${unbondReasonName(reason)}" else "") +
                (if (lossReason >= 0) " (loss: ${lossReasonName(lossReason)})" else ""),
        )
        if (lossReason == BluetoothDevice.BOND_LOSS_REASON_BREDR_AUTH_FAILURE) {
            LogStore.fail(
                TAG,
                "The remote refused the PIN. Check that the pairing mode matches the button " +
                    "you pressed: the SYNC button needs this phone's address, and buttons " +
                    "1 + 2 need the remote's own address.",
            )
        }

        if (!device.address.equals(target?.address, ignoreCase = true)) return
        _state.value = _state.value.copy(bondState = bondStateName(now))

        when (now) {
            BluetoothDevice.BOND_BONDED -> {
                LogStore.good(TAG, "Paired with ${device.address}.")
                _state.value = _state.value.copy(running = false, message = "Paired.")
                onBonded(device)
            }

            BluetoothDevice.BOND_NONE -> if (before == BluetoothDevice.BOND_BONDING) {
                LogStore.fail(
                    TAG,
                    "Pairing failed. The stack went from BONDING back to NONE" +
                        if (reason >= 0) ", because ${unbondReasonName(reason)}." else ".",
                )
                if (reason == 4) {
                    LogStore.warn(
                        TAG,
                        "The remote stopped answering. It leaves pairing mode after about 20 " +
                            "seconds. Press 1 and 2 again so the lights blink, then try at once.",
                    )
                }
                _state.value = _state.value.copy(
                    running = false,
                    message = "Pairing failed. Check whether the PIN mode matches the button you pressed.",
                )
            }
        }
    }

    companion object {
        private const val TAG = "Pair"

        // Pairing variants. Only PIN and PASSKEY_CONFIRMATION are in the SDK.
        const val VARIANT_PIN = 0
        const val VARIANT_PASSKEY = 1
        const val VARIANT_PASSKEY_CONFIRMATION = 2
        const val VARIANT_CONSENT = 3
        const val VARIANT_DISPLAY_PASSKEY = 4
        const val VARIANT_DISPLAY_PIN = 5
        const val VARIANT_OOB_CONSENT = 6
        const val VARIANT_PIN_16_DIGITS = 7

        fun variantName(variant: Int): String = when (variant) {
            VARIANT_PIN -> "PIN (0)"
            VARIANT_PASSKEY -> "PASSKEY (1)"
            VARIANT_PASSKEY_CONFIRMATION -> "PASSKEY_CONFIRMATION (2)"
            VARIANT_CONSENT -> "CONSENT (3)"
            VARIANT_DISPLAY_PASSKEY -> "DISPLAY_PASSKEY (4)"
            VARIANT_DISPLAY_PIN -> "DISPLAY_PIN (5)"
            VARIANT_OOB_CONSENT -> "OOB_CONSENT (6)"
            VARIANT_PIN_16_DIGITS -> "PIN_16_DIGITS (7)"
            else -> "unknown ($variant)"
        }

        /** Names the pairing algorithm the stack chose. New in API 37. */
        fun algorithmName(value: Int): String = when (value) {
            BluetoothDevice.PAIRING_ALGORITHM_LE_LEGACY -> "LE legacy (0)"
            BluetoothDevice.PAIRING_ALGORITHM_BREDR_LEGACY -> "BR/EDR legacy (1), what a Wii Remote uses"
            BluetoothDevice.PAIRING_ALGORITHM_BREDR_SSP -> "BR/EDR Secure Simple Pairing (2)"
            BluetoothDevice.PAIRING_ALGORITHM_SC -> "Secure Connections (3)"
            else -> "not reported by this Android version"
        }

        /** Names why the stack started this pairing. New in API 37. */
        fun contextName(value: Int): String = when (value) {
            BluetoothDevice.PAIRING_CONTEXT_USER_PARTICIPATION_REQUESTED -> "the user must take part (0)"
            BluetoothDevice.PAIRING_CONTEXT_USER_APPROVAL_REQUESTED -> "the user must approve (1)"
            BluetoothDevice.PAIRING_CONTEXT_REPAIRING -> "pairing again (2)"
            else -> "not reported by this Android version"
        }

        /** Names why a bond was lost. New in API 37. */
        fun lossReasonName(value: Int): String = when (value) {
            BluetoothDevice.BOND_LOSS_REASON_UNKNOWN -> "unknown (0)"
            BluetoothDevice.BOND_LOSS_REASON_BREDR_AUTH_FAILURE -> "BR/EDR authentication failed (1)"
            BluetoothDevice.BOND_LOSS_REASON_BREDR_INCOMING_PAIRING -> "an incoming BR/EDR pair replaced it (2)"
            BluetoothDevice.BOND_LOSS_REASON_LE_ENCRYPT_FAILURE -> "LE encryption failed (3)"
            BluetoothDevice.BOND_LOSS_REASON_LE_INCOMING_PAIRING -> "an incoming LE pair replaced it (4)"
            else -> "not reported ($value)"
        }

        /** How long to wait for removeBond() to finish before pairing again. */
        const val REMOVE_SETTLE_MS = 1500L

        /**
         * The reason codes the stack sends with a bond-state change. They have
         * never been in the SDK, but the values have not moved in many years.
         */
        fun unbondReasonName(value: Int): String = when (value) {
            1 -> "the PIN was wrong, or the remote refused it (AUTH_FAILED)"
            2 -> "the remote rejected the pair (AUTH_REJECTED)"
            3 -> "the pair was cancelled (AUTH_CANCELED)"
            4 -> "the remote went away, usually out of pairing mode (REMOTE_DEVICE_DOWN)"
            5 -> "a scan was running at the same time (DISCOVERY_IN_PROGRESS)"
            6 -> "the remote did not answer in time (AUTH_TIMEOUT)"
            7 -> "too many tries too quickly (REPEATED_ATTEMPTS)"
            8 -> "the remote cancelled it (REMOTE_AUTH_CANCELED)"
            9 -> "the app removed the pair (REMOVED)"
            else -> "code $value"
        }

        fun bondStateName(state: Int): String = when (state) {
            BluetoothDevice.BOND_NONE -> "NONE"
            BluetoothDevice.BOND_BONDING -> "BONDING"
            BluetoothDevice.BOND_BONDED -> "BONDED"
            else -> "unknown ($state)"
        }
    }
}
