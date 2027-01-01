package echo.music.iad1tya.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

/** The player's solid bar, for any value from 0 to 1. Tap or drag anywhere in its 48 dp of height. */
@Composable
fun LevelBar(
  fraction: Float,
  onChange: (Float) -> Unit,
  label: String,
  valueText: String,
  modifier: Modifier = Modifier,
  onStart: () -> Unit = {},
  onEnd: () -> Unit = {},
) {
  val change by rememberUpdatedState(onChange)
  val start by rememberUpdatedState(onStart)
  val end by rememberUpdatedState(onEnd)
  val value = fraction.coerceIn(0f, 1f)
  Box(
    modifier =
      modifier
        .height(48.dp)
        .semantics {
          contentDescription = label
          stateDescription = valueText
          progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..1f)
          setProgress {
            start()
            change(it.coerceIn(0f, 1f))
            end()
            true
          }
        }
        .pointerInput(Unit) {
          awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            fun report(x: Float) = change((x / size.width).coerceIn(0f, 1f))
            start()
            report(down.position.x)
            horizontalDrag(down.id) {
              it.consume()
              report(it.position.x)
            }
            end()
          }
        },
    contentAlignment = Alignment.CenterStart,
  ) {
    Box(
      Modifier.fillMaxWidth()
        .height(14.dp)
        .clip(CircleShape)
        .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)),
    ) {
      Box(
        Modifier.fillMaxHeight().fillMaxWidth(value).background(MaterialTheme.colorScheme.primary),
      )
    }
  }
}
