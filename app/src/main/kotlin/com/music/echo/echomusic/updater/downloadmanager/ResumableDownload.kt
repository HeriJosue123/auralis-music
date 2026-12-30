package echo.music.iad1tya.echomusic.updater.downloadmanager

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The server refused the file for good (e.g. 404); trying again would not help. */
internal class DownloadRefusedException(val code: Int) : Exception("HTTP $code")

/**
 * Auralis: downloads a big file over a bad connection. What has arrived is kept in a ".part" file
 * and every new attempt asks only for the rest, so a stalled Wi-Fi no longer throws the update back
 * to 0 %. [target] only appears once every byte is there.
 */
internal class ResumableDownload(
  private val connectTimeoutMs: Int = 15_000,
  private val readTimeoutMs: Int = 20_000,
  private val maxAttemptsWithoutProgress: Int = 6,
  private val retryDelayMs: Long = 2_000,
) {

  /** Throws [DownloadRefusedException], or [IOException] once retrying stopped making progress. */
  suspend fun download(
    url: String,
    target: File,
    onProgress: suspend (done: Long, total: Long) -> Unit,
  ) = lock.withLock {
    val base = "${target.name}.${Integer.toHexString(url.hashCode())}"
    val part = File(target.parentFile, "$base.part")
    val etagFile = File(target.parentFile, "$base.etag.part")
    // Leftovers of another version are of no use any more.
    target.parentFile
      ?.listFiles { f -> f.name.endsWith(".part") && f != part && f != etagFile }
      ?.forEach { it.delete() }

    var failures = 0
    while (true) {
      currentCoroutineContext().ensureActive()
      val before = part.length()
      try {
        fetchRest(url, part, etagFile, onProgress)
        break
      } catch (e: IOException) {
        failures = if (part.length() > before) 1 else failures + 1
        if (failures >= maxAttemptsWithoutProgress) throw e
        delay(retryDelayMs * failures)
      }
    }

    target.delete()
    if (!part.renameTo(target)) throw IOException("Could not save ${target.name}")
    etagFile.delete()
  }

  private suspend fun fetchRest(
    url: String,
    part: File,
    etagFile: File,
    onProgress: suspend (Long, Long) -> Unit,
  ) {
    val etag = if (etagFile.exists()) etagFile.readText() else ""
    // Without the ETag there is no telling whether the partial file belongs to this same upload.
    if (etag.isEmpty()) part.delete()
    val have = part.length()

    val connection = URL(url).openConnection() as HttpURLConnection
    try {
      connection.connectTimeout = connectTimeoutMs
      connection.readTimeout = readTimeoutMs
      connection.setRequestProperty("Accept-Encoding", "identity")
      if (have > 0) {
        connection.setRequestProperty("Range", "bytes=$have-")
        connection.setRequestProperty("If-Range", etag)
      }

      val code = connection.responseCode
      val range = connection.getHeaderField("Content-Range").orEmpty()
      val resumed = code == HttpURLConnection.HTTP_PARTIAL && range.startsWith("bytes $have-")
      val total: Long
      when {
        resumed -> total = range.substringAfterLast('/').toLongOrNull() ?: -1L
        code == HttpURLConnection.HTTP_OK -> {
          // First attempt, or the file was replaced on the server: start clean.
          total = connection.contentLengthLong
          part.delete()
          etagFile.writeText(connection.getHeaderField("ETag").orEmpty())
        }
        code == HTTP_RANGE_NOT_SATISFIABLE -> {
          if (range.substringAfterLast('/').toLongOrNull() == have && have > 0) return
          part.delete()
          throw IOException("HTTP $code")
        }
        code == HttpURLConnection.HTTP_PARTIAL -> {
          part.delete()
          throw IOException("Unexpected range: $range")
        }
        code >= 500 || code == HttpURLConnection.HTTP_CLIENT_TIMEOUT || code == 429 ->
          throw IOException("HTTP $code")
        else -> throw DownloadRefusedException(code)
      }

      var done = part.length()
      onProgress(done, total)
      connection.inputStream.use { input ->
        FileOutputStream(part, true).use { output ->
          val buffer = ByteArray(64 * 1024)
          while (true) {
            val read = input.read(buffer)
            // A replaced worker must not write into the file its successor continues.
            currentCoroutineContext().ensureActive()
            if (read == -1) break
            output.write(buffer, 0, read)
            done += read
            onProgress(done, total)
          }
        }
      }
      if (total > 0 && done != total) throw IOException("Connection closed at $done of $total")
    } finally {
      connection.disconnect()
    }
  }

  private companion object {
    const val HTTP_RANGE_NOT_SATISFIABLE = 416

    /** One update download at a time in the whole app. */
    val lock = Mutex()
  }
}
