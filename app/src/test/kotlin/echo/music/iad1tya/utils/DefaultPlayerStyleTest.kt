package echo.music.iad1tya.utils

import androidx.datastore.preferences.core.mutablePreferencesOf
import echo.music.iad1tya.constants.PlayerBackgroundStyleKey
import echo.music.iad1tya.constants.UseNewPlayerDesignKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DefaultPlayerStyleTest {
  @Test
  fun untouchedSettingsGetTheFullArtworkStyle() {
    val prefs = mutablePreferencesOf().apply { applyDefaultPlayerStyle(sdk = 33) }
    assertEquals(false, prefs[UseNewPlayerDesignKey])
    assertEquals("APPLE_MUSIC", prefs[PlayerBackgroundStyleKey])
  }

  @Test
  fun aChosenBackgroundIsKept() {
    val prefs = mutablePreferencesOf(PlayerBackgroundStyleKey to "BLUR")
    prefs.applyDefaultPlayerStyle(sdk = 33)
    assertEquals("BLUR", prefs[PlayerBackgroundStyleKey])
    assertNull(prefs[UseNewPlayerDesignKey])
  }

  @Test
  fun aChosenDesignIsKept() {
    val prefs = mutablePreferencesOf(UseNewPlayerDesignKey to true)
    prefs.applyDefaultPlayerStyle(sdk = 33)
    assertEquals(true, prefs[UseNewPlayerDesignKey])
    assertNull(prefs[PlayerBackgroundStyleKey])
  }

  @Test
  fun phonesWithoutBlurKeepTheClassicStyle() {
    val prefs = mutablePreferencesOf().apply { applyDefaultPlayerStyle(sdk = 30) }
    assertNull(prefs[UseNewPlayerDesignKey])
    assertNull(prefs[PlayerBackgroundStyleKey])
  }
}
