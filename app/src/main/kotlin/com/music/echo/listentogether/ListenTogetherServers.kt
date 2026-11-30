package echo.music.iad1tya.listentogether

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class ListenTogetherServer(
  val name: String,
  val url: String,
  val location: String,
  val operator: String,
)

object ListenTogetherServers {
  /**
   * Remote server-list file. Upstream Echo Music pointed this at its own GitHub repository, which
   * let Echo switch every client to another server remotely. Auralis has no such file yet, so it is
   * null and the built-in default below is used (the same server upstream's file announced).
   */
  private val SERVER_JSON_URL: String? = null

  private val _servers =
    MutableStateFlow(
      listOf(
        ListenTogetherServer(
          name = "Metrolist Server",
          url = "wss://metroserverx.meowery.eu/ws",
          location = "Poland",
          operator = "Metrolist",
        ),
      ),
    )

  val serversFlow: StateFlow<List<ListenTogetherServer>> = _servers

  val servers: List<ListenTogetherServer>
    get() = _servers.value

  init {
    val serverJsonUrl = SERVER_JSON_URL
    if (serverJsonUrl != null) refreshFrom(serverJsonUrl)
  }

  private fun refreshFrom(serverJsonUrl: String) {
    GlobalScope.launch(Dispatchers.IO) {
      try {
        val client = okhttp3.OkHttpClient()
        val request = okhttp3.Request.Builder().url(serverJsonUrl).build()
        val response = client.newCall(request).execute()
        response.body?.string()?.let { jsonString ->
          val jsonObject = Json.parseToJsonElement(jsonString).jsonObject
          val name = jsonObject["name"]?.jsonPrimitive?.content ?: "Hugging Face Sync"
          val url =
            jsonObject["serverUrl"]?.jsonPrimitive?.content
              ?: "wss://devilmi-vivi-music-listen-together.hf.space"
          val region = jsonObject["region"]?.jsonPrimitive?.content ?: "Global - VIVIDH"

          _servers.value =
            listOf(ListenTogetherServer(name = name, url = url, location = region, operator = ""))
        }
      } catch (e: Exception) {
        // Fallback implicitly retained
      }
    }
  }

  val defaultServerUrl: String
    get() = servers.first().url

  fun findByUrl(url: String): ListenTogetherServer? = servers.firstOrNull { it.url == url }
}
