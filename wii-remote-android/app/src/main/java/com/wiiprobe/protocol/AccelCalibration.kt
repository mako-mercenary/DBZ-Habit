package com.wiiprobe.protocol

/**
 * The accelerometer calibration of one Wii Remote.
 *
 * The remote keeps two reference points in its EEPROM at offset 0x16:
 * the reading of each axis at rest with no force on it ([zero]), and the
 * reading of each axis under one g ([gravity]). The app reads the block with
 * [WiiProtocol.readMemory] and builds this object from the answer.
 *
 * Until the read finishes, the app uses [UNCALIBRATED]. The Motion screen
 * says which of the two is in use, so a reading is never shown as calibrated
 * when it is not.
 */
data class AccelCalibration(
    val zero: IntArray,
    val gravity: IntArray,
    val fromDevice: Boolean,
) {
    /**
     * Turns a raw 10-bit axis triple into g. The scale is
     * (raw - zero) / (gravity - zero).
     */
    fun toG(raw: IntArray): FloatArray {
        val out = FloatArray(3)
        for (i in 0..2) {
            val span = gravity[i] - zero[i]
            out[i] = if (span == 0) 0f else (raw[i] - zero[i]).toFloat() / span.toFloat()
        }
        return out
    }

    override fun equals(other: Any?): Boolean =
        other is AccelCalibration && zero.contentEquals(other.zero) &&
            gravity.contentEquals(other.gravity) && fromDevice == other.fromDevice

    override fun hashCode(): Int =
        (zero.contentHashCode() * 31 + gravity.contentHashCode()) * 31 + fromDevice.hashCode()

    companion object {
        /**
         * A rough guess, for use before the EEPROM read answers. The middle of
         * the 10-bit range is 512, and one g is about 100 counts on a remote.
         */
        val UNCALIBRATED = AccelCalibration(
            zero = intArrayOf(512, 512, 512),
            gravity = intArrayOf(612, 612, 612),
            fromDevice = false,
        )

        /**
         * Builds the calibration from the 10-byte EEPROM block at 0x16.
         *
         * Layout:
         *   0..2  zero point of X, Y, Z, high 8 bits
         *   3     the low 2 bits of each zero value, as XXYYZZ00
         *   4..6  one-g point of X, Y, Z, high 8 bits
         *   7     the low 2 bits of each one-g value, as XXYYZZ00
         *   8..9  checksum
         *
         * Returns null if the block is short, or if the numbers cannot be
         * right. A remote with a flat battery answers with zeros, and a zero
         * span would make every reading infinite.
         */
        fun fromEeprom(data: ByteArray): AccelCalibration? {
            if (data.size < 8) return null
            val zero = tenBit(data, 0, 3)
            val gravity = tenBit(data, 4, 7)
            for (i in 0..2) {
                if (gravity[i] - zero[i] <= 0) return null
            }
            return AccelCalibration(zero, gravity, fromDevice = true)
        }

        private fun tenBit(data: ByteArray, start: Int, extraIndex: Int): IntArray {
            val extra = data[extraIndex].toInt() and 0xFF
            return intArrayOf(
                ((data[start].toInt() and 0xFF) shl 2) or ((extra shr 6) and 0x03),
                ((data[start + 1].toInt() and 0xFF) shl 2) or ((extra shr 4) and 0x03),
                ((data[start + 2].toInt() and 0xFF) shl 2) or ((extra shr 2) and 0x03),
            )
        }
    }
}
