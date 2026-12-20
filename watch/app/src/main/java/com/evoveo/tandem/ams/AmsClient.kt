package com.evoveo.tandem.ams

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MediaState(
    val playerName: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val durationSec: Float? = null,
    val elapsedSec: Float? = null,
    /** elapsedRealtime (ms) when elapsedSec was last reported — for local ticking. */
    val elapsedAtMs: Long = 0L,
    /** 0 paused, 1 playing, 2 rewinding, 3 fast-forwarding. */
    val playbackState: Int = 0,
    val volume: Float? = null,
    val queueIndex: Int? = null,
    val queueCount: Int? = null,
    /** 0 off, 1 one, 2 all. */
    val shuffleMode: Int = 0,
    /** 0 off, 1 one, 2 all. */
    val repeatMode: Int = 0
) {
    val playing: Boolean get() = playbackState == 1

    /** Best estimate of the live playhead position. */
    fun elapsedNow(nowMs: Long = SystemClock.elapsedRealtime()): Float? =
        elapsedSec?.let { e ->
            if (playing) e + (nowMs - elapsedAtMs) / 1000f else e
        }
}

/** AMS session: track metadata + playback control for the iPhone's player. */
class AmsClient(private val remote: (ByteArray) -> Unit) {

    private val _media = MutableStateFlow(MediaState())
    val media: StateFlow<MediaState> = _media.asStateFlow()

    private val _supported = MutableStateFlow<Set<Int>>(emptySet())
    val supported: StateFlow<Set<Int>> = _supported.asStateFlow()

    fun onRemoteCommandUpdate(bytes: ByteArray) {
        _supported.value = bytes.map { it.toInt() and 0xFF }.toSet()
    }

    fun onEntityUpdate(bytes: ByteArray) {
        val u = Ams.parseEntityUpdate(bytes) ?: return
        val m = _media.value
        _media.value = when (u.entity to u.attribute) {
            Ams.ENTITY_PLAYER to Ams.PLAYER_ATTR_NAME -> m.copy(playerName = u.value)
            Ams.ENTITY_PLAYER to Ams.PLAYER_ATTR_PLAYBACK_INFO -> {
                // "state,rate,elapsed" — state: 0 paused, 1 playing, 2 rew, 3 ffwd
                val p = u.value.split(",")
                m.copy(
                    playbackState = p.getOrNull(0)?.toIntOrNull() ?: 0,
                    elapsedSec = p.getOrNull(2)?.toFloatOrNull(),
                    elapsedAtMs = SystemClock.elapsedRealtime()
                )
            }
            Ams.ENTITY_PLAYER to Ams.PLAYER_ATTR_VOLUME ->
                m.copy(volume = u.value.toFloatOrNull())
            Ams.ENTITY_QUEUE to Ams.QUEUE_ATTR_INDEX ->
                m.copy(queueIndex = u.value.toIntOrNull()?.plus(1)) // AMS index is 0-based
            Ams.ENTITY_QUEUE to Ams.QUEUE_ATTR_COUNT ->
                m.copy(queueCount = u.value.toIntOrNull())
            Ams.ENTITY_QUEUE to Ams.QUEUE_ATTR_SHUFFLE ->
                m.copy(shuffleMode = u.value.toIntOrNull() ?: 0)
            Ams.ENTITY_QUEUE to Ams.QUEUE_ATTR_REPEAT ->
                m.copy(repeatMode = u.value.toIntOrNull() ?: 0)
            Ams.ENTITY_TRACK to Ams.TRACK_ATTR_ARTIST -> m.copy(artist = u.value)
            Ams.ENTITY_TRACK to Ams.TRACK_ATTR_ALBUM -> m.copy(album = u.value)
            Ams.ENTITY_TRACK to Ams.TRACK_ATTR_TITLE -> m.copy(title = u.value)
            Ams.ENTITY_TRACK to Ams.TRACK_ATTR_DURATION ->
                m.copy(durationSec = u.value.toFloatOrNull())
            else -> m
        }
    }

    private fun cmd(id: Int) = remote(Ams.remoteCommand(id))
    fun play() = cmd(Ams.CMD_PLAY)
    fun pause() = cmd(Ams.CMD_PAUSE)
    fun toggle() = cmd(Ams.CMD_TOGGLE)
    fun next() = cmd(Ams.CMD_NEXT)
    fun previous() = cmd(Ams.CMD_PREV)
    fun volumeUp() = cmd(Ams.CMD_VOL_UP)
    fun volumeDown() = cmd(Ams.CMD_VOL_DOWN)
    fun advanceShuffle() = cmd(Ams.CMD_ADVANCE_SHUFFLE)
    fun advanceRepeat() = cmd(Ams.CMD_ADVANCE_REPEAT)
    fun skipForward() = cmd(Ams.CMD_SKIP_FWD)
    fun skipBackward() = cmd(Ams.CMD_SKIP_BACK)
    fun like() = cmd(Ams.CMD_LIKE)
}
