package echo.music.iad1tya.voice

import androidx.annotation.StringRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.R
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/** What the screen shows: the words so far while it listens, or why it stopped. */
internal data class VoiceState(
  val heard: String = "",
  val done: Boolean = false,
  @param:StringRes val problem: Int? = null,
)

private val auralisColors = listOf(Color(0xFFFF12F5), Color(0xFF5B3CFF), Color(0xFF00F0FF))
private val soft = Color(0xFFA5A5A5)
private const val BARS = 29

/** Auralis listening: black in every theme, with a wave that grows with the voice. */
@Composable
internal fun VoiceScreen(
  state: VoiceState,
  level: Float,
  onRetry: () -> Unit,
  onCancel: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Spacer(Modifier.weight(1f))
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Image(
        painter = painterResource(R.drawable.auralis_logo),
        contentDescription = null,
        modifier = Modifier.size(44.dp),
      )
      Text(
        text = "Auralis Music",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = Color.White,
      )
    }
    Text(
      text =
        when {
          state.problem != null -> stringResource(state.problem)
          state.heard.isNotEmpty() -> state.heard
          else -> stringResource(R.string.voice_listening)
        },
      style = MaterialTheme.typography.headlineLarge,
      fontWeight = FontWeight.Bold,
      color = Color.White,
      textAlign = TextAlign.Center,
      maxLines = 3,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(top = 40.dp).heightIn(min = 88.dp),
    )
    Wave(
      level = if (state.problem == null && !state.done) level else 0f,
      moving = state.problem == null,
      modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth().height(170.dp).padding(top = 16.dp),
    )
    Spacer(Modifier.weight(1f))
    Text(
      text = stringResource(if (state.done) R.string.voice_finding else R.string.voice_prompt),
      style = MaterialTheme.typography.bodyMedium,
      color = soft,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(bottom = 20.dp),
    )
    if (state.problem != null) {
      VoiceButton(R.string.voice_retry, Color.White, Color.Black, onRetry)
      Spacer(Modifier.height(10.dp))
    }
    VoiceButton(android.R.string.cancel, Color(0xFF1D1D1D), Color.White, onCancel)
  }
}

@Composable
private fun VoiceButton(@StringRes text: Int, back: Color, front: Color, onClick: () -> Unit) {
  Button(
    onClick = onClick,
    colors = ButtonDefaults.buttonColors(containerColor = back, contentColor = front),
    modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().height(56.dp),
  ) {
    Text(
      text = stringResource(text),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
    )
  }
}

@Composable
private fun Wave(level: Float, moving: Boolean, modifier: Modifier) {
  val loud by
    animateFloatAsState(level, spring(stiffness = Spring.StiffnessMediumLow), label = "voice")
  var seconds by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(moving) {
    var last = withFrameNanos { it }
    while (moving) {
      withFrameNanos {
        seconds += (it - last) / 1_000_000_000f
        last = it
      }
    }
  }
  Canvas(modifier) {
    val bar = size.width / (BARS * 1.67f)
    val step = (size.width - bar) / (BARS - 1)
    val brush = Brush.horizontalGradient(auralisColors)
    for (i in 0 until BARS) {
      val away = i - (BARS - 1) / 2f
      val beat = 0.45f + 0.55f * abs(sin(i * 1.9f + seconds * (2.2f + i % 4 * 0.5f)))
      val share = exp(-away * away / 60f) * beat * (0.14f + 0.86f * loud)
      val height = (size.height * share).coerceAtLeast(bar)
      drawRoundRect(
        brush = brush,
        topLeft = Offset(i * step, (size.height - height) / 2f),
        size = Size(bar, height),
        cornerRadius = CornerRadius(bar / 2f),
      )
    }
  }
}
