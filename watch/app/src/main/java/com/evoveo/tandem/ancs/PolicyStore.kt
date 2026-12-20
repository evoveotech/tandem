package com.evoveo.tandem.ancs

import android.content.Context
import android.content.SharedPreferences

/** SharedPreferences-backed [StringStore] for [NotificationHistory]. */
class PrefsStringStore(
    private val prefs: SharedPreferences,
    private val key: String
) : StringStore {
    override fun load(): String? = prefs.getString(key, null)
    override fun save(s: String) { prefs.edit().putString(key, s).apply() }
}

/**
 * Persists [NotificationPolicy] fields. `current` is rebuilt on every edit;
 * readers (service, UI) always see a consistent snapshot.
 */
class NotificationPolicyStore(private val prefs: SharedPreferences) {

    @Volatile
    var current: NotificationPolicy = load()
        private set

    val blockedApps get() = prefs.getStringSet(KEY_BLOCKED, emptySet()) ?: emptySet()
    val hideContentApps get() = prefs.getStringSet(KEY_HIDE, emptySet()) ?: emptySet()
    val vipKeywords get() = prefs.getStringSet(KEY_VIP, emptySet()) ?: emptySet()
    val vipApps get() = prefs.getStringSet(KEY_VIP_APPS, emptySet()) ?: emptySet()

    val quietHours: QuietHours? get() {
        val s = prefs.getInt(KEY_QUIET_START, -1)
        val e = prefs.getInt(KEY_QUIET_END, -1)
        return if (s >= 0 && e >= 0) QuietHours(s, e) else null
    }

    fun setAppBlocked(appId: String, blocked: Boolean) =
        editSet(KEY_BLOCKED, appId, blocked)

    fun setAppHidden(appId: String, hidden: Boolean) =
        editSet(KEY_HIDE, appId, hidden)

    fun setAppVip(appId: String, vip: Boolean) =
        editSet(KEY_VIP_APPS, appId, vip)

    fun setQuietHours(startMin: Int?, endMin: Int?) {
        prefs.edit().apply {
            if (startMin == null || endMin == null) {
                putInt(KEY_QUIET_START, -1); putInt(KEY_QUIET_END, -1)
            } else {
                putInt(KEY_QUIET_START, startMin); putInt(KEY_QUIET_END, endMin)
            }
        }.apply()
        rebuild()
    }

    fun setVipKeywords(keywords: Set<String>) {
        prefs.edit().putStringSet(KEY_VIP, keywords).apply()
        rebuild()
    }

    private fun editSet(key: String, value: String, add: Boolean) {
        val set = (prefs.getStringSet(key, emptySet()) ?: emptySet()).toMutableSet()
        if (add) set.add(value) else set.remove(value)
        prefs.edit().putStringSet(key, set).apply()
        rebuild()
    }

    private fun rebuild() {
        val focus = current.focusActive
        current = load().also { it.focusActive = focus }
    }

    private fun load(): NotificationPolicy = NotificationPolicy(
        blockedApps = blockedApps,
        quietHours = quietHours,
        vipKeywords = vipKeywords,
        vipApps = vipApps,
        hideContentApps = hideContentApps
    )

    companion object {
        private const val KEY_BLOCKED = "policy_blocked_apps"
        private const val KEY_HIDE = "policy_hide_content"
        private const val KEY_VIP = "policy_vip_keywords"
        private const val KEY_VIP_APPS = "policy_vip_apps"
        private const val KEY_QUIET_START = "policy_quiet_start"
        private const val KEY_QUIET_END = "policy_quiet_end"

        fun get(ctx: Context): NotificationPolicyStore =
            NotificationPolicyStore(ctx.getSharedPreferences("tandem", Context.MODE_PRIVATE))
    }
}
