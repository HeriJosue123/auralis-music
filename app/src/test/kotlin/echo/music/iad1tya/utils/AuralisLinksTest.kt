package echo.music.iad1tya.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AuralisLinksTest {
  @Test
  fun keepsPathAndId() {
    val host = "https://${AuralisLinks.HOST}"
    assertEquals("$host/watch?v=dQw4w9WgXcQ", AuralisLinks.song("dQw4w9WgXcQ"))
    assertEquals(
      "$host/playlist?list=PL1",
      AuralisLinks.from("https://music.youtube.com/playlist?list=PL1"),
    )
    assertEquals("$host/channel/UC1", AuralisLinks.from("https://music.youtube.com/channel/UC1"))
  }

  @Test
  fun leavesOtherLinksAlone() {
    for (url in listOf("https://open.spotify.com/track/1", "https://music.youtube.com/browse/x")) {
      assertEquals(url, AuralisLinks.from(url))
    }
  }

  @Test
  fun theManifestOpensThatHost() {
    val manifest = java.io.File("src/main/AndroidManifest.xml").readText()
    assertTrue(manifest.contains("android:host=\"${AuralisLinks.HOST}\""))
  }
}
