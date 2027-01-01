package com.music.echo.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** YouTube serving the first range of a song and refusing the next one, heard as a cut at 0:58. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class ChunkedDataSourceTest {
  private val song = ByteArray(1000) { (it % 251).toByte() }

  private fun url(client: String, clen: Int = song.size, itag: Int = 251) =
    "https://r1.googlevideo.com/videoplayback?c=$client&itag=$itag&clen=$clen&lmt=7"

  /** Serves [song], refusing everything at or past [cap] for the clients in [capped]. */
  private inner class FakeServer(val cap: Int, vararg val capped: String) : DataSource {
    val requests = mutableListOf<Pair<String?, Long>>()
    val headers = mutableListOf<Map<String, String>>()
    private var at = 0
    private var left = 0
    private var uri: Uri? = null

    override fun open(dataSpec: DataSpec): Long {
      val client = dataSpec.uri.getQueryParameter("c")
      requests += client to dataSpec.position
      headers += dataSpec.httpRequestHeaders
      if (client in capped && dataSpec.position >= cap) {
        throw HttpDataSource.InvalidResponseCodeException(
          403,
          "Forbidden",
          null,
          emptyMap(),
          dataSpec,
          ByteArray(0),
        )
      }
      uri = dataSpec.uri
      at = dataSpec.position.toInt()
      left = dataSpec.length.toInt()
      return dataSpec.length
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
      if (left == 0) return C.RESULT_END_OF_INPUT
      val n = minOf(length, left)
      song.copyInto(buffer, offset, at, at + n)
      at += n
      left -= n
      return n
    }

    override fun getUri(): Uri? = uri

    override fun close() {}

    override fun addTransferListener(transferListener: TransferListener) {}
  }

  private fun readAll(source: ChunkedDataSource, url: String): ByteArray {
    val spec =
      DataSpec.Builder().setUri(url).setKey("abcdefghijk").setHttpRequestHeaders(mapOf("A" to "1"))
    source.open(spec.build())
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64)
    while (true) {
      val n = source.read(buffer, 0, buffer.size)
      if (n == C.RESULT_END_OF_INPUT) break
      out.write(buffer, 0, n)
    }
    return out.toByteArray()
  }

  @Test
  fun aSongRefusedPartwayContinuesFromTheSameByteWithAnotherUrl() {
    val server = FakeServer(cap = 300, "WEB_REMIX")
    val asked = mutableListOf<String?>()
    val source =
      ChunkedDataSource(server, 300) { _, key ->
        asked += key
        ChunkedDataSource.FreshStream(url("VISIONOS"), mapOf("A" to "2"))
      }
    assertArrayEquals(song, readAll(source, url("WEB_REMIX")))
    assertEquals(listOf<String?>("abcdefghijk"), asked)
    assertEquals(
      listOf("WEB_REMIX" to 0L, "WEB_REMIX" to 300L, "VISIONOS" to 300L, "VISIONOS" to 600L, "VISIONOS" to 900L),
      server.requests,
    )
    assertEquals(mapOf("A" to "2"), server.headers.last())
  }

  @Test
  fun aUrlOfAnotherFileIsNeverSplicedIn() {
    val server = FakeServer(cap = 300, "WEB_REMIX")
    val source =
      ChunkedDataSource(server, 300) { _, _ ->
        ChunkedDataSource.FreshStream(url("VISIONOS", clen = 900, itag = 140), emptyMap())
      }
    assertThrows(HttpDataSource.InvalidResponseCodeException::class.java) {
      readAll(source, url("WEB_REMIX"))
    }
    assertEquals(setOf<String?>("WEB_REMIX"), server.requests.map { it.first }.toSet())
  }

  @Test
  fun itStopsAskingWhenEveryUrlIsRefused() {
    val server = FakeServer(cap = 300, "A", "B", "C", "D")
    val names = ArrayDeque(listOf("B", "C", "D"))
    val source =
      ChunkedDataSource(server, 300) { _, _ ->
        ChunkedDataSource.FreshStream(url(names.removeFirst()), emptyMap())
      }
    assertThrows(HttpDataSource.InvalidResponseCodeException::class.java) {
      readAll(source, url("A"))
    }
    assertEquals(listOf("D"), names.toList())
  }

  @Test
  fun withoutAReplacementTheErrorReachesThePlayer() {
    val server = FakeServer(cap = 300, "WEB_REMIX")
    assertThrows(HttpDataSource.InvalidResponseCodeException::class.java) {
      readAll(ChunkedDataSource(server, 300) { _, _ -> null }, url("WEB_REMIX"))
    }
  }
}
