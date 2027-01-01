package echo.music.iad1tya.ui.component

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.R
import echo.music.iad1tya.playback.PlayerConnection
import echo.music.iad1tya.utils.makeTimeString
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

private const val STEP = 5
private const val FULL_TURN = 120
private const val MINUTE_MS = 60_000L

/** Where a finger is around the record, from 0 at the top to 1 after a full turn clockwise. */
internal fun turnOf(x: Float, y: Float): Float {
  val turn = atan2(x, -y) / (2 * PI).toFloat()
  return if (turn < 0f) turn + 1f else turn
}

/**
 * Minutes for a place around the record, in steps of five. Going past the top stops at two hours or
 * at five minutes instead of jumping from one to the other.
 */
internal fun sleepMinutesAt(turn: Float, current: Int): Int {
  val minutes = (turn * FULL_TURN / STEP).roundToInt() * STEP
  return when {
    minutes - current > FULL_TURN / 2 -> STEP
    current - minutes > FULL_TURN / 2 -> FULL_TURN
    else -> minutes.coerceIn(STEP, FULL_TURN)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(playerConnection: PlayerConnection, onDismiss: () -> Unit) {
  val timer = playerConnection.service.sleepTimer
  var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
  LaunchedEffect(Unit) {
    while (true) {
      now = System.currentTimeMillis()
      delay(500L)
    }
  }
  val running =
    when {
      timer.pauseWhenSongEnd -> {
        val total = playerConnection.displayDuration
        val left = (total - playerConnection.displayPosition).coerceAtLeast(0L)
        RunningTimer(left, if (total > 0) left.toFloat() / total else 0f, atSongEnd = true)
      }
      timer.isActive -> {
        val left = (timer.triggerTime - now).coerceAtLeast(0L)
        RunningTimer(left, left.toFloat() / (FULL_TURN * MINUTE_MS), atSongEnd = false)
      }
      else -> null
    }
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    SleepTimerContent(
      running = running,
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
    )
  }
}

/** A timer already counting: [fraction] is how much of the record's edge is still lit. */
internal class RunningTimer(val leftMs: Long, val fraction: Float, val atSongEnd: Boolean)

/** One record in two moments: turned to choose the time, then emptying as the time runs out. */
@Composable
internal fun SleepTimerContent(
  running: RunningTimer?,
  now: Long,
  onStart: (Int) -> Unit,
  onSongEnd: () -> Unit,
  onClear: () -> Unit,
) {
  var minutes by rememberSaveable { mutableIntStateOf(30) }
  var changing by rememberSaveable { mutableStateOf(false) }
  val shown = running.takeUnless { changing }
  val length = pluralStringResource(R.plurals.minute, minutes, minutes)

  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Text(
      text = stringResource(R.string.sleep_title),
      style = MaterialTheme.typography.titleLarge,
      fontWeight = FontWeight.Bold,
    )
    Text(
      text = stringResource(if (shown == null) R.string.sleep_hint else R.string.sleep_running),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(top = 4.dp, bottom = 20.dp),
    )

    if (shown == null) {
      Record(
        fraction = minutes / FULL_TURN.toFloat(),
        modifier =
          Modifier.turnable(minutes, length, stringResource(R.string.sleep_title)) { minutes = it },
        handle = true,
      ) {
        Text(
          text = minutes.toString(),
          style = MaterialTheme.typography.displayMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = stringResource(R.string.sleep_minutes),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else {
      Record(fraction = shown.fraction, handle = false) {
        Text(
          text = makeTimeString(shown.leftMs),
          style = MaterialTheme.typography.headlineMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    }

    Text(
      text =
        if (shown?.atSongEnd == true) stringResource(R.string.sleep_song_note)
        else endTime(now + (shown?.leftMs ?: (minutes * MINUTE_MS))),
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
      modifier = Modifier.padding(top = 18.dp, bottom = 20.dp),
    )

    val button = Modifier.fillMaxWidth().height(56.dp)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      if (shown == null) {
        Button(onClick = { onStart(minutes) }, modifier = button) {
          ButtonText(stringResource(R.string.sleep_start, length))
        }
        FilledTonalButton(onClick = onSongEnd, modifier = button) {
          ButtonText(stringResource(R.string.sleep_song_end))
        }
      } else {
        Button(onClick = onClear, modifier = button) {
          ButtonText(stringResource(R.string.sleep_remove))
        }
        FilledTonalButton(onClick = { changing = true }, modifier = button) {
          ButtonText(stringResource(R.string.sleep_change))
        }
      }
    }
  }
}

@Composable
private fun ButtonText(text: String) {
  Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

/** "Se apaga a las 12:20", with the singular that one o'clock takes in Spanish. */
@Composable
private fun endTime(at: Long): String {
  val calendar = Calendar.getInstance().apply { timeInMillis = at }
  val text = DateFormat.getTimeFormat(LocalContext.current).format(calendar.time)
  val one = text.takeWhile { it.isDigit() }.toIntOrNull() == 1
  return stringResource(if (one) R.string.sleep_at_one else R.string.sleep_at, text)
}

@Composable
private fun Modifier.turnable(
  minutes: Int,
  length: String,
  label: String,
  onChange: (Int) -> Unit,
): Modifier {
  val current by rememberUpdatedState(minutes)
  val change by rememberUpdatedState(onChange)
  val haptics = LocalHapticFeedback.current
  return this.semantics {
      contentDescription = label
      stateDescription = length
      progressBarRangeInfo =
        ProgressBarRangeInfo(
          minutes.toFloat(),
          STEP.toFloat()..FULL_TURN.toFloat(),
          FULL_TURN / STEP - 2,
        )
      setProgress {
        change(((it / STEP).roundToInt() * STEP).coerceIn(STEP, FULL_TURN))
        true
      }
    }
    .pointerInput(Unit) {
      fun turn(at: Offset) = turnOf(at.x - size.width / 2f, at.y - size.height / 2f)
      fun set(value: Int) {
        if (value == current) return
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        change(value)
      }
      awaitEachGesture {
        val down = awaitFirstDown()
        down.consume()
        // Taking hold of the handle must not move it; touching elsewhere brings it there.
        val touched = turn(down.position)
        val apart = abs(touched - current / FULL_TURN.toFloat())
        if (minOf(apart, 1f - apart) > 0.07f) {
          set(((touched * FULL_TURN / STEP).roundToInt() * STEP).coerceIn(STEP, FULL_TURN))
        }
        while (true) {
          val finger = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
          if (!finger.pressed) break
          finger.consume()
          set(sleepMinutesAt(turn(finger.position), current))
        }
      }
    }
}

@Composable
private fun Record(
  fraction: Float,
  handle: Boolean,
  modifier: Modifier = Modifier,
  label: @Composable () -> Unit,
) {
  val lit = MaterialTheme.colorScheme.onSurface
  val edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
  val vinyl = MaterialTheme.colorScheme.surfaceContainerHigh
  val middle = MaterialTheme.colorScheme.surfaceContainerLow
  Box(modifier = modifier.size(252.dp), contentAlignment = Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) {
      val ring = 12.dp.toPx()
      val radius = size.minDimension / 2f - 10.dp.toPx()
      val disc = radius - ring / 2f
      drawCircle(vinyl, disc)
      var groove = disc * 0.62f
      while (groove < disc - 6.dp.toPx()) {
        drawCircle(lit.copy(alpha = 0.06f), groove, style = Stroke(1.dp.toPx()))
        groove += 5.dp.toPx()
      }
      // The reflections turn with the handle, so the whole record seems to move.
      rotate(fraction * 360f) {
        drawCircle(
          Brush.sweepGradient(
            0f to Color.Transparent,
            0.08f to lit.copy(alpha = 0.16f),
            0.16f to Color.Transparent,
            0.5f to Color.Transparent,
            0.58f to lit.copy(alpha = 0.16f),
            0.66f to Color.Transparent,
          ),
          disc,
        )
      }
      drawCircle(middle, disc * 0.56f)
      drawCircle(edge, radius, style = Stroke(ring))
      drawArc(
        color = lit,
        startAngle = -90f,
        sweepAngle = 360f * fraction.coerceIn(0f, 1f),
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2, radius * 2),
        style = Stroke(ring, cap = StrokeCap.Round),
      )
      if (handle) {
        val angle = (fraction * 2 * PI - PI / 2).toFloat()
        val at = Offset(center.x + radius * cos(angle), center.y + radius * sin(angle))
        drawCircle(middle, 15.dp.toPx() * 0.66f + 4.dp.toPx(), at)
        drawCircle(lit, 15.dp.toPx() * 0.66f, at)
      }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) { label() }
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
