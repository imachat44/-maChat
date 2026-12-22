package com.example

import com.example.core.util.MediaUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MediaGallerySaveHelperTest {

    @Test
    fun parseDataUrlHeaderAndPayload_extractsMimeAndBase64() {
        val parsed = MediaUtils.parseDataUrlHeaderAndPayload("data:image/png;base64,iVBORw0KGgo=")
        assertNotNull(parsed)
        assertEquals("image/png", parsed!!.first)
        assertEquals("iVBORw0KGgo=", parsed.second)

        val videoParsed = MediaUtils.parseDataUrlHeaderAndPayload("data:video/mp4;base64,AAAAIGZ0eXA=")
        assertNotNull(videoParsed)
        assertEquals("video/mp4", videoParsed!!.first)
        assertEquals("AAAAIGZ0eXA=", videoParsed.second)

        assertNull(MediaUtils.parseDataUrlHeaderAndPayload("https://example.com/a.jpg"))
        assertNull(MediaUtils.parseDataUrlHeaderAndPayload("data:image/jpeg;base64,"))
    }

    @Test
    fun resolveGalleryMediaSpec_infersTypesAndExtensionsAccurately() {
        val jpegSpec = MediaUtils.resolveGalleryMediaSpec(
            mediaUrl = "data:image/jpeg;base64,/9j/4AAQ",
            isVideo = false,
            nowMillis = 12345L
        )
        assertEquals("image/jpeg", jpegSpec.mimeType)
        assertEquals("jpg", jpegSpec.extension)
        assertEquals("ImaChat_Foto_12345.jpg", jpegSpec.displayName)

        val gifSpec = MediaUtils.resolveGalleryMediaSpec(
            mediaUrl = "data:image/gif;base64,R0lGODlh",
            isVideo = false,
            suggestedName = "komik kedi.gif"
        )
        assertEquals("image/gif", gifSpec.mimeType)
        assertEquals("gif", gifSpec.extension)
        assertEquals("komik_kedi.gif", gifSpec.displayName)

        val videoSpec = MediaUtils.resolveGalleryMediaSpec(
            mediaUrl = "https://cdn.example.com/videos/clip.mp4?token=abc",
            isVideo = true,
            headerContentType = "video/mp4; charset=binary",
            nowMillis = 999L
        )
        assertEquals("video/mp4", videoSpec.mimeType)
        assertEquals("mp4", videoSpec.extension)
        assertEquals("ImaChat_Video_999.mp4", videoSpec.displayName)

        val fallbackVideoSpec = MediaUtils.resolveGalleryMediaSpec(
            mediaUrl = "content://media/external/video/media/42",
            isVideo = true,
            suggestedName = "tatil_vid.mov"
        )
        assertEquals("video/quicktime", fallbackVideoSpec.mimeType)
        assertEquals("mov", fallbackVideoSpec.extension)
        assertEquals("tatil_vid.mov", fallbackVideoSpec.displayName)
    }
}
