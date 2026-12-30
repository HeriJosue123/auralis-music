package echo.music.iad1tya.utils

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class IconUtilsTest {
  private val context: Context = RuntimeEnvironment.getApplication()
  private val aliases = AppIconType.entries.map { it.alias } + IconUtils.RETIRED_ALIASES

  private fun enabled() =
    aliases.filter {
      context.packageManager.getComponentEnabledSetting(
        ComponentName(context, "echo.music.iad1tya.$it"),
      ) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }

  @Test
  fun setIconLeavesOnlyTheChosenAliasEnabled() {
    AppIconType.entries.forEach {
      IconUtils.setIcon(context, it)
      assertEquals(listOf(it.alias), enabled())
    }
  }

  @Test
  fun choosingAnIconTurnsOffARetiredOne() {
    context.packageManager.setComponentEnabledSetting(
      ComponentName(context, "echo.music.iad1tya.MainActivitySky"),
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
      PackageManager.DONT_KILL_APP,
    )
    IconUtils.setIcon(context, AppIconType.MONO)
    assertEquals(listOf(AppIconType.MONO.alias), enabled())
  }

  @Test
  fun everyAliasIsDeclaredInTheManifest() {
    val manifest = File("src/main/AndroidManifest.xml").readText()
    assertEquals(aliases.size, aliases.toSet().size)
    aliases.forEach { assertTrue(it, manifest.contains("android:name=\".$it\"")) }
    assertEquals(aliases.size, Regex("<activity-alias").findAll(manifest).count())
  }
}
