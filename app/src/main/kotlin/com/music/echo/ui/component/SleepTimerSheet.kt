package echo.music.iad1tya.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.R
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.utils.makeTimeString
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val MIN_MINUTES = 5
private const val MAX_MINUTES = 120
private val quickMinutes = listOf(15, 30, 45, 60)

/** Minutes for a place on the bar, in steps of five. */
internal fun sleepMinutesAt(fraction: Float): Int =
  (MIN_MINUTES + fraction.coerceIn(0f, 1f) * (MAX_MINUTES - MIN_MINUTES)).let {
    (it / 5f).roundToInt() * 5
  }

internal fun sleepFractionOf(minutes: Int): Float =
  (minutes - MIN_MINUTES).toFloat() / (MAX_MINUTES - MIN_MINUTES)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(playerConnection: PlayerConnection, onDismiss: () -> Unit) {
  val timer = playerConnection.service.sleepTimer
  var timeLeft by remember { mutableLongStateOf(0L) }
  LaunchedEffect(timer.isActive, timer.pauseWhenSongEnd) {
    while (timer.isActive) {
      timeLeft =
        if (timer.pauseWhenSongEnd) {
          playerConnection.displayDuration - playerConnection.displayPosition
        } else {
          timer.triggerTime - System.currentTimeMillis()
        }
      delay(500L)
    }
  }
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    SleepTimerContent(
      timeLeftMs = if (timer.isActive) timeLeft.coerceAtLeast(0L) else null,
      atSongEnd = timer.pauseWhenSongEnd,
      onStart = {
        timer.start(it)
        onDismiss()
      },
      onSongEnd = {
        timer.start(-1)
        onDismiss()
      },
      onClear = {
        timer.clear()
        onDismiss()
      },
    )
  }
}

@Composable
internal fun SleepTimerContent(
  timeLeftMs: Long?,
  atSongEnd: Boolean,
  onStart: (Int) -> Unit,
  onSongEnd: () -> Unit,
  onClear: () -> Unit,
) {
  var minutes by rememberSaveable { mutableIntStateOf(90) }
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = stringResource(R.string.sleep_timer),
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
      modifier = Modifier.padding(bottom = 6.dp),
    )

    if (timeLeftMs != null) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(Modifier.weight(1f)) {
          Text(
            text = makeTimeString(timeLeftMs),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text =
              stringResource(
                if (atSongEnd) R.string.sleep_left_song else R.string.sleep_left,
              ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(onClick = onClear, modifier = Modifier.heightIn(min = 48.dp)) {
          Text(stringResource(R.string.sleep_remove))
        }
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      quickMinutes.forEach { quick ->
        SheetOption(onClick = { onStart(quick) }, modifier = Modifier.weight(1f)) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 14.dp),
          ) {
            Text(
              text = if (quick == 60) "1" else quick.toString(),
              style = MaterialTheme.typography.headlineSmall,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = stringResource(if (quick == 60) R.string.sleep_hour else R.string.sleep_min),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    SheetOption(onClick = onSongEnd, modifier = Modifier.fillMaxWidth()) {
      Text(
        text = stringResource(R.string.end_of_song),
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(vertical = 18.dp),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = stringResource(R.string.sleep_other),
        style = MaterialTheme.typography.titleMedium,
      )
      Text(
        text = pluralStringResource(R.plurals.minute, minutes, minutes),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      LevelBar(
        fraction = sleepFractionOf(minutes),
        onChange = { minutes = sleepMinutesAt(it) },
        label = stringResource(R.string.sleep_other),
        valueText = pluralStringResource(R.plurals.minute, minutes, minutes),
        modifier = Modifier.weight(1f),
      )
      Button(onClick = { onStart(minutes) }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(stringResource(R.string.sleep_start))
      }
    }
  }
}

@Composable
internal fun SheetOption(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
  content: @Composable () -> Unit,
) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
    modifier = modifier,
    content = content,
  )
}
