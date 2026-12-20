package com.evoveo.bridge.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickReplyTest {

    @Test
    fun `sms and whatsapp bundle ids map to their channels`() {
        assertEquals("sms", QuickReply.channelFor("com.apple.MobileSMS"))
        assertEquals("whatsapp", QuickReply.channelFor("net.whatsapp.WhatsApp"))
    }

    @Test
    fun `non-messaging apps get no reply channel`() {
        assertNull(QuickReply.channelFor("com.apple.mobilemail"))
        assertNull(QuickReply.channelFor("com.burbn.instagram"))
        assertNull(QuickReply.channelFor(null))
    }

    @Test
    fun `canned replies are non-empty short strings`() {
        assertTrue(QuickReply.canned.isNotEmpty())
        assertTrue(QuickReply.canned.all { it.length <= 30 })
    }
}
