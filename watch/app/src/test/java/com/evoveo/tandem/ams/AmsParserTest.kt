package com.evoveo.tandem.ams

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

class AmsParserTest {

    @Test
    fun `parses entity update`() {
        val b = byteArrayOf(2, 2, 0) + "Song".toByteArray()
        val u = Ams.parseEntityUpdate(b)
        assertNotNull(u)
        assertEquals(2, u!!.entity)
        assertEquals(2, u.attribute)
        assertFalse(u.truncated)
        assertEquals("Song", u.value)
    }

    @Test
    fun `parses truncated flag`() {
        val b = byteArrayOf(0, 1, 0x80.toByte()) + "x".toByteArray()
        assertEquals(true, Ams.parseEntityUpdate(b)!!.truncated)
    }

    @Test
    fun `entity subscription encoding`() {
        val b = Ams.entitySubscription(Ams.ENTITY_TRACK, 0, 1, 2, 3)
        assertEquals(listOf<Byte>(2, 0, 1, 2, 3), b.toList())
    }
}
