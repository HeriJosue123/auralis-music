package echo.music.iad1tya.playback

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.ContentMetadata
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

private const val MAX_CAUSE_DEPTH = 16

/** Days with playback between cache cleanups, and the grace a new song gets. */
internal const val CACHE_CLEANUP_LISTENING_DAYS = 5

/**
 * Cached songs to remove: everything that is neither worth keeping (liked, library, playlist, heard
 * twice) nor played on the last listening days, nor [protected] (the song playing now).
 */
internal fun cacheKeysToEvict(
  cached: Set<String>,
  keep: Set<String>,
  playedRecently: Set<String>,
  protected: Set<String>,
): Set<String> = cached - keep - playedRecently - protected

/**
 * True only when every byte of [key] is on disk. The length recorded by the cache wins because the
 * database format row can hold 0, and `isCached(key, 0, 0)` is true for any partial entry.
 */
internal fun Cache.isFullyCached(key: String, fallbackLength: Long? = null): Boolean {
  val length =
    ContentMetadata.getContentLength(getContentMetadata(key)).takeIf { it > 0 }
      ?: fallbackLength?.takeIf { it > 0 }
      ?: return false
  return isCached(key, 0, length)
}

/**
 * True when playback failed because the network is unavailable. Says nothing about the cached audio
 * being damaged, so such an error must never delete it. Walks the whole cause chain: the stream
 * resolver wraps the real exception (e.g. `UnknownHostException`) in generic errors.
 */
internal fun Throwable.isConnectivityFailure(): Boolean =
  generateSequence(this) { it.cause }
    .take(MAX_CAUSE_DEPTH)
    .any { cause ->
      cause is UnknownHostException ||
        cause is SocketException ||
        cause is SocketTimeoutException ||
        (cause as? PlaybackException)?.errorCode ==
          PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
        (cause as? PlaybackException)?.errorCode ==
          PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
    }
