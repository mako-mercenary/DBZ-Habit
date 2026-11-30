package com.wiiprobe.bt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.Build
import com.wiiprobe.log.LogStore
import com.wiiprobe.protocol.WiiProtocol
import java.io.Closeable
import java.io.InputStream
import java.io.OutputStream
import java.lang.reflect.Constructor

/** What one way of opening an L2CAP channel did. */
data class AttemptResult(
    val strategy: String,
    val psm: Int,
    val opened: Boolean,
    val detail: String,
)

/**
 * An open pair of channels to a Wii Remote.
 *
 * All traffic goes on the interrupt channel. The control channel is open only
 * because the HID specification asks for it; the remote works without it.
 */
class WiiLink(
    private val interruptSocket: BluetoothSocket,
    private val controlSocket: BluetoothSocket?,
    val strategy: String,
) : Closeable {

    private val output: OutputStream = interruptSocket.outputStream
    private val input: InputStream = interruptSocket.inputStream

    val hasControlChannel: Boolean get() = controlSocket != null

    /** Writes one HID output report. The caller adds the 0xA2 header byte. */
    fun send(report: ByteArray) {
        output.write(report)
        output.flush()
        LogStore.trace(TAG, "-> ${hex(report)}")
    }

    /**
     * Reads one HID packet. An L2CAP socket gives one packet per read, so the
     * result is one whole report.
     *
     * @return the number of bytes, or -1 at the end of the stream.
     */
    fun receive(buffer: ByteArray): Int = input.read(buffer)

    override fun close() {
        runCatching { interruptSocket.close() }
        controlSocket?.let { runCatching { it.close() } }
        LogStore.info(TAG, "Closed the channels.")
    }

    companion object {
        private const val TAG = "Link"
        fun hex(data: ByteArray, length: Int = data.size): String =
            data.take(length).joinToString(" ") { "%02X".format(it) }
    }
}

/**
 * Opens an L2CAP channel to a Wii Remote, or explains why Android will not.
 *
 * ## The problem
 *
 * A Wii Remote is a Bluetooth HID device. Two kinds of program can talk to it:
 *
 *  1. An HID host. On Android that is the system, through BluetoothHidHost.
 *     That class is a system API, and connect() needs BLUETOOTH_PRIVILEGED.
 *     An app that you install from a file cannot hold that permission, so
 *     this door is shut. See docs/ANDROID_BLUETOOTH_RESTRICTIONS.md.
 *
 *  2. A program that opens the two HID L2CAP channels itself, PSM 0x11 and
 *     PSM 0x13. This is what every desktop Wii Remote library does. Android
 *     has an L2CAP socket class, but the public methods, which arrived in
 *     Android 10, build a Bluetooth LOW ENERGY channel, not a classic one.
 *     A Wii Remote is Bluetooth 2.0 and has no low-energy radio at all.
 *
 * ## What this class does
 *
 * It tries seven ways, in order, and it writes the result of each one in the
 * log. Nothing here is a trick to make the app look successful: if no way
 * works, the app says the transport is closed, and the Buttons and Motion
 * screens stay empty.
 */
class L2capTransport(private val device: BluetoothDevice) {

    /** The result of a whole open attempt. */
    data class Outcome(
        val link: WiiLink?,
        val attempts: List<AttemptResult>,
    )

    private val attempts = mutableListOf<AttemptResult>()

    /**
     * Tries every way to reach PSM 0x13, then tries the same way for PSM 0x11.
     *
     * This method blocks, so call it on a worker thread.
     */
    @SuppressLint("MissingPermission")
    fun open(): Outcome {
        attempts.clear()
        logEnvironment()
        logOwnership()

        for (strategy in strategies()) {
            val interruptSocket = tryStrategy(strategy, WiiProtocol.PSM_HID_INTERRUPT) ?: continue

            // The interrupt channel is open. The control channel is a bonus.
            val controlSocket = tryStrategy(strategy, WiiProtocol.PSM_HID_CONTROL)
            if (controlSocket == null) {
                LogStore.warn(
                    TAG,
                    "The control channel (PSM 0x11) did not open. The remote normally works " +
                        "with the interrupt channel alone, so the app goes on.",
                )
            }

            LogStore.good(TAG, "Transport open with \"${strategy.name}\".")
            return Outcome(WiiLink(interruptSocket, controlSocket, strategy.name), attempts.toList())
        }

        LogStore.fail(
            TAG,
            "No way of opening a classic L2CAP channel worked on this phone. " +
                "The app has no transport, so it cannot read buttons or motion. " +
                "The Diagnostics screen lists every attempt.",
        )
        return Outcome(null, attempts.toList())
    }

    private fun tryStrategy(strategy: Strategy, psm: Int): BluetoothSocket? {
        val label = "${strategy.name} @ PSM 0x%02X".format(psm)
        var socket: BluetoothSocket? = null
        return try {
            LogStore.trace(TAG, "Trying $label ...")
            socket = strategy.create(device, psm)
            socket.connect()
            val facts = describeSocket(socket)
            record(strategy.name, psm, true, "Connected. $facts")
            LogStore.good(TAG, "$label connected. $facts")
            socket
        } catch (t: Throwable) {
            runCatching { socket?.close() }
            record(strategy.name, psm, false, LogStore.describe(t))
            LogStore.fail(TAG, "$label failed", t)
            null
        }
    }

    /**
     * Reads back what the stack actually built. A Wii Remote needs a classic
     * channel; a low-energy channel can never reach it, whatever the method
     * that made the socket was called.
     */
    private fun describeSocket(socket: BluetoothSocket): String {
        val parts = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= API_WITH_CONNECTION_TYPE) {
            runCatching { socketTypeName(socket.connectionType) }
                .onSuccess { parts += "Channel kind: $it." }
                .onFailure { parts += "getConnectionType() failed: ${LogStore.describe(it)}" }
        } else {
            parts += "This Android version cannot name the channel kind."
        }
        runCatching { socket.maxReceivePacketSize }.onSuccess { parts += "Receive packet size $it." }
        runCatching { socket.maxTransmitPacketSize }.onSuccess { parts += "Send packet size $it." }
        return parts.joinToString(" ")
    }

    private fun record(strategy: String, psm: Int, opened: Boolean, detail: String) {
        attempts += AttemptResult(strategy, psm, opened, detail)
    }

    /**
     * Says whether the system already holds this remote.
     *
     * Android connects a bonded HID device to its own HID host by itself.
     * That host takes the two HID channels, PSM 0x11 and PSM 0x13, which are
     * the only channels this app wants. While the system owns them, no
     * attempt below can work, whatever the non-SDK rules allow.
     *
     * The way out is to remove the bond. An unbonded Wii Remote in 1+2 mode
     * accepts a plain L2CAP connection with no pairing at all, which is how
     * every desktop Wii Remote library works.
     */
    @SuppressLint("MissingPermission")
    private fun logOwnership() {
        val bonded = runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrNull()
        val aclConnected = runCatching {
            BluetoothDevice::class.java.getMethod("isConnected").invoke(device) as? Boolean
        }.getOrNull()

        LogStore.info(
            TAG,
            "Before the attempts: bonded=${bonded ?: "unknown"}, " +
                "already connected=${aclConnected ?: "cannot tell"}.",
        )

        if (aclConnected == true || bonded == true) {
            LogStore.warn(
                TAG,
                "Android's own HID host takes a bonded remote as soon as it appears, and it " +
                    "holds PSM 0x11 and 0x13. Those are the channels this app needs, so a " +
                    "direct attempt is expected to be refused while the remote stays paired. " +
                    "Use \"Forget, then connect directly\" on the Pair screen: an unbonded " +
                    "remote in 1+2 mode accepts a channel with no pairing at all.",
            )
        }
    }

    private fun logEnvironment() {
        LogStore.info(
            TAG,
            "Opening a channel to ${device.address} on Android ${Build.VERSION.RELEASE} " +
                "(API ${Build.VERSION.SDK_INT}), ${Build.MANUFACTURER} ${Build.MODEL}.",
        )
        val visible = runCatching { BluetoothSocket::class.java.declaredConstructors.size }.getOrNull()
        LogStore.info(
            TAG,
            "Reflection can see $visible constructor(s) of BluetoothSocket. " +
                "A small number means the runtime is hiding the non-SDK ones.",
        )
        runCatching {
            BluetoothSocket::class.java.declaredConstructors.forEach { c ->
                LogStore.trace(TAG, "  ctor ${signature(c)}")
            }
        }
    }

    // =====================================================================
    // The strategies
    // =====================================================================

    private interface Strategy {
        val name: String
        fun create(device: BluetoothDevice, psm: Int): BluetoothSocket
    }

    private fun strategies(): List<Strategy> = listOf(
        // 1. The public method. Android builds a LOW ENERGY channel here, so
        //    this normally fails against a Bluetooth 2.0 remote. The app tries
        //    it first anyway, because it is the only supported method and it
        //    costs nothing.
        object : Strategy {
            override val name = "public createInsecureL2capChannel"
            override fun create(device: BluetoothDevice, psm: Int): BluetoothSocket {
                requireAndroid10()
                return device.createInsecureL2capChannel(psm)
            }
        },

        // 2. The same, with authentication and encryption on.
        object : Strategy {
            override val name = "public createL2capChannel"
            override fun create(device: BluetoothDevice, psm: Int): BluetoothSocket {
                requireAndroid10()
                return device.createL2capChannel(psm)
            }
        },

        // 3. The public method, and then change the socket type field from
        //    "low energy" to "classic" before the connect call. The socket is
        //    built by supported code; only one field changes.
        object : Strategy {
            override val name = "public channel, type field patched to classic"
            override fun create(device: BluetoothDevice, psm: Int): BluetoothSocket {
                requireAndroid10()
                val socket = device.createInsecureL2capChannel(psm)
                patchTypeToClassic(socket)
                return socket
            }
        },

        // 4. and 5. Two hidden methods on BluetoothDevice. Old Android
        //    versions had them. They build a classic channel directly.
        hiddenDeviceMethod("createInsecureL2capSocket"),
        hiddenDeviceMethod("createL2capSocket"),

        // 6. and 7. The hidden BluetoothSocket constructor, with the type set
        //    to classic L2CAP. This is the route a desktop program would use.
        reflectiveConstructor(auth = false),
        reflectiveConstructor(auth = true),
    )

    private fun hiddenDeviceMethod(methodName: String) = object : Strategy {
        override val name = "hidden BluetoothDevice.$methodName"
        override fun create(device: BluetoothDevice, psm: Int): BluetoothSocket {
            val method = device.javaClass.getMethod(methodName, Int::class.javaPrimitiveType)
            method.isAccessible = true
            return method.invoke(device, psm) as BluetoothSocket
        }
    }

    private fun reflectiveConstructor(auth: Boolean) = object : Strategy {
        override val name = "hidden BluetoothSocket constructor, TYPE_L2CAP" +
            if (auth) ", secure" else ", insecure"

        override fun create(device: BluetoothDevice, psm: Int): BluetoothSocket {
            val type = classicL2capType()
            val candidates = BluetoothSocket::class.java.declaredConstructors
                .filter { c ->
                    c.parameterTypes.any { it == BluetoothDevice::class.java } &&
                        c.parameterTypes.count { it == Int::class.javaPrimitiveType } >= 2
                }
            if (candidates.isEmpty()) {
                throw NoSuchMethodException(
                    "The runtime hides every BluetoothSocket constructor that takes a device " +
                        "and a port. Non-SDK interface restrictions block them.",
                )
            }
            var last: Throwable? = null
            for (ctor in candidates) {
                try {
                    ctor.isAccessible = true
                    val args = buildArguments(ctor, type, device, psm, auth)
                    LogStore.trace(TAG, "  calling ${signature(ctor)}")
                    return ctor.newInstance(*args) as BluetoothSocket
                } catch (t: Throwable) {
                    last = t
                    LogStore.trace(TAG, "  ${signature(ctor)} -> ${LogStore.describe(t)}")
                }
            }
            throw last ?: NoSuchMethodException("No constructor of BluetoothSocket accepted the arguments.")
        }
    }

    /**
     * Fills the arguments of a hidden BluetoothSocket constructor. The list of
     * parameters changed several times between Android versions, so the app
     * works by type and position instead of one fixed signature:
     *
     *  - the first int is the socket type,
     *  - the last int is the PSM,
     *  - any other int is a file descriptor, which takes -1,
     *  - the first two booleans are "authenticate" and "encrypt",
     *  - a BluetoothDevice parameter takes the remote,
     *  - anything else takes null.
     */
    private fun buildArguments(
        ctor: Constructor<*>,
        type: Int,
        device: BluetoothDevice,
        psm: Int,
        auth: Boolean,
    ): Array<Any?> {
        val types = ctor.parameterTypes
        val intType = Int::class.javaPrimitiveType
        val boolType = Boolean::class.javaPrimitiveType
        val lastIntIndex = types.indexOfLast { it == intType }
        val firstIntIndex = types.indexOfFirst { it == intType }
        var boolSeen = 0
        return Array(types.size) { i ->
            when {
                types[i] == intType && i == firstIntIndex -> type
                types[i] == intType && i == lastIntIndex -> psm
                types[i] == intType -> -1
                types[i] == boolType -> when (boolSeen++) {
                    0 -> auth
                    1 -> auth
                    else -> false
                }

                types[i] == BluetoothDevice::class.java -> device
                else -> null
            }
        }
    }

    private companion object {
        const val TAG = "L2CAP"

        /**
         * API 37 added getConnectionType(), which names the kind of channel a
         * socket really holds. It is the only honest way to find out whether
         * the public methods gave a classic channel or a low-energy one.
         */
        const val API_WITH_CONNECTION_TYPE = 37

        fun socketTypeName(type: Int): String = when (type) {
            BluetoothSocket.TYPE_RFCOMM -> "RFCOMM ($type)"
            BluetoothSocket.TYPE_SCO -> "SCO ($type)"
            BluetoothSocket.TYPE_L2CAP -> "classic L2CAP ($type)"
            BluetoothSocket.TYPE_LE -> "low energy L2CAP CoC ($type)"
            else -> "unknown ($type)"
        }

        /** The public L2CAP methods arrived in Android 10 (API 29). */
        fun requireAndroid10() {
            if (Build.VERSION.SDK_INT < 29) {
                throw UnsupportedOperationException(
                    "createL2capChannel needs Android 10 (API 29). This phone runs API " +
                        "${Build.VERSION.SDK_INT}.",
                )
            }
        }

        /**
         * The socket type for a classic L2CAP channel, which is 3.
         *
         * BluetoothSocket.TYPE_L2CAP became public in API 37. A public static
         * final int is written into the app at compile time, so this value is
         * right on every Android version the app runs on, with no reflection.
         */
        fun classicL2capType(): Int = BluetoothSocket.TYPE_L2CAP

        /**
         * Changes the private type field of a socket from low energy to
         * classic. Android keeps the value in a field called mType.
         */
        fun patchTypeToClassic(socket: BluetoothSocket) {
            val names = listOf("mType", "type")
            var lastError: Throwable? = null
            for (name in names) {
                try {
                    val field = BluetoothSocket::class.java.getDeclaredField(name)
                    field.isAccessible = true
                    val before = field.getInt(socket)
                    val wanted = classicL2capType()
                    field.setInt(socket, wanted)
                    LogStore.info(TAG, "Changed BluetoothSocket.$name from $before to $wanted.")
                    return
                } catch (t: Throwable) {
                    lastError = t
                }
            }
            throw lastError ?: NoSuchFieldException("No socket type field found.")
        }

        fun signature(ctor: Constructor<*>): String =
            "BluetoothSocket(" + ctor.parameterTypes.joinToString(", ") { it.simpleName } + ")"
    }
}
