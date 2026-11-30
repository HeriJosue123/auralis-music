package echo.music.iad1tya.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import echo.music.iad1tya.R
import echo.music.iad1tya.echomusic.updater.ChangelogSection
import echo.music.iad1tya.ui.utils.parseMarkdownToSections
import echo.music.iad1tya.ui.utils.parseSimpleMarkdown

/**
 * Auralis release-notes dialog, styled like [WelcomeDialog]: app header card with a version chip,
 * then each changelog section as a rounded card of rows. Used both for "What's new" after an
 * update and for "Update available".
 */
@Composable
fun ReleaseNotesDialog(
  badge: String,
  versionLabel: String,
  changelog: List<ChangelogSection>,
  description: String?,
  primaryText: String,
  onPrimary: () -> Unit,
  onDismiss: () -> Unit,
  secondaryText: String? = null,
  primaryEnabled: Boolean = true,
  // false while an update is downloading, so the dialog can't be closed by accident.
  dismissible: Boolean = true,
) {
  Dialog(
    onDismissRequest = { if (dismissible) onDismiss() },
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        dismissOnBackPress = dismissible,
        dismissOnClickOutside = dismissible,
      ),
  ) {
    Card(
      modifier = Modifier.padding(24.dp).fillMaxWidth(),
      shape = RoundedCornerShape(28.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
    ) {
      val (effectiveDescription, effectiveSections) =
        remember(changelog, description) {
          if (changelog.isNotEmpty()) {
            Pair(description?.takeIf { it.isNotBlank() }, changelog)
          } else if (!description.isNullOrBlank()) {
            parseMarkdownToSections(description)
          } else {
            Pair(null, emptyList())
          }
        }

      Column(modifier = Modifier.padding(vertical = 20.dp, horizontal = 16.dp)) {
        Column(
          modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          ReleaseHeaderCard(badge = badge, versionLabel = versionLabel)

          if (!effectiveDescription.isNullOrBlank()) {
            Text(
              text = parseSimpleMarkdown(effectiveDescription, MaterialTheme.colorScheme.primary),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 6.dp),
            )
          }

          effectiveSections.forEach { section ->
            if (section.items.isEmpty()) return@forEach
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              if (section.title.isNotBlank()) {
                Text(
                  text = section.title,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(start = 6.dp),
                )
              }
              Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors =
                  CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                  ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
              ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                  section.items.forEachIndexed { index, item ->
                    if (index > 0) {
                      HorizontalDivider(
                        modifier = Modifier.padding(start = 66.dp, end = 20.dp),
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                      )
                    }
                    ReleaseItemRow(item.trim())
                  }
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
          onClick = onPrimary,
          enabled = primaryEnabled,
          modifier = Modifier.fillMaxWidth().height(50.dp),
          shape = RoundedCornerShape(16.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = MaterialTheme.colorScheme.primary,
              contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
        ) {
          Text(primaryText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }

        if (secondaryText != null && dismissible) {
          Spacer(modifier = Modifier.height(6.dp))
          TextButton(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
          ) {
            Text(secondaryText, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
      }
    }
  }
}

@Composable
private fun ReleaseHeaderCard(badge: String, versionLabel: String) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(28.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp, horizontal = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      AsyncImage(
        model = R.mipmap.ic_launcher,
        contentDescription = null,
        modifier =
          Modifier.size(84.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer),
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text = badge,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
      ) {
        Text(
          text = versionLabel,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
      }
    }
  }
}

@Composable
private fun ReleaseItemRow(text: String) {
  val tint = MaterialTheme.colorScheme.primary
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      modifier = Modifier.size(36.dp),
      shape = RoundedCornerShape(12.dp),
      color = tint.copy(alpha = 0.10f),
    ) {
      Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        Icon(
          painter = painterResource(R.drawable.check),
          contentDescription = null,
          modifier = Modifier.size(20.dp),
          tint = tint,
        )
      }
    }
    Text(
      text = parseSimpleMarkdown(text, tint),
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(1f),
    )
  }
}
