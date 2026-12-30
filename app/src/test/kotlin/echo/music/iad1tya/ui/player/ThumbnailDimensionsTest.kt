package echo.music.iad1tya.ui.player

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThumbnailDimensionsTest {
  /** Size of the artwork and of the area it is centred in, below the header. */
  private fun layout(width: Dp, height: Dp): Pair<Dp, Dp> {
    val area = height - portraitHeaderHeight(width, height)
    return calculateThumbnailDimensions(width, area).thumbnailSize to area
  }

  @Test
  fun tallScreensKeepTheUsualSizeAndHeader() {
    assertEquals(48.dp, portraitHeaderHeight(360.dp, 480.dp))
    assertEquals(296.dp, layout(360.dp, 480.dp).first)
  }

  @Test
  fun shortScreenGivesUpTheHeaderInsteadOfTheArtwork() {
    // Samsung A17 report: 384 dp wide, about 353 dp left for the header and the artwork.
    val (size, area) = layout(384.dp, 353.dp)
    assertEquals(320.dp, size)
    assertTrue(area - size >= ArtworkVerticalGap * 2)
  }

  @Test
  fun artworkAlwaysFitsWithItsGapOnAnyScreen() {
    for (width in 300..600 step 12) {
      for (height in 60..700 step 10) {
        val (size, area) = layout(width.dp, height.dp)
        assertTrue("$width x $height", size >= 0.dp)
        assertTrue("$width x $height", size <= width.dp - 64.dp)
        assertTrue("$width x $height", size + ArtworkVerticalGap * 2 <= area + 0.01.dp)
      }
    }
  }
}
