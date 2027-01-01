package echo.music.iad1tya.utils

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = android.app.Application::class)
class SongQrTest {
  private val link = AuralisLinks.song("stOSPNr_FA4")
  private val logo = Bitmap.createBitmap(200, 154, Bitmap.Config.ARGB_8888).apply {
    eraseColor(Color.MAGENTA)
  }

  private fun card(title: String) =
    SongCardRenderer(title, "Los Legendarios, Wisin", null, logo, link, SongCardTexts("a", "b", "c", "d", "e", "f"))

  private fun read(bitmap: Bitmap, lightOnDark: Boolean = false): String {
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val plain = RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
    val source = if (lightOnDark) plain.invert() else plain
    return QRCodeReader()
      .decode(BinaryBitmap(HybridBinarizer(source)), mapOf(DecodeHintType.TRY_HARDER to true))
      .text
  }

  @Test
  fun theSharedImageOpensTheSong() {
    assertEquals(link, read(card("Mari Mari").renderStill()))
    assertEquals(link, read(card("Un titulo tan largo que ocupa dos lineas de la tarjeta").renderStill()))
  }

  @Test
  fun theCodeCardOpensTheSongEvenWithTheLogoOnIt() {
    assertEquals(link, read(card("Mari Mari").renderCode(), lightOnDark = true))
  }
}
