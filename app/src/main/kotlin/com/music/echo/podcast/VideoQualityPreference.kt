package echo.music.iad1tya.podcast

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.datastore.preferences.core.stringPreferencesKey

/** Auralis: which resolution the song/video player starts with. */
enum class VideoQualityPreference(val targetHeight: Int?) {
  AUTO(null),
  P480(480),
  P720(720),
  P1080(1080),
}

val VideoQualityKey = stringPreferencesKey("auralisVideoQuality")

/**
 * Picks the starting track. AUTO = 1080p on Wi-Fi (unmetered), 480p on mobile data. A fixed
 * choice uses that height or the closest lower one; if none is lower, the smallest available.
 */
fun pickDefaultVideoTrack(
  context: Context,
  tracks: List<VideoTrackOption>,
  preference: VideoQualityPreference,
): VideoTrackOption? {
  if (tracks.isEmpty()) return null
  val target = preference.targetHeight ?: if (isUnmeteredNetwork(context)) 1080 else 480
  return tracks.firstOrNull { it.height == target }
    ?: tracks.filter { it.height < target }.maxByOrNull { it.height }
    ?: tracks.minByOrNull { it.height }
}

private fun isUnmeteredNetwork(context: Context): Boolean =
  runCatching {
      val cm = context.getSystemService(ConnectivityManager::class.java)
      val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }
    .getOrDefault(false)
