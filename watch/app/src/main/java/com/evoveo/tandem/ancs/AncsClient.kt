package com.evoveo.tandem.ancs

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

data class PhoneNotification(
    val uid: Long,
    val appId: String?,
    val appName: String?,
    val title: String?,
    val subtitle: String?,
    val message: String?,
    val categoryId: Int,
    val hasPositiveAction: Boolean,
    val hasNegativeAction: Boolean,
    val positiveLabel: String? = null,
    val negativeLabel: String? = null,
    val receivedAt: Long = System.currentTimeMillis()
)

/**
 * ANCS session: turns Notification Source events + Data Source attribute
 * responses into phone-notification models, and sends actions back.
 */
class AncsClient(private val controlPoint: (ByteArray) -> Unit) {

    private val _notifications = MutableStateFlow<List<PhoneNotification>>(emptyList())
    val notifications: StateFlow<List<PhoneNotification>> = _notifications.asStateFlow()

    private val _incomingCall = MutableSharedFlow<PhoneNotification>(extraBufferCapacity = 4)
    val incomingCall: SharedFlow<PhoneNotification> = _incomingCall.asSharedFlow()

    private val _callEnded = MutableSharedFlow<Long>(extraBufferCapacity = 4)
    val callEnded: SharedFlow<Long> = _callEnded.asSharedFlow()

    private val _removed = MutableSharedFlow<Long>(extraBufferCapacity = 32)
    val removed: SharedFlow<Long> = _removed.asSharedFlow()

    private val flagsByUid = mutableMapOf<Long, AncsEvent>()
    private val appNames = mutableMapOf<String, String>()

    // Data Source responses arrive in request order — FIFO of assemblers.
    private sealed class Pending {
        class Notif(val uid: Long) : Pending()
        class App(val uid: Long) : Pending()
    }
    private val pending = ArrayDeque<Pending>()
    private val notifAsm = AttributeAssembler(
        setOf(
            Ancs.ATTR_APP_ID, Ancs.ATTR_TITLE, Ancs.ATTR_SUBTITLE,
            Ancs.ATTR_MESSAGE, Ancs.ATTR_DATE,
            Ancs.ATTR_POSITIVE_LABEL, Ancs.ATTR_NEGATIVE_LABEL
        )
    )
    private val appAsm = AttributeAssembler(setOf(Ancs.APP_ATTR_DISPLAY_NAME))

    fun onNotificationSource(bytes: ByteArray) {
        val ev = AncsEvent.parse(bytes) ?: return
        when {
            ev.isRemoved -> {
                flagsByUid.remove(ev.uid)
                _notifications.value = _notifications.value.filterNot { it.uid == ev.uid }
                _removed.tryEmit(ev.uid)
                if (ev.isCallRelated) _callEnded.tryEmit(ev.uid)
            }
            ev.isAdded || ev.isModified -> {
                flagsByUid[ev.uid] = ev
                pending.addLast(Pending.Notif(ev.uid))
                controlPoint(getAttributesRequest(ev.uid))
            }
        }
    }

    fun onDataSource(bytes: ByteArray) {
        val head = pending.firstOrNull() ?: return
        when (head) {
            is Pending.Notif -> notifAsm.feed(bytes)?.let { attrs ->
                pending.removeFirst()
                handleAttributes(head.uid, attrs)
            }
            is Pending.App -> appAsm.feedAppAttrs(bytes)?.let { app ->
                pending.removeFirst()
                app.displayName?.let { appNames[app.appId] = it }
                // Attach the resolved name to the notification that asked.
                _notifications.value = _notifications.value.map { n ->
                    if (n.uid == head.uid) n.copy(appName = app.displayName) else n
                }
            }
        }
    }

    private fun handleAttributes(uid: Long, a: NotificationAttributes) {
        val ev = flagsByUid[uid]
        val n = PhoneNotification(
            uid = uid,
            appId = a.appId,
            appName = a.appId?.let { appNames[it] },
            title = a.title,
            subtitle = a.subtitle,
            message = a.message,
            categoryId = ev?.categoryId ?: Ancs.CAT_OTHER,
            hasPositiveAction = ev?.hasPositiveAction ?: false,
            hasNegativeAction = ev?.hasNegativeAction ?: false,
            positiveLabel = a.positiveLabel,
            negativeLabel = a.negativeLabel
        )
        _notifications.value = listOf(n) + _notifications.value.filterNot { it.uid == uid }
        _notifications.value = _notifications.value.take(50)

        if (n.appId != null && n.appId !in appNames) {
            pending.addLast(Pending.App(uid))
            controlPoint(getAppAttributesRequest(n.appId))
        }
        if (ev?.isCallRelated == true) _incomingCall.tryEmit(n)
    }

    /** Dismiss on iPhone (negative action) or accept/answer (positive). */
    fun performAction(uid: Long, positive: Boolean) {
        controlPoint(
            byteArrayOf(
                Ancs.CMD_PERFORM_NOTIFICATION_ACTION.toByte(),
                (uid and 0xFF).toByte(),
                ((uid shr 8) and 0xFF).toByte(),
                ((uid shr 16) and 0xFF).toByte(),
                ((uid shr 24) and 0xFF).toByte(),
                (if (positive) Ancs.ACTION_POSITIVE else Ancs.ACTION_NEGATIVE).toByte()
            )
        )
    }

    fun clear() {
        _notifications.value = emptyList()
        flagsByUid.clear()
        pending.clear()
        notifAsm.reset(); appAsm.reset()
    }

    private fun getAttributesRequest(uid: Long): ByteArray {
        fun attr(id: Int, maxLen: Int? = null) =
            byteArrayOf(id.toByte()) +
                (maxLen?.let { byteArrayOf((it and 0xFF).toByte(), (it shr 8).toByte()) }
                    ?: byteArrayOf())
        return byteArrayOf(
            Ancs.CMD_GET_NOTIFICATION_ATTRIBUTES.toByte(),
            (uid and 0xFF).toByte(), ((uid shr 8) and 0xFF).toByte(),
            ((uid shr 16) and 0xFF).toByte(), ((uid shr 24) and 0xFF).toByte()
        ) + attr(Ancs.ATTR_APP_ID) + attr(Ancs.ATTR_TITLE, 256) +
            attr(Ancs.ATTR_SUBTITLE, 128) + attr(Ancs.ATTR_MESSAGE, 512) +
            attr(Ancs.ATTR_DATE) + attr(Ancs.ATTR_POSITIVE_LABEL, 64) +
            attr(Ancs.ATTR_NEGATIVE_LABEL, 64)
    }

    private fun getAppAttributesRequest(appId: String): ByteArray =
        byteArrayOf(Ancs.CMD_GET_APP_ATTRIBUTES.toByte()) +
            appId.toByteArray(Charsets.UTF_8) + byteArrayOf(0) +
            byteArrayOf(Ancs.APP_ATTR_DISPLAY_NAME.toByte())
}
