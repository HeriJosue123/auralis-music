package echo.music.iad1tya.ui.newyear

import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.db.entities.SongEntity
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NewYearSongTest {
  private val now = LocalDateTime.of(2026, 12, 31, 20, 0)

  private fun song(id: String) = Song(song = SongEntity(id = id, title = id), artists = emptyList())

  @Test
  fun prefersTodayAndThenLooksFurtherBack() = runBlocking {
    val today = mostPlayed(now) { listOf(song("aaaaaaaaaaa")) }
    assertEquals(listOf("aaaaaaaaaaa"), today.map { it.id })
    val asked = mutableListOf<LocalDateTime>()
    val month =
      mostPlayed(now) { from ->
        asked += from
        // Files on the phone have no YouTube id, so they can't be fetched.
        if (asked.size == 1) listOf(song("local:12")) else listOf(song("bbbbbbbbbbb"))
      }
    assertEquals(listOf("bbbbbbbbbbb"), month.map { it.id })
    assertEquals(listOf(now.minusDays(1), now.minusDays(30)), asked)
  }

  @Test
  fun aNewListenerHearsNothing() = runBlocking {
    assertTrue(mostPlayed(now) { emptyList() }.isEmpty())
  }

  @Test
  fun theClipFitsInsideTheSong() {
    assertEquals(25_000L, clipStartMs(200))
    assertEquals(15_000L, clipStartMs(40))
    assertEquals(0L, clipStartMs(10))
    assertEquals(0L, clipStartMs(-1))
  }

  @Test
  fun theClipFadesInAndOut() {
    assertEquals(0f, clipVolume(0), 0f)
    assertEquals(0.85f, clipVolume(10_000), 0.001f)
    assertTrue(clipVolume(CLIP_MS - 1_000) < 0.5f)
    assertEquals(0f, clipVolume(CLIP_MS), 0f)
  }
}
