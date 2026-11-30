package echo.music.iad1tya.playback

import androidx.media3.common.PlaybackException
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class PlaybackCachePolicyTest {
  private fun playbackError(code: Int, cause: Throwable? = null) =
    PlaybackException("error", cause, code)

  @Test
  fun offlineErrorWrappedByTheStreamResolverIsAConnectivityFailure() {
    // Real chain seen on the device: REMOTE_ERROR -> resolver exception -> UnknownHostException.
    val resolver = IOException("Unable to fetch stream data", UnknownHostException("www.youtube.com"))
    val wrapped = playbackError(PlaybackException.ERROR_CODE_REMOTE_ERROR, resolver)
    val outer = playbackError(PlaybackException.ERROR_CODE_UNSPECIFIED, RuntimeException(wrapped))

    assertTrue(outer.isConnectivityFailure())
  }

  @Test
  fun connectionAndTimeoutErrorsAreConnectivityFailures() {
    assertTrue(IOException(ConnectException("refused")).isConnectivityFailure())
    assertTrue(IOException(SocketTimeoutException("timeout")).isConnectivityFailure())
    assertTrue(
      playbackError(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED)
        .isConnectivityFailure()
    )
    assertTrue(
      playbackError(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)
        .isConnectivityFailure()
    )
  }

  @Test
  fun damagedAudioErrorsStillAllowClearingTheCache() {
    assertFalse(
      playbackError(PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED)
        .isConnectivityFailure()
    )
    assertFalse(
      playbackError(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE)
        .isConnectivityFailure()
    )
    assertFalse(
      playbackError(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS).isConnectivityFailure()
    )
  }

  private fun withCache(block: (SimpleCache) -> Unit) {
    val dir = Files.createTempDirectory("cache-policy").toFile()
    val cache =
      SimpleCache(
        dir,
        NoOpCacheEvictor(),
        StandaloneDatabaseProvider(RuntimeEnvironment.getApplication()),
      )
    try {
      block(cache)
    } finally {
      cache.release()
      dir.deleteRecursively()
    }
  }

  private fun SimpleCache.store(key: String, totalLength: Long, storedLength: Long) {
    applyContentMetadataMutations(
      key,
      ContentMetadataMutations().also {
        ContentMetadataMutations.setContentLength(it, totalLength)
      },
    )
    val hole = startReadWrite(key, 0, storedLength)
    val file = startFile(key, 0, storedLength)
    file.writeBytes(ByteArray(storedLength.toInt()))
    commitFile(file, storedLength)
    releaseHoleSpan(hole)
  }

  @Test
  fun partialSongIsNotCompleteEvenWhenDatabaseLengthIsZero() = withCache { cache ->
    cache.store("partial", totalLength = 100, storedLength = 40)

    assertFalse(cache.isFullyCached("partial", fallbackLength = 0))
  }

  @Test
  fun completeSongIsCompleteEvenWhenDatabaseLengthIsZero() = withCache { cache ->
    cache.store("complete", totalLength = 100, storedLength = 100)

    assertTrue(cache.isFullyCached("complete", fallbackLength = 0))
  }

  @Test
  fun unknownSongIsNotComplete() = withCache { cache ->
    assertFalse(cache.isFullyCached("missing", fallbackLength = null))
  }

  @Test
  fun cleanupRemovesOnlySongsThatNeverEarnedTheirPlace() {
    val evict =
      cacheKeysToEvict(
        cached = setOf("radioOnce", "favorite", "heardTwice", "yesterday", "playingNow"),
        keep = setOf("favorite", "heardTwice", "notCached"),
        playedRecently = setOf("yesterday"),
        protected = setOf("playingNow"),
      )

    assertEquals(setOf("radioOnce"), evict)
  }

  @Test
  fun cyclicCauseChainDoesNotHang() {
    val first = IOException("first")
    val second = IOException("second", first)
    first.initCause(second)

    assertFalse(first.isConnectivityFailure())
  }
}
