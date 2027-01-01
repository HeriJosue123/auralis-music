package echo.music.iad1tya.voice

import android.app.Activity
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.widget.Toast
import echo.music.iad1tya.MainActivity
import echo.music.iad1tya.R

/**
 * Listens to one request and plays it. The phone's own recogniser does the listening, so no
 * microphone permission is needed; the result goes through the same search as an assistant's
 * "play X". Opened from the search screen, the widget and the icon's shortcut.
 */
class VoiceRequestActivity : Activity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    if (savedInstanceState != null) return
    val listen =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.voice_prompt))
    try {
      @Suppress("DEPRECATION") startActivityForResult(listen, 1)
    } catch (_: ActivityNotFoundException) {
      Toast.makeText(this, R.string.voice_unavailable, Toast.LENGTH_LONG).show()
      finish()
    }
  }

  @Deprecated("Deprecated in Java")
  override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
    val spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
    if (resultCode == RESULT_OK && !spoken.isNullOrBlank()) {
      val command = VoiceCommand.parse(spoken)
      startActivity(
        Intent(this, MainActivity::class.java)
          .setAction(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
          .putExtra(SearchManager.QUERY, command.query)
          .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, command.focus)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
      )
    }
    finish()
  }
}
