package com.example.features.chat

import com.example.core.model.ChatMessage
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class SearchDayKey(
    val year: Int,
    val monthZeroBased: Int,
    val dayOfMonth: Int
)

object ChatMessageSearchHelper {

    private val trLocale = Locale.forLanguageTag("tr-TR")
    private val enLocale = Locale.ENGLISH
    private val utcTimeZone = TimeZone.getTimeZone("UTC")

    fun localTodayUtcPickerMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return dayKeyToUtcPickerMillis(
            SearchDayKey(
                year = cal.get(Calendar.YEAR),
                monthZeroBased = cal.get(Calendar.MONTH),
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            )
        )
    }

    fun localYesterdayUtcPickerMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        return dayKeyToUtcPickerMillis(
            SearchDayKey(
                year = cal.get(Calendar.YEAR),
                monthZeroBased = cal.get(Calendar.MONTH),
                dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            )
        )
    }

    fun dayKeyToUtcPickerMillis(dayKey: SearchDayKey): Long {
        return Calendar.getInstance(utcTimeZone).apply {
            clear()
            set(Calendar.YEAR, dayKey.year)
            set(Calendar.MONTH, dayKey.monthZeroBased)
            set(Calendar.DAY_OF_MONTH, dayKey.dayOfMonth)
        }.timeInMillis
    }

    fun utcPickerMillisToDayKey(utcPickerMillis: Long): SearchDayKey {
        val cal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = utcPickerMillis }
        return SearchDayKey(
            year = cal.get(Calendar.YEAR),
            monthZeroBased = cal.get(Calendar.MONTH),
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatPickerDateLabel(utcPickerMillis: Long): String {
        val cal = Calendar.getInstance(utcTimeZone).apply { timeInMillis = utcPickerMillis }
        return SimpleDateFormat("dd MMMM yyyy", trLocale).apply {
            timeZone = utcTimeZone
        }.format(cal.time)
    }

    fun isTimestampOnUtcPickerDate(
        timestamp: Timestamp?,
        utcPickerMillis: Long,
        localTimeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val date = timestamp?.toDate() ?: return false
        val targetDay = utcPickerMillisToDayKey(utcPickerMillis)
        val msgCal = Calendar.getInstance(localTimeZone).apply { time = date }
        return msgCal.get(Calendar.YEAR) == targetDay.year &&
            msgCal.get(Calendar.MONTH) == targetDay.monthZeroBased &&
            msgCal.get(Calendar.DAY_OF_MONTH) == targetDay.dayOfMonth
    }

    fun messageDateTokens(
        date: Date,
        localTimeZone: TimeZone = TimeZone.getDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<String> {
        val formats = listOf(
            SimpleDateFormat("dd.MM.yyyy", trLocale),
            SimpleDateFormat("d.M.yyyy", trLocale),
            SimpleDateFormat("dd/MM/yyyy", trLocale),
            SimpleDateFormat("d/M/yyyy", trLocale),
            SimpleDateFormat("dd-MM-yyyy", trLocale),
            SimpleDateFormat("yyyy-MM-dd", Locale.ROOT),
            SimpleDateFormat("dd MMMM yyyy", trLocale),
            SimpleDateFormat("d MMMM yyyy", trLocale),
            SimpleDateFormat("dd MMM yyyy", trLocale),
            SimpleDateFormat("dd MMMM", trLocale),
            SimpleDateFormat("d MMMM", trLocale),
            SimpleDateFormat("MMMM yyyy", trLocale),
            SimpleDateFormat("dd MMMM yyyy", enLocale),
            SimpleDateFormat("d MMMM yyyy", enLocale),
            SimpleDateFormat("dd MMM yyyy", enLocale)
        )
        val tokens = formats.map { fmt ->
            fmt.timeZone = localTimeZone
            fmt.format(date).lowercase(trLocale)
        }.toMutableList()

        val msgCal = Calendar.getInstance(localTimeZone).apply { time = date }
        val todayCal = Calendar.getInstance(localTimeZone).apply { timeInMillis = nowMillis }
        val yesterdayCal = Calendar.getInstance(localTimeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        if (msgCal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
            msgCal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)
        ) {
            tokens.add("bugün")
            tokens.add("today")
        }
        if (msgCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            msgCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)
        ) {
            tokens.add("dün")
            tokens.add("yesterday")
        }
        return tokens
    }

    fun matchesQueryOrDate(
        msg: ChatMessage,
        trimmedQuery: String,
        selectedUtcDateMillis: Long?,
        localTimeZone: TimeZone = TimeZone.getDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (selectedUtcDateMillis != null &&
            !isTimestampOnUtcPickerDate(msg.createdAt, selectedUtcDateMillis, localTimeZone)
        ) {
            return false
        }
        if (trimmedQuery.isEmpty()) return true
        val normalizedQuery = trimmedQuery.lowercase(trLocale)
        val matchesText = msg.text.lowercase(trLocale).contains(normalizedQuery) ||
            msg.mediaName.lowercase(trLocale).contains(normalizedQuery) ||
            msg.pollQuestion.lowercase(trLocale).contains(normalizedQuery) ||
            msg.senderName.lowercase(trLocale).contains(normalizedQuery) ||
            msg.sharedPostTitle.lowercase(trLocale).contains(normalizedQuery)
        if (matchesText) return true

        val date = msg.createdAt?.toDate() ?: return false
        return messageDateTokens(date, localTimeZone, nowMillis).any { it.contains(normalizedQuery) }
    }

    fun filterMessages(
        messages: List<ChatMessage>,
        query: String,
        selectedUtcDateMillis: Long?,
        localTimeZone: TimeZone = TimeZone.getDefault(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<ChatMessage> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() && selectedUtcDateMillis == null) return messages
        return messages.filter { msg ->
            matchesQueryOrDate(
                msg = msg,
                trimmedQuery = trimmed,
                selectedUtcDateMillis = selectedUtcDateMillis,
                localTimeZone = localTimeZone,
                nowMillis = nowMillis
            )
        }
    }
}
