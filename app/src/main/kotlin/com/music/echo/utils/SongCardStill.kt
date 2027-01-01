package echo.music.iad1tya.utils

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.min
import kotlin.math.sin

/**
 * The card shared as an image: the cover with a vinyl record coming out from behind it. It is 3:4
 * because chats crop anything taller, and everything on it has to be seen without opening it. The
 * QR code opens the song on any phone that scans it.
 */
internal class SongCardStill(
  private val title: String,
  private val artist: String,
  private val cover: Bitmap?,
  private val logo: Bitmap?,
  private val link: String,
  private val texts: SongCardTexts,
  private val font: Typeface?,
  private val colors: SongCardColors,
) {
  private val rect = RectF()

  fun render(): Bitmap = onBackground { canvas ->
    drawBrand(canvas)
    drawRecord(canvas)
    drawCover(canvas)
    drawText(canvas)
    drawWave(canvas)
    canvas.drawText(texts.scan, EDGE, 1352f, songCardPaint(font, 38f, 0xD9FFFFFF.toInt(), 600))
    SongQr.draw(canvas, link, RectF(766f, 1158f, 1000f, 1392f), 26f)
  }

  /** The code on its own, large enough to be scanned from another phone's screen. */
  fun renderCode(): Bitmap = onBackground { canvas ->
    rect.set(CODE_EDGE, 110f, CODE_EDGE + THUMB, 110f + THUMB)
    drawArtwork(canvas, 28f)
    val x = CODE_EDGE + THUMB + 30f
    val width = WIDTH - CODE_EDGE - x
    val name = lines(title, songCardPaint(font, 56f, AndroidColor.WHITE, 800), 1, width)
    val who = lines(artist, songCardPaint(font, 38f, 0xBFFFFFFF.toInt(), 500), 1, width)
    canvas.save()
    canvas.translate(x, 110f + (THUMB - name.height - 4f - who.height) / 2f)
    name.draw(canvas)
    canvas.translate(0f, name.height + 4f)
    who.draw(canvas)
    canvas.restore()

    val side = WIDTH - 2 * CODE_EDGE
    SongQr.draw(canvas, link, RectF(CODE_EDGE, 310f, CODE_EDGE + side, 310f + side), 64f, logo)
    val hint = songCardPaint(font, 46f, AndroidColor.WHITE, 700)
    hint.textAlign = Paint.Align.CENTER
    canvas.drawText(texts.camera, WIDTH / 2f, 1190f, hint)
    val note = songCardPaint(font, 38f, 0xBFFFFFFF.toInt(), 500)
    note.textAlign = Paint.Align.CENTER
    canvas.drawText(texts.opens, WIDTH / 2f, 1254f, note)
  }

  private fun onBackground(draw: (Canvas) -> Unit): Bitmap {
    val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(AndroidColor.BLACK)
    drawGlow(canvas, colors.glowA, 150f, 330f, 0xA0)
    drawGlow(canvas, colors.glowB, 960f, 900f, 0x82)
    draw(canvas)
    return bitmap
  }

  private fun drawGlow(canvas: Canvas, color: Int, x: Float, y: Float, alpha: Int) {
    val rgb = color and 0xFFFFFF
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    paint.shader =
      RadialGradient(
        x,
        y,
        850f,
        intArrayOf((alpha shl 24) or rgb, ((alpha * 2 / 5) shl 24) or rgb, rgb),
        floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(x, y, 850f, paint)
  }

  private fun drawBrand(canvas: Canvas) {
    var x = EDGE
    if (logo != null) {
      val width = 72f * logo.width / logo.height
      rect.set(x, 72f, x + width, 144f)
      canvas.drawBitmap(logo, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
      x += width + 20f
    }
    val paint = songCardPaint(font, 44f, AndroidColor.WHITE, 800)
    canvas.drawText(BRAND, x, 108f - (paint.ascent() + paint.descent()) / 2f, paint)
  }

  private fun drawRecord(canvas: Canvas) {
    val x = 672f
    val y = COVER_TOP + COVER / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = 0xAA000000.toInt()
    paint.maskFilter = BlurMaskFilter(40f, BlurMaskFilter.Blur.NORMAL)
    canvas.drawCircle(x, y + 20f, RECORD, paint)
    paint.maskFilter = null
    paint.color = 0xFF0D0D0E.toInt()
    canvas.drawCircle(x, y, RECORD, paint)

    val grooves =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f
      }
    var radius = 130f
    var index = 0
    while (radius < RECORD - 12f) {
      grooves.color = if (index % 4 == 0) 0x2EFFFFFF else 0x17FFFFFF
      canvas.drawCircle(x, y, radius, grooves)
      radius += 5f
      index++
    }

    // Light on the vinyl: one reflection at the upper right and its opposite.
    paint.shader =
      SweepGradient(
        x,
        y,
        intArrayOf(0, 0, 0x4DFFFFFF, 0, 0, 0x4DFFFFFF, 0),
        floatArrayOf(0f, 0.33f, 0.41f, 0.49f, 0.83f, 0.91f, 0.99f),
      )
    canvas.drawCircle(x, y, RECORD - 2f, paint)
  }

  private fun drawCover(canvas: Canvas) {
    rect.set(EDGE, COVER_TOP, EDGE + COVER, COVER_TOP + COVER)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.color = 0xE6000000.toInt()
    paint.maskFilter = BlurMaskFilter(36f, BlurMaskFilter.Blur.NORMAL)
    canvas.drawRoundRect(rect, CORNER, CORNER, paint)
    drawArtwork(canvas, CORNER)
  }

  /** The cover, or a note when the song has none, filling [rect]. */
  private fun drawArtwork(canvas: Canvas, corner: Float) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val size = rect.width()
    if (cover != null) {
      val side = min(cover.width, cover.height).toFloat()
      val matrix = Matrix()
      matrix.setScale(size / side, size / side)
      matrix.preTranslate(-(cover.width - side) / 2f, -(cover.height - side) / 2f)
      matrix.postTranslate(rect.left, rect.top)
      paint.shader =
        BitmapShader(cover, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
          setLocalMatrix(matrix)
        }
    } else {
      paint.shader =
        LinearGradient(
          rect.left,
          rect.top,
          rect.right,
          rect.bottom,
          0xFF3A3A3A.toInt(),
          0xFF141414.toInt(),
          Shader.TileMode.CLAMP,
        )
    }
    canvas.drawRoundRect(rect, corner, corner, paint)
    if (cover == null) {
      val note = songCardPaint(font, size * 0.36f, 0xCCFFFFFF.toInt(), 700)
      note.textAlign = Paint.Align.CENTER
      canvas.drawText("♪", rect.centerX(), rect.centerY() + size * 0.128f, note)
    }
    val border =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = 0x2EFFFFFF
      }
    rect.inset(1f, 1f)
    canvas.drawRoundRect(rect, corner - 1f, corner - 1f, border)
  }

  private fun drawText(canvas: Canvas) {
    val big = lines(title, songCardPaint(font, 84f, AndroidColor.WHITE, 800), 2, TEXT_WIDTH)
    val name =
      if (big.lineCount == 1) big
      else lines(title, songCardPaint(font, 58f, AndroidColor.WHITE, 800), 2, TEXT_WIDTH)
    val who = lines(artist, songCardPaint(font, 44f, 0xBFFFFFFF.toInt(), 500), 1, TEXT_WIDTH)

    // Title and artist sit as one block, centred between the cover and the wave.
    canvas.save()
    canvas.translate(EDGE, TEXT_MIDDLE - (name.height + 6f + who.height) / 2f)
    name.draw(canvas)
    canvas.translate(0f, name.height + 6f)
    who.draw(canvas)
    canvas.restore()
  }

  private fun lines(text: String, paint: TextPaint, max: Int, width: Float) =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
      .setMaxLines(max)
      .setEllipsize(TextUtils.TruncateAt.END)
      .setIncludePad(false)
      .build()

  private fun drawWave(canvas: Canvas) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val step = (WAVE_WIDTH - BAR) / (BARS - 1)
    for (i in 0 until BARS) {
      val shape = 0.45f + 0.32f * sin(i * 0.9f) * sin(i * 0.37f + 1f) + 0.28f * sin(i * 1.7f)
      val height = 96f * shape.coerceIn(0.12f, 1f)
      val x = EDGE + i * step
      paint.color = if (i < BARS * 0.38f) AndroidColor.WHITE else 0x52FFFFFF
      rect.set(x, 1236f - height / 2f, x + BAR, 1236f + height / 2f)
      canvas.drawRoundRect(rect, BAR / 2f, BAR / 2f, paint)
    }
  }

  private companion object {
    const val WIDTH = 1080
    const val HEIGHT = 1440
    const val BRAND = "Auralis Music"
    const val EDGE = 80f
    const val TEXT_WIDTH = WIDTH - 2 * EDGE
    const val TEXT_MIDDLE = 1036f
    const val WAVE_WIDTH = 640f
    const val CODE_EDGE = 160f
    const val THUMB = 140f
    const val COVER = 720f
    const val COVER_TOP = 200f
    const val CORNER = 36f
    const val RECORD = 340f
    const val BAR = 9f
    const val BARS = 39
  }
}
