package echo.music.iad1tya.ui.newyear

import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.res.ResourcesCompat
import echo.music.iad1tya.R
import echo.music.iad1tya.db.MusicDatabase
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/** Full-screen "Happy New Year" from the creator: 3D fireworks behind the year in relief. */
@Composable
fun NewYearGreeting(year: Int, database: MusicDatabase, onDismiss: () -> Unit) {
  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    val context = LocalContext.current
    val animationsOff = remember {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    var seconds by remember { mutableFloatStateOf(if (animationsOff) STILL_FRAME else 0f) }
    if (!animationsOff) {
      LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds = (it - start) / 1_000_000_000f }
      }
    }
    NewYearScene(
      year = year,
      time = { seconds },
      song = rememberNewYearSong(database),
      onDismiss = onDismiss,
    )
  }
}

@Composable
internal fun NewYearScene(
  year: Int,
  time: () -> Float,
  song: NewYearSong?,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val show = remember { FireworkShow() }
  val title = remember {
    ReliefText(ResourcesCompat.getFont(context, R.font.outfit) ?: Typeface.DEFAULT_BOLD)
  }
  val line1 = stringResource(R.string.new_year_line1)
  val line2 = stringResource(R.string.new_year_line2)

  BoxWithConstraints(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(0f to Color.Black, 0.6f to Color.Black, 1f to Color(0xFF12061F)),
        ),
  ) {
    // Sideways and on TVs the title goes on the left and the message on the right.
    val wide = maxWidth > maxHeight
    // Time is only read while drawing, so a frame never recomposes the screen.
    Canvas(
      modifier =
        Modifier.fillMaxSize().semantics { contentDescription = "$line1 $line2 $year" },
    ) {
      val t = time()
      val yaw = sin(t * 0.55f) * 0.42f
      val unit = if (wide) min(size.width * 0.5f, size.height * 0.95f) else size.width
      val cx = if (wide) size.width * 0.28f else size.width / 2f
      // Upright, the title stays clear of the message on short screens.
      val cy =
        if (wide) size.height * 0.52f
        else min(size.height * 0.40f, size.height - MESSAGE_HEIGHT.toPx() - unit * 0.33f)
      drawFireworks(show, t, yaw, Offset(cx, cy + unit * 0.1f), unit / 2f)
      val enter = entrance(t)
      if (enter > 0f) {
        drawIntoCanvas { canvas ->
          val pitch = sin(t * 0.4f) * 0.10f - 0.08f
          with(title) {
            val c = canvas.nativeCanvas
            draw(c, line1, cx, cy, -unit * 0.235f, unit * 0.115f * enter, yaw, pitch, unit)
            draw(c, line2, cx, cy, -unit * 0.115f, unit * 0.115f * enter, yaw, pitch, unit)
            draw(c, year.toString(), cx, cy, unit * 0.17f, unit * 0.36f * enter, yaw, pitch, unit)
          }
        }
      }
    }

    if (song != null) {
      SongChip(
        song,
        Modifier.align(if (wide) Alignment.TopEnd else Alignment.TopCenter)
          .fillMaxWidth(if (wide) 0.46f else 1f)
          .statusBarsPadding()
          .padding(horizontal = 28.dp, vertical = 12.dp),
      )
    }

    Column(
      modifier =
        Modifier.align(if (wide) Alignment.CenterEnd else Alignment.BottomCenter)
          .fillMaxWidth(if (wide) 0.46f else 1f)
          .navigationBarsPadding()
          .padding(horizontal = 28.dp, vertical = 24.dp)
          .widthIn(max = 460.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stringResource(R.string.new_year_message),
        color = Color.White,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(18.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Image(
          painter = painterResource(R.drawable.auralis_creator_avatar),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(44.dp).clip(CircleShape),
        )
        Column {
          Text(
            text = "HeriJosue123",
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = stringResource(R.string.creator_role),
            color = Color(0xFFBDBDBD),
            style = MaterialTheme.typography.bodySmall,
          )
        }
      }
      Spacer(Modifier.height(20.dp))
      Button(
        onClick = onDismiss,
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(16.dp),
        colors =
          ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
      ) {
        Text(stringResource(R.string.new_year_button), fontWeight = FontWeight.Bold)
      }
    }
  }
}

/** What is playing and a button to silence it. */
@Composable
private fun SongChip(song: NewYearSong, modifier: Modifier) {
  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(16.dp))
        .background(Color(0xCC1C1C1E))
        .padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f)) {
      Text(
        text = stringResource(R.string.new_year_song),
        color = Color(0xFFBDBDBD),
        style = MaterialTheme.typography.labelSmall,
      )
      Text(
        text = listOf(song.title, song.artist).filter { it.isNotBlank() }.joinToString(" · "),
        color = Color.White,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    IconButton(onClick = { song.muted = !song.muted }) {
      Icon(
        painter = painterResource(if (song.muted) R.drawable.volume_off else R.drawable.volume_up),
        contentDescription =
          stringResource(if (song.muted) R.string.new_year_unmute else R.string.new_year_mute),
        tint = Color.White,
      )
    }
  }
}

/** 0 before the title appears, a little past 1 as it lands, then 1. */
private fun entrance(t: Float): Float {
  val p = (t - 0.5f) / 0.9f
  if (p <= 0f) return 0f
  if (p >= 1f) return 1f
  val q = p - 1f
  return 1f + 2.7f * q * q * q + 1.7f * q * q
}

private fun DrawScope.drawFireworks(
  show: FireworkShow,
  time: Float,
  yaw: Float,
  centre: Offset,
  half: Float,
) {
  val c = cos(yaw)
  val s = sin(yaw)

  // Turns the scene around its vertical axis and applies perspective: near sparks look bigger.
  fun depth(p: Point3) = CAMERA / (CAMERA + p.z * c - p.x * s)

  fun project(p: Point3): Offset {
    val k = depth(p)
    return Offset(centre.x + (p.x * c + p.z * s) * k * half, centre.y - p.y * k * half)
  }

  for (shell in show.shells) {
    // The show loops: a shell fired near the end finishes during the next round.
    var age = time % show.duration - shell.launchAt
    if (age < 0f && time >= show.duration) age += show.duration
    if (age < 0f) continue
    val color = Color(shell.color)
    val accent = Color(shell.accent)

    if (age < shell.climb) {
      for (i in 0 until 7) {
        val a = shell.rocketAt((age - i * 0.03f).coerceAtLeast(0f))
        val b = shell.rocketAt((age - (i + 1) * 0.03f).coerceAtLeast(0f))
        drawLine(
          color = accent.copy(alpha = 0.9f * (1f - i / 7f)),
          start = project(a),
          end = project(b),
          strokeWidth = half * 0.014f * depth(a) * (1f - i / 9f),
          cap = StrokeCap.Round,
          blendMode = BlendMode.Plus,
        )
      }
      continue
    }

    val t = age - shell.climb
    if (t > shell.sparkLife) continue
    val fade = 1f - t / shell.sparkLife
    val glow = exp(-t * 7f)
    if (glow > 0.03f) {
      val at = project(shell.burst)
      val r = half * 0.55f * depth(shell.burst)
      drawCircle(
        brush =
          Brush.radialGradient(
            listOf(accent.copy(alpha = 0.55f * glow), Color.Transparent),
            center = at,
            radius = r,
          ),
        radius = r,
        center = at,
        blendMode = BlendMode.Plus,
      )
    }
    shell.sparks.forEachIndexed { i, spark ->
      // Some sparks twinkle as they die.
      val twinkle =
        if (fade < 0.5f && i % 3 == 0) 0.35f + 0.65f * (0.5f + 0.5f * sin(t * 38f + i)) else 1f
      val alpha = min(1f, fade * 1.6f) * twinkle
      val head = shell.sparkAt(spark, t)
      val k = depth(head)
      val from = project(shell.sparkAt(spark, (t - 0.2f).coerceAtLeast(0f)))
      val to = project(head)
      val width = half * 0.0095f * k * (0.5f + 0.5f * fade)
      drawLine(color.copy(alpha = alpha * 0.28f), from, to, width * 3.2f, StrokeCap.Round, blendMode = BlendMode.Plus)
      drawLine(color.copy(alpha = alpha * 0.85f), from, to, width, StrokeCap.Round, blendMode = BlendMode.Plus)
      drawCircle(accent.copy(alpha = alpha), width * 0.85f, to, blendMode = BlendMode.Plus)
    }
  }
}

/** Text with real thickness: the same letters drawn at many depths, back to front, in perspective. */
private class ReliefText(typeface: Typeface) {
  private val paint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      this.typeface = typeface
      textAlign = Paint.Align.CENTER
      if (!setFontVariationSettings("'wght' 900")) isFakeBoldText = true
    }
  private val matrix = Matrix()
  private val values = FloatArray(9)

  /** [offsetY] places the line relative to the point the whole title turns around. */
  fun draw(
    canvas: android.graphics.Canvas,
    text: String,
    cx: Float,
    cy: Float,
    offsetY: Float,
    textSize: Float,
    yaw: Float,
    pitch: Float,
    unit: Float,
  ) {
    paint.textSize = textSize
    val width = paint.measureText(text)
    val baseline = offsetY - (paint.ascent() + paint.descent()) / 2f
    val thickness = textSize * 0.24f
    for (i in 0..LAYERS) {
      val front = i / LAYERS.toFloat()
      place(thickness * (0.5f - front), cx, cy, yaw, pitch, unit * 2.2f)
      if (i == LAYERS) {
        paint.shader =
          LinearGradient(
            -width / 2f, baseline - textSize, width / 2f, baseline,
            FACE, null, Shader.TileMode.CLAMP,
          )
      } else {
        paint.shader = null
        paint.color = mix(SIDE_FAR, SIDE_NEAR, front)
      }
      val saved = canvas.save()
      canvas.concat(matrix)
      canvas.drawText(text, 0f, baseline, paint)
      canvas.restoreToCount(saved)
    }
    paint.shader = null
  }

  /** The plane at depth [d], turned by [yaw] and [pitch] and seen from [camera] away. */
  private fun place(d: Float, cx: Float, cy: Float, yaw: Float, pitch: Float, camera: Float) {
    val c = cos(yaw)
    val s = sin(yaw)
    val cp = cos(pitch)
    val sp = sin(pitch)
    values[0] = c
    values[1] = 0f
    values[2] = d * s
    values[3] = s * sp
    values[4] = cp
    values[5] = -d * c * sp
    values[6] = -s * cp / camera
    values[7] = sp / camera
    values[8] = 1f + d * c * cp / camera
    matrix.setValues(values)
    matrix.postTranslate(cx, cy)
  }

  private fun mix(a: Int, b: Int, p: Float): Int {
    fun ch(shift: Int): Int {
      val from = a shr shift and 0xFF
      val to = b shr shift and 0xFF
      return (from + (to - from) * p).toInt() shl shift
    }
    return 0xFF shl 24 or ch(16) or ch(8) or ch(0)
  }

  private companion object {
    const val LAYERS = 18
    val SIDE_FAR = 0xFF1B0A4A.toInt()
    val SIDE_NEAR = 0xFF5A1FB8.toInt()
    val FACE =
      intArrayOf(0xFFFF6BE6.toInt(), 0xFFFFFFFF.toInt(), 0xFF8FD0FF.toInt(), 0xFF29E0FF.toInt())
  }
}

private const val CAMERA = 3.2f

/** Room the message, the signature and the button take at the bottom. */
private val MESSAGE_HEIGHT = 300.dp

/** What is shown when the system has animations turned off. */
private const val STILL_FRAME = 5.1f
