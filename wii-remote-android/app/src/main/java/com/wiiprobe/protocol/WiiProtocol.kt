package com.wiiprobe.protocol

/**
 * The HID protocol of the Wii Remote (RVL-CNT-01).
 *
 * The remote is a Bluetooth HID device with a vendor report set. It carries
 * HID reports over two L2CAP channels:
 *
 *   PSM 0x11  HID control
 *   PSM 0x13  HID interrupt  (all of the useful traffic)
 *
 * Every packet on the interrupt channel starts with an HIDP header byte:
 *
 *   0xA1  DATA, input    (remote -> phone)
 *   0xA2  DATA, output   (phone -> remote)
 *
 * The byte after the header is the report number.
 *
 * The layouts below agree with the Linux kernel driver hid-wiimote, which is
 * the reference the app was written against:
 *   drivers/hid/hid-wiimote-core.c, handler_keys() and handler_accel().
 */
object WiiProtocol {

    // ---- L2CAP ----------------------------------------------------------
    const val PSM_HID_CONTROL = 0x11
    const val PSM_HID_INTERRUPT = 0x13

    // ---- HIDP header ----------------------------------------------------
    const val HIDP_DATA_INPUT = 0xA1
    const val HIDP_DATA_OUTPUT = 0xA2

    // ---- Output reports (phone -> remote) -------------------------------
    const val OUT_RUMBLE = 0x10
    const val OUT_PLAYER_LEDS = 0x11
    const val OUT_REPORT_MODE = 0x12
    const val OUT_IR_ENABLE = 0x13
    const val OUT_SPEAKER_ENABLE = 0x14
    const val OUT_STATUS_REQUEST = 0x15
    const val OUT_WRITE_MEMORY = 0x16
    const val OUT_READ_MEMORY = 0x17
    const val OUT_IR_ENABLE_2 = 0x1A

    // ---- Input reports (remote -> phone) --------------------------------
    const val IN_STATUS = 0x20
    const val IN_READ_DATA = 0x21
    const val IN_ACK = 0x22
    const val IN_BUTTONS = 0x30
    const val IN_BUTTONS_ACCEL = 0x31
    const val IN_BUTTONS_EXT8 = 0x32
    const val IN_BUTTONS_ACCEL_IR12 = 0x33
    const val IN_BUTTONS_EXT19 = 0x34
    const val IN_BUTTONS_ACCEL_EXT16 = 0x35
    const val IN_BUTTONS_IR10_EXT9 = 0x36
    const val IN_BUTTONS_ACCEL_IR10_EXT6 = 0x37

    /** The EEPROM offset of the accelerometer calibration block. */
    const val EEPROM_CALIBRATION = 0x0016
    const val EEPROM_CALIBRATION_SIZE = 10

    // ---- Buttons --------------------------------------------------------
    //
    // Two bytes carry the buttons. The app joins them into one 16-bit value:
    //     value = (first byte shl 8) or (second byte)
    //
    // Bits 5 and 6 of both bytes do not hold buttons. They hold the low bits
    // of the accelerometer, so [parseButtons] removes them.

    const val BTN_TWO = 0x0001
    const val BTN_ONE = 0x0002
    const val BTN_B = 0x0004
    const val BTN_A = 0x0008
    const val BTN_MINUS = 0x0010
    const val BTN_HOME = 0x0080
    const val BTN_LEFT = 0x0100
    const val BTN_RIGHT = 0x0200
    const val BTN_DOWN = 0x0400
    const val BTN_UP = 0x0800
    const val BTN_PLUS = 0x1000

    /** The buttons in the order the Buttons screen shows them. */
    val BUTTON_NAMES: List<Pair<String, Int>> = listOf(
        "Up" to BTN_UP,
        "Down" to BTN_DOWN,
        "Left" to BTN_LEFT,
        "Right" to BTN_RIGHT,
        "A" to BTN_A,
        "B" to BTN_B,
        "1" to BTN_ONE,
        "2" to BTN_TWO,
        "Minus" to BTN_MINUS,
        "Home" to BTN_HOME,
        "Plus" to BTN_PLUS,
    )

    /** Mask of the bits of the first button byte that are buttons. */
    private const val BUTTON_MASK_BYTE_1 = 0x1F

    /** Mask of the bits of the second button byte that are buttons. */
    private const val BUTTON_MASK_BYTE_2 = 0x9F

    // ---- Report-mode values --------------------------------------------
    /** Buttons only, two bytes per report. */
    const val MODE_BUTTONS = IN_BUTTONS

    /** Buttons and accelerometer, five bytes per report. This app uses it. */
    const val MODE_BUTTONS_ACCEL = IN_BUTTONS_ACCEL

    // =====================================================================
    // Output report builders. Each one returns a full L2CAP payload, header
    // byte included, ready to write to the interrupt channel.
    // =====================================================================

    /**
     * Sets which input report the remote sends.
     *
     * @param continuous true: the remote sends a report at about 100 Hz.
     *        false: the remote sends a report only when something changes.
     *        The accelerometer always changes, so motion needs true.
     * @param rumble the motor state. Every output report carries it in bit 0,
     *        so each command must repeat the current motor state or the motor
     *        stops.
     */
    fun setReportMode(mode: Int, continuous: Boolean, rumble: Boolean = false): ByteArray =
        byteArrayOf(
            HIDP_DATA_OUTPUT.toByte(),
            OUT_REPORT_MODE.toByte(),
            (((if (continuous) 0x04 else 0x00) or rumbleBit(rumble))).toByte(),
            mode.toByte(),
        )

    /**
     * Sets the four player lights.
     *
     * @param mask bits 0 to 3 for light 1 to light 4.
     */
    fun setPlayerLeds(mask: Int, rumble: Boolean = false): ByteArray =
        byteArrayOf(
            HIDP_DATA_OUTPUT.toByte(),
            OUT_PLAYER_LEDS.toByte(),
            (((mask and 0x0F) shl 4) or rumbleBit(rumble)).toByte(),
        )

    /** Turns the motor on or off without any other change. */
    fun setRumble(rumble: Boolean): ByteArray =
        byteArrayOf(HIDP_DATA_OUTPUT.toByte(), OUT_RUMBLE.toByte(), rumbleBit(rumble).toByte())

    /** Asks for a status report (0x20), which carries the battery level. */
    fun requestStatus(rumble: Boolean = false): ByteArray =
        byteArrayOf(HIDP_DATA_OUTPUT.toByte(), OUT_STATUS_REQUEST.toByte(), rumbleBit(rumble).toByte())

    /**
     * Asks the remote to read its own memory. The answer comes back as one or
     * more 0x21 reports.
     *
     * The command holds a 32-bit address. The top byte is a flag field, and
     * the low 24 bits are the offset.
     *
     * @param fromRegisters false reads the EEPROM, true reads the control
     *        registers of the extension and camera hardware.
     */
    fun readMemory(offset: Int, size: Int, fromRegisters: Boolean = false, rumble: Boolean = false): ByteArray =
        byteArrayOf(
            HIDP_DATA_OUTPUT.toByte(),
            OUT_READ_MEMORY.toByte(),
            ((if (fromRegisters) 0x04 else 0x00) or rumbleBit(rumble)).toByte(),
            ((offset shr 16) and 0xFF).toByte(),
            ((offset shr 8) and 0xFF).toByte(),
            (offset and 0xFF).toByte(),
            ((size shr 8) and 0xFF).toByte(),
            (size and 0xFF).toByte(),
        )

    private fun rumbleBit(rumble: Boolean) = if (rumble) 0x01 else 0x00

    // =====================================================================
    // Input report parsing
    // =====================================================================

    /**
     * Joins the two button bytes and removes the two accelerometer bits in
     * each byte.
     */
    fun parseButtons(byte1: Int, byte2: Int): Int =
        ((byte1 and BUTTON_MASK_BYTE_1) shl 8) or (byte2 and BUTTON_MASK_BYTE_2)

    /** The names of the buttons that are down in [buttons]. */
    fun namesOf(buttons: Int): List<String> =
        BUTTON_NAMES.filter { (buttons and it.second) != 0 }.map { it.first }

    /**
     * Reads the 10-bit accelerometer axes out of a report that carries them.
     *
     * X keeps all 10 bits. Y and Z keep 9 bits, so their lowest bit is always
     * 0. The extra low bits live in the two button bytes:
     *
     *   X low 2 bits: bits 5 and 6 of button byte 1
     *   Y extra bit:  bit 5 of button byte 2
     *   Z extra bit:  bit 6 of button byte 2
     *
     * @param payload the report after the header byte and the report number.
     */
    fun parseAccel(payload: ByteArray): IntArray? {
        if (payload.size < 5) return null
        val b1 = payload[0].toInt() and 0xFF
        val b2 = payload[1].toInt() and 0xFF
        val x = ((payload[2].toInt() and 0xFF) shl 2) or ((b1 shr 5) and 0x03)
        val y = ((payload[3].toInt() and 0xFF) shl 2) or ((b2 shr 4) and 0x02)
        val z = ((payload[4].toInt() and 0xFF) shl 2) or ((b2 shr 5) and 0x02)
        return intArrayOf(x, y, z)
    }

    /** True if report [id] carries the three accelerometer bytes. */
    fun reportHasAccel(id: Int): Boolean = id == IN_BUTTONS_ACCEL ||
        id == IN_BUTTONS_ACCEL_IR12 ||
        id == IN_BUTTONS_ACCEL_EXT16 ||
        id == IN_BUTTONS_ACCEL_IR10_EXT6

    /** True if report [id] starts with the two button bytes. */
    fun reportHasButtons(id: Int): Boolean = id == IN_STATUS ||
        id == IN_READ_DATA ||
        id == IN_ACK ||
        (id in IN_BUTTONS..IN_BUTTONS_ACCEL_IR10_EXT6)

    /** The battery level and the flags out of a 0x20 status report. */
    fun parseStatus(payload: ByteArray): StatusReport? {
        if (payload.size < 6) return null
        val flags = payload[2].toInt() and 0xFF
        return StatusReport(
            buttons = parseButtons(payload[0].toInt() and 0xFF, payload[1].toInt() and 0xFF),
            batteryLow = (flags and 0x01) != 0,
            extensionConnected = (flags and 0x02) != 0,
            speakerEnabled = (flags and 0x04) != 0,
            irEnabled = (flags and 0x08) != 0,
            ledMask = (flags shr 4) and 0x0F,
            batteryRaw = payload[5].toInt() and 0xFF,
        )
    }

    /** The address, length and bytes out of a 0x21 read-data report. */
    fun parseReadData(payload: ByteArray): ReadDataReport? {
        if (payload.size < 5) return null
        val sizeMinusOne = (payload[2].toInt() shr 4) and 0x0F
        val error = payload[2].toInt() and 0x0F
        val offset = ((payload[3].toInt() and 0xFF) shl 8) or (payload[4].toInt() and 0xFF)
        val count = sizeMinusOne + 1
        val data = payload.copyOfRange(5, minOf(payload.size, 5 + count))
        return ReadDataReport(offset = offset, error = error, data = data)
    }
}

/** A 0x20 status report. */
data class StatusReport(
    val buttons: Int,
    val batteryLow: Boolean,
    val extensionConnected: Boolean,
    val speakerEnabled: Boolean,
    val irEnabled: Boolean,
    val ledMask: Int,
    val batteryRaw: Int,
) {
    /**
     * The battery as a percentage. A full set of fresh cells reads about 0xC0,
     * so the app divides by that value and not by 0xFF.
     */
    val batteryPercent: Int = ((batteryRaw * 100) / 0xC0).coerceIn(0, 100)
}

/** A 0x21 read-data report. [error] is 0 when the read worked. */
data class ReadDataReport(
    val offset: Int,
    val error: Int,
    val data: ByteArray,
) {
    override fun equals(other: Any?): Boolean =
        other is ReadDataReport && offset == other.offset && error == other.error &&
            data.contentEquals(other.data)

    override fun hashCode(): Int = (offset * 31 + error) * 31 + data.contentHashCode()
}
