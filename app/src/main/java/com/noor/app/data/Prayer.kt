package com.noor.app.data

import java.time.Duration
import java.time.LocalTime
import java.util.Locale

enum class Prayer(val arabic: String, val apiKey: String, val emoji: String, val isPrayer: Boolean = true) {
    FAJR("الفجر", "Fajr", "🌙"),
    SUNRISE("الشروق", "Sunrise", "🌅", false),
    DHUHR("الظهر", "Dhuhr", "☀️"),
    ASR("العصر", "Asr", "🌤️"),
    MAGHRIB("المغرب", "Maghrib", "🌇"),
    ISHA("العشاء", "Isha", "🌌")
}

data class PrayerTimes(val times: Map<Prayer, LocalTime>)

data class NextPrayer(val prayer: Prayer, val time: LocalTime, val minutesLeft: Long)

fun PrayerTimes.next(now: LocalTime): NextPrayer {
    val upcoming = times
        .filter { it.key.isPrayer && it.value.isAfter(now) }
        .minByOrNull { it.value }
    if (upcoming != null) {
        return NextPrayer(upcoming.key, upcoming.value, Duration.between(now, upcoming.value).toMinutes())
    }
    val fajr = times.getValue(Prayer.FAJR)
    val minutesLeft = Duration.between(now, LocalTime.MAX).toMinutes() + 1 + fajr.toSecondOfDay() / 60
    return NextPrayer(Prayer.FAJR, fajr, minutesLeft)
}

fun NextPrayer.secondsLeft(now: LocalTime): Long {
    val diff = Duration.between(now, time).seconds
    return if (diff > 0) diff else diff + 86_400
}

fun LocalTime.display(): String {
    val hour12 = if (hour % 12 == 0) 12 else hour % 12
    return String.format(Locale.US, "%d:%02d %s", hour12, minute, if (hour < 12) "ص" else "م")
}
