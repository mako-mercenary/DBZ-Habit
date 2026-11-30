package com.wiiprobe.bt

/** How the user puts the Wii Remote into pairing mode. */
enum class PairingMode(val label: String, val hint: String) {
    /**
     * The red SYNC button under the battery cover. The Wii calls this
     * "bonding". The remote keeps the link key, so the pair survives a
     * power cycle.
     */
    SYNC_BUTTON(
        label = "Red SYNC button",
        hint = "Open the battery cover and press the small red SYNC button. " +
            "The PIN is the phone's own Bluetooth address.",
    ),

    /**
     * Press button 1 and button 2 together. The Wii calls this "temporary
     * pairing". The remote forgets the link key at power off.
     */
    ONE_TWO(
        label = "Buttons 1 + 2",
        hint = "Press buttons 1 and 2 together. The four lights blink. " +
            "The PIN is the Wii Remote's own Bluetooth address.",
    ),
}

/**
 * The PIN of a Wii Remote (RVL-CNT-01).
 *
 * The PIN is not a number that a person can type. It is six raw bytes: a
 * Bluetooth address written in reverse byte order. Which address depends on
 * the pairing mode:
 *
 *  - Red SYNC button: the PIN is the address of the HOST, which is this phone.
 *  - Buttons 1 + 2:   the PIN is the address of the WII REMOTE itself.
 *
 * Many guides on the internet have these two the wrong way round. The rule
 * above agrees with the WiiBrew wiki and with the BlueZ "wiimote" plugin,
 * which copies the adapter address into the PIN buffer for a SYNC-button pair.
 *
 * Byte order: a Bluetooth address prints with the most significant byte first,
 * for example 00:19:1D:AA:BB:CC. The PIN is the same six bytes in the reverse
 * order: CC BB AA 1D 19 00. This is the order that the Bluetooth stack itself
 * uses in memory (the BlueZ bdaddr_t type), which is why the rule is written
 * as "the binary address, in reverse".
 *
 * Every function here is pure, so the unit tests can check the maths without
 * a phone.
 */
object WiiPin {

    const val ADDRESS_BYTES = 6

    /**
     * The fake address that Android gives to an app that calls
     * BluetoothAdapter.getAddress(). Android 6 and later hide the real value.
     */
    const val ANDROID_PLACEHOLDER_ADDRESS = "02:00:00:00:00:00"

    /**
     * Reads a Bluetooth address and returns six bytes, most significant byte
     * first. Accepts ':' '-' '.' and space as separators, and also plain hex
     * with no separator. Returns null if the text is not an address.
     */
    fun parseAddress(text: String?): ByteArray? {
        if (text == null) return null
        val hex = text.filter { !it.isWhitespace() && it != ':' && it != '-' && it != '.' }
        if (hex.length != ADDRESS_BYTES * 2) return null
        val out = ByteArray(ADDRESS_BYTES)
        for (i in 0 until ADDRESS_BYTES) {
            val hi = Character.digit(hex[i * 2], 16)
            val lo = Character.digit(hex[i * 2 + 1], 16)
            if (hi < 0 || lo < 0) return null
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }

    /** Writes six bytes as AA:BB:CC:DD:EE:FF. */
    fun formatAddress(address: ByteArray): String =
        address.joinToString(":") { "%02X".format(it) }

    /**
     * True if the address can work as a PIN. An address of all zeros, or the
     * placeholder that Android hands to apps, cannot.
     */
    fun isUsableAddress(address: ByteArray?): Boolean {
        if (address == null || address.size != ADDRESS_BYTES) return false
        if (address.all { it == 0.toByte() }) return false
        return formatAddress(address) != ANDROID_PLACEHOLDER_ADDRESS
    }

    /**
     * Returns the address whose bytes become the PIN for [mode].
     *
     * @param remoteAddress the address of the Wii Remote.
     * @param hostAddress the address of this phone's Bluetooth adapter, or
     *        null if the app could not read it.
     */
    fun addressForMode(
        mode: PairingMode,
        remoteAddress: ByteArray,
        hostAddress: ByteArray?,
    ): ByteArray? = when (mode) {
        PairingMode.SYNC_BUTTON -> hostAddress
        PairingMode.ONE_TWO -> remoteAddress
    }

    /**
     * The six PIN bytes: the address of [mode] in reverse byte order.
     * Returns null if the needed address is missing or unusable.
     */
    fun pinBytes(
        mode: PairingMode,
        remoteAddress: ByteArray,
        hostAddress: ByteArray?,
    ): ByteArray? {
        val source = addressForMode(mode, remoteAddress, hostAddress) ?: return null
        if (!isUsableAddress(source)) return null
        return source.reversedArray()
    }

    /**
     * The same six bytes as a String, one character per byte, Latin-1.
     *
     * Only the hidden setPin(String) method needs this form. The public
     * setPin(byte[]) method takes the bytes directly, which is safer: a
     * String round trip can damage a byte if the code uses the wrong charset.
     */
    fun pinAsLatin1(pin: ByteArray): String =
        String(pin, Charsets.ISO_8859_1)

    /** The PIN as readable hex, for the log and the screen. */
    fun pinAsHex(pin: ByteArray): String =
        pin.joinToString(" ") { "%02X".format(it) }

    /**
     * How many of the six bytes could be typed on a normal PIN keypad. The
     * answer is almost always 0, which is why a person cannot pair a Wii
     * Remote through the Android Bluetooth settings screen.
     */
    fun typeableBytes(pin: ByteArray): Int =
        pin.count { it.toInt().toChar().isDigit() }
}
