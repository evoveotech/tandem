package com.evoveo.tandem.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/**
 * ANCS carries only the iOS bundle identifier, never artwork — so we render
 * brand-coloured glyphs ourselves. One renderer feeds both the watch
 * notification shade (`largeIcon`) and the in-app alerts list.
 */
object AppIcons {

    enum class Glyph {
        PHONE, CHAT, MAIL, CALENDAR, VIDEO, PIN, CAMERA, MUSIC, SPOTIFY,
        CLOCK, LIST, HEART, HOME, WEATHER, COMPASS, PLAY, LETTER
    }

    data class Spec(val glyph: Glyph, val bgColor: Int, val fgColor: Int = Color.WHITE)

    private val fallbackPalette = intArrayOf(
        0xFFEF5350.toInt(), 0xFFAB47BC.toInt(), 0xFF5C6BC0.toInt(),
        0xFF26A69A.toInt(), 0xFFFFA726.toInt(), 0xFF66BB6A.toInt(),
    )

    private val specs: List<Pair<Set<String>, Spec>> = listOf(
        setOf("com.apple.mobilephone", "com.apple.InCallService") to
            Spec(Glyph.PHONE, 0xFF34C759.toInt()),
        setOf("com.apple.MobileSMS", "com.apple.Messages") to
            Spec(Glyph.CHAT, 0xFF34C759.toInt()),
        setOf("net.whatsapp.WhatsApp", "net.whatsapp.WhatsAppSMB") to
            Spec(Glyph.CHAT, 0xFF25D366.toInt()),
        setOf("com.tencent.xin") to Spec(Glyph.CHAT, 0xFF07C160.toInt()),
        setOf("com.facebook.Messenger") to Spec(Glyph.CHAT, 0xFF0084FF.toInt()),
        setOf("com.apple.mobilemail", "com.microsoft.Office.Outlook") to
            Spec(Glyph.MAIL, 0xFF2196F3.toInt()),
        setOf("com.google.Gmail") to Spec(Glyph.MAIL, 0xFFEA4335.toInt()),
        setOf("com.apple.mobilecal") to Spec(Glyph.CALENDAR, 0xFFF5F5F5.toInt(), 0xFF1C1C1E.toInt()),
        setOf("com.apple.facetime") to Spec(Glyph.VIDEO, 0xFF32D74B.toInt()),
        setOf("com.apple.Maps", "com.google.Maps") to Spec(Glyph.PIN, 0xFF1EB0E9.toInt()),
        setOf("com.burbn.instagram") to Spec(Glyph.CAMERA, 0xFFE1306C.toInt()),
        setOf("com.facebook.Facebook") to Spec(Glyph.LETTER, 0xFF1877F2.toInt()),
        setOf("com.toyopagroup.picaboo") to Spec(Glyph.LETTER, 0xFFFFFC00.toInt(), 0xFF1C1C1E.toInt()),
        setOf("com.atebits.Tweetie2", "com.twitter.iphone") to Spec(Glyph.LETTER, 0xFF000000.toInt()),
        setOf("com.zhiliaoapp.musically") to Spec(Glyph.MUSIC, 0xFF010101.toInt()),
        setOf("com.spotify.client", "com.apple.Music") to Spec(Glyph.SPOTIFY, 0xFF1DB954.toInt()),
        setOf("com.google.ios.youtube") to Spec(Glyph.PLAY, 0xFFFF0000.toInt()),
        setOf("com.apple.mobiletimer", "com.apple.NanoAlarm", "com.apple.NanoClock") to
            Spec(Glyph.CLOCK, 0xFF000000.toInt()),
        setOf("com.apple.reminders") to Spec(Glyph.LIST, 0xFFF5F5F5.toInt(), 0xFF1C1C1E.toInt()),
        setOf("com.apple.Health", "com.apple.NanoHeartRate", "com.apple.HeartRate") to
            Spec(Glyph.HEART, 0xFFF5F5F5.toInt(), 0xFFFF2D55.toInt()),
        setOf("com.apple.home", "com.apple.Home") to Spec(Glyph.HOME, 0xFFFF9500.toInt()),
        setOf("com.apple.weather") to Spec(Glyph.WEATHER, 0xFF1EB0E9.toInt()),
        setOf("com.apple.Safari", "com.apple.compass") to Spec(Glyph.COMPASS, 0xFF2196F3.toInt()),
        setOf("com.tinyspeck.chatlyio") to Spec(Glyph.LETTER, 0xFF611F69.toInt()),
        setOf("com.linkedin.LinkedIn") to Spec(Glyph.LETTER, 0xFF0A66C2.toInt()),
    )

    private val byId: Map<String, Spec> =
        specs.flatMap { (ids, spec) -> ids.map { it to spec } }.toMap()

    fun specFor(appId: String?): Spec =
        byId[appId] ?: Spec(
            Glyph.LETTER,
            fallbackPalette[((appId?.hashCode() ?: 0) and Int.MAX_VALUE) % fallbackPalette.size],
        )

    private val cache = object : LinkedHashMap<String, Bitmap>(32, 0.75f, true) {
        override fun removeEldestEntry(e: Map.Entry<String, Bitmap>?) = size > 48
    }

    /** Rounded-square brand icon, like an iOS app icon. */
    @Synchronized
    fun bitmap(appId: String?, appName: String? = null, size: Int = 96): Bitmap =
        cache.getOrPut("$appId|$appName|$size") { render(specFor(appId), appName, size) }

    private fun render(spec: Spec, appName: String?, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val f = size.toFloat()

        c.drawRoundRect(RectF(0f, 0f, f, f), f * 0.24f, f * 0.24f, fill(spec.bgColor))
        when (spec.glyph) {
            Glyph.LETTER -> drawLetter(c, f, appName ?: "?", spec.fgColor)
            Glyph.PHONE -> drawPhone(c, f, spec.fgColor)
            Glyph.CHAT -> drawChat(c, f, spec.fgColor)
            Glyph.MAIL -> drawMail(c, f, spec)
            Glyph.CALENDAR -> drawCalendar(c, f, spec)
            Glyph.VIDEO -> drawVideo(c, f, spec.fgColor)
            Glyph.PIN -> drawPin(c, f, spec.fgColor)
            Glyph.CAMERA -> drawCamera(c, f, spec.fgColor)
            Glyph.MUSIC -> drawNote(c, f, spec.fgColor)
            Glyph.SPOTIFY -> drawSpotify(c, f, spec.fgColor)
            Glyph.CLOCK -> drawClock(c, f, spec.fgColor)
            Glyph.LIST -> drawList(c, f, spec.fgColor)
            Glyph.HEART -> drawHeart(c, f, spec.fgColor)
            Glyph.HOME -> drawHome(c, f, spec.fgColor)
            Glyph.WEATHER -> drawWeather(c, f, spec.fgColor)
            Glyph.COMPASS -> drawCompass(c, f, spec.fgColor)
            Glyph.PLAY -> drawPlay(c, f, spec.fgColor)
        }
        return bmp
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
    }

    // ------------------------------------------------------------- glyph art

    private fun drawLetter(c: Canvas, f: Float, name: String, fg: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = f * 0.52f
            typeface = android.graphics.Typeface.create(
                android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD
            )
            textAlign = Paint.Align.CENTER
        }
        val y = f / 2f - (p.descent() + p.ascent()) / 2f
        c.drawText(name.first().uppercaseChar().toString(), f / 2f, y, p)
    }

    private fun drawPhone(c: Canvas, f: Float, fg: Int) {
        c.save()
        c.rotate(-45f, f / 2f, f / 2f)
        val p = fill(fg)
        c.drawRoundRect(RectF(f * 0.38f, f * 0.2f, f * 0.62f, f * 0.8f), f * 0.1f, f * 0.1f, p)
        c.drawCircle(f * 0.5f, f * 0.28f, f * 0.16f, p)
        c.drawCircle(f * 0.5f, f * 0.72f, f * 0.16f, p)
        c.restore()
    }

    private fun drawChat(c: Canvas, f: Float, fg: Int) {
        val p = fill(fg)
        c.drawOval(RectF(f * 0.18f, f * 0.2f, f * 0.82f, f * 0.68f), p)
        val tail = Path().apply {
            moveTo(f * 0.3f, f * 0.6f); lineTo(f * 0.28f, f * 0.82f); lineTo(f * 0.48f, f * 0.65f)
            close()
        }
        c.drawPath(tail, p)
    }

    private fun drawMail(c: Canvas, f: Float, spec: Spec) {
        c.drawRoundRect(RectF(f * 0.16f, f * 0.28f, f * 0.84f, f * 0.72f), f * 0.05f, f * 0.05f, fill(spec.fgColor))
        val flap = stroke(spec.bgColor, f * 0.045f)
        c.drawLine(f * 0.2f, f * 0.34f, f * 0.5f, f * 0.56f, flap)
        c.drawLine(f * 0.8f, f * 0.34f, f * 0.5f, f * 0.56f, flap)
    }

    private fun drawCalendar(c: Canvas, f: Float, spec: Spec) {
        c.drawRoundRect(RectF(f * 0.18f, f * 0.2f, f * 0.82f, f * 0.8f), f * 0.06f, f * 0.06f, fill(spec.fgColor))
        c.drawRect(f * 0.18f, f * 0.2f, f * 0.82f, f * 0.34f, fill(spec.bgColor))
        val p = stroke(spec.fgColor, f * 0.045f)
        c.drawLine(f * 0.34f, f * 0.14f, f * 0.34f, f * 0.26f, p)
        c.drawLine(f * 0.66f, f * 0.14f, f * 0.66f, f * 0.26f, p)
        val digit = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = spec.bgColor; textSize = f * 0.3f; textAlign = Paint.Align.CENTER
            typeface = android.graphics.Typeface.create(
                android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
        }
        c.drawText(java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_MONTH).toString(),
            f / 2f, f * 0.72f, digit)
    }

    private fun drawVideo(c: Canvas, f: Float, fg: Int) {
        val p = fill(fg)
        c.drawRoundRect(RectF(f * 0.16f, f * 0.3f, f * 0.62f, f * 0.7f), f * 0.06f, f * 0.06f, p)
        val lens = Path().apply {
            moveTo(f * 0.62f, f * 0.42f); lineTo(f * 0.84f, f * 0.28f)
            lineTo(f * 0.84f, f * 0.72f); lineTo(f * 0.62f, f * 0.58f); close()
        }
        c.drawPath(lens, p)
    }

    private fun drawPin(c: Canvas, f: Float, fg: Int) {
        val p = fill(fg)
        c.drawCircle(f * 0.5f, f * 0.4f, f * 0.26f, p)
        val tip = Path().apply {
            moveTo(f * 0.29f, f * 0.56f); lineTo(f * 0.5f, f * 0.86f); lineTo(f * 0.71f, f * 0.56f); close()
        }
        c.drawPath(tip, p)
    }

    private fun drawCamera(c: Canvas, f: Float, fg: Int) {
        c.drawRoundRect(RectF(f * 0.18f, f * 0.24f, f * 0.82f, f * 0.76f), f * 0.16f, f * 0.16f, stroke(fg, f * 0.05f))
        c.drawCircle(f * 0.5f, f * 0.5f, f * 0.15f, stroke(fg, f * 0.05f))
        c.drawCircle(f * 0.7f, f * 0.32f, f * 0.03f, fill(fg))
    }

    private fun drawNote(c: Canvas, f: Float, fg: Int) {
        val p = fill(fg)
        c.drawOval(RectF(f * 0.22f, f * 0.6f, f * 0.5f, f * 0.82f), p)
        c.drawRect(f * 0.43f, f * 0.2f, f * 0.5f, f * 0.68f, p)
        c.drawRect(f * 0.43f, f * 0.2f, f * 0.78f, f * 0.29f, p)
    }

    private fun drawSpotify(c: Canvas, f: Float, fg: Int) {
        val p = stroke(fg, f * 0.06f)
        c.drawArc(RectF(f * 0.26f, f * 0.3f, f * 0.74f, f * 0.6f), 200f, 140f, false, p)
        c.drawArc(RectF(f * 0.26f, f * 0.42f, f * 0.74f, f * 0.72f), 200f, 140f, false, p)
        c.drawArc(RectF(f * 0.32f, f * 0.54f, f * 0.68f, f * 0.84f), 200f, 140f, false, p)
    }

    private fun drawClock(c: Canvas, f: Float, fg: Int) {
        c.drawCircle(f * 0.5f, f * 0.5f, f * 0.28f, stroke(fg, f * 0.05f))
        val p = stroke(fg, f * 0.05f)
        c.drawLine(f * 0.5f, f * 0.5f, f * 0.5f, f * 0.3f, p)
        c.drawLine(f * 0.5f, f * 0.5f, f * 0.64f, f * 0.58f, p)
    }

    private fun drawList(c: Canvas, f: Float, fg: Int) {
        val p = fill(fg)
        for (i in 0..2) {
            val y = f * (0.3f + i * 0.18f)
            c.drawCircle(f * 0.28f, y, f * 0.045f, p)
            c.drawRect(f * 0.4f, y - f * 0.03f, f * 0.76f, y + f * 0.03f, p)
        }
    }

    private fun drawHeart(c: Canvas, f: Float, fg: Int) {
        val p = fill(fg)
        c.drawCircle(f * 0.39f, f * 0.4f, f * 0.16f, p)
        c.drawCircle(f * 0.61f, f * 0.4f, f * 0.16f, p)
        val tip = Path().apply {
            moveTo(f * 0.24f, f * 0.45f); lineTo(f * 0.5f, f * 0.78f); lineTo(f * 0.76f, f * 0.45f); close()
        }
        c.drawPath(tip, p)
    }

    private fun drawHome(c: Canvas, f: Float, fg: Int) {
        val p = fill(fg)
        val roof = Path().apply {
            moveTo(f * 0.5f, f * 0.2f); lineTo(f * 0.2f, f * 0.5f); lineTo(f * 0.8f, f * 0.5f); close()
        }
        c.drawPath(roof, p)
        c.drawRect(f * 0.3f, f * 0.48f, f * 0.7f, f * 0.78f, p)
    }

    private fun drawWeather(c: Canvas, f: Float, fg: Int) {
        c.drawCircle(f * 0.38f, f * 0.34f, f * 0.14f, fill(0xFFFFD60A.toInt()))
        val p = fill(fg)
        c.drawCircle(f * 0.42f, f * 0.56f, f * 0.15f, p)
        c.drawCircle(f * 0.6f, f * 0.56f, f * 0.12f, p)
        c.drawRect(f * 0.28f, f * 0.56f, f * 0.72f, f * 0.7f, p)
    }

    private fun drawCompass(c: Canvas, f: Float, fg: Int) {
        c.drawCircle(f * 0.5f, f * 0.5f, f * 0.28f, stroke(fg, f * 0.05f))
        val needle = Path().apply {
            moveTo(f * 0.5f, f * 0.28f); lineTo(f * 0.6f, f * 0.5f)
            lineTo(f * 0.5f, f * 0.72f); lineTo(f * 0.4f, f * 0.5f); close()
        }
        c.drawPath(needle, fill(fg))
    }

    private fun drawPlay(c: Canvas, f: Float, fg: Int) {
        c.drawRoundRect(RectF(f * 0.16f, f * 0.26f, f * 0.84f, f * 0.74f), f * 0.12f, f * 0.12f, fill(fg))
        val tri = Path().apply {
            moveTo(f * 0.42f, f * 0.36f); lineTo(f * 0.42f, f * 0.64f); lineTo(f * 0.66f, f * 0.5f); close()
        }
        c.drawPath(tri, fill(Color.WHITE))
    }
}
