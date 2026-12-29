package echo.music.iad1tya.utils.potoken

import android.os.Looper
import android.webkit.CookieManager
import echo.music.iad1tya.utils.cipher.CipherDeobfuscator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import timber.log.Timber

/**
 * BotGuard PoTokens minted in a hidden WebView.
 *
 * The token handed out is the session-bound one, so one mint serves every video until it expires.
 * Minting (WebView spin-up + BotGuard JS) takes 2-10 s on a slow phone, so:
 * - a mint runs in its own scope and is shared: a caller that gives up waiting does not cancel or
 *   discard it, and the next caller picks up the same mint instead of starting over;
 * - the next mint starts in the background before the current token expires, so a tap after hours
 *   in the background does not pay for a cold mint.
 *
 * Use [shared]: two instances meant two WebViews competing for the CPU. The constructor is only
 * visible to this module so unit tests can build (and [close]) their own instance.
 */
class PoTokenGenerator internal constructor() {
  private val TAG = "PoTokenGenerator"

  private val webViewSupported by lazy { runCatching { CookieManager.getInstance() }.isSuccess }
  @Volatile private var webViewBadImpl = false // whether the system has a bad WebView implementation

  private class Minted(
    val sessionId: String,
    val generator: PoTokenWebView,
    val streamingPot: String,
  )

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val lock = Any()
  @Volatile private var minted: Minted? = null
  private var minting: Deferred<Minted>? = null
  private var mintingSession: String? = null
  private var refreshJob: Job? = null

  /** Kept for callers; the first real request (InnerTubeX prewarm) mints with the real session. */
  fun initialize() {}

  /** Stops this instance's background work. Never call it on [shared]. */
  fun close() {
    scope.cancel()
  }

  fun getWebClientPoToken(videoId: String, sessionId: String): PoTokenResult? {
    if (!webViewSupported || webViewBadImpl) {
      Timber.tag(TAG)
        .d("WebView not available: supported=$webViewSupported, badImpl=$webViewBadImpl")
      return null
    }
    // From upstream Echo (#0067d5c7): waiting for the WebView on the main thread deadlocks, because
    // the WebView itself needs the main thread to answer.
    if (Looper.myLooper() == Looper.getMainLooper()) {
      Timber.tag(TAG).w("getWebClientPoToken called on main thread; skipping to avoid deadlock")
      return null
    }

    val current = minted
    val ready =
      current != null && current.sessionId == sessionId && !current.generator.isExpired
    if (!ready) Timber.tag(TAG).d("poToken needed for $videoId; waiting for a mint")
    val mint = if (ready) null else startMint(sessionId)
    return try {
      runBlocking {
        withTimeout(WAIT_TIMEOUT_MS) {
          val m = current?.takeIf { ready } ?: mint!!.await()
          PoTokenResult(
            playerRequestPoToken = m.streamingPot,
            streamingDataPoToken = videoToken(m, videoId),
          )
        }
      }
    } catch (e: TimeoutCancellationException) {
      // The mint keeps running and will serve the next request.
      Timber.tag(TAG)
        .w("poToken not ready after ${WAIT_TIMEOUT_MS}ms; proceeding without it this time")
      null
    } catch (e: BadWebViewException) {
      Timber.tag(TAG).e(e, "Could not obtain poToken because WebView is broken")
      webViewBadImpl = true
      null
    } catch (e: Exception) {
      Timber.tag(TAG).e(e, "poToken generation failed: ${e.javaClass.simpleName}: ${e.message}")
      null
    }
  }

  /**
   * The video-bound token, which InnerTubeX appends as `pot=` to googlevideo URLs (Metrolist's own
   * providers do the same: playerRequestToken = session-bound, streamingDataToken =
   * generate(videoId)). Sending the session-bound one there made googlevideo serve the first ~1 MB
   * and then answer 403: every song stopped at about 1:04.
   *
   * One in-flight generation per video: the WebView keys its callbacks by identifier, so two
   * concurrent calls for the same video would lose one.
   */
  private suspend fun videoToken(m: Minted, videoId: String): String {
    val key = "${System.identityHashCode(m.generator)}:$videoId"
    val job =
      synchronized(lock) {
        videoTokens[key]?.takeIf { !it.isCancelled }
          ?: scope.async { m.generator.generatePoToken(videoId) }.also {
            if (videoTokens.size >= MAX_VIDEO_TOKENS) videoTokens.clear()
            videoTokens[key] = it
          }
      }
    return try {
      job.await()
    } catch (e: kotlinx.coroutines.CancellationException) {
      // Our caller gave up waiting (its timeout); the generation itself is still running.
      throw e
    } catch (e: Exception) {
      videoTokens.remove(key)
      // A minter that cannot generate any more is dead (WebView process culled): mint anew.
      synchronized(lock) { if (minted === m) minted = null }
      startMint(m.sessionId)
      throw e
    }
  }

  private val videoTokens = java.util.concurrent.ConcurrentHashMap<String, Deferred<String>>()

  /** Returns the in-flight mint for [sessionId], or starts one. */
  private fun startMint(sessionId: String): Deferred<Minted> =
    synchronized(lock) {
      minting
        ?.takeIf { it.isActive && mintingSession == sessionId }
        ?.let {
          return it
        }
      val job =
        scope.async {
          Timber.tag(TAG).d("Minting poToken (new PoTokenWebView)")
          val started = System.currentTimeMillis()
          val generator =
            withTimeout(MINT_TIMEOUT_MS) {
              PoTokenWebView.getNewPoTokenGenerator(CipherDeobfuscator.appContext)
            }
          try {
            val pot = withTimeout(MINT_TIMEOUT_MS) { generator.generatePoToken(sessionId) }
            val fresh = Minted(sessionId, generator, pot)
            val old = minted
            minted = fresh
            if (old != null && old.generator !== generator) {
              withContext(Dispatchers.Main) { runCatching { old.generator.close() } }
            }
            Timber.tag(TAG)
              .d("poToken minted in ${System.currentTimeMillis() - started}ms")
            scheduleRefresh(fresh)
            fresh
          } catch (t: Throwable) {
            withContext(Dispatchers.Main) { runCatching { generator.close() } }
            throw t
          }
        }
      minting = job
      mintingSession = sessionId
      job
    }

  /** Mints the next token shortly before [current] expires, off the play path. */
  private fun scheduleRefresh(current: Minted) {
    synchronized(lock) {
      refreshJob?.cancel()
      refreshJob =
        scope.launch {
          while (!current.generator.expiresWithin(REFRESH_AHEAD_SECONDS)) {
            delay(REFRESH_CHECK_MS)
          }
          if (minted === current) {
            runCatching { startMint(current.sessionId).await() }
              .onFailure { Timber.tag(TAG).w("Background poToken refresh failed: ${it.message}") }
          }
        }
    }
  }

  companion object {
    val shared: PoTokenGenerator by lazy { PoTokenGenerator() }

    /** How long a playback request waits for a mint before going on without a token. */
    private const val WAIT_TIMEOUT_MS = 8_000L

    /** A mint that has not finished by now is hung (WebView process culled); drop it. */
    private const val MINT_TIMEOUT_MS = 45_000L

    private const val MAX_VIDEO_TOKENS = 64
    private const val REFRESH_AHEAD_SECONDS = 30L * 60
    private const val REFRESH_CHECK_MS = 60_000L
  }
}
