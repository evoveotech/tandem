package com.evoveo.bridge.complication

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Canvas renderers for Bridge complication bitmaps (PHOTO_IMAGE payloads). */
object ComplicationRenderers {

    private const val WHITE = Color.WHITE
    private const val ORANGE = 0xFFFF4A00.toInt()
    private const val GREY = 0xFFC9CED6.toInt()
    private const val SUN = 0xFFFFD60A.toInt()
    private const val CLOUD = 0xFFC8CDD4.toInt()
    private const val RAIN = 0xFF7AB8F5.toInt()

    private fun text(color: Int, size: Float, bold: Boolean = true) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        typeface = android.graphics.Typeface.create(
            android.graphics.Typeface.DEFAULT,
            if (bold) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL,
        )
        textAlign = Paint.Align.CENTER
    }

    private fun stroke(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.FILL
    }

    // ---------------------------------------------------------------- weather

    /** 788x168 strip: "↗ cur  H:hi  L:lo" header + 5 hourly columns. */
    fun forecastStrip(r: Weather.Report): Bitmap {
        val bmp = Bitmap.createBitmap(788, 168, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // header: small NE arrow + text, centered as a unit
        val header = Weather.formatHeader(r)
        val hp = text(WHITE, 30f)
        val tw = hp.measureText(header)
        val arrowX = (788f - tw) / 2f - 16f
        drawArrow(c, arrowX, 26f)
        c.drawText(header, 788f / 2f + 8f, 34f, hp)

        // 5 hourly columns
        val colW = 788f / 5f
        val tempP = text(WHITE, 26f)
        val hourP = text(GREY, 22f, bold = false)
        r.hours.take(5).forEachIndexed { i, h ->
            val cx = colW * i + colW / 2f
            c.drawText("${h.temp.roundToInt()}°", cx, 78f, tempP)
            drawIcon(c, Weather.iconFor(h.code), cx, 112f, 16f)
            c.drawText(h.label, cx, 158f, hourP)
        }
        return bmp
    }

    private fun drawArrow(c: Canvas, x: Float, y: Float) {
        val p = stroke(WHITE, 3f)
        c.drawLine(x, y + 8f, x + 12f, y - 8f, p)
        c.drawLine(x + 12f, y - 8f, x + 12f, y + 1f, p)
        c.drawLine(x + 12f, y - 8f, x + 3f, y - 8f, p)
    }

    private fun drawIcon(c: Canvas, icon: Weather.Icon, cx: Float, cy: Float, r: Float) {
        when (icon) {
            Weather.Icon.SUN -> drawSun(c, cx, cy, r)
            Weather.Icon.PARTLY -> {
                drawSun(c, cx - r * 0.35f, cy - r * 0.4f, r * 0.65f)
                drawCloud(c, cx + r * 0.1f, cy + r * 0.35f, r * 0.8f, CLOUD)
            }
            Weather.Icon.CLOUD -> drawCloud(c, cx, cy, r, CLOUD)
            Weather.Icon.FOG -> {
                drawCloud(c, cx, cy - r * 0.3f, r * 0.8f, CLOUD)
                val p = stroke(GREY, 2.5f)
                c.drawLine(cx - r, cy + r * 0.55f, cx + r, cy + r * 0.55f, p)
                c.drawLine(cx - r * 0.7f, cy + r * 0.95f, cx + r * 0.7f, cy + r * 0.95f, p)
            }
            Weather.Icon.RAIN -> {
                drawCloud(c, cx, cy - r * 0.3f, r * 0.8f, CLOUD)
                val p = stroke(RAIN, 2.5f)
                for (i in -1..1) {
                    val dx = i * r * 0.55f
                    c.drawLine(cx + dx, cy + r * 0.5f, cx + dx - r * 0.2f, cy + r * 1.05f, p)
                }
            }
            Weather.Icon.SNOW -> {
                drawCloud(c, cx, cy - r * 0.3f, r * 0.8f, CLOUD)
                val p = fill(WHITE)
                for (i in -1..1) c.drawCircle(cx + i * r * 0.55f, cy + r * 0.8f, 2.5f, p)
            }
            Weather.Icon.STORM -> {
                drawCloud(c, cx, cy - r * 0.35f, r * 0.8f, CLOUD)
                val bolt = Path().apply {
                    moveTo(cx + r * 0.15f, cy + r * 0.3f)
                    lineTo(cx - r * 0.35f, cy + r * 0.75f)
                    lineTo(cx, cy + r * 0.75f)
                    lineTo(cx - r * 0.15f, cy + r * 1.15f)
                    lineTo(cx + r * 0.35f, cy + r * 0.62f)
                    lineTo(cx - r * 0.05f, cy + r * 0.62f)
                    close()
                }
                c.drawPath(bolt, fill(SUN))
            }
        }
    }

    private fun drawSun(c: Canvas, cx: Float, cy: Float, r: Float) {
        c.drawCircle(cx, cy, r * 0.5f, fill(SUN))
        val p = stroke(SUN, 2.5f)
        for (a in 0 until 360 step 45) {
            val rad = Math.toRadians(a.toDouble())
            c.drawLine(
                cx + (r * 0.65f * cos(rad)).toFloat(), cy + (r * 0.65f * sin(rad)).toFloat(),
                cx + (r * 0.95f * cos(rad)).toFloat(), cy + (r * 0.95f * sin(rad)).toFloat(), p,
            )
        }
    }

    private fun drawCloud(c: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        val p = fill(color)
        c.drawCircle(cx - r * 0.5f, cy + r * 0.1f, r * 0.45f, p)
        c.drawCircle(cx, cy - r * 0.25f, r * 0.55f, p)
        c.drawCircle(cx + r * 0.5f, cy + r * 0.1f, r * 0.4f, p)
        c.drawRect(cx - r * 0.95f, cy + r * 0.05f, cx + r * 0.9f, cy + r * 0.55f, p)
    }

    // ------------------------------------------------------------------ rings

    /** 152x152 Apple-style activity rings: move (red), exercise (green), stand (cyan). */
    fun activityRings(move: Float, exercise: Float, stand: Float): Bitmap {
        val bmp = Bitmap.createBitmap(152, 152, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val colors = intArrayOf(0xFFFA114F.toInt(), 0xFF92E82A.toInt(), 0xFF1EE9EA.toInt())
        val fractions = floatArrayOf(move, exercise, stand)
        fractions.forEachIndexed { i, f ->
            val inset = 8f + i * 24f
            val box = RectF(inset, inset, 152f - inset, 152f - inset)
            c.drawArc(box, 0f, 360f, false, stroke(0x33000000 or (colors[i] and 0xFFFFFF), 9f))
            val sweep = (f.coerceIn(0f, 1f) * 360f)
            if (sweep > 0f) c.drawArc(box, -90f, sweep, false, stroke(colors[i], 9f))
        }
        return bmp
    }

    // ---------------------------------------------------------------- compass

    /** 160x160 mini compass: ticked dial + needle + "269° W" readout. */
    fun compassDial(heading: Float): Bitmap {
        val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val cx = 80f
        val cy = 66f

        val tick = stroke(0x99FFFFFF.toInt(), 2f)
        for (a in 0 until 360 step 15) {
            val rad = Math.toRadians(a.toDouble())
            val inner = if (a % 45 == 0) 30f else 34f
            c.drawLine(
                cx + (inner * sin(rad)).toFloat(), cy - (inner * cos(rad)).toFloat(),
                cx + (38f * sin(rad)).toFloat(), cy - (38f * cos(rad)).toFloat(), tick,
            )
        }

        // needle: north-pointing orange half rotated to heading
        val needle = Path().apply {
            moveTo(cx, cy - 28f)
            lineTo(cx + 5f, cy)
            lineTo(cx - 5f, cy)
            close()
        }
        c.save()
        c.rotate(heading, cx, cy)
        c.drawPath(needle, fill(ORANGE))
        c.restore()
        c.drawCircle(cx, cy, 4f, fill(WHITE))

        val norm = ((heading % 360f) + 360f) % 360f
        val label = "${norm.roundToInt()}° ${Compass.cardinal(norm)}"
        c.drawText(label, cx, 148f, text(WHITE, 26f))
        return bmp
    }

    // -------------------------------------------------------------- elevation

    /** 300x56 orange "≈ +66 M" readout. */
    fun elevationText(meters: Double, imperial: Boolean): Bitmap {
        val bmp = Bitmap.createBitmap(300, 56, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val label = if (imperial) {
            "~ ${(meters * 3.28084).roundToInt()} FT"
        } else {
            "~ ${if (meters >= 0) "+" else ""}${meters.roundToInt()} M"
        }
        c.drawText(label, 150f, 40f, text(ORANGE, 32f))
        return bmp
    }

    /** 104x104 rounded-square app icon placeholder (tappable slot default). */
    fun appIconTile(): Bitmap {
        val bmp = Bitmap.createBitmap(104, 104, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRoundRect(RectF(4f, 4f, 100f, 100f), 24f, 24f, fill(0xFFFFC600.toInt()))
        c.drawCircle(52f, 40f, 14f, fill(0xFF3A2F00.toInt()))
        val p = stroke(0xFF3A2F00.toInt(), 6f)
        c.drawLine(52f, 40f, 52f, 74f, p)
        c.drawLine(52f, 56f, 36f, 70f, p)
        c.drawLine(52f, 56f, 68f, 70f, p)
        return bmp
    }

    fun minSide(w: Int, h: Int) = min(w, h)
}
