package echo.music.iad1tya.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import echo.music.iad1tya.constants.AuralisThemeKey
import echo.music.iad1tya.constants.DarkModeKey
import echo.music.iad1tya.constants.IsMonochromeThemeKey
import echo.music.iad1tya.constants.IsNothingThemeKey
import echo.music.iad1tya.constants.PureBlackKey
import echo.music.iad1tya.ui.screens.settings.DarkMode
import echo.music.iad1tya.utils.rememberEnumPreference
import echo.music.iad1tya.utils.rememberPreference

/**
 * The theme in effect. Screens must read it from [LocalAppTheme] instead of [DarkModeKey] or
 * [PureBlackKey]: those only count once the user has left the Auralis theme.
 */
data class AppTheme(
  val isAuralis: Boolean,
  val isDark: Boolean,
  val isPureBlack: Boolean,
  val isMonochrome: Boolean,
  val isNothing: Boolean,
) {
  /** AMOLED chosen by the user. The Auralis theme keeps its own greys on cards and bars. */
  val isAmoled: Boolean
    get() = isPureBlack && !isAuralis && !isNothing

  companion object {
    val Auralis =
      AppTheme(
        isAuralis = true,
        isDark = true,
        isPureBlack = true,
        isMonochrome = true,
        isNothing = false,
      )
  }
}

/** Provided by [echomusicTheme], so screens never flash the default while preferences load. */
val LocalAppTheme = staticCompositionLocalOf { AppTheme.Auralis }

fun resolveAppTheme(
  auralis: Boolean,
  darkMode: DarkMode,
  systemDark: Boolean,
  pureBlack: Boolean,
  monochrome: Boolean,
  nothing: Boolean,
): AppTheme {
  if (auralis) return AppTheme.Auralis
  val dark = if (darkMode == DarkMode.AUTO) systemDark else darkMode == DarkMode.ON
  return AppTheme(
    isAuralis = false,
    isDark = dark,
    isPureBlack = (pureBlack || nothing) && dark,
    isMonochrome = monochrome,
    isNothing = nothing,
  )
}

/** Reads the saved choice. Only for the root of the UI; everything below uses [LocalAppTheme]. */
@Composable
fun rememberAppTheme(): AppTheme {
  val auralis by rememberPreference(AuralisThemeKey, defaultValue = true)
  val darkMode by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.AUTO)
  val pureBlack by rememberPreference(PureBlackKey, defaultValue = false)
  val monochrome by rememberPreference(IsMonochromeThemeKey, defaultValue = false)
  val nothing by rememberPreference(IsNothingThemeKey, defaultValue = false)
  val systemDark = isSystemInDarkTheme()
  return remember(auralis, darkMode, systemDark, pureBlack, monochrome, nothing) {
    resolveAppTheme(auralis, darkMode, systemDark, pureBlack, monochrome, nothing)
  }
}
