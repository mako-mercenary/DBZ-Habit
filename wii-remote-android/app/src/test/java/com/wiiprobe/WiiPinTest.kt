package com.wiiprobe

import com.wiiprobe.bt.PairingMode
import com.wiiprobe.bt.WiiPin
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WiiPinTest {

    private val remote = WiiPin.parseAddress("00:19:1D:AA:BB:CC")!!
    private val host = WiiPin.parseAddress("11:22:33:44:55:66")!!

    @Test
    fun `parses an address with colons`() {
        assertArrayEquals(
            byteArrayOf(0x00, 0x19, 0x1D, 0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte()),
            remote,
        )
    }

    @Test
    fun `parses an address with other separators and no separator`() {
        val expected = WiiPin.parseAddress("00:19:1D:AA:BB:CC")
        assertArrayEquals(expected, WiiPin.parseAddress("00-19-1D-AA-BB-CC"))
        assertArrayEquals(expected, WiiPin.parseAddress("00191daabbcc"))
        assertArrayEquals(expected, WiiPin.parseAddress("00.19.1d.aa.bb.cc"))
    }

    @Test
    fun `refuses text that is not an address`() {
        assertNull(WiiPin.parseAddress(null))
        assertNull(WiiPin.parseAddress(""))
        assertNull(WiiPin.parseAddress("00:19:1D:AA:BB"))
        assertNull(WiiPin.parseAddress("00:19:1D:AA:BB:CC:DD"))
        assertNull(WiiPin.parseAddress("zz:19:1D:AA:BB:CC"))
    }

    @Test
    fun `formats an address in upper case with colons`() {
        assertEquals("00:19:1D:AA:BB:CC", WiiPin.formatAddress(remote))
    }

    @Test
    fun `rejects the placeholder address that Android gives to apps`() {
        val placeholder = WiiPin.parseAddress(WiiPin.ANDROID_PLACEHOLDER_ADDRESS)
        assertFalse(WiiPin.isUsableAddress(placeholder))
        assertFalse(WiiPin.isUsableAddress(WiiPin.parseAddress("00:00:00:00:00:00")))
        assertTrue(WiiPin.isUsableAddress(remote))
    }

    /**
     * The 1+2 mode uses the address of the remote. The PIN is that address in
     * reverse byte order.
     */
    @Test
    fun `one plus two mode uses the address of the remote, reversed`() {
        val pin = WiiPin.pinBytes(PairingMode.ONE_TWO, remote, host)!!
        assertArrayEquals(
            byteArrayOf(0xCC.toByte(), 0xBB.toByte(), 0xAA.toByte(), 0x1D, 0x19, 0x00),
            pin,
        )
        assertEquals("CC BB AA 1D 19 00", WiiPin.pinAsHex(pin))
    }

    /** The SYNC-button mode uses the address of the phone, reversed. */
    @Test
    fun `sync button mode uses the address of the host, reversed`() {
        val pin = WiiPin.pinBytes(PairingMode.SYNC_BUTTON, remote, host)!!
        assertArrayEquals(
            byteArrayOf(0x66, 0x55, 0x44, 0x33, 0x22, 0x11),
            pin,
        )
    }

    @Test
    fun `sync button mode gives no PIN without the host address`() {
        assertNull(WiiPin.pinBytes(PairingMode.SYNC_BUTTON, remote, null))
        val placeholder = WiiPin.parseAddress(WiiPin.ANDROID_PLACEHOLDER_ADDRESS)
        assertNull(WiiPin.pinBytes(PairingMode.SYNC_BUTTON, remote, placeholder))
    }

    @Test
    fun `one plus two mode needs no host address`() {
        assertArrayEquals(
            WiiPin.pinBytes(PairingMode.ONE_TWO, remote, host),
            WiiPin.pinBytes(PairingMode.ONE_TWO, remote, null),
        )
    }

    /** Latin-1 keeps one byte per character, so the six bytes survive. */
    @Test
    fun `the latin-1 form keeps every byte`() {
        val pin = WiiPin.pinBytes(PairingMode.ONE_TWO, remote, null)!!
        val text = WiiPin.pinAsLatin1(pin)
        assertEquals(6, text.length)
        assertArrayEquals(pin, text.toByteArray(Charsets.ISO_8859_1))
    }

    /**
     * This test states the reason the app exists: a person cannot type the
     * PIN of a Wii Remote on a keypad.
     */
    @Test
    fun `almost none of the PIN is typeable`() {
        val pin = WiiPin.pinBytes(PairingMode.ONE_TWO, remote, null)!!
        assertEquals(0, WiiPin.typeableBytes(pin))
    }
}
