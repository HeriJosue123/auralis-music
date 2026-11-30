package echo.music.iad1tya.utils

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import echo.music.iad1tya.constants.AccountChannelHandleKey
import echo.music.iad1tya.constants.AccountEmailKey
import echo.music.iad1tya.constants.AccountNameKey
import echo.music.iad1tya.constants.DataSyncIdKey
import echo.music.iad1tya.constants.DeeplApiKey
import echo.music.iad1tya.constants.DiscordRefreshTokenKey
import echo.music.iad1tya.constants.DiscordTokenExpiresAtKey
import echo.music.iad1tya.constants.DiscordTokenKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.LastFMSessionKey
import echo.music.iad1tya.constants.ListenBrainzTokenKey
import echo.music.iad1tya.constants.ListenTogetherSessionTimestampKey
import echo.music.iad1tya.constants.ListenTogetherSessionTokenKey
import echo.music.iad1tya.constants.OpenRouterApiKey
import echo.music.iad1tya.constants.ProxyPasswordKey
import echo.music.iad1tya.constants.SavedAccountsKey
import echo.music.iad1tya.constants.SpotifyAccessTokenExpiresAtKey
import echo.music.iad1tya.constants.SpotifyAccessTokenKey
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.constants.SpotifySpKeyKey
import echo.music.iad1tya.constants.VisitorDataKey
import echo.music.iad1tya.models.AccountData
import kotlinx.serialization.json.Json

/**
 * Credentials and session material kept in the `settings` DataStore. None of these may leave the
 * device through a backup: the local backup zip writes a copy without them and a restore never
 * imports them (the device's own values are kept instead). Android cloud backup / device transfer
 * excludes the whole DataStore file, see `res/xml/backup_rules.xml` and
 * `res/xml/data_extraction_rules.xml`.
 */
object SessionSecurity {
  val sensitivePreferenceKeys: Set<Preferences.Key<*>> =
    setOf(
      // YouTube Music session (WebView login) and the saved-accounts list, which embeds cookies.
      InnerTubeCookieKey,
      VisitorDataKey,
      DataSyncIdKey,
      SavedAccountsKey,
      // Third-party sessions and user-entered API keys.
      SpotifySpDcKey,
      SpotifySpKeyKey,
      SpotifyAccessTokenKey,
      SpotifyAccessTokenExpiresAtKey,
      DiscordTokenKey,
      DiscordRefreshTokenKey,
      DiscordTokenExpiresAtKey,
      LastFMSessionKey,
      ListenBrainzTokenKey,
      ListenTogetherSessionTokenKey,
      ListenTogetherSessionTimestampKey,
      ProxyPasswordKey,
      OpenRouterApiKey,
      DeeplApiKey,
    )

  private val json = Json { ignoreUnknownKeys = true }

  /** Copy of [preferences] without any credential, safe to write into a backup file. */
  fun withoutSensitive(preferences: Preferences): Preferences =
    preferences.toMutablePreferences().apply { sensitivePreferenceKeys.forEach { removeAny(it) } }

  /**
   * Settings to store after restoring a backup: everything non-sensitive comes from [backup], every
   * credential comes from [current]. A backup therefore never logs the device out nor brings back
   * an old session, even if it was produced by a build that still exported credentials.
   */
  fun mergeRestored(backup: Preferences, current: Preferences): Preferences {
    val merged = withoutSensitive(backup).toMutablePreferences()
    current.asMap().forEach { (key, value) ->
      if (key in sensitivePreferenceKeys) merged.setAny(key, value)
    }
    return merged
  }

  /**
   * Removes the signed-out account from the saved-accounts JSON so its cookie cannot be reused from
   * "Switch accounts". An entry belongs to that account when it carries the same cookie, or the same
   * non-blank email (stale duplicates created before a cookie refresh). Other accounts are kept.
   */
  fun removeAccount(savedAccountsJson: String, cookie: String?, email: String?): String {
    val accounts =
      runCatching { json.decodeFromString<List<AccountData>>(savedAccountsJson) }
        .getOrElse { return "[]" }
    val remaining =
      accounts.filterNot { account ->
        (!cookie.isNullOrBlank() && account.cookie == cookie) ||
          (!email.isNullOrBlank() && account.email.equals(email, ignoreCase = true))
      }
    return json.encodeToString(remaining)
  }

  /**
   * DataStore edit for "sign out of the current account": removes the active YouTube Music session
   * and that account's entry in the saved-accounts list. Other saved accounts are kept.
   */
  fun signOutCurrentAccount(settings: MutablePreferences) {
    settings[SavedAccountsKey] =
      removeAccount(
        savedAccountsJson = settings[SavedAccountsKey] ?: "[]",
        cookie = settings[InnerTubeCookieKey],
        email = settings[AccountEmailKey],
      )
    settings.remove(InnerTubeCookieKey)
    settings.remove(VisitorDataKey)
    settings.remove(DataSyncIdKey)
    settings.remove(AccountNameKey)
    settings.remove(AccountEmailKey)
    settings.remove(AccountChannelHandleKey)
  }

  /** DataStore edit for "sign out and forget every saved account". */
  fun signOutAllAccounts(settings: MutablePreferences) {
    signOutCurrentAccount(settings)
    settings.remove(SavedAccountsKey)
  }

  @Suppress("UNCHECKED_CAST")
  private fun MutablePreferences.removeAny(key: Preferences.Key<*>) {
    remove(key as Preferences.Key<Any>)
  }

  @Suppress("UNCHECKED_CAST")
  private fun MutablePreferences.setAny(key: Preferences.Key<*>, value: Any) {
    set(key as Preferences.Key<Any>, value)
  }
}
