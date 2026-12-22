package com.example

import com.example.core.model.ChatMessage
import com.example.core.util.GroupInviteUtils
import com.example.features.chat.ChatMessageSearchHelper
import com.example.features.chat.SearchDayKey
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class GroupInviteAndSearchTest {

    @Test
    fun `extractInviteCode handles web links, custom scheme links, and bare codes`() {
        assertEquals(
            "AbCdEf123456",
            GroupInviteUtils.extractInviteCode("https://imachat.app/join/AbCdEf123456")
        )
        assertEquals(
            "XyZ98765QwEr",
            GroupInviteUtils.extractInviteCode("imachat://join/XyZ98765QwEr?source=share")
        )
        assertEquals(
            "Kode12345678",
            GroupInviteUtils.extractInviteCode("  Kode12345678  ")
        )
        assertNull(GroupInviteUtils.extractInviteCode("short"))
        assertNull(GroupInviteUtils.extractInviteCode("https://example.com/other"))
    }

    @Test
    fun `extractInviteLinksFromText extracts unique group invite links from message body`() {
        val text = "Grubumuza gel: https://imachat.app/join/Alpha1234567 ve yedek imachat://join/Alpha1234567 veya https://imachat.app/join/Beta98765432."
        val links = GroupInviteUtils.extractInviteLinksFromText(text)
        assertEquals(2, links.size)
        assertEquals("Alpha1234567", links[0].second)
        assertEquals("Beta98765432", links[1].second)
    }

    @Test
    fun `filterMessages filters accurately by selected picker date and typed date query`() {
        val tz = TimeZone.getTimeZone("Europe/Istanbul")
        fun tsForLocalDay(year: Int, monthZeroBased: Int, day: Int, hour: Int): Timestamp {
            val cal = Calendar.getInstance(tz).apply {
                clear()
                set(year, monthZeroBased, day, hour, 30, 0)
            }
            return Timestamp(cal.time)
        }

        val m1 = ChatMessage(
            id = "m1",
            senderName = "Ayşe",
            text = "Toplantı notları hazır",
            createdAt = tsForLocalDay(2026, Calendar.DECEMBER, 15, 10)
        )
        val m2 = ChatMessage(
            id = "m2",
            senderName = "Mehmet",
            text = "Yarın görüşürüz",
            createdAt = tsForLocalDay(2026, Calendar.DECEMBER, 14, 21)
        )
        val m3 = ChatMessage(
            id = "m3",
            senderName = "Ayşe",
            text = "Akşam buluşma var",
            createdAt = tsForLocalDay(2026, Calendar.DECEMBER, 15, 22)
        )
        val messages = listOf(m1, m2, m3)

        val dec15PickerMillis = ChatMessageSearchHelper.dayKeyToUtcPickerMillis(
            SearchDayKey(2026, Calendar.DECEMBER, 15)
        )
        val dec14PickerMillis = ChatMessageSearchHelper.dayKeyToUtcPickerMillis(
            SearchDayKey(2026, Calendar.DECEMBER, 14)
        )

        // Selected picker date filters strictly to that day
        val onlyDec15 = ChatMessageSearchHelper.filterMessages(
            messages = messages,
            query = "",
            selectedUtcDateMillis = dec15PickerMillis,
            localTimeZone = tz
        )
        assertEquals(listOf("m1", "m3"), onlyDec15.map { it.id })

        // Selected date combined with text query narrows down matches
        val dec15AndText = ChatMessageSearchHelper.filterMessages(
            messages = messages,
            query = "toplantı",
            selectedUtcDateMillis = dec15PickerMillis,
            localTimeZone = tz
        )
        assertEquals(listOf("m1"), dec15AndText.map { it.id })

        // Typed date string works without picker
        val typedDotDate = ChatMessageSearchHelper.filterMessages(
            messages = messages,
            query = "14.12.2026",
            selectedUtcDateMillis = null,
            localTimeZone = tz
        )
        assertEquals(listOf("m2"), typedDotDate.map { it.id })

        // Typed month name works
        val typedMonthDate = ChatMessageSearchHelper.filterMessages(
            messages = messages,
            query = "15 aralık",
            selectedUtcDateMillis = null,
            localTimeZone = tz
        )
        assertEquals(listOf("m1", "m3"), typedMonthDate.map { it.id })

        assertTrue(ChatMessageSearchHelper.isTimestampOnUtcPickerDate(m2.createdAt, dec14PickerMillis, tz))
        assertFalse(ChatMessageSearchHelper.isTimestampOnUtcPickerDate(m2.createdAt, dec15PickerMillis, tz))
        assertNotNull(GroupInviteUtils.buildInviteUrl("Kode12345678"))
    }
}
