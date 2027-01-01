package echo.music.iad1tya.utils

import com.music.innertube.YouTube
import com.music.innertube.models.WatchEndpoint
import com.music.innertube.models.YouTubeClient.Companion.WEB_REMIX
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.models.MediaMetadata
import echo.music.iad1tya.models.toMediaMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/**
 * The song of a link or a code. While the app is starting the server can answer with an error for a
 * few seconds: the song is looked for on the phone first, then in three separate ways, and again
 * after a pause, so one failed answer never leaves the link without its song.
 */
object LinkedSong {
  private const val TAG = "LinkedSong"
  private const val ANSWER_TIMEOUT_MS = 5_000L
  internal val PAUSES_MS = listOf(0L, 400L, 800L, 1_500L, 2_500L, 4_000L)

  suspend fun find(videoId: String, database: MusicDatabase): MediaMetadata? =
    firstAnswer(
      listOf(
        "phone" to
          {
            database.getSongById(videoId)?.takeIf { it.song.title.isNotBlank() }?.toMediaMetadata()
          },
        "queue" to
          {
            YouTube.queue(listOf(videoId)).getOrThrow().firstOrNull()?.toMediaMetadata()
          },
        "next" to
          {
            YouTube.next(WatchEndpoint(videoId = videoId))
              .getOrThrow()
              .items
              .firstOrNull { it.id == videoId }
              ?.toMediaMetadata()
          },
        "player" to { fromPlayer(videoId) },
      ),
    )

  /** Asks each source in turn, and all of them again after each pause, until one has an answer. */
  internal suspend fun <T : Any> firstAnswer(
    sources: List<Pair<String, suspend () -> T?>>,
    pausesMs: List<Long> = PAUSES_MS,
    timeoutMs: Long = ANSWER_TIMEOUT_MS,
  ): T? {
    pausesMs.forEachIndexed { round, pause ->
      delay(pause)
      for ((name, ask) in sources) {
        val answer =
          withTimeoutOrNull(timeoutMs) {
            try {
              ask()
            } catch (e: CancellationException) {
              throw e
            } catch (e: Exception) {
              Timber.tag(TAG).w("%s failed in round %d: %s", name, round, e.message?.take(120))
              null
            }
          }
        if (answer != null) {
          Timber.tag(TAG).d("found by %s in round %d", name, round)
          return answer
        }
      }
    }
    return null
  }

  private suspend fun fromPlayer(videoId: String): MediaMetadata? {
    val details =
      YouTube.player(videoId, client = WEB_REMIX).getOrThrow().videoDetails ?: return null
    return MediaMetadata(
      id = videoId,
      title = details.title?.takeIf { it.isNotBlank() } ?: return null,
      artists =
        listOfNotNull(details.author?.let { MediaMetadata.Artist(id = details.channelId, name = it) }),
      duration = details.lengthSeconds.toIntOrNull() ?: -1,
      thumbnailUrl = details.thumbnail.thumbnails.lastOrNull()?.url,
      musicVideoType = details.musicVideoType,
    )
  }
}
