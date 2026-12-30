package echo.music.iad1tya.echomusic.updater.downloadmanager

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import echo.music.iad1tya.R
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UpdateDownloadWorker(private val context: Context, workerParams: WorkerParameters) :
  CoroutineWorker(context, workerParams) {

  override suspend fun doWork(): Result =
    withContext(Dispatchers.IO) {
      val apkUrl = inputData.getString("apk_url") ?: return@withContext Result.failure()
      val version = inputData.getString("version") ?: "unknown"
      val fileSize = inputData.getString("file_size") ?: ""

      try {
        val startingNotification =
          DownloadNotificationManager.getDownloadStartingNotification(version, fileSize)
        val foregroundInfo =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
              DownloadNotificationManager.NOTIFICATION_ID,
              startingNotification,
              ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
          } else {
            ForegroundInfo(DownloadNotificationManager.NOTIFICATION_ID, startingNotification)
          }
        setForeground(foregroundInfo)
      } catch (e: Exception) {}

      try {
        val downloadDir =
          File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "echo_updates")
        if (!downloadDir.exists()) {
          downloadDir.mkdirs()
        }

        val isZip = apkUrl.contains("nightly.link") || apkUrl.endsWith(".zip")
        val downloadFile =
          if (isZip) File(downloadDir, "echo_temp.zip") else File(downloadDir, "echomusic.apk")

        val notificationManager =
          context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        var lastUpdateTime = 0L
        ResumableDownload().download(apkUrl, downloadFile) { done, total ->
          val currentTime = System.currentTimeMillis()
          if (total > 0 && currentTime - lastUpdateTime >= 1000) {
            lastUpdateTime = currentTime
            val fraction = done.toFloat() / total
            notificationManager.notify(
              DownloadNotificationManager.NOTIFICATION_ID,
              DownloadNotificationManager.getDownloadProgressNotification(
                (fraction * 100).toInt(),
                version,
                "${formatMegabytes(done)} / ${formatMegabytes(total)} MB",
              ),
            )
            setProgress(
              workDataOf("progress" to fraction, "done_mb" to "${formatMegabytes(done)} MB")
            )
          }
        }

        val finalFile =
          if (isZip) {
            val targetApkFile = File(downloadDir, "echomusic.apk")
            var extracted = false
            try {
              ZipInputStream(downloadFile.inputStream()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                  if (!entry.isDirectory && entry.name.endsWith(".apk")) {
                    FileOutputStream(targetApkFile).use { fos -> zis.copyTo(fos) }
                    extracted = true
                    break
                  }
                  entry = zis.nextEntry
                }
              }
            } catch (e: Exception) {
              if (downloadFile.exists()) downloadFile.delete()
              DownloadNotificationManager.showDownloadFailed(
                version,
                e.message ?: "Failed to extract zip file",
              )
              return@withContext Result.failure()
            } finally {
              if (downloadFile.exists()) {
                downloadFile.delete()
              }
            }
            if (!extracted) {
              DownloadNotificationManager.showDownloadFailed(version, "Could not find APK in zip")
              return@withContext Result.failure()
            }
            targetApkFile
          } else {
            downloadFile
          }

        if (version.startsWith("nightly-r")) {
          val runNumberString = version.removePrefix("nightly-r")
          val runNumber = runNumberString.toIntOrNull()
          if (runNumber != null) {
            val sharedPreferences =
              context.getSharedPreferences("update_settings", Context.MODE_PRIVATE)
            sharedPreferences.edit().putInt("last_installed_nightly_run", runNumber).apply()
          }
        }

        DownloadNotificationManager.showDownloadComplete(version, finalFile.absolutePath)

        Result.success(workDataOf("file_path" to finalFile.absolutePath))
      } catch (e: CancellationException) {
        throw e
      } catch (e: DownloadRefusedException) {
        DownloadNotificationManager.showDownloadFailed(
          version,
          context.getString(R.string.server_error, e.code),
        )
        Result.failure()
      } catch (e: IOException) {
        // The partial file stays: the next run continues it instead of starting over.
        if (runAttemptCount < MAX_RUNS) return@withContext Result.retry()
        DownloadNotificationManager.showDownloadFailed(
          version,
          e.message ?: context.getString(R.string.download_failed),
        )
        Result.failure()
      } catch (e: Exception) {
        DownloadNotificationManager.showDownloadFailed(
          version,
          e.message ?: context.getString(R.string.download_failed),
        )
        Result.failure()
      }
    }

  private fun formatMegabytes(bytes: Long): String =
    String.format(Locale.US, "%.1f", bytes / (1024.0 * 1024.0))

  private companion object {
    const val MAX_RUNS = 5
  }
}
