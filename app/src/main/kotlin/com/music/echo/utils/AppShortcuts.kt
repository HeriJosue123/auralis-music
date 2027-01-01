package echo.music.iad1tya.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import echo.music.iad1tya.MainActivity
import echo.music.iad1tya.R
import echo.music.iad1tya.voice.VoiceRequestActivity

/**
 * The long-press menu of the app icon. Published from code because a shortcuts.xml needs one fixed
 * package, and stable and Beta have different ones; done at each start because the chosen icon (an
 * activity-alias) owns them.
 */
object AppShortcuts {
  fun publish(context: Context) {
    fun shortcut(id: String, label: Int, icon: Int, intent: Intent) =
      ShortcutInfoCompat.Builder(context, id)
        .setShortLabel(context.getString(label))
        .setIcon(IconCompat.createWithResource(context, icon))
        .setIntent(intent)
        .build()
    fun main(action: String) = Intent(context, MainActivity::class.java).setAction(action)
    runCatching {
      ShortcutManagerCompat.setDynamicShortcuts(
        context,
        listOf(
          shortcut(
            "voice",
            R.string.voice_ask,
            R.drawable.shortcut_voice,
            Intent(context, VoiceRequestActivity::class.java).setAction(Intent.ACTION_VIEW),
          ),
          shortcut(
            "search",
            R.string.search,
            R.drawable.shortcut_search_round,
            main(MainActivity.ACTION_SEARCH),
          ),
          shortcut(
            "library",
            R.string.filter_library,
            R.drawable.shortcut_library_round,
            main(MainActivity.ACTION_LIBRARY),
          ),
        ),
      )
    }
  }
}
