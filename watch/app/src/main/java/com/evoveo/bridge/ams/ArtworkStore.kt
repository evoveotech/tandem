package com.evoveo.bridge.ams

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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

    private val scope = CoroutineScope(Dispatchers.Default)

    private var streamKey: String? = null

    /**
     * Frame protocol on the artwork characteristic:
     *  - 0xFE + "title|artist"   stream header — names the track the image
     *    belongs to, so late/aborted streams can't be cached under the
     *    wrong (now-current) track.
     *  - 0x00..0xNN + jpeg bytes indexed chunks
     *  - 0xFF                   end of image (or "not found")
     */
    fun onFrame(frame: ByteArray) {
        if (frame.isEmpty()) return
        when {
            frame[0] == 0xFE.toByte() && frame.size > 1 -> {
                val q = String(frame, 1, frame.size - 1, Charsets.UTF_8)
                // iOS echoes "title|artist"; cache key is "artist|title".
                val p = q.split('|', limit = 2)
                streamKey = "${p.getOrElse(1) { "" }}|${p.getOrElse(0) { "" }}"
                buffer = ByteArrayOutputStream()
                receiving = true
            }
            frame.size == 1 && frame[0] == 0xFF.toByte() -> {
                val bytes = buffer.toByteArray()
                val key = streamKey
                buffer = ByteArrayOutputStream(); receiving = false; streamKey = null
                if (bytes.isNotEmpty()) decodeAndPublish(bytes, key)
            }
            frame.size < 2 -> Unit
            else -> {
                // Index-0 frame while a partial stream is buffered = the
                // previous image was abandoned mid-flight; start clean.
                if (frame[0] == 0.toByte() && receiving && buffer.size() > 0) {
                    buffer = ByteArrayOutputStream()
                }
                if (!receiving) { buffer = ByteArrayOutputStream(); receiving = true }
                buffer.write(frame, 1, frame.size - 1)
            }
        }
    }

    /** Decode + frost off the main thread; BLE callbacks run on it. */
    private fun decodeAndPublish(bytes: ByteArray, key: String?) {
        scope.launch {
            val bmp = runCatching {
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?.let { frost(it) }
            }.getOrNull()
            if (bmp == null) {
                Log.w(TAG, "artwork decode failed (${bytes.size} B)")
                return@launch
            }
            if (key != null) {
                if (cache.size >= MAX_CACHE) cache.remove(cache.keys.first())
                cache[key] = bmp
            }
            // Only display if this image still matches the current track.
            if (key == null || key == currentKey) _artwork.value = bmp
            Log.i(TAG, "artwork decoded: ${bytes.size} B")
        }
    }

    /**
     * Produces the frosted backdrop: downscale hard, then a box blur — a small
     * blurred bitmap is cheap to store and the GPU does zero work per frame.
     */
    private fun frost(src: Bitmap): Bitmap {
        val w = (src.width / 3).coerceAtMost(150).coerceAtLeast(1)
        val h = (src.height / 3).coerceAtMost(150).coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(src, w, h, true)
        if (src != small && !src.isRecycled) src.recycle()
        return boxBlur(small, radius = 6)
    }

    /** Two-pass box blur on the pixel array — plenty smooth at this size. */
    private fun boxBlur(bmp: Bitmap, radius: Int): Bitmap {
        val w = bmp.width; val h = bmp.height
        val px = IntArray(w * h); bmp.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h); val out = IntArray(w * h)
        val r = radius.coerceAtLeast(1)
        for (pass in 0 until 2) {
            val horizontal = pass == 0
            val srcArr = if (pass == 0) px else tmp
            val dstArr = if (pass == 0) tmp else out
            for (y in 0 until h) {
                for (x in 0 until w) {
                    var a = 0; var rr = 0; var g = 0; var b = 0; var n = 0
                    for (k in -r..r) {
                        val sx = if (horizontal) (x + k).coerceIn(0, w - 1) else x
                        val sy = if (horizontal) y else (y + k).coerceIn(0, h - 1)
                        val c = srcArr[sy * w + sx]
                        a += c ushr 24; rr += (c shr 16) and 0xFF
                        g += (c shr 8) and 0xFF; b += c and 0xFF; n++
                    }
                    dstArr[y * w + x] =
                        ((a / n) shl 24) or ((rr / n) shl 16) or ((g / n) shl 8) or (b / n)
                }
            }
        }
        return Bitmap.createBitmap(out, w, h, bmp.config ?: Bitmap.Config.ARGB_8888)
    }

    fun reset() {
        buffer = ByteArrayOutputStream(); receiving = false
        streamKey = null; lastRequest = null; _artwork.value = null
    }
}
