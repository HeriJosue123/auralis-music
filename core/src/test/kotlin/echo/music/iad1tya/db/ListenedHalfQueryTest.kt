package echo.music.iad1tya.db

import androidx.room.Room
import echo.music.iad1tya.db.entities.Event
import echo.music.iad1tya.db.entities.SongEntity
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class ListenedHalfQueryTest {
  private lateinit var database: InternalDatabase
  private lateinit var dao: DatabaseDao

  @Before
  fun setup() {
    database =
      Room.inMemoryDatabaseBuilder(RuntimeEnvironment.getApplication(), InternalDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    dao = database.dao
  }

  @After
  fun teardown() {
    database.close()
  }

  private suspend fun song(id: String, durationSeconds: Int) =
    dao.insert(SongEntity(id = id, title = id, duration = durationSeconds))

  private suspend fun play(id: String, playTimeMs: Long, daysAgo: Long = 0) =
    dao.insert(
      Event(songId = id, timestamp = LocalDateTime.now().minusDays(daysAgo), playTime = playTimeMs)
    )

  @Test
  fun onlySongsHeardForHalfOfTheirLengthInOnePlayAreListed() = runBlocking {
    song("half", durationSeconds = 200)
    play("half", 100_000)
    song("short", durationSeconds = 200)
    play("short", 30_000)
    play("short", 60_000) // two short plays do not add up to "listened"
    song("never", durationSeconds = 200)
    song("unknownLength", durationSeconds = -1)
    play("unknownLength", 500_000)

    assertEquals(listOf("half"), dao.songIdsPlayedAtLeastHalf())
  }

  @Test
  fun songsWorthKeepingAreFavoritesLibraryAndSongsHeardTwice() = runBlocking {
    dao.insert(SongEntity(id = "liked", title = "liked", liked = true))
    dao.insert(SongEntity(id = "library", title = "library", inLibrary = LocalDateTime.now()))
    song("twice", durationSeconds = 200)
    play("twice", 150_000)
    play("twice", 120_000)
    song("radioOnce", durationSeconds = 200)
    play("radioOnce", 200_000)
    song("skippedTwice", durationSeconds = 200)
    play("skippedTwice", 20_000)
    play("skippedTwice", 20_000)

    assertEquals(
      setOf("liked", "library", "twice"),
      dao.songIdsWorthKeepingInCache().toSet(),
    )
  }

  @Test
  fun recentPlaysCountListeningDaysNotCalendarDays() = runBlocking {
    song("old", durationSeconds = 200)
    play("old", 100_000, daysAgo = 40)
    for (day in 0L until 5L) {
      song("day$day", durationSeconds = 200)
      play("day$day", 100_000, daysAgo = day * 3) // one listening day every three days
    }

    // The last five listening days span two weeks, and the song from 40 days ago is outside them.
    assertEquals(
      (0 until 5).map { "day$it" }.toSet(),
      dao.songIdsPlayedOnLastListeningDays(5).toSet(),
    )
    assertEquals(6, dao.listeningDaysSince(0L))
  }
}
