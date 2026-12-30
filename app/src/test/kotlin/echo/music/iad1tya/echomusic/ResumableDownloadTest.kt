package echo.music.iad1tya.echomusic.updater.downloadmanager

import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ResumableDownloadTest {
  @get:Rule val folder = TemporaryFolder()
  private val content = Random(1).nextBytes(1_000_000)
  private val ranges = mutableListOf<String?>()
  private lateinit var server: ServerSocket
  private lateinit var target: File
  private var etag = "\"v1\""
  private var body = content
  /** Bytes sent before the connection is cut; null = send everything. */
  private var cutAfter: (attempt: Int) -> Int? = { null }
  private var status: Int? = null

  private val url
    get() = "http://127.0.0.1:${server.localPort}/a.apk"

  private fun downloader() =
    ResumableDownload(
      connectTimeoutMs = 2000,
      readTimeoutMs = 2000,
      maxAttemptsWithoutProgress = 3,
      retryDelayMs = 1,
    )

  @Before
  fun setUp() {
    target = File(folder.root, "echomusic.apk")
    server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    thread(isDaemon = true) {
      while (true) {
        val socket = runCatching { server.accept() }.getOrNull() ?: break
        runCatching { socket.use(::serve) }
      }
    }
  }

  @After fun tearDown() = server.close()

  private fun serve(socket: Socket) {
    val headers =
      generateSequence(socket.getInputStream().bufferedReader()::readLine)
        .takeWhile { it.isNotEmpty() }
        .filter { ": " in it }
        .associate { it.substringBefore(": ").lowercase() to it.substringAfter(": ") }
    val range = headers["range"]
    val attempt =
      synchronized(ranges) {
        ranges.add(range)
        ranges.size
      }
    val out = socket.getOutputStream()
    fun head(code: Int, length: Int, vararg extra: String) =
      out.write(
        (listOf("HTTP/1.1 $code X", "Content-Length: $length", "Connection: close", "ETag: $etag") +
            extra)
          .joinToString("\r\n", postfix = "\r\n\r\n")
          .toByteArray()
      )

    status?.let {
      head(it, 0)
      return
    }
    val from =
      if (range != null && headers["if-range"] == etag)
        range.removePrefix("bytes=").removeSuffix("-").toInt()
      else 0
    if (from >= body.size) {
      head(416, 0, "Content-Range: bytes */${body.size}")
      return
    }
    if (from > 0) {
      head(206, body.size - from, "Content-Range: bytes $from-${body.size - 1}/${body.size}")
    } else {
      head(200, body.size)
    }
    out.write(body, from, minOf(cutAfter(attempt) ?: Int.MAX_VALUE, body.size - from))
    out.flush()
  }

  @Test
  fun continuesWhereTheConnectionWasCut() = runBlocking {
    cutAfter = { if (it < 4) 200_000 else null }
    var last = 0L
    downloader().download(url, target) { done, _ -> last = done }

    assertArrayEquals(content, target.readBytes())
    assertEquals(content.size.toLong(), last)
    assertEquals(null, ranges.first())
    assertEquals(4, ranges.size)
    assertEquals(true, ranges.drop(1).all { it != null && it != "bytes=0-" })
    assertEquals(listOf("echomusic.apk"), folder.root.list()!!.toList())
  }

  @Test
  fun aLaterRunContinuesThePartialFile() = runBlocking {
    cutAfter = { if (it == 1) 300_000 else 0 }
    assertThrows(IOException::class.java) {
      runBlocking { downloader().download(url, target) { _, _ -> } }
    }
    assertFalse(target.exists())
    ranges.clear()
    cutAfter = { null }
    downloader().download(url, target) { _, _ -> }

    assertEquals(1, ranges.size)
    assertEquals(true, ranges.single() != null)
    assertArrayEquals(content, target.readBytes())
  }

  @Test
  fun startsCleanWhenTheFileWasReplacedOnTheServer() = runBlocking {
    cutAfter = { if (it == 1) 300_000 else 0 }
    assertThrows(IOException::class.java) {
      runBlocking { downloader().download(url, target) { _, _ -> } }
    }
    etag = "\"v2\""
    body = Random(2).nextBytes(700_000)
    cutAfter = { null }
    downloader().download(url, target) { _, _ -> }

    assertArrayEquals(body, target.readBytes())
  }

  @Test
  fun aMissingFileIsNotRetried() {
    status = 404
    val e =
      assertThrows(DownloadRefusedException::class.java) {
        runBlocking { downloader().download(url, target) { _, _ -> } }
      }
    assertEquals(404, e.code)
    assertEquals(1, ranges.size)
  }
}
