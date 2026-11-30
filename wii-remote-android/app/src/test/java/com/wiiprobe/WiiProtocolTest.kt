package com.wiiprobe

import com.wiiprobe.protocol.AccelCalibration
import com.wiiprobe.protocol.WiiProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WiiProtocolTest {

    @Test
    fun `set report mode builds A2 12 04 31`() {
        assertArrayEquals(
            byteArrayOf(0xA2.toByte(), 0x12, 0x04, 0x31),
            WiiProtocol.setReportMode(WiiProtocol.MODE_BUTTONS_ACCEL, continuous = true),
        )
    }

    @Test
    fun `a report mode that is not continuous clears bit 2`() {
        assertArrayEquals(
            byteArrayOf(0xA2.toByte(), 0x12, 0x00, 0x30),
            WiiProtocol.setReportMode(WiiProtocol.MODE_BUTTONS, continuous = false),
        )
    }

    @Test
    fun `the motor bit rides in every output report`() {
        assertArrayEquals(
            byteArrayOf(0xA2.toByte(), 0x12, 0x05, 0x31),
            WiiProtocol.setReportMode(0x31, continuous = true, rumble = true),
        )
    }

    @Test
    fun `player lights sit in the high nibble`() {
        assertArrayEquals(
            byteArrayOf(0xA2.toByte(), 0x11, 0x10),
            WiiProtocol.setPlayerLeds(0b0001),
        )
        assertArrayEquals(
            byteArrayOf(0xA2.toByte(), 0x11, 0xF0.toByte()),
            WiiProtocol.setPlayerLeds(0b1111),
        )
    }

    @Test
    fun `the calibration read asks for 10 bytes at 0x16 of the EEPROM`() {
        assertArrayEquals(
            byteArrayOf(0xA2.toByte(), 0x17, 0x00, 0x00, 0x00, 0x16, 0x00, 0x0A),
            WiiProtocol.readMemory(WiiProtocol.EEPROM_CALIBRATION, WiiProtocol.EEPROM_CALIBRATION_SIZE),
        )
    }

    @Test
    fun `a register read sets flag bit 2`() {
        assertArrayEquals(
            byteArrayOf(0xA2.toByte(), 0x17, 0x04, 0xA4.toByte(), 0x00, 0x00, 0x00, 0x06),
            WiiProtocol.readMemory(0xA40000, 6, fromRegisters = true),
        )
    }

    @Test
    fun `button bits match the Linux hid-wiimote driver`() {
        // Byte 1: left 0x01 right 0x02 down 0x04 up 0x08 plus 0x10
        assertEquals(WiiProtocol.BTN_LEFT, WiiProtocol.parseButtons(0x01, 0x00))
        assertEquals(WiiProtocol.BTN_RIGHT, WiiProtocol.parseButtons(0x02, 0x00))
        assertEquals(WiiProtocol.BTN_DOWN, WiiProtocol.parseButtons(0x04, 0x00))
        assertEquals(WiiProtocol.BTN_UP, WiiProtocol.parseButtons(0x08, 0x00))
        assertEquals(WiiProtocol.BTN_PLUS, WiiProtocol.parseButtons(0x10, 0x00))
        // Byte 2: two 0x01 one 0x02 B 0x04 A 0x08 minus 0x10 home 0x80
        assertEquals(WiiProtocol.BTN_TWO, WiiProtocol.parseButtons(0x00, 0x01))
        assertEquals(WiiProtocol.BTN_ONE, WiiProtocol.parseButtons(0x00, 0x02))
        assertEquals(WiiProtocol.BTN_B, WiiProtocol.parseButtons(0x00, 0x04))
        assertEquals(WiiProtocol.BTN_A, WiiProtocol.parseButtons(0x00, 0x08))
        assertEquals(WiiProtocol.BTN_MINUS, WiiProtocol.parseButtons(0x00, 0x10))
        assertEquals(WiiProtocol.BTN_HOME, WiiProtocol.parseButtons(0x00, 0x80))
    }

    @Test
    fun `several buttons together give one value`() {
        val buttons = WiiProtocol.parseButtons(0x10, 0x88)
        assertEquals(0x1088, buttons)
        assertEquals(listOf("A", "Home", "Plus"), WiiProtocol.namesOf(buttons))
    }

    /**
     * Bits 5 and 6 of both button bytes carry accelerometer data, not buttons.
     * If the app did not mask them out, every shake would look like a button.
     */
    @Test
    fun `accelerometer bits never look like buttons`() {
        assertEquals(0, WiiProtocol.parseButtons(0x60, 0x60))
    }

    @Test
    fun `the accelerometer keeps its low bits from the button bytes`() {
        // b1 = 0x60 gives X its two low bits. b2 = 0x60 gives Y and Z one each.
        val payload = byteArrayOf(0x60, 0x60, 0x80.toByte(), 0x40, 0x20)
        val accel = WiiProtocol.parseAccel(payload)!!
        assertEquals(515, accel[0]) // 0x80 shl 2 or 0b11
        assertEquals(258, accel[1]) // 0x40 shl 2 or 0b10
        assertEquals(130, accel[2]) // 0x20 shl 2 or 0b10
    }

    @Test
    fun `a short report gives no accelerometer reading`() {
        assertNull(WiiProtocol.parseAccel(byteArrayOf(0x00, 0x00, 0x00)))
    }

    @Test
    fun `only the modes that carry the accelerometer say so`() {
        assertTrue(WiiProtocol.reportHasAccel(0x31))
        assertTrue(WiiProtocol.reportHasAccel(0x33))
        assertTrue(WiiProtocol.reportHasAccel(0x35))
        assertTrue(WiiProtocol.reportHasAccel(0x37))
        assertFalse(WiiProtocol.reportHasAccel(0x30))
        assertFalse(WiiProtocol.reportHasAccel(0x32))
        assertFalse(WiiProtocol.reportHasAccel(0x20))
    }

    @Test
    fun `a status report gives the battery and the flags`() {
        val payload = byteArrayOf(0x00, 0x00, 0x12, 0x00, 0x00, 0xC0.toByte())
        val status = WiiProtocol.parseStatus(payload)!!
        assertTrue(status.extensionConnected)
        assertFalse(status.batteryLow)
        assertFalse(status.irEnabled)
        assertEquals(1, status.ledMask)
        assertEquals(0xC0, status.batteryRaw)
        assertEquals(100, status.batteryPercent)
    }

    @Test
    fun `a read-data report gives its offset and bytes`() {
        val payload = byteArrayOf(
            0x00, 0x00, 0x90.toByte(), 0x00, 0x16,
            1, 2, 3, 4, 5, 6, 7, 8, 9, 10,
        )
        val read = WiiProtocol.parseReadData(payload)!!
        assertEquals(WiiProtocol.EEPROM_CALIBRATION, read.offset)
        assertEquals(0, read.error)
        assertEquals(10, read.data.size)
        assertEquals(10, read.data[9].toInt())
    }

    @Test
    fun `calibration turns raw counts into g`() {
        val block = byteArrayOf(
            0x80.toByte(), 0x80.toByte(), 0x80.toByte(), 0x00, // zero: 512 each
            0xA0.toByte(), 0xA0.toByte(), 0xA0.toByte(), 0x00, // one g: 640 each
            0x00, 0x00,
        )
        val calibration = AccelCalibration.fromEeprom(block)!!
        assertNotNull(calibration)
        assertArrayEquals(intArrayOf(512, 512, 512), calibration.zero)
        assertArrayEquals(intArrayOf(640, 640, 640), calibration.gravity)
        val g = calibration.toG(intArrayOf(512, 576, 640))
        assertEquals(0.0f, g[0], 0.001f)
        assertEquals(0.5f, g[1], 0.001f)
        assertEquals(1.0f, g[2], 0.001f)
    }

    @Test
    fun `the low bits of the calibration block are used`() {
        val block = byteArrayOf(
            0x80.toByte(), 0x80.toByte(), 0x80.toByte(), 0xFC.toByte(), // +3 on each axis
            0xA0.toByte(), 0xA0.toByte(), 0xA0.toByte(), 0x00,
            0x00, 0x00,
        )
        val calibration = AccelCalibration.fromEeprom(block)!!
        assertArrayEquals(intArrayOf(515, 515, 515), calibration.zero)
    }

    @Test
    fun `a calibration block of zeros is refused`() {
        assertNull(AccelCalibration.fromEeprom(ByteArray(10)))
        assertNull(AccelCalibration.fromEeprom(ByteArray(3)))
    }

    @Test
    fun `the uncalibrated default is marked as a guess`() {
        assertFalse(AccelCalibration.UNCALIBRATED.fromDevice)
    }
}
