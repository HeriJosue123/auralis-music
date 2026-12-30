/*
 * EchoMusic (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package echo.music.iad1tya.spotify

import echo.music.iad1tya.spotify.models.SpotifyPlaylist
import echo.music.iad1tya.spotify.models.SpotifyTrack

/**
 * Utility object for creating search queries from Spotify track data. The actual mapping to
 * Metrolist MediaMetadata is done in the app module where MediaMetadata class is available.
 */
object SpotifyMapper {

  // Pre-compiled regex patterns for title normalization (avoids re-creation on each call)
  private val FEAT_PATTERN = Regex("\\(feat\\..*?\\)")
  private val FT_PATTERN = Regex("\\(ft\\..*?\\)")
  private val BRACKET_PATTERN = Regex("\\[.*?]")
  private val REMASTER_PATTERN = Regex("\\(.*?remaster.*?\\)", RegexOption.IGNORE_CASE)
  private val REMIX_PATTERN = Regex("\\(.*?remix.*?\\)", RegexOption.IGNORE_CASE)
  private val NON_ALNUM_PATTERN = Regex("[^a-z0-9\\s]")
  private val MULTI_SPACE_PATTERN = Regex("\\s+")

  private const val NORM_CACHE_MAX_SIZE = 256
  private const val EARLY_EXIT_THRESHOLD = 0.95

  /**
   * LRU cache for normalized strings. Avoids re-running 7 regex replacements on the same Spotify
   * title/artist across multiple candidate comparisons. Bounded to [NORM_CACHE_MAX_SIZE] entries to
   * limit memory usage.
   */
  private val normalizeCache =
    object : LinkedHashMap<String, String>(NORM_CACHE_MAX_SIZE, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
        size > NORM_CACHE_MAX_SIZE
    }

  /**
   * LRU cache for pre-computed bigram sets. Avoids re-creating Set<String> on every
   * stringSimilarity call for the same normalized string.
   */
  private val bigramCache =
    object : LinkedHashMap<String, Set<String>>(NORM_CACHE_MAX_SIZE, 0.75f, true) {
      override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<String, Set<String>>?,
      ): Boolean = size > NORM_CACHE_MAX_SIZE
    }

  /**
   * Pre-computed data for one side of a match comparison. Created once per Spotify track and reused
   * across all candidates.
   */
  data class PrecomputedTrack(
    val normalizedTitle: String,
    val titleBigrams: Set<String>,
    val normalizedArtist: String,
    val artistBigrams: Set<String>,
    val durationMs: Int,
  )

  /**
   * Builds a YouTube search query from a Spotify track. The query is optimized for finding the
   * matching song on YouTube Music.
   */
  fun buildSearchQuery(track: SpotifyTrack): String {
    val artist = track.artists.firstOrNull()?.name.orEmpty()
    val title = track.name
    return if (artist.isEmpty()) title else "$artist $title"
  }

  /** Returns the best thumbnail URL from a Spotify playlist, preferring medium resolution. */
  fun getPlaylistThumbnail(playlist: SpotifyPlaylist): String? {
    return playlist.images.let { images ->
      // Prefer 300x300 or similar medium size, fallback to first
      images.firstOrNull { it.width in 200..400 }?.url ?: images.firstOrNull()?.url
    }
  }

  /** Returns the best thumbnail URL from a Spotify track's album art. */
  fun getTrackThumbnail(track: SpotifyTrack): String? {
    return track.album?.images?.let { images ->
      images.firstOrNull { it.width in 200..400 }?.url ?: images.firstOrNull()?.url
    }
  }

  /**
   * Pre-computes normalized title/artist and their bigrams for a Spotify track. Call once before
   * scoring against multiple candidates to avoid redundant work.
   */
  fun precompute(
    title: String,
    artist: String,
    durationMs: Int,
  ): PrecomputedTrack {
    val normTitle = cachedNormalize(title)
    val normArtist = cachedNormalize(artist)
    return PrecomputedTrack(
      normalizedTitle = normTitle,
      titleBigrams = cachedBigrams(normTitle),
      normalizedArtist = normArtist,
      artistBigrams = cachedBigrams(normArtist),
      durationMs = durationMs,
    )
  }

  /**
   * Computes a match confidence score (0.0 - 1.0) between a Spotify track and a candidate result
   * based on title, artist, and duration similarity.
   */
  fun matchScore(
    spotifyTitle: String,
    spotifyArtist: String,
    spotifyDurationMs: Int,
    candidateTitle: String,
    candidateArtist: String,
    candidateDurationSec: Int?,
  ): Double {
    // Auralis: compare the base title (without "(Remix)", "- Live", "(feat. X)"...) and, separately,
    // the version tags. Upstream deleted "(Remix)" before comparing, so "DM (Remix)" and the
    // original "DM" looked identical and the wrong one was often played.
    val normSpotifyTitle = baseTitle(spotifyTitle)
    val normCandidateTitle = baseTitle(candidateTitle)

    val titleScore =
      if (normSpotifyTitle.isNotEmpty() && normSpotifyTitle == normCandidateTitle) 1.0
      else
        bigramSimilarity(
          normSpotifyTitle,
          cachedBigrams(normSpotifyTitle),
          normCandidateTitle,
          cachedBigrams(normCandidateTitle),
        )
    val artistScore = artistScore(spotifyArtist, candidateArtist)
    val durationScore = durationScore(spotifyDurationMs, candidateDurationSec)

    val spotifyTags = versionTags(spotifyTitle)
    val candidateTags = versionTags(candidateTitle)
    val versionMismatch = (spotifyTags - candidateTags).size + (candidateTags - spotifyTags).size
    val score =
      titleScore * 0.40 + artistScore * 0.35 + durationScore * 0.25 - versionMismatch * 0.35
    return score.coerceIn(0.0, 1.0)
  }

  /**
   * True when at least one artist of the Spotify track is credited on the candidate. A candidate
   * that only shares the title (same song name, different artist) is a different song.
   */
  fun artistsOverlap(spotifyArtists: List<String>, candidateArtists: List<String>): Boolean {
    val a = spotifyArtists.map { foldText(it) }.filter { it.isNotBlank() }
    val b = candidateArtists.map { foldText(it) }.filter { it.isNotBlank() }
    if (a.isEmpty() || b.isEmpty()) return false
    val joinedB = b.joinToString(" ")
    return a.any { sa -> b.any { cb -> cb == sa || cb.contains(sa) || sa.contains(cb) } } ||
      a.any { sa -> sa.length >= 4 && joinedB.contains(sa) }
  }

  /** Artist similarity 0..1: 1.0 when an artist is shared, otherwise a weak text similarity. */
  private fun artistScore(spotifyArtist: String, candidateArtist: String): Double {
    val a = foldText(spotifyArtist)
    val b = foldText(candidateArtist)
    if (a.isEmpty() || b.isEmpty()) return 0.0
    if (a == b) return 1.0
    val aWords = a.split(' ').filter { it.length >= 3 }.toSet()
    val bWords = b.split(' ').filter { it.length >= 3 }.toSet()
    if (aWords.isNotEmpty() && bWords.isNotEmpty()) {
      val shared = aWords.intersect(bWords).size
      val smaller = minOf(aWords.size, bWords.size)
      if (shared > 0) return (0.6 + 0.4 * shared / smaller).coerceAtMost(1.0)
    }
    return bigramSimilarity(a, cachedBigrams(a), b, cachedBigrams(b)) * 0.6
  }

  private val VERSION_KEYWORDS: List<Pair<String, Regex>> =
    listOf(
      "remix" to Regex("\\bremix|\\brmx\\b"),
      "live" to Regex("\\blive\\b|en vivo|en directo"),
      "acoustic" to Regex("acoustic|acustic"),
      "slowed" to Regex("slowed"),
      "sped" to Regex("sped up|speed up|nightcore"),
      "instrumental" to Regex("instrumental"),
      "karaoke" to Regex("karaoke"),
      "cover" to Regex("\\bcover\\b"),
      "extended" to Regex("extended"),
      "mashup" to Regex("mashup|bootleg"),
    )

  /** Version markers in a title ("remix", "live", "slowed"...), accent- and case-insensitive. */
  fun versionTags(title: String): Set<String> {
    val t = foldText(title)
    return VERSION_KEYWORDS.filter { (_, re) -> re.containsMatchIn(t) }.map { it.first }.toSet()
  }

  /** Title without featured artists, bracketed/parenthesised parts or a " - suffix". */
  fun baseTitle(title: String): String =
    synchronized(baseTitleCache) {
      baseTitleCache[title]?.let {
        return it
      }
      val cut =
        title
          .replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
          .replace(Regex("\\s(feat\\.?|ft\\.?|featuring)\\s.*$", RegexOption.IGNORE_CASE), " ")
          .replace(Regex("\\s[-–—]\\s.*$"), " ")
      val folded = foldText(cut).ifEmpty { foldText(title) }
      baseTitleCache[title] = folded
      return folded
    }

  private val baseTitleCache =
    object : LinkedHashMap<String, String>(NORM_CACHE_MAX_SIZE, 0.75f, true) {
      override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
        size > NORM_CACHE_MAX_SIZE
    }

  /** Lowercase, accents removed (á→a, ñ→n), only letters/digits/spaces. Keeps non-Latin scripts. */
  fun foldText(text: String): String =
    java.text.Normalizer.normalize(text.lowercase(), java.text.Normalizer.Form.NFD)
      .replace(Regex("\\p{M}+"), "")
      .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
      .replace(MULTI_SPACE_PATTERN, " ")
      .trim()

  /**
   * Scores a candidate against pre-computed Spotify track data. This is the fast path:
   * normalization and bigrams for the Spotify side are computed once and reused across all
   * candidates.
   */
  fun matchScorePrecomputed(
    precomputed: PrecomputedTrack,
    candidateTitle: String,
    candidateArtist: String,
    candidateDurationSec: Int?,
  ): Double {
    val normCandidateTitle = cachedNormalize(candidateTitle)
    val normCandidateArtist = cachedNormalize(candidateArtist)

    val titleScore =
      bigramSimilarity(
        precomputed.normalizedTitle,
        precomputed.titleBigrams,
        normCandidateTitle,
        cachedBigrams(normCandidateTitle),
      )
    val artistScore =
      bigramSimilarity(
        precomputed.normalizedArtist,
        precomputed.artistBigrams,
        normCandidateArtist,
        cachedBigrams(normCandidateArtist),
      )

    val durationScore = durationScore(precomputed.durationMs, candidateDurationSec)
    return titleScore * 0.45 + artistScore * 0.35 + durationScore * 0.20
  }

  /** Threshold above which we consider a match good enough to skip remaining candidates. */
  fun earlyExitThreshold(): Double = EARLY_EXIT_THRESHOLD

  private fun durationScore(spotifyDurationMs: Int, candidateDurationSec: Int?): Double {
    if (candidateDurationSec == null || spotifyDurationMs <= 0) return 0.5
    val diff = kotlin.math.abs(spotifyDurationMs / 1000 - candidateDurationSec)
    return when {
      diff <= 2 -> 1.0
      diff <= 5 -> 0.8
      diff <= 10 -> 0.5
      diff <= 30 -> 0.2
      else -> 0.0
    }
  }

  /** Returns title similarity score (0.0 to 1.0) between two song titles. */
  fun titleSimilarity(
    titleA: String,
    titleB: String,
  ): Double = textSimilarity(baseTitle(titleA), baseTitle(titleB))

  /** Returns artist similarity score (0.0 to 1.0) between two artist strings. */
  fun artistSimilarity(
    artistA: String,
    artistB: String,
  ): Double = textSimilarity(cachedNormalize(artistA), cachedNormalize(artistB))

  /**
   * Returns true when a candidate's title and artist both plausibly match the requested Spotify
   * track, preventing same-title songs by unrelated artists from being selected.
   */
  fun isCandidateMatch(
    spotifyTitle: String,
    spotifyArtist: String,
    candidateTitle: String,
    candidateArtist: String,
    minTitleSimilarity: Double = 0.25,
    minArtistSimilarity: Double = 0.25,
  ): Boolean {
    if (titleSimilarity(spotifyTitle, candidateTitle) < minTitleSimilarity) return false
    if (spotifyArtist.isBlank()) return true
    val artistTarget = candidateArtist.ifBlank { candidateTitle }
    return artistSimilarity(spotifyArtist, artistTarget) >= minArtistSimilarity
  }

  private fun textSimilarity(
    textA: String,
    textB: String,
  ): Double {
    // Auralis: callers pass already-normalized text (baseTitle for titles, cachedNormalize
    // for artists), so a title keeps ignoring "(Official Video)"-style noise.
    val normA = textA
    val normB = textB
    if (normA.isEmpty() || normB.isEmpty()) return 0.0
    if (normA == normB) return 1.0
    val sim =
      bigramSimilarity(
        normA,
        cachedBigrams(normA),
        normB,
        cachedBigrams(normB),
      )
    if (minOf(normA.length, normB.length) >= 2 && (normA.contains(normB) || normB.contains(normA))) {
      return maxOf(sim, 0.6)
    }
    return sim
  }

  /** Normalizes a title for comparison, with LRU caching. */
  private fun cachedNormalize(title: String): String =
    synchronized(normalizeCache) {
      normalizeCache[title]?.let {
        return it
      }
      val normalized = normalizeTitle(title)
      normalizeCache[title] = normalized
      return normalized
    }

  /** Returns cached bigrams for a normalized string. */
  private fun cachedBigrams(normalized: String): Set<String> =
    synchronized(bigramCache) {
      bigramCache[normalized]?.let {
        return it
      }
      val bigrams = if (normalized.length < 2) emptySet() else normalized.windowed(2).toSet()
      bigramCache[normalized] = bigrams
      return bigrams
    }

  private fun normalizeTitle(title: String): String {
    return title
      .lowercase()
      .replace(FEAT_PATTERN, "")
      .replace(FT_PATTERN, "")
      .replace(BRACKET_PATTERN, "")
      .replace(REMASTER_PATTERN, "")
      .replace(REMIX_PATTERN, "")
      .replace(NON_ALNUM_PATTERN, "")
      .replace(MULTI_SPACE_PATTERN, " ")
      .trim()
  }

  /** Dice coefficient using pre-computed bigram sets. */
  private fun bigramSimilarity(
    a: String,
    bigramsA: Set<String>,
    b: String,
    bigramsB: Set<String>,
  ): Double {
    if (a == b) return 1.0
    if (bigramsA.isEmpty() || bigramsB.isEmpty()) return 0.0
    val intersection = bigramsA.count { it in bigramsB }
    return (2.0 * intersection) / (bigramsA.size + bigramsB.size)
  }
}
