package echo.music.iad1tya.security

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/**
 * Static checks over the app sources/resources (Gradle runs unit tests with the module directory
 * as working directory).
 */
class CredentialHygieneTest {
  private val sensitivePaths =
    listOf("file" to "datastore/settings.preferences_pb", "root" to "app_webview/")

  private fun excludes(section: Element): Set<Pair<String, String>> {
    val nodes = section.getElementsByTagName("exclude")
    return (0 until nodes.length)
      .map { nodes.item(it) as Element }
      .map { it.getAttribute("domain") to it.getAttribute("path") }
      .toSet()
  }

  private fun parse(name: String) =
    DocumentBuilderFactory.newInstance()
      .newDocumentBuilder()
      .parse(File("src/main/res/xml/$name"))
      .documentElement

  @Test
  fun fullBackupRules_excludeCredentials() {
    val excluded = excludes(parse("backup_rules.xml"))
    sensitivePaths.forEach { assertTrue("backup_rules.xml must exclude $it", it in excluded) }
  }

  @Test
  fun dataExtractionRules_excludeCredentials_fromCloudBackupAndDeviceTransfer() {
    val root = parse("data_extraction_rules.xml")
    listOf("cloud-backup", "device-transfer").forEach { sectionName ->
      val section = root.getElementsByTagName(sectionName).item(0) as Element
      val excluded = excludes(section)
      sensitivePaths.forEach {
        assertTrue("$sectionName must exclude $it", it in excluded)
      }
    }
  }

  @Test
  fun manifest_pointsAtTheBackupRules() {
    val manifest = File("src/main/AndroidManifest.xml").readText()
    assertTrue(manifest.contains("android:fullBackupContent=\"@xml/backup_rules\""))
    assertTrue(manifest.contains("android:dataExtractionRules=\"@xml/data_extraction_rules\""))
  }

  /**
   * No log call may interpolate a user credential, not even a prefix of it. A log statement is a
   * Timber/Log/println/log( call; its arguments may span a few lines.
   */
  @Test
  fun logStatements_neverInterpolateCredentials() {
    val logCall = Regex("""(Timber(\.tag\([^)]*\))?\.[dviwe]|Log\.[dviwe]|println|\blog)\(""")
    val credential =
      Regex(
        """\$\{?[\w.?!]*(cookie|Cookie|visitorData|VisitorData|dataSyncId|DataSyncId|spDc|SpDc|apiKey|ApiKey|accessToken|AccessToken|refreshToken|RefreshToken|sessionToken|SessionToken)\b|\$\{token\.take"""
      )
    val offenders = mutableListOf<String>()
    File("src/main/kotlin").walkTopDown().filter { it.extension == "kt" }.forEach { file ->
      val lines = file.readLines()
      lines.forEachIndexed { index, line ->
        if (logCall.containsMatchIn(line)) {
          val statement = lines.subList(index, minOf(index + 4, lines.size)).joinToString(" ")
          if (credential.containsMatchIn(statement)) offenders += "${file.path}:${index + 1}"
        }
      }
    }
    assertTrue("Credential values reach the logs at: $offenders", offenders.isEmpty())
  }
}
