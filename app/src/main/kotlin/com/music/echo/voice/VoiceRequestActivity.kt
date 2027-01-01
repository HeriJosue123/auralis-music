package echo.music.iad1tya.voice

import android.Manifest
import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.provider.MediaStore
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import echo.music.iad1tya.MainActivity
import echo.music.iad1tya.R
import echo.music.iad1tya.ui.theme.echomusicTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Listens to one request and plays it, on Auralis's own screen. The phone's speech service turns
 * the voice into words; the result goes through the same search as an assistant's "play X". Without
 * microphone permission, or if that service fails, the phone's own dialog takes over. Opened from
 * the search screen, the widget and the icon's shortcut.
 */
class VoiceRequestActivity : ComponentActivity() {
  private var state by mutableStateOf(VoiceState())
  private var level by mutableFloatStateOf(0f)
  private var recognizer: SpeechRecognizer? = null

  private val audio by lazy { getSystemService(AudioManager::class.java) }
  // The music pauses while it listens, or the microphone would hear it too.
  private val quiet =
    AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_ASSISTANT)
          .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
          .build()
      )
      .build()

  private val askPermission =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) listen() else useSystemDialog()
    }

  private val systemDialog =
    registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      val spoken = result.data?.spoken()
      if (result.resultCode == RESULT_OK && spoken != null) play(spoken) else finish()
    }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )
    setContent {
      echomusicTheme(darkTheme = true, pureBlack = true) {
        VoiceScreen(state = state, level = level, onRetry = ::listen, onCancel = ::finish)
      }
    }
    // After a restart the permission or dialog launched before still delivers its answer.
    if (savedInstanceState != null) return
    val allowed =
      ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    when {
      !SpeechRecognizer.isRecognitionAvailable(this) -> useSystemDialog()
      allowed -> listen()
      else -> askPermission.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  override fun onStop() {
    super.onStop()
    // Leaving the screen ends the request; a permission or system dialog on top does not.
    if (recognizer != null) finish()
  }

  override fun onDestroy() {
    release()
    super.onDestroy()
  }

  private fun listen() {
    release()
    state = VoiceState()
    audio.requestAudioFocus(quiet)
    recognizer =
      SpeechRecognizer.createSpeechRecognizer(this).apply {
        setRecognitionListener(Listener())
        startListening(request().putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
      }
  }

  private fun release() {
    recognizer?.destroy()
    recognizer = null
    level = 0f
    audio.abandonAudioFocusRequest(quiet)
  }

  private fun request() =
    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
      .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)

  private fun useSystemDialog() {
    release()
    try {
      systemDialog.launch(
        request().putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.voice_prompt))
      )
    } catch (_: ActivityNotFoundException) {
      Toast.makeText(this, R.string.voice_unavailable, Toast.LENGTH_LONG).show()
      finish()
    }
  }

  private fun play(spoken: String) {
    val command = VoiceCommand.parse(spoken)
    startActivity(
      Intent(this, MainActivity::class.java)
        .setAction(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
        .putExtra(SearchManager.QUERY, command.query)
        .putExtra(MediaStore.EXTRA_MEDIA_FOCUS, command.focus)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    finish()
  }

  private fun Intent.spoken() =
    getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.takeIf {
      it.isNotBlank()
    }

  private fun Bundle?.words() =
    this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf {
      it.isNotBlank()
    }

  private inner class Listener : RecognitionListener {
    override fun onRmsChanged(rmsdB: Float) {
      level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
    }

    override fun onPartialResults(partialResults: Bundle?) {
      partialResults.words()?.let { if (!state.done) state = VoiceState(heard = it) }
    }

    override fun onResults(results: Bundle?) {
      val spoken = results.words() ?: return stop(R.string.voice_nothing)
      if (state.done) return
      state = VoiceState(heard = spoken, done = true)
      // Long enough to read what it understood before the music starts.
      lifecycleScope.launch {
        delay(600)
        play(spoken)
      }
    }

    override fun onError(error: Int) {
      if (state.done) return
      when (error) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> stop(R.string.voice_nothing)
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> stop(R.string.voice_offline)
        else -> useSystemDialog()
      }
    }

    private fun stop(problem: Int) {
      release()
      state = VoiceState(problem = problem)
    }

    override fun onReadyForSpeech(params: Bundle?) = Unit

    override fun onBeginningOfSpeech() = Unit

    override fun onBufferReceived(buffer: ByteArray?) = Unit

    override fun onEndOfSpeech() {
      level = 0f
    }

    override fun onEvent(eventType: Int, params: Bundle?) = Unit
  }
}
