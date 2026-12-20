package com.evoveo.tandem.ancs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lynio-parity policy: per-app mute, quiet hours (overnight wrap), VIP
 * keywords, Focus/DND suppression, hide-content. Pure logic, no Android deps.
 */
class NotificationPolicyTest {

    private fun notif(
        appId: String? = "com.x",
        appName: String? = "X",
        title: String? = "hi",
        message: String? = "yo",
        category: Int = Ancs.CAT_OTHER
    ) = PhoneNotification(
        uid = 1, appId = appId, appName = appName, title = title,
        subtitle = null, message = message, categoryId = category,
        hasPositiveAction = false, hasNegativeAction = false
    )

    @Test
    fun `default policy alerts everything`() {
        val p = NotificationPolicy()
        assertEquals(AlertDecision.ALERT, p.decide(notif(), minuteOfDay = 780))
    }

    @Test
    fun `blocked app is suppressed`() {
        val p = NotificationPolicy(blockedApps = setOf("com.x"))
        assertEquals(AlertDecision.SUPPRESS, p.decide(notif(), minuteOfDay = 780))
    }

    @Test
    fun `quiet hours suppress inside window`() {
        val p = NotificationPolicy(quietHours = QuietHours(startMin = 22 * 60, endMin = 7 * 60))
        assertEquals(AlertDecision.SUPPRESS, p.decide(notif(), minuteOfDay = 23 * 60))
    }

    @Test
    fun `quiet hours alert outside window`() {
        val p = NotificationPolicy(quietHours = QuietHours(startMin = 22 * 60, endMin = 7 * 60))
        assertEquals(AlertDecision.ALERT, p.decide(notif(), minuteOfDay = 12 * 60))
    }

    @Test
    fun `overnight window boundaries`() {
        val q = QuietHours(startMin = 22 * 60, endMin = 7 * 60)
        assertTrue(q.isActive(22 * 60))       // start inclusive
        assertTrue(q.isActive(6 * 60 + 59))   // just before end
        assertFalse(q.isActive(7 * 60))       // end exclusive
        assertFalse(q.isActive(21 * 60 + 59)) // just before start
    }

    @Test
    fun `same-day window`() {
        val q = QuietHours(startMin = 13 * 60, endMin = 14 * 60)
        assertFalse(q.isActive(12 * 60))
        assertTrue(q.isActive(13 * 60 + 30))
        assertFalse(q.isActive(14 * 60))
    }

    @Test
    fun `vip keyword bypasses quiet hours`() {
        val p = NotificationPolicy(
            quietHours = QuietHours(22 * 60, 7 * 60),
            vipKeywords = setOf("urgent")
        )
        val n = notif(message = "URGENT: server down")
        assertEquals(AlertDecision.ALERT, p.decide(n, minuteOfDay = 23 * 60))
    }

    @Test
    fun `vip keyword matches title and app name case-insensitively`() {
        val p = NotificationPolicy(vipKeywords = setOf("mom"))
        assertEquals(
            AlertDecision.ALERT,
            p.decide(notif(title = "Mom calling"), minuteOfDay = 12 * 60)
        )
    }

    @Test
    fun `blocked app beats vip keyword`() {
        val p = NotificationPolicy(
            blockedApps = setOf("com.x"),
            vipKeywords = setOf("urgent")
        )
        val n = notif(message = "urgent stuff")
        assertEquals(AlertDecision.SUPPRESS, p.decide(n, minuteOfDay = 12 * 60))
    }

    @Test
    fun `focus active suppresses non-vip`() {
        val p = NotificationPolicy()
        p.focusActive = true
        assertEquals(AlertDecision.SUPPRESS, p.decide(notif(), minuteOfDay = 12 * 60))
    }

    @Test
    fun `focus active does not suppress vip`() {
        val p = NotificationPolicy(vipKeywords = setOf("mom"))
        p.focusActive = true
        assertEquals(
            AlertDecision.ALERT,
            p.decide(notif(title = "mom"), minuteOfDay = 12 * 60)
        )
    }

    @Test
    fun `calls always alert even during focus and quiet hours`() {
        val p = NotificationPolicy(quietHours = QuietHours(0, 24 * 60))
        p.focusActive = true
        val call = notif(category = Ancs.CAT_INCOMING_CALL)
        val active = notif(category = Ancs.CAT_ACTIVE_CALL)
        assertEquals(AlertDecision.ALERT, p.decide(call, minuteOfDay = 100))
        assertEquals(AlertDecision.ALERT, p.decide(active, minuteOfDay = 100))
    }

    @Test
    fun `hide content applies per app`() {
        val p = NotificationPolicy(hideContentApps = setOf("com.x"))
        assertFalse(p.showContent(notif()))
        assertTrue(p.showContent(notif(appId = "com.y")))
    }

    @Test
    fun `vip app bypasses quiet hours and focus`() {
        val p = NotificationPolicy(
            quietHours = QuietHours(0, 24 * 60),
            vipApps = setOf("com.x")
        )
        p.focusActive = true
        assertEquals(AlertDecision.ALERT, p.decide(notif(), minuteOfDay = 100))
    }

    @Test
    fun `vip app does not bypass blocked`() {
        val p = NotificationPolicy(
            blockedApps = setOf("com.x"),
            vipApps = setOf("com.x")
        )
        assertEquals(AlertDecision.SUPPRESS, p.decide(notif(), minuteOfDay = 100))
    }

    @Test
    fun `null quiet hours means disabled`() {
        val p = NotificationPolicy(quietHours = null)
        assertEquals(AlertDecision.ALERT, p.decide(notif(), minuteOfDay = 0))
    }
}
