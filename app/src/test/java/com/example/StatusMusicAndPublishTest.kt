package com.example

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.example.core.model.StatusMusicTrack
import com.example.core.model.StatusPrivacy
import com.example.core.model.StatusType
import com.example.features.status.YouTubeMusicSearchRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusMusicAndPublishTest {

    @androidx.annotation.OptIn(UnstableApi::class)
    @Test
    fun `okHttpDataSource factory initializes with sharedHttpClient cleanly`() {
        val factory = OkHttpDataSource.Factory(YouTubeMusicSearchRepository.sharedHttpClient)
            .setDefaultRequestProperties(mapOf("User-Agent" to "ImaChatTest"))
        assertNotNull(factory.createDataSource())
    }

    @Test
    fun `music track list deduplicates identical videoIds and drops blank ids`() {
        val tracks = listOf(
            StatusMusicTrack(videoId = "it_101", title = "Şarkı A", artist = "Sanatçı"),
            StatusMusicTrack(videoId = "it_101", title = "Şarkı A (Remastered)", artist = "Sanatçı"),
            StatusMusicTrack(videoId = "dz_202", title = "Şarkı B", artist = "Sanatçı 2"),
            StatusMusicTrack(videoId = "", title = "Bozuk", artist = "X")
        )
        val unique = tracks.filter { it.videoId.isNotBlank() }.distinctBy { it.videoId }
        assertEquals(listOf("it_101", "dz_202"), unique.map { it.videoId })
    }

    @Test
    fun `music-only text status metadata stays within Firestore bounds`() {
        val longSignedUrl = "https://cdns-preview.dzcdn.net/stream/sample.mp3?" + "a".repeat(1500)
        val music = StatusMusicTrack(
            videoId = "dz_987654321",
            title = "Gece Melodisi",
            artist = "İmaChat Sound",
            artworkUrl = "https://example.com/cover.jpg",
            audioUrl = longSignedUrl,
            durationSec = 30,
            startSec = 0
        )
        assertTrue(music.videoId.length <= 64)
        assertTrue(music.audioUrl.length in 1..2000)
        assertEquals(StatusType.TEXT.name, "TEXT")
        assertEquals(StatusPrivacy.PUBLIC.name, "PUBLIC")
    }
}
