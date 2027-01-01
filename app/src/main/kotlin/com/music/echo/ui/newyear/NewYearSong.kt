package echo.music.iad1tya.ui.newyear

import android.content.Context
import android.media.AudioManager
import android.net.ConnectivityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.getSystemService
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.music.echo.playback.ChunkedDataSource
import com.music.innertube.YouTube
import echo.music.iad1tya.constants.AudioQuality
import echo.music.iad1tya.db.MusicDatabase
import echo.music.iad1tya.db.entities.Song
import echo.music.iad1tya.utils.YTPlayerUtils
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import timber.log.Timber

/** The song heard behind the greeting, as the screen shows it. */
class NewYearSong(val title: String, val artist: String) {
  var muted by mutableStateOf(false)
}

/**
 * Plays a piece of what the listener has played most, and returns it while it is heard. Stays silent
 * for a new listener, without a connection, or when something is already playing on the phone.
 */
@Composable
fun rememberNewYearSong(database: MusicDatabase): NewYearSong? {
  val context = LocalContext.current
  val lifecycle = LocalLifecycleOwner.current.lifecycle
  var song by remember { mutableStateOf<NewYearSong?>(null) }
  val player = remember {
    ExoPlayer.Builder(context)
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(C.USAGE_MEDIA)
          .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
          .build(),
        /* handleAudioFocus= */ true,
      )
      .setHandleAudioBecomingNoisy(true)
      .build()
  }

  DisposableEffect(player) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_STOP) player.pause()
    }
    val listener =
      object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
          Timber.tag(TAG).w(error, "the New Year song could not be played")
          song = null
        }

        override fun onPlaybackStateChanged(state: Int) {
          if (state == Player.STATE_ENDED) song = null
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
          if (!playWhenReady) song = null
        }
      }
    lifecycle.addObserver(observer)
    player.addListener(listener)
    onDispose {
      lifecycle.removeObserver(observer)
      player.release()
    }
  }

  LaunchedEffect(player) {
    if (isSomethingPlaying(context)) return@LaunchedEffect
    val songs =
      withContext(Dispatchers.IO) {
        mostPlayed(LocalDateTime.now()) { from ->
          database
            .mostPlayedSongs(
              fromTimeStamp = from.toInstant(ZoneOffset.UTC).toEpochMilli(),
              limit = CANDIDATES,
            )
            .first()
        }
      }
    for (candidate in songs) {
      val stream = streamFor(context, candidate.id) ?: continue
      // Finding the stream takes a moment; the listener may have started something meanwhile.
      if (isSomethingPlaying(context)) return@LaunchedEffect
      if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@LaunchedEffect
      val current =
        NewYearSong(candidate.song.title, candidate.artists.joinToString(", ") { it.name })
      val start = clipStartMs(candidate.song.duration)
      player.volume = 0f
      player.setMediaSource(
        DefaultMediaSourceFactory(
            ChunkedDataSource.Factory(
              OkHttpDataSource.Factory(OkHttpClient.Builder().proxy(YouTube.proxy).build())
                .setDefaultRequestProperties(stream.headers.orEmpty()),
              RANGE_BYTES,
            )
          )
          .createMediaSource(
            MediaItem.Builder()
              .setUri(stream.streamUrl)
              .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                  .setStartPositionMs(start)
                  .setEndPositionMs(start + CLIP_MS)
                  .build()
              )
              .build()
          )
      )
      player.prepare()
      player.play()
      song = current
      while (song === current) {
        player.volume = if (current.muted) 0f else clipVolume(player.currentPosition)
        delay(50)
      }
      return@LaunchedEffect
    }
  }
  return song
}

private fun isSomethingPlaying(context: Context): Boolean =
  context.getSystemService<AudioManager>()?.isMusicActive == true

private suspend fun streamFor(context: Context, id: String): YTPlayerUtils.PlaybackData? {
  val connectivity = context.getSystemService<ConnectivityManager>() ?: return null
  return try {
    withContext(Dispatchers.IO) {
      YTPlayerUtils.playerResponseForPlayback(
          videoId = id,
          audioQuality = AudioQuality.MEDIUM,
          connectivityManager = connectivity,
        )
        .getOrNull()
    }
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    Timber.tag(TAG).w(e, "no stream for the New Year song")
    null
  }
}

/** The most played songs of the last day; failing that, of the last month; failing that, ever. */
internal suspend fun mostPlayed(
  now: LocalDateTime,
  query: suspend (from: LocalDateTime) -> List<Song>,
): List<Song> {
  for (from in listOf(now.minusDays(1), now.minusDays(30), LocalDateTime.of(1970, 1, 1, 0, 0))) {
    val songs = query(from).filter { YOUTUBE_ID.matches(it.id) && it.song.duration <= LONGEST_SONG_S }
    if (songs.isNotEmpty()) return songs
  }
  return emptyList()
}

/** Past the intro, but early enough for the whole clip to fit in a short song. */
internal fun clipStartMs(durationSeconds: Int): Long =
  if (durationSeconds <= 0) 0L
  else (durationSeconds * 1000L - CLIP_MS).coerceIn(0L, LATEST_START_MS)

/** Fades in at the start of the clip and out at its end. */
internal fun clipVolume(positionMs: Long): Float =
  minOf(positionMs / FADE_IN_MS, (CLIP_MS - positionMs) / FADE_OUT_MS, 1f).coerceAtLeast(0f) *
    PEAK_VOLUME

private const val TAG = "NewYearSong"
private const val CANDIDATES = 5

/** Anything longer is a podcast or a mix. */
private const val LONGEST_SONG_S = 15 * 60
private const val RANGE_BYTES = 1024 * 1024L
internal const val CLIP_MS = 25_000L

/** Some URLs only serve their first MiB, about a minute; the clip stays inside it. */
private const val LATEST_START_MS = 25_000L
private const val FADE_IN_MS = 1_500f
private const val FADE_OUT_MS = 3_000f
private const val PEAK_VOLUME = 0.85f
private val YOUTUBE_ID = Regex("[A-Za-z0-9_-]{11}")
