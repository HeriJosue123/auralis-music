package echo.music.iad1tya.voice

import android.provider.MediaStore

/** What was asked for, and the media focus of the request (null: whatever matches best). */
data class VoiceCommand(val query: String, val focus: String?) {
  companion object {
    private val flags = setOf(RegexOption.IGNORE_CASE)
    private const val PLAYLIST_WORD = "(?:play\\s?list|lista(?:\\s+de\\s+reproducci[oó]n)?)"

    /** "Poné", "reproduce", "quiero escuchar"... only at the start and with something after it. */
    private val ask =
      Regex(
        "^(?:(?:oye|hey)\\s+)?(?:auralis\\s+)?(?:por\\s+favor\\s+)?" +
          "(?:(?:me\\s+)?(?:puedes|pod[eé]s)\\s+(?:poner(?:me)?|reproducir(?:me)?)" +
          "|(?:quiero|quisiera)\\s+(?:escuchar|o[ií]r)" +
          "|p[oó]n(?:me|é|e|éme|eme|ga)?|reproduc(?:e|[ií]|ir)|escuchar|play)\\s+(?=\\S)",
        flags,
      )
    private val politeEnd = Regex("\\s+por\\s+favor$", flags)
    private val anything =
      Regex("^(?:algo(?:\\s+de\\s+m[uú]sica)?|m[uú]sica|lo\\s+que\\s+sea|cualquier\\s+cosa)$", flags)

    private val kinds =
      listOf(
        Regex("^(?:(?:mi|la|una|el|my)\\s+)?$PLAYLIST_WORD\\s+(?:(?:de|llamada)\\s+)?(.+)$", flags) to
          MediaStore.Audio.Playlists.ENTRY_CONTENT_TYPE,
        Regex("^(?:el\\s+|un\\s+)?(?:[aá]lbum|disco)\\s+(?:(?:de|llamado)\\s+)?(.+)$", flags) to
          MediaStore.Audio.Albums.ENTRY_CONTENT_TYPE,
        Regex("^(?:algo|m[uú]sica|canciones)\\s+de\\s+(.+)$", flags) to
          MediaStore.Audio.Artists.ENTRY_CONTENT_TYPE,
        Regex("^la\\s+canci[oó]n\\s+(?:llamada\\s+)?(?!del?\\s)(.+)$", flags) to
          MediaStore.Audio.Media.ENTRY_CONTENT_TYPE,
      )

    fun parse(spoken: String): VoiceCommand {
      val said = spoken.trim().trimEnd('.', '!', '?').replace(politeEnd, "")
      val text = said.replaceFirst(ask, "").trim()
      if (anything.matches(text)) return VoiceCommand("", null)
      for ((pattern, focus) in kinds) {
        pattern.find(text)?.let { return VoiceCommand(it.groupValues[1].trim(), focus) }
      }
      return VoiceCommand(text, null)
    }
  }
}
