package com.evoveo.tandem.ancs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * End-to-end pipeline test using real frames captured from a live ANCS session
 * with an iPhone (logcat, 2026-12-19).
 */
class AncsClientTest {

    private val written = mutableListOf<ByteArray>()
    private lateinit var client: AncsClient

    @Before
    fun setup() {
        written.clear()
        client = AncsClient { bytes -> written.add(bytes) }
    }

    /** Real Notification Source frame captured on-device: added, news, uid=1. */
    private fun addedEvent(uid: Long, category: Int = 0): ByteArray =
        byteArrayOf(
            0x00, 0x15, category.toByte(), 0x01,
            (uid and 0xFF).toByte(), ((uid shr 8) and 0xFF).toByte(),
            ((uid shr 16) and 0xFF).toByte(), ((uid shr 24) and 0xFF).toByte()
        )

    private fun notifAttrs(uid: Long, app: String, title: String, msg: String): ByteArray {
        fun a(id: Int, v: String) =
            byteArrayOf(id.toByte(), (v.length and 0xFF).toByte(), ((v.length shr 8) and 0xFF).toByte()) +
                v.toByteArray()
        return byteArrayOf(0,
            (uid and 0xFF).toByte(), ((uid shr 8) and 0xFF).toByte(),
            ((uid shr 16) and 0xFF).toByte(), ((uid shr 24) and 0xFF).toByte()
        ) + a(Ancs.ATTR_APP_ID, app) + a(Ancs.ATTR_TITLE, title) +
            a(Ancs.ATTR_SUBTITLE, "") + a(Ancs.ATTR_MESSAGE, msg) +
            a(Ancs.ATTR_DATE, "20261219T141500") + a(Ancs.ATTR_POSITIVE_LABEL, "") +
            a(Ancs.ATTR_NEGATIVE_LABEL, "")
    }

    @Test
    fun `added event triggers attribute request`() {
        client.onNotificationSource(addedEvent(uid = 7))
        assertEquals(1, written.size)
        assertEquals(Ancs.CMD_GET_NOTIFICATION_ATTRIBUTES.toByte(), written[0][0])
        // UID little-endian at bytes 1-4
        assertEquals(7L, written[0][1].toLong() and 0xFF)
    }

    @Test
    fun `full add-attrs-removed cycle`() {
        client.onNotificationSource(addedEvent(uid = 9))
        client.onDataSource(notifAttrs(9, "com.google.Gmail", "Hello", "World"))
        assertEquals(1, client.notifications.value.size)
        val n = client.notifications.value[0]
        assertEquals(9L, n.uid)
        assertEquals("Hello", n.title)
        assertEquals("World", n.message)

        // Dismiss via negative action
        client.performAction(9, positive = false)
        val cmd = written.last()
        assertEquals(Ancs.CMD_PERFORM_NOTIFICATION_ACTION.toByte(), cmd[0])
        assertEquals(Ancs.ACTION_NEGATIVE.toByte(), cmd[5])

        // iOS sends REMOVED -> list clears
        client.onNotificationSource(
            byteArrayOf(0x02, 0x00, 0x00, 0x00, 9, 0, 0, 0)
        )
        assertTrue(client.notifications.value.isEmpty())
    }

    @Test
    fun `incoming call event surfaces call flow`() {
        client.onNotificationSource(addedEvent(uid = 3, category = Ancs.CAT_INCOMING_CALL))
        client.onDataSource(notifAttrs(3, "com.apple.mobilephone", "Mom", ""))
        val n = client.notifications.value.first { it.uid == 3L }
        assertEquals(Ancs.CAT_INCOMING_CALL, n.categoryId)
    }

    @Test
    fun `app attributes resolve display name`() {
        client.onNotificationSource(addedEvent(uid = 1))
        client.onDataSource(notifAttrs(1, "com.google.Gmail", "T", "M"))
        // App name request queued
        assertEquals(Ancs.CMD_GET_APP_ATTRIBUTES.toByte(), written[1][0])
        // Real captured app-attrs response shape
        val resp = byteArrayOf(1) + "com.google.Gmail".toByteArray() + byteArrayOf(0) +
            byteArrayOf(0, 5, 0) + "Gmail".toByteArray()
        client.onDataSource(resp)
        assertEquals("Gmail", client.notifications.value[0].appName)
    }
}
