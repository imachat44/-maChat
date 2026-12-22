package com.example

import com.example.core.util.SpecialDayKind
import com.example.core.util.SpecialDayResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecialDayResolverTest {

    @Test
    fun `national and memorial holidays resolve properly`() {
        val oct29 = SpecialDayResolver.resolveForDate(2026, 10, 29)
        assertNotNull(oct29)
        assertEquals(SpecialDayKind.NATIONAL, oct29?.kind)
        assertTrue(oct29?.message?.contains("29 Ekim") == true)

        val nov10 = SpecialDayResolver.resolveForDate(2026, 11, 10)
        assertNotNull(nov10)
        assertEquals(SpecialDayKind.MEMORIAL, nov10?.kind)
        assertTrue(nov10?.message?.contains("10 Kasım") == true)

        val apr23 = SpecialDayResolver.resolveForDate(2026, 4, 23)
        assertTrue(apr23?.message?.contains("23 Nisan") == true)

        val may1 = SpecialDayResolver.resolveForDate(2026, 5, 1)
        assertTrue(may1?.message?.contains("1 Mayıs") == true)

        val may19 = SpecialDayResolver.resolveForDate(2026, 5, 19)
        assertTrue(may19?.message?.contains("19 Mayıs") == true)

        val jul15 = SpecialDayResolver.resolveForDate(2026, 7, 15)
        assertTrue(jul15?.message?.contains("15 Temmuz") == true)

        val aug30 = SpecialDayResolver.resolveForDate(2026, 8, 30)
        assertTrue(aug30?.message?.contains("30 Ağustos") == true)
    }

    @Test
    fun `religious holidays and hijri fallback resolve properly`() {
        val ramazan = SpecialDayResolver.resolveForDate(2026, 3, 20)
        assertNotNull(ramazan)
        assertEquals(SpecialDayKind.RELIGIOUS, ramazan?.kind)
        assertTrue(ramazan?.message?.contains("Ramazan Bayramı") == true)

        val kurban = SpecialDayResolver.resolveForDate(2026, 5, 27)
        assertNotNull(kurban)
        assertEquals(SpecialDayKind.RELIGIOUS, kurban?.kind)
        assertTrue(kurban?.message?.contains("Kurban Bayramı") == true)

        val regaib = SpecialDayResolver.resolveForDate(2026, 12, 10)
        assertNotNull(regaib)
        assertEquals(SpecialDayKind.RELIGIOUS, regaib?.kind)
        assertTrue(regaib?.message?.contains("Regaib") == true)
    }

    @Test
    fun `womens mens mothers and fathers days resolve automatically every year`() {
        val womensDay = SpecialDayResolver.resolveForDate(2026, 3, 8)
        assertEquals(SpecialDayKind.SPECIAL, womensDay?.kind)
        assertTrue(womensDay?.message?.contains("Kadınlar Günü") == true)

        val mensDay = SpecialDayResolver.resolveForDate(2026, 11, 19)
        assertEquals(SpecialDayKind.SPECIAL, mensDay?.kind)
        assertTrue(mensDay?.message?.contains("Erkekler Günü") == true)

        // 2026 Mother's Day = May 10 (2nd Sunday)
        val mothers2026 = SpecialDayResolver.resolveForDate(2026, 5, 10)
        assertEquals(SpecialDayKind.SPECIAL, mothers2026?.kind)
        assertTrue(mothers2026?.message?.contains("Anneler Günü") == true)
        assertNull(SpecialDayResolver.resolveForDate(2026, 5, 17))

        // 2027 Mother's Day = May 9 (2nd Sunday)
        val mothers2027 = SpecialDayResolver.resolveForDate(2027, 5, 9)
        assertEquals(SpecialDayKind.SPECIAL, mothers2027?.kind)

        // 2026 Father's Day = June 21 (3rd Sunday)
        val fathers2026 = SpecialDayResolver.resolveForDate(2026, 6, 21)
        assertEquals(SpecialDayKind.SPECIAL, fathers2026?.kind)
        assertTrue(fathers2026?.message?.contains("Babalar Günü") == true)
        assertNull(SpecialDayResolver.resolveForDate(2026, 6, 14))

        // 2027 Father's Day = June 20 (3rd Sunday)
        val fathers2027 = SpecialDayResolver.resolveForDate(2027, 6, 20)
        assertEquals(SpecialDayKind.SPECIAL, fathers2027?.kind)
    }

    @Test
    fun `new year theme is active only on dec 31 and jan 1 and off on jan 2`() {
        val dec30 = SpecialDayResolver.resolveForDate(2026, 12, 30)
        assertNull(dec30)
        assertFalse(SpecialDayResolver.isNewYearSnowThemeDate(12, 30))

        val dec31 = SpecialDayResolver.resolveForDate(2026, 12, 31)
        assertNotNull(dec31)
        assertEquals(SpecialDayKind.NEW_YEAR, dec31?.kind)
        assertTrue(dec31?.message?.contains("Mutlu Yıllar!") == true)
        assertTrue(SpecialDayResolver.isNewYearSnowThemeDate(12, 31))
        assertEquals("🎄 2027", SpecialDayResolver.headerBadgeLabel(2026, 12, 31)?.first)

        val jan1 = SpecialDayResolver.resolveForDate(2027, 1, 1)
        assertNotNull(jan1)
        assertEquals(SpecialDayKind.NEW_YEAR, jan1?.kind)
        assertTrue(jan1?.message?.contains("Mutlu Yıllar!") == true)
        assertTrue(SpecialDayResolver.isNewYearSnowThemeDate(1, 1))
        assertEquals("🎄 2027", SpecialDayResolver.headerBadgeLabel(2027, 1, 1)?.first)

        val jan2 = SpecialDayResolver.resolveForDate(2027, 1, 2)
        assertNull(jan2)
        assertFalse(SpecialDayResolver.isNewYearSnowThemeDate(1, 2))
        assertNull(SpecialDayResolver.headerBadgeLabel(2027, 1, 2))
    }

    @Test
    fun `march 9 app founding anniversary resolves every year`() {
        val mar9_2026 = SpecialDayResolver.resolveForDate(2026, 3, 9)
        assertNotNull(mar9_2026)
        assertEquals(SpecialDayKind.ANNIVERSARY, mar9_2026?.kind)
        assertTrue(mar9_2026?.message?.contains("9 Mart") == true)
        assertTrue(mar9_2026?.message?.contains("Kuruluş Yıl Dönümü") == true)

        val mar9_2027 = SpecialDayResolver.resolveForDate(2027, 3, 9)
        assertNotNull(mar9_2027)
        assertEquals(SpecialDayKind.ANNIVERSARY, mar9_2027?.kind)
        assertTrue(mar9_2027?.message?.contains("Kuruluş Yıl Dönümü") == true)
        assertTrue(mar9_2027?.message?.contains("Ramazan Bayramınız") == true)
    }

    @Test
    fun `excluded and ordinary days return null`() {
        assertNull(SpecialDayResolver.resolveForDate(2026, 2, 14)) // Sevgililer Günü hariç
        assertNull(SpecialDayResolver.resolveForDate(2026, 3, 10))
        assertNull(SpecialDayResolver.resolveForDate(2026, 11, 24))
        assertNull(SpecialDayResolver.resolveForDate(2026, 12, 15))
        assertNull(SpecialDayResolver.headerBadgeLabel(2026, 12, 15))
    }
}
