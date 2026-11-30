package echo.music.iad1tya.spotify

/**
 * Reads every page of a Spotify list (liked songs, playlist tracks). Spotify answers at most one
 * page per request, so reading only the first one showed 50 songs of a 430-song list.
 *
 * [fetchPage] returns the items at an offset and the list's total; [onPage] receives everything
 * gathered so far after each page, so the screen can show songs while the rest keep loading.
 * Stops at the total, at an empty page, or at [maxItems] as a guard against a server that never
 * reports an end.
 */
internal suspend fun <T> fetchAllSpotifyPages(
  pageSize: Int = 50,
  maxItems: Int = 10_000,
  fetchPage: suspend (offset: Int, limit: Int) -> Pair<List<T>, Int>,
  onPage: suspend (itemsSoFar: List<T>, total: Int) -> Unit = { _, _ -> },
): Pair<List<T>, Int> {
  val all = mutableListOf<T>()
  var total = 0
  var offset = 0
  while (offset < maxItems) {
    val (items, pageTotal) = fetchPage(offset, pageSize)
    total = pageTotal
    all += items
    onPage(all.toList(), total)
    if (items.isEmpty() || all.size >= total) break
    offset += pageSize
  }
  return all to total
}
