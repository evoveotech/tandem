package com.evoveo.bridge.ancs

import java.io.ByteArrayOutputStream

data class NotificationAttributes(
    val uid: Long,
    val appId: String?,
    val title: String?,
    val subtitle: String?,
    val message: String?,
    val date: String?,
    val positiveLabel: String?,
    val negativeLabel: String?
)

data class AppAttributes(
    val appId: String,
    val displayName: String?
)

/**
 * Reassembles Data Source fragments. iOS may split an attribute response across
 * several GATT notifications; we buffer until every requested attribute arrives.
 */
class AttributeAssembler(private val expectedAttrs: Set<Int>) {

    private val buffer = ByteArrayOutputStream()
    private var commandId = -1
    private var uid = -1L
    private var appId: String? = null
    private var headerDone = false
    private val attributes = linkedMapOf<Int, ByteArray>()

    fun reset() {
        buffer.reset()
        commandId = -1
        uid = -1L
        appId = null
        headerDone = false
        attributes.clear()
    }

    /** Feed one GATT notification payload. Returns parsed attrs when complete. */
    fun feed(data: ByteArray): NotificationAttributes? {
        buffer.write(data)
        parseBuffer()
        if (commandId == Ancs.CMD_GET_NOTIFICATION_ATTRIBUTES &&
            attributes.keys.containsAll(expectedAttrs)
        ) {
            return NotificationAttributes(
                uid = uid,
                appId = string(Ancs.ATTR_APP_ID),
                title = string(Ancs.ATTR_TITLE),
                subtitle = string(Ancs.ATTR_SUBTITLE),
                message = string(Ancs.ATTR_MESSAGE),
                date = string(Ancs.ATTR_DATE),
                positiveLabel = string(Ancs.ATTR_POSITIVE_LABEL),
                negativeLabel = string(Ancs.ATTR_NEGATIVE_LABEL)
            ).also { reset() }
        }
        return null
    }

    /** Feed fragments for a GetAppAttributes response. */
    fun feedAppAttrs(data: ByteArray): AppAttributes? {
        buffer.write(data)
        parseBuffer()
        if (commandId == Ancs.CMD_GET_APP_ATTRIBUTES && appId != null &&
            attributes.keys.containsAll(expectedAttrs)
        ) {
            return AppAttributes(
                appId = appId!!,
                displayName = string(Ancs.APP_ATTR_DISPLAY_NAME)
            ).also { reset() }
        }
        return null
    }

    private fun parseBuffer() {
        var bytes = buffer.toByteArray()
        var offset = 0

        if (!headerDone) {
            if (bytes.isEmpty()) return
            commandId = bytes[0].toInt() and 0xFF
            offset = 1
            when (commandId) {
                Ancs.CMD_GET_NOTIFICATION_ATTRIBUTES -> {
                    if (bytes.size < 5) return
                    uid = (bytes[1].toLong() and 0xFF) or
                        ((bytes[2].toLong() and 0xFF) shl 8) or
                        ((bytes[3].toLong() and 0xFF) shl 16) or
                        ((bytes[4].toLong() and 0xFF) shl 24)
                    offset = 5
                }
                Ancs.CMD_GET_APP_ATTRIBUTES -> {
                    val end = bytes.indexOf(0, 1)
                    if (end < 0) return
                    appId = String(bytes, 1, end - 1, Charsets.UTF_8)
                    offset = end + 1
                }
                else -> { reset(); return }
            }
            headerDone = true
            bytes = bytes.copyOfRange(offset, bytes.size)
            offset = 0
        }

        var consumed = 0
        while (offset + 3 <= bytes.size) {
            val attrId = bytes[offset].toInt() and 0xFF
            val len = (bytes[offset + 1].toInt() and 0xFF) or
                ((bytes[offset + 2].toInt() and 0xFF) shl 8)
            if (offset + 3 + len > bytes.size) break
            attributes[attrId] = bytes.copyOfRange(offset + 3, offset + 3 + len)
            offset += 3 + len
            consumed = offset
        }

        // Keep unparsed remainder for the next fragment.
        val rest = bytes.copyOfRange(consumed, bytes.size)
        buffer.reset()
        buffer.write(rest)
    }

    private fun string(attrId: Int): String? =
        attributes[attrId]?.let { String(it, Charsets.UTF_8).ifBlank { null } }

    private fun ByteArray.indexOf(value: Byte, from: Int): Int {
        for (i in from until size) if (this[i] == value) return i
        return -1
    }
}
