package fr.celian.mire.edit

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

/** Applies an edit to a photo. Works the same on a small preview and on the full photo. */
object Renderer {
    private val noise: Bitmap by lazy { makeNoise() }

    fun render(src: Bitmap, p: EditParams): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = ColorMatrixColorFilter(ColorMatrix(p.matrix())) }
        canvas.drawBitmap(src, 0f, 0f, paint)
        if (p.grain > 0.01f) drawGrain(canvas, out.width, out.height, p.grain)
        if (p.vignette > 0.01f) drawVignette(canvas, out.width, out.height, p.vignette)
        return if (p.frame == FrameStyle.NONE) out else Frames.apply(out, p.frame)
    }

    private fun drawGrain(canvas: Canvas, w: Int, h: Int, amount: Float) {
        // Same grain size on screen and in the saved photo: scale the tile with the photo.
        val scale = max(1f, min(w, h) / 1100f)
        val shader = BitmapShader(noise, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(scale, scale) })
        }
        val paint = Paint().apply {
            this.shader = shader
            alpha = (amount * 255f * 0.55f).toInt().coerceIn(0, 255)
            xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
        }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    }

    private fun drawVignette(canvas: Canvas, w: Int, h: Int, amount: Float) {
        val edge = Color.argb((amount * 210f).toInt().coerceIn(0, 255), 0, 0, 0)
        val gradient = RadialGradient(
            w / 2f, h / 2f, hypot(w.toFloat(), h.toFloat()) / 2f,
            intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, edge),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = gradient })
    }

    private fun makeNoise(): Bitmap {
        val size = 256
        val random = Random(7)
        val pixels = IntArray(size * size) {
            val v = (128 + random.nextInt(-70, 71)).coerceIn(0, 255)
            Color.argb(255, v, v, v)
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }
}

/** Borders drawn around the finished photo. */
object Frames {
    fun apply(photo: Bitmap, style: FrameStyle): Bitmap = when (style) {
        FrameStyle.NONE -> photo
        FrameStyle.WHITE -> {
            val b = (min(photo.width, photo.height) * 0.05f).toInt()
            border(photo, b, b, b, b, Color.WHITE)
        }
        FrameStyle.POLAROID -> {
            val side = (photo.width * 0.06f).toInt()
            border(photo, side, side, side, (photo.width * 0.24f).toInt(), Color.rgb(243, 240, 232))
        }
        FrameStyle.GALLERY -> gallery(photo)
        FrameStyle.FILM -> film(photo)
    }

    private fun border(photo: Bitmap, l: Int, t: Int, r: Int, b: Int, color: Int): Bitmap {
        val out = Bitmap.createBitmap(photo.width + l + r, photo.height + t + b, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(color)
        canvas.drawBitmap(photo, l.toFloat(), t.toFloat(), null)
        return out
    }

    private fun gallery(photo: Bitmap): Bitmap {
        val short = min(photo.width, photo.height)
        val mat = (short * 0.09f).toInt()
        val out = border(photo, mat, mat, mat, mat, Color.rgb(244, 241, 234))
        val gap = short * 0.014f
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = max(1f, short * 0.003f)
            color = Color.rgb(30, 30, 30)
        }
        Canvas(out).drawRect(
            RectF(mat - gap, mat - gap, mat + photo.width + gap, mat + photo.height + gap),
            line,
        )
        return out
    }

    private fun film(photo: Bitmap): Bitmap {
        val side = (photo.width * 0.11f).toInt()
        val band = (photo.height * 0.05f).toInt()
        val out = border(photo, side, band, side, band, Color.rgb(17, 17, 17))
        val canvas = Canvas(out)

        // Sprocket holes along both edges.
        val holeW = side * 0.38f
        val holeH = holeW * 1.35f
        val step = holeH * 1.9f
        val hole = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(233, 230, 223) }
        val radius = holeW * 0.18f
        var y = step / 2f
        while (y + holeH < out.height) {
            for (x in floatArrayOf((side - holeW) / 2f, out.width - side + (side - holeW) / 2f)) {
                canvas.drawRoundRect(RectF(x, y, x + holeW, y + holeH), radius, radius, hole)
            }
            y += step
        }

        // Edge markings.
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(232, 146, 58)
            textSize = band * 0.42f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val baseline = band * 0.68f
        canvas.drawText("MIRE 400", side.toFloat(), baseline, text)
        val number = "▸ 12A"
        canvas.drawText(number, out.width - side - text.measureText(number), baseline, text)
        return out
    }
}
