package echo.music.iad1tya.ui.theme

import echo.music.iad1tya.ui.screens.settings.DarkMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppThemeTest {
  private fun resolve(
    auralis: Boolean = false,
    darkMode: DarkMode = DarkMode.AUTO,
    systemDark: Boolean = false,
    pureBlack: Boolean = false,
    monochrome: Boolean = false,
    nothing: Boolean = false,
  ) = resolveAppTheme(auralis, darkMode, systemDark, pureBlack, monochrome, nothing)

  @Test
  fun auralisIgnoresTheOtherSettingsAndTheSystemMode() {
    val theme =
      resolve(auralis = true, darkMode = DarkMode.OFF, systemDark = false, nothing = true)
    assertEquals(AppTheme.Auralis, theme)
    assertTrue(theme.isDark && theme.isPureBlack)
    assertFalse(theme.isNothing)
    assertFalse("Auralis keeps its own greys on cards and bars", theme.isAmoled)
  }

  @Test
  fun automaticModeFollowsTheSystem() {
    assertFalse(resolve(systemDark = false).isDark)
    assertTrue(resolve(systemDark = true).isDark)
  }

  @Test
  fun lightModeIsNeverPureBlack() {
    val theme = resolve(darkMode = DarkMode.OFF, systemDark = true, pureBlack = true)
    assertFalse(theme.isDark)
    assertFalse(theme.isPureBlack)
    assertFalse(theme.isAmoled)
  }

  @Test
  fun amoledAndNothingUseBlackBackgrounds() {
    assertTrue(resolve(darkMode = DarkMode.ON, pureBlack = true).isAmoled)
    val nothing = resolve(darkMode = DarkMode.ON, nothing = true)
    assertTrue(nothing.isPureBlack && nothing.isNothing)
    assertFalse(nothing.isAmoled)
  }
}
