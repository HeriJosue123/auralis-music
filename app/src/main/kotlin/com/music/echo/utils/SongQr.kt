package echo.music.iad1tya.utils

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Draws a link as a QR code on a white rounded tile, so any phone's camera can open it. */
internal object SongQr {
  /** White around the code, in modules: cameras need it to find the edge. */
  private const val MARGIN = 3f

  /** Modules left empty from the centre outwards to make room for the logo. */
  private const val HOLE = 4

  /** With a [logo] in the middle the code carries more repair data, so the gap does not matter. */
  fun draw(canvas: Canvas, link: String, tile: RectF, corner: Float, logo: Bitmap? = null) {
    val level = if (logo != null) ErrorCorrectionLevel.H else ErrorCorrectionLevel.M
    val code = Encoder.encode(link, level).matrix
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    paint.color = AndroidColor.WHITE
    canvas.drawRoundRect(tile, corner, corner, paint)

    // Whole pixels for every module: a fraction leaves hairlines that some cameras cannot read.
    val module = floor(tile.width() / (code.width + 2 * MARGIN))
    val left = (tile.centerX() - code.width * module / 2f).roundToInt().toFloat()
    val top = (tile.centerY() - code.height * module / 2f).roundToInt().toFloat()
    val middle = (code.width - 1) / 2
    val ink = Paint().apply { color = AndroidColor.BLACK }
    for (y in 0 until code.height) {
      for (x in 0 until code.width) {
        if (code.get(x, y).toInt() != 1) continue
        if (logo != null && abs(x - middle) <= HOLE && abs(y - middle) <= HOLE) continue
        canvas.drawRect(
          left + x * module,
          top + y * module,
          left + (x + 1) * module,
          top + (y + 1) * module,
          ink,
        )
      }
    }
    if (logo != null) {
      val half = (HOLE - 0.5f) * module
      val tall = half * logo.height / logo.width
      val x = left + code.width * module / 2f
      val y = top + code.height * module / 2f
      canvas.drawBitmap(logo, null, RectF(x - half, y - tall, x + half, y + tall), paint)
    }
  }
}
