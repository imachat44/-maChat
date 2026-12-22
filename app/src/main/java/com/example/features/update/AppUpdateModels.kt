package com.example.features.update

import org.json.JSONObject
import java.io.File

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String,
    val forceUpdate: Boolean,
    val sha256: String,
    val downloadPageUrl: String = ""
)

sealed interface AppUpdateCheckResult {
    data class UpToDate(val remote: AppUpdateInfo?) : AppUpdateCheckResult
    data class UpdateAvailable(val update: AppUpdateInfo) : AppUpdateCheckResult
}

sealed interface ApkDownloadProgress {
    data class Progress(
        val progressPercent: Int?,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : ApkDownloadProgress

    data class Completed(val apkFile: File) : ApkDownloadProgress
}

object AppUpdateManifestParser {
    private val sha256Regex = Regex("^[0-9a-f]{64}$")

    fun parse(jsonString: String): AppUpdateInfo {
        val json = JSONObject(jsonString.trim())
        val versionCode = json.optInt("versionCode", -1)
        val versionName = json.optString("versionName", "").trim()
        val apkUrl = json.optString("apkUrl", "").trim()
        val releaseNotes = json.optString("releaseNotes", "").trim()
        val forceUpdate = json.optBoolean("forceUpdate", false)
        val sha256 = json.optString("sha256", "").trim().lowercase()
        val downloadPageUrl = json.optString("downloadPageUrl", "").trim()

        if (versionCode <= 0) {
            throw IllegalArgumentException("Geçersiz versionCode değeri.")
        }
        if (versionName.isEmpty()) {
            throw IllegalArgumentException("Geçersiz versionName değeri.")
        }

        return AppUpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = apkUrl,
            releaseNotes = releaseNotes,
            forceUpdate = forceUpdate,
            sha256 = sha256,
            downloadPageUrl = downloadPageUrl
        )
    }

    fun parseFirestoreMap(data: Map<String, Any?>): AppUpdateInfo? {
        val versionCode = (data["versionCode"] as? Number)?.toInt() ?: return null
        val versionName = (data["versionName"] as? String)?.trim().orEmpty()
        if (versionCode <= 0 || versionName.isEmpty()) return null
        return AppUpdateInfo(
            versionCode = versionCode,
            versionName = versionName,
            apkUrl = (data["apkUrl"] as? String)?.trim().orEmpty(),
            releaseNotes = (data["releaseNotes"] as? String)?.trim().orEmpty(),
            forceUpdate = data["forceUpdate"] as? Boolean ?: false,
            sha256 = (data["sha256"] as? String)?.trim()?.lowercase().orEmpty(),
            downloadPageUrl = (data["downloadPageUrl"] as? String)?.trim().orEmpty()
        )
    }

    fun isHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) &&
            !trimmed.contains('<') &&
            !trimmed.contains('>') &&
            !trimmed.any { it.isWhitespace() }
    }

    fun isValidSha256(sha256: String): Boolean =
        sha256Regex.matches(sha256.trim().lowercase())

    fun canDirectDownloadApk(remote: AppUpdateInfo): Boolean =
        isHttpsUrl(remote.apkUrl) && isValidSha256(remote.sha256)

    fun isUpdateAvailable(remote: AppUpdateInfo, currentVersionCode: Int): Boolean {
        if (remote.versionCode <= currentVersionCode) return false
        if (!isHttpsUrl(remote.apkUrl)) return false
        if (!isValidSha256(remote.sha256)) return false
        return true
    }

    fun isActionableUpdate(remote: AppUpdateInfo, currentVersionCode: Int): Boolean {
        if (remote.versionCode <= currentVersionCode) return false
        return canDirectDownloadApk(remote) || isHttpsUrl(remote.downloadPageUrl)
    }
}
