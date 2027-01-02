package echo.music.iad1tya.ui.component

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import echo.music.iad1tya.R
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.utils.makeTimeString
import java.util.Calendar
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private const val STEP = 5
private const val MAX_MINUTES = 120
private const val MINUTE_MS = 60_000L

/** Minutes for a place on the bar, from five minutes to two hours in steps of five. */
internal fun sleepMinutesAt(fraction: Float): Int =
  STEP + (fraction.coerceIn(0f, 1f) * (MAX_MINUTES - STEP) / STEP).roundToInt() * STEP

internal fun sleepFractionOf(minutes: Int): Float =
  (minutes - STEP).toFloat() / (MAX_MINUTES - STEP)

@Composable
fun SleepTimerDialog(playerConnection: PlayerConnection, onDismiss: () -> Unit) {
  val timer = playerConnection.service.sleepTimer
  var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      now = System.currentTimeMillis()
      delay(500L)
    }
  }
  val leftMs =
    when {
      timer.pauseWhenSongEnd -> playerConnection.displayDuration - playerConnection.displayPosition
      timer.isActive -> timer.triggerTime - now
      else -> null
    }
  Dialog(onDismissRequest = onDismiss) {
    SleepTimerCard(
      leftMs = leftMs?.coerceAtLeast(0L),
      atSongEnd = timer.pauseWhenSongEnd,
      now = now,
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
      onDismiss = onDismiss,
    )
  }
}

/** A small card: the time and its bar, or what is left when a timer is already counting. */
@Composable
internal fun SleepTimerCard(
  leftMs: Long?,
  atSongEnd: Boolean,
  now: Long,
  onStart: (Int) -> Unit,
  onSongEnd: () -> Unit,
  onClear: () -> Unit,
  onDismiss: () -> Unit,
) {
  var minutes by rememberSaveable { mutableIntStateOf(30) }
  var changing by rememberSaveable { mutableStateOf(false) }
  val left = leftMs.takeUnless { changing }
  val length = pluralStringResource(R.plurals.minute, minutes, minutes)
  val haptics = LocalHapticFeedback.current

  Surface(
    shape = RoundedCornerShape(28.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
    modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          painter = painterResource(R.drawable.bedtime),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = stringResource(R.string.sleep_timer),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Text(
        text = if (left == null) length else makeTimeString(left),
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 12.dp),
      )
      Text(
        text =
          if (left != null && atSongEnd) stringResource(R.string.sleep_song_note)
          else endTime(now + (left ?: (minutes * MINUTE_MS))),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
      )

      if (left == null) {
        LevelBar(
          fraction = sleepFractionOf(minutes),
          onChange = {
            val chosen = sleepMinutesAt(it)
            if (chosen != minutes) {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              minutes = chosen
            }
          },
          label = stringResource(R.string.sleep_timer),
          valueText = length,
          modifier = Modifier.fillMaxWidth(),
        )
        FilledTonalButton(
          onClick = onSongEnd,
          modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(48.dp),
        ) {
          Text(stringResource(R.string.sleep_song_end))
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
      ) {
        val half = Modifier.weight(1f).height(48.dp)
        if (left == null) {
          TextButton(onClick = onDismiss, modifier = half) {
            Text(stringResource(android.R.string.cancel))
          }
          Button(onClick = { onStart(minutes) }, modifier = half) {
            Text(stringResource(R.string.sleep_start))
          }
        } else {
          TextButton(onClick = { changing = true }, modifier = half) {
            Text(stringResource(R.string.sleep_change))
          }
          Button(onClick = onClear, modifier = half) {
            Text(stringResource(R.string.sleep_remove))
          }
        }
      }
    }
  }
}

/** "Se apaga a las 12:20", with the singular that one o'clock takes in Spanish. */
@Composable
private fun endTime(at: Long): String {
  val calendar = Calendar.getInstance().apply { timeInMillis = at }
  val text = DateFormat.getTimeFormat(LocalContext.current).format(calendar.time)
  val one = text.takeWhile { it.isDigit() }.toIntOrNull() == 1
  return stringResource(if (one) R.string.sleep_at_one else R.string.sleep_at, text)
}
