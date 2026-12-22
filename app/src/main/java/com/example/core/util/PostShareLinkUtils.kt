package com.example.core.util

import com.example.BuildConfig

object PostShareLinkUtils {
    private fun shareBase(): String {
        val configured = BuildConfig.SHARE_WEB_BASE_URL.trim().trimEnd('/')
        if (configured.startsWith("https://") && !configured.contains("<")) return configured
        val manifest = BuildConfig.UPDATE_MANIFEST_URL.trim()
        val marker = "/updates/"
        val idx = manifest.indexOf(marker)
        if (manifest.startsWith("https://") && idx > 0 && !manifest.contains("<")) {
            return manifest.substring(0, idx).trimEnd('/')
        }
        return "https://imachat.app"
    }

    /** Hostname only (e.g. user.github.io or imachat.app) */
    val POST_WEB_HOST: String
        get() = shareBase().removePrefix("https://").removePrefix("http://").substringBefore('/')

    val POST_WEB_PREFIX: String
        get() = shareBase().trimEnd('/') + "/post/"

    const val POST_SCHEME_PREFIX = "imachat://post/"

    private val POST_ID_REGEX = Regex("^[A-Za-z0-9_-]{1,128}$")

    private val URL_EXTRACT_REGEX = Regex(
        pattern = """(?:https?://[^\s/]+(?:/[^\s/]+)*/post/|imachat://post/)([A-Za-z0-9_-]{1,128})(?:[/?#][^\s]*)?""",
        option = RegexOption.IGNORE_CASE
    )

    fun buildPostUrl(postId: String): String {
        val clean = postId.trim()
        return if (clean.isEmpty() || !POST_ID_REGEX.matches(clean)) "" else "$POST_WEB_PREFIX$clean"
    }

    fun buildDeepLinkUrl(postId: String): String {
        val clean = postId.trim()
        return if (clean.isEmpty() || !POST_ID_REGEX.matches(clean)) "" else "$POST_SCHEME_PREFIX$clean"
    }

    fun extractPostId(rawInput: String?): String? {
        val trimmed = rawInput?.trim()?.trimEnd('.', ',', '!', '?', ';', ')').orEmpty()
        if (trimmed.isEmpty()) return null
        URL_EXTRACT_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { matched ->
            if (POST_ID_REGEX.matches(matched)) return matched
        }
        val pathId = trimmed.substringBefore('?').substringBefore('#').trimEnd('/')
            .substringAfterLast("/post/", missingDelimiterValue = "")
            .substringBefore('/')
        if (pathId.isNotBlank() && POST_ID_REGEX.matches(pathId)) return pathId
        return null
    }

    fun extractPostLinksFromText(text: String?): List<Pair<String, String>> {
        if (text.isNullOrBlank()) return emptyList()
        return URL_EXTRACT_REGEX.findAll(text)
            .mapNotNull { match ->
                val fullUrl = match.value.trimEnd('.', ',', '!', '?', ';', ')')
                val id = match.groupValues.getOrNull(1)?.takeIf { POST_ID_REGEX.matches(it) }
                if (id != null) fullUrl to id else null
            }
            .distinctBy { it.second }
            .toList()
    }
}
