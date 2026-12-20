package com.evoveo.tandem.ancs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeStringStore(var backing: String? = null) : StringStore {
    override fun load(): String? = backing
    override fun save(s: String) { backing = s }
}

class NotificationHistoryTest {

    private fun notif(uid: Long, msg: String = "m$uid") = PhoneNotification(
        uid = uid, appId = "com.x", appName = "X", title = "t$uid",
        subtitle = null, message = msg, categoryId = Ancs.CAT_OTHER,
        hasPositiveAction = false, hasNegativeAction = false
    )

    @Test
    fun `records newest first`() {
        val h = NotificationHistory(FakeStringStore())
        h.record(notif(1)); h.record(notif(2))
        assertEquals(listOf(2L, 1L), h.entries.value.map { it.uid })
    }

    @Test
    fun `same uid replaces old entry`() {
        val h = NotificationHistory(FakeStringStore())
        h.record(notif(1)); h.record(notif(2)); h.record(notif(1))
        assertEquals(listOf(1L, 2L), h.entries.value.map { it.uid })
        assertEquals(2, h.entries.value.size)
    }

    @Test
    fun `bounded at cap`() {
        val h = NotificationHistory(FakeStringStore(), cap = 5)
        repeat(8) { h.record(notif(it.toLong())) }
        assertEquals(5, h.entries.value.size)
        assertEquals(7L, h.entries.value.first().uid)
        assertEquals(3L, h.entries.value.last().uid)
    }

    @Test
    fun `persists and reloads`() {
        val store = FakeStringStore()
        val h1 = NotificationHistory(store)
        h1.record(notif(1)); h1.record(notif(2))

        val h2 = NotificationHistory(store)
        assertEquals(listOf(2L, 1L), h2.entries.value.map { it.uid })
        assertEquals("t2", h2.entries.value.first().title)
    }

    @Test
    fun `fields with tabs and newlines round-trip`() {
        val store = FakeStringStore()
        NotificationHistory(store).record(
            PhoneNotification(
                uid = 9, appId = "com\tx", appName = "X",
                title = "line1\nline2", subtitle = null,
                message = "a\tb\\c", categoryId = 0,
                hasPositiveAction = false, hasNegativeAction = false
            )
        )
        val e = NotificationHistory(store).entries.value.single()
        assertEquals("com\tx", e.appId)
        assertEquals("line1\nline2", e.title)
        assertEquals("a\tb\\c", e.message)
    }

    @Test
    fun `clear empties and persists`() {
        val store = FakeStringStore()
        val h = NotificationHistory(store)
        h.record(notif(1)); h.clear()
        assertTrue(h.entries.value.isEmpty())
        assertTrue(NotificationHistory(store).entries.value.isEmpty())
    }

    @Test
    fun `corrupt store data does not throw`() {
        val h = NotificationHistory(FakeStringStore("garbage\nnot\ta\tnumber"))
        assertTrue(h.entries.value.isEmpty())
    }
}
