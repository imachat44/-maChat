package com.example

import com.example.core.i18n.AppLanguage
import com.example.core.i18n.stringsForLanguage
import com.example.core.model.ProfilePost
import com.example.core.model.SavedPostItem
import com.example.features.settings.SettingsCategory
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class ProfilePostAndSavedTest {

    @Test
    fun profilePost_defaultsEnableInteractionsAndShowCounts() {
        val post = ProfilePost(
            id = "post_1",
            authorUid = "uid_1",
            title = "Yeni Gönderi",
            description = "Açıklama"
        )

        assertFalse(post.hideLikeCount)
        assertFalse(post.hideCommentCount)
        assertFalse(post.hideShareCount)
        assertTrue(post.allowComments)
        assertTrue(post.allowShare)
        assertEquals(0L, post.likesCount)
        assertEquals(0L, post.commentsCount)
        assertEquals(0L, post.sharesCount)
        assertTrue(post.visibilityPublic)
    }

    @Test
    fun profilePost_ownerControlsOverrideFlagsCorrectly() {
        val post = ProfilePost(
            id = "post_2",
            authorUid = "uid_2",
            title = "Kısıtlı Gönderi",
            likesCount = 12L,
            commentsCount = 5L,
            sharesCount = 3L,
            hideLikeCount = true,
            hideCommentCount = true,
            hideShareCount = true,
            allowComments = false,
            allowShare = false
        )

        assertTrue(post.hideLikeCount)
        assertTrue(post.hideCommentCount)
        assertTrue(post.hideShareCount)
        assertFalse(post.allowComments)
        assertFalse(post.allowShare)
        assertEquals(12L, post.likesCount)
        assertEquals(5L, post.commentsCount)
        assertEquals(3L, post.sharesCount)
    }

    @Test
    fun savedPostItem_preservesFields() {
        val savedAt = Timestamp(Date(1_700_000_000_000L))
        val item = SavedPostItem(
            id = "post_99",
            postId = "post_99",
            authorUid = "author_9",
            authorUsername = "ayse",
            authorDisplayName = "Ayşe Yılmaz",
            authorPhotoUrl = "https://example.com/a.jpg",
            title = "Başlık",
            description = "İçerik metni",
            coverImageUrl = "https://example.com/cover.jpg",
            savedAt = savedAt
        )

        assertEquals("post_99", item.id)
        assertEquals("post_99", item.postId)
        assertEquals("author_9", item.authorUid)
        assertEquals("ayse", item.authorUsername)
        assertEquals("Ayşe Yılmaz", item.authorDisplayName)
        assertEquals("https://example.com/a.jpg", item.authorPhotoUrl)
        assertEquals("Başlık", item.title)
        assertEquals("İçerik metni", item.description)
        assertEquals("https://example.com/cover.jpg", item.coverImageUrl)
        assertEquals(savedAt, item.savedAt)
    }

    @Test
    fun settingsCategory_containsSavedBetweenChatAndSecurityWithLocalizedTitles() {
        val values = SettingsCategory.values().toList()
        assertTrue(SettingsCategory.SAVED in values)
        val chatIdx = values.indexOf(SettingsCategory.CHAT)
        val savedIdx = values.indexOf(SettingsCategory.SAVED)
        val securityIdx = values.indexOf(SettingsCategory.SECURITY)
        assertTrue(chatIdx in 0 until savedIdx)
        assertTrue(savedIdx < securityIdx)

        val trStrings = stringsForLanguage(AppLanguage.TR)
        val enStrings = stringsForLanguage(AppLanguage.EN)
        assertTrue(SettingsCategory.SAVED.localizedTitle(trStrings).isNotBlank())
        assertTrue(SettingsCategory.SAVED.localizedTitle(enStrings).isNotBlank())
    }
}
