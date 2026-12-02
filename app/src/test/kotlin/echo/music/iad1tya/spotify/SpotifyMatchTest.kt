package echo.music.iad1tya.spotify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cases taken from real YouTube Music results for Spotify tracks that used to play the wrong song
 * ("DM - Remix" played the original "DM", or a different song with the same name).
 */
class SpotifyMatchTest {

  private fun score(
    spTitle: String,
    spArtist: String,
    spSec: Int,
    ytTitle: String,
    ytArtist: String,
    ytSec: Int,
  ) = SpotifyMapper.matchScore(spTitle, spArtist, spSec * 1000, ytTitle, ytArtist, ytSec)

  private val dmArtists = "The Rudeboyz Maikel Delacalle Jory Boy Lyanno Cauty Tommy Boysen"

  @Test
  fun remixTrackPrefersTheRemixOverTheOriginal() {
    val remix =
      score("DM - Remix", dmArtists, 255,
        "DM (Remix) (feat. Lyanno, Cauty & Tommy Boysen)", "The Rudeboyz Maikel Delacalle Jory Boy", 255)
    val original =
      score("DM - Remix", dmArtists, 255, "DM", "The Rudeboyz Maikel Delacalle Lyanno", 215)
    assertTrue("remix=$remix original=$original", remix > original + 0.3)
  }

  @Test
  fun originalTrackPrefersTheOriginalOverTheRemix() {
    val original = score("DM", "The Rudeboyz Maikel Delacalle Lyanno", 215, "DM", "The Rudeboyz Maikel Delacalle Lyanno", 215)
    val remix =
      score("DM", "The Rudeboyz Maikel Delacalle Lyanno", 215,
        "DM (Remix) (feat. Lyanno, Cauty & Tommy Boysen)", "The Rudeboyz Maikel Delacalle Jory Boy", 255)
    assertTrue("original=$original remix=$remix", original > remix + 0.3)
  }

  @Test
  fun sameTitleByAnotherArtistIsNotTheSameSong() {
    val wrong = score("DM - Remix", dmArtists, 255, "DM (Remix)", "Young Flow", 250)
    val right =
      score("DM - Remix", dmArtists, 255,
        "DM (Remix) (feat. Lyanno, Cauty & Tommy Boysen)", "The Rudeboyz Maikel Delacalle Jory Boy", 255)
    assertTrue("wrong=$wrong right=$right", right > wrong + 0.25)
    assertFalse(SpotifyMapper.artistsOverlap(dmArtists.split("  "), listOf("Young Flow")))
    assertFalse(
      SpotifyMapper.artistsOverlap(
        listOf("The Rudeboyz", "Maikel Delacalle", "Jory Boy"), listOf("Young Flow")))
    assertTrue(
      SpotifyMapper.artistsOverlap(
        listOf("Maikel Delacalle", "Jory Boy"), listOf("The Rudeboyz", "Maikel Delacalle")))
  }

  @Test
  fun accentsDoNotBreakTheMatch() {
    assertEquals(SpotifyMapper.baseTitle("Explícale"), SpotifyMapper.baseTitle("Explicale"))
    assertTrue(SpotifyMapper.artistsOverlap(listOf("Ñengo Flow"), listOf("Nengo Flow")))
    val s = score("Explícale", "Yandel Bad Bunny", 236, "Explicale", "Yandel, Bad Bunny", 236)
    assertTrue("s=$s", s > 0.9)
  }

  @Test
  fun versionTagsAreDetected() {
    assertEquals(setOf("remix"), SpotifyMapper.versionTags("DM - Remix"))
    assertEquals(setOf("live"), SpotifyMapper.versionTags("Tusa (En Vivo)"))
    assertEquals(setOf("slowed"), SpotifyMapper.versionTags("Song - Slowed + Reverb"))
    assertTrue(SpotifyMapper.versionTags("DM").isEmpty())
    assertEquals("dance with me", SpotifyMapper.baseTitle("Dance With Me"))
    assertEquals("dm", SpotifyMapper.baseTitle("DM - Remix"))
  }
}
