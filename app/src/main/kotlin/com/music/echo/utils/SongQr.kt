package echo.music.iad1tya.utils

import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Draws a link as a QR code, so any phone's camera can open it. */
internal object SongQr {
  /** White around the code, in modules: cameras need it to find the edge. */
  private const val MARGIN = 3f

  /** Modules left empty from the centre outwards to make room for the logo. */
  private const val HOLE = 5

  /** Black on a white tile. */
  fun draw(canvas: Canvas, link: String, tile: RectF, corner: Float) {
    val code = Encoder.encode(link, ErrorCorrectionLevel.M).matrix
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = AndroidColor.WHITE
    canvas.drawRoundRect(tile, corner, corner, paint)

    // Whole pixels for every module: a fraction leaves hairlines that some cameras cannot read.
    val module = floor(tile.width() / (code.width + 2 * MARGIN))
    val left = (tile.centerX() - code.width * module / 2f).roundToInt().toFloat()
    val top = (tile.centerY() - code.height * module / 2f).roundToInt().toFloat()
    paint.color = AndroidColor.BLACK
    paint.isAntiAlias = false
    for (y in 0 until code.height) {
      for (x in 0 until code.width) {
        if (code.get(x, y).toInt() != 1) continue
        val px = left + x * module
        val py = top + y * module
        canvas.drawRect(px, py, px + module, py + module, paint)
      }
    }
  }

  /**
   * White with soft corners, for a dark background, at most [size] wide around ([cx], [cy]). The
   * middle is left empty for a logo, which the extra repair data makes up for. Returns that gap.
   */
  fun drawLight(canvas: Canvas, link: String, cx: Float, cy: Float, size: Float): RectF {
    val code = Encoder.encode(link, ErrorCorrectionLevel.H).matrix
    val n = code.width
    val module = floor(size / n)
    val left = (cx - n * module / 2f).roundToInt().toFloat()
    val top = (cy - n * module / 2f).roundToInt().toFloat()
    val middle = (n - 1) / 2
    val soft = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
    val solid = Paint().apply { color = AndroidColor.WHITE }

    fun eye(x: Int, y: Int) = (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7)
    fun on(x: Int, y: Int) =
      x in 0 until n &&
        y in 0 until n &&
        code.get(x, y).toInt() == 1 &&
        !(abs(x - middle) <= HOLE && abs(y - middle) <= HOLE)

    val half = (module / 2f).roundToInt()
    for (y in 0 until n) {
      for (x in 0 until n) {
        if (!on(x, y) || eye(x, y)) continue
        val px = left + x * module
        val py = top + y * module
        val right = px + module
        val bottom = py + module
        canvas.drawRoundRect(px, py, right, bottom, module * 0.4f, module * 0.4f, soft)
        // A side that touches another module is squared off, so the two join.
        if (on(x - 1, y)) canvas.drawRect(px, py, px + half, bottom, solid)
        if (on(x + 1, y)) canvas.drawRect(right - half, py, right, bottom, solid)
        if (on(x, y - 1)) canvas.drawRect(px, py, right, py + half, solid)
        if (on(x, y + 1)) canvas.drawRect(px, bottom - half, right, bottom, solid)
      }
    }

    val ring =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.STROKE
        strokeWidth = module
      }
    for ((x, y) in listOf(0 to 0, n - 7 to 0, 0 to n - 7)) {
      val px = left + x * module
      val py = top + y * module
      val out = RectF(px, py, px + 7 * module, py + 7 * module)
      out.inset(module / 2f, module / 2f)
      canvas.drawRoundRect(out, module * 1.3f, module * 1.3f, ring)
      out.inset(module * 1.5f, module * 1.5f)
      canvas.drawRoundRect(out, module * 0.6f, module * 0.6f, soft)
    }
    val gap = (HOLE + 0.5f) * module
    val x = left + n * module / 2f
    val y = top + n * module / 2f
    return RectF(x - gap, y - gap, x + gap, y + gap)
  }
}
