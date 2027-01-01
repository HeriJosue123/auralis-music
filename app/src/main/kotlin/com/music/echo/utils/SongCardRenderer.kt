package echo.music.iad1tya.utils

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.palette.graphics.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** What a share card shows. */
data class SongCardData(
  val id: String,
  val title: String,
  val artist: String,
  val thumbnailUrl: String?,
) {
  val link: String
    get() = AuralisLinks.song(id)
}

/** The words on the cards: under the GIF, beside the small code and under the large one. */
class SongCardTexts(
  val listen: String,
  val scan: String,
  val camera: String,
  val opens: String,
  val motto: String,
  val share: String,
)

/** The two lights behind the cover, taken from it. Everything else on the card is black and white. */
internal class SongCardColors(val glowA: Int, val glowB: Int) {
  companion object {
    private const val FALLBACK = 0xFF8A8A8A.toInt()

    fun from(cover: Bitmap?): SongCardColors {
      var primary = FALLBACK
      var second = FALLBACK
      if (cover != null) {
        runCatching {
          val palette = Palette.from(cover).maximumColorCount(24).generate()
          primary =
            palette.vibrantSwatch?.rgb
              ?: palette.lightVibrantSwatch?.rgb
              ?: palette.dominantSwatch?.rgb
              ?: FALLBACK
          second =
            palette.darkVibrantSwatch?.rgb
              ?: palette.lightVibrantSwatch?.rgb
              ?: palette.mutedSwatch?.rgb
              ?: primary
        }
      }
      return SongCardColors(glowA = light(primary), glowB = light(second))
    }

    /** Bright enough to read as light on black, whatever the cover's own brightness. */
    private fun light(color: Int): Int {
      val hsv = FloatArray(3)
      AndroidColor.colorToHSV(color, hsv)
      hsv[2] = hsv[2].coerceIn(0.6f, 0.9f)
      return AndroidColor.HSVToColor(hsv)
    }
  }
}

internal fun songCardPaint(font: Typeface?, size: Float, color: Int, weight: Int) =
  TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
    textSize = size
    this.color = color
    if (font != null) {
      typeface = font
      fontVariationSettings = "'wght' $weight"
    } else {
      typeface = if (weight >= 600) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
  }

/**
 * Draws the 9:16 share card: the cover in large on black with its own light around it, the title
 * and the artist, a sound wave that moves with the loop, and Auralis at the foot.
 */
class SongCardRenderer(
  private val title: String,
  private val artist: String,
  private val cover: Bitmap?,
  private val logo: Bitmap?,
  private val link: String,
  private val texts: SongCardTexts,
  private val font: Typeface? = null,
  private val stage: Bitmap? = null,
) {
  private val colors = SongCardColors.from(cover)

  private val titleLayout = layout(title, textPaint(78f, AndroidColor.WHITE, 800), 2, SIZE)
  private val artistLayout = layout(artist, textPaint(46f, 0xB3FFFFFF.toInt(), 500), 1, SIZE)
  private val taglinePaint = textPaint(36f, AndroidColor.WHITE, 600)
  private val taglineText =
    TextUtils.ellipsize(texts.listen, taglinePaint, SIZE - LOGO - 24f, TextUtils.TruncateAt.END)

  private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
  private val coverPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val coverShadowPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = AndroidColor.BLACK
      setShadowLayer(70f, 0f, 30f, 0xB0000000.toInt())
    }
  private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
  private val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val notePaint =
    textPaint(260f, 0xCCFFFFFF.toInt(), 700).apply { textAlign = Paint.Align.CENTER }
  private val rect = RectF()

  private val coverTop: Float
  private val titleTop: Float
  private val artistTop: Float
  private val waveMiddle: Float
  private val footMiddle: Float

  init {
    val height =
      SIZE + 64f + titleLayout.height + 12f + artistLayout.height + 64f + WAVE + 84f + LOGO
    coverTop = (DESIGN_HEIGHT - height) / 2f
    titleTop = coverTop + SIZE + 64f
    artistTop = titleTop + titleLayout.height + 12f
    waveMiddle = artistTop + artistLayout.height + 64f + WAVE / 2f
    footMiddle = waveMiddle + WAVE / 2f + 84f + LOGO / 2f

    if (cover != null) {
      val side = min(cover.width, cover.height).toFloat()
      val matrix = Matrix()
      matrix.setScale(SIZE / side, SIZE / side)
      matrix.preTranslate(-(cover.width - side) / 2f, -(cover.height - side) / 2f)
      matrix.postTranslate(EDGE, coverTop)
      coverPaint.shader =
        BitmapShader(cover, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
          setLocalMatrix(matrix)
        }
    } else {
      coverPaint.shader =
        LinearGradient(
          EDGE,
          coverTop,
          EDGE + SIZE,
          coverTop + SIZE,
          0xFF3A3A3A.toInt(),
          0xFF141414.toInt(),
          Shader.TileMode.CLAMP,
        )
    }
  }

  /**
   * Draws the card at [t] (0 until 1 of the loop) into [canvas], which is [width] pixels wide. The
   * preview and an export can draw at the same time; they share [rect] and the paints, so a whole
   * frame is drawn under one lock.
   */
  fun draw(canvas: Canvas, width: Int, t: Float) {
    synchronized(this) { drawFrame(canvas, width, t) }
  }

  private fun drawFrame(canvas: Canvas, width: Int, t: Float) {
    val angle = (2.0 * PI * t).toFloat()
    canvas.save()
    canvas.scale(width / DESIGN_WIDTH, width / DESIGN_WIDTH)
    canvas.drawColor(AndroidColor.BLACK)

    val middle = coverTop + SIZE / 2f
    drawGlow(canvas, colors.glowA, 230f + 110f * cos(angle), middle - 260f + 90f * sin(angle))
    drawGlow(canvas, colors.glowB, 850f - 110f * cos(angle), middle + 300f - 90f * sin(angle))

    rect.set(EDGE, coverTop, EDGE + SIZE, coverTop + SIZE)
    canvas.drawRoundRect(rect, COVER_RADIUS, COVER_RADIUS, coverShadowPaint)
    canvas.drawRoundRect(rect, COVER_RADIUS, COVER_RADIUS, coverPaint)
    if (cover == null) canvas.drawText("♪", DESIGN_WIDTH / 2f, middle + 92f, notePaint)

    drawLayout(canvas, titleLayout, titleTop)
    drawLayout(canvas, artistLayout, artistTop)
    drawWave(canvas, angle)
    drawFoot(canvas)
    canvas.restore()
  }

  /** A fresh bitmap with the card at [t], [width] pixels wide and 9:16 portrait. */
  fun render(width: Int, t: Float): Bitmap {
    val bitmap = Bitmap.createBitmap(width, heightFor(width), Bitmap.Config.ARGB_8888)
    draw(Canvas(bitmap), width, t)
    return bitmap
  }

  /** The card for sharing as an image, which has its own shape and layout. */
  fun renderStill(): Bitmap = still().render()

  /** The song's QR code, to show on the screen or send. */
  fun renderCode(wave: Boolean = true): Bitmap =
    SongCodeCard(title, artist, cover, logo, stage, link, texts, font, colors).render(wave)

  val codeLights: SongCodeLights by lazy { SongCodeLights.from(colors) }

  private fun still() = SongCardStill(title, artist, cover, logo, link, texts, font, colors)

  private fun drawGlow(canvas: Canvas, color: Int, cx: Float, cy: Float) {
    val rgb = color and 0xFFFFFF
    glowPaint.shader =
      RadialGradient(
        cx,
        cy,
        GLOW,
        intArrayOf((0x8C shl 24) or rgb, (0x38 shl 24) or rgb, rgb),
        floatArrayOf(0f, 0.5f, 1f),
        Shader.TileMode.CLAMP,
      )
    canvas.drawCircle(cx, cy, GLOW, glowPaint)
  }

  private fun drawLayout(canvas: Canvas, text: StaticLayout, top: Float) {
    canvas.save()
    canvas.translate(EDGE, top)
    text.draw(canvas)
    canvas.restore()
  }

  /** Every bar moves a whole number of times per loop, so the GIF never jumps when it restarts. */
  private fun drawWave(canvas: Canvas, angle: Float) {
    val step = (SIZE - BAR) / (BARS - 1)
    for (i in 0 until BARS) {
      val shape = 0.34f + 0.3f * sin(i * 0.9f) * sin(i * 0.37f + 1f)
      val beat = 0.3f * sin(angle * (3 + i % 3) + i * 1.7f)
      val height = WAVE * (shape + beat + 0.06f).coerceIn(0.1f, 1f)
      val x = EDGE + i * step
      rect.set(x, waveMiddle - height / 2f, x + BAR, waveMiddle + height / 2f)
      canvas.drawRoundRect(rect, BAR / 2f, BAR / 2f, wavePaint)
    }
  }

  private fun drawFoot(canvas: Canvas) {
    var x = EDGE
    if (logo != null) {
      val width = LOGO * logo.width / logo.height
      rect.set(x, footMiddle - LOGO / 2f, x + width, footMiddle + LOGO / 2f)
      canvas.drawBitmap(logo, null, rect, logoPaint)
      x += width + 24f
    }
    val baseline = footMiddle - (taglinePaint.ascent() + taglinePaint.descent()) / 2f
    canvas.drawText(taglineText, 0, taglineText.length, x, baseline, taglinePaint)
  }

  private fun layout(text: String, paint: TextPaint, maxLines: Int, width: Float) =
    StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
      .setAlignment(Layout.Alignment.ALIGN_NORMAL)
      .setMaxLines(maxLines)
      .setEllipsize(TextUtils.TruncateAt.END)
      .setIncludePad(false)
      .build()

  private fun textPaint(size: Float, color: Int, weight: Int) =
    songCardPaint(font, size, color, weight)

  companion object {
    private const val DESIGN_WIDTH = 1080f
    private const val DESIGN_HEIGHT = 1920f

    /** The side of the cover, and the width everything under it lines up with. */
    private const val SIZE = 888f
    private const val EDGE = (DESIGN_WIDTH - SIZE) / 2f
    private const val COVER_RADIUS = 48f
    private const val GLOW = 760f
    private const val WAVE = 120f
    private const val BAR = 10f
    private const val BARS = 41
    private const val LOGO = 64f

    fun heightFor(width: Int): Int = (width * DESIGN_HEIGHT / DESIGN_WIDTH).toInt()
  }
}
