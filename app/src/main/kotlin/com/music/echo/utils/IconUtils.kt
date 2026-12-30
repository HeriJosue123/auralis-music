package echo.music.iad1tya.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

enum class AppIconType(val alias: String) {
  DEFAULT("MainActivityAlias"),
  MONO("MainActivityMono"),
  LIGHT("MainActivityLight"),
  INK("MainActivityInk"),
  GRADIENT("MainActivityGradient"),
  GRAPHITE("MainActivityGraphite"),
  HEART("MainActivityAuralisHeart"),
  BUTTERFLY("MainActivityAuralisButterfly"),
  CAT("MainActivityAuralisCat"),
  SKULL("MainActivityAuralisSkull"),
  GAME("MainActivityAuralisGame"),
  FIRE("MainActivityAuralisFire"),
}

object IconUtils {
  private const val PACKAGE = "echo.music.iad1tya"

  /**
   * Aliases of icons that are no longer offered. They stay in the manifest showing the default icon,
   * because for whoever picked one it is the only enabled launcher entry. They are turned off as
   * soon as another icon is chosen.
   */
  internal val RETIRED_ALIASES =
    listOf(
      "MainActivityLegacy",
      "MainActivityStatic",
      "MainActivityCat",
      "MainActivityCrazyBlue",
      "MainActivityPookie",
      "MainActivitySky",
      "MainActivityEchoCat",
      "MainActivityBillieEilish",
      "MainActivitySabrina",
      "MainActivitySabrina2",
      "MainActivityCraft",
      "MainActivitySadie",
      "MainActivityNeonGlass",
      "MainActivityMillie",
      "MainActivityGta6",
    )

  fun setIcon(context: Context, iconType: AppIconType) {
    // The chosen one goes first so there is never a moment without a launcher entry.
    setEnabled(context, iconType.alias, true)
    AppIconType.entries.filter { it != iconType }.forEach { setEnabled(context, it.alias, false) }
    RETIRED_ALIASES.forEach { setEnabled(context, it, false) }
  }

  private fun setEnabled(context: Context, alias: String, enabled: Boolean) {
    context.packageManager.setComponentEnabledSetting(
      ComponentName(context, "$PACKAGE.$alias"),
      if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
      else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
      PackageManager.DONT_KILL_APP,
    )
  }
}
