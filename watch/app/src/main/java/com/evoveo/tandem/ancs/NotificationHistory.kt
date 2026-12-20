package com.evoveo.tandem.ancs

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Minimal load/save string backing — SharedPreferences on device, fake in tests. */
interface StringStore {
    fun load(): String?
    fun save(s: String)
}

data class HistoryEntry(
    val uid: Long,
    val appId: String?,
    val appName: String?,
    val title: String?,
    val message: String?,
    val receivedAt: Long
)

/**
 * Bounded notification history, newest first. Persisted as escaped
 * tab-separated lines — no JSON dependency, survives process death.
 */
class NotificationHistory(
    private val store: StringStore,
    private val cap: Int = 100
) {
    private val _entries = MutableStateFlow(loadEntries())
    val entries: StateFlow<List<HistoryEntry>> = _entries.asStateFlow()

    fun record(n: PhoneNotification) {
        val e = HistoryEntry(
            uid = n.uid, appId = n.appId, appName = n.appName,
            title = n.title, message = n.message, receivedAt = n.receivedAt
        )
        _entries.value = (listOf(e) + _entries.value.filterNot { it.uid == e.uid })
            .take(cap)
        persist()
    }

    fun clear() {
        _entries.value = emptyList()
        persist()
    }

    private fun persist() {
        store.save(_entries.value.joinToString("\n") { e ->
            listOf(
                e.uid.toString(),
                esc(e.appId), esc(e.appName), esc(e.title), esc(e.message),
                e.receivedAt.toString()
            ).joinToString("\t")
        })
    }

    private fun loadEntries(): List<HistoryEntry> =
        store.load()
            ?.lineSequence()
            ?.filter { it.isNotEmpty() }
            ?.mapNotNull { line ->
                val f = line.split('\t')
                if (f.size < 6) return@mapNotNull null
                HistoryEntry(
                    uid = f[0].toLongOrNull() ?: return@mapNotNull null,
                    appId = unesc(f[1]), appName = unesc(f[2]),
                    title = unesc(f[3]), message = unesc(f[4]),
                    receivedAt = f[5].toLongOrNull() ?: 0L
                )
            }
            ?.take(cap)
            ?.toList()
            ?: emptyList()

    private fun esc(s: String?): String =
        s?.replace("\\", "\\\\")?.replace("\t", "\\t")?.replace("\n", "\\n") ?: ""

    private fun unesc(s: String): String? {
        if (s.isEmpty()) return null
        val out = StringBuilder()
        var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    't' -> out.append('\t')
                    'n' -> out.append('\n')
                    '\\' -> out.append('\\')
                    else -> { out.append(s[i]); i++; continue }
                }
                i += 2
            } else {
                out.append(s[i]); i++
            }
        }
        return out.toString()
    }
}
