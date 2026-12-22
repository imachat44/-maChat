package com.example.features.chat

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.core.net.toUri

data class ChatTextLinkMatch(
    val start: Int,
    val endExclusive: Int,
    val displayText: String,
    val normalizedUrl: String
)

object ChatLinkUtils {
    private val URL_REGEX = Regex(
        """(?i)\b(?:https?://|www\.)[^\s<>"]+"""
    )
    private const val TRAILING_PUNCTUATION = ".,!?;:)]}'\""

    fun findLinks(text: String): List<ChatTextLinkMatch> {
        if (text.isBlank()) return emptyList()
        return URL_REGEX.findAll(text).mapNotNull { match ->
            var end = match.range.last + 1
            while (end > match.range.first && text[end - 1] in TRAILING_PUNCTUATION) {
                end--
            }
            if (end <= match.range.first) return@mapNotNull null
            val display = text.substring(match.range.first, end)
            val normalized = normalizeWebUrl(display) ?: return@mapNotNull null
            ChatTextLinkMatch(
                start = match.range.first,
                endExclusive = end,
                displayText = display,
                normalizedUrl = normalized
            )
        }.toList()
    }

    fun normalizeWebUrl(raw: String): String? {
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        val candidate = when {
            clean.startsWith("https://", ignoreCase = true) -> clean
            clean.startsWith("http://", ignoreCase = true) -> clean
            clean.startsWith("www.", ignoreCase = true) -> "https://$clean"
            else -> return null
        }
        val scheme = candidate.substringBefore("://").lowercase()
        if (scheme != "http" && scheme != "https") return null
        val hostPart = candidate.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
        if (hostPart.isBlank() || !hostPart.contains('.')) return null
        return candidate
    }

    fun buildLinkedMessageText(
        text: String,
        linkColor: Color,
        clickable: Boolean,
        onOpenUrl: (String) -> Unit
    ): AnnotatedString {
        val matches = findLinks(text)
        if (matches.isEmpty()) return AnnotatedString(text)
        val style = SpanStyle(
            color = linkColor,
            fontWeight = FontWeight.Medium,
            textDecoration = TextDecoration.Underline
        )
        return buildAnnotatedString {
            append(text)
            matches.forEach { match ->
                if (clickable) {
                    addLink(
                        clickable = LinkAnnotation.Clickable(
                            tag = "url",
                            styles = TextLinkStyles(style = style),
                            linkInteractionListener = { onOpenUrl(match.normalizedUrl) }
                        ),
                        start = match.start,
                        end = match.endExclusive
                    )
                } else {
                    addStyle(
                        style = style,
                        start = match.start,
                        end = match.endExclusive
                    )
                }
            }
        }
    }

    fun openUrlInBrowser(context: Context, rawUrl: String) {
        val safeUrl = normalizeWebUrl(rawUrl)
        if (safeUrl == null) {
            Toast.makeText(context, "Bağlantı açılamadı.", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, safeUrl.toUri()).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Bağlantı açılabilecek bir tarayıcı bulunamadı.", Toast.LENGTH_SHORT).show()
        }
    }
}
