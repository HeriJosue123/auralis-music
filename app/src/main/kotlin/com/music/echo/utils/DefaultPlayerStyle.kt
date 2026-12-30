package echo.music.iad1tya.utils

import android.os.Build
import androidx.datastore.preferences.core.MutablePreferences
import echo.music.iad1tya.constants.PlayerBackgroundStyle
import echo.music.iad1tya.constants.PlayerBackgroundStyleKey
import echo.music.iad1tya.constants.UseNewPlayerDesignKey

/**
 * Starts the player in the full-artwork style for whoever has never chosen a player style.
 *
 * Anyone who touched either setting keeps exactly what they have. Below Android 12 there is no
 * blur, which this style needs behind the controls, so those phones keep the classic one.
 */
fun MutablePreferences.applyDefaultPlayerStyle(sdk: Int = Build.VERSION.SDK_INT) {
  if (sdk < Build.VERSION_CODES.S) return
  if (contains(UseNewPlayerDesignKey) || contains(PlayerBackgroundStyleKey)) return
  this[UseNewPlayerDesignKey] = false
  this[PlayerBackgroundStyleKey] = PlayerBackgroundStyle.APPLE_MUSIC.name
}
