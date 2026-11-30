package echo.music.iad1tya.utils

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.PreferencesFileSerializer
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import echo.music.iad1tya.constants.AccountEmailKey
import echo.music.iad1tya.constants.AccountNameKey
import echo.music.iad1tya.constants.DataSyncIdKey
import echo.music.iad1tya.constants.DiscordTokenKey
import echo.music.iad1tya.constants.InnerTubeCookieKey
import echo.music.iad1tya.constants.OpenRouterApiKey
import echo.music.iad1tya.constants.SavedAccountsKey
import echo.music.iad1tya.constants.SpotifySpDcKey
import echo.music.iad1tya.constants.VisitorDataKey
import echo.music.iad1tya.models.AccountData
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Fake credentials: never real values. */
class SessionSecurityTest {
  @get:Rule val tmp = TemporaryFolder()

  private val cookieA = "SAPISID=fake-a; SID=fake-a"
  private val cookieB = "SAPISID=fake-b; SID=fake-b"
  private val accountA = account("Ana", "ana@example.test", cookieA)
  private val accountB = account("Beto", "beto@example.test", cookieB)

  private val themeKey = stringPreferencesKey("someNonSensitiveSetting")
  private val toggleKey = booleanPreferencesKey("someToggle")

  private fun account(name: String, email: String, cookie: String) =
    AccountData(name, email, "@$name", cookie, "visitor-$name", "sync-$name")

  private fun accountsJson(vararg accounts: AccountData) = Json.encodeToString(accounts.toList())

  private fun decodeAccounts(json: String?) =
    Json.decodeFromString<List<AccountData>>(json ?: "[]")

  private fun signedInAs(account: AccountData, vararg saved: AccountData) =
    mutablePreferencesOf(
      InnerTubeCookieKey to account.cookie,
      VisitorDataKey to account.visitorData,
      DataSyncIdKey to account.dataSyncId,
      AccountNameKey to account.name,
      AccountEmailKey to account.email,
      SavedAccountsKey to accountsJson(*saved),
      themeKey to "dark",
      toggleKey to true,
    )

  // --- Sign out -----------------------------------------------------------------------------

  @Test
  fun signOutCurrentAccount_removesSessionAndItsSavedEntry_keepsOtherAccounts() {
    val settings = signedInAs(accountA, accountA, accountB)

    SessionSecurity.signOutCurrentAccount(settings)

    assertNull(settings[InnerTubeCookieKey])
    assertNull(settings[VisitorDataKey])
    assertNull(settings[DataSyncIdKey])
    assertNull(settings[AccountNameKey])
    assertNull(settings[AccountEmailKey])
    assertEquals(listOf(accountB), decodeAccounts(settings[SavedAccountsKey]))
    assertFalse(settings[SavedAccountsKey]!!.contains(cookieA))
    assertEquals("dark", settings[themeKey])
  }

  @Test
  fun signOutCurrentAccount_removesStaleDuplicateWithSameEmail() {
    val stale = accountA.copy(cookie = "SAPISID=old-a")
    val settings = signedInAs(accountA, stale, accountA, accountB)

    SessionSecurity.signOutCurrentAccount(settings)

    assertEquals(listOf(accountB), decodeAccounts(settings[SavedAccountsKey]))
  }

  @Test
  fun signOutAllAccounts_removesEverySavedAccount() {
    val settings = signedInAs(accountA, accountA, accountB)

    SessionSecurity.signOutAllAccounts(settings)

    assertNull(settings[InnerTubeCookieKey])
    assertNull(settings[SavedAccountsKey])
    assertEquals("dark", settings[themeKey])
  }

  @Test
  fun switchAccount_thenSignOut_doesNotKeepPreviousSessionReachable() {
    // Signed in as A with A and B saved; switch to B (what saveTokenAndRestart writes).
    val settings = signedInAs(accountA, accountA, accountB)
    settings[InnerTubeCookieKey] = accountB.cookie
    settings[VisitorDataKey] = accountB.visitorData
    settings[DataSyncIdKey] = accountB.dataSyncId
    settings[AccountNameKey] = accountB.name
    settings[AccountEmailKey] = accountB.email
    assertEquals(cookieB, settings[InnerTubeCookieKey])

    SessionSecurity.signOutCurrentAccount(settings)

    // B is gone (cookie included); A stays available because the user kept it.
    assertEquals(listOf(accountA), decodeAccounts(settings[SavedAccountsKey]))
    assertFalse(settings[SavedAccountsKey]!!.contains(cookieB))
    assertNull(settings[InnerTubeCookieKey])
  }

  @Test
  fun removeAccount_withoutCookieOrEmail_keepsEveryAccount() {
    val json = accountsJson(accountA, accountB)
    assertEquals(
      listOf(accountA, accountB),
      decodeAccounts(SessionSecurity.removeAccount(json, null, "")),
    )
  }

  @Test
  fun removeAccount_corruptJson_dropsTheUnreadableList() {
    assertEquals("[]", SessionSecurity.removeAccount("{not json", cookieA, null))
  }

  // --- Persistence across app restarts --------------------------------------------------------

  @Test
  fun session_persistsAcrossDataStoreReopen_andSignOutPersists() = runBlocking {
    val file = File(tmp.root, "settings.preferences_pb")

    withDataStore(file) { it.edit { s -> s += signedInAs(accountA, accountA, accountB) } }
    // "Reopen the app": a fresh DataStore instance on the same file still has the session.
    withDataStore(file) {
      val prefs = it.data.first()
      assertEquals(cookieA, prefs[InnerTubeCookieKey])
      it.edit { s -> SessionSecurity.signOutCurrentAccount(s) }
    }
    withDataStore(file) {
      val prefs = it.data.first()
      assertNull(prefs[InnerTubeCookieKey])
      assertEquals(listOf(accountB), decodeAccounts(prefs[SavedAccountsKey]))
    }
  }

  // --- Backups --------------------------------------------------------------------------------

  @Test
  fun withoutSensitive_dropsEveryCredential_keepsOtherSettings() {
    val prefs =
      signedInAs(accountA, accountA, accountB).apply {
        this[SpotifySpDcKey] = "fake-spdc"
        this[DiscordTokenKey] = "fake-discord"
        this[OpenRouterApiKey] = "fake-openrouter"
      }

    val stripped = SessionSecurity.withoutSensitive(prefs)

    SessionSecurity.sensitivePreferenceKeys.forEach { key -> assertNull(stripped[key]) }
    assertEquals("dark", stripped[themeKey])
    assertEquals(true, stripped[toggleKey])
    // Non-credential profile info (name/email) is not part of the session secret.
    assertEquals(accountA.name, stripped[AccountNameKey])
  }

  @Test
  fun backupFile_containsNoCredentialBytes() = runBlocking {
    val prefs = signedInAs(accountA, accountA, accountB).apply { this[DiscordTokenKey] = "fake-discord" }
    val out = ByteArrayOutputStream()

    PreferencesFileSerializer.writeTo(SessionSecurity.withoutSensitive(prefs), out)

    val bytes = String(out.toByteArray(), Charsets.ISO_8859_1)
    listOf(cookieA, cookieB, "fake-discord", "visitor-Ana", "sync-Ana").forEach {
      assertFalse("backup leaked $it", bytes.contains(it))
    }
    val readBack = PreferencesFileSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
    assertEquals("dark", readBack[themeKey])
  }

  @Test
  fun mergeRestored_keepsDeviceSession_andIgnoresCredentialsInsideOldBackups() {
    val oldBackup: Preferences =
      signedInAs(accountA, accountA).apply { this[themeKey] = "from-backup" }
    val device = signedInAs(accountB, accountB)

    val restored = SessionSecurity.mergeRestored(backup = oldBackup, current = device)

    assertEquals("from-backup", restored[themeKey])
    assertEquals(cookieB, restored[InnerTubeCookieKey])
    assertEquals(listOf(accountB), decodeAccounts(restored[SavedAccountsKey]))
  }

  @Test
  fun mergeRestored_onSignedOutDevice_doesNotResurrectBackupSession() {
    val oldBackup = signedInAs(accountA, accountA)
    val device = mutablePreferencesOf(themeKey to "light")

    val restored = SessionSecurity.mergeRestored(backup = oldBackup, current = device)

    assertNull(restored[InnerTubeCookieKey])
    assertNull(restored[SavedAccountsKey])
    assertTrue(restored.asMap().keys.none { it in SessionSecurity.sensitivePreferenceKeys })
  }

  private suspend fun withDataStore(
    file: File,
    block: suspend (androidx.datastore.core.DataStore<Preferences>) -> Unit,
  ) {
    val job = SupervisorJob()
    val store =
      PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }
    try {
      block(store)
    } finally {
      job.cancelAndJoin()
    }
  }
}
