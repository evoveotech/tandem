package com.evoveo.bridge.ams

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
    val playing: Boolean = false,
    val volume: Float? = null
)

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
                    playing = p.getOrNull(0)?.toIntOrNull() == 1,
                    elapsedSec = p.getOrNull(2)?.toFloatOrNull()
                )
            }
            Ams.ENTITY_PLAYER to Ams.PLAYER_ATTR_VOLUME ->
                m.copy(volume = u.value.toFloatOrNull())
            Ams.ENTITY_TRACK to Ams.TRACK_ATTR_ARTIST -> m.copy(artist = u.value)
            Ams.ENTITY_TRACK to Ams.TRACK_ATTR_ALBUM -> m.copy(album = u.value)
            Ams.ENTITY_TRACK to Ams.TRACK_ATTR_TITLE -> m.copy(title = u.value)
            Ams.ENTITY_TRACK to Ams.TRACK_ATTR_DURATION ->
                m.copy(durationSec = u.value.toFloatOrNull())
            else -> m
        }
    }

    fun play() = remote(Ams.remoteCommand(Ams.CMD_PLAY))
    fun pause() = remote(Ams.remoteCommand(Ams.CMD_PAUSE))
    fun toggle() = remote(Ams.remoteCommand(Ams.CMD_TOGGLE))
    fun next() = remote(Ams.remoteCommand(Ams.CMD_NEXT))
    fun previous() = remote(Ams.remoteCommand(Ams.CMD_PREV))
    fun volumeUp() = remote(Ams.remoteCommand(Ams.CMD_VOL_UP))
    fun volumeDown() = remote(Ams.remoteCommand(Ams.CMD_VOL_DOWN))
}
