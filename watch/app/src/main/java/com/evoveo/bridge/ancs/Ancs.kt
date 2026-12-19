package com.evoveo.bridge.ancs

/** ANCS protocol identifiers and the 8-byte Notification Source event. */
object Ancs {
    const val EVENT_ADDED = 0
    const val EVENT_MODIFIED = 1
    const val EVENT_REMOVED = 2

    const val FLAG_SILENT = 0x01
    const val FLAG_IMPORTANT = 0x02
    const val FLAG_PRE_EXISTING = 0x04
    const val FLAG_POSITIVE_ACTION = 0x08
    const val FLAG_NEGATIVE_ACTION = 0x10

    const val CAT_OTHER = 0
    const val CAT_INCOMING_CALL = 1
    const val CAT_MISSED_CALL = 2
    const val CAT_VOICEMAIL = 3
    const val CAT_SOCIAL = 4
    const val CAT_SCHEDULE = 5
    const val CAT_EMAIL = 6
    const val CAT_NEWS = 7
    const val CAT_HEALTH = 8
    const val CAT_BUSINESS = 9
    const val CAT_LOCATION = 10
    const val CAT_ENTERTAINMENT = 11
    const val CAT_ACTIVE_CALL = 12 // undocumented, iOS 13+

    const val CMD_GET_NOTIFICATION_ATTRIBUTES = 0
    const val CMD_GET_APP_ATTRIBUTES = 1
    const val CMD_PERFORM_NOTIFICATION_ACTION = 2

    const val ATTR_APP_ID = 0
    const val ATTR_TITLE = 1
    const val ATTR_SUBTITLE = 2
    const val ATTR_MESSAGE = 3
    const val ATTR_MESSAGE_SIZE = 4
    const val ATTR_DATE = 5
    const val ATTR_POSITIVE_LABEL = 6
    const val ATTR_NEGATIVE_LABEL = 7

    const val APP_ATTR_DISPLAY_NAME = 0

    const val ACTION_POSITIVE = 0
    const val ACTION_NEGATIVE = 1
}

data class AncsEvent(
    val eventId: Int,
    val flags: Int,
    val categoryId: Int,
    val categoryCount: Int,
    val uid: Long
) {
    val isAdded get() = eventId == Ancs.EVENT_ADDED
    val isModified get() = eventId == Ancs.EVENT_MODIFIED
    val isRemoved get() = eventId == Ancs.EVENT_REMOVED
    val hasPositiveAction get() = flags and Ancs.FLAG_POSITIVE_ACTION != 0
    val hasNegativeAction get() = flags and Ancs.FLAG_NEGATIVE_ACTION != 0
    val isSilent get() = flags and Ancs.FLAG_SILENT != 0
    val isCallRelated get() =
        categoryId == Ancs.CAT_INCOMING_CALL || categoryId == Ancs.CAT_ACTIVE_CALL

    companion object {
        /** 8-byte Notification Source frame, all fields little-endian. */
        fun parse(b: ByteArray): AncsEvent? {
            if (b.size < 8) return null
            val uid = (b[4].toLong() and 0xFF) or
                ((b[5].toLong() and 0xFF) shl 8) or
                ((b[6].toLong() and 0xFF) shl 16) or
                ((b[7].toLong() and 0xFF) shl 24)
            return AncsEvent(
                eventId = b[0].toInt() and 0xFF,
                flags = b[1].toInt() and 0xFF,
                categoryId = b[2].toInt() and 0xFF,
                categoryCount = b[3].toInt() and 0xFF,
                uid = uid
            )
        }
    }
}
