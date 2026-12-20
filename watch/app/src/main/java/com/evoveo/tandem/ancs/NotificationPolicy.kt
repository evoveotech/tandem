package com.evoveo.tandem.ancs

/**
 * Minute-of-day half-open window [startMin, endMin). When start > end the
 * window wraps midnight (22:00 → 07:00).
 */
data class QuietHours(val startMin: Int, val endMin: Int) {
    fun isActive(minuteOfDay: Int): Boolean =
        if (startMin <= endMin) minuteOfDay in startMin until endMin
        else minuteOfDay >= startMin || minuteOfDay < endMin
}

enum class AlertDecision { ALERT, SUPPRESS }

/**
 * Lynio-parity alert policy for ANCS notifications.
 *
 * Order of precedence: calls always alert → blocked app suppresses →
 * VIP keywords bypass quiet/focus → quiet hours / Focus suppress → alert.
 * `focusActive` is driven by the iOS Focus-sync status channel.
 */
class NotificationPolicy(
    val blockedApps: Set<String> = emptySet(),
    val quietHours: QuietHours? = null,
    val vipKeywords: Set<String> = emptySet(),
    val vipApps: Set<String> = emptySet(),
    val hideContentApps: Set<String> = emptySet()
) {
    /** Set by Focus/DND sync from the iPhone (status payload 0x02). */
    @Volatile
    var focusActive: Boolean = false

    fun isVip(n: PhoneNotification): Boolean =
        (n.appId != null && n.appId in vipApps) ||
        vipKeywords.any { kw ->
            listOfNotNull(n.title, n.subtitle, n.message, n.appName, n.appId)
                .any { it.contains(kw, ignoreCase = true) }
        }

    fun decide(n: PhoneNotification, minuteOfDay: Int): AlertDecision {
        if (n.categoryId == Ancs.CAT_INCOMING_CALL ||
            n.categoryId == Ancs.CAT_ACTIVE_CALL
        ) return AlertDecision.ALERT
        if (n.appId != null && n.appId in blockedApps) return AlertDecision.SUPPRESS
        if (isVip(n)) return AlertDecision.ALERT
        if (focusActive || quietHours?.isActive(minuteOfDay) == true) {
            return AlertDecision.SUPPRESS
        }
        return AlertDecision.ALERT
    }

    fun showContent(n: PhoneNotification): Boolean =
        n.appId == null || n.appId !in hideContentApps
}
