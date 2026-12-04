package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RemoteConfigAndReporterTest {

    @Test
    fun parseUpdate_doesNotShowAlertWhenInstalledVersionMatchesRemote() {
        val json = """
            {
              "update_available": false,
              "force_update": false,
              "version_code": 2,
              "version_name": "2.0",
              "title": "New Update Available",
              "message": "Already installed version",
              "download_url": "https://salam864.shop/Salam_Caller/SalamCaller.apk"
            }
        """.trimIndent()

        val cfg = IPDialRemoteConfigManager.parseUpdate(json, 2, "2.0")
        assertFalse("Same version 2.0 (code 2) must NOT trigger update banner/dialog", cfg.updateAvailable)
        assertEquals(2, cfg.latestVersionCode)
        assertEquals("2.0", cfg.latestVersionName)
    }

    @Test
    fun parseUpdate_doesNotShowAlertWhenInstalledVersionIsNewer() {
        val json = """
            {
              "update_available": true,
              "version_code": 2,
              "version_name": "2.0",
              "download_url": "https://salam864.shop/Salam_Caller/SalamCaller.apk"
            }
        """.trimIndent()

        val cfg = IPDialRemoteConfigManager.parseUpdate(json, 3, "3.0")
        assertFalse("Newer installed version 3.0 must NOT trigger older v2.0 alert", cfg.updateAvailable)
    }

    @Test
    fun parseUpdate_triggersOnlyWhenRemoteVersionIsActuallyNewer() {
        val newerCodeJson = """
            {
              "update_available": true,
              "version_code": 3,
              "version_name": "3.0",
              "download_url": "https://salam864.shop/Salam_Caller/SalamCaller_v3.apk"
            }
        """.trimIndent()

        val cfgNewCode = IPDialRemoteConfigManager.parseUpdate(newerCodeJson, 2, "2.0")
        assertTrue("Higher versionCode 3 > 2 must trigger update", cfgNewCode.updateAvailable)

        val newerNameSameCodeJson = """
            {
              "update_available": true,
              "version_code": 2,
              "version_name": "2.1",
              "download_url": "https://salam864.shop/Salam_Caller/SalamCaller_v2.1.apk"
            }
        """.trimIndent()

        val cfgNewName = IPDialRemoteConfigManager.parseUpdate(newerNameSameCodeJson, 2, "2.0")
        assertTrue("Same versionCode 2 with higher versionName 2.1 > 2.0 must trigger update", cfgNewName.updateAvailable)
    }

    @Test
    fun parseMaintenance_extractsFeatureControlsAndDynamicItems() {
        val json = """
            {
              "maintenance": false,
              "feature_controls": {
                "sim_slot_names": {
                  "enabled": false,
                  "maintenance": false,
                  "title": "Hidden SIM",
                  "subtitle": "",
                  "maintenance_msg": ""
                },
                "balance_transfer": {
                  "enabled": true,
                  "maintenance": true,
                  "title": "Transfer Credit",
                  "subtitle": "Upgrading",
                  "maintenance_msg": "Under upgrade for 10 mins"
                }
              },
              "dynamic_items": [
                {
                  "id": 7,
                  "title": "Help Desk",
                  "subtitle": "24/7 Support",
                  "icon_name": "support",
                  "color_hex": "#0B57D0",
                  "action_type": "open_url",
                  "action_value": "https://salam864.shop",
                  "maintenance_msg": "",
                  "is_enabled": 1,
                  "in_maintenance": 0
                }
              ]
            }
        """.trimIndent()

        val maint = IPDialRemoteConfigManager.parseMaintenance(json)
        assertFalse(maint.enabled)
        assertNotNull(maint.featureControls)
        assertFalse(maint.featureControls.getJSONObject("sim_slot_names").getBoolean("enabled"))
        assertTrue(maint.featureControls.getJSONObject("balance_transfer").getBoolean("maintenance"))
        assertEquals("Transfer Credit", maint.featureControls.getJSONObject("balance_transfer").getString("title"))
        assertEquals(1, maint.dynamicItems.length())
        assertEquals("Help Desk", maint.dynamicItems.getJSONObject(0).getString("title"))
    }

    @Test
    fun parseMaintenance_extractsLiveSipApiStatusAndKey() {
        val json = """
            {
              "maintenance": false,
              "sip_api_enabled": false,
              "sip_api_app_key": "sc_live_key_99",
              "balance_api_template": "https://salam864.shop/sip_api/api.php?domain:{domain}:user:{user}:port:{port}:pass:{pass}:key:sc_live_key_99"
            }
        """.trimIndent()

        val maint = IPDialRemoteConfigManager.parseMaintenance(json)
        assertFalse(maint.sipApiEnabled)
        assertEquals("sc_live_key_99", maint.sipApiAppKey)
        assertTrue(maint.balanceApiTemplate.contains("sc_live_key_99"))

        val appended = IPDialBalanceManager.applyConfiguredApiKeyIfNeeded(
            "https://salam864.shop/sip_api/api.php?domain:sip.example.com:user:1001:port:5060:pass:secret",
            "sc_live_key_99"
        )
        assertTrue(appended.endsWith(":key:sc_live_key_99"))
    }

    @Test
    fun telegramReporter_escapeHtmlAndLocalSerialIncrementCleanly() {
        assertEquals("A &amp; B &lt;tag&gt;", IPDialTelegramReporter.escapeHtml("A & B <tag>"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val s1 = IPDialToolsStore.nextLocalReportSerial(context)
        val s2 = IPDialToolsStore.nextLocalReportSerial(context)
        assertEquals(s1 + 1, s2)
    }
}
