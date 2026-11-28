package com.mizan.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun `isNewerVersion compares semantic version numbers accurately`() {
        assertTrue(AppUpdateChecker.isNewerVersion("1.5.0", "1.4.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("v2.0.0", "1.9.9"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.4.1", "1.4.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.4.0", "1.4.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.3.9", "1.4.0"))
    }

    @Test
    fun `parseReleaseJson extracts tag notes and APK asset URL`() {
        val sampleJson = """
            {
              "tag_name": "v1.5.0",
              "name": "Mizan v1.5.0",
              "body": "- Yeni ozellikler\n- Hata duzeltmeleri",
              "assets": [
                {
                  "name": "notes.txt",
                  "size": 120,
                  "browser_download_url": "https://github.com/kadircanak-collab/Mizan/releases/download/v1.5.0/notes.txt"
                },
                {
                  "name": "Mizan-Honor400-v1.5.0.apk",
                  "size": 14900000,
                  "browser_download_url": "https://github.com/kadircanak-collab/Mizan/releases/download/v1.5.0/Mizan-Honor400-v1.5.0.apk"
                }
              ]
            }
        """.trimIndent()

        val release = AppUpdateChecker.parseReleaseJson(sampleJson)
        assertNotNull(release)
        assertEquals("1.5.0", release!!.versionName)
        assertEquals("v1.5.0", release.tagName)
        assertEquals("Mizan-Honor400-v1.5.0.apk", release.apkFileName)
        assertEquals(14900000L, release.apkSizeBytes)
        assertTrue(release.apkDownloadUrl.endsWith(".apk"))
    }
}
