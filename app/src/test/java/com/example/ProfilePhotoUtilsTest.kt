package com.example

import com.example.core.util.ProfilePhotoUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfilePhotoUtilsTest {

    @Test
    fun `normalizeProfilePhotos merges main photo first and limits to 3`() {
        val result = ProfilePhotoUtils.normalizeProfilePhotos(
            primaryPhotoUrl = "https://img/main.jpg",
            photoUrls = listOf(
                "https://img/2.jpg",
                "https://img/main.jpg",
                "https://img/3.jpg",
                "https://img/4.jpg"
            )
        )
        assertEquals(
            listOf("https://img/main.jpg", "https://img/2.jpg", "https://img/3.jpg"),
            result
        )
    }

    @Test
    fun `addOrReplacePhoto appends up to 3 and picks first added as main`() {
        val (list1, main1) = ProfilePhotoUtils.addOrReplacePhoto(
            currentPhotos = emptyList(),
            currentMainPhotoUrl = "",
            newPhotoUrl = "data:1"
        )
        assertEquals(listOf("data:1"), list1)
        assertEquals("data:1", main1)

        val (list2, main2) = ProfilePhotoUtils.addOrReplacePhoto(list1, main1, "data:2")
        val (list3, main3) = ProfilePhotoUtils.addOrReplacePhoto(list2, main2, "data:3")
        val (list4, main4) = ProfilePhotoUtils.addOrReplacePhoto(list3, main3, "data:4")

        assertEquals(listOf("data:1", "data:2", "data:3"), list3)
        assertEquals("data:1", main3)
        assertEquals(3, list4.size)
        assertEquals("data:1", main4)
    }

    @Test
    fun `setMainPhotoAt promotes chosen photo as main profile photo`() {
        val (reordered, main) = ProfilePhotoUtils.setMainPhotoAt(
            currentPhotos = listOf("data:1", "data:2", "data:3"),
            index = 2
        )
        assertEquals("data:3", main)
        assertEquals(listOf("data:3", "data:1", "data:2"), reordered)
    }

    @Test
    fun `removePhotoAt promotes next photo when removing main photo`() {
        val (afterRemoveMain, nextMain) = ProfilePhotoUtils.removePhotoAt(
            currentPhotos = listOf("data:1", "data:2", "data:3"),
            currentMainPhotoUrl = "data:1",
            index = 0
        )
        assertEquals("data:2", nextMain)
        assertEquals(listOf("data:2", "data:3"), afterRemoveMain)

        val (afterClear, emptyMain) = ProfilePhotoUtils.removePhotoAt(
            currentPhotos = listOf("data:2"),
            currentMainPhotoUrl = "data:2",
            index = 0
        )
        assertEquals(emptyList<String>(), afterClear)
        assertEquals("", emptyMain)
    }
}
