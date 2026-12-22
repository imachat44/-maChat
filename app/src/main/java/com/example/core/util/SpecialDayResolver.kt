package com.example.core.util

import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import java.util.Calendar
import java.util.Locale

enum class SpecialDayKind {
    NATIONAL,
    MEMORIAL,
    RELIGIOUS,
    SPECIAL,
    NEW_YEAR,
    ANNIVERSARY
}

data class SpecialDayGreeting(
    val message: String,
    val kind: SpecialDayKind
)

object SpecialDayResolver {

    private val exactReligiousDates: Map<String, String> = mapOf(
        // 2025
        "2025-03-29" to "🌙 Ramazan Bayramı Arefesi Mübarek Olsun",
        "2025-03-30" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2025-03-31" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2025-04-01" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2025-06-05" to "🌙 Kurban Bayramı Arefesi Mübarek Olsun",
        "2025-06-06" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2025-06-07" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2025-06-08" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2025-06-09" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2025-09-03" to "🕌 Mevlid Kandiliniz Mübarek Olsun",
        "2025-12-25" to "🕌 Regaib Kandiliniz Mübarek Olsun",

        // 2026 (Diyanet Takvimi)
        "2026-01-15" to "🕌 Miraç Kandiliniz Mübarek Olsun",
        "2026-02-02" to "🕌 Berat Kandiliniz Mübarek Olsun",
        "2026-02-19" to "🌙 Hoş Geldin Ya Şehr-i Ramazan • Hayırlı Ramazanlar",
        "2026-03-16" to "✨ Kadir Geceniz Mübarek Olsun",
        "2026-03-19" to "🌙 Ramazan Bayramı Arefesi Mübarek Olsun",
        "2026-03-20" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2026-03-21" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2026-03-22" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2026-05-26" to "🌙 Kurban Bayramı Arefesi Mübarek Olsun",
        "2026-05-27" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2026-05-28" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2026-05-29" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2026-05-30" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2026-06-16" to "🌙 Hicri Yılbaşınız Mübarek Olsun",
        "2026-06-25" to "🌙 Aşure Gününüz Mübarek Olsun",
        "2026-08-24" to "🕌 Mevlid Kandiliniz Mübarek Olsun",
        "2026-12-10" to "🕌 Üç Aylarınız ve Regaib Kandiliniz Mübarek Olsun",

        // 2027 (Diyanet Takvimi)
        "2027-01-04" to "🕌 Miraç Kandiliniz Mübarek Olsun",
        "2027-01-22" to "🕌 Berat Kandiliniz Mübarek Olsun",
        "2027-02-08" to "🌙 Hoş Geldin Ya Şehr-i Ramazan • Hayırlı Ramazanlar",
        "2027-03-05" to "✨ Kadir Geceniz Mübarek Olsun",
        "2027-03-08" to "🌙 Ramazan Bayramı Arefesi Mübarek Olsun",
        "2027-03-09" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2027-03-10" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2027-03-11" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2027-05-15" to "🌙 Kurban Bayramı Arefesi Mübarek Olsun",
        "2027-05-16" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2027-05-17" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2027-05-18" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2027-05-19" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2027-06-06" to "🌙 Hicri Yılbaşınız Mübarek Olsun",
        "2027-06-15" to "🌙 Aşure Gününüz Mübarek Olsun",
        "2027-08-13" to "🕌 Mevlid Kandiliniz Mübarek Olsun",
        "2027-12-02" to "🕌 Regaib Kandiliniz Mübarek Olsun",
        "2027-12-24" to "🕌 Miraç Kandiliniz Mübarek Olsun",

        // 2028 (Diyanet Takvimi)
        "2028-01-11" to "🕌 Berat Kandiliniz Mübarek Olsun",
        "2028-01-28" to "🌙 Hoş Geldin Ya Şehr-i Ramazan • Hayırlı Ramazanlar",
        "2028-02-22" to "✨ Kadir Geceniz Mübarek Olsun",
        "2028-02-25" to "🌙 Ramazan Bayramı Arefesi Mübarek Olsun",
        "2028-02-26" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2028-02-27" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2028-02-28" to "🌙 Ramazan Bayramınız Mübarek Olsun",
        "2028-05-04" to "🌙 Kurban Bayramı Arefesi Mübarek Olsun",
        "2028-05-05" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2028-05-06" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2028-05-07" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2028-05-08" to "🌙 Kurban Bayramınız Mübarek Olsun",
        "2028-05-25" to "🌙 Hicri Yılbaşınız Mübarek Olsun",
        "2028-06-03" to "🌙 Aşure Gününüz Mübarek Olsun",
        "2028-08-02" to "🕌 Mevlid Kandiliniz Mübarek Olsun",
        "2028-11-23" to "🕌 Regaib Kandiliniz Mübarek Olsun",
        "2028-12-13" to "🕌 Miraç Kandiliniz Mübarek Olsun",
        "2028-12-30" to "🕌 Berat Kandiliniz Mübarek Olsun"
    )

    fun resolveForDate(year: Int, month1to12: Int, dayOfMonth: Int): SpecialDayGreeting? {
        val monthDay = String.format(Locale.US, "%02d-%02d", month1to12, dayOfMonth)
        val fullDate = String.format(Locale.US, "%04d-%02d-%02d", year, month1to12, dayOfMonth)

        val fixedOrMovableEvent: SpecialDayGreeting? = when {
            isNewYearSnowThemeDate(month1to12, dayOfMonth) ->
                SpecialDayGreeting("🎄 Mutlu Yıllar!", SpecialDayKind.NEW_YEAR)
            monthDay == "03-08" ->
                SpecialDayGreeting("💐 8 Mart Dünya Kadınlar Günü Kutlu Olsun", SpecialDayKind.SPECIAL)
            monthDay == "03-09" ->
                SpecialDayGreeting("🎉 9 Mart İmaChat Kuruluş Yıl Dönümü Kutlu Olsun!", SpecialDayKind.ANNIVERSARY)
            monthDay == "03-18" ->
                SpecialDayGreeting("🇹🇷 18 Mart Çanakkale Zaferi ve Şehitleri Anma Günü", SpecialDayKind.MEMORIAL)
            monthDay == "04-23" ->
                SpecialDayGreeting("🇹🇷 23 Nisan Ulusal Egemenlik ve Çocuk Bayramı Kutlu Olsun", SpecialDayKind.NATIONAL)
            monthDay == "05-01" ->
                SpecialDayGreeting("🌸 1 Mayıs Emek ve Dayanışma Günü Kutlu Olsun", SpecialDayKind.NATIONAL)
            isMothersDay(year, month1to12, dayOfMonth) ->
                SpecialDayGreeting("💐 Anneler Günü Kutlu Olsun", SpecialDayKind.SPECIAL)
            monthDay == "05-19" ->
                SpecialDayGreeting("🇹🇷 19 Mayıs Atatürk'ü Anma, Gençlik ve Spor Bayramı Kutlu Olsun", SpecialDayKind.NATIONAL)
            isFathersDay(year, month1to12, dayOfMonth) ->
                SpecialDayGreeting("💙 Babalar Günü Kutlu Olsun", SpecialDayKind.SPECIAL)
            monthDay == "07-15" ->
                SpecialDayGreeting("🇹🇷 15 Temmuz Demokrasi ve Millî Birlik Günü", SpecialDayKind.MEMORIAL)
            monthDay == "08-30" ->
                SpecialDayGreeting("🇹🇷 30 Ağustos Zafer Bayramı Kutlu Olsun", SpecialDayKind.NATIONAL)
            monthDay == "10-29" ->
                SpecialDayGreeting("🇹🇷 29 Ekim Cumhuriyet Bayramı Kutlu Olsun", SpecialDayKind.NATIONAL)
            monthDay == "11-10" ->
                SpecialDayGreeting("🖤 10 Kasım — Atatürk'ü Saygı ve Özlemle Anıyoruz", SpecialDayKind.MEMORIAL)
            monthDay == "11-19" ->
                SpecialDayGreeting("🌟 19 Kasım Dünya Erkekler Günü Kutlu Olsun", SpecialDayKind.SPECIAL)
            else -> null
        }

        val religiousMsg = exactReligiousDates[fullDate] ?: if (year > 2028 || year < 2025) {
            resolveHijriFallback(year, month1to12, dayOfMonth)
        } else {
            null
        }

        return when {
            fixedOrMovableEvent != null && religiousMsg != null -> SpecialDayGreeting(
                message = "${fixedOrMovableEvent.message} • $religiousMsg",
                kind = fixedOrMovableEvent.kind
            )
            fixedOrMovableEvent != null -> fixedOrMovableEvent
            religiousMsg != null -> SpecialDayGreeting(religiousMsg, SpecialDayKind.RELIGIOUS)
            else -> null
        }
    }

    /** Second Sunday of May */
    private fun isMothersDay(year: Int, month1to12: Int, dayOfMonth: Int): Boolean {
        if (month1to12 != 5 || dayOfMonth !in 8..14) return false
        val cal = Calendar.getInstance().apply {
            set(year, Calendar.MAY, dayOfMonth, 12, 0, 0)
        }
        return cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    }

    /** Third Sunday of June */
    private fun isFathersDay(year: Int, month1to12: Int, dayOfMonth: Int): Boolean {
        if (month1to12 != 6 || dayOfMonth !in 15..21) return false
        val cal = Calendar.getInstance().apply {
            set(year, Calendar.JUNE, dayOfMonth, 12, 0, 0)
        }
        return cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY
    }

    fun isNewYearSnowThemeDate(month1to12: Int, dayOfMonth: Int): Boolean =
        (month1to12 == 12 && dayOfMonth == 31) || (month1to12 == 1 && dayOfMonth == 1)

    fun isTodayNewYearSnowTheme(): Boolean {
        val cal = Calendar.getInstance()
        return isNewYearSnowThemeDate(
            month1to12 = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun headerBadgeLabel(year: Int, month1to12: Int, dayOfMonth: Int): Pair<String, SpecialDayKind>? {
        return if (isNewYearSnowThemeDate(month1to12, dayOfMonth)) {
            val displayYear = if (month1to12 == 12) year + 1 else year
            "🎄 $displayYear" to SpecialDayKind.NEW_YEAR
        } else {
            null
        }
    }

    fun todayHeaderBadge(): Pair<String, SpecialDayKind>? {
        val cal = Calendar.getInstance()
        return headerBadgeLabel(
            year = cal.get(Calendar.YEAR),
            month1to12 = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun resolveToday(): SpecialDayGreeting? {
        val cal = Calendar.getInstance()
        return resolveForDate(
            year = cal.get(Calendar.YEAR),
            month1to12 = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun todayKey(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun millisUntilNextMidnight(): Long {
        val now = Calendar.getInstance()
        val nextMidnight = (now.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 50)
        }
        return (nextMidnight.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L)
    }

    private fun resolveHijriFallback(year: Int, month1to12: Int, dayOfMonth: Int): String? {
        return runCatching {
            val cal = Calendar.getInstance().apply {
                set(year, month1to12 - 1, dayOfMonth, 12, 0, 0)
            }
            val islamic = IslamicCalendar(ULocale("@calendar=islamic-umalqura")).apply {
                timeInMillis = cal.timeInMillis
            }
            val hMonth = islamic.get(IslamicCalendar.MONTH) + 1 // 1..12
            val hDay = islamic.get(IslamicCalendar.DAY_OF_MONTH)
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)

            when {
                hMonth == 1 && hDay == 1 -> "🌙 Hicri Yılbaşınız Mübarek Olsun"
                hMonth == 1 && hDay == 10 -> "🌙 Aşure Gününüz Mübarek Olsun"
                hMonth == 3 && hDay == 12 -> "🕌 Mevlid Kandiliniz Mübarek Olsun"
                hMonth == 7 && hDay in 1..7 && dayOfWeek == Calendar.THURSDAY ->
                    "🕌 Regaib Kandiliniz Mübarek Olsun"
                hMonth == 7 && hDay == 27 -> "🕌 Miraç Kandiliniz Mübarek Olsun"
                hMonth == 8 && hDay == 15 -> "🕌 Berat Kandiliniz Mübarek Olsun"
                hMonth == 9 && hDay == 1 -> "🌙 Hoş Geldin Ya Şehr-i Ramazan • Hayırlı Ramazanlar"
                hMonth == 9 && hDay == 27 -> "✨ Kadir Geceniz Mübarek Olsun"
                hMonth == 9 && hDay >= 29 && isNextHijriDayEidFitr(cal) ->
                    "🌙 Ramazan Bayramı Arefesi Mübarek Olsun"
                hMonth == 10 && hDay in 1..3 -> "🌙 Ramazan Bayramınız Mübarek Olsun"
                hMonth == 12 && hDay == 9 -> "🌙 Kurban Bayramı Arefesi Mübarek Olsun"
                hMonth == 12 && hDay in 10..13 -> "🌙 Kurban Bayramınız Mübarek Olsun"
                else -> null
            }
        }.getOrNull()
    }

    private fun isNextHijriDayEidFitr(cal: Calendar): Boolean {
        val tomorrow = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
        val islamicTomorrow = IslamicCalendar(ULocale("@calendar=islamic-umalqura")).apply {
            timeInMillis = tomorrow.timeInMillis
        }
        return (islamicTomorrow.get(IslamicCalendar.MONTH) + 1) == 10 &&
            islamicTomorrow.get(IslamicCalendar.DAY_OF_MONTH) == 1
    }
}
