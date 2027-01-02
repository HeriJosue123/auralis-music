package echo.music.iad1tya.ui.component

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.LocalPlayerConnection
import echo.music.iad1tya.R
import echo.music.iad1tya.utils.SongCardData
import echo.music.iad1tya.utils.SongCardExporter
import echo.music.iad1tya.utils.SongCardRenderer
import echo.music.iad1tya.utils.SongCodeLights
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PREVIEW_WIDTH = 420

internal enum class ShareKind {
  LINK,
  IMAGE,
  GIF,
  CODE,
}

/** Sharing a song: its card moving as the GIF will, and the ways to send it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongShareSheet(song: SongCardData, onDismiss: () -> Unit) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var renderer by remember(song) { mutableStateOf<SongCardRenderer?>(null) }
  var working by remember { mutableStateOf<ShareKind?>(null) }
  var showCode by remember { mutableStateOf(false) }
  var progress by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(song) { renderer = SongCardExporter.createRenderer(context, song) }

  // The preview plays the same loop as the GIF; it holds still while a file is being made.
  val preview by
    produceState<ImageBitmap?>(null, renderer, working, showCode) {
      val card = renderer ?: return@produceState
      val start = System.nanoTime()
      while (isActive && working == null && !showCode) {
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        val loopMs = SongCardExporter.GIF_LOOP_MS
        val position = (elapsedMs % loopMs) / loopMs.toFloat()
        value =
          withContext(Dispatchers.Default) { card.render(PREVIEW_WIDTH, position).asImageBitmap() }
        delay(33)
      }
    }

  val code by
    produceState<ImageBitmap?>(null, renderer, showCode) {
      val card = renderer
      if (card != null && showCode) {
        value = withContext(Dispatchers.Default) { card.renderCode(wave = false).asImageBitmap() }
      }
    }

  fun share(kind: ShareKind) {
    if (working != null) return
    if (kind == ShareKind.LINK) {
      shareLink(context, song.link)
      onDismiss()
      return
    }
    val card = renderer ?: return
    working = kind
    progress = 0f
    scope.launch {
      try {
        if (kind == ShareKind.GIF) {
          val uri = SongCardExporter.saveGif(context, card, song.id) { progress = it }
          SongCardExporter.share(context, uri, SongCardExporter.MIME_GIF, song.link)
        } else {
          val uri =
            if (kind == ShareKind.CODE) SongCardExporter.saveCode(context, card, song.id)
            else SongCardExporter.saveImage(context, card, song.id)
          SongCardExporter.share(context, uri, SongCardExporter.MIME_PNG, song.link)
        }
        onDismiss()
      } catch (e: CancellationException) {
        throw e
      } catch (_: Exception) {
        Toast.makeText(context, R.string.share_card_failed, Toast.LENGTH_SHORT).show()
        working = null
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    if (showCode) {
      val player = LocalPlayerConnection.current
      val playing = player?.isPlaying?.collectAsState()?.value == true
      val current = player?.mediaMetadata?.collectAsState()?.value?.id
      SongCodeContent(
        code = code,
        lights = renderer?.codeLights,
        moving = playing && current == song.id,
        ready = code != null && working == null,
        onShare = { share(ShareKind.CODE) },
        onBack = { showCode = false },
      )
      return@ModalBottomSheet
    }
    SongShareContent(
      preview = preview,
      cardReady = renderer != null && working == null,
      gifProgress = progress.takeIf { working == ShareKind.GIF },
      onShare = { if (it == ShareKind.CODE) showCode = true else share(it) },
    )
  }
}

private fun shareLink(context: Context, link: String) {
  val send =
    Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_TEXT, link)
    }
  context.startActivity(Intent.createChooser(send, null))
}

@Composable
internal fun SongShareContent(
  preview: ImageBitmap?,
  cardReady: Boolean,
  gifProgress: Float?,
  onShare: (ShareKind) -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(
        text = stringResource(R.string.share),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = stringResource(R.string.share_hint),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Box(
      modifier =
        Modifier.align(Alignment.CenterHorizontally)
          .height(360.dp)
          .aspectRatio(9f / 16f)
          .clip(RoundedCornerShape(24.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh),
      contentAlignment = Alignment.Center,
    ) {
      if (preview != null) {
        Image(
          bitmap = preview,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
        )
      } else {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
      }
    }

    if (gifProgress != null) {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(min = 86.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
      ) {
        Text(
          text = stringResource(R.string.share_card_creating, (gifProgress * 100).toInt()),
          style = MaterialTheme.typography.titleMedium,
        )
        LinearProgressIndicator(
          progress = { gifProgress },
          modifier = Modifier.fillMaxWidth().height(14.dp).clip(CircleShape),
          trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
        )
      }
    } else {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ShareTile(ShareKind.LINK, R.drawable.link, R.string.share_kind_link, true, onShare)
        ShareTile(ShareKind.IMAGE, R.drawable.image, R.string.share_kind_image, cardReady, onShare)
        ShareTile(ShareKind.GIF, R.drawable.share_gif, R.string.share_kind_gif, cardReady, onShare)
        ShareTile(ShareKind.CODE, R.drawable.share_qr, R.string.share_kind_code, cardReady, onShare)
      }
    }
  }
}

/** The waves at the sides of the code: they move while the song plays and settle when it stops. */
@Composable
private fun SongCodeWave(lights: SongCodeLights, moving: Boolean, modifier: Modifier) {
  val motion by animateFloatAsState(if (moving) 1f else 0f, tween(450), label = "codeWave")
  var time by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(moving) {
    if (!moving) return@LaunchedEffect
    var last = withFrameNanos { it }
    while (isActive) {
      withFrameNanos { now ->
        time += (now - last) / 1_000_000_000f
        last = now
      }
    }
  }
  Canvas(modifier) {
    scale(size.width / SongCodeLights.CARD_WIDTH, pivot = Offset.Zero) {
      lights.drawWave(drawContext.canvas.nativeCanvas, time, motion)
    }
  }
}

/** The song's code, for a friend to scan from this screen. */
@Composable
internal fun SongCodeContent(
  code: ImageBitmap?,
  lights: SongCodeLights?,
  moving: Boolean,
  ready: Boolean,
  onShare: () -> Unit,
  onBack: () -> Unit,
) {
  Column(
    modifier =
      Modifier.fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Box(
      modifier =
        Modifier.widthIn(max = 380.dp)
          .fillMaxWidth()
          .aspectRatio(1200f / 1312f)
          .clip(RoundedCornerShape(28.dp))
          .background(MaterialTheme.colorScheme.surfaceContainerHigh),
      contentAlignment = Alignment.Center,
    ) {
      if (code != null) {
        Image(
          bitmap = code,
          contentDescription = stringResource(R.string.share_code_camera),
          modifier = Modifier.fillMaxSize(),
        )
        if (lights != null) SongCodeWave(lights, moving, Modifier.fillMaxSize())
      } else {
        CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
      }
    }
    val button = Modifier.widthIn(max = 380.dp).fillMaxWidth().height(56.dp)
    Button(onClick = onShare, enabled = ready, modifier = button) {
      Text(
        text = stringResource(R.string.share_code_send),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }
    FilledTonalButton(onClick = onBack, modifier = button) {
      Text(
        text = stringResource(R.string.share_code_back),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.ShareTile(
  kind: ShareKind,
  icon: Int,
  label: Int,
  enabled: Boolean,
  onShare: (ShareKind) -> Unit,
) {
  SheetOption(onClick = { onShare(kind) }, enabled = enabled, modifier = Modifier.weight(1f)) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.padding(vertical = 16.dp),
    ) {
      Icon(
        painter = painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(26.dp),
      )
      Text(text = stringResource(label), style = MaterialTheme.typography.titleMedium)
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
