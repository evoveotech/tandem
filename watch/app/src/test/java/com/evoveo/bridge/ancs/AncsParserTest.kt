package com.evoveo.bridge.ancs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AncsParserTest {

    @Test
    fun `parses 8-byte notification source event`() {
        // EventID=0 (added), flags=0x08 (positive action), cat=1 (incoming call),
        // count=1, UID=0x04030201
        val bytes = byteArrayOf(0, 0x08, 1, 1, 0x01, 0x02, 0x03, 0x04)
        val ev = AncsEvent.parse(bytes)
        assertNotNull(ev)
        assertEquals(Ancs.EVENT_ADDED, ev!!.eventId)
        assertEquals(Ancs.CAT_INCOMING_CALL, ev.categoryId)
        assertTrue(ev.hasPositiveAction)
        assertTrue(ev.isCallRelated)
        assertEquals(0x04030201L, ev.uid)
    }

    @Test
    fun `rejects short frame`() {
        assertNull(AncsEvent.parse(byteArrayOf(0, 1, 2)))
    }

    private fun notifAttrsResponse(uid: Long, attrs: List<Triple<Int, ByteArray, Boolean>>): ByteArray {
        var out = byteArrayOf(0, // CMD_GET_NOTIFICATION_ATTRIBUTES
            (uid and 0xFF).toByte(), ((uid shr 8) and 0xFF).toByte(),
            ((uid shr 16) and 0xFF).toByte(), ((uid shr 24) and 0xFF).toByte())
        for ((id, value, _) in attrs) {
            out += byteArrayOf(id.toByte(), (value.size and 0xFF).toByte(),
                ((value.size shr 8) and 0xFF).toByte()) + value
        }
        return out
    }

    private val allAttrs = setOf(
        Ancs.ATTR_APP_ID, Ancs.ATTR_TITLE, Ancs.ATTR_SUBTITLE,
        Ancs.ATTR_MESSAGE, Ancs.ATTR_DATE,
        Ancs.ATTR_POSITIVE_LABEL, Ancs.ATTR_NEGATIVE_LABEL
    )

    private fun fullResponse(uid: Long): ByteArray = notifAttrsResponse(uid, listOf(
        Triple(Ancs.ATTR_APP_ID, "com.apple.MobileSMS".toByteArray(), true),
        Triple(Ancs.ATTR_TITLE, "Hardik".toByteArray(), true),
        Triple(Ancs.ATTR_SUBTITLE, byteArrayOf(), true),
        Triple(Ancs.ATTR_MESSAGE, "see you at 7".toByteArray(), true),
        Triple(Ancs.ATTR_DATE, "20261219T183000".toByteArray(), true),
        Triple(Ancs.ATTR_POSITIVE_LABEL, "Reply".toByteArray(), true),
        Triple(Ancs.ATTR_NEGATIVE_LABEL, "Dismiss".toByteArray(), true),
    ))

    @Test
    fun `assembles notification attributes in one fragment`() {
        val asm = AttributeAssembler(allAttrs)
        val r = asm.feed(fullResponse(42))
        assertNotNull(r)
        assertEquals(42L, r!!.uid)
        assertEquals("com.apple.MobileSMS", r.appId)
        assertEquals("Hardik", r.title)
        assertEquals("see you at 7", r.message)
        assertEquals("Dismiss", r.negativeLabel)
    }

    @Test
    fun `assembles fragmented attribute response`() {
        val asm = AttributeAssembler(allAttrs)
        val full = fullResponse(7)
        // Split mid-attribute to simulate BLE MTU fragmentation
        val cut = full.size / 2
        assertNull(asm.feed(full.copyOfRange(0, cut)))
        val r = asm.feed(full.copyOfRange(cut, full.size))
        assertNotNull(r)
        assertEquals(7L, r!!.uid)
        assertEquals("see you at 7", r.message)
    }

    @Test
    fun `parses app attributes response`() {
        val asm = AttributeAssembler(setOf(Ancs.APP_ATTR_DISPLAY_NAME))
        val resp = byteArrayOf(1) + "com.apple.MobileSMS".toByteArray() + byteArrayOf(0) +
            byteArrayOf(Ancs.APP_ATTR_DISPLAY_NAME.toByte(), 8, 0) + "Messages".toByteArray()
        val r = asm.feedAppAttrs(resp)
        assertNotNull(r)
        assertEquals("com.apple.MobileSMS", r!!.appId)
        assertEquals("Messages", r.displayName)
    }
}
