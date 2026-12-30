package echo.music.iad1tya.echomusic.updater

import android.content.Context
import android.os.Environment
import java.io.File

fun getDownloadedApksDir(context: Context): File {
  return File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "echo_updates")
}

fun getDownloadedApkCount(context: Context): Int {
  val dir = getDownloadedApksDir(context)
  if (!dir.exists() || !dir.isDirectory) return 0
  return dir
    .listFiles { file -> file.isFile && file.name.endsWith(".apk", ignoreCase = true) }
    ?.size ?: 0
}

/** A downloaded APK or an unfinished download (see ResumableDownload). */
private fun isUpdateFile(file: File): Boolean =
  file.name.endsWith(".apk", ignoreCase = true) || file.name.endsWith(".part")

fun clearDownloadedApks(context: Context): Boolean {
  val dir = getDownloadedApksDir(context)
  if (!dir.exists() || !dir.isDirectory) return true
  var allDeleted = true
  dir
    .listFiles { file -> file.isFile && isUpdateFile(file) }
    ?.forEach { file ->
      if (!file.delete()) {
        allDeleted = false
      }
    }
  return allDeleted
}

fun autoClearOldApks(context: Context) {
  val dir = getDownloadedApksDir(context)
  if (!dir.exists() || !dir.isDirectory) return
  val oneDayAgo = System.currentTimeMillis() - (24 * 60 * 60 * 1000)
  dir
    .listFiles { file ->
      file.isFile &&
        isUpdateFile(file) &&
        file.lastModified() < oneDayAgo
    }
    ?.forEach { it.delete() }
}
