package com.example.core.util

import android.net.Uri
import com.google.firebase.auth.ActionCodeSettings

enum class AuthActionMode(val wireValue: String) {
    RESET_PASSWORD("resetPassword"),
    VERIFY_EMAIL("verifyEmail"),
    VERIFY_AND_CHANGE_EMAIL("verifyAndChangeEmail"),
    RECOVER_EMAIL("recoverEmail");

    companion object {
        fun fromWireValue(raw: String?): AuthActionMode? {
            if (raw.isNullOrBlank()) return null
            return entries.firstOrNull { it.wireValue.equals(raw.trim(), ignoreCase = true) }
        }
    }
}

data class AuthActionPayload(
    val mode: AuthActionMode,
    val oobCode: String,
    val lang: String = "tr",
    val continueUrl: String = ""
)

object AuthActionLinkUtils {
    const val APP_BRAND_NAME = "İmaChat"
    const val FIREBASE_AUTH_DOMAIN = "gen-lang-client-0491992153.firebaseapp.com"
    const val FIREBASE_WEB_DOMAIN = "gen-lang-client-0491992153.web.app"
    const val ACTION_URL = "https://$FIREBASE_AUTH_DOMAIN/__/auth/action"
    const val CUSTOM_ACTION_HOST = "imachat.app"
    const val CUSTOM_SCHEME_ACTION_URL = "imachat://auth/action"

    fun buildActionCodeSettings(packageName: String): ActionCodeSettings {
        return ActionCodeSettings.newBuilder()
            .setUrl(ACTION_URL)
            .setHandleCodeInApp(true)
            .setAndroidPackageName(
                packageName,
                false,
                null
            )
            .build()
    }

    fun extractPayload(rawUrl: String?): AuthActionPayload? {
        if (rawUrl.isNullOrBlank()) return null
        return extractFromUri(Uri.parse(rawUrl.trim()), depth = 0)
    }

    private fun extractFromUri(uri: Uri, depth: Int): AuthActionPayload? {
        if (depth > 3) return null
        val modeRaw = uri.getQueryParameter("mode")
        val oobCode = uri.getQueryParameter("oobCode")?.trim().orEmpty()
        val parsedMode = AuthActionMode.fromWireValue(modeRaw)
        if (parsedMode != null && oobCode.isNotEmpty()) {
            return AuthActionPayload(
                mode = parsedMode,
                oobCode = oobCode,
                lang = uri.getQueryParameter("lang")?.takeIf { it.isNotBlank() } ?: "tr",
                continueUrl = uri.getQueryParameter("continueUrl").orEmpty()
            )
        }

        // Firebase Hosting App Links can wrap the real action URL inside a "link" or "continueUrl" query parameter.
        val nestedCandidates = listOfNotNull(
            uri.getQueryParameter("link"),
            uri.getQueryParameter("deep_link_id"),
            uri.getQueryParameter("continueUrl")
        )
        for (nested in nestedCandidates) {
            if (nested.isNotBlank() && nested != uri.toString()) {
                val found = extractFromUri(Uri.parse(nested), depth + 1)
                if (found != null) return found
            }
        }
        return null
    }
}
