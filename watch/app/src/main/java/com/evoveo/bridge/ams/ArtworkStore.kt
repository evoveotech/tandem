package com.evoveo.bridge.ams

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream

/**
 * Reassembles album-art JPEGs pushed by the iOS app over the Bridge channel.
 * iOS sends the image in contiguous notify chunks; a lone 0xFF frame ends it.
 */
object ArtworkStore {

    private const val TAG = "ArtworkStore"
    private const val MAX_CACHE = 24

    private val _artwork = MutableStateFlow<Bitmap?>(null)
    val artwork: StateFlow<Bitmap?> = _artwork.asStateFlow()

    private val cache = LinkedHashMap<String, Bitmap>(MAX_CACHE, 0.75f, true)
    private var buffer = ByteArrayOutputStream()
    private var receiving = false
    private var currentKey: String? = null
    private var lastRequest: String? = null

    /** Called when track metadata changes; only requests what we don't have. */
    fun requestIfNeeded(requester: (String, String) -> Unit, title: String?, artist: String?) {
        if (title.isNullOrBlank()) { _artwork.value = null; lastRequest = null; return }
        val key = "${artist.orEmpty()}|$title"
        cache[key]?.let { _artwork.value = it; return }
        if (key == lastRequest) return
        lastRequest = key
        currentKey = key
        _artwork.value = null   // don't show the previous track's art
        buffer = ByteArrayOutputStream(); receiving = false
        requester(title, artist.orEmpty())
    }

    /** Frames are [index:1][jpeg chunk...]; a lone 0xFF ends the image. */
    fun onFrame(frame: ByteArray) {
        if (frame.size == 1 && frame[0] == 0xFF.toByte()) {
            if (receiving) {
                val bytes = buffer.toByteArray()
                buffer = ByteArrayOutputStream(); receiving = false
                val bmp = runCatching {
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull()
                if (bmp != null) {
                    currentKey?.let { key ->
                        if (cache.size >= MAX_CACHE) cache.remove(cache.keys.first())
                        cache[key] = bmp
                    }
                    _artwork.value = bmp
                    Log.i(TAG, "artwork decoded: ${bytes.size} B")
                } else {
                    Log.w(TAG, "artwork decode failed (${bytes.size} B)")
                }
            }
            return
        }
        if (frame.size < 2) return
        if (!receiving) { buffer = ByteArrayOutputStream(); receiving = true }
        buffer.write(frame, 1, frame.size - 1)
    }

    fun reset() {
        buffer = ByteArrayOutputStream(); receiving = false
        lastRequest = null; _artwork.value = null
    }
}
