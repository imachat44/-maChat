package com.example

import com.example.features.update.AppUpdateInfo
import com.example.features.update.AppUpdateManifestParser
import com.example.features.update.AppUpdateRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.MessageDigest

class AppUpdateLogicTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val validSha = "a".repeat(64)

    @Test
    fun `isUpdateAvailable accepts strictly newer version with GitHub Releases https url and valid sha256`() {
        val remote = AppUpdateInfo(
            versionCode = 2,
            versionName = "1.1",
            apkUrl = "https://github.com/imachat-org/imachat/releases/download/v1.1-2/imachat-v1.1-2.apk",
            releaseNotes = "Hata düzeltmeleri",
            forceUpdate = false,
            sha256 = validSha
        )
        assertTrue(AppUpdateManifestParser.isUpdateAvailable(remote, currentVersionCode = 1))
    }

    @Test
    fun `isUpdateAvailable rejects equal or older versionCode`() {
        val remote = AppUpdateInfo(
            versionCode = 3,
            versionName = "1.2",
            apkUrl = "https://github.com/imachat-org/imachat/releases/download/v1.2-3/imachat-v1.2-3.apk",
            releaseNotes = "Yeni sürüm",
            forceUpdate = true,
            sha256 = validSha
        )
        assertFalse(AppUpdateManifestParser.isUpdateAvailable(remote, currentVersionCode = 3))
        assertFalse(AppUpdateManifestParser.isUpdateAvailable(remote, currentVersionCode = 4))
    }

    @Test
    fun `isUpdateAvailable rejects insecure http url, placeholder url, or invalid sha256`() {
        val insecureRemote = AppUpdateInfo(
            versionCode = 5,
            versionName = "1.5",
            apkUrl = "http://github.com/imachat-org/imachat/releases/download/v1.5-5/app.apk",
            releaseNotes = "Test",
            forceUpdate = false,
            sha256 = validSha
        )
        assertFalse(AppUpdateManifestParser.isUpdateAvailable(insecureRemote, currentVersionCode = 1))

        val badHashRemote = insecureRemote.copy(
            apkUrl = "https://github.com/imachat-org/imachat/releases/download/v1.5-5/app.apk",
            sha256 = "not-a-valid-sha256"
        )
        assertFalse(AppUpdateManifestParser.isUpdateAvailable(badHashRemote, currentVersionCode = 1))

        assertFalse(
            AppUpdateManifestParser.isHttpsUrl(
                "https://<GITHUB_KULLANICI_ADI>.github.io/<REPO_ADI>/updates/version.json"
            )
        )
        assertTrue(
            AppUpdateManifestParser.isHttpsUrl(
                "https://imachat-org.github.io/imachat/updates/version.json"
            )
        )
    }

    @Test
    fun `computeFileSha256 matches MessageDigest output`() {
        val file = tempFolder.newFile("sample-release.apk")
        val payload = "imachat-apk-payload-test-12345".toByteArray(Charsets.UTF_8)
        file.writeBytes(payload)

        val expected = MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }

        val actual = AppUpdateRepository.computeFileSha256(file)
        assertEquals(expected, actual)
        assertTrue(AppUpdateManifestParser.isValidSha256(actual))
    }

    @Test
    fun `parseFirestoreMap and isActionableUpdate support browser fallback when direct apk sha is absent`() {
        val parsed = AppUpdateManifestParser.parseFirestoreMap(
            mapOf(
                "versionCode" to 3L,
                "versionName" to "1.2",
                "apkUrl" to "",
                "downloadPageUrl" to "https://github.com/imachat-org/imachat/releases/latest",
                "releaseNotes" to "Yeni özellikler",
                "forceUpdate" to false,
                "sha256" to ""
            )
        )
        assertTrue(parsed != null)
        assertEquals(3, parsed!!.versionCode)
        assertFalse(AppUpdateManifestParser.canDirectDownloadApk(parsed))
        assertFalse(AppUpdateManifestParser.isUpdateAvailable(parsed, currentVersionCode = 2))
        assertTrue(AppUpdateManifestParser.isActionableUpdate(parsed, currentVersionCode = 2))
        assertFalse(AppUpdateManifestParser.isActionableUpdate(parsed, currentVersionCode = 3))
    }
}
