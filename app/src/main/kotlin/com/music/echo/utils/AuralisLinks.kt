package echo.music.iad1tya.utils

/**
 * Links people share. They open the song in Auralis when it is installed and, when it is not, a page
 * with the cover, the download and a link to YouTube Music. Paths and ids are YouTube Music's own, so
 * incoming links go through the same code as YouTube's. Links already shared depend on the host:
 * if it ever changes, keep the old one in the manifest and online.
 */
object AuralisLinks {
  const val HOST = "auralis-music-app.vercel.app"

  private const val YOUTUBE_MUSIC = "https://music.youtube.com/"
  private val shareable = listOf("watch?v=", "playlist?list=", "channel/")

  /** The Auralis link for a YouTube Music one; anything else is returned as it came. */
  fun from(url: String): String {
    val path = url.removePrefix(YOUTUBE_MUSIC)
    return if (path != url && shareable.any(path::startsWith)) "https://$HOST/$path" else url
  }

  fun song(id: String) = from("${YOUTUBE_MUSIC}watch?v=$id")
}
