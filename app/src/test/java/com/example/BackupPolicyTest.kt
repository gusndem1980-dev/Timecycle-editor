package com.example

import android.content.pm.ApplicationInfo
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupPolicyTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun automaticBackup_isDisabledInApplicationManifest() {
        val appInfo = context.packageManager.getApplicationInfo(context.packageName, 0)
        assertFalse(
            "Private editor data must not be included in Android Auto Backup",
            appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0,
        )
    }

    @Test
    fun legacyBackupRules_excludeAllAppDataDomains() {
        val excluded = readExcludedDomains(R.xml.backup_rules)
        val expected = setOf(
            "root",
            "file",
            "database",
            "sharedpref",
            "external",
            "device_root",
            "device_file",
            "device_database",
            "device_sharedpref",
        )
        assertTrue("Missing exclusions: ${expected - excluded}", excluded.containsAll(expected))
    }

    @Test
    fun modernExtractionRules_excludeCloudBackupAndDeviceTransfer() {
        val excluded = readExtractionExclusions(R.xml.data_extraction_rules)
        val commonDomains = setOf("root", "file", "database", "sharedpref", "external")
        val allDomains = commonDomains + setOf(
            "device_root",
            "device_file",
            "device_database",
            "device_sharedpref",
        )

        assertTrue(
            "Cloud backup exclusions incomplete: ${allDomains - excluded["cloud-backup"].orEmpty()}",
            excluded["cloud-backup"].orEmpty().containsAll(allDomains),
        )
        assertTrue(
            "Device transfer exclusions incomplete: ${allDomains - excluded["device-transfer"].orEmpty()}",
            excluded["device-transfer"].orEmpty().containsAll(allDomains),
        )
    }

    private fun readExcludedDomains(resourceId: Int): Set<String> {
        val result = mutableSetOf<String>()
        context.resources.getXml(resourceId).use { parser ->
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                if (parser.eventType == XmlPullParser.START_TAG && parser.name == "exclude") {
                    parser.getAttributeValue(null, "domain")?.let(result::add)
                }
                parser.next()
            }
        }
        return result
    }

    private fun readExtractionExclusions(resourceId: Int): Map<String, Set<String>> {
        val result = linkedMapOf<String, MutableSet<String>>()
        var section: String? = null
        context.resources.getXml(resourceId).use { parser ->
            while (parser.eventType != XmlPullParser.END_DOCUMENT) {
                when (parser.eventType) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name == "cloud-backup" || parser.name == "device-transfer") {
                            section = parser.name
                        } else if (parser.name == "exclude") {
                            val domain = parser.getAttributeValue(null, "domain")
                            if (domain != null && section != null) {
                                result.getOrPut(section!!) { mutableSetOf() }.add(domain)
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "cloud-backup" || parser.name == "device-transfer") {
                            section = null
                        }
                    }
                }
                parser.next()
            }
        }
        return result
    }
}
