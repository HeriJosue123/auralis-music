package echo.music.iad1tya.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import echo.music.iad1tya.R

/**
 * Auralis-style snackbar: a rounded dark card with an icon tile (same look as the welcome and
 * release-notes rows) instead of Material's plain white bar.
 */
@Composable
fun AuralisSnackbarHost(
  hostState: SnackbarHostState,
  modifier: Modifier = Modifier,
  iconRes: Int = R.drawable.search_off,
) {
  SnackbarHost(hostState = hostState, modifier = modifier) { data ->
    AuralisSnackbar(data = data, iconRes = iconRes)
  }
}

@Composable
private fun AuralisSnackbar(data: SnackbarData, iconRes: Int) {
  val tint = MaterialTheme.colorScheme.primary
  Surface(
    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp).fillMaxWidth(),
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    shadowElevation = 8.dp,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        modifier = Modifier.size(36.dp),
        shape = RoundedCornerShape(12.dp),
        color = tint.copy(alpha = 0.12f),
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = tint,
          )
        }
      }
      Text(
        text = data.visuals.message,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f),
      )
      data.visuals.actionLabel?.let { label ->
        TextButton(onClick = { data.performAction() }) {
          Text(label, color = tint, fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}
