package mx.tec.a01739511.aprendizajevial.core.integration

import android.content.pm.ApplicationInfo
import android.content.res.XmlResourceParser
import androidx.test.platform.app.InstrumentationRegistry
import mx.tec.a01739511.aprendizajevial.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.xmlpull.v1.XmlPullParser

class AndroidBackupContractTest {
    @Test
    fun installedApplicationDoesNotParticipateInAndroidBackup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val applicationInfo = context.packageManager.getApplicationInfo(context.packageName, 0)

        assertFalse(
            "The installed Android application still allows backup or restore.",
            applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0
        )
    }

    @Test
    fun legacyBackupRulesExcludeEveryAppStorageDomain() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val exclusions = readExclusions(context.resources.getXml(R.xml.backup_rules))

        assertEquals(
            mapOf("legacy" to expectedStorageDomains),
            exclusions
        )
    }

    @Test
    fun modernCloudAndDeviceTransferRulesExcludeEveryAppStorageDomain() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val exclusions = readExclusions(context.resources.getXml(R.xml.data_extraction_rules))

        assertEquals(
            mapOf(
                "cloud-backup" to expectedStorageDomains,
                "device-transfer" to expectedStorageDomains
            ),
            exclusions
        )
    }

    private fun readExclusions(parser: XmlResourceParser): Map<String, Set<String>> {
        val exclusions = mutableMapOf<String, MutableSet<String>>()
        var mode: String? = null

        try {
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                when (parser.eventType) {
                    XmlPullParser.START_TAG -> when (parser.name) {
                        "cloud-backup", "device-transfer" -> mode = parser.name
                        "exclude" -> {
                            val domain = parser.getAttributeValue(null, "domain")
                            val path = parser.getAttributeValue(null, "path")
                            val storagePath = "$domain:$path"
                            exclusions.getOrPut(mode ?: "legacy") { mutableSetOf() }
                                .add(storagePath)
                        }
                        "include" -> throw AssertionError(
                            "Backup rules must not include app data."
                        )
                    }

                    XmlPullParser.END_TAG -> if (parser.name == mode) mode = null
                }
            }
        } finally {
            parser.close()
        }

        return exclusions.mapValues { (_, storagePaths) -> storagePaths.toSet() }
    }

    private companion object {
        val expectedStorageDomains = setOf(
            "root:.",
            "file:.",
            "database:.",
            "sharedpref:.",
            "external:.",
            "device_root:.",
            "device_file:.",
            "device_database:.",
            "device_sharedpref:."
        )
    }
}
