package echo.music.iad1tya.spotify

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class SpotifyPagerTest {
  private val library = (1..430).map { "song$it" }

  private fun server(list: List<String>): suspend (Int, Int) -> Pair<List<String>, Int> =
    { offset, limit -> list.drop(offset).take(limit) to list.size }

  @Test
  fun readsEveryPageNotOnlyTheFirstFifty() = runBlocking {
    val pagesSeen = mutableListOf<Int>()
    val (songs, total) =
      fetchAllSpotifyPages(fetchPage = server(library), onPage = { soFar, _ -> pagesSeen += soFar.size })

    assertEquals(library, songs)
    assertEquals(430, total)
    assertEquals(listOf(50, 100, 150, 200, 250, 300, 350, 400, 430), pagesSeen)
  }

  @Test
  fun stopsOnAnEmptyPageEvenIfTheTotalSaysMore() = runBlocking {
    val (songs, _) = fetchAllSpotifyPages(fetchPage = { offset, limit ->
      library.take(120).drop(offset).take(limit) to 430
    })
    assertEquals(120, songs.size)
  }

  @Test
  fun emptyLibraryMakesOneRequest() = runBlocking {
    var calls = 0
    val (songs, total) = fetchAllSpotifyPages(fetchPage = { _, _ -> calls++; emptyList<String>() to 0 })
    assertEquals(0, songs.size)
    assertEquals(0, total)
    assertEquals(1, calls)
  }
}
