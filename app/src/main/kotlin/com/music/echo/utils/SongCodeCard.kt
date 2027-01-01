package echo.music.iad1tya.utils

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.abs
import kotlin.math.sin

/**
 * The Auralis code of a song: a concert lit with the colours of its cover and the QR code in the
 * middle of it. The [stage] is a picture in greys, so the lights can take any colour.
 */
internal class SongCodeCard(
  private val title: String,
  private val artist: String,
  private val cover: Bitmap?,
  private val logo: Bitmap?,
  private val stage: Bitmap?,
  private val link: String,
  private val texts: SongCardTexts,
  private val font: Typeface?,
  colors: SongCardColors,
) {
  private val lit = SongCodeLights.from(colors)
  private val left = lit.left
  private val right = lit.right

  /** Without the [wave] when the screen draws it moving on top. */
  fun render(wave: Boolean): Bitmap {
    val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(AndroidColor.BLACK)
    drawStage(canvas)
    drawFrame(canvas, RectF(165f, 18f, 1035f, 1278f), 88f, 4f, 14f)
    drawHeader(canvas)
    if (wave) lit.drawWave(canvas, 0f, 0f)
    drawCode(canvas)
    drawSong(canvas)
    drawHint(canvas)
    drawFoot(canvas)
    return bitmap
  }

  private fun lights(from: Float, to: Float, alpha: Int = 0xFF) =
    LinearGradient(
      from,
      0f,
      to,
      0f,
      intArrayOf(faded(left, alpha), faded(left, alpha), faded(right, alpha), faded(right, alpha)),
      floatArrayOf(0f, 0.2f, 0.8f, 1f),
      Shader.TileMode.CLAMP,
    )

  private fun drawStage(canvas: Canvas) {
    if (stage == null) return
    val all = RectF(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat())
    canvas.drawBitmap(stage, null, all, Paint(Paint.FILTER_BITMAP_FLAG))
    val tint = Paint()
    tint.shader = lights(0f, all.right)
    tint.xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
    canvas.drawRect(all, tint)
  }

  /** A tube of light around [box], with its glow. */
  private fun drawFrame(canvas: Canvas, box: RectF, corner: Float, width: Float, glow: Float) {
    val paint = stroke(width * 2f)
    paint.shader = lights(box.left, box.right, 0xB0)
    paint.maskFilter = BlurMaskFilter(glow, BlurMaskFilter.Blur.NORMAL)
    canvas.drawRoundRect(box, corner, corner, paint)
    paint.maskFilter = null
    paint.strokeWidth = width
    paint.shader = lights(box.left, box.right)
    canvas.drawRoundRect(box, corner, corner, paint)
  }

  private fun drawHeader(canvas: Canvas) {
    val name = songCardPaint(font, 94f, AndroidColor.WHITE, 600)
    val tall = 108f
    val wide = if (logo != null) tall * logo.width / logo.height else 0f
    val gap = if (logo != null) 40f else 0f
    val x = (WIDTH - wide - gap - name.measureText(BRAND)) / 2f
    drawLogo(canvas, x, 55f, tall)
    canvas.drawText(BRAND, x + wide + gap, 109f - (name.ascent() + name.descent()) / 2f, name)
    drawMotto(canvas, texts.motto, 199f, 191f, 112f)
  }

  /** Spaced capitals in the middle with a line at each side. */
  private fun drawMotto(canvas: Canvas, text: String, baseline: Float, y: Float, line: Float) {
    val paint = centred(songCardPaint(font, 23f, 0xCCFFFFFF.toInt(), 500))
    paint.letterSpacing = 0.28f
    canvas.drawText(text, MIDDLE, baseline, paint)
    val edge = paint.measureText(text) / 2f + 44f
    val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x80FFFFFF.toInt() }
    canvas.drawRect(MIDDLE - edge - line, y - 1f, MIDDLE - edge, y + 1f, rule)
    canvas.drawRect(MIDDLE + edge, y - 1f, MIDDLE + edge + line, y + 1f, rule)
  }

  private fun drawCode(canvas: Canvas) {
    val box = RectF(342f, 246f, 858f, 762f)
    canvas.drawRoundRect(box, 52f, 52f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = INK })
    drawFrame(canvas, box, 52f, 8f, 22f)
    val hole = SongQr.drawLight(canvas, link, box.centerX(), box.centerY(), 462f)
    hole.inset(5f, 5f)
    val border = stroke(4f).apply { shader = lights(hole.left, hole.right) }
    canvas.drawRoundRect(hole, 26f, 26f, border)
    if (logo != null) {
      val wide = hole.width() * 0.74f
      val tall = wide * logo.height / logo.width
      drawLogo(canvas, hole.centerX() - wide / 2f, hole.centerY() - tall / 2f, tall)
    }
  }

  private fun drawSong(canvas: Canvas) {
    val box = RectF(213f, 802f, 987f, 997f)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xD9080810.toInt() }
    canvas.drawRoundRect(box, 58f, 58f, paint)
    paint.shader = lights(box.left, box.right, 0x2E)
    canvas.drawRoundRect(box, 58f, 58f, paint)
    canvas.drawRoundRect(box, 58f, 58f, stroke(3f).apply { shader = lights(213f, 987f, 0x80) })
    drawSongArtwork(canvas, cover, RectF(249f, 815f, 418f, 984f), 26f, font)

    canvas.drawCircle(897f, 900f, 50f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x24FFFFFF })
    canvas.drawCircle(897f, 900f, 50f, stroke(2f).apply { color = 0x40FFFFFF })
    val play = android.graphics.Path()
    play.moveTo(887f, 884f)
    play.lineTo(914f, 900f)
    play.lineTo(887f, 916f)
    play.close()
    val white = stroke(7f).apply { color = AndroidColor.WHITE }
    white.style = Paint.Style.FILL_AND_STROKE
    white.strokeJoin = Paint.Join.ROUND
    canvas.drawPath(play, white)

    val big = lines(title, songCardPaint(font, 48f, AndroidColor.WHITE, 700), 1)
    val name =
      if (big.getEllipsisCount(0) == 0) big
      else lines(title, songCardPaint(font, 36f, AndroidColor.WHITE, 700), 2)
    val who = lines(artist, songCardPaint(font, 32f, 0xBFFFFFFF.toInt(), 500), 1)
    canvas.save()
    canvas.translate(454f, 899.5f - (name.height + 8f + who.height) / 2f)
    name.draw(canvas)
    canvas.translate(0f, name.height + 8f)
    who.draw(canvas)
    canvas.restore()
  }

  private fun drawHint(canvas: Canvas) {
    val paint = songCardPaint(font, 36f, AndroidColor.WHITE, 600)
    val x = (WIDTH - 64f - 32f - paint.measureText(texts.camera)) / 2f
    val corners = stroke(7f).apply { shader = lights(x, x + 64f) }
    corners.strokeCap = Paint.Cap.ROUND
    val box = RectF(x + 3f, 1028f, x + 61f, 1086f)
    for (turn in 0 until 4) {
      canvas.save()
      // The gradient must not turn with the corner, so each one is clipped out of a whole square.
      val right = turn % 2 == 1
      val low = turn >= 2
      canvas.clipRect(
        if (right) box.right - 20f else box.left - 5f,
        if (low) box.bottom - 20f else box.top - 5f,
        if (right) box.right + 5f else box.left + 20f,
        if (low) box.bottom + 5f else box.top + 20f,
      )
      canvas.drawRoundRect(box, 13f, 13f, corners)
      canvas.restore()
    }
    canvas.drawText(texts.camera, x + 96f, 1057f - (paint.ascent() + paint.descent()) / 2f, paint)
    val note = centred(songCardPaint(font, 29f, 0xB3FFFFFF.toInt(), 500))
    canvas.drawText(texts.opens, MIDDLE, 1122f, note)
  }

  private fun drawFoot(canvas: Canvas) {
    val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x80FFFFFF.toInt() }
    canvas.drawRect(345f, 1178f, 538f, 1180f, rule)
    canvas.drawRect(662f, 1178f, 855f, 1180f, rule)
    if (logo != null) {
      val wide = 46f * logo.width / logo.height
      drawLogo(canvas, MIDDLE - wide / 2f, 1156f, 46f)
    }
    val paint = centred(songCardPaint(font, 23f, 0xCCFFFFFF.toInt(), 500))
    paint.letterSpacing = 0.28f
    canvas.drawText(texts.share, MIDDLE, 1240f, paint)
  }

  private fun drawLogo(canvas: Canvas, x: Float, y: Float, tall: Float) {
    if (logo == null) return
    val place = RectF(x, y, x + tall * logo.width / logo.height, y + tall)
    canvas.drawBitmap(logo, null, place, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
  }

  private fun lines(text: String, paint: TextPaint, max: Int) =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, 376)
      .setMaxLines(max)
      .setEllipsize(TextUtils.TruncateAt.END)
      .setIncludePad(false)
      .build()

  private fun centred(paint: TextPaint) = paint.apply { textAlign = Paint.Align.CENTER }

  private fun stroke(width: Float) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = width
    }

  companion object {
    const val WIDTH = 1200
    const val HEIGHT = 1312
    private const val MIDDLE = WIDTH / 2f
    private const val BRAND = "Auralis"
    private const val INK = 0xFF040408.toInt()

    private fun faded(color: Int, alpha: Int) = (alpha shl 24) or (color and 0xFFFFFF)
  }
}

/** The two lights of a song's code card, and the sound waves at its sides painted with them. */
class SongCodeLights private constructor(val left: Int, val right: Int) {
  private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

  /**
   * Draws both waves on a canvas as wide as the card. [time] is in seconds; [motion] goes from 0,
   * standing still, to 1, moving with the music.
   */
  fun drawWave(canvas: Canvas, time: Float, motion: Float) {
    WAVE.forEachIndexed { i, (x, rest) ->
      val beat = 0.5f + 0.3f * sin(time * 7.3f + i * 1.3f) + 0.2f * sin(time * 11.9f + i * 2.1f)
      val tall = (rest + (rest * 0.45f + 40f) * (beat * 2f - 1f) * motion).coerceAtLeast(12f)
      drawBar(canvas, x, tall, left)
      drawBar(canvas, CARD_WIDTH - x, tall, right)
    }
  }

  private fun drawBar(canvas: Canvas, x: Float, tall: Float, color: Int) {
    paint.color = color
    canvas.drawRoundRect(x - 4.5f, 488f - tall / 2f, x + 4.5f, 488f + tall / 2f, 4.5f, 4.5f, paint)
  }

  companion object {
    const val CARD_WIDTH = 1200f

    /** The lights for a cover without colour: the logo's own. */
    private const val VIOLET = 0xFF9B2CFF.toInt()
    private const val CYAN = 0xFF12C8FF.toInt()

    /** Where each bar of the left wave stands and how tall it is; the right one mirrors it. */
    private val WAVE =
      listOf(
        192f to 42f,
        213f to 82f,
        234f to 146f,
        257f to 208f,
        283f to 126f,
        306f to 74f,
        322f to 24f,
      )

    internal fun from(colors: SongCardColors): SongCodeLights {
      val a = neon(colors.glowA)
      val b = neon(colors.glowB)
      val left = a ?: b ?: return SongCodeLights(VIOLET, CYAN)
      val right = if (a == null || b == null || tooClose(a, b)) turned(left) else b
      return SongCodeLights(left, right)
    }

    private fun hue(color: Int) = FloatArray(3).also { AndroidColor.colorToHSV(color, it) }[0]

    /** The colour as a stage light, or null when it is a grey. */
    private fun neon(color: Int): Int? {
      val hsv = FloatArray(3)
      AndroidColor.colorToHSV(color, hsv)
      if (hsv[1] < 0.22f) return null
      hsv[1] = hsv[1].coerceIn(0.72f, 0.92f)
      hsv[2] = 1f
      return AndroidColor.HSVToColor(hsv)
    }

    private fun tooClose(a: Int, b: Int): Boolean {
      val apart = abs(hue(a) - hue(b))
      return minOf(apart, 360f - apart) < 24f
    }

    /** A neighbour of the colour, so the two sides of the stage never look the same. */
    private fun turned(color: Int): Int {
      val hsv = FloatArray(3)
      AndroidColor.colorToHSV(color, hsv)
      hsv[0] = (hsv[0] + 320f) % 360f
      return AndroidColor.HSVToColor(hsv)
    }
  }
}
