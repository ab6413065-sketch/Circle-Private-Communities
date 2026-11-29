package com.example

import com.example.core.AppUpdateManager
import com.example.core.UpdateSource
import com.example.data.model.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class AppUpdateManagerTest {

    @Test
    fun parseApkJson_detectsV110Build2_fromInstalledV100Build1() {
        val rawJson = """
            {
              "versionCode": 2,
              "versionName": "1.1.0",
              "downloadUrl": "https://github.com/ab6413065-sketch/Circle-Private-Communities/releases/download/v1.1.0/app-debug.apk",
              "releaseNotes": "Double-tap to like\nAI Assistant"
            }
        """.trimIndent()

        val meta = AppUpdateManager.parseApkJson(rawJson)
        assertEquals(2L, meta.versionCode)
        assertEquals("1.1.0", meta.versionName)
        assertTrue(AppUpdateManager.isDirectDownloadableUrl(meta.downloadUrl))

        val update = AppUpdateManager.evaluateMetadata(
            metadata = meta,
            installedVersionCode = 1,
            installedVersionName = "1.0.0"
        )
        assertNotNull(update)
        assertEquals(2L, update!!.latestVersionCode)
        assertEquals("1.1.0", update.latestVersionName)
        assertTrue(update.isDirectApkLink)
        assertEquals(UpdateSource.GITHUB_APK_JSON, update.source)

        // Same installed version (v1.1.0 / Build #2) should report up-to-date
        val upToDate = AppUpdateManager.evaluateMetadata(
            metadata = meta,
            installedVersionCode = 2,
            installedVersionName = "1.1.0"
        )
        assertNull(upToDate)
    }

    @Test
    fun parseApkJson_supportsAlternativeFieldNamesAndStringVersionCode() {
        val rawJson = """
            {
              "latestVersionCode": "3",
              "version": "v1.2.0",
              "apkUrl": "https://github.com/ab6413065-sketch/Circle-Private-Communities/releases/download/v1.2.0/app-debug.zip",
              "changelog": ["Feature A", "Fix B"],
              "mandatory": true
            }
        """.trimIndent()

        val meta = AppUpdateManager.parseApkJson(rawJson)
        assertEquals(3L, meta.versionCode)
        assertEquals("1.2.0", meta.versionName)
        assertTrue(meta.isMandatory)
        assertTrue(AppUpdateManager.isZipUrl(meta.downloadUrl))
        assertTrue(AppUpdateManager.isDirectDownloadableUrl(meta.downloadUrl))
        assertEquals("Feature A\nFix B", meta.releaseNotes)
    }

    @Test
    fun parseGitHubReleaseJson_prefersApkOverZip_andFallsBackToZip() {
        val withApkAndZip = """
            {
              "tag_name": "v1.1.0",
              "name": "Circle v1.1.0 (Build #2)",
              "body": "New features",
              "html_url": "https://github.com/ab6413065-sketch/Circle-Private-Communities/releases/tag/v1.1.0",
              "assets": [
                {
                  "name": "app-debug.zip",
                  "browser_download_url": "https://github.com/ab6413065-sketch/Circle-Private-Communities/releases/download/v1.1.0/app-debug.zip"
                },
                {
                  "name": "circle-v1.1.0-release.apk",
                  "browser_download_url": "https://github.com/ab6413065-sketch/Circle-Private-Communities/releases/download/v1.1.0/circle-v1.1.0-release.apk"
                }
              ]
            }
        """.trimIndent()

        val meta1 = AppUpdateManager.parseGitHubReleaseJson(withApkAndZip)
        assertEquals(2L, meta1.versionCode)
        assertEquals("1.1.0", meta1.versionName)
        assertTrue(meta1.downloadUrl.endsWith("circle-v1.1.0-release.apk"))

        val withZipOnly = """
            {
              "tag_name": "v1.1.0",
              "name": "v1.1.0",
              "body": "GitHub Actions artifact upload",
              "html_url": "https://github.com/ab6413065-sketch/Circle-Private-Communities/releases/tag/v1.1.0",
              "assets": [
                {
                  "name": "app-debug.zip",
                  "browser_download_url": "https://github.com/ab6413065-sketch/Circle-Private-Communities/releases/download/v1.1.0/app-debug.zip"
                }
              ]
            }
        """.trimIndent()

        val meta2 = AppUpdateManager.parseGitHubReleaseJson(withZipOnly)
        assertTrue(meta2.downloadUrl.endsWith("app-debug.zip"))
        val update = AppUpdateManager.evaluateMetadata(meta2, installedVersionCode = 1, installedVersionName = "1.0.0")
        assertNotNull(update)
        assertEquals(2L, update!!.latestVersionCode)
    }

    @Test
    fun prepareInstallableApk_validatesDirectApk_andExtractsApkFromZip_andRejectsInvalidFiles() {
        val tempDir = Files.createTempDirectory("circle_update_test").toFile()
        try {
            // 1. Direct valid synthetic APK (ZIP containing AndroidManifest.xml + payload)
            val directApk = File(tempDir, "direct.tmp")
            writeSyntheticApk(directApk)
            val outDirect = File(tempDir, "out_direct.apk")
            val directRes = AppUpdateManager.prepareInstallableApk(directApk, outDirect, minBytes = 64L)
            assertTrue(directRes.isSuccess)
            assertTrue(AppUpdateManager.isValidApkArchive(outDirect))

            // 2. ZIP wrapping an inner app-debug.apk (GitHub Actions upload-artifact format)
            val innerApk = File(tempDir, "inner.apk")
            writeSyntheticApk(innerApk)
            val wrappedZip = File(tempDir, "app-debug.zip")
            ZipOutputStream(FileOutputStream(wrappedZip)).use { zos ->
                zos.putNextEntry(ZipEntry("app-debug.apk"))
                zos.write(innerApk.readBytes())
                zos.closeEntry()
            }
            val outExtracted = File(tempDir, "out_extracted.apk")
            val zipRes = AppUpdateManager.prepareInstallableApk(wrappedZip, outExtracted, minBytes = 64L)
            assertTrue("Expected ZIP-wrapped APK to extract cleanly", zipRes.isSuccess)
            assertTrue(AppUpdateManager.isValidApkArchive(outExtracted))

            // 3. HTML error page must be rejected
            val htmlFile = File(tempDir, "not_an_apk.tmp").apply {
                writeText("<html><body>404 Not Found</body></html>".repeat(10))
            }
            val htmlRes = AppUpdateManager.prepareInstallableApk(htmlFile, File(tempDir, "out_html.apk"), minBytes = 64L)
            assertFalse(htmlRes.isSuccess)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun evaluateBestUpdate_mergesFirestoreAndGitHub_pickingHighestRelease() {
        val staleFirestore = AppSettings(
            latestVersionCode = 1L,
            latestVersionName = "1.0.0",
            updateDownloadUrl = ""
        )
        val freshGitHub = AppUpdateManager.parseApkJson(
            """{"versionCode":2,"versionName":"1.1.0","downloadUrl":"https://github.com/ab6413065-sketch/Circle-Private-Communities/releases/download/v1.1.0/app-debug.apk"}"""
        )

        val chosen = AppUpdateManager.evaluateBestUpdate(
            firestoreSettings = staleFirestore,
            githubMetadata = freshGitHub,
            installedVersionCode = 1,
            installedVersionName = "1.0.0"
        )
        assertNotNull(chosen)
        assertEquals(2L, chosen!!.latestVersionCode)
        assertEquals(UpdateSource.GITHUB_APK_JSON, chosen.source)
    }

    private fun writeSyntheticApk(file: File) {
        ZipOutputStream(FileOutputStream(file)).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write(ByteArray(256) { 0x42 })
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("classes.dex"))
            zos.write(ByteArray(256) { 0x24 })
            zos.closeEntry()
        }
    }
}
