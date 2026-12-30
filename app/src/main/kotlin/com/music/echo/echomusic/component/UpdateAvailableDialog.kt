package echo.music.iad1tya.echomusic.component

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import echo.music.iad1tya.R
import echo.music.iad1tya.echomusic.updater.ChangelogSection
import echo.music.iad1tya.echomusic.updater.UPDATE_REPOSITORY
import echo.music.iad1tya.echomusic.updater.downloadmanager.UpdateDownloadWorker
import java.io.File
import java.util.concurrent.TimeUnit

private const val UPDATE_WORK = "update_download"

/**
 * "Update available" dialog. Auralis: "Update" downloads the release APK inside the app (showing a
 * percentage) and opens the system installer when it finishes — no browser, no GitHub page. Falls
 * back to the releases page only if the release has no APK asset.
 */
@Composable
fun UpdateAvailableDialog(
  version: String,
  changelog: List<ChangelogSection>,
  description: String?,
  apkUrl: String?,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val workManager = remember { WorkManager.getInstance(context) }
  // The download worker posts notifications through this object; it must be initialized first.
  LaunchedEffect(Unit) {
    echo.music.iad1tya.echomusic.updater.downloadmanager.DownloadNotificationManager.initialize(
      context.applicationContext
    )
  }
  var started by remember { mutableStateOf(false) }
  val workInfos by
    remember { workManager.getWorkInfosForUniqueWorkFlow(UPDATE_WORK) }
      .collectAsState(initial = emptyList())
  val work = workInfos.firstOrNull()?.takeIf { started }
  val downloading =
    work?.state == WorkInfo.State.RUNNING ||
      work?.state == WorkInfo.State.ENQUEUED ||
      work?.state == WorkInfo.State.BLOCKED
  // WorkManager clears the progress while it waits to retry; keep showing the last known value, since
  // the download continues from there.
  var progress by remember { mutableStateOf(0f) }
  var downloadedSize by remember { mutableStateOf("") }
  LaunchedEffect(work?.progress) {
    work?.progress?.getString("done_mb")?.let {
      downloadedSize = it
      progress = work.progress.getFloat("progress", progress)
    }
  }
  val downloadedPath =
    work?.takeIf { it.state == WorkInfo.State.SUCCEEDED }?.outputData?.getString("file_path")
  val failed = work?.state == WorkInfo.State.FAILED

  // Open the installer automatically the moment the download finishes.
  LaunchedEffect(downloadedPath) { downloadedPath?.let { installUpdateApk(context, File(it)) } }

  val primaryText =
    when {
      downloading ->
        stringResource(R.string.release_downloading, (progress * 100).toInt().coerceIn(0, 100)) +
          downloadedSize.let { if (it.isEmpty()) "" else " · $it" }
      downloadedPath != null -> stringResource(R.string.release_install)
      failed -> stringResource(R.string.release_retry)
      else -> stringResource(R.string.release_update_now)
    }

  echo.music.iad1tya.ui.screens.ReleaseNotesDialog(
    badge = stringResource(R.string.update_available_title),
    versionLabel = stringResource(R.string.release_version_label, version.removePrefix("v")),
    changelog = changelog,
    description = description,
    primaryText = primaryText,
    primaryEnabled = !downloading,
    dismissible = !downloading,
    onPrimary = {
      when {
        downloadedPath != null -> installUpdateApk(context, File(downloadedPath))
        apkUrl != null -> {
          val request =
            OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
              .setInputData(workDataOf("apk_url" to apkUrl, "version" to version))
              .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
              )
              .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
              .addTag(UPDATE_WORK)
              .build()
          workManager.enqueueUniqueWork(UPDATE_WORK, ExistingWorkPolicy.REPLACE, request)
          started = true
        }
        else -> {
          onDismiss()
          UPDATE_REPOSITORY?.let { repo ->
            runCatching {
              context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repo/releases/latest"))
              )
            }
          }
        }
      }
    },
    onDismiss = onDismiss,
    secondaryText = stringResource(R.string.release_later),
  )
}

/** Opens the system package installer for [file], asking first for "install unknown apps". */
fun installUpdateApk(context: Context, file: File) {
  if (!file.exists()) return
  if (
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
      !context.packageManager.canRequestPackageInstalls()
  ) {
    runCatching {
      context.startActivity(
        Intent(
            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
          )
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      )
    }
    return
  }
  val uri = FileProvider.getUriForFile(context, "${context.packageName}.FileProvider", file)
  runCatching {
    context.startActivity(
      Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
  }
}
