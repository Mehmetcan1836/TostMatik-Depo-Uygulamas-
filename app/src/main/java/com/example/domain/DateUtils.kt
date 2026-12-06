package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object DateUtils {
    private val trLocale = Locale("tr", "TR")

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Calendar.getInstance().time)
    }

    fun shiftIsoDate(iso: String, deltaDays: Int): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val date = runCatching { sdf.parse(iso) }.getOrNull() ?: return todayIso()
        val cal = Calendar.getInstance()
        cal.time = date
        cal.add(Calendar.DAY_OF_YEAR, deltaDays)
        return sdf.format(cal.time)
    }

    fun formatIsoToDisplay(iso: String): String {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("dd.MM.yyyy", trLocale)
        val d = runCatching { inFmt.parse(iso) }.getOrNull() ?: return iso
        return outFmt.format(d)
    }

    fun formatIsoToDayLabel(iso: String): String {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("dd MMM yyyy, EEEE", trLocale)
        val d = runCatching { inFmt.parse(iso) }.getOrNull() ?: return iso
        return outFmt.format(d)
    }

    fun formatMillisToDateTime(millis: Long): String {
        val outFmt = SimpleDateFormat("dd.MM.yyyy HH:mm", trLocale)
        return outFmt.format(millis)
    }

    fun todayEpochDay(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return TimeUnit.MILLISECONDS.toDays(cal.timeInMillis)
    }

    /**
     * "16.03.27", "16.03.2027", "16/03/2027" formatlarindan epochDay uretir.
     */
    fun parseSktToEpochDay(raw: String): Long {
        val cleaned = raw.trim().replace('/', '.').replace('-', '.')
        if (cleaned.isEmpty()) return Long.MAX_VALUE
        val patterns = listOf("dd.MM.yyyy", "dd.MM.yy")
        for (pattern in patterns) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = sdf.parse(cleaned)
                if (parsed != null) {
                    return TimeUnit.MILLISECONDS.toDays(parsed.time)
                }
            } catch (_: Exception) {
            }
        }
        return Long.MAX_VALUE
    }

    fun normalizeSktText(raw: String): String {
        val cleaned = raw.trim().replace('/', '.').replace('-', '.')
        val epoch = parseSktToEpochDay(cleaned)
        if (epoch == Long.MAX_VALUE) return cleaned
        val millis = TimeUnit.DAYS.toMillis(epoch)
        val outFmt = SimpleDateFormat("dd.MM.yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return outFmt.format(millis)
    }

    fun daysUntilEpochDay(epochDay: Long): Long? {
        if (epochDay == Long.MAX_VALUE) return null
        return epochDay - todayEpochDay()
    }
}
