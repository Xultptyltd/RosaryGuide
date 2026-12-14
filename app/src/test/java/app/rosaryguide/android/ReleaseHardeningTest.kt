package app.rosaryguide.android

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** Guards the release hardening in the manifest, backup rules, network config and R8 rules. */
class ReleaseHardeningTest {
    private val android = "http://schemas.android.com/apk/res/android"

    private fun xml(path: String): Element =
        DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
            .newDocumentBuilder().parse(File(path)).documentElement

    private val application: Element
        get() = xml("src/main/AndroidManifest.xml").getElementsByTagName("application").item(0) as Element

    @Test
    fun manifestTurnsOffBackupAndCleartextAndPointsAtTheRules() {
        val app = application
        assertEquals("false", app.getAttributeNS(android, "allowBackup"))
        assertEquals("false", app.getAttributeNS(android, "usesCleartextTraffic"))
        assertEquals("@xml/data_extraction_rules", app.getAttributeNS(android, "dataExtractionRules"))
        assertEquals("@xml/backup_rules", app.getAttributeNS(android, "fullBackupContent"))
        assertEquals("@xml/network_security_config", app.getAttributeNS(android, "networkSecurityConfig"))
    }

    @Test
    fun backupAndDeviceTransferExcludeEveryDomain() {
        val domains = setOf("root", "file", "database", "sharedpref", "external")
        val rules = xml("src/main/res/xml/data_extraction_rules.xml")
        for (section in listOf("cloud-backup", "device-transfer")) {
            val node = rules.getElementsByTagName(section).item(0) as Element
            val excludes = node.getElementsByTagName("exclude")
            val excluded = (0 until excludes.length).map { (excludes.item(it) as Element).getAttribute("domain") }.toSet()
            assertEquals(section, domains, excluded)
            assertEquals(section, 0, node.getElementsByTagName("include").length)
        }
        val legacy = xml("src/main/res/xml/backup_rules.xml")
        val excludes = legacy.getElementsByTagName("exclude")
        assertEquals(domains, (0 until excludes.length).map { (excludes.item(it) as Element).getAttribute("domain") }.toSet())
    }

    @Test
    fun cleartextIsRefusedEverywhere() {
        val config = xml("src/main/res/xml/network_security_config.xml")
        val base = config.getElementsByTagName("base-config").item(0) as Element
        assertEquals("false", base.getAttribute("cleartextTrafficPermitted"))
        assertEquals(0, config.getElementsByTagName("domain-config").length)
        assertEquals(0, config.getElementsByTagName("debug-overrides").length)
    }

    @Test
    fun releaseStripsLogCalls() {
        val rules = File("proguard-rules.pro").readText()
        assertTrue(rules.contains("-assumenosideeffects class android.util.Log"))
        listOf("v", "d", "i", "w").forEach { assertTrue(it, rules.contains("public static int $it(...);")) }
    }
}
