package echo.music.iad1tya.utils

import java.io.IOException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LinkedSongTest {
  private val failing: Pair<String, suspend () -> String?> = "a" to { throw IOException("500") }

  @Test
  fun anErrorMovesOnToTheNextSource() = runTest {
    assertEquals("song", LinkedSong.firstAnswer(listOf(failing, "b" to { "song" })))
    assertEquals(0L, currentTime)
  }

  @Test
  fun keepsAskingWhileTheServerFails() = runTest {
    var calls = 0
    val flaky: Pair<String, suspend () -> String?> =
      "b" to { if (++calls < 5) throw IOException("500") else "song" }
    assertEquals("song", LinkedSong.firstAnswer(listOf(failing, flaky)))
    assertEquals(5, calls)
  }

  @Test
  fun aSilentServerDoesNotBlockTheOthers() = runTest {
    val silent: Pair<String, suspend () -> String?> = "a" to { awaitCancellation() }
    assertEquals("song", LinkedSong.firstAnswer(listOf(silent, "b" to { "song" })))
    assertTrue(currentTime in 1..6_000)
  }

  @Test
  fun givesUpInTheEnd() = runTest { assertNull(LinkedSong.firstAnswer(listOf(failing))) }
}
