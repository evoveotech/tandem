package com.evoveo.bridge.ams

/** Apple Media Service protocol. */
object Ams {
    // Remote Command IDs (written to Remote Command characteristic)
    const val CMD_PLAY = 0
    const val CMD_PAUSE = 1
    const val CMD_TOGGLE = 2
    const val CMD_NEXT = 3
    const val CMD_PREV = 4
    const val CMD_VOL_UP = 5
    const val CMD_VOL_DOWN = 6
    const val CMD_ADVANCE_REPEAT = 7
    const val CMD_ADVANCE_SHUFFLE = 8
    const val CMD_SKIP_FWD = 9
    const val CMD_SKIP_BACK = 10
    const val CMD_LIKE = 11
    const val CMD_DISLIKE = 12

    // Entity IDs
    const val ENTITY_PLAYER = 0
    const val ENTITY_QUEUE = 1
    const val ENTITY_TRACK = 2

    // Player attributes
    const val PLAYER_ATTR_NAME = 0
    const val PLAYER_ATTR_PLAYBACK_INFO = 1
    const val PLAYER_ATTR_VOLUME = 2

    // Queue attributes
    const val QUEUE_ATTR_INDEX = 0
    const val QUEUE_ATTR_COUNT = 1
    const val QUEUE_ATTR_SHUFFLE = 2
    const val QUEUE_ATTR_REPEAT = 3

    // Track attributes
    const val TRACK_ATTR_ARTIST = 0
    const val TRACK_ATTR_ALBUM = 1
    const val TRACK_ATTR_TITLE = 2
    const val TRACK_ATTR_DURATION = 3

    // Entity Update flag: high bit = value truncated
    const val FLAG_TRUNCATED = 0x80

    fun remoteCommand(id: Int) = byteArrayOf(id.toByte())

    /** Write to Entity Attribute to subscribe: EntityID + list of AttributeIDs. */
    fun entitySubscription(entity: Int, vararg attrs: Int) =
        byteArrayOf(entity.toByte()) + attrs.map { it.toByte() }.toByteArray()

    data class EntityUpdate(
        val entity: Int,
        val attribute: Int,
        val truncated: Boolean,
        val value: String
    )

    /** Entity Update frame: EntityID(1) + AttributeID(1) + Flags(1) + UTF8 value. */
    fun parseEntityUpdate(b: ByteArray): EntityUpdate? {
        if (b.size < 3) return null
        val flags = b[2].toInt() and 0xFF
        return EntityUpdate(
            entity = b[0].toInt() and 0xFF,
            attribute = b[1].toInt() and 0xFF,
            truncated = flags and FLAG_TRUNCATED != 0,
            value = String(b, 3, b.size - 3, Charsets.UTF_8)
        )
    }
}
